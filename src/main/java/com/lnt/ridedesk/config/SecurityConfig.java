package com.lnt.ridedesk.config;

import com.lnt.ridedesk.auth.JdbcUserDetailsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JdbcUserDetailsService userDetailsService;

    public SecurityConfig(JdbcUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    // BCrypt is the standard for hashing passwords at rest
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Wires our JdbcUserDetailsService and BCrypt together for login checks
    @Bean
    public AuthenticationManager authenticationManager() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return new ProviderManager(provider);
    }

    // API requests that are not authenticated get a 401, not a redirect to the login page.
    // Browser page requests (/admin/dashboard) still get a redirect to login.
    private AuthenticationEntryPoint apiEntryPoint() {
        return (HttpServletRequest request, HttpServletResponse response,
                org.springframework.security.core.AuthenticationException ex) -> {
            String accept = request.getHeader("Accept");
            String path   = request.getRequestURI();
            // If the client asked for JSON or the path starts with /api/, return 401
            if (path.startsWith("/api/") || (accept != null && accept.contains("application/json"))) {
                response.setContentType("application/json");
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
            } else {
                response.sendRedirect("/admin/login");
            }
        };
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // --- Public routes (customer side) ---
                .requestMatchers("/", "/index.html", "/style.css", "/booking.js",
                        "/vehicle-types.js", "/lnt-travels-logo.jpg",
                        "/booking-status", "/booking-status.html", "/status.js",
                        "/feedback/**", "/feedback.html", "/feedback.js").permitAll()
                .requestMatchers("/api/bookings", "/api/public/booking-status",
                        "/api/public/booking-status/cancel",
                        "/api/feedback/**").permitAll()
                .requestMatchers("/api/config").permitAll()

                // --- Public admin routes ---
                .requestMatchers("/admin/login").permitAll()
                .requestMatchers("/admin.css").permitAll()
                .requestMatchers("/api/csrf").permitAll()       // login page needs CSRF token before auth

                // --- Protected admin routes ---
                .requestMatchers("/admin/**").hasRole("OWNER")
                .requestMatchers("/api/admin/**").hasRole("OWNER")

                // Block everything else
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(apiEntryPoint())
            )
            .formLogin(form -> form
                .loginPage("/admin/login")                   // our custom login page
                .loginProcessingUrl("/admin/login")          // Spring processes POST to this URL
                .defaultSuccessUrl("/admin/dashboard", true) // where to go after login
                .failureUrl("/admin/login?error=true")       // where to go on bad password
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/admin/logout")                  // POST to this URL to log out
                .logoutSuccessUrl("/admin/login?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
            );

        return http.build();
    }
}
