package com.homecinema.catalog.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "episodes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"title_id", "season_number", "episode_number"}))
@Data
@NoArgsConstructor
public class Episode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "title_id", nullable = false)
    private Title title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season season;

    @Column(name = "episode_number", nullable = false)
    private Integer episodeNumber;

    @Column(name = "season_number", nullable = false)
    private Integer seasonNumber;

    @Column(name = "episode_title")
    private String episodeTitle;

    @Column(columnDefinition = "TEXT")
    private String overview;

    @Column(name = "air_date")
    private String airDate;

    @Column(name = "still_path")
    private String stillPath;

    @Column(name = "vote_average")
    private Double voteAverage = 0.0;

    private Integer runtime = 0;
}
