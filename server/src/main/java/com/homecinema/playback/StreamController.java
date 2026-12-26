package com.homecinema.playback;

import com.homecinema.media.stream.StreamException;
import com.homecinema.media.stream.StreamService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
public class StreamController {

    private static final MediaType PLAYLIST = MediaType.parseMediaType("application/vnd.apple.mpegurl");
    private static final MediaType SEGMENT = MediaType.parseMediaType("video/mp2t");

    private final StreamService streams;

    public StreamController(StreamService streams) {
        this.streams = streams;
    }

    @PostMapping("/api/v1/playback/media/{mediaFileId}/stream")
    public StreamService.Opened open(@PathVariable Long mediaFileId,
                                     @RequestParam(defaultValue = "auto") String quality) {
        return streams.open(mediaFileId, quality);
    }

    @GetMapping("/api/v1/playback/streams/{key}")
    public StreamService.Status status(@PathVariable String key) {
        return streams.status(key);
    }

    @GetMapping("/hls/{key}/master.m3u8")
    public ResponseEntity<FileSystemResource> master(@PathVariable String key) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(PLAYLIST)
                .body(new FileSystemResource(streams.master(key)));
    }

    @GetMapping("/hls/{key}/{rendition}/index.m3u8")
    public ResponseEntity<String> playlist(@PathVariable String key, @PathVariable String rendition) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(PLAYLIST)
                .body(streams.playlist(key, rendition));
    }

    @GetMapping("/hls/{key}/{rendition}/seg_{index:\\d+}.ts")
    public ResponseEntity<FileSystemResource> segment(@PathVariable String key, @PathVariable String rendition,
                                                      @PathVariable int index) {
        // The address changes when the file or the quality changes, so segments can be cached.
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofDays(1))).contentType(SEGMENT)
                .body(new FileSystemResource(streams.segment(key, rendition, index)));
    }

    @ExceptionHandler(StreamException.class)
    public ResponseEntity<Map<String, String>> problem(StreamException e) {
        return ResponseEntity.status(e.status).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("code", e.code, "message", e.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Void> notFound() {
        return ResponseEntity.notFound().build();
    }
}
