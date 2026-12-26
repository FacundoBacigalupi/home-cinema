package com.homecinema.catalog;

import com.homecinema.catalog.provider.WatchProviders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/catalog")
public class CatalogController {

    private final CatalogService catalogService;

    private final WatchProviderService watchProviders;

    public CatalogController(CatalogService catalogService, WatchProviderService watchProviders) {
        this.catalogService = catalogService;
        this.watchProviders = watchProviders;
    }

    @GetMapping("/providers")
    public WatchProviders providers(@RequestParam String type, @RequestParam String externalId) {
        return watchProviders.find(type, externalId);
    }

    @GetMapping("/home")
    public ResponseEntity<?> home(
            @RequestParam(defaultValue = "en-US") String lang,
            @RequestParam(defaultValue = "ALL") String contentMode,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(catalogService.getHomeSections(lang, limit));
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "all") String type,
            @RequestParam(defaultValue = "en-US") String lang,
            @RequestParam(defaultValue = "1") int page) {
        List<Map<String, Object>> results = catalogService.search(q, type, lang, page);
        return ResponseEntity.ok(Map.of("results", results, "query", q));
    }

    @GetMapping("/titles/{id}")
    public ResponseEntity<?> getTitle(@PathVariable Long id) {
        return ResponseEntity.ok(catalogService.getTitleDetail(id));
    }

    @GetMapping("/genres")
    public ResponseEntity<?> getGenres(@RequestParam(defaultValue = "en-US") String lang) {
        return ResponseEntity.ok(catalogService.getGenres(lang));
    }

    @GetMapping("/discover")
    public ResponseEntity<?> discover(
            @RequestParam(defaultValue = "en-US") String lang,
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(defaultValue = "all") String mediaType) {
        return ResponseEntity.ok(catalogService.getDiscoverSuggestions(lang, limit, mediaType));
    }

    @GetMapping("/requested")
    public ResponseEntity<?> requested(@RequestParam(defaultValue = "100") int limit) {
        return ResponseEntity.ok(catalogService.getRequestedTitles(limit));
    }

    @GetMapping("/new/movies")
    public ResponseEntity<?> newMovies(@RequestParam(defaultValue = "en-US") String lang) {
        return ResponseEntity.ok(Map.of("results", catalogService.getHomeSections(lang, 20).getOrDefault("newMovies", List.of())));
    }

    @GetMapping("/new/series")
    public ResponseEntity<?> newSeries(@RequestParam(defaultValue = "en-US") String lang) {
        return ResponseEntity.ok(Map.of("results", catalogService.getHomeSections(lang, 20).getOrDefault("newSeries", List.of())));
    }
}
