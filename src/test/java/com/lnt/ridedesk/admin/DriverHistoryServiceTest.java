package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DriverHistoryServiceTest {

    private final SavedDriverRepository drivers = mock(SavedDriverRepository.class);
    private final DriverHistoryRepository histories = mock(DriverHistoryRepository.class);
    private final DriverHistoryService service = new DriverHistoryService(drivers, histories);

    @Test
    void savesLimitedOwnerNoteWithDriverSummary() {
        when(drivers.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Driver", "9876543210", "KA01AA0001", "Sedan")));
        DriverHistory expected = new DriverHistory(4, 1, LocalDate.of(2026, 12, 1), "Reliable");
        when(histories.find("9876543210")).thenReturn(expected);

        DriverHistory result = service.saveNote("9876543210", " Reliable ");

        assertEquals(expected, result);
        verify(histories).saveNote("9876543210", "Reliable");
    }

    @Test
    void rejectsNotesLongerThanTheDocumentedLimit() {
        when(drivers.findByPhone("9876543210"))
                .thenReturn(Optional.of(new SavedDriver("Driver", "9876543210", "KA01AA0001", "Sedan")));

        assertThrows(IllegalArgumentException.class,
                () -> service.saveNote("9876543210", "x".repeat(501)));
    }
}
