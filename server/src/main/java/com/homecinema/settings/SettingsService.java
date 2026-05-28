package com.homecinema.settings;

import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SettingsService {

    private final SettingRepository repo;

    public SettingsService(SettingRepository repo) {
        this.repo = repo;
    }

    public String get(String key, String defaultValue) {
        return repo.findByKeyAndScope(key, "global")
                .map(Setting::getValue)
                .orElse(defaultValue);
    }

    public void set(String key, String value, String scope) {
        Setting s = repo.findByKeyAndScope(key, scope).orElse(new Setting(key, value, scope));
        s.setValue(value);
        repo.save(s);
    }

    public Map<String, String> getAllGlobal() {
        Map<String, String> result = new HashMap<>();
        repo.findAll().stream()
                .filter(s -> "global".equals(s.getScope()))
                .forEach(s -> result.put(s.getKey(), s.getValue()));
        return result;
    }

    public List<String> getSupportedLanguages() {
        return List.of("en", "es");
    }
}
