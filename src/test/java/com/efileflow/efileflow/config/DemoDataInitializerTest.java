package com.efileflow.efileflow.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.efileflow.efileflow.entity.User;
import com.efileflow.efileflow.enums.Role;
import com.efileflow.efileflow.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class DemoDataInitializerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private DemoDataInitializer initializer;

    @Test
    void createsThreeUsersWhenNoneExist() {
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");

        initializer.run();

        verify(userRepository, times(3)).save(any(User.class));
    }

    @Test
    void doesNothingWhenUsersAlreadyExist() {
        when(userRepository.existsByUsername(anyString())).thenReturn(true);

        initializer.run();

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void savesHashedPasswordAndCorrectRole() {
        when(userRepository.existsByUsername(anyString())).thenReturn(false);
        when(passwordEncoder.encode(anyString()))
                .thenAnswer(invocation -> "hashed-" + invocation.getArgument(0));

        initializer.run();

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(3)).save(captor.capture());
        List<User> saved = captor.getAllValues();

        User clerk = saved.stream()
                .filter(user -> user.getUsername().equals("clerk1"))
                .findFirst()
                .orElseThrow();

        assertEquals("hashed-Clerk@123", clerk.getPasswordHash());
        assertEquals(Role.CLERK, clerk.getRole());
    }
}