package com.lnt.ridedesk.admin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class CustomerPaymentConcurrencyIntegrationTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void testDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url",
                CustomerPaymentConcurrencyIntegrationTest::testDatabaseUrl);
        registry.add("spring.datasource.username", () -> requiredEnvironment("TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> environmentOrEmpty("TEST_DB_PASSWORD"));
        registry.add("app.whatsapp.business-number", () -> "919000000000");
    }

    @Test
    void concurrentPaymentsCannotExceedTheAgreedFare() throws Exception {
        String reference = "P11" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long bookingId = createBooking(reference);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Callable<Boolean> payment = () -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Concurrent test did not release its start barrier.");
                }
                try {
                    paymentService.recordCustomerPayment(bookingId, request("60.00"));
                    return true;
                } catch (IllegalArgumentException overpayment) {
                    return false;
                }
            };
            Future<Boolean> first = executor.submit(payment);
            Future<Boolean> second = executor.submit(payment);
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            int successfulPayments = (first.get(20, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(20, TimeUnit.SECONDS) ? 1 : 0);

            assertEquals(1, successfulPayments);
            assertEquals(new BigDecimal("60.00"), jdbc.queryForObject(
                    "SELECT SUM(amount) FROM booking_payments WHERE booking_id = ?",
                    BigDecimal.class, bookingId));
        } finally {
            executor.shutdownNow();
            jdbc.update("DELETE FROM booking_payments WHERE booking_id = ?", bookingId);
            jdbc.update("DELETE FROM driver_settlements WHERE booking_id = ?", bookingId);
            jdbc.update("DELETE FROM bookings WHERE id = ?", bookingId);
        }
    }

    private long createBooking(String reference) {
        LocalDateTime pickupTime = LocalDateTime.now().minusHours(2).withNano(0);
        jdbc.update(
                """
                INSERT INTO bookings
                    (reference, customer_name, phone, trip_type, pickup, drop_location,
                     pickup_time, car_type, source, status, agreed_fare)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                reference, "Payment Test", "9000000000", "LOCAL",
                "Test pickup", "Test drop", Timestamp.valueOf(pickupTime),
                "SEDAN", "CALL", "ACCEPTED", new BigDecimal("100.00"));
        return jdbc.queryForObject(
                "SELECT id FROM bookings WHERE reference = ?", Long.class, reference);
    }

    private CustomerPaymentRequest request(String amount) {
        CustomerPaymentRequest request = new CustomerPaymentRequest();
        request.setPaymentType("ADVANCE");
        request.setAmount(amount);
        request.setMethod("CASH");
        request.setPaymentDate(LocalDate.now().toString());
        return request;
    }

    private static String testDatabaseUrl() {
        String url = requiredEnvironment("TEST_DB_URL");
        if (!url.toLowerCase(Locale.ROOT).contains("_test")) {
            throw new IllegalStateException("TEST_DB_URL must target a dedicated database with '_test' in its name.");
        }
        return url;
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set to run the MySQL payment test.");
        }
        return value;
    }

    private static String environmentOrEmpty(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value;
    }
}
