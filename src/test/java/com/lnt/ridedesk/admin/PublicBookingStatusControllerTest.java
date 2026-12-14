package com.lnt.ridedesk.admin;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicBookingStatusControllerTest {

    @Test
    void usesTheSameErrorForWrongReferenceAndWrongPhone() {
        PublicStatusRepository repository = mock(PublicStatusRepository.class);
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        PublicBookingCancellationService cancellationService =
                mock(PublicBookingCancellationService.class);
        PublicBookingStatusController controller =
                new PublicBookingStatusController(repository, limiter, cancellationService);
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        StatusCheckRequest wrongReference = request("RD-MISSING", "9123456789");
        StatusCheckRequest wrongPhone = request("RD-FOUND", "9000000000");
        ResponseEntity<?> first = controller.check(wrongReference, servletRequest);
        ResponseEntity<?> second = controller.check(wrongPhone, servletRequest);

        assertEquals(404, first.getStatusCode().value());
        assertEquals(first.getBody(), second.getBody());
        assertEquals("Booking could not be found. Check the reference and phone number.",
                ((Map<?, ?>) first.getBody()).get("error"));
    }

    @Test
    void successfulLookupReturnsOnlyStatusAndTripDate() {
        PublicStatusRepository repository = mock(PublicStatusRepository.class);
        InMemoryRateLimiter limiter = new InMemoryRateLimiter();
        PublicBookingCancellationService cancellationService =
                mock(PublicBookingCancellationService.class);
        PublicBookingStatusController controller =
                new PublicBookingStatusController(repository, limiter, cancellationService);
        HttpServletRequest servletRequest = mock(HttpServletRequest.class);
        when(servletRequest.getRemoteAddr()).thenReturn("127.0.0.2");
        when(repository.findByReferenceAndPhone("RD-1", "9123456789"))
                .thenReturn(new PublicBookingStatus("ASSIGNED", LocalDate.of(2026, 12, 20)));

        ResponseEntity<?> response = controller.check(request("RD-1", "9123456789"), servletRequest);

        assertEquals(200, response.getStatusCode().value());
        assertEquals(new PublicBookingStatus("ASSIGNED", LocalDate.of(2026, 12, 20)),
                response.getBody());
    }

    private StatusCheckRequest request(String reference, String phone) {
        StatusCheckRequest request = new StatusCheckRequest();
        request.setReference(reference);
        request.setPhone(phone);
        return request;
    }
}
