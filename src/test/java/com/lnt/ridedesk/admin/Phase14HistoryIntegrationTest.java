package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class Phase14HistoryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DriverHistoryRepository driverHistoryRepository;

    @Autowired
    private CustomerPrivacyService customerPrivacyService;

    @DynamicPropertySource
    static void testDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", Phase14HistoryIntegrationTest::testDatabaseUrl);
        registry.add("spring.datasource.username", () -> requiredEnvironment("TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> environmentOrEmpty("TEST_DB_PASSWORD"));
        registry.add("app.whatsapp.business-number", () -> "919000000000");
    }

    @Test
    void summarizesDriverTripsAndCountsOnlyCancellationAfterAssignment() {
        String phone = uniquePhone();
        String vehicle = "H" + UUID.randomUUID().toString().replace("-", "").substring(0, 9);
        String completedRef = reference();
        String cancelledRef = reference();
        String neverAssignedRef = reference();
        try {
            jdbc.update("""
                    INSERT INTO saved_drivers(phone, name, vehicle_number, vehicle_model)
                    VALUES (?, ?, ?, ?)
                    """, phone, "History Driver", vehicle, "Test Model");
            long completedId = insertBooking(completedRef, phone, "COMPLETED", 3);
            long cancelledId = insertBooking(cancelledRef, phone, "CANCELLED", 1);
            insertBooking(neverAssignedRef, phone, "CANCELLED", 5);
            jdbc.update("""
                    INSERT INTO booking_status_history
                        (booking_id, from_status, to_status, owner_username, note)
                    VALUES (?, 'ASSIGNED', 'CANCELLED', 'test-owner', NULL)
                    """, cancelledId);

            DriverHistory history = driverHistoryRepository.find(phone);

            assertEquals(1, history.completedTrips());
            assertEquals(1, history.cancelledAfterAssignment());
            assertEquals(LocalDateTime.now().minusDays(1).toLocalDate(), history.lastTripDate());
        } finally {
            cleanupBooking(completedRef);
            cleanupBooking(cancelledRef);
            cleanupBooking(neverAssignedRef);
            jdbc.update("DELETE FROM saved_driver_notes WHERE phone = ?", phone);
            jdbc.update("DELETE FROM saved_drivers WHERE phone = ?", phone);
        }
    }

    @Test
    void anonymizesAllBookingsForPhoneButKeepsDatesAndFareTotals() {
        String phone = uniquePhone();
        String firstRef = reference();
        String secondRef = reference();
        try {
            long firstId = insertCustomerBooking(firstRef, phone, "1200.00");
            insertCustomerBooking(secondRef, phone, "1800.00");

            assertEquals(2, customerPrivacyService.anonymizeByPhone(phone));
            assertEquals(2, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM bookings WHERE phone = '' AND customer_name = 'Anonymized' "
                            + "AND agreed_fare IS NOT NULL AND pickup_time IS NOT NULL",
                    Integer.class));
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM bookings WHERE id = ? AND agreed_fare = 1200.00",
                    Integer.class, firstId));
        } finally {
            cleanupBooking(firstRef);
            cleanupBooking(secondRef);
        }
    }

    private long insertBooking(String reference, String driverPhone, String status, int daysAgo) {
        LocalDateTime pickup = LocalDateTime.now().minusDays(daysAgo).withNano(0);
        jdbc.update("""
                INSERT INTO bookings
                    (reference, customer_name, phone, trip_type, pickup, drop_location,
                     pickup_time, car_type, source, status, assigned_driver_phone)
                VALUES (?, ?, ?, 'LOCAL', 'Start', 'End', ?, 'SEDAN', 'CALL', ?, ?)
                """,
                reference, "History Customer", "9000000000", Timestamp.valueOf(pickup),
                status, driverPhone);
        return jdbc.queryForObject("SELECT id FROM bookings WHERE reference = ?", Long.class, reference);
    }

    private long insertCustomerBooking(String reference, String phone, String fare) {
        jdbc.update("""
                INSERT INTO bookings
                    (reference, customer_name, phone, trip_type, pickup, drop_location,
                     pickup_time, car_type, source, status, agreed_fare)
                VALUES (?, 'Private Customer', ?, 'LOCAL', 'Start', 'End', ?, 'SEDAN', 'CALL',
                        'COMPLETED', ?)
                """,
                reference, phone, Timestamp.valueOf(LocalDateTime.now().minusDays(4).withNano(0)), fare);
        return jdbc.queryForObject("SELECT id FROM bookings WHERE reference = ?", Long.class, reference);
    }

    private void cleanupBooking(String reference) {
        jdbc.update("""
                DELETE FROM booking_status_history
                 WHERE booking_id = (SELECT id FROM bookings WHERE reference = ?)
                """, reference);
        jdbc.update("DELETE FROM bookings WHERE reference = ?", reference);
    }

    private String reference() {
        return "P14" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    private String uniquePhone() {
        return Long.toString(1_000_000_000L
                + Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 9_000_000_000L));
    }

    private static String testDatabaseUrl() {
        String url = requiredEnvironment("TEST_DB_URL");
        if (!url.toLowerCase(java.util.Locale.ROOT).contains("_test")) {
            throw new IllegalStateException("TEST_DB_URL must name a dedicated test database.");
        }
        return url;
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required for Phase 14 integration tests.");
        }
        return value;
    }

    private static String environmentOrEmpty(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value;
    }
}
