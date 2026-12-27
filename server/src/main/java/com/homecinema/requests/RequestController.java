package com.homecinema.requests;

import com.homecinema.catalog.CatalogService;
import com.homecinema.catalog.model.Title;
import com.homecinema.catalog.model.TitleRepository;
import com.homecinema.catalog.provider.MetadataProvider;
import com.homecinema.catalog.provider.TitleMetadata;
import com.homecinema.common.ApiResponse;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.requests.model.Request;
import com.homecinema.requests.model.RequestRepository;
import com.homecinema.users.User;
import com.homecinema.users.CurrentProfile;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class RequestController {

    private final RequestRepository requestRepo;
    private final TitleRepository titleRepo;
    private final CurrentProfile profiles;
    private final CatalogService catalogService;
    private final MetadataProvider metadataProvider;
    private final MediaFileRepository mediaFileRepo;

    private final RequestNotifier notifier;

    public RequestController(RequestNotifier notifier, RequestRepository requestRepo, TitleRepository titleRepo,
                             CurrentProfile profiles, CatalogService catalogService,
                             MetadataProvider metadataProvider, MediaFileRepository mediaFileRepo) {
        this.notifier = notifier;
        this.mediaFileRepo = mediaFileRepo;
        this.requestRepo = requestRepo;
        this.titleRepo = titleRepo;
        this.profiles = profiles;
        this.catalogService = catalogService;
        this.metadataProvider = metadataProvider;
    }

    @PostMapping("/api/v1/requests")
    public ResponseEntity<?> createRequest(@RequestBody CreateRequestBody body) {
        User user = profiles.get();

        // Find or create title
        Title title = titleRepo.findByProviderAndExternalId("tmdb", body.getExternalId())
                .orElseGet(() -> {
                    TitleMetadata meta = "MOVIE".equals(body.getType())
                            ? metadataProvider.getMovie(body.getExternalId(), "en-US")
                            : metadataProvider.getTvShow(body.getExternalId(), "en-US");
                    if (meta == null) {
                        // Create minimal title
                        Title t = new Title();
                        t.setProvider("tmdb");
                        t.setExternalId(body.getExternalId());
                        t.setType("MOVIE".equals(body.getType()) ? Title.Type.MOVIE : Title.Type.SERIES);
                        t.setTitle(body.getTitle() != null ? body.getTitle() : "Unknown");
                        t.setStatus(Title.Status.NOT_AVAILABLE);
                        return titleRepo.save(t);
                    }
                    return catalogService.createTitle(meta);
                });

        if (requestRepo.existsByUserAndTitleId(user, title.getId())) {
            return ResponseEntity.status(409).body(ApiResponse.error("Already requested"));
        }

        Request req = new Request();
        req.setUser(user);
        req.setTitle(title);
        req.setNote(body.getNote());
        requestRepo.save(req);
        // The TV app may have sent the notice itself while the server was off.
        if (!body.isNotified()) notifier.requested(title.getTitle(), title.getType() == Title.Type.SERIES);

        if (title.getStatus() != Title.Status.AVAILABLE) {
            title.setStatus(Title.Status.REQUESTED);
            titleRepo.save(title);
        }

        return ResponseEntity.ok(ApiResponse.ok("Request submitted"));
    }

    @Transactional(readOnly = true)
    @GetMapping("/api/v1/requests")
    public ResponseEntity<?> listRequests() {
        return ResponseEntity.ok(
            requestRepo.findAll(org.springframework.data.domain.Sort.by(
                org.springframework.data.domain.Sort.Direction.DESC, "createdAt"))
            .stream().map(this::toCard).toList());
    }

    @Transactional(readOnly = true)
    @GetMapping("/api/v1/requests/mine")
    public ResponseEntity<?> myRequests() {
        User user = profiles.get();
        return ResponseEntity.ok(requestRepo.findByUserOrderByCreatedAtDesc(user)
                .stream().map(this::toCard).toList());
    }

    @Transactional(readOnly = true)
    @GetMapping("/api/v1/admin/requests")
    public ResponseEntity<?> allRequests() {
        return ResponseEntity.ok(requestRepo.findAll().stream().map(this::toCard).toList());
    }

    @PatchMapping("/api/v1/admin/requests/{id}")
    public ResponseEntity<?> updateRequest(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Request req = requestRepo.findById(id).orElseThrow();
        if (body.containsKey("status")) {
            req.setStatus(Request.Status.valueOf(body.get("status")));
            if (req.getStatus() == Request.Status.FULFILLED) {
                req.setFulfilledAt(java.time.LocalDateTime.now());
            }
        }
        requestRepo.save(req);
        return ResponseEntity.ok(ApiResponse.ok("Updated"));
    }

    /**
     * Takes a title out of the requested list. The list is shared and there are no accounts,
     * so this removes what every profile asked for.
     */
    @Transactional
    @DeleteMapping("/api/v1/requests/title/{titleId}")
    public ResponseEntity<?> removeRequest(@PathVariable Long titleId) {
        Title title = titleRepo.findById(titleId).orElseThrow();
        requestRepo.deleteAll(requestRepo.findByTitle(title));
        if (title.getStatus() == Title.Status.REQUESTED) {
            title.setStatus(mediaFileRepo.findByTitle(title).isEmpty()
                    ? Title.Status.NOT_AVAILABLE : Title.Status.AVAILABLE);
            titleRepo.save(title);
        }
        return ResponseEntity.noContent().build();
    }

    private Map<String, Object> toCard(Request r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("status", r.getStatus().name());
        m.put("note", r.getNote());
        m.put("createdAt", r.getCreatedAt());
        m.put("fulfilledAt", r.getFulfilledAt());
        if (r.getTitle() != null) {
            m.put("titleId", r.getTitle().getId());
            m.put("titleName", r.getTitle().getTitle());
            m.put("posterPath", r.getTitle().getPosterPath());
            m.put("titleType", r.getTitle().getType().name());
        }
        return m;
    }

    @Data
    public static class CreateRequestBody {
        private String externalId;
        private String type;
        private String title;
        private String note;
        private boolean notified;
    }
}
