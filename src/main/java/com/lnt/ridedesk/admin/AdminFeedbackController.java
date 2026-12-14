package com.lnt.ridedesk.admin;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/bookings")
public class AdminFeedbackController {

    private final FeedbackTokenService tokenService;
    private final FeedbackRepository feedbackRepository;
    private final String publicBaseUrl;

    public AdminFeedbackController(FeedbackTokenService tokenService,
                                   FeedbackRepository feedbackRepository,
                                   @Value("${app.public-base-url:http://localhost:8080}")
                                   String publicBaseUrl) {
        this.tokenService = tokenService;
        this.feedbackRepository = feedbackRepository;
        this.publicBaseUrl = publicBaseUrl;
    }

    @PostMapping("/{id}/feedback-link")
    public ResponseEntity<?> createLink(@PathVariable long id) {
        try {
            return ResponseEntity.ok(tokenService.createLink(id, publicBaseUrl));
        } catch (IllegalArgumentException e) {
            if ("Booking not found.".equals(e.getMessage())) {
                return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
            }
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{id}/feedback")
    public ResponseEntity<?> feedback(@PathVariable long id) {
        BookingFeedback feedback = feedbackRepository.findFeedback(id);
        if (feedback == null) {
            return ResponseEntity.status(404).body(Map.of("error", "No feedback submitted yet."));
        }
        return ResponseEntity.ok(feedback);
    }
}
