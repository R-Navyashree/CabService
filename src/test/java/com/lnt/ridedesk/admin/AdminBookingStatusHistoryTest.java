package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBookingStatusHistoryTest {

    @Test
    void recordsStatusChangeAndOwnerInSameStatusAction() {
        AdminBookingRepository bookings = mock(AdminBookingRepository.class);
        BookingStatusHistoryRepository history = mock(BookingStatusHistoryRepository.class);
        Booking booking = new Booking();
        booking.setStatus("ACCEPTED");
        when(bookings.findByIdForUpdate(4L)).thenReturn(booking);
        AdminBookingController controller = new AdminBookingController(
                bookings, null, null, null, null, null, null, null, null, history);

        var response = controller.changeStatus(4L,
                Map.of("status", "POSTED", "note", "Shared to drivers"), () -> "owner");

        assertEquals(200, response.getStatusCode().value());
        verify(bookings).updateStatus(4L, "POSTED");
        verify(history).record(4L, "ACCEPTED", "POSTED", "owner", "Shared to drivers");
    }

    @Test
    void rejectsAnOversizedNoteWithoutChangingStatus() {
        AdminBookingRepository bookings = mock(AdminBookingRepository.class);
        BookingStatusHistoryRepository history = mock(BookingStatusHistoryRepository.class);
        Booking booking = new Booking();
        booking.setStatus("ACCEPTED");
        when(bookings.findByIdForUpdate(4L)).thenReturn(booking);
        AdminBookingController controller = new AdminBookingController(
                bookings, null, null, null, null, null, null, null, null, history);

        var response = controller.changeStatus(4L,
                Map.of("status", "POSTED", "note", "x".repeat(256)), () -> "owner");

        assertEquals(400, response.getStatusCode().value());
        org.mockito.Mockito.verify(bookings, org.mockito.Mockito.never())
                .updateStatus(4L, "POSTED");
        org.mockito.Mockito.verifyNoInteractions(history);
    }
}
