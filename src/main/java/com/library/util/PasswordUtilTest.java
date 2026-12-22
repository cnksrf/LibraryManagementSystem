package com.library.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    // Example input for unit tests only. No database access is needed.
    private static final String SAMPLE = "Örnek şifre 42!";

    @Test
    void acceptsCorrectPasswordAndRejectsWrongPassword() {
        String stored = PasswordUtil.hashPassword(SAMPLE);
        assertTrue(PasswordUtil.verifyPassword(SAMPLE, stored));
        assertFalse(PasswordUtil.verifyPassword(SAMPLE + "x", stored));
    }

    @Test
    void usesAFreshSaltAndFitsTheColumn() {
        String first = PasswordUtil.hashPassword(SAMPLE);
        String second = PasswordUtil.hashPassword(SAMPLE);
        assertEquals(76, first.length());
        assertNotEquals(first, second);
        assertNotEquals(first.split(":")[1], second.split(":")[1]);
        assertTrue(PasswordUtil.verifyPassword(SAMPLE, second));
    }

    @Test
    void rejectsMissingOrInvalidHashes() {
        assertFalse(PasswordUtil.verifyPassword(SAMPLE, null));
        assertFalse(PasswordUtil.verifyPassword(SAMPLE, "invalid"));
        assertFalse(PasswordUtil.verifyPassword(SAMPLE, "600000:!invalid!:xxxx"));
        assertFalse(PasswordUtil.verifyPassword(SAMPLE, "600000:YQ==:Yg=="));
        assertFalse(PasswordUtil.verifyPassword(SAMPLE, "999999999:AA==:AA=="));
    }

    @Test
    void rejectsEmptyPasswords() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hashPassword("  "));
        assertFalse(PasswordUtil.verifyPassword("", null));
    }
}
