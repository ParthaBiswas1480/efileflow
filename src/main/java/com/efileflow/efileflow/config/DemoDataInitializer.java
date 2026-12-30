package com.efileflow.efileflow.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.efileflow.efileflow.entity.User;
import com.efileflow.efileflow.enums.Role;
import com.efileflow.efileflow.repository.UserRepository;

@Component
@ConditionalOnProperty(name = "app.seed-demo-users", havingValue = "true")
public class DemoDataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        createIfMissing("admin", "Admin User", "Admin@123", Role.ADMIN);
        createIfMissing("officer1", "Officer One", "Officer@123", Role.OFFICER);
        createIfMissing("clerk1", "Clerk One", "Clerk@123", Role.CLERK);
    }

    private void createIfMissing(String username, String fullName, String password, Role role) {
        if (userRepository.existsByUsername(username)) {
            return;
        }

        User user = new User();
        user.setUsername(username);
        user.setFullName(fullName);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        userRepository.save(user);
    }
}