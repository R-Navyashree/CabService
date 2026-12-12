package com.lnt.ridedesk.auth;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

// Spring Security calls loadUserByUsername() during login.
// We look up the owner in the users table and return their details.
// Spring then compares the submitted password against the BCrypt hash automatically.
@Service
public class JdbcUserDetailsService implements UserDetailsService {

    private final JdbcTemplate jdbc;

    public JdbcUserDetailsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String sql = "SELECT username, password_hash, role FROM users WHERE username = ?";

        return jdbc.query(sql, rs -> {
            if (!rs.next()) {
                throw new UsernameNotFoundException("User not found: " + username);
            }
            String storedUsername = rs.getString("username");
            String passwordHash   = rs.getString("password_hash");
            String role           = rs.getString("role");

            // Spring Security needs the authority prefixed with ROLE_
            return new User(storedUsername, passwordHash,
                    List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        }, username);
    }
}
