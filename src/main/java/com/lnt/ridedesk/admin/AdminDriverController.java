package com.lnt.ridedesk.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/drivers")
public class AdminDriverController {

    private final AdminDriverRepository repository;

    public AdminDriverController(AdminDriverRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Driver> list() {
        return repository.findAll();
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> add(@RequestBody Map<String, String> body) {
        List<String> errors = validate(body);
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));
        }

        Driver d = fromBody(body, null);
        d.setActive(true); // new drivers are active by default
        repository.insert(d);
        return ResponseEntity.ok(Map.of("message", "Driver added."));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, String>> edit(
            @PathVariable long id,
            @RequestBody Map<String, String> body) {

        Driver existing = repository.findById(id);
        if (existing == null) {
            return ResponseEntity.status(404).body(Map.of("error", "Driver not found."));
        }

        List<String> errors = validate(body);
        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));
        }

        Driver d = fromBody(body, id);
        // active field: accept "true"/"false" from the body, default to existing value
        String activeStr = body.get("active");
        d.setActive(activeStr != null ? Boolean.parseBoolean(activeStr) : existing.isActive());

        repository.update(d);
        return ResponseEntity.ok(Map.of("message", "Driver updated."));
    }

    // Shared validation for both add and edit
    private List<String> validate(Map<String, String> body) {
        List<String> errors = new ArrayList<>();

        if (blank(body.get("name")))          errors.add("Name is required.");
        if (blank(body.get("phone")))         errors.add("Phone is required.");
        else if (!body.get("phone").matches("\\d{10}")) errors.add("Phone must be 10 digits.");
        if (blank(body.get("licenceExpiry"))) errors.add("Licence expiry is required.");
        else {
            try { LocalDate.parse(body.get("licenceExpiry")); }
            catch (DateTimeParseException e) { errors.add("Licence expiry must be YYYY-MM-DD."); }
        }

        return errors;
    }

    private Driver fromBody(Map<String, String> body, Long id) {
        Driver d = new Driver();
        d.setId(id);
        d.setName(body.get("name").trim());
        d.setPhone(body.get("phone").trim());
        d.setLicenceExpiry(LocalDate.parse(body.get("licenceExpiry")));
        return d;
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
