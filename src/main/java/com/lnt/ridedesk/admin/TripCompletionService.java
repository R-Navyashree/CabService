package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.TripCompletionCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

@Service
public class TripCompletionService {

    private final AdminBookingRepository bookingRepo;
    private final DriverSettlementRepository settlementRepo;
    private final BookingStatusHistoryRepository statusHistoryRepository;

    public TripCompletionService(AdminBookingRepository bookingRepo,
                                 DriverSettlementRepository settlementRepo,
                                 BookingStatusHistoryRepository statusHistoryRepository) {
        this.bookingRepo = bookingRepo;
        this.settlementRepo = settlementRepo;
        this.statusHistoryRepository = statusHistoryRepository;
    }

    @Transactional
    public TripCompletionCalculator.Totals complete(long bookingId,
                                                    TripCompletionRequest request,
                                                    String ownerUsername) {
        if (request == null) throw new IllegalArgumentException("Completion details are required.");

        Booking booking = bookingRepo.findByIdForUpdate(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        if (!"ASSIGNED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("Only ASSIGNED bookings can be completed.");
        }
        BigDecimal agreedFare = booking.getAgreedFare();
        if (agreedFare == null) {
            agreedFare = parseNonNegativeMoney(request.getAgreedFare(), "Agreed fare");
        } else if (request.getAgreedFare() != null && !request.getAgreedFare().isBlank()) {
            throw new IllegalArgumentException(
                    "Agreed fare is already set and cannot be changed during completion.");
        }
        if (booking.getDriverPayout() == null) {
            throw new IllegalArgumentException("Set the driver payout before completing this booking.");
        }

        LocalDateTime actualEndTime = parseEndTime(request.getActualEndTime());
        if (booking.getPickupTime() == null || !actualEndTime.isAfter(booking.getPickupTime())) {
            throw new IllegalArgumentException("Actual end time must be after the pickup time.");
        }
        if (actualEndTime.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Actual end time cannot be in the future.");
        }

        BigDecimal extraCustomerCharge = parseNonNegativeMoney(
                request.getExtraCustomerCharge(), "Extra customer charge");
        BigDecimal extraDriverPay = parseNonNegativeMoney(request.getExtraDriverPay(), "Extra driver pay");
        BigDecimal toll = parseNonNegativeMoney(request.getToll(), "Toll");
        BigDecimal parking = parseNonNegativeMoney(request.getParking(), "Parking");
        boolean outstation = "OUTSTATION".equalsIgnoreCase(booking.getTripType());
        int bataDays = parseBataDays(request.getOutstationBataDays(), outstation);
        BigDecimal perDayBata = booking.getOutstationBata();
        if (bataDays > 0 && perDayBata == null) {
            throw new IllegalArgumentException("Set the per-day outstation bata before entering bata days.");
        }
        requireNonNegative(agreedFare, "Agreed fare");
        requireNonNegative(booking.getDriverPayout(), "Driver payout");
        if (perDayBata != null) requireNonNegative(perDayBata, "Per-day outstation bata");

        TripCompletionCalculator.Totals totals = TripCompletionCalculator.calculate(
                agreedFare, extraCustomerCharge, booking.getDriverPayout(),
                extraDriverPay, perDayBata, bataDays, toll, parking);

        int updated = bookingRepo.complete(
                bookingId, agreedFare, actualEndTime, extraCustomerCharge, extraDriverPay,
                toll, parking, bataDays);
        if (updated != 1) {
            throw new IllegalArgumentException("This booking was already completed or is no longer assigned.");
        }
        settlementRepo.createPending(bookingId, totals.driverAmountOwed());
        statusHistoryRepository.record(
                bookingId, "ASSIGNED", "COMPLETED", ownerUsername, null);
        return totals;
    }

    private LocalDateTime parseEndTime(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Actual end time is required.");
        }
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Actual end time must be a valid local date and time.", e);
        }
    }

    private BigDecimal parseNonNegativeMoney(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        try {
            BigDecimal amount = new BigDecimal(raw.trim());
            requireNonNegative(amount, label);
            return amount;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " must be a valid number.", e);
        }
    }

    private int parseBataDays(String raw, boolean outstation) {
        if (raw == null || raw.isBlank()) {
            if (outstation) throw new IllegalArgumentException("Bata days are required for outstation trips.");
            return 0;
        }
        try {
            int days = Integer.parseInt(raw.trim());
            if (days < 0) throw new IllegalArgumentException("Bata days cannot be negative.");
            if (!outstation && days != 0) {
                throw new IllegalArgumentException("Bata days can only be entered for outstation trips.");
            }
            return days;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bata days must be a whole number.", e);
        }
    }

    private void requireNonNegative(BigDecimal amount, String label) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(label + " cannot be negative.");
        }
    }
}
