package com.homecinema.library.scanner;

import lombok.Data;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class FilenameParser {

    // Movie: "Title (Year)" or "Title.Year."
    private static final Pattern MOVIE_PATTERN = Pattern.compile(
            "^(.+?)\\s*[\\[(]?(\\d{4})[\\])]?\\s*$");

    // Episode: S01E01, s01e01, 1x01, Season 01 Episode 01
    private static final Pattern EPISODE_SXXEXX = Pattern.compile(
            "(?i)S(\\d{1,2})E(\\d{1,2})", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPISODE_NxN = Pattern.compile(
            "(\\d{1,2})x(\\d{2})", Pattern.CASE_INSENSITIVE);

    private static final String[] VIDEO_EXTENSIONS = {".mkv", ".mp4", ".m4v", ".avi", ".mov", ".webm", ".ts"};

    public ParseResult parse(String filename) {
        String name = stripExtension(stripQualityTags(filename));

        // Check for episode patterns first
        Matcher sxeMatch = EPISODE_SXXEXX.matcher(name);
        if (sxeMatch.find()) {
            int season = Integer.parseInt(sxeMatch.group(1));
            int episode = Integer.parseInt(sxeMatch.group(2));
            String title = name.substring(0, sxeMatch.start()).trim().replaceAll("[-_.]", " ").trim();
            return ParseResult.episode(cleanTitle(title), season, episode);
        }

        Matcher nxnMatch = EPISODE_NxN.matcher(name);
        if (nxnMatch.find()) {
            int season = Integer.parseInt(nxnMatch.group(1));
            int episode = Integer.parseInt(nxnMatch.group(2));
            String title = name.substring(0, nxnMatch.start()).trim().replaceAll("[-_.]", " ").trim();
            return ParseResult.episode(cleanTitle(title), season, episode);
        }

        // Try movie pattern
        Matcher movieMatch = MOVIE_PATTERN.matcher(name);
        if (movieMatch.matches()) {
            String title = cleanTitle(movieMatch.group(1));
            int year = Integer.parseInt(movieMatch.group(2));
            return ParseResult.movie(title, year);
        }

        // Fallback: use name as title
        return ParseResult.unknown(cleanTitle(name));
    }

    private String stripExtension(String name) {
        for (String ext : VIDEO_EXTENSIONS) {
            if (name.toLowerCase().endsWith(ext)) {
                return name.substring(0, name.length() - ext.length());
            }
        }
        return name;
    }

    private String stripQualityTags(String name) {
        return name.replaceAll("(?i)(1080p|720p|480p|4k|uhd|bluray|blu-ray|hdrip|bdrip|dvdrip|webrip|web-dl|x264|x265|h264|h265|aac|hevc|remux|proper|repack).*$", "")
                .replaceAll("[._]", " ")
                .trim();
    }

    private String cleanTitle(String title) {
        return title.replaceAll("[._-]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    @Data
    public static class ParseResult {
        public enum MediaType { MOVIE, EPISODE, UNKNOWN }
        private MediaType mediaType;
        private String title;
        private Integer year;
        private Integer season;
        private Integer episode;

        public static ParseResult movie(String title, int year) {
            ParseResult r = new ParseResult();
            r.mediaType = MediaType.MOVIE;
            r.title = title;
            r.year = year;
            return r;
        }

        public static ParseResult episode(String title, int season, int episode) {
            ParseResult r = new ParseResult();
            r.mediaType = MediaType.EPISODE;
            r.title = title;
            r.season = season;
            r.episode = episode;
            return r;
        }

        public static ParseResult unknown(String title) {
            ParseResult r = new ParseResult();
            r.mediaType = MediaType.UNKNOWN;
            r.title = title;
            return r;
        }
    }
}
