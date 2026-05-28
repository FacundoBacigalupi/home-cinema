package com.homecinema.catalog.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "seasons", uniqueConstraints = @UniqueConstraint(columnNames = {"title_id", "season_number"}))
@Data
@NoArgsConstructor
public class Season {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "title_id", nullable = false)
    private Title title;

    @Column(name = "season_number", nullable = false)
    private Integer seasonNumber;

    private String name;

    @Column(columnDefinition = "TEXT")
    private String overview;

    @Column(name = "poster_path")
    private String posterPath;

    @Column(name = "air_date")
    private String airDate;

    @Column(name = "episode_count")
    private Integer episodeCount = 0;
}
