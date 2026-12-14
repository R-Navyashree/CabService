package com.lnt.ridedesk.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/saved-drivers")
public class SavedDriverController {

    private final SavedDriverService service;

    public SavedDriverController(SavedDriverService service) {
        this.service = service;
    }

    @GetMapping
    public List<SavedDriver> list() {
        return service.findAll();
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody SavedDriver request) {
        try {
            return ResponseEntity.ok(service.create(request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{phone}")
    public ResponseEntity<?> update(@PathVariable String phone, @RequestBody SavedDriver request) {
        try {
            return ResponseEntity.ok(service.update(phone, request));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{phone}/vehicle")
    public ResponseEntity<?> updateVehicle(@PathVariable String phone,
                                           @RequestBody SavedDriverVehicleRequest request) {
        try {
            return ResponseEntity.ok(service.updateVehicle(
                    phone, request.vehicleNumber(), request.vehicleModel()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}
