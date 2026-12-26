package com.homecinema.playback.model;

import com.homecinema.media.model.MediaFile;
import com.homecinema.users.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface WatchProgressRepository extends JpaRepository<WatchProgress, Long> {
    Optional<WatchProgress> findByUserAndMediaFile(User user, MediaFile mediaFile);

    @Query("SELECT wp FROM WatchProgress wp WHERE wp.user = :user AND wp.completed = false ORDER BY wp.updatedAt DESC")
    List<WatchProgress> findContinueWatching(@Param("user") User user, Pageable pageable);

    void deleteByUser(com.homecinema.users.User user);

    @Transactional
    void deleteByMediaFile(MediaFile mediaFile);
}
