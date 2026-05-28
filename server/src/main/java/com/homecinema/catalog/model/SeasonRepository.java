package com.homecinema.catalog.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SeasonRepository extends JpaRepository<Season, Long> {
    List<Season> findByTitleOrderBySeasonNumber(Title title);
    Optional<Season> findByTitleAndSeasonNumber(Title title, Integer seasonNumber);
}
