package com.homecinema.bootstrap;

import com.homecinema.admin.MediaManagementService;
import com.homecinema.media.stream.StreamService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Lets the updater wait until restarting the server would not interrupt anyone. */
@RestController
public class BusyController {

    private final StreamService streams;
    private final MediaManagementService media;

    public BusyController(StreamService streams, MediaManagementService media) {
        this.streams = streams;
        this.media = media;
    }

    @GetMapping("/api/v1/server/busy")
    public Map<String, Boolean> busy() {
        return Map.of("busy", streams.isBeingWatched() || media.isUploading());
    }
}
