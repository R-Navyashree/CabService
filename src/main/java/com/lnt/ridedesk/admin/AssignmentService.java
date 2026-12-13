package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

@Service
public class AssignmentService {

    private final AdminBookingRepository bookingRepo;
    private final AdminDriverRepository  driverRepo;
    private final AdminVehicleRepository vehicleRepo;
    private final FareService            fareService;

    public AssignmentService(AdminBookingRepository bookingRepo,
                             AdminDriverRepository driverRepo,
                             AdminVehicleRepository vehicleRepo,
                             FareService fareService) {
        this.bookingRepo = bookingRepo;
        this.driverRepo  = driverRepo;
        this.vehicleRepo = vehicleRepo;
        this.fareService = fareService;
    }

    // All validation, locking and saving happen inside a single transaction.
    // SELECT ... FOR UPDATE on driver and vehicle rows serialises concurrent requests
    // for the same driver or car — the second request blocks until the first commits,
    // then sees the updated data and fails the overlap check.
    @Transactional
    public void assign(long bookingId, AssignRequest req) {

        // --- Basic presence checks ---
        if (req.getDriverId()  == null) throw new IllegalArgumentException("Driver is required.");
        if (req.getVehicleId() == null) throw new IllegalArgumentException("Vehicle is required.");
        if (req.getExpectedEndTime() == null || req.getExpectedEndTime().isBlank())
            throw new IllegalArgumentException("Expected end time is required.");

        // --- Parse end time ---
        LocalDateTime endTime;
        try {
            endTime = LocalDateTime.parse(req.getExpectedEndTime());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid end time format. Use YYYY-MM-DDTHH:MM.");
        }

        // --- Parse optional fare fields (BigDecimal — never double) ---
        BigDecimal distanceKm   = parseMoney(req.getDistanceKm(),  "Distance");
        BigDecimal agreedFare   = parseMoney(req.getAgreedFare(),  "Agreed fare");

        if (distanceKm != null && distanceKm.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Distance must be greater than zero.");
        if (agreedFare != null && agreedFare.compareTo(BigDecimal.ZERO) < 0)
            throw new IllegalArgumentException("Agreed fare cannot be negative.");

        // --- Lock and load the booking row ---
        Booking booking = bookingRepo.findByIdForUpdate(bookingId);
        if (booking == null)
            throw new IllegalArgumentException("Booking not found.");
        if (!"ACCEPTED".equals(booking.getStatus()))
            throw new IllegalArgumentException("Only ACCEPTED bookings can be assigned.");
        if (!endTime.isAfter(booking.getPickupTime()))
            throw new IllegalArgumentException("Expected end time must be after pickup time.");

        // --- Lock the driver row ---
        Driver driver = driverRepo.findByIdForUpdate(req.getDriverId());
        if (driver == null)
            throw new IllegalArgumentException("Driver not found.");
        if (!driver.isActive())
            throw new IllegalArgumentException("Driver " + driver.getName() + " is not active.");

        // --- Lock the vehicle row ---
        Vehicle vehicle = vehicleRepo.findByIdForUpdate(req.getVehicleId());
        if (vehicle == null)
            throw new IllegalArgumentException("Vehicle not found.");
        if (!vehicle.isActive())
            throw new IllegalArgumentException("Vehicle " + vehicle.getNumber() + " is not active.");

        // --- Car type must match the booking ---
        if (!vehicle.getCarType().equalsIgnoreCase(booking.getCarType())) {
            throw new IllegalArgumentException(
                "Vehicle type " + vehicle.getCarType() +
                " does not match booking car type " + booking.getCarType() + "."
            );
        }

        // --- Overlap check for driver ---
        int driverClash = bookingRepo.countDriverOverlaps(
            driver.getId(), booking.getPickupTime(), endTime, bookingId
        );
        if (driverClash > 0)
            throw new IllegalArgumentException(
                "Driver " + driver.getName() + " already has a trip during that time.");

        // --- Overlap check for vehicle ---
        int vehicleClash = bookingRepo.countVehicleOverlaps(
            vehicle.getId(), booking.getPickupTime(), endTime, bookingId
        );
        if (vehicleClash > 0)
            throw new IllegalArgumentException(
                "Vehicle " + vehicle.getNumber() + " is already assigned during that time.");

        // --- Calculate suggested fare if distance was provided ---
        BigDecimal suggestedFare = null;
        if (distanceKm != null) {
            try {
                suggestedFare = fareService.estimate(
                    booking.getCarType(), booking.getTripType(), distanceKm
                ).suggestedFare();
            } catch (IllegalArgumentException e) {
                // No rate set for this combination — suggested fare stays null, that is fine
            }
        }

        // --- Save the assignment ---
        bookingRepo.updateAssignment(bookingId, driver.getId(), vehicle.getId(),
                                     endTime, distanceKm, suggestedFare, agreedFare);
    }

    // Parses a nullable decimal string to BigDecimal.
    // Throws IllegalArgumentException if the string is present but not a valid number.
    // Never uses Double.parseDouble.
    private BigDecimal parseMoney(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                fieldName + " must be a valid number (e.g. 42.5 or 650.00).");
        }
    }
}
