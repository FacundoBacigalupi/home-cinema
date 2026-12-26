package com.homecinema.playback;

import com.homecinema.config.AppProperties;
import com.homecinema.media.ffmpeg.FfmpegService;
import com.homecinema.media.model.MediaFile;
import com.homecinema.media.model.MediaFileRepository;
import com.homecinema.media.model.MediaTrackRepository;
import com.homecinema.playback.model.WatchProgress;
import com.homecinema.playback.model.WatchProgressRepository;
import com.homecinema.users.CurrentProfile;
import com.homecinema.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlaybackServiceTest {

    private final MediaFileRepository files = mock(MediaFileRepository.class);
    private final WatchProgressRepository progress = mock(WatchProgressRepository.class);
    private final CurrentProfile profiles = mock(CurrentProfile.class);
    private final PlaybackService service = new PlaybackService(files, mock(MediaTrackRepository.class),
            progress, profiles, mock(FfmpegService.class), new AppProperties());

    private final User ana = new User("Ana", "no-login", "USER");
    private final User beto = new User("Beto", "no-login", "USER");
    private final MediaFile film = new MediaFile();

    @BeforeEach
    void setUp() {
        film.setId(1L);
        when(files.findById(1L)).thenReturn(Optional.of(film));
        when(profiles.get()).thenReturn(ana);
        when(progress.findByUserAndMediaFile(any(), any())).thenReturn(Optional.empty());
    }

    private WatchProgress save(int position, int duration) {
        service.saveProgress(1L, position, duration);
        ArgumentCaptor<WatchProgress> saved = ArgumentCaptor.forClass(WatchProgress.class);
        verify(progress, atLeastOnce()).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void savesProgressForTheCurrentProfile() {
        WatchProgress saved = save(100, 1000);

        assertSame(ana, saved.getUser());
        assertEquals(100, saved.getPositionSec());
        assertFalse(saved.isCompleted());
    }

    @Test
    void marksTheVideoWatchedFromNinetyPercent() {
        assertFalse(save(899, 1000).isCompleted());
        assertTrue(save(900, 1000).isCompleted());
    }

    @Test
    void anUnknownDurationNeverCompletes() {
        assertFalse(save(500, 0).isCompleted());
    }

    @Test
    void eachProfileReadsItsOwnProgress() {
        WatchProgress anas = new WatchProgress();
        anas.setPositionSec(300);
        anas.setDurationSec(1000);
        when(progress.findByUserAndMediaFile(ana, film)).thenReturn(Optional.of(anas));

        assertEquals(300, service.getProgress(1L).get("positionSec"));

        when(profiles.get()).thenReturn(beto);
        assertEquals(Map.of("positionSec", 0, "durationSec", 0, "completed", false), service.getProgress(1L));
    }
}
