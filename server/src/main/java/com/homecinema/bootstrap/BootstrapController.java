package com.homecinema.bootstrap;

import com.homecinema.common.ApiResponse;
import com.homecinema.users.User;
import com.homecinema.users.UserRepository;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1")
public class BootstrapController {

    private final BootstrapService bootstrapService;
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    public BootstrapController(BootstrapService bootstrapService, UserRepository userRepo, PasswordEncoder passwordEncoder) {
        this.bootstrapService = bootstrapService;
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/health")
    public ResponseEntity<?> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "version", "1.0.0"));
    }

    @GetMapping("/bootstrap/status")
    public ResponseEntity<?> status() {
        return ResponseEntity.ok(Map.of("needsSetup", false, "version", "1.0.0"));
    }

    @PostMapping("/bootstrap/initialize")
    public ResponseEntity<?> initialize(@RequestBody InitRequest req) {
        if (userRepo.existsByUsername(req.getAdminUsername())) {
            return ResponseEntity.status(400).body(ApiResponse.error("Admin user already exists"));
        }
        User admin = new User(req.getAdminUsername(), passwordEncoder.encode(req.getAdminPassword()), "ADMIN");
        admin.setPreferredUiLanguage(req.getUiLanguage() != null ? req.getUiLanguage() : "en");
        userRepo.save(admin);
        bootstrapService.applyInitialSettings(req.getTmdbApiKey(), req.getUiLanguage());
        log.info("HomeCinema initialized with admin user: {}", req.getAdminUsername());
        return ResponseEntity.ok(ApiResponse.ok("Initialized successfully"));
    }

    @GetMapping("/server/info")
    public ResponseEntity<?> serverInfo() {
        return ResponseEntity.ok(bootstrapService.getServerInfo());
    }

    @Data
    public static class InitRequest {
        private String adminUsername;
        private String adminPassword;
        private String uiLanguage;
        private String tmdbApiKey;
    }
}
