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

    public PublicBookingStatusController(PublicStatusRepository statusRepository,
                                         InMemoryRateLimiter rateLimiter) {
        this.statusRepository = statusRepository;
        this.rateLimiter = rateLimiter;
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
}
