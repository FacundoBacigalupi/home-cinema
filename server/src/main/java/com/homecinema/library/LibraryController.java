package com.homecinema.library;

import com.homecinema.catalog.model.Title;
import com.homecinema.catalog.model.TitleRepository;
import com.homecinema.common.ApiResponse;
import com.homecinema.library.scanner.MediaScanner;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/library")
public class LibraryController {

    private final TitleRepository titleRepo;
    private final MediaFileRepository mediaFileRepo;
    private final MediaScanner scanner;

    public LibraryController(TitleRepository titleRepo, MediaFileRepository mediaFileRepo, MediaScanner scanner) {
        this.titleRepo = titleRepo;
        this.mediaFileRepo = mediaFileRepo;
        this.scanner = scanner;
    }

    @GetMapping("/titles")
    public ResponseEntity<?> getTitles(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        List<Title> titles = titleRepo.findByStatusIn(
                List.of(Title.Status.AVAILABLE, Title.Status.PROCESSING),
                PageRequest.of(page, size));
        return ResponseEntity.ok(titles.stream().map(this::toCard).toList());
    }

    @GetMapping("/recently-added")
    public ResponseEntity<?> recentlyAdded(@RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(titleRepo.findRecentlyAvailable(PageRequest.of(0, limit))
                .stream().map(this::toCard).toList());
    }

    @GetMapping("/unmatched")
    public ResponseEntity<?> getUnmatched() {
        List<MediaFile> unmatched = mediaFileRepo.findByStatus(MediaFile.Status.UNMATCHED);
        return ResponseEntity.ok(unmatched.stream().map(mf -> Map.of(
                "id", (Object) mf.getId(),
                "path", mf.getPath(),
                "fileSize", mf.getFileSize(),
                "addedAt", mf.getAddedAt()
        )).toList());
    }

    private Map<String, Object> toCard(Title t) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("id", t.getId());
        card.put("externalId", t.getExternalId());
        card.put("type", t.getType().name());
        card.put("title", t.getTitle());
        card.put("posterPath", t.getPosterPath());
        card.put("backdropPath", t.getBackdropPath());
        card.put("releaseDate", t.getReleaseDate());
        card.put("status", t.getStatus().name());
        card.put("voteAverage", t.getVoteAverage());
        return card;
    }
}
