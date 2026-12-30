package com.efileflow.efileflow.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordEncoderTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    void hashIsNotThePlainPassword() {
        String hash = encoder.encode("clerk123");

        assertNotEquals("clerk123", hash);
        assertTrue(hash.startsWith("$2"));
    }

    @Test
    void correctPasswordMatchesTheHash() {
        String hash = encoder.encode("clerk123");

        assertTrue(encoder.matches("clerk123", hash));
    }

    @Test
    void wrongPasswordDoesNotMatchTheHash() {
        String hash = encoder.encode("clerk123");

        assertFalse(encoder.matches("wrong-password", hash));
    }

    @Test
    void samePasswordGivesDifferentHashesEachTime() {
        assertNotEquals(encoder.encode("clerk123"), encoder.encode("clerk123"));
    }
}