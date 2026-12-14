package com.lnt.ridedesk.booking;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingControllerSpamProtectionTest {

    @Test
    void rejectsFilledHoneypotWithoutCreatingBooking() {
        BookingService service = mock(BookingService.class);
        com.lnt.ridedesk.admin.InMemoryRateLimiter limiter =
                new com.lnt.ridedesk.admin.InMemoryRateLimiter();
        BookingController controller = new BookingController(service, limiter);
        HttpServletRequest request = mock(HttpServletRequest.class);
        BookingRequest body = bookingRequest();
        body.setWebsite("bot content");

        ResponseEntity<Map<String, String>> response = controller.createBooking(body, request);

        assertEquals(400, response.getStatusCode().value());
        assertEquals("Booking request rejected.", response.getBody().get("error"));
        verify(service, never()).createBooking(body);
    }

    @Test
    void limitsBookingRequestsByIpAndPhone() {
        BookingService service = mock(BookingService.class);
        com.lnt.ridedesk.admin.InMemoryRateLimiter limiter =
                new com.lnt.ridedesk.admin.InMemoryRateLimiter();
        BookingController controller = new BookingController(service, limiter);
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);
        when(servletRequest.getRemoteAddr()).thenReturn("192.0.2.1");
        when(service.createBooking(org.mockito.ArgumentMatchers.any())).thenReturn("RD-1");
        BookingRequest body = bookingRequest();

        for (int i = 0; i < 5; i++) {
            assertEquals(200, controller.createBooking(body, servletRequest).getStatusCode().value());
        }
        assertEquals(429, controller.createBooking(body, servletRequest).getStatusCode().value());
    }

    @Test
    void limitsTheSamePhoneAcrossDifferentIps() {
        BookingService service = mock(BookingService.class);
        com.lnt.ridedesk.admin.InMemoryRateLimiter limiter =
                new com.lnt.ridedesk.admin.InMemoryRateLimiter();
        BookingController controller = new BookingController(service, limiter);
        when(service.createBooking(org.mockito.ArgumentMatchers.any())).thenReturn("RD-1");
        BookingRequest body = bookingRequest();

        for (int i = 0; i < 5; i++) {
            HttpServletRequest request = mock(HttpServletRequest.class);
            when(request.getRemoteAddr()).thenReturn("192.0.2." + (i + 1));
            assertEquals(200, controller.createBooking(body, request).getStatusCode().value());
        }
        HttpServletRequest nextIp = mock(HttpServletRequest.class);
        when(nextIp.getRemoteAddr()).thenReturn("192.0.2.20");
        assertEquals(429, controller.createBooking(body, nextIp).getStatusCode().value());
    }

    private BookingRequest bookingRequest() {
        BookingRequest request = new BookingRequest();
        request.setCustomerName("Customer");
        request.setPhone("9123456789");
        request.setTripType("LOCAL");
        request.setPickup("Start");
        request.setDropLocation("End");
        request.setPickupTime("2027-01-01T10:00");
        request.setCarType("SEDAN");
        return request;
    }
}
