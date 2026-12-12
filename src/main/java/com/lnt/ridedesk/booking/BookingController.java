package com.lnt.ridedesk.booking;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    // Accepts a booking from the public form.
    // Returns 200 with the reference on success, 400 with an error message on failure.
    @PostMapping
    public ResponseEntity<Map<String, String>> createBooking(@RequestBody BookingRequest request) {
        try {
            String reference = service.createBooking(request);
            return ResponseEntity.ok(Map.of("reference", reference));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
