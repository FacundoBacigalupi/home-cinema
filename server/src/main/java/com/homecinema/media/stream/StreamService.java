package com.homecinema.media.stream;

import com.homecinema.admin.ScanError;
import com.homecinema.admin.ScanErrorRepository;
import com.homecinema.config.AppProperties;
import com.homecinema.media.ffmpeg.Executables;
import com.homecinema.media.ffmpeg.FfprobeResult;
import com.homecinema.media.ffmpeg.FfprobeService;
import com.homecinema.media.ffmpeg.StreamInfo;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * Turns a video file into HLS while it is being watched.
 *
 * Two modes. "copy" keeps the video as it is and only repackages it, which is fast, so FFmpeg runs once
 * from the start and the playlist grows. "transcode" lists every segment up front and runs FFmpeg from
 * whatever segment the player asks for, so seeking or resuming does not wait for what comes before.
 */
@Slf4j
@Service
public class StreamService {

    /** How far ahead of the running FFmpeg a request may be before it is restarted there. */
    private static final int WAIT_AHEAD_SEGMENTS = 8;
    private static final long SEGMENT_TIMEOUT_MS = 40_000;
    private static final long IDLE_STOP_MS = 120_000;
    private static final long REPLACEABLE_AFTER_MS = 10_000;

    public record Opened(String key, String url, double durationSec, String mode, String quality,
                         List<String> qualities) {}

    public record Status(double availableSec, boolean complete, String errorCode, String errorAt) {}

    private static final class Job {
        Process process;
        int startSegment;
        int head;
        final Deque<String> errors = new ArrayDeque<>();
        volatile boolean stopped;
    }

    private static final class Session {
        String key;
        Long mediaFileId;
        SourceFile source;
        Quality quality;
        boolean copy;
        /** True when the playlist is listed up front instead of being the one FFmpeg writes. */
        boolean vod;
        Path dir;
        Job job;
        volatile long lastAccess = System.currentTimeMillis();
        volatile String errorCode;
        volatile String errorAt;
    }

    private final AppProperties props;
    private final MediaFileRepository mediaFileRepo;
    private final FfprobeService ffprobe;
    private final ScanErrorRepository errorRepo;
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public StreamService(AppProperties props, MediaFileRepository mediaFileRepo, FfprobeService ffprobe,
                         ScanErrorRepository errorRepo) {
        this.props = props;
        this.mediaFileRepo = mediaFileRepo;
        this.ffprobe = ffprobe;
        this.errorRepo = errorRepo;
    }

    private int segmentSec() {
        return props.getStreaming().getSegmentDuration();
    }

    private Path cacheRoot() {
        return Path.of(props.getStreaming().getCachePath()).toAbsolutePath();
    }

    public Opened open(Long mediaFileId, String qualityId) {
        Quality quality = Quality.of(qualityId);
        SourceFile source = read(mediaFileId);
        String key = mediaFileId + "-" + source.fingerprint() + "-" + quality.id;

        Session session = sessions.get(key);
        if (session != null && session.errorCode != null) {
            discard(session);
            session = null;
        }
        if (session == null) {
            session = sessions.computeIfAbsent(key, k -> create(k, mediaFileId, source, quality));
        }
        session.lastAccess = System.currentTimeMillis();
        if (!session.vod) startProgressive(session);
        return new Opened(key, "/hls/" + key + "/master.m3u8", source.durationSec(),
                session.copy ? "copy" : "transcode", quality.id,
                Arrays.stream(Quality.values()).map(q -> q.id).toList());
    }

    private SourceFile read(Long mediaFileId) {
        MediaFile media = mediaFileRepo.findById(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));
        File file = new File(media.getPath());
        if (!file.isFile()) throw new StreamException("FILE_MISSING", 404, "File not found: " + file);
        long size = file.length();
        if (System.currentTimeMillis() - file.lastModified() < 5_000) {
            sleep(1_500);
            if (file.length() != size) {
                throw new StreamException("FILE_COPYING", 409, "The file is still being copied");
            }
        }
        try {
            FfprobeResult probe = ffprobe.probe(media.getPath());
            List<SourceFile.Audio> audio = probe.getStreams().stream()
                    .filter(s -> "audio".equals(s.getCodecType()))
                    .map(s -> new SourceFile.Audio(s.getLanguage(), s.getTitle()))
                    .toList();
            String pixelFormat = probe.getStreams().stream()
                    .filter(s -> "video".equals(s.getCodecType()))
                    .map(StreamInfo::getPixelFormat).findFirst().orElse(null);
            if (probe.getVideoCodec() == null) {
                throw new StreamException("FILE_DAMAGED", 422, "No video stream in " + file);
            }
            return new SourceFile(media.getPath(), size, file.lastModified(), probe.getDurationSeconds(),
                    probe.getVideoCodec(), pixelFormat, audio);
        } catch (StreamException e) {
            throw e;
        } catch (Exception e) {
            report(media.getPath(), "PROBE_FAILED", e.getMessage());
            throw new StreamException("FILE_DAMAGED", 422, "Could not read the file: " + e.getMessage());
        }
    }

    private Session create(String key, Long mediaFileId, SourceFile source, Quality quality) {
        Session s = new Session();
        s.key = key;
        s.mediaFileId = mediaFileId;
        s.source = source;
        s.quality = quality;
        s.copy = quality == Quality.AUTO && source.browserCanPlayVideo();
        s.vod = !s.copy && source.durationSec() > 0;
        s.dir = cacheRoot().resolve(key);
        try {
            deleteOtherVersions(mediaFileId, source.fingerprint());
            if (Files.exists(s.dir.resolve("failed"))) deleteRecursive(s.dir);
            for (String rendition : Hls.renditions(source)) Files.createDirectories(s.dir.resolve(rendition));
            Files.writeString(s.dir.resolve("master.m3u8"), Hls.masterPlaylist(source, quality));
        } catch (IOException e) {
            throw new StreamException("CACHE_UNWRITABLE", 500, "Cannot write the cache: " + e.getMessage());
        }
        return s;
    }

    public Path master(String key) {
        return session(key).dir.resolve("master.m3u8");
    }

    public String playlist(String key, String rendition) {
        Session s = session(key);
        checkRendition(s, rendition);
        if (s.vod) return Hls.vodPlaylist(s.source.durationSec(), segmentSec());

        Path file = s.dir.resolve(rendition).resolve("ff.m3u8");
        startProgressive(s);
        long deadline = System.currentTimeMillis() + SEGMENT_TIMEOUT_MS;
        while (true) {
            try {
                if (Files.exists(file)) {
                    String text = Files.readString(file);
                    if (text.contains("#EXTINF")) return text;
                }
            } catch (IOException e) {
                // FFmpeg is replacing the file right now; try again.
            }
            if (s.errorCode != null) throw new StreamException(s.errorCode, 422, "Conversion failed");
            if (System.currentTimeMillis() > deadline) {
                throw new StreamException("TIMEOUT", 503, "FFmpeg is taking too long");
            }
            sleep(150);
        }
    }

    public Path segment(String key, String rendition, int index) {
        Session s = session(key);
        checkRendition(s, rendition);
        Path file = s.dir.resolve(rendition).resolve(String.format("seg_%06d.ts", index));
        if (Files.exists(file)) return file;
        if (!s.vod) throw new NoSuchElementException("Segment not found");
        if (index < 0 || index >= Hls.segmentCount(s.source.durationSec(), segmentSec())) {
            throw new NoSuchElementException("Segment out of range");
        }

        Job job;
        synchronized (s) {
            if (Files.exists(file)) return file;
            if (!covers(s, s.job, index)) start(s, index);
            job = s.job;
        }
        long deadline = System.currentTimeMillis() + SEGMENT_TIMEOUT_MS;
        while (System.currentTimeMillis() < deadline) {
            s.lastAccess = System.currentTimeMillis();
            if (Files.exists(file)) return file;
            synchronized (s) {
                // The player jumped somewhere else: this request is no longer the one to serve.
                if (s.job != job) throw new StreamException("SUPERSEDED", 503, "Playback moved");
            }
            if (!job.process.isAlive()) {
                sleep(200);
                if (Files.exists(file)) return file;
                boolean nearEnd = (index + 2.0) * segmentSec() >= s.source.durationSec();
                if (!nearEnd || s.errorCode != null) {
                    fail(s, "FILE_DAMAGED", (double) index * segmentSec(), job);
                    throw new StreamException("FILE_DAMAGED", 422, "The video could not be converted here");
                }
                throw new NoSuchElementException("Past the end of the video");
            }
            sleep(100);
        }
        throw new StreamException("TIMEOUT", 503, "FFmpeg is taking too long");
    }

    public Status status(String key) {
        Session s = session(key);
        double duration = s.source.durationSec();
        boolean complete = Files.exists(s.dir.resolve("complete"));
        double available = duration;
        if (!s.vod && !complete) {
            try {
                Path playlist = s.dir.resolve("v").resolve("ff.m3u8");
                available = Files.exists(playlist) ? Hls.playlistSeconds(Files.readString(playlist)) : 0;
            } catch (IOException e) {
                available = 0;
            }
        }
        return new Status(available, complete, s.errorCode, s.errorAt);
    }

    private Session session(String key) {
        Session s = sessions.get(key);
        if (s == null) {
            // After a server restart an open player still asks for the old address.
            String[] parts = key.split("-");
            if (parts.length != 3 || !parts[0].matches("\\d+")) throw new NoSuchElementException("Unknown stream");
            Opened opened = open(Long.parseLong(parts[0]), parts[2]);
            if (!opened.key().equals(key)) throw new StreamException("FILE_CHANGED", 410, "The file has changed");
            s = sessions.get(key);
        }
        s.lastAccess = System.currentTimeMillis();
        return s;
    }

    private void checkRendition(Session s, String rendition) {
        if (!Hls.renditions(s.source).contains(rendition)) throw new NoSuchElementException("Unknown rendition");
    }

    private boolean covers(Session s, Job job, int index) {
        if (job == null || !job.process.isAlive() || index < job.startSegment) return false;
        while (Files.exists(s.dir.resolve("v").resolve(String.format("seg_%06d.ts", job.head)))) job.head++;
        return index <= job.head + WAIT_AHEAD_SEGMENTS;
    }

    private void startProgressive(Session s) {
        synchronized (s) {
            if (Files.exists(s.dir.resolve("complete")) || s.errorCode != null) return;
            if (s.job != null && s.job.process.isAlive()) return;
            start(s, 0);
        }
    }

    /** Caller holds the session lock. */
    private void start(Session s, int startSegment) {
        stop(s);
        makeRoom(s);
        String ffmpeg = Executables.resolve(props.getFfmpeg().getFfmpegPath());
        List<String> command = Hls.command(ffmpeg, s.source, s.quality, s.copy, startSegment, segmentSec(),
                s.dir.toString().replace('\\', '/'));
        Job job = new Job();
        job.startSegment = startSegment;
        job.head = startSegment;
        try {
            job.process = new ProcessBuilder(command)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            report(s.source.path(), "FFMPEG_MISSING", e.getMessage());
            throw new StreamException("FFMPEG_MISSING", 500, "Could not run FFmpeg at " + ffmpeg);
        }
        s.job = job;
        log.info("Converting {} ({}, {}) from segment {}", s.key, s.copy ? "copy" : "transcode",
                s.quality.id, startSegment);
        Thread watcher = new Thread(() -> watch(s, job), "ffmpeg-" + s.key);
        watcher.setDaemon(true);
        watcher.start();
    }

    /** Keeps the last lines FFmpeg printed and checks the result when it ends. */
    private void watch(Session s, Job job) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(job.process.getErrorStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                synchronized (job.errors) {
                    job.errors.add(line);
                    if (job.errors.size() > 25) job.errors.removeFirst();
                }
            }
            int exit = job.process.waitFor();
            if (job.stopped) return;
            if (exit != 0) {
                fail(s, "CONVERSION_FAILED", (double) job.head * segmentSec(), job);
                return;
            }
            Path playlist = s.dir.resolve("v").resolve("ff.m3u8");
            double produced = (double) job.startSegment * segmentSec()
                    + (Files.exists(playlist) ? Hls.playlistSeconds(Files.readString(playlist)) : 0);
            if (!Hls.reachesEnd(produced, s.source.durationSec())) {
                fail(s, "FILE_DAMAGED", produced, job);
            } else if (job.startSegment == 0) {
                Files.writeString(s.dir.resolve("complete"), "");
                log.info("Converted {} completely", s.key);
            }
            trimCache();
        } catch (IOException e) {
            if (!job.stopped) log.warn("Lost contact with FFmpeg for {}: {}", s.key, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void fail(Session s, String code, double atSec, Job job) {
        if (s.errorCode != null) return;
        s.errorAt = Hls.clock(atSec);
        s.errorCode = code;
        String output;
        synchronized (job.errors) {
            output = String.join("\n", job.errors);
        }
        log.error("{} at {} for {}:\n{}", code, s.errorAt, s.source.path(), output);
        report(s.source.path(), code, "Stops at " + s.errorAt + " of " + Hls.clock(s.source.durationSec())
                + (output.isBlank() ? "" : "\n" + output));
        try {
            Files.writeString(s.dir.resolve("failed"), "");
        } catch (IOException e) {
            log.warn("Could not mark {} as failed: {}", s.key, e.getMessage());
        }
    }

    private void report(String path, String code, String message) {
        try {
            // Reopening a damaged file fails the same way; one open entry per problem is enough.
            if (errorRepo.existsByPathAndErrorCodeAndResolvedFalse(path, code)) return;
            errorRepo.save(new ScanError(path, code, message));
        } catch (Exception e) {
            log.warn("Could not record the error for {}: {}", path, e.getMessage());
        }
    }

    /**
     * Stops the least used conversion when the limit is reached. Copying barely uses the CPU, so only
     * videos that are being re-encoded count.
     */
    private void makeRoom(Session wanted) {
        if (wanted.copy) return;
        List<Session> running = sessions.values().stream()
                .filter(s -> s != wanted && !s.copy && s.job != null && s.job.process.isAlive())
                .sorted(Comparator.comparingLong(s -> s.lastAccess))
                .toList();
        if (running.size() < Math.max(1, props.getStreaming().getMaxTranscodes())) return;
        Session oldest = running.get(0);
        if (System.currentTimeMillis() - oldest.lastAccess < REPLACEABLE_AFTER_MS) {
            throw new StreamException("SERVER_BUSY", 503, "Too many videos are being converted");
        }
        // Not locking the other session: two sessions locking each other could deadlock.
        stop(oldest);
    }

    private void stop(Session s) {
        Job job = s.job;
        if (job == null || !job.process.isAlive()) return;
        job.stopped = true;
        job.process.destroy();
        try {
            if (!job.process.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)) job.process.destroyForcibly().waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void discard(Session s) {
        stop(s);
        sessions.remove(s.key);
        deleteRecursive(s.dir);
    }

    /** A player asked for video in the last minutes: paused ones count too. */
    public boolean isBeingWatched() {
        long limit = System.currentTimeMillis() - 5 * 60_000;
        return sessions.values().stream().anyMatch(s -> s.lastAccess > limit);
    }

    @Scheduled(fixedDelay = 15_000)
    public void stopIdle() {
        long limit = System.currentTimeMillis() - IDLE_STOP_MS;
        sessions.values().stream().filter(s -> s.lastAccess < limit).forEach(this::stop);
    }

    /** Stops and forgets everything cached for a media file. */
    public void forget(Long mediaFileId) {
        sessions.values().stream().filter(s -> s.mediaFileId.equals(mediaFileId)).toList().forEach(this::discard);
        for (File dir : cacheDirs()) {
            if (dir.getName().startsWith(mediaFileId + "-")) deleteRecursive(dir.toPath());
        }
    }

    public int clearCache() {
        List.copyOf(sessions.values()).forEach(this::discard);
        File[] dirs = cacheDirs();
        for (File dir : dirs) deleteRecursive(dir.toPath());
        return dirs.length;
    }

    /** Deletes the least recently used videos until the cache fits the configured size. */
    public synchronized void trimCache() {
        long limit = (long) (props.getStreaming().getMaxCacheGb() * 1024 * 1024 * 1024);
        if (limit <= 0) return;
        Map<File, Long> sizes = new HashMap<>();
        for (File dir : cacheDirs()) sizes.put(dir, size(dir.toPath()));
        long total = sizes.values().stream().mapToLong(Long::longValue).sum();
        List<File> oldestFirst = sizes.keySet().stream().sorted(Comparator.comparingLong(this::lastUsed)).toList();
        for (File dir : oldestFirst) {
            if (total <= limit) return;
            Session s = sessions.get(dir.getName());
            if (s != null && System.currentTimeMillis() - s.lastAccess < IDLE_STOP_MS) continue;
            if (s != null) discard(s);
            else deleteRecursive(dir.toPath());
            total -= sizes.get(dir);
            log.info("Removed {} from the cache to stay under {} GB", dir.getName(),
                    props.getStreaming().getMaxCacheGb());
        }
    }

    private long lastUsed(File dir) {
        Session s = sessions.get(dir.getName());
        return s != null ? s.lastAccess : dir.lastModified();
    }

    /** Stream folders are named id-fingerprint-quality; other folders in the cache are left alone. */
    private File[] cacheDirs() {
        File[] dirs = cacheRoot().toFile().listFiles(f -> f.isDirectory() && f.getName().matches("\\d+-.+"));
        return dirs != null ? dirs : new File[0];
    }

    private void deleteOtherVersions(Long mediaFileId, String fingerprint) {
        for (File dir : cacheDirs()) {
            String name = dir.getName();
            if (name.startsWith(mediaFileId + "-") && !name.startsWith(mediaFileId + "-" + fingerprint + "-")) {
                Session s = sessions.get(name);
                if (s != null) discard(s);
                else deleteRecursive(dir.toPath());
            }
        }
    }

    private static long size(Path dir) {
        try (Stream<Path> files = Files.walk(dir)) {
            return files.mapToLong(p -> p.toFile().isFile() ? p.toFile().length() : 0).sum();
        } catch (IOException e) {
            return 0;
        }
    }

    public static void deleteRecursive(Path dir) {
        if (!Files.exists(dir)) return;
        try (Stream<Path> files = Files.walk(dir)) {
            files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", dir, e.getMessage());
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StreamException("TIMEOUT", 503, "Interrupted");
        }
    }

    @PreDestroy
    public void shutdown() {
        sessions.values().forEach(this::stop);
    }
}
