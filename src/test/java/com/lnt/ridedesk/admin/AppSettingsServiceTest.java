package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AppSettingsServiceTest {

    private final AppSettingsRepository repository = mock(AppSettingsRepository.class);
    private final AppSettingsService service = new AppSettingsService(repository);

    @Test
    void savesBusinessDetailsAndAlertThreshold() {
        AppSettingsRequest request = new AppSettingsRequest();
        request.setBusinessName("  RideDesk  ");
        request.setBusinessContact("  08012345678 ");
        request.setUnfilledAlertMinutes(45);

        AppSettings result = service.update(request);

        assertEquals(new AppSettings("RideDesk", "08012345678", 45), result);
        verify(repository).update(result);
    }

    @Test
    void rejectsInvalidAlertThreshold() {
        AppSettingsRequest request = new AppSettingsRequest();
        request.setBusinessName("RideDesk");
        request.setUnfilledAlertMinutes(10081);

        assertThrows(IllegalArgumentException.class, () -> service.update(request));
    }
}
