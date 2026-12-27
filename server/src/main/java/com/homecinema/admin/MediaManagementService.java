package com.homecinema.admin;

import com.homecinema.catalog.CatalogService;
import com.homecinema.catalog.model.Episode;
import com.homecinema.catalog.model.EpisodeRepository;
import com.homecinema.catalog.model.Title;
import com.homecinema.catalog.model.TitleRepository;
import com.homecinema.catalog.provider.MetadataProvider;
import com.homecinema.catalog.provider.TitleMetadata;
import com.homecinema.config.AppProperties;
import com.homecinema.library.scanner.MediaScanner;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** What the admin screen does with video files: list, add, identify and delete them. */
@Slf4j
@Service
public class MediaManagementService {

    private static final int IMPORT_DEPTH = 4;

    private final java.util.concurrent.atomic.AtomicInteger uploads = new java.util.concurrent.atomic.AtomicInteger();

    private final AppProperties props;
    private final MediaFileRepository mediaFileRepo;
    private final TitleRepository titleRepo;
    private final EpisodeRepository episodeRepo;
    private final MetadataProvider metadataProvider;
    private final CatalogService catalogService;
    private final MediaScanner scanner;

    public MediaManagementService(AppProperties props, MediaFileRepository mediaFileRepo,
                                  TitleRepository titleRepo, EpisodeRepository episodeRepo,
                                  MetadataProvider metadataProvider, CatalogService catalogService,
                                  MediaScanner scanner) {
        this.props = props;
        this.mediaFileRepo = mediaFileRepo;
        this.titleRepo = titleRepo;
        this.episodeRepo = episodeRepo;
        this.metadataProvider = metadataProvider;
        this.catalogService = catalogService;
        this.scanner = scanner;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> files() {
        return mediaFileRepo.findAllWithTitle().stream()
                .sorted(Comparator.comparing(MediaFile::getPath, String.CASE_INSENSITIVE_ORDER))
                .map(mf -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    File file = new File(mf.getPath());
                    item.put("id", mf.getId());
                    item.put("name", file.getName());
                    item.put("folder", file.getParent());
                    item.put("size", mf.getFileSize());
                    item.put("durationSec", mf.getDurationSec());
                    item.put("status", mf.getStatus().name());
                    if (mf.getTitle() != null) item.put("titleName", mf.getTitle().getTitle());
                    if (mf.getEpisode() != null) {
                        item.put("season", mf.getEpisode().getSeasonNumber());
                        item.put("episode", mf.getEpisode().getEpisodeNumber());
                    }
                    return item;
                }).toList();
    }

    /** Removes the video from the disk and from the library. */
    public void delete(long id) {
        MediaFile mf = mediaFileRepo.findById(id).orElseThrow(() -> new MediaManagementException("NOT_FOUND"));
        File file = new File(mf.getPath());
        Title title = titleOf(id);
        // Windows refuses to delete read-only files, which some download programs leave behind.
        file.setWritable(true);
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            log.warn("Could not delete {}: {}", file, e.toString());
            throw new MediaManagementException("DELETE_FAILED");
        }
        scanner.remove(mf);
        releaseTitle(title);
        deleteLeftovers(id, file.toPath());
    }

    /** Removes every video of a title: the movie, or all the episodes of a series. */
    public void deleteTitle(long titleId) {
        Title title = titleRepo.findById(titleId).orElseThrow(() -> new MediaManagementException("NOT_FOUND"));
        List<Long> ids = mediaFileRepo.findByTitle(title).stream().map(MediaFile::getId).toList();
        if (ids.isEmpty()) throw new MediaManagementException("NOT_FOUND");
        ids.forEach(this::delete);
    }

    /** Subtitles of a deleted video, and its show folder once nothing is left in it. */
    private void deleteLeftovers(long id, Path video) {
        Path folder = video.toAbsolutePath().normalize().getParent();
        String name = video.getFileName().toString();
        String base = name.substring(0, Math.max(name.lastIndexOf('.'), 0));
        // "Name.srt" or "Name.es.srt", never the subtitles of a longer file name.
        Pattern sidecar = Pattern.compile(Pattern.quote(base) + "(\\.[A-Za-z]{2,3}([-_][A-Za-z]{2})?)?\\.(srt|vtt|ass|ssa|sub|idx)",
                Pattern.CASE_INSENSITIVE);
        try {
            if (!base.isEmpty() && Files.isDirectory(folder)) {
                try (Stream<Path> files = Files.list(folder)) {
                    for (Path file : files.filter(f -> sidecar.matcher(f.getFileName().toString()).matches()).toList()) {
                        Files.deleteIfExists(file);
                    }
                }
            }
            // Downloaded subtitles are kept next to the database.
            Path downloaded = Path.of(props.getDatabase().getPath()).toAbsolutePath().getParent()
                    .resolve("subtitles").resolve(String.valueOf(id));
            if (Files.isDirectory(downloaded)) {
                try (Stream<Path> files = Files.list(downloaded)) {
                    for (Path file : files.toList()) Files.delete(file);
                }
                Files.delete(downloaded);
            }
            for (String media : List.of(props.getMedia().getMoviesPath(), props.getMedia().getSeriesPath())) {
                Path root = Path.of(media).toAbsolutePath().normalize();
                // Only folders inside the library ones, never those themselves.
                for (Path empty = folder; empty.startsWith(root) && !empty.equals(root); empty = empty.getParent()) {
                    try (Stream<Path> files = Files.list(empty)) {
                        if (files.findAny().isPresent()) break;
                    }
                    Files.delete(empty);
                }
            }
        } catch (IOException e) {
            // The video is gone, which is what was asked for.
            log.warn("Could not clean up after {}: {}", video, e.toString());
        }
    }

    /** Ties a file to a TMDb title chosen by hand. Season and episode are used for series only. */
    public void identify(long id, String externalId, String type, Integer season, Integer episodeNumber) {
        if (!metadataProvider.isAvailable()) throw new MediaManagementException("NO_KEY");
        MediaFile mf = mediaFileRepo.findById(id).orElseThrow(() -> new MediaManagementException("NOT_FOUND"));
        boolean series = "SERIES".equals(type);
        if (series && (season == null || episodeNumber == null || season < 0 || episodeNumber < 1)) {
            throw new MediaManagementException("EPISODE_REQUIRED");
        }
        String lang = props.getMetadata().getDefaultLanguage();
        TitleMetadata meta = series
                ? metadataProvider.getTvShow(externalId, lang)
                : metadataProvider.getMovie(externalId, lang);
        if (meta == null || meta.getExternalId() == null) throw new MediaManagementException("NOT_FOUND");
        meta.setType(series ? "SERIES" : "MOVIE");

        Title previous = titleOf(id);
        Title title = catalogService.getOrCreateTitle(meta);
        title.setStatus(Title.Status.AVAILABLE);
        titleRepo.save(title);

        Episode episode = null;
        if (series) {
            episode = episodeRepo.findByTitleAndSeasonNumberAndEpisodeNumber(title, season, episodeNumber)
                    .orElseGet(() -> {
                        Episode created = new Episode();
                        created.setTitle(title);
                        created.setSeasonNumber(season);
                        created.setEpisodeNumber(episodeNumber);
                        return episodeRepo.save(created);
                    });
        }
        mf.setTitle(title);
        mf.setEpisode(episode);
        mf.setStatus(MediaFile.Status.AVAILABLE);
        mediaFileRepo.save(mf);
        if (previous != null && !previous.getId().equals(title.getId())) releaseTitle(previous);
    }

    private Title titleOf(long mediaFileId) {
        return mediaFileRepo.findByIdWithDetails(mediaFileId).map(MediaFile::getTitle).orElse(null);
    }

    private void releaseTitle(Title title) {
        if (title != null && mediaFileRepo.findByTitle(title).isEmpty()) {
            title.setStatus(Title.Status.NOT_AVAILABLE);
            titleRepo.save(title);
        }
    }

    // ── Adding videos ────────────────────────────────────────────────────────────

    public boolean isUploading() {
        return uploads.get() > 0;
    }

    public void upload(String kind, String show, String name, InputStream body) {
        Path target = target(kind, show, name);
        Path part = target.resolveSibling(target.getFileName() + ".part");
        uploads.incrementAndGet();
        try {
            Files.createDirectories(target.getParent());
            Files.copy(body, part, StandardCopyOption.REPLACE_EXISTING);
            Files.move(part, target);
        } catch (IOException e) {
            log.warn("Upload of {} failed: {}", target, e.toString());
            throw new MediaManagementException("WRITE_FAILED");
        } finally {
            part.toFile().delete();
            uploads.decrementAndGet();
        }
        scanner.scanAll();
    }

    /** Videos in the import folder (the Downloads folder unless configured). */
    public Map<String, Object> importable() {
        Path root = importRoot();
        List<Map<String, Object>> files = new ArrayList<>();
        if (Files.isDirectory(root)) {
            Set<String> known = new HashSet<>();
            mediaFileRepo.findAll().forEach(mf -> known.add(new File(mf.getPath()).getName() + "|" + mf.getFileSize()));
            try (Stream<Path> paths = Files.find(root, IMPORT_DEPTH,
                    (path, attributes) -> attributes.isRegularFile() && MediaScanner.isVideoName(path.toString()))) {
                paths.sorted().forEach(path -> {
                    long size = path.toFile().length();
                    files.add(Map.of(
                            "path", root.relativize(path).toString().replace('\\', '/'),
                            "size", size,
                            "added", known.contains(path.getFileName() + "|" + size)));
                });
            } catch (IOException | UncheckedIOException e) {
                log.warn("Could not read {}: {}", root, e.toString());
            }
        }
        return Map.of("folder", root.toString(), "files", files);
    }

    /** Adds files from the import folder. A hard link takes no extra space and leaves the original alone. */
    public void importFiles(List<String> paths, String kind, String show) {
        Path root = importRoot();
        if (paths == null || paths.isEmpty()) throw new MediaManagementException("NOT_FOUND");
        for (String relative : paths) {
            Path source = root.resolve(relative).normalize();
            if (!source.startsWith(root) || !Files.isRegularFile(source)) {
                throw new MediaManagementException("NOT_FOUND");
            }
            Path target = target(kind, show, source.getFileName().toString());
            try {
                Files.createDirectories(target.getParent());
                try {
                    Files.createLink(target, source);
                } catch (IOException | UnsupportedOperationException differentDrive) {
                    Path part = target.resolveSibling(target.getFileName() + ".part");
                    Files.copy(source, part, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(part, target);
                }
            } catch (IOException e) {
                log.warn("Import of {} failed: {}", source, e.toString());
                throw new MediaManagementException("WRITE_FAILED");
            }
        }
        scanner.scanAll();
    }

    private Path importRoot() {
        return Path.of(props.getMedia().getImportPath()).toAbsolutePath().normalize();
    }

    private Path target(String kind, String show, String name) {
        boolean series = "series".equals(kind);
        if (!series && !"movie".equals(kind)) throw new MediaManagementException("BAD_NAME");
        String fileName = safeName(name);
        if (!MediaScanner.isVideoName(fileName)) throw new MediaManagementException("NOT_VIDEO");
        Path folder = Path.of(series ? props.getMedia().getSeriesPath() : props.getMedia().getMoviesPath())
                .toAbsolutePath().normalize();
        if (series) {
            if (show == null || show.isBlank()) throw new MediaManagementException("SHOW_REQUIRED");
            folder = folder.resolve(safeName(show));
        }
        Path target = folder.resolve(fileName);
        if (Files.exists(target)) throw new MediaManagementException("EXISTS");
        return target;
    }

    /** A single path element: no separators, no characters Windows rejects, no leading dots. */
    static String safeName(String name) {
        String safe = name == null ? "" : name
                .replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ")
                .replaceAll("\\s+", " ")
                .strip()
                .replaceAll("^[. ]+|[. ]+$", "")
                .strip();
        if (safe.isEmpty()) throw new MediaManagementException("BAD_NAME");
        return safe;
    }
}
