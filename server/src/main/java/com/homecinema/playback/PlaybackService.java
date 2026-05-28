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
import com.homecinema.users.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class PlaybackService {

    private final MediaFileRepository mediaFileRepo;
    private final MediaTrackRepository mediaTrackRepo;
    private final WatchProgressRepository progressRepo;
    private final UserRepository userRepo;
    private final FfmpegService ffmpegService;
    private final AppProperties props;
    private final Set<Long> transcodingIds = ConcurrentHashMap.newKeySet();

    // Self-injection through proxy so @Async actually works (avoids self-invocation bypass)
    @Autowired @Lazy
    private PlaybackService self;

    public PlaybackService(MediaFileRepository mediaFileRepo, MediaTrackRepository mediaTrackRepo,
                           WatchProgressRepository progressRepo, UserRepository userRepo,
                           FfmpegService ffmpegService, AppProperties props) {
        this.mediaFileRepo = mediaFileRepo;
        this.mediaTrackRepo = mediaTrackRepo;
        this.progressRepo = progressRepo;
        this.userRepo = userRepo;
        this.ffmpegService = ffmpegService;
        this.props = props;
    }

    public Map<String, Object> getHlsStatus(Long mediaFileId) {
        MediaFile mf = mediaFileRepo.findByIdWithDetails(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));

        String slug = buildCacheSlug(mf);
        boolean physicallyReady = Path.of(props.getStreaming().getCachePath(), slug, "master.m3u8").toFile().exists();
        boolean effectivelyReady = mf.isHlsReady() && physicallyReady;

        if (!effectivelyReady && !transcodingIds.contains(mediaFileId)) {
            self.prepareHls(mf);
        }
        return Map.of(
                "hlsReady", effectivelyReady,
                "transcoding", transcodingIds.contains(mediaFileId),
                "status", mf.getStatus().name()
        );
    }

    public String getManifestUrl(Long mediaFileId) throws Exception {
        MediaFile mf = mediaFileRepo.findByIdWithDetails(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));

        String slug = buildCacheSlug(mf);
        boolean physicallyReady = Path.of(props.getStreaming().getCachePath(), slug, "master.m3u8").toFile().exists();

        if ((!mf.isHlsReady() || !physicallyReady) && !transcodingIds.contains(mediaFileId)) {
            self.prepareHls(mf);
        }
        return "/hls/" + slug + "/master.m3u8";
    }

    @Async
    public void prepareHls(MediaFile mf) {
        if (!transcodingIds.add(mf.getId())) return;
        try {
            String cacheSlug = buildCacheSlug(mf);
            cleanOldCacheDirs(mf.getId(), cacheSlug);

            log.info("Preparing HLS for media {} ({})", mf.getId(), cacheSlug);
            String profile = isH264(mf.getVideoCodec()) ? "copy" : "auto";
            ffmpegService.generateHls(mf.getPath(), cacheSlug, profile);

            MediaFile fresh = mediaFileRepo.findById(mf.getId()).orElse(mf);
            fresh.setHlsReady(true);
            fresh.setStatus(MediaFile.Status.AVAILABLE);
            mediaFileRepo.save(fresh);
            log.info("HLS ready for media {} ({})", mf.getId(), cacheSlug);
        } catch (Exception e) {
            log.error("HLS preparation failed for media {}: {}", mf.getId(), e.getMessage());
            MediaFile fresh = mediaFileRepo.findById(mf.getId()).orElse(mf);
            fresh.setStatus(MediaFile.Status.FAILED);
            mediaFileRepo.save(fresh);
        } finally {
            transcodingIds.remove(mf.getId());
        }
    }

    private String buildCacheSlug(MediaFile mf) {
        StringBuilder slug = new StringBuilder(mf.getId().toString());
        if (mf.getTitle() != null) {
            String title = mf.getTitle().getTitle()
                    .replaceAll("[^a-zA-Z0-9]+", "_")
                    .replaceAll("^_+|_+$", "");
            if (title.length() > 30) title = title.substring(0, 30);
            slug.append("_").append(title);
            if (mf.getEpisode() != null) {
                slug.append(String.format("_S%02dE%02d",
                        mf.getEpisode().getSeasonNumber(),
                        mf.getEpisode().getEpisodeNumber()));
            }
        } else {
            String filename = Path.of(mf.getPath()).getFileName().toString();
            filename = filename.replaceAll("[^a-zA-Z0-9]+", "_");
            if (filename.length() > 20) filename = filename.substring(0, 20);
            slug.append("_").append(filename);
        }
        return slug.toString();
    }

    private void cleanOldCacheDirs(Long mediaFileId, String currentSlug) {
        File cacheRoot = new File(props.getStreaming().getCachePath());
        File[] old = cacheRoot.listFiles(f -> f.isDirectory()
                && !f.getName().equals(currentSlug)
                && (f.getName().equals(mediaFileId.toString()) || f.getName().startsWith(mediaFileId + "_")));
        if (old == null) return;
        for (File dir : old) {
            deleteDirRecursive(dir.toPath());
            log.info("Cleaned stale HLS cache dir: {}", dir.getName());
        }
    }

    public static void deleteDirRecursive(Path dir) {
        try {
            Files.walk(dir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(p -> { try { Files.delete(p); } catch (Exception ignored) {} });
        } catch (Exception ignored) {}
    }

    private boolean isH264(String codec) {
        return codec != null && (codec.toLowerCase().contains("264") || codec.equalsIgnoreCase("avc1"));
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
        String slug = buildCacheSlug(mf);
        Path vttPath = Path.of(props.getStreaming().getCachePath(), slug, "sub_" + trackId + ".vtt");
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
        User user = getSystemUser();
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
        User user = getSystemUser();
        MediaFile mf = mediaFileRepo.findById(mediaFileId)
                .orElseThrow(() -> new NoSuchElementException("Media file not found: " + mediaFileId));
        return progressRepo.findByUserAndMediaFile(user, mf)
                .map(wp -> Map.<String, Object>of(
                        "positionSec", wp.getPositionSec(),
                        "durationSec", wp.getDurationSec(),
                        "completed", wp.isCompleted()))
                .orElse(Map.of("positionSec", 0, "durationSec", 0, "completed", false));
    }

    public List<Map<String, Object>> getContinueWatching(int limit) {
        User user = getSystemUser();
        return progressRepo.findContinueWatching(user, PageRequest.of(0, limit))
                .stream().map(wp -> {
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
                    }
                    item.put("updatedAt", wp.getUpdatedAt());
                    return item;
                }).toList();
    }

    private User getSystemUser() {
        return userRepo.findAll().stream().findFirst()
                .orElseGet(() -> userRepo.save(new User("system", "no-login", "ADMIN")));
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
