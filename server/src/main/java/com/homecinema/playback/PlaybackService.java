package com.homecinema.playback;

import com.homecinema.config.AppProperties;
import com.homecinema.media.ffmpeg.FfmpegService;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.media.model.MediaTrack;
import com.homecinema.media.model.MediaTrackRepository;
import com.homecinema.playback.model.WatchProgress;
import com.homecinema.playback.model.WatchProgressRepository;
import com.homecinema.users.User;
import com.homecinema.users.CurrentProfile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

@Slf4j
@Service
public class PlaybackService {

    private final MediaFileRepository mediaFileRepo;
    private final MediaTrackRepository mediaTrackRepo;
    private final WatchProgressRepository progressRepo;
    private final CurrentProfile profiles;
    private final FfmpegService ffmpegService;
    private final AppProperties props;

    public PlaybackService(MediaFileRepository mediaFileRepo, MediaTrackRepository mediaTrackRepo,
                           WatchProgressRepository progressRepo, CurrentProfile profiles,
                           FfmpegService ffmpegService, AppProperties props) {
        this.mediaFileRepo = mediaFileRepo;
        this.mediaTrackRepo = mediaTrackRepo;
        this.progressRepo = progressRepo;
        this.profiles = profiles;
        this.ffmpegService = ffmpegService;
        this.props = props;
    }

    public List<Map<String, Object>> getTracks(Long mediaFileId) {
        MediaFile mf = mediaFileRepo.findById(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));
        List<MediaTrack> tracks = mediaTrackRepo.findByMediaFile(mf);
        return tracks.stream().map(this::trackToMap).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdjacentEpisodes(Long mediaFileId) {
        MediaFile current = mediaFileRepo.findById(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));
        Map<String, Object> result = new HashMap<>();
        result.put("prev", null);
        result.put("next", null);
        if (current.getTitle() != null) {
            result.put("titleId", current.getTitle().getId());
            result.put("name", current.getTitle().getTitle());
        } else {
            result.put("name", new java.io.File(current.getPath()).getName());
        }
        if (current.getEpisode() != null) {
            result.put("season", current.getEpisode().getSeasonNumber());
            result.put("episode", current.getEpisode().getEpisodeNumber());
            result.put("episodeTitle", current.getEpisode().getEpisodeTitle());
        }
        if (current.getEpisode() == null || current.getTitle() == null) return result;
        List<MediaFile> episodes = mediaFileRepo.findByTitle(current.getTitle()).stream()
                .filter(mf -> mf.getEpisode() != null && mf.getStatus() == MediaFile.Status.AVAILABLE)
                .sorted(Comparator.comparingInt((MediaFile mf) -> mf.getEpisode().getSeasonNumber())
                        .thenComparingInt(mf -> mf.getEpisode().getEpisodeNumber()))
                .toList();
        int idx = -1;
        for (int i = 0; i < episodes.size(); i++) {
            if (episodes.get(i).getId().equals(current.getId())) { idx = i; break; }
        }
        if (idx < 0) return result;
        if (idx > 0) {
            MediaFile prev = episodes.get(idx - 1);
            result.put("prev", prev.getId());
            result.put("prevSeason", prev.getEpisode().getSeasonNumber());
            result.put("prevEpisode", prev.getEpisode().getEpisodeNumber());
            result.put("prevTitle", prev.getEpisode().getEpisodeTitle() != null ? prev.getEpisode().getEpisodeTitle() : "");
        }
        if (idx < episodes.size() - 1) {
            MediaFile next = episodes.get(idx + 1);
            result.put("next", next.getId());
            result.put("nextSeason", next.getEpisode().getSeasonNumber());
            result.put("nextEpisode", next.getEpisode().getEpisodeNumber());
            result.put("nextTitle", next.getEpisode().getEpisodeTitle() != null ? next.getEpisode().getEpisodeTitle() : "");
        }
        return result;
    }

    public String getSubtitleVtt(Long mediaFileId, Long trackId) throws Exception {
        MediaFile mf = mediaFileRepo.findByIdWithDetails(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));
        MediaTrack track = mediaTrackRepo.findById(trackId)
                .orElseThrow(() -> new NoSuchElementException("Track not found: " + trackId));
        // Keyed by the file's date so a replaced video does not keep the old subtitles.
        String version = mediaFileId + "_" + Long.toHexString(new File(mf.getPath()).lastModified() / 1000);
        Path vttPath = Path.of(props.getStreaming().getCachePath(), "subs", version, "sub_" + trackId + ".vtt");
        if (!vttPath.toFile().exists()) {
            Files.createDirectories(vttPath.getParent());
            if (track.getSource() == MediaTrack.Source.EXTERNAL) {
                String ext = track.getCodec() != null ? track.getCodec().toLowerCase() : "";
                if ("vtt".equals(ext)) {
                    Files.copy(Path.of(track.getExternalPath()), vttPath);
                } else {
                    ffmpegService.extractSubtitles(track.getExternalPath(), 0, vttPath);
                }
            } else {
                ffmpegService.extractSubtitles(mf.getPath(), track.getStreamIndex(), vttPath);
        }
        }
        return Files.readString(vttPath);
    }

    @Transactional
    public void saveProgress(Long mediaFileId, int positionSec, int durationSec) {
        User user = profiles.get();
        MediaFile mf = mediaFileRepo.findById(mediaFileId).orElseThrow();
        WatchProgress wp = progressRepo.findByUserAndMediaFile(user, mf)
                .orElse(new WatchProgress());
        wp.setUser(user);
        wp.setMediaFile(mf);
        wp.setPositionSec(positionSec);
        wp.setDurationSec(durationSec);
        wp.setCompleted(durationSec > 0 && positionSec >= durationSec * 0.9);
        progressRepo.save(wp);
    }

    public Map<String, Object> getProgress(Long mediaFileId) {
        User user = profiles.get();
        MediaFile mf = mediaFileRepo.findById(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));
        return progressRepo.findByUserAndMediaFile(user, mf)
                .map(wp -> Map.<String, Object>of(
                        "positionSec", wp.getPositionSec(),
                        "durationSec", wp.getDurationSec(),
                        "completed", wp.isCompleted()))
                .orElse(Map.of("positionSec", 0, "durationSec", 0, "completed", false));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getContinueWatching(int limit) {
        User user = profiles.get();
        // One entry per title: of a series, only the episode watched last.
        Set<Object> seen = new HashSet<>();
        return progressRepo.findContinueWatching(user, PageRequest.of(0, limit * 5))
                .stream().filter(wp -> {
                    MediaFile file = wp.getMediaFile();
                    return seen.add(file.getTitle() != null ? file.getTitle().getId() : "file " + file.getId());
                }).limit(limit).map(wp -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    MediaFile mf = wp.getMediaFile();
                    item.put("mediaFileId", mf.getId());
                    item.put("positionSec", wp.getPositionSec());
                    item.put("durationSec", wp.getDurationSec());
                    item.put("progressPercent", wp.getDurationSec() > 0 ? (wp.getPositionSec() * 100 / wp.getDurationSec()) : 0);
                    if (mf.getTitle() != null) {
                        item.put("titleId", mf.getTitle().getId());
                        item.put("titleName", mf.getTitle().getTitle());
                        item.put("posterPath", mf.getTitle().getPosterPath());
                        item.put("backdropPath", mf.getTitle().getBackdropPath());
                    } else {
                        item.put("titleName", new java.io.File(mf.getPath()).getName());
                    }
                    if (mf.getEpisode() != null) {
                        item.put("season", mf.getEpisode().getSeasonNumber());
                        item.put("episode", mf.getEpisode().getEpisodeNumber());
                    }
                    item.put("updatedAt", wp.getUpdatedAt());
                    return item;
                }).toList();
    }

    private Map<String, Object> trackToMap(MediaTrack t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("type", t.getType().name());
        m.put("source", t.getSource().name());
        m.put("codec", t.getCodec());
        m.put("languageCode", t.getLanguageCode());
        m.put("displayName", t.getDisplayName());
        m.put("isDefault", t.isDefault());
        m.put("isForced", t.isForced());
        m.put("isCommentary", t.isCommentary());
        m.put("channels", t.getChannels());
        m.put("streamIndex", t.getStreamIndex());
        return m;
    }
}
