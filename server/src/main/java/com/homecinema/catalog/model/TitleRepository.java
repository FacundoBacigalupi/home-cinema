package com.homecinema.catalog.model;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TitleRepository extends JpaRepository<Title, Long> {
    Optional<Title> findByProviderAndExternalId(String provider, String externalId);

    List<Title> findByStatusOrderByCreatedAtDesc(Title.Status status, Pageable pageable);

    Page<Title> findByType(Title.Type type, Pageable pageable);

    @Query("SELECT t FROM Title t WHERE t.status = 'AVAILABLE' ORDER BY t.updatedAt DESC")
    List<Title> findRecentlyAvailable(Pageable pageable);

    @Query("SELECT t FROM Title t WHERE LOWER(t.title) LIKE LOWER(CONCAT('%',:q,'%')) OR LOWER(t.originalTitle) LIKE LOWER(CONCAT('%',:q,'%'))")
    Page<Title> searchByTitle(@Param("q") String query, Pageable pageable);

    @Query("SELECT t FROM Title t WHERE t.type = :type ORDER BY t.popularity DESC")
    List<Title> findPopularByType(@Param("type") Title.Type type, Pageable pageable);

    @Query("SELECT t FROM Title t WHERE t.status IN ('AVAILABLE', 'PROCESSING') ORDER BY t.updatedAt DESC")
    List<Title> findInLibrary(Pageable pageable);

    List<Title> findByStatusIn(List<Title.Status> statuses, Pageable pageable);
    long countByStatusIn(List<Title.Status> statuses);
}
