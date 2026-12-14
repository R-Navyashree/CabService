package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class TripCompletionPersistenceIntegrationTest {

    @Autowired
    private TripCompletionService completionService;

    @Autowired
    private AdminBookingRepository bookingRepository;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private CompletionCorrectionService correctionService;

    @Autowired
    private CompletionCorrectionRepository correctionRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void testDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", TripCompletionPersistenceIntegrationTest::testDatabaseUrl);
        registry.add("spring.datasource.username", () -> requiredEnvironment("TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> environmentOrEmpty("TEST_DB_PASSWORD"));
        registry.add("app.whatsapp.business-number", () -> "919000000000");
    }

    @Test
    void newlyCompletedBookingReloadsWithBillAndDriverSettlementAmount() {
        String reference = "P10" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
        LocalDateTime pickup = LocalDateTime.now().minusHours(3).withNano(0);
        LocalDateTime actualEnd = LocalDateTime.now().minusMinutes(1).withNano(0);

        jdbc.update("""
                INSERT INTO bookings
                    (reference, customer_name, phone, trip_type, pickup, drop_location,
                     pickup_time, car_type, source, status, agreed_fare, driver_payout,
                     outstation_bata)
                VALUES (?, 'Completion Test', '9000000000', 'OUTSTATION', 'Start', 'End',
                        ?, 'SEDAN', 'CALL', 'ASSIGNED', 1000.00, 600.00, 75.00)
                """, reference, Timestamp.valueOf(pickup));
        long bookingId = jdbc.queryForObject(
                "SELECT id FROM bookings WHERE reference = ?", Long.class, reference);

        try {
            TripCompletionRequest request = new TripCompletionRequest();
            request.setActualEndTime(actualEnd.toString());
            request.setExtraCustomerCharge("200.00");
            request.setExtraDriverPay("50.00");
            request.setToll("60.00");
            request.setParking("40.00");
            request.setOutstationBataDays("2");

            completionService.complete(bookingId, request, "integration-test-owner");

            Booking reloaded = bookingRepository.findById(bookingId);
            assertNotNull(reloaded.getActualEndTime());
            assertEquals("COMPLETED", reloaded.getStatus());
            assertEquals("1450.00", reloaded.getFinalBill().toPlainString());
            assertEquals("900.00", reloaded.getDriverAmountOwed().toPlainString());
            assertEquals("1450.00", paymentService.paymentHistory(bookingId)
                    .amountDue().toPlainString());
        } finally {
            jdbc.update("DELETE FROM booking_status_history WHERE booking_id = ?", bookingId);
            jdbc.update("DELETE FROM driver_settlements WHERE booking_id = ?", bookingId);
            jdbc.update("DELETE FROM bookings WHERE id = ?", bookingId);
        }
    }

    @Test
    void auditedCorrectionMakesLegacyCompletedBookingPayable() {
        String reference = "P10" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase(Locale.ROOT);
        LocalDateTime pickup = LocalDateTime.now().minusHours(3).withNano(0);
        jdbc.update("""
                INSERT INTO bookings
                    (reference, customer_name, phone, trip_type, pickup, drop_location,
                     pickup_time, car_type, source, status, agreed_fare, driver_payout)
                VALUES (?, 'Legacy Completion Test', '9000000000', 'LOCAL', 'Start', 'End',
                        ?, 'SEDAN', 'CALL', 'COMPLETED', 1000.00, 600.00)
                """, reference, Timestamp.valueOf(pickup));
        long bookingId = jdbc.queryForObject(
                "SELECT id FROM bookings WHERE reference = ?", Long.class, reference);

        try {
            CompletionCorrectionRequest request = new CompletionCorrectionRequest();
            request.setActualEndTime(LocalDateTime.now().minusMinutes(1).withNano(0).toString());
            request.setExtraCustomerCharge("200.00");
            request.setExtraDriverPay("50.00");
            request.setToll("60.00");
            request.setParking("40.00");
            request.setOutstationBataDays("0");
            request.setReason("Backfill legacy trip details");

            correctionService.recordMissingDetails(bookingId, request, "integration-test-owner");

            Booking corrected = bookingRepository.findById(bookingId);
            assertNotNull(corrected.getActualEndTime());
            assertEquals("1300.00", corrected.getFinalBill().toPlainString());
            assertEquals("750.00", corrected.getDriverAmountOwed().toPlainString());
            assertEquals("1300.00", paymentService.paymentHistory(bookingId)
                    .amountDue().toPlainString());
            List<CompletionCorrectionEvent> events = correctionRepository.findByBookingId(bookingId);
            assertEquals(1, events.size());
            assertEquals("Backfill legacy trip details", events.get(0).reason());
            assertEquals(new BigDecimal("1000.00"), events.get(0).before().agreedFare());
            assertEquals(new BigDecimal("1300.00"), paymentService.paymentHistory(bookingId)
                    .amountDue());
        } finally {
            jdbc.update("DELETE FROM booking_completion_corrections WHERE booking_id = ?", bookingId);
            jdbc.update("DELETE FROM driver_settlements WHERE booking_id = ?", bookingId);
            jdbc.update("DELETE FROM bookings WHERE id = ?", bookingId);
        }
    }

    private static String testDatabaseUrl() {
        String url = requiredEnvironment("TEST_DB_URL");
        if (!url.toLowerCase(Locale.ROOT).contains("_test")) {
            throw new IllegalStateException("TEST_DB_URL must name a dedicated test database.");
        }
        return url;
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is required for completion persistence tests.");
        }
        return value;
    }

    private static String environmentOrEmpty(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value;
    }
}
