package com.lnt.ridedesk.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/saved-drivers")
public class DriverHistoryController {

    private final DriverHistoryService service;

    public DriverHistoryController(DriverHistoryService service) {
        this.service = service;
    }

    @GetMapping("/{phone}/history")
    public ResponseEntity<?> history(@PathVariable String phone) {
        try {
            return ResponseEntity.ok(service.get(phone));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(404).body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{phone}/note")
    public ResponseEntity<?> note(@PathVariable String phone,
                                  @RequestBody DriverNoteRequest request) {
        try {
            return ResponseEntity.ok(service.saveNote(phone, request.getNote()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
