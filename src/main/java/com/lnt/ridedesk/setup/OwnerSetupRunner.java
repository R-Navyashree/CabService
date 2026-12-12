package com.lnt.ridedesk.setup;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// Runs once at startup.
// If the users table is empty, creates the owner account using credentials
// from environment variables. Never logs or prints the password.
@Component
public class OwnerSetupRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(OwnerSetupRunner.class);

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.owner.username}")
    private String ownerUsername;

    @Value("${app.owner.password}")
    private String ownerPassword;

    public OwnerSetupRunner(JdbcTemplate jdbc, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM users", Integer.class);

        if (count != null && count > 0) {
            log.info("Owner account already exists — skipping setup.");
            return;
        }

        if (ownerPassword == null || ownerPassword.isBlank()) {
            log.warn("No owner account found and OWNER_PASSWORD is not set. " +
                     "Set the OWNER_PASSWORD environment variable and restart to create the account.");
            return;
        }

        // Hash the password with BCrypt before storing — the plain text is never saved
        String hash = passwordEncoder.encode(ownerPassword);

        jdbc.update(
            "INSERT INTO users (username, password_hash, role) VALUES (?, ?, ?)",
            ownerUsername, hash, "OWNER"
        );

        log.info("Owner account created for username: {}", ownerUsername);
        // Intentionally not logging the password or hash
    }
}
