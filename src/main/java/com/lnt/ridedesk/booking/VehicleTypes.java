package com.lnt.ridedesk.booking;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class VehicleTypes {

    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("SEDAN", "Sedan"),
            Map.entry("SUV", "SUV"),
            Map.entry("INNOVA", "Toyota Innova"),
            Map.entry("INNOVA_HYCROSS", "Toyota Innova Hycross"),
            Map.entry("INNOVA_CRYSTA", "Toyota Innova Crysta"),
            Map.entry("ERTIGA", "Maruti Suzuki Ertiga"),
            Map.entry("SWIFT_DZIRE", "Maruti Suzuki Swift Dzire"),
            Map.entry("TT", "TT"),
            Map.entry("TRAVELLER", "Traveller")
    );

    public static final Set<String> VALID_TYPES = LABELS.keySet();

    private VehicleTypes() {}

    public static boolean isValid(String value) {
        return value != null && VALID_TYPES.contains(value.trim().toUpperCase(Locale.ROOT));
    }

    public static String labelFor(String value) {
        if (value == null || value.isBlank()) return "Not set";
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return LABELS.getOrDefault(normalized, value.trim());
    }
}
