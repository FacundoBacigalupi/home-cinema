package com.homecinema.catalog.provider;

import java.util.List;

/**
 * Streaming services that offer a title in one country.
 *
 * @param link page with the direct links, or null when the title is not offered anywhere
 */
public record WatchProviders(String region, String link,
                             List<Service> stream, List<Service> rent, List<Service> buy) {

    public record Service(String name, String logoPath) {}

    public static WatchProviders none(String region) {
        return new WatchProviders(region, null, List.of(), List.of(), List.of());
    }
}
