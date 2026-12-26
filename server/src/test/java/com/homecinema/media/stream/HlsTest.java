package com.homecinema.media.stream;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HlsTest {

    private static SourceFile source(String codec, String pixelFormat, int audios) {
        var audio = java.util.Collections.nCopies(audios, new SourceFile.Audio("eng", ""));
        return new SourceFile("film.mkv", 1000, 2000, 3600, codec, pixelFormat, audio);
    }

    @Test
    void theVodPlaylistCoversTheWholeFilm() {
        String playlist = Hls.vodPlaylist(10.5, 4);

        assertEquals(3, Hls.segmentCount(10.5, 4));
        assertEquals(10.5, Hls.playlistSeconds(playlist), 0.01);
        assertTrue(playlist.contains("seg_000002.ts"));
        assertTrue(playlist.endsWith("#EXT-X-ENDLIST\n"));
    }

    @Test
    void seekingStartsFfmpegAtThatSegmentWithMatchingTimestamps() {
        List<String> cmd = Hls.command("ffmpeg", source("hevc", "yuv420p10le", 1), Quality.HD, false, 25, 4, "out");

        assertEquals("100", cmd.get(cmd.indexOf("-ss") + 1));
        assertEquals("100", cmd.get(cmd.indexOf("-output_ts_offset") + 1));
        assertEquals("25", cmd.get(cmd.indexOf("-start_number") + 1));
        assertEquals("yuv420p", cmd.get(cmd.indexOf("-pix_fmt") + 1));
    }

    @Test
    void everyAudioTrackGetsItsOwnRendition() {
        SourceFile twoAudios = source("h264", "yuv420p", 2);

        assertEquals(List.of("v", "a0", "a1"), Hls.renditions(twoAudios));
        List<String> cmd = Hls.command("ffmpeg", twoAudios, Quality.AUTO, true, 0, 4, "out");
        assertEquals("copy", cmd.get(cmd.indexOf("-c:v") + 1));
        assertEquals("v:0,agroup:aud,name:v a:0,agroup:aud,name:a0 a:1,agroup:aud,name:a1",
                cmd.get(cmd.indexOf("-var_stream_map") + 1));
        assertTrue(Hls.masterPlaylist(twoAudios, Quality.AUTO).contains("URI=\"a1/index.m3u8\""));
    }

    @Test
    void tenBitVideoIsNotCopiedToTheBrowser() {
        assertTrue(source("h264", "yuv420p", 1).browserCanPlayVideo());
        assertFalse(source("h264", "yuv420p10le", 1).browserCanPlayVideo());
        assertFalse(source("hevc", "yuv420p", 1).browserCanPlayVideo());
    }

    @Test
    void anOutputMuchShorterThanTheSourceIsNotComplete() {
        assertTrue(Hls.reachesEnd(3560, 3600));
        assertFalse(Hls.reachesEnd(1800, 3600));
    }

    @Test
    void aFileThatChangedGetsANewCacheKey() {
        SourceFile before = source("h264", "yuv420p", 1);
        SourceFile after = new SourceFile("film.mkv", 5000, 9000, 3600, "h264", "yuv420p", before.audio());

        assertNotEquals(before.fingerprint(), after.fingerprint());
    }
}
