package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class AssignmentConcurrencyIntegrationTest {

    @Autowired
    private AssignmentService assignmentService;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void testDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", AssignmentConcurrencyIntegrationTest::testDatabaseUrl);
        registry.add("spring.datasource.username", () -> requiredEnvironment("TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> environmentOrEmpty("TEST_DB_PASSWORD"));
        registry.add("app.whatsapp.business-number", () -> "919000000000");
    }

    @Test
    void onlyOneConcurrentAssignmentCanWinForABooking() throws Exception {
        String reference = "P9" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        AssignRequest request = assignmentRequest(unusedSavedPhone(), unusedSavedVehicleNumber());
        LocalDateTime pickupTime = LocalDateTime.now().plusDays(2).withNano(0);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            jdbc.update(
                    """
                    INSERT INTO bookings
                        (reference, customer_name, phone, trip_type, pickup, drop_location,
                         pickup_time, car_type, source, status)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    reference, "Concurrent Test", "9000000000", "LOCAL",
                    "Test pickup", "Test drop", Timestamp.valueOf(pickupTime),
                    "SEDAN", "CALL", "ACCEPTED");
            Long bookingId = jdbc.queryForObject(
                    "SELECT id FROM bookings WHERE reference = ?", Long.class, reference);

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            Callable<Boolean> assignment = () -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS))
                    throw new IllegalStateException("Concurrent test did not release its start barrier.");
                try {
                    assignmentService.assign(bookingId, request, "integration-test-owner");
                    return true;
                } catch (IllegalArgumentException alreadyAssigned) {
                    return false;
                }
            };

            Future<Boolean> first = executor.submit(assignment);
            Future<Boolean> second = executor.submit(assignment);
            assertTrue(ready.await(10, TimeUnit.SECONDS), "Both assignment attempts should be ready.");
            start.countDown();

            int successfulAssignments = (first.get(20, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(20, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successfulAssignments);
            assertEquals("ASSIGNED", jdbc.queryForObject(
                    "SELECT status FROM bookings WHERE id = ?", String.class, bookingId));
            assertEquals("Concurrent Driver", jdbc.queryForObject(
                    "SELECT assigned_driver_name FROM bookings WHERE id = ?", String.class, bookingId));
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM booking_status_history WHERE booking_id = ?",
                    Integer.class, bookingId));
        } finally {
            executor.shutdownNow();
            jdbc.update("""
                    DELETE FROM booking_status_history
                     WHERE booking_id = (SELECT id FROM bookings WHERE reference = ?)
                    """, reference);
            jdbc.update("DELETE FROM bookings WHERE reference = ?", reference);
        }
    }

    @Test
    void savedDriverPhoneAndVehicleAreUniqueInTheDatabase() {
        String phone = unusedSavedPhone();
        String duplicatePhone = unusedSavedPhone();
        String vehicleNumber = unusedSavedVehicleNumber();
        String otherVehicleNumber = unusedSavedVehicleNumber();

        try {
            jdbc.update(
                    "INSERT INTO saved_drivers (phone, name, vehicle_number, vehicle_model) VALUES (?, ?, ?, ?)",
                    phone, "Unique Test Driver", vehicleNumber, "Test Model");

            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO saved_drivers (phone, name, vehicle_number, vehicle_model) VALUES (?, ?, ?, ?)",
                    phone, "Duplicate Phone", otherVehicleNumber, "Other Model"));
            assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                    "INSERT INTO saved_drivers (phone, name, vehicle_number, vehicle_model) VALUES (?, ?, ?, ?)",
                    duplicatePhone, "Duplicate Vehicle", vehicleNumber, "Other Model"));
        } finally {
            jdbc.update("DELETE FROM saved_drivers WHERE phone = ?", phone);
        }
    }

    private AssignRequest assignmentRequest(String driverPhone, String vehicleNumber) {
        AssignRequest request = new AssignRequest();
        request.setDriverName("Concurrent Driver");
        request.setDriverPhone(driverPhone);
        request.setVehicleNumber(vehicleNumber);
        request.setVehicleModel("Test Model");
        return request;
    }

    private String unusedSavedPhone() {
        String phone;
        do {
            phone = Long.toString(1_000_000_000L
                    + Math.floorMod(UUID.randomUUID().getMostSignificantBits(), 9_000_000_000L));
        } while (jdbc.queryForObject(
                "SELECT COUNT(*) FROM saved_drivers WHERE phone = ?", Integer.class, phone) > 0);
        return phone;
    }

    private String unusedSavedVehicleNumber() {
        String vehicleNumber;
        do {
            vehicleNumber = "T" + UUID.randomUUID().toString()
                    .replace("-", "").substring(0, 10).toUpperCase(Locale.ROOT);
        } while (jdbc.queryForObject(
                "SELECT COUNT(*) FROM saved_drivers WHERE vehicle_number = ?",
                Integer.class, vehicleNumber) > 0);
        return vehicleNumber;
    }

    private static String testDatabaseUrl() {
        String url = requiredEnvironment("TEST_DB_URL");
        if (!url.toLowerCase(Locale.ROOT).contains("_test"))
            throw new IllegalStateException("TEST_DB_URL must target a dedicated database with '_test' in its name.");
        return url;
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank())
            throw new IllegalStateException(name + " must be set to run the MySQL concurrency test.");
        return value;
    }

    private static String environmentOrEmpty(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value;
    }
}
