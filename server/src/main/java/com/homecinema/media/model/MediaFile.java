package com.homecinema.media.model;

import com.homecinema.catalog.model.Episode;
import com.homecinema.catalog.model.Title;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "media_files")
@Data
@NoArgsConstructor
public class MediaFile {

    public enum Status { PROCESSING, AVAILABLE, FAILED, UNMATCHED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "title_id")
    private Title title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "episode_id")
    private Episode episode;

    @Column(nullable = false, unique = true)
    private String path;

    @Column(name = "file_size")
    private Long fileSize;

    private String checksum;
    private String container;

    @Column(name = "duration_sec")
    private Integer durationSec = 0;

    private Integer width = 0;
    private Integer height = 0;

    @Column(name = "video_codec")
    private String videoCodec;

    @Column(name = "audio_summary")
    private String audioSummary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PROCESSING;

    @Column(name = "hls_ready")
    private boolean hlsReady = false;

    @Column(name = "added_at")
    private LocalDateTime addedAt = LocalDateTime.now();

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
