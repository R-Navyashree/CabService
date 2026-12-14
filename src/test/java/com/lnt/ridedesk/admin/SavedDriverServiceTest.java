package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SavedDriverServiceTest {

    private final SavedDriverRepository repository = mock(SavedDriverRepository.class);
    private final SavedDriverService service = new SavedDriverService(repository);

    @Test
    void rejectsPhoneAlreadyPairedWithAnotherVehicle() {
        when(repository.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Saved Driver", "9876543210", "OLD-123", "Sedan")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.resolveManualDetails("Saved Driver", "9876543210", "NEW-456", "Sedan"));

        assertEquals("This driver phone is already saved with vehicle OLD-123. "
                + "Select that saved driver or edit its vehicle first.", error.getMessage());
    }

    @Test
    void rejectsPhoneAlreadySavedToAnotherNamedDriver() {
        when(repository.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Saved Driver", "9876543210", "CAR-123", "SUV")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.resolveManualDetails("Different Driver", "9876543210", "CAR-123", "SUV"));

        assertEquals("Driver phone 9876543210 is already saved to Saved Driver. "
                + "Select that saved driver or use a different phone.", error.getMessage());
    }

    @Test
    void rejectsVehicleAlreadyPairedWithAnotherPhone() {
        when(repository.findByPhone("9123456789")).thenReturn(Optional.empty());
        when(repository.findByVehicleNumber("CAR-123"))
                .thenReturn(Optional.of(new SavedDriver("Existing Driver", "9876543210", "CAR-123", "SUV")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.resolveManualDetails("New Driver", "9123456789", "car-123", "SUV"));

        assertEquals("Vehicle number CAR-123 is already saved to Existing Driver (9876543210).",
                error.getMessage());
    }

    @Test
    void acceptsTheSameSavedDriverAndVehiclePair() {
        SavedDriver saved = new SavedDriver("Saved Driver", "9876543210", "CAR-123", "SUV");
        when(repository.findByPhone("9876543210")).thenReturn(Optional.of(saved));

        SavedDriver resolved = service.resolveManualDetails(
                "Saved Driver", "9876543210", "car-123", "suv");

        assertEquals(saved, resolved);
    }

    @Test
    void selectedLegacySavedDriverMustReceiveVehicleBeforeAssignment() {
        when(repository.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Legacy Driver", "9876543210", null, null)));
        when(repository.findByPhoneForUpdate("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Legacy Driver", "9876543210", null, null)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.findForAssignment("9876543210"));

        assertEquals("This saved driver has no vehicle yet. Edit the saved driver's vehicle before assigning.",
                error.getMessage());
    }

    @Test
    void inactiveSavedDriverCannotBeAssigned() {
        when(repository.findByPhoneForUpdate("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Inactive Driver", "9876543210",
                        "CAR-123", "SUV", false)));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.findForAssignment("9876543210"));

        assertEquals("This driver is inactive and cannot be assigned.", error.getMessage());
    }

    @Test
    void createsDriverWithNormalizedUniqueVehiclePair() {
        when(repository.findByPhone("9876543210")).thenReturn(Optional.empty());
        when(repository.findByVehicleNumber("CAR-123")).thenReturn(Optional.empty());

        SavedDriver created = service.create(
                new SavedDriver("  Driver A ", "9876543210", "car-123", " Model A ", true));

        assertEquals(new SavedDriver("Driver A", "9876543210", "CAR-123", "Model A", true), created);
        verify(repository).insert(created);
    }

    @Test
    void createRejectsPhoneAlreadyUsedByAnotherDriver() {
        when(repository.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Existing Driver", "9876543210",
                        "OLD-123", "Model")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.create(new SavedDriver("New Driver", "9876543210",
                        "NEW-456", "Model", true)));

        assertEquals("Driver phone 9876543210 is already saved.", error.getMessage());
    }

    @Test
    void createRejectsVehicleAlreadyOwnedByAnotherDriver() {
        when(repository.findByPhone("9123456789")).thenReturn(Optional.empty());
        when(repository.findByVehicleNumber("CAR-123"))
                .thenReturn(Optional.of(new SavedDriver("Existing Driver", "9876543210",
                        "CAR-123", "Model")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.create(new SavedDriver("New Driver", "9123456789",
                        "CAR-123", "Model", true)));

        assertEquals("Vehicle number CAR-123 is already saved to Existing Driver (9876543210).",
                error.getMessage());
    }

    @Test
    void updateRejectsPhoneOwnedByAnotherDriver() {
        when(repository.findByPhoneForUpdate("9123456789"))
                .thenReturn(Optional.of(new SavedDriver("Driver A", "9123456789",
                        "A-123", "Model A")));
        when(repository.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Driver B", "9876543210",
                        "B-456", "Model B")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.update("9123456789", new SavedDriver("Driver A", "9876543210",
                        "A-123", "Model A", true)));

        assertEquals("Driver phone 9876543210 is already saved.", error.getMessage());
    }

    @Test
    void updateRejectsVehicleOwnedByAnotherDriver() {
        when(repository.findByPhoneForUpdate("9123456789"))
                .thenReturn(Optional.of(new SavedDriver("Driver A", "9123456789",
                        "A-123", "Model A")));
        when(repository.findByPhone("9123456789"))
                .thenReturn(Optional.of(new SavedDriver("Driver A", "9123456789",
                        "A-123", "Model A")));
        when(repository.findByVehicleNumber("B-456"))
                .thenReturn(Optional.of(new SavedDriver("Driver B", "9876543210",
                        "B-456", "Model B")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.update("9123456789", new SavedDriver("Driver A", "9123456789",
                        "B-456", "Model B", true)));

        assertEquals("Vehicle number B-456 is already saved to Driver B (9876543210).",
                error.getMessage());
    }

    @Test
    void editingVehicleRejectsVehicleOwnedByAnotherSavedDriver() {
        when(repository.findByPhone("9123456789"))
                .thenReturn(Optional.of(new SavedDriver("Driver A", "9123456789", "A-123", "Model A")));
        when(repository.findByVehicleNumber("B-456"))
                .thenReturn(Optional.of(new SavedDriver("Driver B", "9876543210", "B-456", "Model B")));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.updateVehicle("9123456789", "B-456", "Model B"));

        assertEquals("Vehicle number B-456 is already saved to Driver B (9876543210).",
                error.getMessage());
    }

    @Test
    void editingVehicleUpdatesTheSavedPair() {
        when(repository.findByPhone("9123456789"))
                .thenReturn(Optional.of(new SavedDriver("Driver A", "9123456789", null, null)));
        when(repository.findByVehicleNumber("NEW-456")).thenReturn(Optional.empty());
        when(repository.updateVehicle("9123456789", "NEW-456", "Model A")).thenReturn(1);

        SavedDriver updated = service.updateVehicle("9123456789", "new-456", "Model A");

        assertEquals(new SavedDriver("Driver A", "9123456789", "NEW-456", "Model A"), updated);
        verify(repository).updateVehicle("9123456789", "NEW-456", "Model A");
    }

    @Test
    void translatesConcurrentDatabaseUniquenessFailureToClearMessage() {
        SavedDriver typed = new SavedDriver("New Driver", "9123456789", "NEW-456", "Model");
        when(repository.findByPhone("9123456789")).thenReturn(Optional.empty());
        when(repository.findByVehicleNumber("NEW-456")).thenReturn(Optional.empty());
        org.mockito.Mockito.doThrow(new DuplicateKeyException("duplicate"))
                .when(repository).insert(typed);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.saveIfRequested(typed));

        assertEquals("That driver phone or vehicle number is already saved to another driver. "
                + "Refresh the saved-driver list and try again.", error.getMessage());
    }
}
