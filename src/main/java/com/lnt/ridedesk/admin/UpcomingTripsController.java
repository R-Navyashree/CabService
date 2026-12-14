package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
public class UpcomingTripsController {

    private final AdminBookingRepository bookingRepository;

    public UpcomingTripsController(AdminBookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    @GetMapping("/api/admin/upcoming-trips")
    public List<Booking> upcomingTrips() {
        LocalDateTime now = LocalDateTime.now();
        return bookingRepository.findAssignedTripsBetween(now, now.plusHours(24));
    }
}
