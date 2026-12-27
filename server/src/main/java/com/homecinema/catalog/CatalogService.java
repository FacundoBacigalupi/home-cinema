package com.homecinema.catalog;

import com.homecinema.catalog.model.*;
import com.homecinema.catalog.provider.MetadataProvider;
import com.homecinema.catalog.provider.TitleMetadata;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class CatalogService {

    private final TitleRepository titleRepo;
    private final GenreRepository genreRepo;
    private final MediaFileRepository mediaFileRepo;
    private final MetadataProvider metadataProvider;

    public CatalogService(TitleRepository titleRepo, GenreRepository genreRepo,
                          MediaFileRepository mediaFileRepo, MetadataProvider metadataProvider) {
        this.titleRepo = titleRepo;
        this.genreRepo = genreRepo;
        this.mediaFileRepo = mediaFileRepo;
        this.metadataProvider = metadataProvider;
    }

    public Map<String, Object> getHomeSections(String lang, int limit) {
        Map<String, Object> home = new LinkedHashMap<>();

        // Continue watching is handled by PlaybackService
        home.put("recentlyAdded", titleRepo.findRecentlyAvailable(PageRequest.of(0, limit))
                .stream().map(this::toCard).toList());
        home.put("availableMovies", titleRepo.findPopularByType(Title.Type.MOVIE, PageRequest.of(0, limit))
                .stream().filter(t -> t.getStatus() == Title.Status.AVAILABLE).map(this::toCard).toList());
        home.put("availableSeries", titleRepo.findPopularByType(Title.Type.SERIES, PageRequest.of(0, limit))
                .stream().filter(t -> t.getStatus() == Title.Status.AVAILABLE).map(this::toCard).toList());
        home.put("requestedByUsers", titleRepo.findByStatusIn(
                List.of(Title.Status.REQUESTED), PageRequest.of(0, limit))
                .stream().map(this::toCard).toList());

        if (metadataProvider.isAvailable()) {
            // Fetch all external rows in parallel — each row is independent
            Map<String, CompletableFuture<List<Object>>> futures = new LinkedHashMap<>();
            futures.put("newMovies",      async(() -> multiPage("movie", lang, limit, (t, l, p) -> metadataProvider.getNew(t, l, p))));
            futures.put("newSeries",      async(() -> multiPage("tv",    lang, limit, (t, l, p) -> metadataProvider.getNew(t, l, p))));
            futures.put("popularMovies",  async(() -> multiPage("movie", lang, limit, (t, l, p) -> metadataProvider.getPopular(t, l, p))));
            futures.put("popularSeries",  async(() -> multiPage("tv",    lang, limit, (t, l, p) -> metadataProvider.getPopular(t, l, p))));
            futures.put("trendingMovies", async(() -> multiPage("movie", lang, limit, (t, l, p) -> metadataProvider.getTrending(t, l, p))));
            futures.put("trendingSeries", async(() -> multiPage("tv",    lang, limit, (t, l, p) -> metadataProvider.getTrending(t, l, p))));
            futures.put("actionMovies",   async(() -> genreRow("movie", "28",  lang, limit)));
            futures.put("comedyMovies",   async(() -> genreRow("movie", "35",  lang, limit)));
            futures.put("scifiMovies",    async(() -> genreRow("movie", "878", lang, limit)));
            futures.put("horrorMovies",   async(() -> genreRow("movie", "27",  lang, limit)));
            futures.put("thrillerMovies", async(() -> genreRow("movie", "53",  lang, limit)));
            futures.put("dramaSeries",    async(() -> genreRow("tv",    "18",  lang, limit)));
            futures.put("animeSeries",    async(() -> genreRow("tv",    "16",  lang, limit)));
            futures.put("crimeSeries",    async(() -> genreRow("tv",    "80",  lang, limit)));
            futures.put("topUruguay",     async(() -> multiPage("movie", lang, limit, (t, l, p) -> metadataProvider.getTopByRegion(t, "UY", l, p))));
            futures.put("topUruguayTv",   async(() -> multiPage("tv",    lang, limit, (t, l, p) -> metadataProvider.getTopByRegion(t, "UY", l, p))));
            futures.put("upcomingMovies", async(() -> multiPage("movie", lang, limit, (t, l, p) -> metadataProvider.getUpcoming(t, l, p))));
            futures.put("upcomingSeries", async(() -> multiPage("tv",    lang, limit, (t, l, p) -> metadataProvider.getUpcoming(t, l, p))));

            // Wait for all (max 12 s total)
            futures.forEach((key, future) -> {
                try {
                    home.put(key, future.get(12, TimeUnit.SECONDS));
                } catch (Exception e) {
                    log.warn("Could not fetch row '{}': {}", key, e.getMessage());
                    home.put(key, List.of());
                }
            });
        }

        return home;
    }

    public List<Map<String, Object>> search(String query, String type, String lang, int page) {
        List<Map<String, Object>> results = new ArrayList<>();

        // Search local library first
        titleRepo.searchByTitle(query, PageRequest.of(page - 1, 20))
                .forEach(t -> results.add(toCard(t)));

        // Search external catalog
        if (metadataProvider.isAvailable() && !query.isBlank()) {
            try {
                metadataProvider.search(query, type, lang).getResults()
                        .stream().limit(20).forEach(m -> results.add(externalToCard(m)));
            } catch (Exception e) {
                log.warn("External search failed: {}", e.getMessage());
            }
        }

        // Deduplicate by externalId
        Map<String, Map<String, Object>> dedup = new LinkedHashMap<>();
        for (Map<String, Object> r : results) {
            String key = r.getOrDefault("provider", "") + "_" + r.getOrDefault("externalId", r.get("id"));
            dedup.put(key.toString(), r);
        }
        return new ArrayList<>(dedup.values());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getTitleDetail(Long id) {
        Title title = titleRepo.findById(id).orElseThrow(() -> new NoSuchElementException("Title not found: " + id));
        Map<String, Object> detail = toCard(title);
        List<MediaFile> files = mediaFileRepo.findByTitle(title);
        detail.put("mediaFiles", files.stream().map(this::toMediaFileCard).toList());
        return detail;
    }

    @Transactional
    public Title getOrCreateTitle(TitleMetadata meta) {
        return titleRepo.findByProviderAndExternalId("tmdb", meta.getExternalId())
                .orElseGet(() -> createTitle(meta));
    }

    @Transactional
    public Title createTitle(TitleMetadata meta) {
        Title t = new Title();
        t.setProvider("tmdb");
        t.setExternalId(meta.getExternalId());
        t.setType("MOVIE".equals(meta.getType()) ? Title.Type.MOVIE : Title.Type.SERIES);
        t.setTitle(meta.getTitle());
        t.setOriginalTitle(meta.getOriginalTitle());
        t.setOverview(meta.getOverview());
        t.setReleaseDate(meta.getReleaseDate());
        t.setPosterPath(meta.getPosterPath());
        t.setBackdropPath(meta.getBackdropPath());
        t.setOriginalLanguage(meta.getOriginalLanguage());
        t.setVoteAverage(meta.getVoteAverage() != null ? meta.getVoteAverage() : 0);
        t.setVoteCount(meta.getVoteCount() != null ? meta.getVoteCount() : 0);
        t.setPopularity(meta.getPopularity() != null ? meta.getPopularity() : 0);
        t.setStatus(Title.Status.NOT_AVAILABLE);
        t.setFetchedAt(LocalDateTime.now());
        return titleRepo.save(t);
    }

    private Map<String, Object> toCard(Title t) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("id", t.getId());
        card.put("provider", t.getProvider());
        card.put("externalId", t.getExternalId());
        card.put("type", t.getType().name());
        card.put("title", t.getTitle());
        card.put("originalTitle", t.getOriginalTitle());
        card.put("overview", t.getOverview());
        card.put("releaseDate", t.getReleaseDate());
        card.put("posterPath", t.getPosterPath());
        card.put("backdropPath", t.getBackdropPath());
        card.put("voteAverage", t.getVoteAverage());
        card.put("status", t.getStatus().name());
        return card;
    }

    private Map<String, Object> externalToCard(TitleMetadata m) {
        // Check if we have this in local DB
        Optional<Title> existing = titleRepo.findByProviderAndExternalId("tmdb", m.getExternalId());
        if (existing.isPresent()) return toCard(existing.get());

        Map<String, Object> card = new LinkedHashMap<>();
        card.put("id", null);
        card.put("provider", "tmdb");
        card.put("externalId", m.getExternalId());
        card.put("type", m.getType());
        card.put("title", m.getTitle());
        card.put("originalTitle", m.getOriginalTitle());
        card.put("overview", m.getOverview());
        card.put("releaseDate", m.getReleaseDate());
        card.put("posterPath", m.getPosterPath());
        card.put("backdropPath", m.getBackdropPath());
        card.put("voteAverage", m.getVoteAverage());
        card.put("status", "NOT_AVAILABLE");
        return card;
    }

    private Map<String, Object> toMediaFileCard(MediaFile mf) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("id", mf.getId());
        card.put("path", mf.getPath());
        card.put("status", mf.getStatus().name());
        card.put("durationSec", mf.getDurationSec());
        card.put("width", mf.getWidth());
        card.put("height", mf.getHeight());
        card.put("videoCodec", mf.getVideoCodec());
        if (mf.getEpisode() != null) {
            Episode ep = mf.getEpisode();
            card.put("seasonNumber", ep.getSeasonNumber());
            card.put("episodeNumber", ep.getEpisodeNumber());
            card.put("episodeTitle", ep.getEpisodeTitle());
        }
        return card;
    }

    private CompletableFuture<List<Object>> async(java.util.function.Supplier<List<Object>> supplier) {
        return CompletableFuture.supplyAsync(supplier);
    }

    @FunctionalInterface
    private interface PageFetcher {
        List<TitleMetadata> fetch(String type, String lang, int page);
    }

    private List<Object> multiPage(String mediaType, String lang, int limit, PageFetcher fetcher) {
        List<Object> result = new ArrayList<>();
        int page = 1;
        while (result.size() < limit) {
            List<TitleMetadata> batch = fetcher.fetch(mediaType, lang, page++);
            if (batch == null || batch.isEmpty()) break;
            batch.stream()
                .map(this::externalToCard)
                .forEach(result::add);
            if (page > 3) break; // max 3 pages to avoid too many API calls
        }
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    private List<Object> genreRow(String mediaType, String genreId, String lang, int limit) {
        List<Object> result = new ArrayList<>();
        int page = 1;
        while (result.size() < limit) {
            List<TitleMetadata> batch = metadataProvider.getByGenre(mediaType, genreId, lang, page++);
            if (batch == null || batch.isEmpty()) break;
            batch.stream()
                .map(this::externalToCard)
                .forEach(result::add);
            if (page > 3) break;
        }
        return result.size() > limit ? result.subList(0, limit) : result;
    }

    public List<Map<String, Object>> getDiscoverSuggestions(String lang, int limit, String mediaType) {
        if (!metadataProvider.isAvailable()) return List.of();
        List<String> types = "movie".equals(mediaType) || "tv".equals(mediaType)
                ? List.of(mediaType) : List.of("movie", "tv");
        // Each page holds 20. TMDb has far fewer pages of well rated series than of movies.
        int pages = (int) Math.ceil(limit / (20.0 * types.size()));
        List<TitleMetadata> all = new ArrayList<>();
        for (String type : types) {
            int last = "movie".equals(type) ? 200 : 55;
            java.util.concurrent.ThreadLocalRandom.current().ints(1, last + 1).distinct().limit(pages)
                    .forEach(page -> all.addAll(metadataProvider.getDiscover(type, lang, page)));
        }
        java.util.Collections.shuffle(all);
        List<Map<String, Object>> result = new ArrayList<>();
        all.stream().limit(limit).map(this::externalToCard).forEach(result::add);
        return result;
    }

    public List<Map<String, Object>> getRequestedTitles(int limit) {
        return titleRepo.findByStatusIn(List.of(Title.Status.REQUESTED), PageRequest.of(0, limit))
                .stream().map(this::toCard).toList();
    }

    public List<Map<String, Object>> getGenres(String lang) {
        if (metadataProvider.isAvailable()) {
            try {
                return metadataProvider.getGenres("movie", lang).stream()
                        .map(g -> Map.of("id", (Object) g.getId(), "name", g.getName()))
                        .toList();
            } catch (Exception e) {
                log.warn("Could not fetch genres: {}", e.getMessage());
            }
        }
        return genreRepo.findAll().stream()
                .map(g -> Map.of("id", (Object) g.getProviderId(), "name", g.getNameKey()))
                .toList();
    }
}
