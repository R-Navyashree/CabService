package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.TripCompletionCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompletionCorrectionServiceTest {

    private final AdminBookingRepository bookingRepository = mock(AdminBookingRepository.class);
    private final CompletionCorrectionRepository correctionRepository =
            mock(CompletionCorrectionRepository.class);
    private final PaymentService paymentService = mock(PaymentService.class);
    private final CompletionCorrectionService service =
            new CompletionCorrectionService(bookingRepository, correctionRepository, paymentService);

    @Test
    void recordsMissingCompletionDataWithReasonAndPreservesSavedFareAndPayout() {
        Booking booking = legacyCompletedBooking();
        when(bookingRepository.findByIdForUpdate(9L)).thenReturn(booking);
        when(bookingRepository.completeLegacyRecord(
                eq(9L), any(), any(), any(), any(), any(), any(), any(), eq(0))).thenReturn(1);

        TripCompletionCalculator.Totals totals =
                service.recordMissingDetails(9L, request(), "owner");

        assertEquals(new BigDecimal("1300.00"), totals.finalBill());
        assertEquals(new BigDecimal("750.00"), totals.driverAmountOwed());
        verify(paymentService).validateCompletedPayoutChange(
                9L, new BigDecimal("1300.00"), new BigDecimal("750.00"));
        verify(bookingRepository).completeLegacyRecord(
                eq(9L), eq(new BigDecimal("1000.00")), eq(new BigDecimal("600.00")),
                any(), eq(new BigDecimal("200.00")), eq(new BigDecimal("50.00")),
                eq(new BigDecimal("60.00")), eq(new BigDecimal("40.00")), eq(0));
        verify(correctionRepository).record(
                eq(9L), eq("owner"), eq("Backfilled missing completion data"),
                any(), any(CompletionCorrectionSnapshot.class),
                any(CompletionCorrectionSnapshot.class));
        verify(paymentService).syncPendingDriverAmount(9L, new BigDecimal("750.00"));
    }

    @Test
    void rejectsNonCompletedBookings() {
        Booking booking = legacyCompletedBooking();
        booking.setStatus("ASSIGNED");
        when(bookingRepository.findByIdForUpdate(9L)).thenReturn(booking);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordMissingDetails(9L, request(), "owner"));

        assertEquals("Only completed bookings can have completion details corrected.", error.getMessage());
        verify(bookingRepository, never()).completeLegacyRecord(
                eq(9L), any(), any(), any(), any(), any(), any(), any(), any(int.class));
    }

    @Test
    void rejectsRecordsThatAlreadyHaveCompletionInputs() {
        Booking booking = legacyCompletedBooking();
        booking.setExtraCustomerCharge(BigDecimal.ZERO);
        when(bookingRepository.findByIdForUpdate(9L)).thenReturn(booking);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.recordMissingDetails(9L, request(), "owner"));

        assertEquals(
                "This booking already has completion details and cannot use the missing-details correction.",
                error.getMessage());
        verify(correctionRepository, never()).record(
                eq(9L), any(), any(), any(), any(), any());
    }

    @Test
    void requiresReasonAndRejectsNegativeAmounts() {
        CompletionCorrectionRequest missingReason = request();
        missingReason.setReason(" ");
        assertEquals("A correction reason is required.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.recordMissingDetails(9L, missingReason, "owner")).getMessage());

        when(bookingRepository.findByIdForUpdate(9L)).thenReturn(legacyCompletedBooking());
        CompletionCorrectionRequest negative = request();
        negative.setToll("-1");
        assertEquals("Toll cannot be negative.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.recordMissingDetails(9L, negative, "owner")).getMessage());
        verify(bookingRepository, never()).completeLegacyRecord(
                eq(9L), any(), any(), any(), any(), any(), any(), any(), any(int.class));
    }

    @Test
    void rejectsCorrectionsThatWouldConflictWithExistingPayments() {
        when(bookingRepository.findByIdForUpdate(9L)).thenReturn(legacyCompletedBooking());
        org.mockito.Mockito.doThrow(new IllegalArgumentException("Payment would exceed the amount due."))
                .when(paymentService).validateCompletedPayoutChange(
                        eq(9L), any(BigDecimal.class), any(BigDecimal.class));

        assertEquals("Payment would exceed the amount due.",
                assertThrows(IllegalArgumentException.class,
                        () -> service.recordMissingDetails(9L, request(), "owner")).getMessage());
        verify(bookingRepository, never()).completeLegacyRecord(
                eq(9L), any(), any(), any(), any(), any(), any(), any(), any(int.class));
    }

    @Test
    void returnsAppendOnlyCorrectionHistory() {
        when(bookingRepository.findById(9L)).thenReturn(legacyCompletedBooking());
        when(correctionRepository.findByBookingId(9L)).thenReturn(List.of());

        assertEquals(List.of(), service.history(9L));
    }

    private Booking legacyCompletedBooking() {
        Booking booking = new Booking();
        booking.setId(9L);
        booking.setStatus("COMPLETED");
        booking.setTripType("LOCAL");
        booking.setPickupTime(LocalDateTime.now().minusHours(3));
        booking.setAgreedFare(new BigDecimal("1000.00"));
        booking.setDriverPayout(new BigDecimal("600.00"));
        return booking;
    }

    private CompletionCorrectionRequest request() {
        CompletionCorrectionRequest request = new CompletionCorrectionRequest();
        request.setActualEndTime(LocalDateTime.now().minusMinutes(1).withNano(0).toString());
        request.setExtraCustomerCharge("200.00");
        request.setExtraDriverPay("50.00");
        request.setToll("60.00");
        request.setParking("40.00");
        request.setOutstationBataDays("0");
        request.setReason("Backfilled missing completion data");
        return request;
    }
}
