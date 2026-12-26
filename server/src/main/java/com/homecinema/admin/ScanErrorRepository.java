package com.homecinema.admin;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScanErrorRepository extends JpaRepository<ScanError, Long> {
    List<ScanError> findByResolvedFalseOrderByCreatedAtDesc();
    boolean existsByPathAndErrorCodeAndResolvedFalse(String path, String errorCode);
}
