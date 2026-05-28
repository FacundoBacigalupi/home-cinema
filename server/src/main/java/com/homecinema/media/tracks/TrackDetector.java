package com.homecinema.media.tracks;

import com.homecinema.media.ffmpeg.FfprobeResult;
import com.homecinema.media.ffmpeg.StreamInfo;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaTrack;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TrackDetector {

    private static final Set<String> SUBTITLE_EXTENSIONS = Set.of("srt", "vtt", "ass", "ssa");
    private static final Set<String> COMMENTARY_KEYWORDS = Set.of("commentary", "director", "comment", "descripcion", "description", "dvs", "sdh");
    private static final Pattern LANG_SUFFIX = Pattern.compile(".*\\.([a-z]{2,3}(?:-[A-Z0-9]+)?)\\.(srt|vtt|ass|ssa)$", Pattern.CASE_INSENSITIVE);

    public List<MediaTrack> detectTracks(MediaFile mediaFile, FfprobeResult probe) {
        List<MediaTrack> tracks = new ArrayList<>();
        int subtitleIdx = 0;

        for (StreamInfo si : probe.getStreams()) {
            MediaTrack track = new MediaTrack();
            track.setMediaFile(mediaFile);
            track.setStreamIndex(si.getIndex());
            track.setDefault(si.isDefault());
            track.setForced(si.isForced());
            track.setSource(MediaTrack.Source.EMBEDDED);
            track.setCodec(si.getCodecName());
            track.setLanguageCode(si.getLanguage());

            switch (si.getCodecType()) {
                case "video" -> {
                    track.setType(MediaTrack.Type.VIDEO);
                    track.setDisplayName("Video " + si.getWidth() + "x" + si.getHeight());
                }
                case "audio" -> {
                    track.setType(MediaTrack.Type.AUDIO);
                    track.setBitrate((int) si.getBitRate());
                    String channelStr = channelLabel(si.getChannels());
                    track.setChannels(channelStr);
                    track.setDisplayName(buildAudioDisplayName(si));
                    track.setCommentary(isCommentary(si.getTitle()));
                }
                case "subtitle" -> {
                    track.setType(MediaTrack.Type.SUBTITLE);
                    track.setDisplayName(buildSubtitleDisplayName(si));
                    track.setCommentary(isCommentary(si.getTitle()));
                    subtitleIdx++;
                }
                default -> { continue; }
            }
            tracks.add(track);
        }

        // Detect external subtitle files
        File mediaDir = new File(mediaFile.getPath()).getParentFile();
        String baseName = stripExtension(new File(mediaFile.getPath()).getName());
        File[] siblings = mediaDir.listFiles();
        if (siblings != null) {
            for (File sibling : siblings) {
                String name = sibling.getName().toLowerCase();
                if (!isSubtitleFile(name)) continue;
                if (!name.startsWith(baseName.toLowerCase())) continue;
                MediaTrack ext = buildExternalSubtitleTrack(mediaFile, sibling, subtitleIdx++);
                tracks.add(ext);
            }
        }

        return tracks;
    }

    private MediaTrack buildExternalSubtitleTrack(MediaFile mediaFile, File file, int index) {
        MediaTrack track = new MediaTrack();
        track.setMediaFile(mediaFile);
        track.setStreamIndex(1000 + index);
        track.setType(MediaTrack.Type.SUBTITLE);
        track.setSource(MediaTrack.Source.EXTERNAL);
        track.setExternalPath(file.getAbsolutePath());
        String lang = detectLanguageFromFilename(file.getName());
        track.setLanguageCode(lang);
        track.setDisplayName(buildExternalSubtitleName(lang, file.getName()));
        String ext = file.getName().substring(file.getName().lastIndexOf('.') + 1);
        track.setCodec(ext);
        return track;
    }

    private String detectLanguageFromFilename(String filename) {
        Matcher m = LANG_SUFFIX.matcher(filename);
        if (m.matches()) {
            return normalizeLanguageCode(m.group(1));
        }
        String lower = filename.toLowerCase();
        if (lower.contains("spanish") || lower.contains("español") || lower.contains("espanol") || lower.contains("latino")) return "es";
        if (lower.contains("english")) return "en";
        if (lower.contains("french") || lower.contains("francais")) return "fr";
        if (lower.contains("portuguese")) return "pt";
        return "und";
    }

    private String normalizeLanguageCode(String code) {
        if (code == null) return "und";
        return switch (code.toLowerCase()) {
            case "eng" -> "en";
            case "spa", "esp" -> "es";
            case "jpn" -> "ja";
            case "por" -> "pt";
            case "fre", "fra" -> "fr";
            default -> code.toLowerCase();
        };
    }

    private String buildAudioDisplayName(StreamInfo si) {
        StringBuilder sb = new StringBuilder();
        String langDisplay = languageDisplayName(si.getLanguage());
        if (!langDisplay.isBlank()) sb.append(langDisplay).append(" ");
        if (!si.getTitle().isBlank() && !si.getTitle().equals(si.getLanguage())) {
            sb.append("(").append(si.getTitle()).append(") ");
        }
        sb.append(channelLabel(si.getChannels()));
        return sb.toString().trim();
    }

    private String buildSubtitleDisplayName(StreamInfo si) {
        String lang = languageDisplayName(si.getLanguage());
        if (!si.getTitle().isBlank()) return si.getTitle();
        return lang.isBlank() ? "Unknown" : lang;
    }

    private String buildExternalSubtitleName(String langCode, String filename) {
        String lang = languageDisplayName(langCode);
        return lang.isBlank() ? filename : lang;
    }

    private String languageDisplayName(String code) {
        if (code == null || code.isBlank() || "und".equals(code)) return "";
        return switch (code.toLowerCase()) {
            case "en" -> "English";
            case "es", "es-419" -> "Español";
            case "es-es" -> "Español (España)";
            case "pt" -> "Português";
            case "fr" -> "Français";
            case "de" -> "Deutsch";
            case "ja" -> "日本語";
            case "ko" -> "한국어";
            case "zh" -> "中文";
            case "it" -> "Italiano";
            case "ar" -> "العربية";
            case "ru" -> "Русский";
            default -> code;
        };
    }

    private String channelLabel(int channels) {
        return switch (channels) {
            case 1 -> "Mono";
            case 2 -> "2.0";
            case 6 -> "5.1";
            case 8 -> "7.1";
            default -> channels > 0 ? channels + "ch" : "";
        };
    }

    private boolean isCommentary(String title) {
        if (title == null) return false;
        String lower = title.toLowerCase();
        return COMMENTARY_KEYWORDS.stream().anyMatch(lower::contains);
    }

    private boolean isSubtitleFile(String name) {
        return SUBTITLE_EXTENSIONS.stream().anyMatch(ext -> name.endsWith("." + ext));
    }

    private String stripExtension(String filename) {
        int i = filename.lastIndexOf('.');
        return i > 0 ? filename.substring(0, i) : filename;
    }
}
