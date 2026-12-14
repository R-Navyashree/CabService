package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookingAlertServiceTest {

    @Test
    void alertsOldPostedBookingsAndNearPickupsAndPrioritizesThem() {
        AppSettingsService settingsService = mock(AppSettingsService.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        when(settingsService.get()).thenReturn(new AppSettings("RideDesk", "", 30));
        BookingAlertService service = new BookingAlertService(settingsService, historyRepository);

        LocalDateTime now = LocalDateTime.now();
        Booking oldPosted = booking("POSTED", now.minusMinutes(31), now.plusHours(5));
        oldPosted.setId(1L);
        Booking nearPickup = booking("POSTED", now.minusMinutes(2), now.plusMinutes(60));
        nearPickup.setId(2L);
        Booking freshPosted = booking("POSTED", now.minusMinutes(2), now.plusHours(5));
        freshPosted.setId(3L);
        Booking legacyPosted = booking("POSTED", now.minusHours(8), now.plusHours(6));
        legacyPosted.setId(4L);
        Booking oldAssigned = booking("ASSIGNED", now.minusHours(1), now.plusMinutes(20));
        List<Booking> bookings = new ArrayList<>(
                List.of(freshPosted, oldAssigned, nearPickup, oldPosted, legacyPosted));
        when(historyRepository.latestTransitionsTo(List.of(3L, 2L, 1L, 4L), "POSTED"))
                .thenReturn(Map.of(1L, now.minusMinutes(31), 2L, now.minusMinutes(2),
                        3L, now.minusMinutes(2)));

        service.prioritize(bookings);

        assertTrue(oldPosted.isUnfilledJobAlert());
        assertEquals("Unassigned beyond threshold", oldPosted.getUnfilledJobAlertReason());
        assertTrue(nearPickup.isUnfilledJobAlert());
        assertEquals("Pickup is within two hours", nearPickup.getUnfilledJobAlertReason());
        assertFalse(freshPosted.isUnfilledJobAlert());
        assertFalse(legacyPosted.isUnfilledJobAlert());
        assertFalse(oldAssigned.isUnfilledJobAlert());
        assertTrue(bookings.indexOf(nearPickup) < bookings.indexOf(freshPosted));
        assertTrue(bookings.indexOf(oldPosted) < bookings.indexOf(freshPosted));
    }

    private Booking booking(String status, LocalDateTime created, LocalDateTime pickup) {
        Booking booking = new Booking();
        booking.setStatus(status);
        booking.setCreatedAt(created);
        booking.setPickupTime(pickup);
        return booking;
    }
}
