package com.lnt.ridedesk.booking;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// Shared validation rules for both the public booking form and the owner add-booking form.
// Returns a list of error messages; an empty list means the input is valid.
public class BookingValidator {

    public static final Set<String> VALID_TRIP_TYPES = Set.of(
            "4HR", "8HR", "SHORT_DROP", "OUTSTATION", "LOCAL", "AIRPORT_TRANSFER"
    );

    public static final Set<String> VALID_CAR_TYPES =
            Set.of("SEDAN", "SUV", "INNOVA");

    // Validates fields common to both booking sources.
    // Returns error messages; empty list = valid.
    public static List<String> validate(String customerName, String phone,
                                        String tripType, String pickup,
                                        String dropLocation, String pickupTime,
                                        String carType) {
        List<String> errors = new ArrayList<>();

        if (blank(customerName))  errors.add("Name is required.");
        if (blank(phone))         errors.add("Phone is required.");
        if (blank(tripType))      errors.add("Trip type is required.");
        if (blank(pickup))        errors.add("Pickup location is required.");
        if (blank(dropLocation))  errors.add("Drop location is required.");
        if (blank(pickupTime))    errors.add("Pickup date and time are required.");
        if (blank(carType))       errors.add("Car type is required.");

        checkLength(customerName, 100, "Name", errors);
        checkLength(phone, 15, "Phone", errors);
        checkLength(tripType, 30, "Trip type", errors);
        checkLength(pickup, 255, "Pickup location", errors);
        checkLength(dropLocation, 255, "Drop location", errors);
        checkLength(pickupTime, 30, "Pickup date and time", errors);
        checkLength(carType, 50, "Car type", errors);

        if (!blank(phone) && !phone.matches("\\d{10}"))
            errors.add("Phone must be a 10-digit number.");

        if (!blank(tripType) && !VALID_TRIP_TYPES.contains(tripType))
            errors.add("Invalid trip type.");

        if (!blank(carType) && !VALID_CAR_TYPES.contains(carType))
            errors.add("Invalid car type.");

        if (!blank(pickupTime)) {
            try {
                LocalDateTime pt = LocalDateTime.parse(pickupTime);
                if (!pt.isAfter(LocalDateTime.now()))
                    errors.add("Pickup time must be in the future.");
            } catch (DateTimeParseException e) {
                errors.add("Invalid date/time format. Use YYYY-MM-DDTHH:MM.");
            }
        }

        return errors;
    }

    public static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static void checkLength(String value, int maximum, String label, List<String> errors) {
        if (value != null && value.length() > maximum) {
            errors.add(label + " must be " + maximum + " characters or fewer.");
        }
    }
}
