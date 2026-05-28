package com.homecinema.media.model;

import com.homecinema.catalog.model.Title;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MediaFileRepository extends JpaRepository<MediaFile, Long> {
    Optional<MediaFile> findByPath(String path);
    boolean existsByPath(String path);
    List<MediaFile> findByTitle(Title title);
    List<MediaFile> findByStatus(MediaFile.Status status);
    List<MediaFile> findByStatusOrderByAddedAtDesc(MediaFile.Status status, Pageable pageable);
    List<MediaFile> findByTitleIsNullAndStatus(MediaFile.Status status);

    @Query("SELECT mf FROM MediaFile mf LEFT JOIN FETCH mf.title")
    List<MediaFile> findAllWithTitle();

    @Query("SELECT mf FROM MediaFile mf LEFT JOIN FETCH mf.title LEFT JOIN FETCH mf.episode WHERE mf.id = :id")
    Optional<MediaFile> findByIdWithDetails(@Param("id") Long id);
}
