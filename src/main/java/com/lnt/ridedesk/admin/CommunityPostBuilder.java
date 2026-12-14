package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.VehicleTypes;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

public final class CommunityPostBuilder {

    private static final DateTimeFormatter PICKUP_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);
    private static final Map<String, String> PACKAGE_LABELS = Map.of(
            "4HR", "4 Hour Package",
            "8HR", "8 Hour Package",
            "SHORT_DROP", "Short Drop",
            "OUTSTATION", "Outstation",
            "LOCAL", "Local",
            "AIRPORT_TRANSFER", "Airport Transfer",
            "AIRPORT", "Airport Transfer",
            "ONE_WAY", "One Way"
    );

    private CommunityPostBuilder() {}

    public static String build(Booking booking) {
        String pickupTime = booking.getPickupTime() == null
                ? "Not set"
                : booking.getPickupTime().format(PICKUP_FORMAT);
        String payout = booking.getDriverPayout() == null
                ? "Not set"
                : "₹" + booking.getDriverPayout().toPlainString();
        String bata = booking.getOutstationBata() == null
                ? "Not specified"
                : "₹" + booking.getOutstationBata().toPlainString();
        String tollParkingNote = booking.getTollParkingNote() == null
                || booking.getTollParkingNote().isBlank()
                ? "None"
                : booking.getTollParkingNote().trim();

        return String.join("\n",
                "Driver opportunity",
                "Package: " + packageLabel(booking.getTripType()),
                "Pickup area: " + valueOrNotSet(booking.getPickup()),
                "Drop area: " + valueOrNotSet(booking.getDropLocation()),
                "Date and time: " + pickupTime,
                "Car type: " + VehicleTypes.labelFor(booking.getCarType()),
                "Driver payout: " + payout,
                "Outstation bata: " + bata,
                "Toll/parking note: " + tollParkingNote);
    }

    private static String packageLabel(String tripType) {
        if (tripType == null || tripType.isBlank()) return "Not set";
        String normalized = tripType.trim().toUpperCase(Locale.ROOT);
        return PACKAGE_LABELS.getOrDefault(normalized, normalized.replace('_', ' '));
    }

    private static String valueOrNotSet(String value) {
        return value == null || value.isBlank() ? "Not set" : value.trim();
    }
}
