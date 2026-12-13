package com.lnt.ridedesk.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

// All routes under /api/admin/** are owner-only (enforced by SecurityConfig).
// POST requires a CSRF token from the dashboard session.
@RestController
@RequestMapping("/api/admin/rates")
public class RateController {

    private static final Set<String> VALID_CAR_TYPES  = Set.of("SEDAN", "SUV", "INNOVA");
    private static final Set<String> VALID_TRIP_TYPES =
            Set.of("AIRPORT", "LOCAL", "ONE_WAY", "OUTSTATION");

    private final RateRepository rateRepo;

    public RateController(RateRepository rateRepo) {
        this.rateRepo = rateRepo;
    }

    @GetMapping
    public List<Rate> listRates() {
        return rateRepo.findAll();
    }

    // Create or update a rate.
    // Uses upsert — safe to call for both new and existing (car_type, trip_type) pairs.
    @PostMapping
    public ResponseEntity<Map<String, String>> saveRate(@RequestBody Map<String, String> body) {

        List<String> errors = new ArrayList<>();

        String carType  = body.get("carType");
        String tripType = body.get("tripType");

        if (blank(carType)  || !VALID_CAR_TYPES.contains(carType.toUpperCase()))
            errors.add("Car type must be SEDAN, SUV or INNOVA.");
        if (blank(tripType) || !VALID_TRIP_TYPES.contains(tripType.toUpperCase()))
            errors.add("Trip type must be AIRPORT, LOCAL, ONE_WAY or OUTSTATION.");

        BigDecimal baseFare   = parseMoney(body.get("baseFare"),   "Base fare",    errors);
        BigDecimal perKmRate  = parseMoney(body.get("perKmRate"),  "Per-km rate",  errors);
        BigDecimal minFare    = parseMoney(body.get("minFare"),    "Minimum fare", errors);

        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));
        }

        Rate rate = new Rate();
        rate.setCarType(carType.toUpperCase());
        rate.setTripType(tripType.toUpperCase());
        rate.setBaseFare(baseFare);
        rate.setPerKmRate(perKmRate);
        rate.setMinFare(minFare);

        rateRepo.upsert(rate);
        return ResponseEntity.ok(Map.of("message", "Rate saved."));
    }

    // Parse a money string into BigDecimal.
    // Adds to errors and returns null if the value is missing, non-numeric, or negative.
    // Never uses Double.parseDouble — that would introduce floating-point rounding.
    private BigDecimal parseMoney(String raw, String fieldName, List<String> errors) {
        if (blank(raw)) {
            errors.add(fieldName + " is required.");
            return null;
        }
        try {
            BigDecimal value = new BigDecimal(raw.trim());
            if (value.compareTo(BigDecimal.ZERO) < 0) {
                errors.add(fieldName + " cannot be negative.");
                return null;
            }
            return value;
        } catch (NumberFormatException e) {
            errors.add(fieldName + " must be a valid number (e.g. 50 or 12.50).");
            return null;
        }
    }

    private boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
