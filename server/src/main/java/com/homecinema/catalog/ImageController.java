package com.homecinema.catalog;

import com.homecinema.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Serves TMDb artwork through this server and keeps a copy. Many TVs cannot reach the image
 * site themselves (old certificates, no internet access).
 */
@Slf4j
@RestController
public class ImageController {

    private static final Set<String> SIZES = Set.of("w92", "w185", "w342", "w500", "w780", "w1280");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]+\\.(jpg|png)");

    private final AppProperties props;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public ImageController(AppProperties props) {
        this.props = props;
    }

    @GetMapping("/posters/tmdb/{size}/{name}")
    public ResponseEntity<Resource> image(@PathVariable String size, @PathVariable String name)
            throws IOException, InterruptedException {
        if (!SIZES.contains(size) || !NAME.matcher(name).matches()) return ResponseEntity.notFound().build();

        Path file = Path.of(props.getPoster().getCachePath(), "tmdb", size, name);
        if (!Files.isRegularFile(file) && !download(size, name, file)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(name.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
                .body(new FileSystemResource(file));
    }

    private boolean download(String size, String name, Path file) throws IOException, InterruptedException {
        URI source = URI.create(props.getMetadata().getPosterBaseUrl() + "/" + size + "/" + name);
        Files.createDirectories(file.getParent());
        // Written aside and moved, so two requests never see half an image.
        Path partial = Files.createTempFile(file.getParent(), "dl", ".part");
        try {
            HttpResponse<Path> response = http.send(
                    HttpRequest.newBuilder(source).timeout(Duration.ofSeconds(20)).GET().build(),
                    HttpResponse.BodyHandlers.ofFile(partial));
            if (response.statusCode() != 200) return false;
            Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException e) {
            log.warn("Could not download {}: {}", source, e.getMessage());
            return Files.isRegularFile(file);
        } finally {
            Files.deleteIfExists(partial);
        }
    }
}
