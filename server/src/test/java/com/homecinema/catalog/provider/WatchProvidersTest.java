package com.homecinema.catalog.provider;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WatchProvidersTest {

    private static final String RESPONSE = """
            {"results": {"UY": {
              "link": "https://www.themoviedb.org/movie/1/watch",
              "flatrate": [{"provider_name": "Netflix", "logo_path": "/n.jpg"}],
              "ads": [{"provider_name": "Netflix", "logo_path": "/n.jpg"}, {"provider_name": "Pluto TV"}],
              "rent": [{"provider_name": "Apple TV", "logo_path": "/a.jpg"}]
            }}}
            """;

    private static WatchProviders parse(String region) throws Exception {
        return TmdbMetadataProvider.parseWatchProviders(new ObjectMapper().readTree(RESPONSE), region);
    }

    @Test
    void listsEachServiceOnceForTheCountry() throws Exception {
        WatchProviders providers = parse("UY");

        assertEquals(List.of("Netflix", "Pluto TV"),
                providers.stream().stream().map(WatchProviders.Service::name).toList());
        assertEquals("Apple TV", providers.rent().get(0).name());
        assertTrue(providers.buy().isEmpty());
        assertNotNull(providers.link());
    }

    @Test
    void anotherCountryHasNothing() throws Exception {
        assertEquals(WatchProviders.none("AR"), parse("AR"));
    }
}
