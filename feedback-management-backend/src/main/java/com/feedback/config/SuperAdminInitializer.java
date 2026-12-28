package com.feedback.config;

import com.feedback.entity.Role;
import com.feedback.entity.User;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import com.feedback.repository.RoleRepository;
import com.feedback.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Creates the first SUPER_ADMIN account from environment variables when it does not exist yet.
 * Set SUPER_ADMIN_EMAIL and SUPER_ADMIN_PASSWORD to enable it.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SuperAdminInitializer implements ApplicationRunner {

    private final AppProperties properties;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String email = trimToNull(properties.getBootstrap().getSuperAdminEmail());
        String password = trimToNull(properties.getBootstrap().getSuperAdminPassword());

        if (email == null || password == null) {
            log.warn("SUPER_ADMIN_EMAIL or SUPER_ADMIN_PASSWORD is not set. Skipping super admin bootstrap.");
            return;
        }
        if (password.length() < 8) {
            throw new IllegalStateException("SUPER_ADMIN_PASSWORD must be at least 8 characters long.");
        }

        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            log.info("Super admin account {} already exists. Skipping bootstrap.", normalizedEmail);
            return;
        }

        Role superAdminRole = roleRepository.findByName(RoleName.SUPER_ADMIN)
                .orElseGet(() -> roleRepository.save(Role.builder()
                        .name(RoleName.SUPER_ADMIN)
                        .description("Platform super administrator")
                        .build()));

        User superAdmin = User.builder()
                .role(superAdminRole)
                .fullName(trimToNull(properties.getBootstrap().getSuperAdminName()) == null
                        ? "Platform Super Admin"
                        : properties.getBootstrap().getSuperAdminName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(password))
                .status(UserStatus.ACTIVE)
                .build();
        userRepository.save(superAdmin);
        log.info("Bootstrapped super admin account {}", normalizedEmail);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
