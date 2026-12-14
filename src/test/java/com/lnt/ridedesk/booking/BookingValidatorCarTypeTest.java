package com.lnt.ridedesk.booking;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BookingValidatorCarTypeTest {

    @Test
    void acceptsCurrentCarModelsAndLegacyTypes() {
        for (String carType : new String[] {
                "INNOVA_HYCROSS", "INNOVA_CRYSTA", "INNOVA", "ERTIGA",
                "SWIFT_DZIRE", "TT", "TRAVELLER", "SEDAN", "SUV"
        }) {
            assertTrue(BookingValidator.validate(
                    "Customer", "9123456789", "LOCAL", "Start", "End",
                    "2099-12-31T10:00", carType
            ).isEmpty(), carType);
        }
    }

    @Test
    void rejectsRemovedWagonRType() {
        assertTrue(BookingValidator.validate(
                "Customer", "9123456789", "LOCAL", "Start", "End",
                "2099-12-31T10:00", "WAGONR"
        ).contains("Invalid car type."));
    }
}
