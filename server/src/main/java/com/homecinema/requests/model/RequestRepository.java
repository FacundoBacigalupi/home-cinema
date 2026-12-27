package com.homecinema.requests.model;

import com.homecinema.users.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RequestRepository extends JpaRepository<Request, Long> {
    List<Request> findByUserOrderByCreatedAtDesc(User user);
    List<Request> findByStatusOrderByCreatedAtDesc(Request.Status status);
    Optional<Request> findByUserAndTitleId(User user, Long titleId);
    boolean existsByUserAndTitleId(User user, Long titleId);
    List<Request> findByTitleAndStatus(com.homecinema.catalog.model.Title title, Request.Status status);
    java.util.List<Request> findByTitle(com.homecinema.catalog.model.Title title);
}
