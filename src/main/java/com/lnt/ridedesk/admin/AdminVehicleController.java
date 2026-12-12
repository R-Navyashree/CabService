package com.lnt.ridedesk.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/admin/vehicles")
public class AdminVehicleController {

    private static final Set<String> VALID_CAR_TYPES = Set.of("SEDAN", "SUV", "INNOVA");

    private final AdminVehicleRepository repository;

    public AdminVehicleController(AdminVehicleRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Vehicle> list() {
        return repository.findAll();
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> add(@RequestBody Map<String, String> body) {
        List<String> errors = validate(body);
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));
        }

        Vehicle v = fromBody(body, null);
        v.setActive(true);
        repository.insert(v);
        return ResponseEntity.ok(Map.of("message", "Vehicle added."));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, String>> edit(
            @PathVariable long id,
            @RequestBody Map<String, String> body) {

        Vehicle existing = repository.findById(id);
        if (existing == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Vehicle not found."));
        }

        List<String> errors = validate(body);
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));
        }

        Vehicle v = fromBody(body, id);
        String activeStr = body.get("active");
        v.setActive(activeStr != null ? Boolean.parseBoolean(activeStr) : existing.isActive());

        repository.update(v);
        return ResponseEntity.ok(Map.of("message", "Vehicle updated."));
    }

    private List<String> validate(Map<String, String> body) {
        List<String> errors = new ArrayList<>();

        if (blank(body.get("number")))          errors.add("Number plate is required.");
        if (blank(body.get("model")))           errors.add("Model is required.");
        if (blank(body.get("carType")))         errors.add("Car type is required.");
        else if (!VALID_CAR_TYPES.contains(body.get("carType").toUpperCase()))
                                                errors.add("Car type must be SEDAN, SUV or INNOVA.");
        if (blank(body.get("insuranceExpiry"))) errors.add("Insurance expiry is required.");
        else {
            try { LocalDate.parse(body.get("insuranceExpiry")); }
            catch (DateTimeParseException e)    { errors.add("Insurance expiry must be YYYY-MM-DD."); }
        }

        return errors;
    }

    private Vehicle fromBody(Map<String, String> body, Long id) {
        Vehicle v = new Vehicle();
        v.setId(id);
        v.setNumber(body.get("number").trim().toUpperCase());
        v.setModel(body.get("model").trim());
        v.setCarType(body.get("carType").toUpperCase());
        v.setInsuranceExpiry(LocalDate.parse(body.get("insuranceExpiry")));
        return v;
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
