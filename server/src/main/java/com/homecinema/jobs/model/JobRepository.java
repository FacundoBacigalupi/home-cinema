package com.homecinema.jobs.model;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {
    List<Job> findByStatusIn(List<Job.Status> statuses);
    List<Job> findByTypeAndStatus(Job.Type type, Job.Status status);
    List<Job> findAllByOrderByCreatedAtDesc(Pageable pageable);
    boolean existsByTypeAndStatusIn(Job.Type type, List<Job.Status> statuses);
}
