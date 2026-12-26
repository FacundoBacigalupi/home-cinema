package com.homecinema.catalog;

import com.homecinema.catalog.provider.MetadataProvider;
import com.homecinema.catalog.provider.WatchProviders;
import com.homecinema.settings.SettingsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Looks up streaming services and remembers the answer for a day. */
@Slf4j
@Service
public class WatchProviderService {

    public static final String DEFAULT_REGION = "UY";
    private static final Duration KEEP = Duration.ofHours(24);
    private static final int MAX_ENTRIES = 2000;

    private record Entry(WatchProviders providers, Instant expires) {}

    private final MetadataProvider metadata;
    private final SettingsService settings;
    private final Map<String, Entry> cache = new ConcurrentHashMap<>();

    public WatchProviderService(MetadataProvider metadataProvider, SettingsService settings) {
        this.metadata = metadataProvider;
        this.settings = settings;
    }

    public WatchProviders find(String type, String externalId) {
        String region = region();
        if (externalId == null || !externalId.matches("\\d{1,10}") || !metadata.isAvailable()) {
            return WatchProviders.none(region);
        }
        String mediaType = "MOVIE".equalsIgnoreCase(type) ? "movie" : "tv";
        String key = region + "/" + mediaType + "/" + externalId;
        Entry entry = cache.get(key);
        if (entry != null && entry.expires().isAfter(Instant.now())) return entry.providers();
        try {
            WatchProviders providers = metadata.getWatchProviders(mediaType, externalId, region);
            if (cache.size() >= MAX_ENTRIES) cache.clear();
            cache.put(key, new Entry(providers, Instant.now().plus(KEEP)));
            return providers;
        } catch (IllegalStateException e) {
            log.warn(e.getMessage());
            return WatchProviders.none(region);
        }
    }

    private String region() {
        String region = settings.get("metadata.region", DEFAULT_REGION).strip().toUpperCase(Locale.ROOT);
        return region.matches("[A-Z]{2}") ? region : DEFAULT_REGION;
    }
}
