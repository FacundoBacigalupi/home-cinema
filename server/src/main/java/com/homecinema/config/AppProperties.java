package com.homecinema.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "homecinema")
public class AppProperties {

    private String mode = "portable";
    private Media media = new Media();
    private Database database = new Database();
    private Metadata metadata = new Metadata();
    private Streaming streaming = new Streaming();
    private Ffmpeg ffmpeg = new Ffmpeg();
    private Security security = new Security();
    private Poster poster = new Poster();
    private Logging logging = new Logging();

    @Data
    public static class Media {
        private String moviesPath = "./media/movies";
        private String seriesPath = "./media/series";
        private String incomingPath = "./media/incoming";
        private boolean watchChanges = true;
        private int scanIntervalMinutes = 60;
    }

    @Data
    public static class Database {
        private String type = "sqlite";
        private String path = "./data/homecinema.db";
    }

    @Data
    public static class Metadata {
        private String provider = "tmdb";
        private String apiKey = "";
        private String defaultLanguage = "en-US";
        private String fallbackLanguage = "en-US";
        private String posterBaseUrl = "https://image.tmdb.org/t/p";
        private int cacheDays = 7;
    }

    @Data
    public static class Streaming {
        private String protocol = "hls";
        private String cachePath = "./cache/hls";
        private String defaultProfile = "auto";
        private boolean prepareOnDemand = true;
        private int segmentDuration = 6;
    }

    @Data
    public static class Ffmpeg {
        // Defaults to system PATH if available, otherwise tries ./bin/, tools/ffmpeg/, or custom path
        // Can be overridden via HOMECINEMA_FFMPEG and HOMECINEMA_FFPROBE env vars
        private String ffmpegPath = "ffmpeg";
        private String ffprobePath = "ffprobe";
    }

    @Data
    public static class Security {
        private boolean lanOnly = true;
        private boolean requireLogin = true;
        private String jwtSecret = "homecinema-default-secret";
        private long jwtExpirationMs = 2592000000L; // 30 days
    }

    @Data
    public static class Poster {
        private String cachePath = "./metadata/posters";
    }

    @Data
    public static class Logging {
        private String path = "./logs";
    }
}
