package com.homecinema.library.matcher;

import com.homecinema.catalog.CatalogService;
import com.homecinema.catalog.model.Episode;
import com.homecinema.catalog.model.EpisodeRepository;
import com.homecinema.catalog.model.Title;
import com.homecinema.catalog.model.TitleRepository;
import com.homecinema.catalog.provider.MetadataProvider;
import com.homecinema.catalog.provider.SearchResult;
import com.homecinema.catalog.provider.TitleMetadata;
import com.homecinema.config.AppProperties;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.requests.model.Request;
import com.homecinema.requests.model.RequestRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class FileMatcherService {

    // ── Season + episode patterns (tried in order) ──────────────────────────────

    // Blue.Bloods.S06E01 / Blue_Bloods_s6e01 / Blue Bloods - S06E01
    private static final Pattern P_SxEx = Pattern.compile(
            "^(.+?)[. _-]+[Ss](\\d{1,2})[Ee](\\d{1,2})", Pattern.CASE_INSENSITIVE);

    // Blue Bloods 6x01 / 06x01
    private static final Pattern P_NxNN = Pattern.compile(
            "^(.+?)[. _-]+(\\d{1,2})x(\\d{2})", Pattern.CASE_INSENSITIVE);

    // Blue Bloods Season 6 Episode 1 / Season 06 Ep 01
    private static final Pattern P_SEASON_EPISODE = Pattern.compile(
            "^(.+?)[. _-]+[Ss]easons?[. _]*(\\d{1,2})[. _-]+[Ee]p(?:isodes?)?[. _]*(\\d{1,2})",
            Pattern.CASE_INSENSITIVE);

    // Blue Bloods - 606 (SSEE compact, season 1-9 only)
    private static final Pattern P_COMPACT_SEE = Pattern.compile(
            "^(.+?)[. _-]+(\\d)(\\d{2})(?:[. _-]|$)", Pattern.CASE_INSENSITIVE);

    // Filename has ONLY episode info (e.g. "S06E01 Episode Title" or "606 Title")
    // Show name comes from folder. Tried when nothing else matches.
    private static final Pattern P_BARE_SxEx = Pattern.compile(
            "^[Ss](\\d{1,2})[Ee](\\d{1,2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_BARE_COMPACT = Pattern.compile(
            "^(\\d)(\\d{2})[. _-]");

    // ── Season number in folder name ─────────────────────────────────────────────

    // "Blue Bloods Season 6" / "Blue Bloods S06" / "Blue Bloods 06"
    private static final Pattern P_FOLDER_SEASON_WORD = Pattern.compile(
            "^(.+?)[. _-]+[Ss]easons?[. _]*(\\d{1,2})\\s*$", Pattern.CASE_INSENSITIVE);
    // "Blue Bloods 06" (just a number at the end — may be season)
    private static final Pattern P_FOLDER_SEASON_NUM = Pattern.compile(
            "^(.+?)[. _-]+(\\d{1,2})\\s*$");

    // Greedy on purpose: in "Blade Runner 2049 (2017)" the release year is the last one.
    // ── Movie year ───────────────────────────────────────────────────────────────
    private static final Pattern P_YEAR = Pattern.compile(
            "^(.+)[. _(\\[]+((19|20)\\d{2})[). \\]_]");

    // ── Quality tags to strip ────────────────────────────────────────────────────
    private static final Pattern QUALITY_TAGS = Pattern.compile(
            "(?i)[. _(\\[]*(?:720p|1080p|2160p|4k|UHD|BluRay|BDRip|BRRip|DVDRip|HDTV|WEBRip|WEB-DL|WEB|" +
            "AMZN|NF|HMAX|x264|x265|H\\.?264|H\\.?265|HEVC|AVC|AAC|AC3|DTS|DD5|Atmos|TrueHD|" +
            "REMUX|EXTENDED|UNRATED|PROPER|REPACK|REMASTERED|YIFY|YTS|RARBG|" +
            "HDR|SDR|DoVi|HDR10|10bit|8bit)[. _(\\[).\\]]*.*$");

    private final MediaFileRepository mediaFileRepo;
    private final TitleRepository titleRepo;
    private final EpisodeRepository episodeRepo;
    private final MetadataProvider metadataProvider;
    private final CatalogService catalogService;
    private final RequestRepository requestRepo;
    private final AppProperties props;

    public FileMatcherService(MediaFileRepository mediaFileRepo, TitleRepository titleRepo,
                              EpisodeRepository episodeRepo, MetadataProvider metadataProvider,
                              CatalogService catalogService, RequestRepository requestRepo,
                              AppProperties props) {
        this.mediaFileRepo = mediaFileRepo;
        this.titleRepo = titleRepo;
        this.episodeRepo = episodeRepo;
        this.metadataProvider = metadataProvider;
        this.catalogService = catalogService;
        this.requestRepo = requestRepo;
        this.props = props;
    }

    @Scheduled(fixedDelay = 120_000, initialDelay = 90_000)
    public void matchPendingFiles() {
        if (!metadataProvider.isAvailable()) return;
        List<MediaFile> pending = mediaFileRepo.findByTitleIsNullAndStatus(MediaFile.Status.UNMATCHED);
        if (pending.isEmpty()) return;
        log.info("Matching {} unmatched files against TMDb...", pending.size());
        int matched = 0;
        for (MediaFile mf : pending) {
            try {
                if (matchFile(mf)) matched++;
            } catch (Exception e) {
                log.warn("Could not match '{}': {}", new File(mf.getPath()).getName(), e.getMessage());
            }
        }
        log.info("File matching: {}/{} matched", matched, pending.size());
    }

    public void matchAll() {
        matchPendingFiles();
    }

    public boolean matchFile(MediaFile mf) {
        String filename = new File(mf.getPath()).getName();
        String baseName = stripExtension(filename);
        String lang = props.getMetadata().getDefaultLanguage();

        ParsedFilename parsed = parseFilename(baseName, mf.getPath());
        log.debug("Parsed '{}' → title='{}' series={} S{}E{} year={}",
                filename, parsed.getTitle(), parsed.isSeries(),
                parsed.getSeason(), parsed.getEpisode(), parsed.getYear());

        if (parsed.isSeries()) {
            return matchSeries(mf, parsed, lang);
        } else {
            return matchMovie(mf, parsed, lang);
        }
    }

    // ── Matching ─────────────────────────────────────────────────────────────────

    private boolean matchSeries(MediaFile mf, ParsedFilename parsed, String lang) {
        SearchResult result = metadataProvider.search(parsed.getTitle(), "tv", lang);
        if (result == null || result.getResults() == null || result.getResults().isEmpty()) {
            log.debug("No TMDb TV match for: '{}'", parsed.getTitle());
            return false;
        }
        TitleMetadata best = result.getResults().get(0);
        Title title = catalogService.getOrCreateTitle(best);
        markAvailable(title);

        Episode episode = null;
        if (parsed.getSeason() > 0 && parsed.getEpisode() > 0) {
            Optional<Episode> existing = episodeRepo.findByTitleAndSeasonNumberAndEpisodeNumber(
                    title, parsed.getSeason(), parsed.getEpisode());
            if (existing.isPresent()) {
                episode = existing.get();
            } else {
                Episode ep = new Episode();
                ep.setTitle(title);
                ep.setSeasonNumber(parsed.getSeason());
                ep.setEpisodeNumber(parsed.getEpisode());
                episode = episodeRepo.save(ep);
            }
        }

        mf.setTitle(title);
        mf.setEpisode(episode);
        mf.setStatus(MediaFile.Status.AVAILABLE);
        mediaFileRepo.save(mf);

        log.info("Matched [series] '{}' → '{}' S{}E{}",
                new File(mf.getPath()).getName(), title.getTitle(),
                parsed.getSeason(), parsed.getEpisode());
        return true;
    }

    private boolean matchMovie(MediaFile mf, ParsedFilename parsed, String lang) {
        SearchResult result = metadataProvider.search(parsed.getTitle(), "movie", lang);
        if (result == null || result.getResults() == null || result.getResults().isEmpty()) {
            log.debug("No TMDb movie match for: '{}'", parsed.getTitle());
            return false;
        }

        TitleMetadata best = bestMovie(result.getResults(), parsed);

        Title title = catalogService.getOrCreateTitle(best);
        markAvailable(title);

        mf.setTitle(title);
        mf.setStatus(MediaFile.Status.AVAILABLE);
        mediaFileRepo.save(mf);

        log.info("Matched [movie] '{}' → '{}' ({})",
                new File(mf.getPath()).getName(), title.getTitle(), title.getReleaseDate());
        return true;
    }

    /** The first result of the right year, preferring one whose title is exactly the file's. */
    static TitleMetadata bestMovie(List<TitleMetadata> results, ParsedFilename parsed) {
        List<TitleMetadata> sameYear = results;
        if (parsed.getYear() > 0) {
            String year = String.valueOf(parsed.getYear());
            sameYear = results.stream()
                    .filter(m -> m.getReleaseDate() != null && m.getReleaseDate().startsWith(year))
                    .toList();
            if (sameYear.isEmpty()) sameYear = results;
        }
        return sameYear.stream()
                .filter(m -> parsed.getTitle().equalsIgnoreCase(m.getTitle())
                        || parsed.getTitle().equalsIgnoreCase(m.getOriginalTitle()))
                .findFirst().orElse(sameYear.get(0));
    }

    // ── Filename parsing ──────────────────────────────────────────────────────────

    ParsedFilename parseFilename(String baseName, String fullPath) {
        // 1. SxxExx — most common: "Blue.Bloods.S06E01"
        Matcher m = P_SxEx.matcher(baseName);
        if (m.find()) return series(m.group(1), m.group(2), m.group(3));

        // 2. Season N Episode N — "Blue Bloods Season 6 Episode 1"
        m = P_SEASON_EPISODE.matcher(baseName);
        if (m.find()) return series(m.group(1), m.group(2), m.group(3));

        // 3. NxNN — "Blue Bloods 6x01"
        m = P_NxNN.matcher(baseName);
        if (m.find()) return series(m.group(1), m.group(2), m.group(3));

        // 4. Compact SEE — "Blue Bloods 601". Only under series/: films like "Agent 327" have numbers too.
        m = P_COMPACT_SEE.matcher(baseName);
        if (fullPath.replace('\\', '/').toLowerCase().contains("/series/") && m.find()) {
            return series(m.group(1), m.group(2), m.group(3));
        }

        // 5. Bare episode at start of filename — show name comes from folder hierarchy
        m = P_BARE_SxEx.matcher(baseName);
        if (m.find()) {
            String showName = showNameFromPath(fullPath);
            if (!showName.isEmpty())
                return new ParsedFilename(showName, true, parseInt(m.group(1)), parseInt(m.group(2)), 0);
        }

        m = P_BARE_COMPACT.matcher(baseName);
        if (m.find()) {
            String showName = showNameFromPath(fullPath);
            if (!showName.isEmpty())
                return new ParsedFilename(showName, true, parseInt(m.group(1)), parseInt(m.group(2)), 0);
        }

        // 6. In-series folder → treat as series even without S/E in filename
        String seriesFolderMatch = trySeriesFolder(fullPath, baseName);
        if (seriesFolderMatch != null) return new ParsedFilename(seriesFolderMatch, true, 0, 0, 0);

        // 7. Detect series path
        boolean inSeriesDir = fullPath.replace('\\', '/').toLowerCase().contains("/series/");

        // 8. Movie with year
        m = P_YEAR.matcher(baseName);
        if (m.find()) {
            int year = parseInt(m.group(2));
            return new ParsedFilename(cleanTitle(m.group(1)), inSeriesDir, 0, 0, year);
        }

        // 9. Fallback: strip quality tags and use full name
        String stripped = QUALITY_TAGS.matcher(baseName).replaceFirst("").trim();
        return new ParsedFilename(cleanTitle(stripped.isEmpty() ? baseName : stripped), inSeriesDir, 0, 0, 0);
    }

    /**
     * Walk up the path looking for the show name.
     * Handles:
     *   series/Blue Bloods/S06E01.mkv          → "Blue Bloods"  (folder under series/)
     *   series/Blue Bloods Season 6/S06E01.mkv  → "Blue Bloods"  (season-numbered folder)
     *   series/Blue Bloods/Season 6/S06E01.mkv  → "Blue Bloods"  (subfolder, grandparent)
     */
    private String showNameFromPath(String fullPath) {
        File f = new File(fullPath).getParentFile();
        File prev = null;
        while (f != null) {
            String folderName = f.getName();
            // Folder named "series" or "Series" → the child folder is the show name
            if (folderName.equalsIgnoreCase("series") && prev != null) {
                return cleanTitle(prev.getName());
            }
            // Folder like "Blue Bloods Season 06" or "Blue Bloods S06"
            Matcher m = P_FOLDER_SEASON_WORD.matcher(folderName);
            if (m.matches()) return cleanTitle(m.group(1));
            // Folder like "Blue Bloods 06"
            m = P_FOLDER_SEASON_NUM.matcher(folderName);
            if (m.matches()) return cleanTitle(m.group(1));
            prev = f;
            f = f.getParentFile();
        }
        return "";
    }

    /**
     * Check parent folder. If it looks like a season folder for a show,
     * return the show name (for files whose own name doesn't encode series info).
     */
    private String trySeriesFolder(String fullPath, String baseName) {
        File parent = new File(fullPath).getParentFile();
        if (parent == null) return null;
        String folderName = parent.getName();

        Matcher m = P_FOLDER_SEASON_WORD.matcher(folderName);
        if (m.matches()) return cleanTitle(m.group(1));

        m = P_FOLDER_SEASON_NUM.matcher(folderName);
        if (m.matches()) {
            // Only accept if there's a grandparent that looks like the show root
            File grandParent = parent.getParentFile();
            if (grandParent != null) return cleanTitle(m.group(1));
        }

        // Parent folder IS the show name and grandparent path contains /series/
        String normPath = fullPath.replace('\\', '/').toLowerCase();
        if (normPath.contains("/series/")) return null; // already handled above
        return null;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────────

    private ParsedFilename series(String rawTitle, String season, String episode) {
        return new ParsedFilename(cleanTitle(rawTitle), true, parseInt(season), parseInt(episode), 0);
    }

    private String cleanTitle(String raw) {
        return raw.replaceAll("[._]", " ")
                  .replaceAll("\\s*-\\s*$", "")   // trailing dash
                  .replaceAll("\\s+", " ")
                  .trim();
    }

    private String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private int parseInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; }
    }

    private void markAvailable(Title title) {
        if (title.getStatus() != Title.Status.AVAILABLE) {
            boolean wasRequested = title.getStatus() == Title.Status.REQUESTED;
            title.setStatus(Title.Status.AVAILABLE);
            titleRepo.save(title);
            if (wasRequested) {
                requestRepo.findByTitleAndStatus(title, Request.Status.PENDING).forEach(r -> {
                    r.setStatus(Request.Status.FULFILLED);
                    r.setFulfilledAt(LocalDateTime.now());
                    requestRepo.save(r);
                });
                log.info("Auto-fulfilled requests for '{}'", title.getTitle());
            }
        }
    }

    // ── Value holder ─────────────────────────────────────────────────────────────

    static class ParsedFilename {
        private final String title;
        private final boolean series;
        private final int season;
        private final int episode;
        private final int year;

        ParsedFilename(String title, boolean series, int season, int episode, int year) {
            this.title = title;
            this.series = series;
            this.season = season;
            this.episode = episode;
            this.year = year;
        }

        String getTitle()  { return title; }
        boolean isSeries() { return series; }
        int getSeason()    { return season; }
        int getEpisode()   { return episode; }
        int getYear()      { return year; }
    }
}
