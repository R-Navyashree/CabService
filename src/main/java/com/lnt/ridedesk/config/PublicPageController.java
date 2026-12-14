package com.lnt.ridedesk.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicPageController {

    @GetMapping(value = "/booking-status", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> bookingStatusPage() {
        return html("static/booking-status.html");
    }

    @GetMapping(value = "/feedback/{token}", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> feedbackPage() {
        return html("static/feedback.html");
    }

    private ResponseEntity<Resource> html(String path) {
        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML)
                .body(new ClassPathResource(path));
    }
}
