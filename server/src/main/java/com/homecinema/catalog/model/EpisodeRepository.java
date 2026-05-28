package com.homecinema.catalog.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EpisodeRepository extends JpaRepository<Episode, Long> {
    List<Episode> findByTitleAndSeasonNumberOrderByEpisodeNumber(Title title, Integer seasonNumber);
    Optional<Episode> findByTitleAndSeasonNumberAndEpisodeNumber(Title title, Integer season, Integer episode);
}
