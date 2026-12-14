package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.TripCompletionCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripCompletionServiceTest {

    private final AdminBookingRepository repository = mock(AdminBookingRepository.class);
    private final DriverSettlementRepository settlementRepository =
            mock(DriverSettlementRepository.class);
    private final BookingStatusHistoryRepository historyRepository =
            mock(BookingStatusHistoryRepository.class);
    private final TripCompletionService service =
            new TripCompletionService(repository, settlementRepository, historyRepository);

    @Test
    void completesAssignedOutstationBookingAndStoresInputsAtomically() {
        Booking booking = assignedBooking("OUTSTATION");
        LocalDateTime endTime = LocalDateTime.now().minusMinutes(1).withNano(0);
        when(repository.findByIdForUpdate(7L)).thenReturn(booking);
        when(repository.complete(7L, new BigDecimal("1000.00"), endTime, new BigDecimal("200.00"),
                new BigDecimal("50.00"), new BigDecimal("60.00"),
                new BigDecimal("40.00"), 2)).thenReturn(1);

        TripCompletionCalculator.Totals totals = service.complete(7L,
                request(endTime, "200.00", "50.00", "60.00", "40.00", "2"), "owner");

        assertEquals(new BigDecimal("150.00"), totals.totalBata());
        assertEquals(new BigDecimal("1450.00"), totals.finalBill());
        assertEquals(new BigDecimal("550.00"), totals.commission());
        assertEquals(new BigDecimal("900.00"), totals.driverAmountOwed());
        verify(repository).complete(7L, new BigDecimal("1000.00"), endTime, new BigDecimal("200.00"),
                new BigDecimal("50.00"), new BigDecimal("60.00"),
                new BigDecimal("40.00"), 2);
        verify(settlementRepository).createPending(7L, new BigDecimal("900.00"));
        verify(historyRepository).record(7L, "ASSIGNED", "COMPLETED", "owner", null);
    }

    @Test
    void acceptsAgreedFareDuringCompletionOnlyWhenItWasNotPreviouslySaved() {
        Booking booking = assignedBooking("LOCAL");
        booking.setAgreedFare(null);
        LocalDateTime endTime = LocalDateTime.now().minusMinutes(1).withNano(0);
        when(repository.findByIdForUpdate(7L)).thenReturn(booking);
        when(repository.complete(7L, new BigDecimal("1200.00"), endTime,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, 0)).thenReturn(1);

        TripCompletionRequest request = request(endTime, "0", "0", "0", "0", "0");
        request.setAgreedFare("1200.00");
        TripCompletionCalculator.Totals totals = service.complete(7L, request, "owner");

        assertEquals(new BigDecimal("1200.00"), totals.finalBill());
        assertEquals(new BigDecimal("600.00"), totals.commission());
        verify(repository).complete(7L, new BigDecimal("1200.00"), endTime,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, 0);
    }

    @Test
    void rejectsChangingAnAgreedFareAlreadySavedOnTheBooking() {
        when(repository.findByIdForUpdate(7L)).thenReturn(assignedBooking("LOCAL"));
        TripCompletionRequest request = request(LocalDateTime.now().minusMinutes(1),
                "0", "0", "0", "0", "0");
        request.setAgreedFare("1200.00");

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request, "owner"));

        assertEquals("Agreed fare is already set and cannot be changed during completion.",
                error.getMessage());
        verify(repository, never()).complete(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void rejectsCompletionWhenBookingIsNotAssigned() {
        Booking booking = assignedBooking("LOCAL");
        booking.setStatus("POSTED");
        when(repository.findByIdForUpdate(7L)).thenReturn(booking);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request(LocalDateTime.now().minusMinutes(1),
                        "0", "0", "0", "0", "0"), "owner"));

        assertEquals("Only ASSIGNED bookings can be completed.", error.getMessage());
        verify(repository, never()).complete(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void rejectsNegativeAmounts() {
        Booking booking = assignedBooking("LOCAL");
        when(repository.findByIdForUpdate(7L)).thenReturn(booking);

        TripCompletionRequest request = request(LocalDateTime.now().minusMinutes(1),
                "-0.01", "0", "0", "0", "0");
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request, "owner"));

        assertEquals("Extra customer charge cannot be negative.", error.getMessage());
        verify(repository, never()).complete(
                org.mockito.ArgumentMatchers.eq(7L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void rejectsEndTimeBeforePickup() {
        Booking booking = assignedBooking("LOCAL");
        booking.setPickupTime(LocalDateTime.now().minusHours(1));
        when(repository.findByIdForUpdate(7L)).thenReturn(booking);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request(LocalDateTime.now().minusHours(2),
                        "0", "0", "0", "0", "0"), "owner"));

        assertEquals("Actual end time must be after the pickup time.", error.getMessage());
    }

    @Test
    void rejectsFutureEndTime() {
        when(repository.findByIdForUpdate(7L)).thenReturn(assignedBooking("LOCAL"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request(LocalDateTime.now().plusMinutes(5),
                        "0", "0", "0", "0", "0"), "owner"));

        assertEquals("Actual end time cannot be in the future.", error.getMessage());
    }

    @Test
    void rejectsBataDaysForNonOutstationTrips() {
        when(repository.findByIdForUpdate(7L)).thenReturn(assignedBooking("LOCAL"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request(LocalDateTime.now().minusMinutes(1),
                        "0", "0", "0", "0", "1"), "owner"));

        assertEquals("Bata days can only be entered for outstation trips.", error.getMessage());
    }

    @Test
    void requiresPerDayBataWhenOutstationBataDaysAreEntered() {
        Booking booking = assignedBooking("OUTSTATION");
        booking.setOutstationBata(null);
        when(repository.findByIdForUpdate(7L)).thenReturn(booking);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete(7L, request(LocalDateTime.now().minusMinutes(1),
                        "0", "0", "0", "0", "1"), "owner"));

        assertEquals("Set the per-day outstation bata before entering bata days.",
                error.getMessage());
    }

    private Booking assignedBooking(String tripType) {
        Booking booking = new Booking();
        booking.setStatus("ASSIGNED");
        booking.setTripType(tripType);
        booking.setPickupTime(LocalDateTime.now().minusHours(3));
        booking.setAgreedFare(new BigDecimal("1000.00"));
        booking.setDriverPayout(new BigDecimal("600.00"));
        booking.setOutstationBata(new BigDecimal("75.00"));
        return booking;
    }

    private TripCompletionRequest request(LocalDateTime endTime,
                                          String extraCustomerCharge,
                                          String extraDriverPay,
                                          String toll,
                                          String parking,
                                          String bataDays) {
        TripCompletionRequest request = new TripCompletionRequest();
        request.setActualEndTime(endTime.toString());
        request.setExtraCustomerCharge(extraCustomerCharge);
        request.setExtraDriverPay(extraDriverPay);
        request.setToll(toll);
        request.setParking(parking);
        request.setOutstationBataDays(bataDays);
        return request;
    }
}
