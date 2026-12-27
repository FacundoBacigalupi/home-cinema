package com.homecinema.bootstrap;

import com.homecinema.config.AppProperties;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.io.IOException;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import java.nio.file.Path;

/** Hands the Android TV app to the TV over the home network, so no USB stick is needed. */
@RestController
public class TvAppController {

    private final Path apk;

    public TvAppController(AppProperties props) {
        this.apk = Path.of(props.getDatabase().getPath()).toAbsolutePath().getParent().resolve("tv.apk");
    }

    /** The version build.ps1 wrote next to the APK, which the TV app compares with its own. */
    @GetMapping("/tv.apk.version")
    public ResponseEntity<String> version() throws IOException {
        Path file = apk.resolveSibling("tv.apk.version");
        if (!Files.isRegularFile(apk) || !Files.isRegularFile(file)) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .contentType(MediaType.TEXT_PLAIN)
                .body(Files.readString(file).strip());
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
