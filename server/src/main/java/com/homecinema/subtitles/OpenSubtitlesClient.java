package com.homecinema.subtitles;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.homecinema.settings.SettingsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/** Minimal client for the OpenSubtitles.com REST API. */
@Component
public class OpenSubtitlesClient {

    private static final String USER_AGENT = "HomeCinema v1.0.0";
    private static final int MAX_SUBTITLE_BYTES = 5 * 1024 * 1024;

    private final SettingsService settings;
    private final ObjectMapper json;
    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public OpenSubtitlesClient(SettingsService settings, ObjectMapper json,
                               @Value("${homecinema.subtitles.baseUrl:https://api.opensubtitles.com/api/v1}") String baseUrl) {
        this.settings = settings;
        this.json = json;
        this.baseUrl = baseUrl;
    }

    public record Result(long fileId, String language, String release, int downloads,
                         boolean hearingImpaired, boolean matchesFile) {}

    /** Searches by the given query parameters; exact matches for the file come first. */
    public List<Result> search(Map<String, String> params) {
        // The API redirects requests whose parameters are not sorted.
        String query = new TreeMap<>(params).entrySet().stream()
                .map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        JsonNode body = send(request("/subtitles?" + query).GET());

        List<Result> results = new ArrayList<>();
        for (JsonNode item : body.path("data")) {
            JsonNode a = item.path("attributes");
            JsonNode file = a.path("files").path(0);
            if (!file.path("file_id").canConvertToLong()) continue;
            String release = a.path("release").asText("");
            if (release.isBlank()) release = file.path("file_name").asText("");
            results.add(new Result(
                    file.path("file_id").asLong(),
                    a.path("language").asText(""),
                    release,
                    a.path("download_count").asInt(0),
                    a.path("hearing_impaired").asBoolean(false),
                    a.path("moviehash_match").asBoolean(false)));
        }
        results.sort(Comparator.comparing(Result::matchesFile).thenComparing(Result::downloads).reversed());
        return results;
    }

    /** Downloads one subtitle as SRT. */
    public byte[] download(long fileId) {
        HttpRequest.Builder request = request("/download")
                .POST(HttpRequest.BodyPublishers.ofString(
                        write(Map.of("file_id", fileId, "sub_format", "srt"))));
        String token = login();
        if (token != null) request.header("Authorization", "Bearer " + token);

        String link = send(request).path("link").asText("");
        if (!link.startsWith("http")) {
            throw new SubtitleException("UNAVAILABLE", 502, "OpenSubtitles did not return a download link");
        }
        try {
            HttpResponse<byte[]> response = http.send(
                    HttpRequest.newBuilder(URI.create(link)).header("User-Agent", USER_AGENT)
                            .timeout(Duration.ofSeconds(30)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            byte[] data = response.body();
            if (response.statusCode() != 200 || data.length == 0 || data.length > MAX_SUBTITLE_BYTES) {
                throw new SubtitleException("UNAVAILABLE", 502, "Could not download the subtitle file");
            }
            return data;
        } catch (IOException e) {
            throw new SubtitleException("UNAVAILABLE", 502, "Could not reach OpenSubtitles");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SubtitleException("UNAVAILABLE", 502, "Interrupted");
        }
    }

    /** A session token when an account is configured; the account raises the daily download limit. */
    private String login() {
        String user = settings.get("subtitles.opensubtitlesUsername", "");
        String password = settings.get("subtitles.opensubtitlesPassword", "");
        if (user.isBlank() || password.isBlank()) return null;
        JsonNode body = send(request("/login").POST(HttpRequest.BodyPublishers.ofString(
                write(Map.of("username", user, "password", password)))));
        String token = body.path("token").asText("");
        return token.isBlank() ? null : token;
    }

    private HttpRequest.Builder request(String path) {
        String key = settings.get("subtitles.opensubtitlesApiKey", "");
        if (key.isBlank()) {
            throw new SubtitleException("NOT_CONFIGURED", 409, "No OpenSubtitles API key in Settings");
        }
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Api-Key", key)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json");
    }

    private JsonNode send(HttpRequest.Builder request) {
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 401 || status == 403) {
                throw new SubtitleException("AUTH", 502, "OpenSubtitles rejected the key or account");
            }
            if (status == 406 || status == 429) {
                throw new SubtitleException("QUOTA", 429, "OpenSubtitles download limit reached");
            }
            if (status != 200) {
                throw new SubtitleException("UNAVAILABLE", 502, "OpenSubtitles answered " + status);
            }
            return json.readTree(response.body());
        } catch (IOException e) {
            throw new SubtitleException("UNAVAILABLE", 502, "Could not reach OpenSubtitles");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SubtitleException("UNAVAILABLE", 502, "Interrupted");
        }
    }

    private String write(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
