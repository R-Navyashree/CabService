package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.util.Map;

class SavedDriverControllerTest {

    @Test
    void createsSavedDriver() {
        SavedDriverService service = mock(SavedDriverService.class);
        SavedDriver driver = new SavedDriver("Driver A", "9123456789", "CAR-123", "Model A", true);
        when(service.create(driver)).thenReturn(driver);

        var response = new SavedDriverController(service).create(driver);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(driver, response.getBody());
    }

    @Test
    void updatesSavedDriverDetailsAndStatus() {
        SavedDriverService service = mock(SavedDriverService.class);
        SavedDriver driver = new SavedDriver("Driver A", "9123456789", "CAR-123", "Model A", false);
        when(service.update("9876543210", driver)).thenReturn(driver);

        var response = new SavedDriverController(service).update("9876543210", driver);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(driver, response.getBody());
    }

    @Test
    void updatesVehicleForSavedDriver() {
        SavedDriverService service = mock(SavedDriverService.class);
        SavedDriver updated = new SavedDriver("Driver A", "9123456789", "NEW-456", "Model A");
        when(service.updateVehicle("9123456789", "NEW-456", "Model A")).thenReturn(updated);

        var response = new SavedDriverController(service).updateVehicle(
                "9123456789", new SavedDriverVehicleRequest("NEW-456", "Model A"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(updated, response.getBody());
    }

    @Test
    void reportsDuplicateVehicleClearly() {
        SavedDriverService service = mock(SavedDriverService.class);
        when(service.updateVehicle("9123456789", "TAKEN-123", "Model"))
                .thenThrow(new IllegalArgumentException("Vehicle number TAKEN-123 is already saved to Driver B."));

        var response = new SavedDriverController(service).updateVehicle(
                "9123456789", new SavedDriverVehicleRequest("TAKEN-123", "Model"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(Map.of("error", "Vehicle number TAKEN-123 is already saved to Driver B."),
                response.getBody());
    }
}
