package com.homecinema.settings;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SettingRepository extends JpaRepository<Setting, Long> {
    Optional<Setting> findByKeyAndScope(String key, String scope);
    Optional<Setting> findByKey(String key);
}
