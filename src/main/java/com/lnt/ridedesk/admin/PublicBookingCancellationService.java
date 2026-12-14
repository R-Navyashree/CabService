package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.StatusTransition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicBookingCancellationService {

    private final PublicStatusRepository statusRepository;
    private final BookingStatusHistoryRepository historyRepository;

    public PublicBookingCancellationService(PublicStatusRepository statusRepository,
                                            BookingStatusHistoryRepository historyRepository) {
        this.statusRepository = statusRepository;
        this.historyRepository = historyRepository;
    }

    @Transactional
    public CancellationResult cancel(String reference, String phone, String rawReason) {
        if (reference == null || reference.isBlank() || reference.trim().length() > 20
                || phone == null || phone.isBlank() || phone.trim().length() > 15) {
            return CancellationResult.NOT_FOUND;
        }
        if (rawReason == null || rawReason.isBlank()) {
            throw new IllegalArgumentException("Please provide a reason for cancellation.");
        }

        String reason = rawReason.trim();
        if (reason.length() > 255) {
            throw new IllegalArgumentException("Cancellation reason must be 255 characters or fewer.");
        }

        PublicStatusRepository.CancellableBooking booking =
                statusRepository.findForCancellation(reference.trim(), phone.trim());
        if (booking == null) {
            return CancellationResult.NOT_FOUND;
        }
        if (!StatusTransition.canCustomerCancel(booking.status())
                || !statusRepository.markCancelled(booking.id(), booking.status())) {
            return CancellationResult.NOT_CANCELLABLE;
        }

        historyRepository.record(
                booking.id(), booking.status(), "CANCELLED", "CUSTOMER", reason);
        return CancellationResult.CANCELLED;
    }

    public enum CancellationResult {
        CANCELLED,
        NOT_FOUND,
        NOT_CANCELLABLE
    }
}
