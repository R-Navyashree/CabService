package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PaymentService {

    private static final Set<String> PAYMENT_TYPES = Set.of("ADVANCE", "BALANCE", "REFUND");
    private static final Set<String> PAYMENT_METHODS = Set.of("CASH", "UPI", "BANK", "OTHER");

    private final AdminBookingRepository bookingRepo;
    private final CustomerPaymentRepository paymentRepo;
    private final DriverSettlementRepository settlementRepo;

    public PaymentService(AdminBookingRepository bookingRepo,
                         CustomerPaymentRepository paymentRepo,
                         DriverSettlementRepository settlementRepo) {
        this.bookingRepo = bookingRepo;
        this.paymentRepo = paymentRepo;
        this.settlementRepo = settlementRepo;
    }

    @Transactional
    public CustomerPaymentResult recordCustomerPayment(long bookingId, CustomerPaymentRequest request) {
        if (request == null) throw new IllegalArgumentException("Payment details are required.");
        Booking booking = requireLockedBooking(bookingId);
        ensurePaymentsAllowed(booking, request.getPaymentType());

        BigDecimal amount = parseMoney(request.getAmount());
        String type = normalizeChoice(request.getPaymentType(), PAYMENT_TYPES, "Payment type");
        String method = normalizeChoice(request.getMethod(), PAYMENT_METHODS, "Payment method");
        LocalDate paymentDate = parseDate(request.getPaymentDate(), "Payment date");
        String note = normalizeText(request.getNote(), "Note");

        BigDecimal due = amountDue(booking);
        if (due == null) {
            throw new IllegalArgumentException(
                    "An agreed fare or final bill is required before recording a payment.");
        }

        List<BookingPayment> payments = paymentRepo.findByBookingId(bookingId);
        BookingPayment candidate = new BookingPayment(
                null, bookingId, type, amount, method, paymentDate, note, null, null);
        CustomerPaymentCalculator.Summary projected = calculateWith(payments, candidate, due);
        validateBalance(projected, due);

        BookingPayment saved = paymentRepo.insert(candidate);
        return new CustomerPaymentResult(saved, CustomerPaymentCalculator.calculate(
                due, append(payments, saved)));
    }

    @Transactional
    public CustomerPaymentResult reverseCustomerPayment(long bookingId,
                                                        long paymentId,
                                                        PaymentReversalRequest request) {
        if (request == null) throw new IllegalArgumentException("Reversal details are required.");
        Booking booking = requireLockedBooking(bookingId);
        if ("REJECTED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("Payments cannot be recorded on rejected bookings.");
        }

        String reason = normalizeText(request.getReason(), "Reversal reason");
        if (reason == null) throw new IllegalArgumentException("A reason is required for a reversal.");
        String method = normalizeChoice(request.getMethod(), PAYMENT_METHODS, "Payment method");
        LocalDate paymentDate = parseDate(request.getPaymentDate(), "Payment date");
        BigDecimal due = amountDue(booking);
        if (due == null) {
            throw new IllegalArgumentException(
                    "An agreed fare or final bill is required before reversing a payment.");
        }

        BookingPayment original = paymentRepo.findByIdForBooking(paymentId, bookingId);
        if (original == null) throw new IllegalArgumentException("Payment not found for this booking.");
        if (paymentRepo.hasReversal(paymentId)) {
            throw new IllegalArgumentException("This payment already has a reversing entry.");
        }

        List<BookingPayment> payments = paymentRepo.findByBookingId(bookingId);
        BookingPayment reversal = new BookingPayment(
                null, bookingId, original.paymentType(), original.amount(), method,
                paymentDate, null, original.id(), reason);
        CustomerPaymentCalculator.Summary projected = calculateWith(payments, reversal, due);
        validateBalance(projected, due);

        BookingPayment saved = paymentRepo.insert(reversal);
        return new CustomerPaymentResult(saved, CustomerPaymentCalculator.calculate(
                due, append(payments, saved)));
    }

    public CustomerPaymentHistory paymentHistory(long bookingId) {
        Booking booking = bookingRepo.findById(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        List<BookingPayment> payments = paymentRepo.findByBookingId(bookingId);
        BigDecimal due = amountDue(booking);
        return new CustomerPaymentHistory(
                payments, due, CustomerPaymentCalculator.calculate(due, payments));
    }

    public void addFinancialSummaries(List<Booking> bookings) {
        if (bookings.isEmpty()) return;
        List<Long> bookingIds = bookings.stream().map(Booking::getId).toList();
        Map<Long, List<BookingPayment>> paymentsByBooking =
                paymentRepo.findByBookingIds(bookingIds).stream()
                        .collect(Collectors.groupingBy(BookingPayment::bookingId));
        Map<Long, DriverSettlement> settlementsByBooking =
                settlementRepo.findByBookingIds(bookingIds);

        for (Booking booking : bookings) {
            List<BookingPayment> payments = paymentsByBooking.getOrDefault(
                    booking.getId(), List.of());
            CustomerPaymentCalculator.Summary summary =
                    CustomerPaymentCalculator.calculate(amountDue(booking), payments);
            booking.setAmountReceived(summary.amountReceived());
            booking.setBalanceDue(summary.balanceDue());
            booking.setPaymentStatus(summary.status());

            if (booking.getActualEndTime() != null && booking.getDriverAmountOwed() != null) {
                DriverSettlement settlement = settlementsByBooking.get(booking.getId());
                if (settlement == null) {
                    booking.setDriverPaymentStatus("PENDING");
                } else {
                    booking.setDriverAmountOwed(settlement.amountOwed());
                    booking.setDriverPaymentStatus(settlement.status());
                    booking.setDriverPaidDate(settlement.paidDate());
                    booking.setDriverPaymentMethod(settlement.method());
                }
            }
        }
    }

    @Transactional
    public DriverSettlement markDriverPaid(long bookingId, DriverPaymentRequest request) {
        if (request == null) throw new IllegalArgumentException("Driver payment details are required.");
        Booking booking = requireLockedBooking(bookingId);
        if (!"COMPLETED".equals(booking.getStatus()) || booking.getActualEndTime() == null) {
            throw new IllegalArgumentException("Driver payment can only be recorded for a completed trip.");
        }
        if (booking.getDriverAmountOwed() == null) {
            throw new IllegalArgumentException("Driver amount owed is unavailable for this booking.");
        }

        LocalDate paidDate = parseDate(request.getPaidDate(), "Paid date");
        String method = normalizeChoice(request.getMethod(), PAYMENT_METHODS, "Payment method");
        settlementRepo.createPendingIfAbsent(bookingId, booking.getDriverAmountOwed());
        DriverSettlement settlement = settlementRepo.findByBookingId(bookingId);
        if (settlement != null && "PAID".equals(settlement.status())) {
            throw new IllegalArgumentException("Driver payment is already recorded as paid.");
        }
        int updated = settlementRepo.markPaid(
                bookingId, booking.getDriverAmountOwed(), paidDate, method);
        if (updated != 1) {
            throw new IllegalArgumentException("Driver payment status changed; refresh and try again.");
        }
        return new DriverSettlement(
                bookingId, booking.getDriverAmountOwed(), "PAID", paidDate, method);
    }

    public void validateCompletedPayoutChange(long bookingId,
                                              BigDecimal newFinalBill,
                                              BigDecimal newDriverAmountOwed) {
        List<BookingPayment> payments = paymentRepo.findByBookingId(bookingId);
        CustomerPaymentCalculator.Summary summary =
                CustomerPaymentCalculator.calculate(newFinalBill, payments);
        validateBalance(summary, newFinalBill);

        DriverSettlement settlement = settlementRepo.findByBookingId(bookingId);
        if (settlement != null && "PAID".equals(settlement.status())
                && settlement.amountOwed().compareTo(newDriverAmountOwed) != 0) {
            throw new IllegalArgumentException(
                    "Driver payment is already recorded; the settled amount cannot be changed.");
        }
    }

    public void syncPendingDriverAmount(long bookingId, BigDecimal amountOwed) {
        settlementRepo.createPendingIfAbsent(bookingId, amountOwed);
        settlementRepo.updatePendingAmount(bookingId, amountOwed);
    }

    private Booking requireLockedBooking(long bookingId) {
        Booking booking = bookingRepo.findByIdForUpdate(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        return booking;
    }

    private void ensurePaymentsAllowed(Booking booking, String rawType) {
        if ("REJECTED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("Payments cannot be recorded on rejected bookings.");
        }
        String type = rawType == null ? "" : rawType.trim().toUpperCase(Locale.ROOT);
        if ("CANCELLED".equals(booking.getStatus()) && !"REFUND".equals(type)) {
            throw new IllegalArgumentException(
                    "Only refunds can be recorded on cancelled bookings.");
        }
    }

    private BigDecimal amountDue(Booking booking) {
        return "COMPLETED".equals(booking.getStatus())
                ? booking.getFinalBill()
                : booking.getAgreedFare();
    }

    private CustomerPaymentCalculator.Summary calculateWith(List<BookingPayment> payments,
                                                            BookingPayment candidate,
                                                            BigDecimal due) {
        return CustomerPaymentCalculator.calculate(due, append(payments, candidate));
    }

    private List<BookingPayment> append(List<BookingPayment> payments, BookingPayment payment) {
        List<BookingPayment> result = new ArrayList<>(payments);
        result.add(payment);
        return result;
    }

    private void validateBalance(CustomerPaymentCalculator.Summary summary, BigDecimal due) {
        if (summary.amountReceived().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Refund cannot exceed the amount received.");
        }
        if (summary.amountReceived().compareTo(due) > 0) {
            throw new IllegalArgumentException("Payment would exceed the amount due.");
        }
    }

    private BigDecimal parseMoney(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Payment amount is required.");
        }
        try {
            BigDecimal amount = new BigDecimal(raw.trim());
            if (amount.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Payment amount cannot be negative.");
            }
            amount = amount.setScale(2, RoundingMode.UNNECESSARY);
            if (amount.precision() > 10) {
                throw new IllegalArgumentException("Payment amount must fit DECIMAL(10,2).");
            }
            return amount;
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Payment amount must be a valid DECIMAL(10,2) value.", e);
        }
    }

    private String normalizeChoice(String raw, Set<String> allowed, String label) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException(label + " is required.");
        String value = raw.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(value)) {
            throw new IllegalArgumentException(label + " must be a supported value.");
        }
        return value;
    }

    private LocalDate parseDate(String raw, String label) {
        if (raw == null || raw.isBlank()) throw new IllegalArgumentException(label + " is required.");
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(label + " must be a valid date.", e);
        }
    }

    private String normalizeText(String raw, String label) {
        if (raw == null || raw.isBlank()) return null;
        String value = raw.trim();
        if (value.length() > 255) {
            throw new IllegalArgumentException(label + " must be 255 characters or fewer.");
        }
        return value;
    }
}
