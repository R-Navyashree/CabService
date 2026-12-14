package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommunityPostBuilderTest {

    @Test
    void includesTripAndPayoutDetailsWithoutCustomerContactInformation() {
        Booking booking = new Booking();
        booking.setCustomerName("Customer Private Name");
        booking.setPhone("9876543210");
        booking.setTripType("AIRPORT_TRANSFER");
        booking.setPickup("Indiranagar");
        booking.setDropLocation("Airport");
        booking.setPickupTime(LocalDateTime.of(2026, 12, 20, 19, 30));
        booking.setCarType("SEDAN");
        booking.setDriverPayout(new BigDecimal("600.00"));
        booking.setOutstationBata(new BigDecimal("75.00"));
        booking.setTollParkingNote("Toll and parking billed separately");

        String post = CommunityPostBuilder.build(booking);

        assertTrue(post.contains("Package: Airport Transfer"));
        assertTrue(post.contains("Pickup area: Indiranagar"));
        assertTrue(post.contains("Drop area: Airport"));
        assertTrue(post.contains("Date and time: 20 Dec 2026, 07:30 PM"));
        assertTrue(post.contains("Car type: Sedan"));
        assertTrue(post.contains("Driver payout: ₹600.00"));
        assertTrue(post.contains("Outstation bata: ₹75.00"));
        assertTrue(post.contains("Toll/parking note: Toll and parking billed separately"));
        assertFalse(post.contains("Customer Private Name"));
        assertFalse(post.contains("9876543210"));
    }
}
