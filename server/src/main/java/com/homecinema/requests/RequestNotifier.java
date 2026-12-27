package com.homecinema.requests;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homecinema.settings.SettingsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Tells the owner what was requested, through ntfy.sh. Off until a topic is set; anyone who knows
 * the topic can read it, so it is a long random name.
 */
@Slf4j
@Component
public class RequestNotifier {

    public static final String TOPIC_SETTING = "notifications.ntfyTopic";
    private static final Pattern TOPIC = Pattern.compile("[A-Za-z0-9_-]{8,64}");

    private final SettingsService settings;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    public RequestNotifier(SettingsService settings, ObjectMapper mapper) {
        this.settings = settings;
        this.mapper = mapper;
    }

    /** Sends without waiting: a request must not fail or be slow because of the notice. */
    public void requested(String title, boolean series) {
        String topic = settings.get(TOPIC_SETTING, "").strip();
        if (!TOPIC.matcher(topic).matches()) return;
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "topic", topic,
                    "title", "HomeCinema",
                    "message", (series ? "Serie solicitada: " : "Película solicitada: ") + title));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://ntfy.sh/"))
                    .timeout(Duration.ofSeconds(15))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            http.sendAsync(request, HttpResponse.BodyHandlers.discarding()).whenComplete((response, error) -> {
                if (error != null || response.statusCode() != 200) log.warn("The request notice was not sent");
            });
        } catch (Exception e) {
            log.warn("The request notice was not sent: {}", e.toString());
        }
    }
}
