package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class AdminDriverRepository {

    private final JdbcTemplate jdbc;

    public AdminDriverRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Driver> findAll() {
        return jdbc.query(
            "SELECT id, name, phone, licence_expiry, active FROM drivers ORDER BY name",
            new DriverRowMapper()
        );
    }

    public Driver findById(long id) {
        List<Driver> results = jdbc.query(
            "SELECT id, name, phone, licence_expiry, active FROM drivers WHERE id = ?",
            new DriverRowMapper(), id
        );
        return results.isEmpty() ? null : results.get(0);
    }

    // Locks the driver row for the duration of the calling transaction.
    // Used by AssignmentService to prevent two simultaneous assignments of the same driver.
    public Driver findByIdForUpdate(long id) {
        List<Driver> results = jdbc.query(
            "SELECT id, name, phone, licence_expiry, active FROM drivers WHERE id = ? FOR UPDATE",
            new DriverRowMapper(), id
        );
        return results.isEmpty() ? null : results.get(0);
    }

    public void insert(Driver d) {
        jdbc.update(
            "INSERT INTO drivers (name, phone, licence_expiry, active) VALUES (?, ?, ?, ?)",
            d.getName(), d.getPhone(), d.getLicenceExpiry(), d.isActive()
        );
    }

    // Updates all editable fields for an existing driver row.
    public void update(Driver d) {
        jdbc.update(
            "UPDATE drivers SET name = ?, phone = ?, licence_expiry = ?, active = ? WHERE id = ?",
            d.getName(), d.getPhone(), d.getLicenceExpiry(), d.isActive(), d.getId()
        );
    }

    private static class DriverRowMapper implements RowMapper<Driver> {
        @Override
        public Driver mapRow(ResultSet rs, int rowNum) throws SQLException {
            Driver d = new Driver();
            d.setId(rs.getLong("id"));
            d.setName(rs.getString("name"));
            d.setPhone(rs.getString("phone"));
            var expiry = rs.getDate("licence_expiry");
            if (expiry != null) d.setLicenceExpiry(expiry.toLocalDate());
            d.setActive(rs.getBoolean("active"));
            return d;
        }
    }
}
