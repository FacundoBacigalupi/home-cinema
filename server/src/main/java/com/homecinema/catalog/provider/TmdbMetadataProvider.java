package com.homecinema.catalog.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homecinema.config.AppProperties;
import com.homecinema.settings.SettingsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class TmdbMetadataProvider implements MetadataProvider {

    private static final String TMDB_BASE = "https://api.themoviedb.org/3";
    private final WebClient webClient;
    private final AppProperties props;
    private final SettingsService settingsService;
    private final ObjectMapper mapper;

    private record Cached(JsonNode node, long expires) {}

    private static final long KEEP_MILLIS = 30 * 60 * 1000;
    private static final int MAX_CACHED = 500;
    private final Map<String, Cached> cache = new java.util.concurrent.ConcurrentHashMap<>();

    public TmdbMetadataProvider(AppProperties props, SettingsService settingsService, ObjectMapper mapper) {
        this.props = props;
        this.settingsService = settingsService;
        this.mapper = mapper;
        this.webClient = WebClient.builder().baseUrl(TMDB_BASE).build();
    }

    @Override
    public String getProviderName() { return "tmdb"; }

    @Override
    public boolean isAvailable() {
        return !getApiKey().isBlank();
    }

    @Override
    public SearchResult search(String query, String mediaType, String language) {
        try {
            String type = "all".equals(mediaType) ? "multi" : mediaType;
            JsonNode node = get("/search/" + type, "query=" + encode(query) + "&language=" + language + "&page=1");
            return parseSearchResult(node);
        } catch (Exception e) {
            log.warn("TMDb search failed: {}", e.getMessage());
            return emptySearch();
        }
    }

    @Override
    public TitleMetadata getMovie(String externalId, String language) {
        try {
            JsonNode node = get("/movie/" + externalId, "language=" + language);
            return parseMovie(node);
        } catch (Exception e) {
            log.warn("TMDb getMovie failed for {}: {}", externalId, e.getMessage());
            return null;
        }
    }

    @Override
    public TitleMetadata getTvShow(String externalId, String language) {
        try {
            JsonNode node = get("/tv/" + externalId, "language=" + language);
            return parseTvShow(node);
        } catch (Exception e) {
            log.warn("TMDb getTvShow failed for {}: {}", externalId, e.getMessage());
            return null;
        }
    }

    @Override
    public List<TitleMetadata> getTrending(String mediaType, String language, int page) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            JsonNode node = get("/trending/" + type + "/week", "language=" + language + "&page=" + page);
            return parseResultList(node, type);
        } catch (Exception e) {
            log.warn("TMDb trending failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<TitleMetadata> getPopular(String mediaType, String language, int page) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            JsonNode node = get("/" + type + "/popular", "language=" + language + "&page=" + page);
            return parseResultList(node, type);
        } catch (Exception e) {
            log.warn("TMDb popular failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<TitleMetadata> getNew(String mediaType, String language, int page) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            String endpoint = "movie".equals(type) ? "/movie/now_playing" : "/tv/on_the_air";
            JsonNode node = get(endpoint, "language=" + language + "&page=" + page);
            return parseResultList(node, type);
        } catch (Exception e) {
            log.warn("TMDb new failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<TitleMetadata> getByGenre(String mediaType, String genreId, String language, int page) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            JsonNode node = get("/discover/" + type,
                    "language=" + language + "&with_genres=" + genreId + "&sort_by=popularity.desc&page=" + page);
            return parseResultList(node, type);
        } catch (Exception e) {
            log.warn("TMDb discover by genre failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<TitleMetadata> getTopByRegion(String mediaType, String region, String language, int page) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            JsonNode node = get("/" + type + "/popular",
                    "language=" + language + "&region=" + region + "&page=" + page);
            return parseResultList(node, type);
        } catch (Exception e) {
            log.warn("TMDb top by region ({}) failed: {}", region, e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<TitleMetadata> getUpcoming(String mediaType, String language, int page) {
        try {
            if ("movie".equals(mediaType)) {
                JsonNode node = get("/movie/upcoming", "language=" + language + "&page=" + page);
                return parseResultList(node, "movie");
            } else {
                // TV shows with future first air date, sorted by popularity
                String today = java.time.LocalDate.now().toString();
                String future = java.time.LocalDate.now().plusMonths(9).toString();
                JsonNode node = get("/discover/tv",
                        "language=" + language + "&sort_by=popularity.desc" +
                        "&first_air_date.gte=" + today + "&first_air_date.lte=" + future + "&page=" + page);
                return parseResultList(node, "tv");
            }
        } catch (Exception e) {
            log.warn("TMDb upcoming failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<TitleMetadata> getDiscover(String mediaType, String language, int page) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            // Quality filter: at least 500 votes and 6.5 rating — avoids obscure content
            // Sort by vote_count so popular-enough titles float up without being the trending top
            String params = "language=" + language
                    + "&sort_by=vote_count.desc"
                    + "&vote_count.gte=500"
                    + "&vote_average.gte=6.5"
                    + "&page=" + page;
            JsonNode node = get("/discover/" + type, params);
            return parseResultList(node, type);
        } catch (Exception e) {
            log.warn("TMDb discover failed for {}: {}", mediaType, e.getMessage());
            return List.of();
        }
    }

    @Override
    public WatchProviders getWatchProviders(String mediaType, String externalId, String region) {
        String type = "movie".equals(mediaType) ? "movie" : "tv";
        try {
            JsonNode node = get("/" + type + "/" + externalId + "/watch/providers", "");
            return parseWatchProviders(node, region);
        } catch (Exception e) {
            // The exception text contains the request address, and with it the API key.
            throw new IllegalStateException("TMDb watch providers failed for " + type + " " + externalId);
        }
    }

    static WatchProviders parseWatchProviders(JsonNode node, String region) {
        JsonNode country = node.path("results").path(region);
        // "Free" and "with ads" are ways of streaming too.
        List<WatchProviders.Service> stream = services(country, "flatrate", "free", "ads");
        String link = country.path("link").asText("");
        return new WatchProviders(region, link.startsWith("https://") ? link : null,
                stream, services(country, "rent"), services(country, "buy"));
    }

    private static List<WatchProviders.Service> services(JsonNode country, String... kinds) {
        Map<String, WatchProviders.Service> byName = new LinkedHashMap<>();
        for (String kind : kinds) {
            for (JsonNode p : country.path(kind)) {
                String name = p.path("provider_name").asText("");
                if (!name.isBlank()) {
                    byName.putIfAbsent(name, new WatchProviders.Service(name, p.path("logo_path").asText("")));
                }
            }
        }
        return List.copyOf(byName.values());
    }

    @Override
    public List<GenreMetadata> getGenres(String mediaType, String language) {
        try {
            String type = "movie".equals(mediaType) ? "movie" : "tv";
            JsonNode node = get("/genre/" + type + "/list", "language=" + language);
            List<GenreMetadata> genres = new ArrayList<>();
            for (JsonNode g : node.path("genres")) {
                genres.add(new GenreMetadata(g.path("id").asText(), g.path("name").asText()));
            }
            return genres;
        } catch (Exception e) {
            log.warn("TMDb genres failed: {}", e.getMessage());
            return List.of();
        }
    }

    private JsonNode get(String path, String query) throws Exception {
        String url = TMDB_BASE + path + "?api_key=" + getApiKey() + "&" + query;
        Cached kept = cache.get(path + "?" + query);
        if (kept != null && kept.expires() > System.currentTimeMillis()) return kept.node();
        String body = webClient.get().uri(url).retrieve().bodyToMono(String.class).block();
        JsonNode node = mapper.readTree(body);
        if (cache.size() >= MAX_CACHED) cache.clear();
        cache.put(path + "?" + query, new Cached(node, System.currentTimeMillis() + KEEP_MILLIS));
        return node;
    }

    private String getApiKey() {
        String key = settingsService.get("metadata.tmdbApiKey", "");
        if (key == null || key.isBlank()) key = props.getMetadata().getApiKey();
        return key != null ? key : "";
    }

    private TitleMetadata parseMovie(JsonNode node) {
        TitleMetadata m = new TitleMetadata();
        m.setExternalId(node.path("id").asText());
        m.setType("MOVIE");
        m.setTitle(node.path("title").asText(node.path("name").asText()));
        m.setOriginalTitle(node.path("original_title").asText(""));
        m.setOverview(node.path("overview").asText(""));
        m.setReleaseDate(node.path("release_date").asText(""));
        m.setPosterPath(node.path("poster_path").asText(""));
        m.setBackdropPath(node.path("backdrop_path").asText(""));
        m.setOriginalLanguage(node.path("original_language").asText(""));
        m.setVoteAverage(node.path("vote_average").asDouble(0));
        m.setVoteCount(node.path("vote_count").asInt(0));
        m.setPopularity(node.path("popularity").asDouble(0));
        return m;
    }

    private TitleMetadata parseTvShow(JsonNode node) {
        TitleMetadata m = new TitleMetadata();
        m.setExternalId(node.path("id").asText());
        m.setType("SERIES");
        m.setTitle(node.path("name").asText(node.path("title").asText()));
        m.setOriginalTitle(node.path("original_name").asText(""));
        m.setOverview(node.path("overview").asText(""));
        m.setReleaseDate(node.path("first_air_date").asText(""));
        m.setPosterPath(node.path("poster_path").asText(""));
        m.setBackdropPath(node.path("backdrop_path").asText(""));
        m.setOriginalLanguage(node.path("original_language").asText(""));
        m.setVoteAverage(node.path("vote_average").asDouble(0));
        m.setVoteCount(node.path("vote_count").asInt(0));
        m.setPopularity(node.path("popularity").asDouble(0));
        return m;
    }

    private SearchResult parseSearchResult(JsonNode node) {
        SearchResult result = new SearchResult();
        result.setPage(node.path("page").asInt(1));
        result.setTotalResults(node.path("total_results").asInt(0));
        result.setTotalPages(node.path("total_pages").asInt(0));
        List<TitleMetadata> items = new ArrayList<>();
        for (JsonNode r : node.path("results")) {
            String mediaType = r.path("media_type").asText("");
            if ("movie".equals(mediaType) || r.has("title")) items.add(parseMovie(r));
            else if ("tv".equals(mediaType) || r.has("name")) items.add(parseTvShow(r));
        }
        result.setResults(items);
        return result;
    }

    private List<TitleMetadata> parseResultList(JsonNode node, String type) {
        List<TitleMetadata> items = new ArrayList<>();
        for (JsonNode r : node.path("results")) {
            items.add("movie".equals(type) ? parseMovie(r) : parseTvShow(r));
        }
        return items;
    }

    private SearchResult emptySearch() {
        SearchResult r = new SearchResult();
        r.setResults(List.of());
        r.setTotalResults(0);
        return r;
    }

    private String encode(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }
}
