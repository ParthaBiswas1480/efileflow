package com.efileflow.efileflow.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.efileflow.efileflow.enums.Role;

import io.jsonwebtoken.security.WeakKeyException;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-only-1234567890";
    private static final String OTHER_SECRET = "another-secret-key-for-unit-tests-only-9876543210";

    private final JwtService jwtService = new JwtService(SECRET, 60);

    @Test
    void tokenContainsUsernameAndRole() {
        String token = jwtService.generateToken("clerk1", Role.CLERK);

        assertEquals("clerk1", jwtService.extractUsername(token));
        assertEquals("CLERK", jwtService.extractRole(token));
    }

    @Test
    void freshTokenIsValid() {
        String token = jwtService.generateToken("officer1", Role.OFFICER);

        assertTrue(jwtService.isValid(token));
    }

    @Test
    void tokenSignedWithDifferentKeyIsInvalid() {
        String token = new JwtService(OTHER_SECRET, 60).generateToken("admin1", Role.ADMIN);

        assertFalse(jwtService.isValid(token));
    }

    @Test
    void garbageTextIsInvalid() {
        assertFalse(jwtService.isValid("not-a-token"));
    }

    @Test
    void expiredTokenIsInvalid() {
        String token = new JwtService(SECRET, -1).generateToken("clerk1", Role.CLERK);

        assertFalse(jwtService.isValid(token));
    }

    @Test
    void shortSecretIsRejected() {
        assertThrows(WeakKeyException.class, () -> new JwtService("short", 60));
    }
}