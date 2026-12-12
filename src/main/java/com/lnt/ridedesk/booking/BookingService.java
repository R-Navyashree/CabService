package com.lnt.ridedesk.booking;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class BookingService {

    private static final Set<String> VALID_TRIP_TYPES =
            Set.of("AIRPORT", "LOCAL", "ONE_WAY", "OUTSTATION");

    private static final Set<String> VALID_CAR_TYPES =
            Set.of("SEDAN", "SUV", "INNOVA");

    private final BookingRepository repository;

    public BookingService(BookingRepository repository) {
        this.repository = repository;
    }

    // Validates the request, builds a Booking, saves it, and returns the reference.
    // Throws IllegalArgumentException with a readable message if validation fails.
    public String createBooking(BookingRequest req) {

        List<String> errors = new ArrayList<>();

        // Required field checks
        if (blank(req.getCustomerName()))  errors.add("Name is required.");
        if (blank(req.getPhone()))         errors.add("Phone is required.");
        if (blank(req.getTripType()))      errors.add("Trip type is required.");
        if (blank(req.getPickup()))        errors.add("Pickup location is required.");
        if (blank(req.getDropLocation())) errors.add("Drop location is required.");
        if (blank(req.getPickupTime()))    errors.add("Pickup date and time are required.");
        if (blank(req.getCarType()))       errors.add("Car type is required.");

        // Phone: must be exactly 10 digits
        if (!blank(req.getPhone()) && !req.getPhone().matches("\\d{10}")) {
            errors.add("Phone must be a 10-digit number.");
        }

        // Trip type and car type must be from the allowed list
        if (!blank(req.getTripType()) && !VALID_TRIP_TYPES.contains(req.getTripType())) {
            errors.add("Invalid trip type.");
        }
        if (!blank(req.getCarType()) && !VALID_CAR_TYPES.contains(req.getCarType())) {
            errors.add("Invalid car type.");
        }

        // Parse and validate pickup time
        LocalDateTime pickupTime = null;
        if (!blank(req.getPickupTime())) {
            try {
                pickupTime = LocalDateTime.parse(req.getPickupTime());
                if (!pickupTime.isAfter(LocalDateTime.now())) {
                    errors.add("Pickup time must be in the future.");
                }
            } catch (DateTimeParseException e) {
                errors.add("Invalid date/time format. Use YYYY-MM-DDTHH:MM.");
            }
        }

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", errors));
        }

        // Build the booking object
        Booking booking = new Booking();
        booking.setCustomerName(req.getCustomerName().trim());
        booking.setPhone(req.getPhone().trim());
        booking.setTripType(req.getTripType());
        booking.setPickup(req.getPickup().trim());
        booking.setDropLocation(req.getDropLocation().trim());
        booking.setPickupTime(pickupTime);
        booking.setCarType(req.getCarType());
        booking.setSource("WEBSITE");
        booking.setStatus("REQUESTED");
        booking.setReference(repository.generateReference());

        repository.save(booking);

        return booking.getReference();
    }

    private boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
