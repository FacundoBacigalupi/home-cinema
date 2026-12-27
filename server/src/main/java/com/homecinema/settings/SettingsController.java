package com.homecinema.settings;

import com.homecinema.common.ApiResponse;
import com.homecinema.config.AppProperties;
import com.homecinema.users.User;
import com.homecinema.users.CurrentProfile;
import com.homecinema.users.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

    /** The only keys the API may write. */
    private static final Set<String> EDITABLE = Set.of(
            "metadata.tmdbApiKey", "metadata.region", "ui.defaultLanguage", "notifications.ntfyTopic", "subtitles.opensubtitlesApiKey",
            "subtitles.opensubtitlesUsername", "subtitles.opensubtitlesPassword");

    /** Written through the API but never sent back. */
    private static final String PASSWORD = "subtitles.opensubtitlesPassword";

    private final SettingsService settingsService;
    private final CurrentProfile profiles;
    private final UserRepository userRepo;
    private final AppProperties props;

    public SettingsController(SettingsService settingsService, UserRepository userRepo, AppProperties props,
                              CurrentProfile profiles) {
        this.settingsService = settingsService;
        this.userRepo = userRepo;
        this.props = props;
        this.profiles = profiles;
    }

    @GetMapping
    public ResponseEntity<?> getSettings() {
        Map<String, String> settings = settingsService.getAllGlobal();
        settings.remove(PASSWORD);
        return ResponseEntity.ok(settings);
    }

    @PatchMapping
    public ResponseEntity<?> updateSettings(@RequestBody Map<String, String> updates) {
        List<String> unknown = updates.keySet().stream().filter(k -> !EDITABLE.contains(k)).sorted().toList();
        if (!unknown.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Unknown settings: " + String.join(", ", unknown)));
        }
        if (updates.values().stream().anyMatch(v -> v == null || v.length() > 512)) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid value"));
        }
        updates.forEach((k, v) -> settingsService.set(k, v.trim(), "global"));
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
        User user = profiles.get();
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
