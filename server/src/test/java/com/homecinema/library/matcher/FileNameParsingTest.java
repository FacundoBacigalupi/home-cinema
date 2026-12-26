package com.homecinema.library.matcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

class FileNameParsingTest {

    private final FileMatcherService matcher = new FileMatcherService(null, null, null, null, null, null, null);

    @ParameterizedTest
    @CsvSource({
            "Blue.Bloods.S06E01,            Blue Bloods, 6, 1",
            "blue_bloods_s6e01.720p,        blue bloods, 6, 1",
            "Blue Bloods - 6x01,            Blue Bloods, 6, 1",
            "Blue Bloods Season 6 Episode 1, Blue Bloods, 6, 1",
            "Blue Bloods - 606,             Blue Bloods, 6, 6",
    })
    void readsEpisodesFromTheName(String name, String title, int season, int episode) {
        var parsed = matcher.parseFilename(name, "/media/series/" + name + ".mkv");

        assertTrue(parsed.isSeries());
        assertEquals(title, parsed.getTitle());
        assertEquals(season, parsed.getSeason());
        assertEquals(episode, parsed.getEpisode());
    }

    @ParameterizedTest
    @CsvSource({
            "Big Buck Bunny (2008),                Big Buck Bunny,    2008",
            "Tears.of.Steel.2012.1080p.WEB-DL,     Tears of Steel,    2012",
            "Blade Runner 2049 (2017),             Blade Runner 2049, 2017",
            "Apollo 13 [1995],                     Apollo 13,         1995",
            "Agent 327 Operation Barbershop (2017), Agent 327 Operation Barbershop, 2017",
    })
    void readsMoviesWithTheirYear(String name, String title, int year) {
        var parsed = matcher.parseFilename(name, "/media/movies/" + name + ".mkv");

        assertFalse(parsed.isSeries());
        assertEquals(title, parsed.getTitle());
        assertEquals(year, parsed.getYear());
    }

    @Test
    void takesTheShowNameFromTheFolderWhenTheFileOnlyNumbersTheEpisode() {
        var parsed = matcher.parseFilename("S02E03", "/media/series/Sintel Stories/S02E03.mkv");

        assertEquals("Sintel Stories", parsed.getTitle());
        assertEquals(2, parsed.getSeason());
        assertEquals(3, parsed.getEpisode());
    }

    @Test
    void dropsQualityTagsWhenThereIsNoYear() {
        var parsed = matcher.parseFilename("Sintel.1080p.BluRay.x264", "/media/movies/Sintel.mkv");

        assertEquals("Sintel", parsed.getTitle());
        assertEquals(0, parsed.getYear());
    }
}
