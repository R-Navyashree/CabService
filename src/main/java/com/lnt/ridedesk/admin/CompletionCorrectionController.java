package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.TripCompletionCalculator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/bookings/{id}/completion-corrections")
public class CompletionCorrectionController {

    private final CompletionCorrectionService service;

    public CompletionCorrectionController(CompletionCorrectionService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> recordMissingDetails(
            @PathVariable long id,
            @RequestBody CompletionCorrectionRequest request,
            Principal principal) {
        try {
            TripCompletionCalculator.Totals totals =
                    service.recordMissingDetails(id, request, principal.getName());
            return ResponseEntity.ok(Map.of(
                    "message", "Missing completion details recorded with an audit entry.",
                    "finalBill", totals.finalBill().toPlainString(),
                    "commission", totals.commission().toPlainString(),
                    "driverAmountOwed", totals.driverAmountOwed().toPlainString()
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> history(@PathVariable long id) {
        try {
            return ResponseEntity.ok(service.history(id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        }
    }
}
