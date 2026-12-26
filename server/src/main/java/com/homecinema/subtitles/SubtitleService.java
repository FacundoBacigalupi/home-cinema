package com.homecinema.subtitles;

import com.homecinema.catalog.model.Title;
import com.homecinema.config.AppProperties;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.media.model.MediaTrack;
import com.homecinema.media.model.MediaTrackRepository;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Finds subtitles online and keeps the downloaded ones beside the database, not in the media folders. */
@Service
public class SubtitleService {

    private final MediaFileRepository mediaFileRepo;
    private final MediaTrackRepository mediaTrackRepo;
    private final OpenSubtitlesClient client;
    private final AppProperties props;

    public SubtitleService(MediaFileRepository mediaFileRepo, MediaTrackRepository mediaTrackRepo,
                           OpenSubtitlesClient client, AppProperties props) {
        this.mediaFileRepo = mediaFileRepo;
        this.mediaTrackRepo = mediaTrackRepo;
        this.client = client;
        this.props = props;
    }

    public List<OpenSubtitlesClient.Result> search(Long mediaFileId, String languages) {
        MediaFile mf = find(mediaFileId);
        Map<String, String> params = new HashMap<>();
        params.put("languages", cleanLanguages(languages));

        Title title = mf.getTitle();
        boolean known = title != null && "tmdb".equals(title.getProvider())
                && title.getExternalId().matches("\\d+");
        if (known && mf.getEpisode() != null) {
            params.put("parent_tmdb_id", title.getExternalId());
            params.put("season_number", String.valueOf(mf.getEpisode().getSeasonNumber()));
            params.put("episode_number", String.valueOf(mf.getEpisode().getEpisodeNumber()));
        } else if (known) {
            params.put("tmdb_id", title.getExternalId());
        } else {
            params.put("query", queryFromFileName(Path.of(mf.getPath()).getFileName().toString()));
        }
        try {
            String hash = MovieHash.of(Path.of(mf.getPath()));
            if (hash != null) params.put("moviehash", hash);
        } catch (IOException e) {
            throw new SubtitleException("FILE_MISSING", 404, "The video file cannot be read");
        }
        return client.search(params);
    }

    public MediaTrack download(Long mediaFileId, long fileId, String language, String release) {
        MediaFile mf = find(mediaFileId);
        String lang = language != null && language.matches("[A-Za-z]{2,3}(-[A-Za-z]{2})?")
                ? language.toLowerCase(Locale.ROOT) : "und";
        Path target = directory().resolve(String.valueOf(mediaFileId)).resolve(fileId + "." + lang + ".srt")
                .toAbsolutePath();
        String externalPath = target.toString();

        Optional<MediaTrack> existing = mediaTrackRepo.findByMediaFileAndType(mf, MediaTrack.Type.SUBTITLE).stream()
                .filter(t -> externalPath.equals(t.getExternalPath()))
                .findFirst();
        if (existing.isPresent() && Files.exists(target)) return existing.get();

        byte[] data = client.download(fileId);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
        } catch (IOException e) {
            throw new SubtitleException("UNAVAILABLE", 500, "Could not save the subtitle");
        }
        MediaTrack track = existing.orElseGet(MediaTrack::new);
        track.setMediaFile(mf);
        track.setType(MediaTrack.Type.SUBTITLE);
        track.setSource(MediaTrack.Source.EXTERNAL);
        track.setCodec("srt");
        track.setLanguageCode(lang);
        String name = release == null || release.isBlank() ? "OpenSubtitles" : release.strip();
        track.setDisplayName(lang.toUpperCase(Locale.ROOT) + " · " + name.substring(0, Math.min(name.length(), 60)));
        track.setExternalPath(externalPath);
        return mediaTrackRepo.save(track);
    }

    static String cleanLanguages(String languages) {
        String cleaned = Arrays.stream(languages == null ? new String[0] : languages.toLowerCase(Locale.ROOT).split(","))
                .map(String::strip)
                .filter(l -> l.matches("[a-z]{2,3}(-[a-z]{2})?"))
                .distinct().sorted()
                .reduce((a, b) -> a + "," + b)
                .orElse("");
        return cleaned.isEmpty() ? "en,es" : cleaned;
    }

    static String queryFromFileName(String fileName) {
        return fileName.replaceFirst("\\.[^.]+$", "").replaceAll("[._]+", " ").strip();
    }

    private Path directory() {
        Path parent = Path.of(props.getDatabase().getPath()).toAbsolutePath().getParent();
        return parent.resolve("subtitles");
    }

    private MediaFile find(Long mediaFileId) {
        return mediaFileRepo.findByIdWithDetails(mediaFileId)
                .orElseThrow(() -> new SubtitleException("FILE_MISSING", 404, "Unknown media file"));
    }
}
