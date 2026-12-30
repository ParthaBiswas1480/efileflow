package com.efileflow.efileflow.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.efileflow.efileflow.dto.LoginRequest;
import com.efileflow.efileflow.dto.LoginResponse;
import com.efileflow.efileflow.entity.User;
import com.efileflow.efileflow.enums.Role;
import com.efileflow.efileflow.repository.UserRepository;
import com.efileflow.efileflow.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService("test-secret-key-for-unit-tests-only-1234567890", 60);
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    private User createUser(String username, String password, Role role) {
        User user = new User();
        user.setUsername(username);
        user.setFullName("Test User");
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        return user;
    }

    @Test
    void correctPasswordReturnsValidToken() {
        User clerk = createUser("clerk1", "Clerk@123", Role.CLERK);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk));

        LoginResponse response = authService.login(new LoginRequest("clerk1", "Clerk@123"));

        assertEquals("clerk1", response.username());
        assertEquals("CLERK", response.role());
        assertTrue(jwtService.isValid(response.token()));
    }

    @Test
    void wrongPasswordIsRejected() {
        User clerk = createUser("clerk1", "Clerk@123", Role.CLERK);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("clerk1", "wrong-password")));
    }

    @Test
    void unknownUserIsRejected() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("ghost", "whatever")));
    }

    @Test
    void inactiveUserIsRejected() {
        User clerk = createUser("clerk1", "Clerk@123", Role.CLERK);
        clerk.setActive(false);
        when(userRepository.findByUsername("clerk1")).thenReturn(Optional.of(clerk));

        assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("clerk1", "Clerk@123")));
    }
}