package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/customers")
public class CustomerDirectoryController {

    private final CustomerPrivacyService service;

    public CustomerDirectoryController(CustomerPrivacyService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<?> history(@RequestParam String phone) {
        try {
            List<Booking> bookings = service.findByPhone(phone);
            return ResponseEntity.ok(bookings);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/{phone}/anonymize")
    public ResponseEntity<?> anonymize(@PathVariable String phone) {
        try {
            int count = service.anonymizeByPhone(phone);
            return ResponseEntity.ok(Map.of("anonymizedBookings", count));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
