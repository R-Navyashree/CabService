package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceTest {

    private final AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
    private final CustomerPaymentRepository paymentRepo = mock(CustomerPaymentRepository.class);
    private final DriverSettlementRepository settlementRepo =
            mock(DriverSettlementRepository.class);
    private final PaymentService service =
            new PaymentService(bookingRepo, paymentRepo, settlementRepo);

    @Test
    void recordsPartPaymentAndReturnsCalculatedBalance() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("ACCEPTED", "6400.00"));
        when(paymentRepo.findByBookingId(1L)).thenReturn(List.of());
        when(paymentRepo.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CustomerPaymentResult result = service.recordCustomerPayment(1L,
                paymentRequest("ADVANCE", "2000.00", "CASH"));

        assertEquals(new BigDecimal("2000.00"), result.summary().amountReceived());
        assertEquals(new BigDecimal("4400.00"), result.summary().balanceDue());
        assertEquals("PART_PAID", result.summary().status());
    }

    @Test
    void rejectsOverpayment() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("ACCEPTED", "6400.00"));
        when(paymentRepo.findByBookingId(1L)).thenReturn(List.of());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordCustomerPayment(1L,
                        paymentRequest("BALANCE", "6401.00", "UPI")));

        assertEquals("Payment would exceed the amount due.", error.getMessage());
        verify(paymentRepo, never()).insert(any());
    }

    @Test
    void rejectsNegativeAmounts() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("ACCEPTED", "6400.00"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordCustomerPayment(1L,
                        paymentRequest("ADVANCE", "-0.01", "CASH")));

        assertEquals("Payment amount cannot be negative.", error.getMessage());
        verify(paymentRepo, never()).insert(any());
    }

    @Test
    void permitsRefundWithinNetReceipts() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("COMPLETED", "6400.00"));
        when(paymentRepo.findByBookingId(1L)).thenReturn(List.of(
                new BookingPayment(1L, 1L, "ADVANCE", new BigDecimal("2000.00"),
                        "CASH", LocalDate.of(2026, 12, 1), null, null, null)));
        when(paymentRepo.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CustomerPaymentResult result = service.recordCustomerPayment(1L,
                paymentRequest("REFUND", "500.00", "BANK"));

        assertEquals(new BigDecimal("1500.00"), result.summary().amountReceived());
        assertEquals(new BigDecimal("4900.00"), result.summary().balanceDue());
    }

    @Test
    void rejectsRefundAboveNetReceipts() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("COMPLETED", "6400.00"));
        when(paymentRepo.findByBookingId(1L)).thenReturn(List.of());

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordCustomerPayment(1L,
                        paymentRequest("REFUND", "1.00", "CASH")));

        assertEquals("Refund cannot exceed the amount received.", error.getMessage());
        verify(paymentRepo, never()).insert(any());
    }

    @Test
    void rejectsAllPaymentsOnRejectedBookings() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("REJECTED", "6400.00"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordCustomerPayment(1L,
                        paymentRequest("ADVANCE", "1.00", "CASH")));

        assertEquals("Payments cannot be recorded on rejected bookings.", error.getMessage());
        verify(paymentRepo, never()).insert(any());
    }

    @Test
    void cancelledBookingsAllowRefundsButNotNewCollections() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("CANCELLED", "6400.00"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordCustomerPayment(1L,
                        paymentRequest("ADVANCE", "1.00", "CASH")));

        assertEquals("Only refunds can be recorded on cancelled bookings.", error.getMessage());
        verify(paymentRepo, never()).insert(any());
    }

    @Test
    void requiresKnownFareBeforeAcceptingPayments() {
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("ACCEPTED", null));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordCustomerPayment(1L,
                        paymentRequest("ADVANCE", "1.00", "CASH")));

        assertEquals("An agreed fare or final bill is required before recording a payment.",
                error.getMessage());
        verify(paymentRepo, never()).insert(any());
    }

    @Test
    void recordsReversalAsANewEntryWithReason() {
        BookingPayment original = new BookingPayment(5L, 1L, "ADVANCE",
                new BigDecimal("2000.00"), "CASH", LocalDate.of(2026, 12, 1),
                null, null, null);
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking("ACCEPTED", "6400.00"));
        when(paymentRepo.findByIdForBooking(5L, 1L)).thenReturn(original);
        when(paymentRepo.hasReversal(5L)).thenReturn(false);
        when(paymentRepo.findByBookingId(1L)).thenReturn(List.of(original));
        when(paymentRepo.insert(any())).thenAnswer(invocation -> invocation.getArgument(0));
        PaymentReversalRequest request = new PaymentReversalRequest();
        request.setReason("Duplicate entry");
        request.setMethod("CASH");
        request.setPaymentDate("2026-12-14");

        CustomerPaymentResult result = service.reverseCustomerPayment(1L, 5L, request);

        assertEquals(new BigDecimal("0.00"), result.summary().amountReceived());
        assertEquals("Duplicate entry", result.payment().reason());
        assertEquals(5L, result.payment().reversalOfPaymentId());
    }

    @Test
    void recordsDriverSettlementAsPaidWithDateAndMethod() {
        Booking booking = booking("COMPLETED", "6400.00");
        booking.setDriverAmountOwed(new BigDecimal("1200.00"));
        booking.setActualEndTime(java.time.LocalDateTime.of(2026, 12, 1, 10, 0));
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking);
        when(settlementRepo.findByBookingId(1L)).thenReturn(
                new DriverSettlement(1L, new BigDecimal("1200.00"), "PENDING", null, null));
        when(settlementRepo.markPaid(1L, new BigDecimal("1200.00"),
                LocalDate.of(2026, 12, 14), "UPI")).thenReturn(1);
        DriverPaymentRequest request = new DriverPaymentRequest();
        request.setPaidDate("2026-12-14");
        request.setMethod("UPI");

        DriverSettlement settlement = service.markDriverPaid(1L, request);

        assertEquals("PAID", settlement.status());
        assertEquals(LocalDate.of(2026, 12, 14), settlement.paidDate());
        assertEquals("UPI", settlement.method());
    }

    private Booking booking(String status, String fare) {
        Booking booking = new Booking();
        booking.setId(1L);
        booking.setStatus(status);
        booking.setAgreedFare(fare == null ? null : new BigDecimal(fare));
        if ("COMPLETED".equals(status)) {
            booking.setActualEndTime(java.time.LocalDateTime.of(2026, 12, 1, 10, 0));
            booking.setFinalBill(new BigDecimal("6400.00"));
        }
        return booking;
    }

    private CustomerPaymentRequest paymentRequest(String type, String amount, String method) {
        CustomerPaymentRequest request = new CustomerPaymentRequest();
        request.setPaymentType(type);
        request.setAmount(amount);
        request.setMethod(method);
        request.setPaymentDate("2026-12-14");
        return request;
    }
}
