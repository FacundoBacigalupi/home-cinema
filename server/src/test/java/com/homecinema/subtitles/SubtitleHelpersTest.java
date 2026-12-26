package com.homecinema.subtitles;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SubtitleHelpersTest {

    @Test
    void hashOfAFileOfZerosIsItsSize(@TempDir Path dir) throws IOException {
        Path file = Files.write(dir.resolve("video"), new byte[200_000]);

        assertEquals(String.format("%016x", 200_000), MovieHash.of(file));
    }

    @Test
    void tinyFilesHaveNoHash(@TempDir Path dir) throws IOException {
        assertNull(MovieHash.of(Files.write(dir.resolve("video"), new byte[100])));
    }

    @Test
    void cleansTheLanguageList() {
        assertEquals("en,es", SubtitleService.cleanLanguages(" ES, en,es,<x>"));
        assertEquals("en,es", SubtitleService.cleanLanguages(null));
    }

    @Test
    void buildsASearchQueryFromTheFileName() {
        assertEquals("My Home Video", SubtitleService.queryFromFileName("My.Home_Video.mkv"));
    }
}
