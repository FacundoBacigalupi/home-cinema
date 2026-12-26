package com.homecinema.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;
import java.util.regex.Pattern;

/** There is no login, so only pages served from this computer or the local network may call the API. */
@Configuration
public class CorsConfig {

    private static final String OCTET = "(25[0-5]|2[0-4]\\d|1?\\d?\\d)";

    private static final Pattern LOCAL_ORIGIN = Pattern.compile("https?://("
            + "localhost|127\\.0\\.0\\.1|homecinema\\.local"
            + "|10(\\." + OCTET + "){3}"
            + "|192\\.168(\\." + OCTET + "){2}"
            + "|172\\.(1[6-9]|2\\d|3[01])(\\." + OCTET + "){2}"
            + ")(:\\d{1,5})?");

    static boolean isLocalOrigin(String origin) {
        return origin != null && LOCAL_ORIGIN.matcher(origin).matches();
    }

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration() {
            @Override
            public String checkOrigin(String origin) {
                return isLocalOrigin(origin) ? origin : null;
            }
        };
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        source.registerCorsConfiguration("/hls/**", config);
        return new CorsFilter(source);
    }
}
