package com.homecinema.admin;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "scan_errors")
@Data
@NoArgsConstructor
public class ScanError {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String path;

    @Column(name = "error_code")
    private String errorCode;

    @Column(columnDefinition = "TEXT")
    private String message;

    private boolean resolved = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    public ScanError(String path, String errorCode, String message) {
        this.path = path;
        this.errorCode = errorCode;
        this.message = message;
    }
}
