package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class RateRepository {

    private final JdbcTemplate jdbc;

    public RateRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Rate> findAll() {
        return jdbc.query(
            "SELECT id, car_type, trip_type, base_fare, per_km_rate, min_fare " +
            "FROM rates ORDER BY car_type, trip_type",
            new RateRowMapper()
        );
    }

    // Returns the rate for a specific car + trip combination, if one exists.
    public Optional<Rate> findByCarAndTrip(String carType, String tripType) {
        List<Rate> rows = jdbc.query(
            "SELECT id, car_type, trip_type, base_fare, per_km_rate, min_fare " +
            "FROM rates WHERE car_type = ? AND trip_type = ?",
            new RateRowMapper(), carType.toUpperCase(), tripType.toUpperCase()
        );
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    // Create or update — safe to call for both new and existing rates.
    // The UNIQUE KEY on (car_type, trip_type) makes duplicate detection automatic.
    public void upsert(Rate rate) {
        jdbc.update("""
            INSERT INTO rates (car_type, trip_type, base_fare, per_km_rate, min_fare)
            VALUES (?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                base_fare   = VALUES(base_fare),
                per_km_rate = VALUES(per_km_rate),
                min_fare    = VALUES(min_fare)
            """,
            rate.getCarType().toUpperCase(),
            rate.getTripType().toUpperCase(),
            rate.getBaseFare(),
            rate.getPerKmRate(),
            rate.getMinFare()
        );
    }

    private static class RateRowMapper implements RowMapper<Rate> {
        @Override
        public Rate mapRow(ResultSet rs, int rowNum) throws SQLException {
            Rate r = new Rate();
            r.setId(rs.getLong("id"));
            r.setCarType(rs.getString("car_type"));
            r.setTripType(rs.getString("trip_type"));
            r.setBaseFare(rs.getBigDecimal("base_fare"));
            r.setPerKmRate(rs.getBigDecimal("per_km_rate"));
            r.setMinFare(rs.getBigDecimal("min_fare"));
            return r;
        }
    }
}
