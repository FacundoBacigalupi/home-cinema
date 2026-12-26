package com.homecinema.bootstrap;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class BootstrapController {

    private final BootstrapService bootstrapService;

    public BootstrapController(BootstrapService bootstrapService) {
        this.bootstrapService = bootstrapService;
    }

    @GetMapping("/health")
    public ResponseEntity<?> health() {
        return ResponseEntity.ok(Map.of("status", "UP", "version", "1.0.0"));
    }

    @GetMapping("/bootstrap/status")
    public ResponseEntity<?> status() {
        return ResponseEntity.ok(Map.of("needsSetup", false, "version", "1.0.0"));
    }

    @GetMapping("/server/info")
    public ResponseEntity<?> serverInfo() {
        return ResponseEntity.ok(bootstrapService.getServerInfo());
    }
}
