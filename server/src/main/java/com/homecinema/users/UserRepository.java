package com.homecinema.users;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    Optional<User> findFirstByOrderByIdAsc();
    boolean existsByUsername(String username);
    boolean existsByRole(String role);
    long countByRole(String role);
}
