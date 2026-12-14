package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AssignmentServiceTest {

    @Test
    void assignsTypedDetailsAndSavesTheCompleteDriverVehiclePair() {
        AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
        SavedDriverService savedDriverService = mock(SavedDriverService.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        Booking booking = assignableBooking();
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(booking);
        SavedDriver details = new SavedDriver("Test Driver", "9876543210", "TEST-123", "Test Model");
        when(savedDriverService.resolveManualDetails(
                "Test Driver", "9876543210", "TEST-123", "Test Model")).thenReturn(details);
        when(bookingRepo.updateAssignment(
                1L, "Test Driver", "9876543210", "TEST-123", "Test Model",
                null, null, null)).thenReturn(1);

        AssignRequest request = new AssignRequest();
        request.setDriverName("Test Driver");
        request.setDriverPhone("9876543210");
        request.setVehicleNumber("TEST-123");
        request.setVehicleModel("Test Model");
        request.setSaveDriver(true);

        new AssignmentService(bookingRepo, savedDriverService, null, historyRepository)
                .assign(1L, request, "owner");

        verify(bookingRepo).updateAssignment(1L, "Test Driver", "9876543210",
                "TEST-123", "Test Model", null, null, null);
        verify(savedDriverService).saveIfRequested(details);
        verify(historyRepository).record(1L, "POSTED", "ASSIGNED", "owner", null);
    }

    @Test
    void usesCanonicalVehicleDetailsForASelectedSavedDriver() {
        AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
        SavedDriverService savedDriverService = mock(SavedDriverService.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(assignableBooking());
        SavedDriver saved = new SavedDriver("Saved Driver", "9876543210", "SAVED-123", "Saved Model");
        when(savedDriverService.findForAssignment("9876543210")).thenReturn(saved);
        when(bookingRepo.updateAssignment(
                1L, "Saved Driver", "9876543210", "SAVED-123", "Saved Model",
                null, null, null)).thenReturn(1);

        AssignRequest request = new AssignRequest();
        request.setSavedDriverPhone("9876543210");
        request.setDriverName("Tampered Name");
        request.setDriverPhone("9999999999");
        request.setVehicleNumber("OTHER-999");
        request.setVehicleModel("Other Model");

        new AssignmentService(bookingRepo, savedDriverService, null, historyRepository)
                .assign(1L, request, "owner");

        verify(bookingRepo).updateAssignment(1L, "Saved Driver", "9876543210",
                "SAVED-123", "Saved Model", null, null, null);
        verify(savedDriverService).findForAssignment("9876543210");
        verify(savedDriverService, never()).resolveManualDetails(
                "Tampered Name", "9999999999", "OTHER-999", "Other Model");
        verify(savedDriverService, never()).saveIfRequested(saved);
    }

    @Test
    void rejectsInvalidManualDriverDetailsBeforeLookingUpTheBooking() {
        AdminBookingRepository bookingRepo = mock(AdminBookingRepository.class);
        SavedDriverService savedDriverService = mock(SavedDriverService.class);
        BookingStatusHistoryRepository historyRepository =
                mock(BookingStatusHistoryRepository.class);
        AssignRequest request = new AssignRequest();
        request.setDriverName("Test Driver");
        request.setDriverPhone("not-a-phone");
        request.setVehicleNumber("TEST-123");
        request.setVehicleModel("Test Model");
        when(savedDriverService.resolveManualDetails(
                "Test Driver", "not-a-phone", "TEST-123", "Test Model"))
                .thenThrow(new IllegalArgumentException("Driver phone must be 10 digits."));

        assertThrows(IllegalArgumentException.class,
                () -> new AssignmentService(bookingRepo, savedDriverService, null, historyRepository)
                        .assign(1L, request, "owner"));

        verify(bookingRepo, never()).findByIdForUpdate(1L);
    }

    private Booking assignableBooking() {
        Booking booking = new Booking();
        booking.setStatus("POSTED");
        booking.setCarType("SEDAN");
        return booking;
    }
}
