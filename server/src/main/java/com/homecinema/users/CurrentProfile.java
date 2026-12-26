package com.homecinema.users;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The profile the current request belongs to, sent by the web app in the X-Profile-Id header.
 * Profiles only separate progress and requests; they are not accounts and protect nothing.
 */
@Component
public class CurrentProfile {

    public static final String HEADER = "X-Profile-Id";

    private final UserRepository userRepo;

    public CurrentProfile(UserRepository userRepo) {
        this.userRepo = userRepo;
    }

    /** The requested profile, or the main one when there is no header or it no longer exists. */
    public User get() {
        Long id = requestedId();
        if (id != null) {
            User user = userRepo.findById(id).orElse(null);
            if (user != null) return user;
        }
        return main();
    }

    /** The oldest profile. It always exists and cannot be deleted. */
    public User main() {
        return userRepo.findFirstByOrderByIdAsc()
                .orElseGet(() -> userRepo.save(new User("system", "no-login", "ADMIN")));
    }

    private Long requestedId() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        String value = request.getHeader(HEADER);
        if (value == null) return null;
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
