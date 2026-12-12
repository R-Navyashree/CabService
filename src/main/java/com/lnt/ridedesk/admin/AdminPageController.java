package com.lnt.ridedesk.admin;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// Serves the admin HTML pages.
// Spring's static file handler skips /admin/** because SecurityConfig intercepts it first.
// This controller sits inside the security layer so the rules apply correctly.
@RestController
public class AdminPageController {

    // Public — the security config permits /admin/login explicitly
    @GetMapping(value = "/admin/login", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> loginPage() {
        Resource resource = new ClassPathResource("static/admin/login.html");
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(resource);
    }

    // Protected — only reached after successful login
    @GetMapping(value = "/admin/dashboard", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> dashboardPage() {
        Resource resource = new ClassPathResource("static/admin/dashboard.html");
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(resource);
    }
}
