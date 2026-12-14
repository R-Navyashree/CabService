package com.lnt.ridedesk.booking;

import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;
    private final com.lnt.ridedesk.admin.InMemoryRateLimiter rateLimiter;

    public BookingController(BookingService service,
                             com.lnt.ridedesk.admin.InMemoryRateLimiter rateLimiter) {
        this.service = service;
        this.rateLimiter = rateLimiter;
    }

    // Accepts a booking from the public form.
    // Returns 200 with the reference on success, 400 with an error message on failure.
    @PostMapping
    public ResponseEntity<Map<String, String>> createBooking(@RequestBody BookingRequest request,
                                                             HttpServletRequest servletRequest) {
        try {
            if (request == null) {
                throw new IllegalArgumentException("Booking details are required.");
            }
            if (!BookingValidator.blank(request.getWebsite())) {
                throw new IllegalArgumentException("Booking request rejected.");
            }
            String ip = servletRequest.getRemoteAddr();
            if (!rateLimiter.allow("booking:ip:" + ip, 5, java.time.Duration.ofHours(1))) {
                return ResponseEntity.status(429)
                        .body(Map.of("error", "Too many booking requests. Try again later."));
            }
            if (request.getPhone() != null
                    && request.getPhone().matches("\\d{10}")
                    && !rateLimiter.allow("booking:phone:" + request.getPhone(),
                            5, java.time.Duration.ofHours(1))) {
                return ResponseEntity.status(429)
                        .body(Map.of("error", "Too many booking requests. Try again later."));
            }
            String reference = service.createBooking(request);
            return ResponseEntity.ok(Map.of("reference", reference));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
