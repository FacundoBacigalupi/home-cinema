package com.homecinema.admin;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class MediaManagementController {

    private final MediaManagementService media;

    public MediaManagementController(MediaManagementService media) {
        this.media = media;
    }

    public record IdentifyRequest(String externalId, String type, Integer season, Integer episode) {}

    public record ImportRequest(List<String> paths, String kind, String show) {}

    @GetMapping("/files")
    public List<Map<String, Object>> files() {
        return media.files();
    }

    @DeleteMapping("/files/{id}")
    public ResponseEntity<?> delete(@PathVariable long id) {
        media.delete(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/titles/{id}")
    public ResponseEntity<?> deleteTitle(@PathVariable long id) {
        media.deleteTitle(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/files/{id}/identify")
    public ResponseEntity<?> identify(@PathVariable long id, @RequestBody IdentifyRequest request) {
        media.identify(id, request.externalId(), request.type(), request.season(), request.episode());
        return ResponseEntity.noContent().build();
    }

    /** The video is the request body itself, so large files are not buffered. */
    @PostMapping(value = "/upload", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<?> upload(@RequestParam String kind, @RequestParam(required = false) String show,
                                    @RequestParam String name, HttpServletRequest request) throws IOException {
        media.upload(kind, show, name, request.getInputStream());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/import")
    public Map<String, Object> importable() {
        return media.importable();
    }

    @PostMapping("/import")
    public ResponseEntity<?> importFiles(@RequestBody ImportRequest request) {
        media.importFiles(request.paths(), request.kind(), request.show());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(MediaManagementException.class)
    public ResponseEntity<?> refused(MediaManagementException e) {
        return ResponseEntity.badRequest().body(Map.of("code", e.getMessage()));
    }
}
