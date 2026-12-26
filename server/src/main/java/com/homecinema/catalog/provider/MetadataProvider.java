package com.homecinema.catalog.provider;

import java.util.List;

public interface MetadataProvider {

    SearchResult search(String query, String mediaType, String language);

    TitleMetadata getMovie(String externalId, String language);

    TitleMetadata getTvShow(String externalId, String language);

    List<TitleMetadata> getTrending(String mediaType, String language, int page);

    List<TitleMetadata> getPopular(String mediaType, String language, int page);

    List<TitleMetadata> getNew(String mediaType, String language, int page);

    List<TitleMetadata> getByGenre(String mediaType, String genreId, String language, int page);

    List<TitleMetadata> getTopByRegion(String mediaType, String region, String language, int page);

    List<TitleMetadata> getUpcoming(String mediaType, String language, int page);

    List<TitleMetadata> getDiscover(String mediaType, String language, int page);

    List<GenreMetadata> getGenres(String mediaType, String language);

    /** Where a title can be watched in a country (ISO 3166-1 code). Throws when it cannot be checked. */
    WatchProviders getWatchProviders(String mediaType, String externalId, String region);

    String getProviderName();

    boolean isAvailable();
}
