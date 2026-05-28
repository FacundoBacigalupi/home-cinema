package com.homecinema.requests.model;

import com.homecinema.catalog.model.Title;
import com.homecinema.users.User;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "requests",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "title_id"}))
@Data
@NoArgsConstructor
public class Request {

    public enum Status { PENDING, FULFILLED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "title_id", nullable = false)
    private Title title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    private String note;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "fulfilled_at")
    private LocalDateTime fulfilledAt;
}
