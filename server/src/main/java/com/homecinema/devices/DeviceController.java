package com.homecinema.devices;

import com.homecinema.common.ApiResponse;
import com.homecinema.users.CurrentProfile;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Random;

@RestController
@RequestMapping("/api/v1/devices")
public class DeviceController {

    private final CurrentProfile profiles;
    // In-memory pairing codes (production: use DB or cache)
    private final Map<String, String> pairingCodes = new java.util.concurrent.ConcurrentHashMap<>();

    public DeviceController(CurrentProfile profiles) {
        this.profiles = profiles;
    }

    @PostMapping("/pairing/start")
    public ResponseEntity<?> startPairing() {
        String code = String.format("%06d", new Random().nextInt(1000000));
        String sessionId = java.util.UUID.randomUUID().toString();
        pairingCodes.put(code, sessionId);
        return ResponseEntity.ok(Map.of("pairingCode", code, "sessionId", sessionId));
    }

    @PostMapping("/pairing/confirm")
    public ResponseEntity<?> confirmPairing(@RequestBody PairingConfirmRequest req) {
        if (!pairingCodes.containsKey(req.getPairingCode())) {
            return ResponseEntity.status(400).body(ApiResponse.error("Invalid pairing code"));
        }
        pairingCodes.remove(req.getPairingCode());
        return ResponseEntity.ok(Map.of("success", true, "userId", profiles.get().getId()));
    }

    @Data
    public static class PairingConfirmRequest {
        private String pairingCode;
        private String deviceName;
    }
}
