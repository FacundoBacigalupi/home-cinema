package com.homecinema.admin;

import com.homecinema.catalog.model.TitleRepository;
import com.homecinema.catalog.provider.MetadataProvider;
import com.homecinema.config.AppProperties;
import com.homecinema.jobs.model.Job;
import com.homecinema.jobs.model.JobRepository;
import com.homecinema.library.matcher.FileMatcherService;
import com.homecinema.library.scanner.MediaScanner;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.playback.PlaybackService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Async;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final MediaScanner scanner;
    private final JobRepository jobRepo;
    private final ScanErrorRepository scanErrorRepo;
    private final MediaFileRepository mediaFileRepo;
    private final TitleRepository titleRepo;
    private final MetadataProvider metadataProvider;
    private final FileMatcherService fileMatcherService;
    private final AppProperties props;
    private final AtomicBoolean matching = new AtomicBoolean(false);

    public AdminController(MediaScanner scanner, JobRepository jobRepo,
                           ScanErrorRepository scanErrorRepo, MediaFileRepository mediaFileRepo,
                           TitleRepository titleRepo, MetadataProvider metadataProvider,
                           FileMatcherService fileMatcherService, AppProperties props) {
        this.scanner = scanner;
        this.jobRepo = jobRepo;
        this.scanErrorRepo = scanErrorRepo;
        this.mediaFileRepo = mediaFileRepo;
        this.titleRepo = titleRepo;
        this.metadataProvider = metadataProvider;
        this.fileMatcherService = fileMatcherService;
        this.props = props;
    }

    @PostMapping("/scan")
    public ResponseEntity<?> triggerScan() {
        scanner.scanAll();
        return ResponseEntity.ok(Map.of("message", "Scan started"));
    }

    @GetMapping("/scan/status")
    public ResponseEntity<?> scanStatus() {
        List<Job> running = jobRepo.findByStatusIn(List.of(Job.Status.RUNNING, Job.Status.PENDING));
        boolean isScanning = running.stream().anyMatch(j -> j.getType() == Job.Type.SCAN_LIBRARY);
        return ResponseEntity.ok(Map.of("scanning", isScanning || matching.get()));
    }

    @PostMapping("/match")
    public ResponseEntity<?> triggerMatch() {
        if (!metadataProvider.isAvailable()) {
            return ResponseEntity.badRequest().body(Map.of("message", "TMDb API key not configured"));
        }
        runMatchAsync();
        return ResponseEntity.ok(Map.of("message", "Matching started"));
    }

    @Async
    public void runMatchAsync() {
        if (!matching.compareAndSet(false, true)) return;
        try {
            fileMatcherService.matchAll();
        } finally {
            matching.set(false);
        }
    }

    @PostMapping("/cache/hls/clear")
    public ResponseEntity<?> clearHlsCache() {
        File cacheRoot = new File(props.getStreaming().getCachePath());
        File[] dirs = cacheRoot.listFiles(File::isDirectory);
        int cleared = 0;
        if (dirs != null) {
            for (File dir : dirs) {
                PlaybackService.deleteDirRecursive(dir.toPath());
                cleared++;
            }
        }
        List<MediaFile> all = mediaFileRepo.findAll();
        for (MediaFile mf : all) {
            if (mf.isHlsReady()) {
                mf.setHlsReady(false);
                mediaFileRepo.save(mf);
            }
        }
        return ResponseEntity.ok(Map.of("cleared", cleared));
    }

    @GetMapping("/jobs")
    public ResponseEntity<?> getJobs(@RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(jobRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit))
                .stream().map(j -> Map.of(
                        "id", (Object) j.getId(),
                        "type", j.getType().name(),
                        "status", j.getStatus().name(),
                        "progress", j.getProgress(),
                        "message", j.getMessage() != null ? j.getMessage() : "",
                        "createdAt", j.getCreatedAt()
                )).toList());
    }

    @GetMapping("/errors")
    public ResponseEntity<?> getErrors() {
        return ResponseEntity.ok(scanErrorRepo.findByResolvedFalseOrderByCreatedAtDesc()
                .stream().map(e -> Map.of(
                        "id", (Object) e.getId(),
                        "path", e.getPath(),
                        "errorCode", e.getErrorCode() != null ? e.getErrorCode() : "",
                        "message", e.getMessage() != null ? e.getMessage() : "",
                        "createdAt", e.getCreatedAt()
                )).toList());
    }

    @PostMapping("/errors/{id}/resolve")
    public ResponseEntity<?> resolveError(@PathVariable Long id) {
        ScanError err = scanErrorRepo.findById(id).orElseThrow();
        err.setResolved(true);
        scanErrorRepo.save(err);
        return ResponseEntity.ok(Map.of("message", "Resolved"));
    }

    @GetMapping("/stats")
    public ResponseEntity<?> getStats() {
        long totalMedia = mediaFileRepo.count();
        long availableMedia = mediaFileRepo.findByStatus(MediaFile.Status.AVAILABLE).size();
        long unmatchedMedia = mediaFileRepo.findByStatus(MediaFile.Status.UNMATCHED).size();
        long totalTitles = titleRepo.countByStatusIn(
                List.of(com.homecinema.catalog.model.Title.Status.AVAILABLE,
                        com.homecinema.catalog.model.Title.Status.PROCESSING));
        long scanErrors = scanErrorRepo.findByResolvedFalseOrderByCreatedAtDesc().size();
        return ResponseEntity.ok(Map.of(
                "totalMediaFiles", totalMedia,
                "availableMediaFiles", availableMedia,
                "unmatchedMediaFiles", unmatchedMedia,
                "totalTitles", totalTitles,
                "scanErrors", scanErrors,
                "tmdbKeyConfigured", metadataProvider.isAvailable()
        ));
    }
}
