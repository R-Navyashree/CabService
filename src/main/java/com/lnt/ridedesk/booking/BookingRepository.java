package com.lnt.ridedesk.booking;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Repository
public class BookingRepository {

    private final JdbcTemplate jdbc;

    public BookingRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Builds a reference like RD-20261210-0001.
    // Counts existing bookings for today and adds 1 to get the next sequence.
    public String generateReference() {
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        // Count bookings already created today to form the sequence number
        String countSql = "SELECT COUNT(*) FROM bookings WHERE DATE(created_at) = CURDATE()";
        int todayCount = jdbc.queryForObject(countSql, Integer.class);

        return String.format("RD-%s-%04d", today, todayCount + 1);
    }

    // Inserts a new booking row and returns the generated database ID.
    public long save(Booking booking) {
        String sql = """
                INSERT INTO bookings
                    (reference, customer_name, phone, trip_type, pickup, drop_location,
                     pickup_time, car_type, source, status, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NOW())
                """;

        jdbc.update(sql,
                booking.getReference(),
                booking.getCustomerName(),
                booking.getPhone(),
                booking.getTripType(),
                booking.getPickup(),
                booking.getDropLocation(),
                booking.getPickupTime(),
                booking.getCarType(),
                booking.getSource(),
                booking.getStatus()
        );

        // Retrieve the ID of the row we just inserted
        Long id = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return id;
    }
}
