package com.ruml.ecommerce.presentation.controller.main;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);
    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int BCRYPT_STRENGTH = 12;

    private final JdbcTemplate jdbcTemplate;
    private final String bootstrapEmail;
    private final String bootstrapPassword;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(BCRYPT_STRENGTH);

    public AdminBootstrapRunner(
            JdbcTemplate jdbcTemplate,
            @Value("${admin.bootstrap.email:}") String bootstrapEmail,
            @Value("${admin.bootstrap.password:}") String bootstrapPassword) {
        this.jdbcTemplate = jdbcTemplate;
        this.bootstrapEmail = bootstrapEmail;
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean hasEmail = bootstrapEmail != null && !bootstrapEmail.isBlank();
        boolean hasPassword = bootstrapPassword != null && !bootstrapPassword.isBlank();

        if (!hasEmail && !hasPassword) {
            return;
        }
        if (!hasEmail || !hasPassword) {
            throw new IllegalStateException(
                    "Both ADMIN_BOOTSTRAP_EMAIL and ADMIN_BOOTSTRAP_PASSWORD must be provided together");
        }
        if (bootstrapPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "ADMIN_BOOTSTRAP_PASSWORD must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }

        Integer existing = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auths WHERE email = ?", Integer.class, bootstrapEmail);
        if (existing != null && existing > 0) {
            log.info("Bootstrap admin account already exists; skipping creation");
            return;
        }

        String hash = passwordEncoder.encode(bootstrapPassword);
        jdbcTemplate.update(
                "INSERT INTO auths (id, email, password_hash, role) VALUES (?, ?, ?, ?)",
                UUID.randomUUID().toString(),
                bootstrapEmail,
                hash,
                "ADMIN");
        log.info("Bootstrap admin account created");
    }
}
