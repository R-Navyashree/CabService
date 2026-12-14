package com.lnt.ridedesk.admin;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/public/booking-status")
public class PublicBookingStatusController {

    private static final String GENERIC_ERROR =
            "Booking could not be found. Check the reference and phone number.";

    private final PublicStatusRepository statusRepository;
    private final InMemoryRateLimiter rateLimiter;
    private final PublicBookingCancellationService cancellationService;

    public PublicBookingStatusController(PublicStatusRepository statusRepository,
                                         InMemoryRateLimiter rateLimiter,
                                         PublicBookingCancellationService cancellationService) {
        this.statusRepository = statusRepository;
        this.rateLimiter = rateLimiter;
        this.cancellationService = cancellationService;
    }

    @PostMapping
    public ResponseEntity<?> check(@RequestBody StatusCheckRequest request,
                                   HttpServletRequest servletRequest) {
        if (!rateLimiter.allow("status:ip:" + servletRequest.getRemoteAddr(),
                10, Duration.ofMinutes(1))) {
            return ResponseEntity.status(429)
                    .body(Map.of("error", "Too many status checks. Try again later."));
        }
        if (request == null || request.getReference() == null || request.getPhone() == null
                || request.getReference().isBlank() || request.getPhone().isBlank()
                || request.getReference().length() > 20 || request.getPhone().length() > 15) {
            return ResponseEntity.status(404).body(Map.of("error", GENERIC_ERROR));
        }
        PublicBookingStatus status = statusRepository.findByReferenceAndPhone(
                request.getReference().trim(), request.getPhone().trim());
        return status == null
                ? ResponseEntity.status(404).body(Map.of("error", GENERIC_ERROR))
                : ResponseEntity.ok(status);
    }

    @PostMapping("/cancel")
    public ResponseEntity<Map<String, String>> cancel(
            @RequestBody(required = false) PublicCancellationRequest request,
            HttpServletRequest servletRequest) {
        if (!rateLimiter.allow("status-cancel:ip:" + servletRequest.getRemoteAddr(),
                5, Duration.ofHours(1))) {
            return ResponseEntity.status(429)
                    .body(Map.of("error", "Too many cancellation attempts. Try again later."));
        }
        if (request == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Cancellation details are required."));
        }

        try {
            PublicBookingCancellationService.CancellationResult result =
                    cancellationService.cancel(
                            request.getReference(), request.getPhone(), request.getReason());
            return switch (result) {
                case CANCELLED -> ResponseEntity.ok(Map.of(
                        "status", "CANCELLED",
                        "message", "Your booking has been cancelled."));
                case NOT_FOUND -> ResponseEntity.status(404).body(Map.of("error", GENERIC_ERROR));
                case NOT_CANCELLABLE -> ResponseEntity.status(409).body(Map.of(
                        "error", "This booking can no longer be cancelled online."));
            };
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
