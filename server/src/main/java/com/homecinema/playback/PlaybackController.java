package com.homecinema.playback;

import com.homecinema.common.ApiResponse;
import lombok.Data;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.NoSuchElementException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/playback")
public class PlaybackController {

    private final PlaybackService playbackService;

    public PlaybackController(PlaybackService playbackService) {
        this.playbackService = playbackService;
    }

    @GetMapping("/media/{mediaFileId}/status")
    public ResponseEntity<?> getHlsStatus(@PathVariable Long mediaFileId) {
        return ResponseEntity.ok(playbackService.getHlsStatus(mediaFileId));
    }

    @GetMapping("/media/{mediaFileId}/manifest.m3u8")
    public ResponseEntity<?> getManifest(@PathVariable Long mediaFileId) throws Exception {
        String url = playbackService.getManifestUrl(mediaFileId);
        return ResponseEntity.ok(Map.of("url", url, "mediaFileId", mediaFileId));
    }

    @PostMapping("/media/{mediaFileId}/prepare")
    public ResponseEntity<?> prepare(@PathVariable Long mediaFileId) {
        try {
            String url = playbackService.getManifestUrl(mediaFileId);
            return ResponseEntity.ok(Map.of("status", "ok", "url", url));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(ApiResponse.error(e.getMessage()));
        }
    }

    @GetMapping("/media/{mediaFileId}/tracks")
    public ResponseEntity<?> getTracks(@PathVariable Long mediaFileId) {
        List<Map<String, Object>> tracks = playbackService.getTracks(mediaFileId);
        return ResponseEntity.ok(tracks);
    }

    @PostMapping("/progress")
    public ResponseEntity<?> saveProgress(@RequestBody ProgressRequest req) {
        playbackService.saveProgress(req.getMediaFileId(), req.getPositionSec(), req.getDurationSec());
        return ResponseEntity.ok(ApiResponse.ok("Progress saved"));
    }

    @GetMapping("/continue-watching")
    public ResponseEntity<?> continueWatching(@RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(playbackService.getContinueWatching(limit));
    }

    @GetMapping("/media/{mediaFileId}/progress")
    public ResponseEntity<?> getProgress(@PathVariable Long mediaFileId) {
        return ResponseEntity.ok(playbackService.getProgress(mediaFileId));
    }

    @GetMapping("/media/{mediaFileId}/adjacent")
    public ResponseEntity<?> getAdjacentEpisodes(@PathVariable Long mediaFileId) {
        return ResponseEntity.ok(playbackService.getAdjacentEpisodes(mediaFileId));
    }

    @GetMapping(value = "/media/{mediaFileId}/subtitles/{trackId}.vtt", produces = "text/vtt")
    public ResponseEntity<String> getSubtitleVtt(@PathVariable Long mediaFileId, @PathVariable Long trackId) {
        try {
            String content = playbackService.getSubtitleVtt(mediaFileId, trackId);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/vtt; charset=utf-8"))
                    .body(content);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(500).build();
        }
    }

    @Data
    public static class ProgressRequest {
        private Long mediaFileId;
        private int positionSec;
        private int durationSec;
    }
}
