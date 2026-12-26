package com.homecinema.bootstrap;

import com.homecinema.config.AppProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Path;

/** Hands the Android TV app to the TV over the home network, so no USB stick is needed. */
@RestController
public class TvAppController {

    private final Path apk;

    public TvAppController(AppProperties props) {
        this.apk = Path.of(props.getDatabase().getPath()).toAbsolutePath().getParent().resolve("tv.apk");
    }

    @GetMapping("/tv.apk")
    public ResponseEntity<Resource> download() {
        if (!Files.isRegularFile(apk)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "application/vnd.android.package-archive")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"homecinema-tv.apk\"")
                .body(new FileSystemResource(apk));
    }
}
