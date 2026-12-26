package com.homecinema.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CorsConfigTest {

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:5173", "http://192.168.1.20:8090", "http://10.0.0.2",
            "http://172.16.0.1", "http://172.31.255.254:8090", "http://homecinema.local:8090"})
    void allowsThisComputerAndTheLocalNetwork(String origin) {
        assertTrue(CorsConfig.isLocalOrigin(origin));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://172.15.0.1", "http://172.32.0.1", "http://172.217.0.46",
            "http://192.168.evil.com", "http://10.0.0.2.evil.com", "https://example.com", "null"})
    void rejectsEverythingElse(String origin) {
        assertFalse(CorsConfig.isLocalOrigin(origin));
    }
}
