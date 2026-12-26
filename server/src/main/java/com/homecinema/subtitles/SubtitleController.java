package com.homecinema.subtitles;

import com.homecinema.media.model.MediaTrack;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/playback/media/{mediaFileId}/subtitles")
public class SubtitleController {

    private final SubtitleService subtitles;

    public SubtitleController(SubtitleService subtitles) {
        this.subtitles = subtitles;
    }

    @GetMapping("/search")
    public List<OpenSubtitlesClient.Result> search(@PathVariable Long mediaFileId,
                                                   @RequestParam(required = false) String languages) {
        return subtitles.search(mediaFileId, languages);
    }

    @PostMapping("/download")
    public Map<String, Object> download(@PathVariable Long mediaFileId, @RequestBody DownloadRequest body) {
        MediaTrack track = subtitles.download(mediaFileId, body.getFileId(), body.getLanguage(), body.getRelease());
        return Map.of("trackId", track.getId());
    }

    @ExceptionHandler(SubtitleException.class)
    public ResponseEntity<Map<String, String>> handle(SubtitleException e) {
        return ResponseEntity.status(e.getStatus()).body(Map.of("code", e.getCode(), "message", e.getMessage()));
    }

    @Data
    public static class DownloadRequest {
        private long fileId;
        private String language;
        private String release;
    }
}
