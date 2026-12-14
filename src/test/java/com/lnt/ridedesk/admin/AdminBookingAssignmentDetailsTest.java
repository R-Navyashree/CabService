package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.sql.ResultSet;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminBookingAssignmentDetailsTest {

    @Test
    void legacyAssignmentsFallBackToExistingDriverAndVehicleRows() throws Exception {
        ResultSet row = mock(ResultSet.class);
        when(row.getString("legacy_driver_name")).thenReturn("Legacy Driver");
        when(row.getString("legacy_driver_phone")).thenReturn("9876543210");
        when(row.getString("legacy_vehicle_number")).thenReturn("OLD-123");
        when(row.getString("legacy_vehicle_model")).thenReturn("Legacy Model");

        Booking booking = new AdminBookingRepository.BookingRowMapper().mapRow(row, 0);

        assertEquals("Legacy Driver", booking.getDriverName());
        assertEquals("9876543210", booking.getDriverPhone());
        assertEquals("OLD-123", booking.getVehicleNumber());
        assertEquals("Legacy Model", booking.getVehicleModel());
    }

    @Test
    void driverWhatsAppMessageWithCustomerDetailsIsBlockedUntilAssignment() {
        AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
        AdminBookingController controller = new AdminBookingController(
                bookingRepo, null, null, null, null, null, null, null, null, null);
        Booking booking = bookingWithDetails("ACCEPTED");
        when(bookingRepo.findById(1L)).thenReturn(booking);

        var response = controller.whatsappMessages(1L);

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().containsKey("error"));
    }

    @Test
    void driverWhatsAppMessageIncludesCustomerDetailsAfterAssignment() {
        AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
        AdminBookingController controller = new AdminBookingController(
                bookingRepo, null, null, null, null, null, null, null, null, null);
        Booking booking = bookingWithDetails("ASSIGNED");
        when(bookingRepo.findById(1L)).thenReturn(booking);

        var response = controller.whatsappMessages(1L);

        assertEquals(200, response.getStatusCode().value());
        Map<String, String> body = response.getBody();
        assertTrue(body.get("toDriver").contains("Customer: Test Customer"));
        assertTrue(body.get("toDriver").contains("Phone: 9123456789"));
    }

    private Booking bookingWithDetails(String status) {
        Booking booking = new Booking();
        booking.setStatus(status);
        booking.setReference("RD-TEST");
        booking.setCustomerName("Test Customer");
        booking.setPhone("9123456789");
        booking.setPickup("Pickup area");
        booking.setDropLocation("Drop area");
        booking.setDriverName("Assigned Driver");
        booking.setDriverPhone("9876543210");
        booking.setVehicleNumber("TEST-123");
        booking.setVehicleModel("Test Model");
        return booking;
    }
}
