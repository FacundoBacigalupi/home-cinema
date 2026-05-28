package com.homecinema.media.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "media_tracks")
@Data
@NoArgsConstructor
public class MediaTrack {

    public enum Type { VIDEO, AUDIO, SUBTITLE }
    public enum Source { EMBEDDED, EXTERNAL }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "media_file_id", nullable = false)
    private MediaFile mediaFile;

    @Column(name = "stream_index")
    private Integer streamIndex = 0;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source = Source.EMBEDDED;

    private String codec;

    @Column(name = "language_code")
    private String languageCode;

    @Column(name = "display_name")
    private String displayName;

    @Column(name = "is_default")
    private boolean isDefault = false;

    @Column(name = "is_forced")
    private boolean isForced = false;

    @Column(name = "is_commentary")
    private boolean isCommentary = false;

    private String channels;
    private Integer bitrate;

    @Column(name = "external_path")
    private String externalPath;
}
