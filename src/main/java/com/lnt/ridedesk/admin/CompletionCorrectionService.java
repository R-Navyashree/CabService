package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.TripCompletionCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
public class CompletionCorrectionService {

    private final AdminBookingRepository bookingRepository;
    private final CompletionCorrectionRepository correctionRepository;
    private final PaymentService paymentService;

    public CompletionCorrectionService(AdminBookingRepository bookingRepository,
                                       CompletionCorrectionRepository correctionRepository,
                                       PaymentService paymentService) {
        this.bookingRepository = bookingRepository;
        this.correctionRepository = correctionRepository;
        this.paymentService = paymentService;
    }

    @Transactional
    public TripCompletionCalculator.Totals recordMissingDetails(long bookingId,
                                                                 CompletionCorrectionRequest request,
                                                                 String ownerUsername) {
        if (request == null) throw new IllegalArgumentException("Correction details are required.");
        String reason = requiredText(request.getReason(), "A correction reason is required.", 500);
        Booking booking = bookingRepository.findByIdForUpdate(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        if (!"COMPLETED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("Only completed bookings can have completion details corrected.");
        }
        if (booking.getActualEndTime() != null
                || booking.getExtraCustomerCharge() != null
                || booking.getExtraDriverPay() != null
                || booking.getTollAmount() != null
                || booking.getParkingAmount() != null
                || booking.getOutstationBataDays() != null) {
            throw new IllegalArgumentException(
                    "This booking already has completion details and cannot use the missing-details correction.");
        }

        BigDecimal agreedFare = preserveOrComplete(
                booking.getAgreedFare(), request.getAgreedFare(), "Agreed fare");
        BigDecimal driverPayout = preserveOrComplete(
                booking.getDriverPayout(), request.getDriverPayout(), "Driver payout");
        BigDecimal perDayBata = booking.getOutstationBata();
        if (perDayBata != null) requireNonNegative(perDayBata, "Per-day outstation bata");

        LocalDateTime actualEndTime = parseEndTime(request.getActualEndTime());
        if (booking.getPickupTime() == null || !actualEndTime.isAfter(booking.getPickupTime())) {
            throw new IllegalArgumentException("Actual end time must be after the pickup time.");
        }
        if (actualEndTime.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Actual end time cannot be in the future.");
        }

        BigDecimal extraCustomerCharge = parseMoney(
                request.getExtraCustomerCharge(), "Extra customer charge");
        BigDecimal extraDriverPay = parseMoney(request.getExtraDriverPay(), "Extra driver pay");
        BigDecimal toll = parseMoney(request.getToll(), "Toll");
        BigDecimal parking = parseMoney(request.getParking(), "Parking");
        boolean outstation = "OUTSTATION".equalsIgnoreCase(booking.getTripType());
        int bataDays = parseBataDays(request.getOutstationBataDays(), outstation);
        if (bataDays > 0 && perDayBata == null) {
            throw new IllegalArgumentException("Set the per-day outstation bata before entering bata days.");
        }

        TripCompletionCalculator.Totals totals = TripCompletionCalculator.calculate(
                agreedFare, extraCustomerCharge, driverPayout, extraDriverPay,
                perDayBata, bataDays, toll, parking);
        paymentService.validateCompletedPayoutChange(
                bookingId, totals.finalBill(), totals.driverAmountOwed());

        CompletionCorrectionSnapshot before = snapshot(booking);
        CompletionCorrectionSnapshot after = new CompletionCorrectionSnapshot(
                agreedFare, driverPayout, actualEndTime, extraCustomerCharge, extraDriverPay,
                toll, parking, bataDays);
        int updated = bookingRepository.completeLegacyRecord(
                bookingId, agreedFare, driverPayout, actualEndTime,
                extraCustomerCharge, extraDriverPay, toll, parking, bataDays);
        if (updated != 1) {
            throw new IllegalArgumentException(
                    "This booking changed while the correction was being saved. Refresh and try again.");
        }

        correctionRepository.record(
                bookingId, ownerUsername, reason, LocalDateTime.now(), before, after);
        paymentService.syncPendingDriverAmount(bookingId, totals.driverAmountOwed());
        return totals;
    }

    public List<CompletionCorrectionEvent> history(long bookingId) {
        if (bookingRepository.findById(bookingId) == null) {
            throw new IllegalArgumentException("Booking not found.");
        }
        return correctionRepository.findByBookingId(bookingId);
    }

    private CompletionCorrectionSnapshot snapshot(Booking booking) {
        return new CompletionCorrectionSnapshot(
                booking.getAgreedFare(), booking.getDriverPayout(), booking.getActualEndTime(),
                booking.getExtraCustomerCharge(), booking.getExtraDriverPay(),
                booking.getTollAmount(), booking.getParkingAmount(), booking.getOutstationBataDays());
    }

    private BigDecimal preserveOrComplete(BigDecimal existing, String requested, String label) {
        if (existing == null) return parseMoney(requested, label);
        if (requested != null && !requested.isBlank()) {
            BigDecimal submitted = parseMoney(requested, label);
            if (existing.compareTo(submitted) != 0) {
                throw new IllegalArgumentException(label + " is already set and cannot be changed here.");
            }
        }
        return existing;
    }

    private BigDecimal parseMoney(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        try {
            BigDecimal amount = new BigDecimal(raw.trim());
            requireNonNegative(amount, label);
            amount = amount.setScale(2, RoundingMode.UNNECESSARY);
            if (amount.precision() > 10) {
                throw new IllegalArgumentException(label + " must fit DECIMAL(10,2).");
            }
            return amount;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException(label + " must be a valid DECIMAL(10,2) value.", e);
        }
    }

    private void requireNonNegative(BigDecimal amount, String label) {
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(label + " cannot be negative.");
        }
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

    private int parseBataDays(String raw, boolean outstation) {
        if (raw == null || raw.isBlank()) {
            if (outstation) {
                throw new IllegalArgumentException("Bata days are required for outstation trips.");
            }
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

    private String requiredText(String raw, String error, int maxLength) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException(error);
        String value = raw.trim();
        if (value.length() > maxLength) {
            throw new IllegalArgumentException("Correction reason must be " + maxLength + " characters or fewer.");
        }
        return value;
    }
}
