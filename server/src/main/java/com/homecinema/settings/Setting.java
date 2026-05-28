package com.homecinema.settings;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "settings", uniqueConstraints = @UniqueConstraint(columnNames = {"key", "scope"}))
@Data
@NoArgsConstructor
public class Setting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String key;

    @Column
    private String value;

    @Column(nullable = false)
    private String scope = "global";

    public Setting(String key, String value, String scope) {
        this.key = key;
        this.value = value;
        this.scope = scope;
    }
}
