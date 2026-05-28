package com.homecinema.playback.model;

import com.homecinema.media.model.MediaFile;
import com.homecinema.users.User;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "watch_progress",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "media_file_id"}))
@Data
@NoArgsConstructor
public class WatchProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "media_file_id", nullable = false)
    private MediaFile mediaFile;

    @Column(name = "position_sec")
    private Integer positionSec = 0;

    @Column(name = "duration_sec")
    private Integer durationSec = 0;

    private boolean completed = false;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
