package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicBookingCancellationServiceTest {

    @Test
    void cancelsAssignedBookingAndRecordsReasonInHistory() {
        PublicStatusRepository statusRepository = mock(PublicStatusRepository.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        when(statusRepository.findForCancellation("RD-1", "9123456789"))
                .thenReturn(new PublicStatusRepository.CancellableBooking(7L, "ASSIGNED"));
        when(statusRepository.markCancelled(7L, "ASSIGNED")).thenReturn(true);
        PublicBookingCancellationService service =
                new PublicBookingCancellationService(statusRepository, historyRepository);

        var result = service.cancel("RD-1", "9123456789", "Plans changed");

        assertEquals(PublicBookingCancellationService.CancellationResult.CANCELLED, result);
        verify(historyRepository).record(7L, "ASSIGNED", "CANCELLED", "CUSTOMER", "Plans changed");
    }

    @Test
    void doesNotCancelCompletedBooking() {
        PublicStatusRepository statusRepository = mock(PublicStatusRepository.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        when(statusRepository.findForCancellation("RD-1", "9123456789"))
                .thenReturn(new PublicStatusRepository.CancellableBooking(7L, "COMPLETED"));
        PublicBookingCancellationService service =
                new PublicBookingCancellationService(statusRepository, historyRepository);

        var result = service.cancel("RD-1", "9123456789", "Plans changed");

        assertEquals(PublicBookingCancellationService.CancellationResult.NOT_CANCELLABLE, result);
        verify(statusRepository, never()).markCancelled(7L, "COMPLETED");
        verify(historyRepository, never()).record(
                7L, "COMPLETED", "CANCELLED", "CUSTOMER", "Plans changed");
    }

    @Test
    void requiresAReasonAndLimitsItsLength() {
        PublicBookingCancellationService service = new PublicBookingCancellationService(
                mock(PublicStatusRepository.class), mock(BookingStatusHistoryRepository.class));

        assertThrows(IllegalArgumentException.class,
                () -> service.cancel("RD-1", "9123456789", " "));
        assertThrows(IllegalArgumentException.class,
                () -> service.cancel("RD-1", "9123456789", "x".repeat(256)));
    }

    @Test
    void returnsNotFoundForAnUnmatchedReferenceAndPhone() {
        PublicStatusRepository statusRepository = mock(PublicStatusRepository.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        PublicBookingCancellationService service =
                new PublicBookingCancellationService(statusRepository, historyRepository);

        var result = service.cancel("RD-MISSING", "9123456789", "Plans changed");

        assertEquals(PublicBookingCancellationService.CancellationResult.NOT_FOUND, result);
        verify(historyRepository, never()).record(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }
}
