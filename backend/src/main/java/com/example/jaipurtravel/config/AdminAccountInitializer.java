package com.example.jaipurtravel.config;

import com.example.jaipurtravel.entity.Role;
import com.example.jaipurtravel.entity.User;
import com.example.jaipurtravel.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from ADMIN_EMAIL and ADMIN_PASSWORD. Never changes an existing account. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminAccountInitializer implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Override
    public void run(ApplicationArguments args) {
        if (adminEmail.isBlank() || adminPassword.isBlank()) return;
        if (adminPassword.length() < 12) {
            log.warn("ADMIN_PASSWORD is shorter than 12 characters, so no admin account was created");
            return;
        }

        String email = adminEmail.trim().toLowerCase();
        userRepository.findByEmail(email).ifPresentOrElse(
                user -> {
                    // Promoting it could hand admin rights to a stranger who signed up with this email first
                    if (user.getRole() != Role.ADMIN) log.warn("ADMIN_EMAIL belongs to a regular user, so it was not made an admin");
                },
                () -> {
                    userRepository.save(User.builder()
                            .name("Admin").email(email)
                            .passwordHash(passwordEncoder.encode(adminPassword))
                            .role(Role.ADMIN).build());
                    log.info("Admin account created");
                });
    }
}
