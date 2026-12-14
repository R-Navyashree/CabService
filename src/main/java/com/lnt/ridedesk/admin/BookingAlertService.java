package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class BookingAlertService {

    private static final long PICKUP_NEAR_MINUTES = 120;

    private final AppSettingsService settingsService;
    private final BookingStatusHistoryRepository historyRepository;

    public BookingAlertService(AppSettingsService settingsService,
                               BookingStatusHistoryRepository historyRepository) {
        this.settingsService = settingsService;
        this.historyRepository = historyRepository;
    }

    public void prioritize(List<Booking> bookings) {
        int thresholdMinutes = settingsService.get().unfilledAlertMinutes();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime overdueAt = now.minusMinutes(thresholdMinutes);
        LocalDateTime pickupNearLimit = now.plusMinutes(PICKUP_NEAR_MINUTES);
        List<Long> postedIds = bookings.stream()
                .filter(booking -> "POSTED".equals(booking.getStatus()))
                .map(Booking::getId)
                .filter(java.util.Objects::nonNull)
                .toList();
        Map<Long, LocalDateTime> postedAt =
                historyRepository.latestTransitionsTo(postedIds, "POSTED");

        for (Booking booking : bookings) {
            booking.setUnfilledJobAlert(false);
            booking.setUnfilledJobAlertReason(null);
            if (!"POSTED".equals(booking.getStatus())) continue;

            LocalDateTime lastPostedAt = postedAt.get(booking.getId());
            boolean overdue = lastPostedAt != null && !lastPostedAt.isAfter(overdueAt);
            boolean pickupNear = booking.getPickupTime() != null
                    && !booking.getPickupTime().isBefore(now)
                    && !booking.getPickupTime().isAfter(pickupNearLimit);
            if (overdue || pickupNear) {
                booking.setUnfilledJobAlert(true);
                booking.setUnfilledJobAlertReason(overdue && pickupNear
                        ? "Unassigned beyond threshold; pickup is near"
                        : overdue ? "Unassigned beyond threshold" : "Pickup is within two hours");
            }
        }

        bookings.sort(Comparator.comparing(Booking::isUnfilledJobAlert).reversed()
                .thenComparing(Booking::getPickupTime,
                        Comparator.nullsLast(Comparator.naturalOrder())));
    }
}
