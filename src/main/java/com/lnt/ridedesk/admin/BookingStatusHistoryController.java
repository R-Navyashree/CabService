package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/bookings")
public class BookingStatusHistoryController {

    private final AdminBookingRepository bookingRepository;
    private final BookingStatusHistoryRepository historyRepository;

    public BookingStatusHistoryController(AdminBookingRepository bookingRepository,
                                          BookingStatusHistoryRepository historyRepository) {
        this.bookingRepository = bookingRepository;
        this.historyRepository = historyRepository;
    }

    @GetMapping("/{id}/history")
    public ResponseEntity<?> history(@PathVariable long id) {
        Booking booking = bookingRepository.findById(id);
        if (booking == null) {
            return ResponseEntity.status(404).body("Booking not found.");
        }
        List<BookingStatusEvent> events = historyRepository.findByBookingId(id);
        return ResponseEntity.ok(events);
    }
}
