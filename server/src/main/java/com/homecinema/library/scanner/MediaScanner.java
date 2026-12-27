package com.homecinema.library.scanner;

import com.homecinema.admin.ScanError;
import com.homecinema.admin.ScanErrorRepository;
import com.homecinema.catalog.model.Title;
import com.homecinema.catalog.model.TitleRepository;
import com.homecinema.config.AppProperties;
import com.homecinema.jobs.model.Job;
import com.homecinema.jobs.model.JobRepository;
import com.homecinema.library.matcher.FileMatcherService;
import com.homecinema.media.ffmpeg.FfprobeResult;
import com.homecinema.media.ffmpeg.FfprobeService;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.media.model.MediaTrack;
import com.homecinema.media.model.MediaTrackRepository;
import com.homecinema.playback.model.WatchProgressRepository;
import com.homecinema.media.stream.StreamService;
import com.homecinema.media.tracks.TrackDetector;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class MediaScanner {

    private static final Set<String> VIDEO_EXTENSIONS = Set.of("mkv", "mp4", "m4v", "avi", "mov", "webm", "ts");
    private static final long FILE_STABLE_MS = 3000;

    private final AppProperties props;
    private final MediaFileRepository mediaFileRepo;
    private final MediaTrackRepository mediaTrackRepo;
    private final WatchProgressRepository progressRepo;
    private final TitleRepository titleRepo;
    private final FfprobeService ffprobeService;
    private final TrackDetector trackDetector;
    private final JobRepository jobRepo;
    private final ScanErrorRepository scanErrorRepo;
    private final FileMatcherService fileMatcherService;
    private final StreamService streams;
    private final AtomicBoolean scanning = new AtomicBoolean(false);

    public MediaScanner(AppProperties props, MediaFileRepository mediaFileRepo,
                        MediaTrackRepository mediaTrackRepo, TitleRepository titleRepo,
                        FfprobeService ffprobeService,
                        TrackDetector trackDetector, JobRepository jobRepo, ScanErrorRepository scanErrorRepo,
                        FileMatcherService fileMatcherService, StreamService streams,
                        WatchProgressRepository progressRepo) {
        this.progressRepo = progressRepo;
        this.streams = streams;
        this.props = props;
        this.mediaFileRepo = mediaFileRepo;
        this.mediaTrackRepo = mediaTrackRepo;
        this.titleRepo = titleRepo;
        this.ffprobeService = ffprobeService;
        this.trackDetector = trackDetector;
        this.jobRepo = jobRepo;
        this.scanErrorRepo = scanErrorRepo;
        this.fileMatcherService = fileMatcherService;
    }

    @PostConstruct
    public void startWatcher() {
        if (props.getMedia().isWatchChanges()) {
            startWatchService();
        }
    }

    @Scheduled(fixedDelayString = "${homecinema.media.scanIntervalMinutes:60}", initialDelayString = "1",
            timeUnit = TimeUnit.MINUTES)
    public void scheduledScan() {
        scanAll();
    }

    @Async
    public void scanAll() {
        if (!scanning.compareAndSet(false, true)) {
            log.info("Scan already in progress, skipping");
            return;
        }
        Job job = Job.create(Job.Type.SCAN_LIBRARY, null, null);
        jobRepo.save(job);
        try {
            job.setStatus(Job.Status.RUNNING);
            jobRepo.save(job);

            normalizePaths();
            List<String> dirs = List.of(
                    props.getMedia().getMoviesPath(),
                    props.getMedia().getSeriesPath(),
                    props.getMedia().getIncomingPath()
            );
            int total = 0;
            for (String dir : dirs) {
                total += scanDirectory(new File(dir));
            }
            job.setStatus(Job.Status.COMPLETED);
            job.setMessage("Scanned " + total + " new files");
            jobRepo.save(job);
            log.info("Library scan complete: {} new files indexed", total);
            cleanupMissingFiles();
            fileMatcherService.matchAll();
        } catch (Exception e) {
            job.setStatus(Job.Status.FAILED);
            job.setError(e.getMessage());
            jobRepo.save(job);
            log.error("Library scan failed", e);
        } finally {
            scanning.set(false);
        }
    }

    @Transactional
    public int scanDirectory(File dir) {
        if (!dir.exists() || !dir.isDirectory()) return 0;
        int count = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File file : files) {
            if (file.isDirectory()) {
                count += scanDirectory(file);
            } else if (isVideoFile(file)) {
                try {
                    if (processFile(file)) count++;
                } catch (Exception e) {
                    log.warn("Failed to process file {}: {}", file.getPath(), e.getMessage());
                    saveScanError(file.getAbsolutePath(), "PROBE_FAILED", e.getMessage());
                }
            }
        }
        return count;
    }

    @Transactional
    public boolean processFile(File file) throws Exception {
        String path = file.getCanonicalPath();
        MediaFile known = mediaFileRepo.findByPath(path).orElse(null);
        if (known != null && Objects.equals(known.getFileSize(), file.length())) {
            log.debug("File already indexed: {}", path);
            return false;
        }

        // A file that is still growing is left for a later scan.
        if (!waitForFileStable(file)) {
            log.info("Still being copied, will index later: {}", path);
            return false;
        }

        // A known file whose size changed was indexed while incomplete, or was replaced.
        MediaFile mf = known != null ? known : new MediaFile();
        mf.setPath(path);
        mf.setFileSize(file.length());
        mf.setStatus(MediaFile.Status.PROCESSING);
        mf = mediaFileRepo.save(mf);

        try {
            FfprobeResult probe = ffprobeService.probe(path);
            mf.setDurationSec(probe.getDurationSec());
            mf.setWidth(probe.getWidth());
            mf.setHeight(probe.getHeight());
            mf.setVideoCodec(probe.getVideoCodec());
            mf.setContainer(probe.getFormatName());
            mf.setStatus(mf.getTitle() != null ? MediaFile.Status.AVAILABLE : MediaFile.Status.UNMATCHED);
            mf = mediaFileRepo.save(mf);

            // Save tracks
            mediaTrackRepo.deleteByMediaFile(mf);
            List<MediaTrack> tracks = trackDetector.detectTracks(mf, probe);
            mediaTrackRepo.saveAll(tracks);

            log.info("Indexed: {} ({}x{}, {}s)", file.getName(), mf.getWidth(), mf.getHeight(), mf.getDurationSec());
        } catch (Exception e) {
            mf.setStatus(MediaFile.Status.FAILED);
            mediaFileRepo.save(mf);
            throw e;
        }
        return true;
    }

    private boolean waitForFileStable(File file) throws InterruptedException {
        long lastSize = -1;
        long currentSize = file.length();
        int attempts = 0;
        while (lastSize != currentSize && attempts < 10) {
            Thread.sleep(FILE_STABLE_MS);
            lastSize = currentSize;
            currentSize = file.length();
            attempts++;
        }
        return lastSize == currentSize;
    }

    private void startWatchService() {
        Thread watchThread = new Thread(() -> {
            try {
                WatchService watcher = FileSystems.getDefault().newWatchService();
                List<Path> watchPaths = List.of(
                        Path.of(props.getMedia().getMoviesPath()),
                        Path.of(props.getMedia().getSeriesPath()),
                        Path.of(props.getMedia().getIncomingPath())
                );
                for (Path p : watchPaths) {
                    p.toFile().mkdirs();
                    registerRecursive(p, watcher);
                }
                log.info("File watcher started for media directories");
                while (!Thread.currentThread().isInterrupted()) {
                    WatchKey key = watcher.poll(5, TimeUnit.SECONDS);
                    if (key == null) continue;
                    for (WatchEvent<?> event : key.pollEvents()) {
                        if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE) {
                            Path dir = (Path) key.watchable();
                            Path created = dir.resolve((Path) event.context());
                            if (created.toFile().isDirectory()) {
                                registerRecursive(created, watcher);
                            } else if (isVideoFile(created.toFile())) {
                                log.info("New file detected: {}", created);
                                try {
                                    Thread.sleep(2000);
                                    processFile(created.toFile());
                                } catch (Exception e) {
                                    log.warn("Failed to process new file: {}", e.getMessage());
                                }
                            }
                        }
                    }
                    key.reset();
                }
            } catch (Exception e) {
                log.error("File watcher error", e);
            }
        }, "media-watcher");
        watchThread.setDaemon(true);
        watchThread.start();
    }

    private void registerRecursive(Path dir, WatchService watcher) throws Exception {
        Files.walk(dir).filter(Files::isDirectory).forEach(p -> {
            try {
                p.register(watcher, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE);
            } catch (Exception e) {
                log.debug("Could not watch: {}", p);
            }
        });
    }

    /** Forgets a file: its tracks, the progress on it and its converted video. */
    public void remove(MediaFile mf) {
        Long fileId = mf.getId();
        progressRepo.deleteByMediaFile(mf);
        mediaTrackRepo.deleteByMediaFile(mf);
        mediaFileRepo.delete(mf);
        streams.forget(fileId);
    }

    /** The same file spelled two ways ("c:" and "C:", or with "\.\") must not be listed twice. */
    void normalizePaths() {
        for (MediaFile mf : mediaFileRepo.findAll()) {
            try {
                String canonical = new File(mf.getPath()).getCanonicalPath();
                if (canonical.equals(mf.getPath())) continue;
                if (mediaFileRepo.existsByPath(canonical)) {
                    remove(mf);
                } else {
                    mf.setPath(canonical);
                    mediaFileRepo.save(mf);
                }
            } catch (Exception e) {
                log.warn("Could not normalize {}: {}", mf.getPath(), e.getMessage());
            }
        }
    }

    void cleanupMissingFiles() {
        List<MediaFile> all = mediaFileRepo.findAllWithTitle();
        Set<Long> affectedTitleIds = new HashSet<>();
        int removed = 0;
        for (MediaFile mf : all) {
            if (!new File(mf.getPath()).exists()) {
                log.info("File missing, removing from library: {}", mf.getPath());
                try {
                    if (mf.getTitle() != null) {
                        affectedTitleIds.add(mf.getTitle().getId());
                    }
                    remove(mf);
                    removed++;
                } catch (Exception e) {
                    log.warn("Failed to remove missing file {}: {}", mf.getPath(), e.getMessage());
                }
            }
        }
        for (Long titleId : affectedTitleIds) {
            try {
                titleRepo.findById(titleId).ifPresent(title -> {
                    List<MediaFile> remaining = mediaFileRepo.findByTitle(title);
                    if (remaining.isEmpty()) {
                        title.setStatus(Title.Status.NOT_AVAILABLE);
                        titleRepo.save(title);
                        log.info("Title '{}' marked NOT_AVAILABLE — no files remaining", title.getTitle());
                    }
                });
            } catch (Exception e) {
                log.warn("Failed to update title {}: {}", titleId, e.getMessage());
            }
        }
        if (removed > 0) log.info("Removed {} missing media files", removed);
    }

    private boolean isVideoFile(File file) {
        return isVideoName(file.getName());
    }

    public static boolean isVideoName(String fileName) {
        String name = fileName.toLowerCase();
        return VIDEO_EXTENSIONS.stream().anyMatch(ext -> name.endsWith("." + ext));
    }

    private void saveScanError(String path, String code, String message) {
        try {
            scanErrorRepo.save(new ScanError(path, code, message));
        } catch (Exception ignored) {}
    }
}
