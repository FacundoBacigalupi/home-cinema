package com.homecinema.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SafeNameTest {

    @Test
    void keepsOrdinaryNames() {
        assertEquals("Reacher S04E01.mkv", MediaManagementService.safeName("Reacher S04E01.mkv"));
    }

    @Test
    void cannotLeaveItsFolder() {
        assertEquals("windows system32.mkv", MediaManagementService.safeName("..\\..\\windows/system32.mkv").strip());
        assertThrows(MediaManagementException.class, () -> MediaManagementService.safeName(".."));
        assertThrows(MediaManagementException.class, () -> MediaManagementService.safeName("  "));
    }
}
