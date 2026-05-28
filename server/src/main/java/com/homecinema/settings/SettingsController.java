package com.homecinema.settings;

import com.homecinema.common.ApiResponse;
import com.homecinema.config.AppProperties;
import com.homecinema.users.User;
import com.homecinema.users.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

    private final SettingsService settingsService;
    private final UserRepository userRepo;
    private final AppProperties props;

    public SettingsController(SettingsService settingsService, UserRepository userRepo, AppProperties props) {
        this.settingsService = settingsService;
        this.userRepo = userRepo;
        this.props = props;
    }

    @GetMapping
    public ResponseEntity<?> getSettings() {
        Map<String, String> settings = settingsService.getAllGlobal();
        return ResponseEntity.ok(settings);
    }

    @PatchMapping
    public ResponseEntity<?> updateSettings(@RequestBody Map<String, String> updates) {
        updates.forEach((k, v) -> settingsService.set(k, v, "global"));
        return ResponseEntity.ok(ApiResponse.ok("Settings updated"));
    }

    @GetMapping("/languages")
    public ResponseEntity<?> getLanguages() {
        return ResponseEntity.ok(List.of(
                Map.of("code", "en", "name", "English"),
                Map.of("code", "es", "name", "Español")
        ));
    }

    @GetMapping("/media-paths")
    public ResponseEntity<?> getMediaPaths() {
        return ResponseEntity.ok(Map.of(
                "moviesPath", props.getMedia().getMoviesPath(),
                "seriesPath", props.getMedia().getSeriesPath(),
                "incomingPath", props.getMedia().getIncomingPath()
        ));
    }

    @PatchMapping("/user-preferences")
    public ResponseEntity<?> updateUserPreferences(@RequestBody Map<String, String> prefs) {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepo.findByUsername(username).orElseThrow();
        if (prefs.containsKey("preferredUiLanguage")) {
            user.setPreferredUiLanguage(prefs.get("preferredUiLanguage"));
        }
        if (prefs.containsKey("preferredContentLanguage")) {
            user.setPreferredContentLanguage(prefs.get("preferredContentLanguage"));
        }
        userRepo.save(user);
        return ResponseEntity.ok(ApiResponse.ok("Preferences updated"));
    }
}
