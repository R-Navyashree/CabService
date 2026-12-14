package com.lnt.ridedesk.admin;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/feedback")
public class PublicFeedbackController {

    private final FeedbackTokenService tokenService;
    private final InMemoryRateLimiter rateLimiter;

    public PublicFeedbackController(FeedbackTokenService tokenService,
                                    InMemoryRateLimiter rateLimiter) {
        this.tokenService = tokenService;
        this.rateLimiter = rateLimiter;
    }

    @GetMapping("/{token}")
    public ResponseEntity<?> prompt(@PathVariable String token, HttpServletRequest request) {
        if (!rateLimiter.allow("feedback-read:ip:" + request.getRemoteAddr(),
                30, Duration.ofMinutes(1))) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many requests. Try again later."));
        }
        try {
            return ResponseEntity.ok(tokenService.prompt(token));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{token}")
    public ResponseEntity<?> submit(@PathVariable String token,
                                    @RequestBody FeedbackRequest feedback,
                                    HttpServletRequest request) {
        if (!rateLimiter.allow("feedback-submit:ip:" + request.getRemoteAddr(),
                5, Duration.ofHours(1))) {
            return ResponseEntity.status(429).body(Map.of("error", "Too many submissions. Try again later."));
        }
        try {
            return ResponseEntity.ok(tokenService.submit(token, feedback));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
