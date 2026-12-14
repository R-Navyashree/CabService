package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class AssignmentService {

    private final AdminBookingRepository bookingRepo;
    private final SavedDriverService savedDriverService;
    private final FareService fareService;
    private final BookingStatusHistoryRepository statusHistoryRepository;

    public AssignmentService(AdminBookingRepository bookingRepo,
                             SavedDriverService savedDriverService,
                             FareService fareService,
                             BookingStatusHistoryRepository statusHistoryRepository) {
        this.bookingRepo = bookingRepo;
        this.savedDriverService = savedDriverService;
        this.fareService = fareService;
        this.statusHistoryRepository = statusHistoryRepository;
    }

    // The booking row lock serializes simultaneous assignments of the same booking.
    @Transactional
    public void assign(long bookingId, AssignRequest req, String ownerUsername) {
        boolean savedDriverSelected = req.getSavedDriverPhone() != null
                && !req.getSavedDriverPhone().isBlank();
        if (savedDriverSelected && req.isSaveDriver())
            throw new IllegalArgumentException("A selected saved driver is already saved.");

        SavedDriver assignmentDetails = savedDriverSelected
                ? savedDriverService.findForAssignment(req.getSavedDriverPhone())
                : savedDriverService.resolveManualDetails(
                        req.getDriverName(), req.getDriverPhone(),
                        req.getVehicleNumber(), req.getVehicleModel());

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
        if (!"ACCEPTED".equals(booking.getStatus()) && !"POSTED".equals(booking.getStatus()))
            throw new IllegalArgumentException("Only ACCEPTED or POSTED bookings can be assigned.");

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
        int updated = bookingRepo.updateAssignment(
                bookingId, assignmentDetails.name(), assignmentDetails.phone(),
                assignmentDetails.vehicleNumber(), assignmentDetails.vehicleModel(),
                distanceKm, suggestedFare, agreedFare);
        if (updated != 1)
            throw new IllegalArgumentException("This booking was already assigned or is no longer assignable.");

        statusHistoryRepository.record(
                bookingId, booking.getStatus(), "ASSIGNED", ownerUsername, null);
        if (req.isSaveDriver()) savedDriverService.saveIfRequested(assignmentDetails);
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
