package com.lnt.ridedesk.booking;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class BookingService {

    private final BookingRepository repository;

    public BookingService(BookingRepository repository) {
        this.repository = repository;
    }

    // Validates the request, builds a Booking, saves it, and returns the reference.
    // Throws IllegalArgumentException with all error messages if validation fails.
    public String createBooking(BookingRequest req) {

        List<String> errors = BookingValidator.validate(
                req.getCustomerName(), req.getPhone(),
                req.getTripType(),     req.getPickup(),
                req.getDropLocation(), req.getPickupTime(),
                req.getCarType()
        );

        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", errors));
        }

        Booking booking = new Booking();
        booking.setCustomerName(req.getCustomerName().trim());
        booking.setPhone(req.getPhone().trim());
        booking.setTripType(req.getTripType());
        booking.setPickup(req.getPickup().trim());
        booking.setDropLocation(req.getDropLocation().trim());
        booking.setPickupTime(LocalDateTime.parse(req.getPickupTime()));
        booking.setCarType(req.getCarType());
        booking.setSource("WEBSITE");
        booking.setStatus("REQUESTED");
        booking.setReference(repository.generateReference());

        repository.save(booking);

        return booking.getReference();
    }
}
