package com.homecinema.users;

import com.homecinema.common.ApiResponse;
import com.homecinema.playback.model.WatchProgressRepository;
import com.homecinema.requests.model.Request;
import com.homecinema.requests.model.RequestRepository;
import lombok.Data;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {

    private static final int MAX_NAME_LENGTH = 24;

    private final UserRepository userRepo;
    private final CurrentProfile currentProfile;
    private final WatchProgressRepository progressRepo;
    private final RequestRepository requestRepo;

    public ProfileController(UserRepository userRepo, CurrentProfile currentProfile,
                             WatchProgressRepository progressRepo, RequestRepository requestRepo) {
        this.userRepo = userRepo;
        this.currentProfile = currentProfile;
        this.progressRepo = progressRepo;
        this.requestRepo = requestRepo;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        Long mainId = currentProfile.main().getId();
        return userRepo.findAll().stream().map(u -> toMap(u, mainId)).toList();
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateProfile body) {
        String name = body.getName() == null ? "" : body.getName().trim();
        if (name.isEmpty() || name.length() > MAX_NAME_LENGTH) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Invalid name"));
        }
        if (userRepo.existsByUsername(name)) {
            return ResponseEntity.status(409).body(ApiResponse.error("Name already used"));
        }
        Long mainId = currentProfile.main().getId();
        User user = userRepo.save(new User(name, "no-login", "USER"));
        return ResponseEntity.ok(toMap(user, mainId));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> delete(@PathVariable Long id) {
        User main = currentProfile.main();
        if (main.getId().equals(id)) {
            return ResponseEntity.badRequest().body(ApiResponse.error("The main profile cannot be deleted"));
        }
        User user = userRepo.findById(id).orElse(null);
        if (user == null) return ResponseEntity.notFound().build();

        progressRepo.deleteByUser(user);
        // Requests stay on the list, under the main profile.
        for (Request request : requestRepo.findByUserOrderByCreatedAtDesc(user)) {
            if (requestRepo.existsByUserAndTitleId(main, request.getTitle().getId())) {
                requestRepo.delete(request);
            } else {
                request.setUser(main);
                requestRepo.save(request);
            }
        }
        userRepo.delete(user);
        return ResponseEntity.ok(ApiResponse.ok("Profile deleted"));
    }

    private Map<String, Object> toMap(User user, Long mainId) {
        return Map.of("id", user.getId(), "name", user.getUsername(), "isMain", user.getId().equals(mainId));
    }

    @Data
    public static class CreateProfile {
        private String name;
    }
}
