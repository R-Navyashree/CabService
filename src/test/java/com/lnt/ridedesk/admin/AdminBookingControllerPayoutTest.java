package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBookingControllerPayoutTest {

    private final AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
    private final AdminBookingController controller = new AdminBookingController(
            bookingRepo, null, null, null, null, null, null, null, null, null);

    @Test
    void allowsPayoutOnAcceptedAssignedCompletedAndPostedBookings() {
        String[] statuses = {"ACCEPTED", "ASSIGNED", "COMPLETED", "POSTED"};
        PayoutRequest request = new PayoutRequest();
        request.setDriverPayout("600.00");
        request.setOutstationBata("75.00");

        for (int i = 0; i < statuses.length; i++) {
            long id = i + 1;
            Booking booking = bookingWithFare(statuses[i], "1000.00");
            when(bookingRepo.findByIdForUpdate(id)).thenReturn(booking);

            ResponseEntity<Map<String, String>> response = controller.setPayout(id, request);

            assertEquals(200, response.getStatusCode().value());
            assertEquals("400.00", response.getBody().get("commission"));
            assertEquals("600.00", response.getBody().get("driverPayout"));
            verify(bookingRepo).updatePayout(id, new BigDecimal("600.00"),
                    new BigDecimal("75.00"), null);
        }
    }

    @Test
    void rejectsPayoutOnUnconfirmedOrCancelledBookings() {
        String[] statuses = {"REQUESTED", "REJECTED", "CANCELLED"};
        PayoutRequest request = new PayoutRequest();
        request.setDriverPayout("600.00");

        for (int i = 0; i < statuses.length; i++) {
            long id = i + 1;
            when(bookingRepo.findByIdForUpdate(id)).thenReturn(bookingWithFare(statuses[i], "1000.00"));

            ResponseEntity<Map<String, String>> response = controller.setPayout(id, request);

            assertEquals(400, response.getStatusCode().value());
            assertTrue(response.getBody().containsKey("error"));
            verify(bookingRepo, never()).updatePayout(id, new BigDecimal("600.00"), null, null);
        }
    }

    @Test
    void returnsCommissionAsNullWhenAgreedFareIsNotSet() {
        PayoutRequest request = new PayoutRequest();
        request.setDriverPayout("600.00");
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(bookingWithFare("ACCEPTED", null));

        ResponseEntity<Map<String, String>> response = controller.setPayout(1L, request);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().containsKey("commission"));
        assertNull(response.getBody().get("commission"));
    }

    @Test
    void genericStatusEndpointCannotCompleteWithoutCompletionDetails() {
        ResponseEntity<Map<String, String>> response =
                controller.changeStatus(1L, Map.of("status", "COMPLETED"), () -> "owner");

        assertEquals(400, response.getStatusCode().value());
        assertEquals("Use the completion action to complete an assigned booking.",
                response.getBody().get("error"));
        verify(bookingRepo, never()).findById(1L);
    }

    private Booking bookingWithFare(String status, String fare) {
        Booking booking = new Booking();
        booking.setStatus(status);
        booking.setAgreedFare(fare == null ? null : new BigDecimal(fare));
        return booking;
    }
}
