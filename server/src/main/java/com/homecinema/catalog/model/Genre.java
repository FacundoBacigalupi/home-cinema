package com.homecinema.catalog.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "genres")
@Data
@NoArgsConstructor
public class Genre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_id")
    private String providerId;

    @Column(nullable = false)
    private String provider = "tmdb";

    @Column(name = "name_key", nullable = false)
    private String nameKey;

    @Column(name = "media_type", nullable = false)
    private String mediaType = "ALL";

    public Genre(String providerId, String nameKey, String provider) {
        this.providerId = providerId;
        this.nameKey = nameKey;
        this.provider = provider;
    }
}
