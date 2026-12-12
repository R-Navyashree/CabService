package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class AdminVehicleRepository {

    private final JdbcTemplate jdbc;

    public AdminVehicleRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Vehicle> findAll() {
        return jdbc.query(
            "SELECT id, number, model, car_type, insurance_expiry, active FROM vehicles ORDER BY number",
            new VehicleRowMapper()
        );
    }

    public Vehicle findById(long id) {
        List<Vehicle> results = jdbc.query(
            "SELECT id, number, model, car_type, insurance_expiry, active FROM vehicles WHERE id = ?",
            new VehicleRowMapper(), id
        );
        return results.isEmpty() ? null : results.get(0);
    }

    // Locks the vehicle row for the duration of the calling transaction.
    // Used by AssignmentService to prevent two simultaneous assignments of the same vehicle.
    public Vehicle findByIdForUpdate(long id) {
        List<Vehicle> results = jdbc.query(
            "SELECT id, number, model, car_type, insurance_expiry, active FROM vehicles WHERE id = ? FOR UPDATE",
            new VehicleRowMapper(), id
        );
        return results.isEmpty() ? null : results.get(0);
    }

    public void insert(Vehicle v) {
        jdbc.update(
            "INSERT INTO vehicles (number, model, car_type, insurance_expiry, active) VALUES (?, ?, ?, ?, ?)",
            v.getNumber(), v.getModel(), v.getCarType(), v.getInsuranceExpiry(), v.isActive()
        );
    }

    public void update(Vehicle v) {
        jdbc.update(
            "UPDATE vehicles SET number = ?, model = ?, car_type = ?, insurance_expiry = ?, active = ? WHERE id = ?",
            v.getNumber(), v.getModel(), v.getCarType(), v.getInsuranceExpiry(), v.isActive(), v.getId()
        );
    }

    private static class VehicleRowMapper implements RowMapper<Vehicle> {
        @Override
        public Vehicle mapRow(ResultSet rs, int rowNum) throws SQLException {
            Vehicle v = new Vehicle();
            v.setId(rs.getLong("id"));
            v.setNumber(rs.getString("number"));
            v.setModel(rs.getString("model"));
            v.setCarType(rs.getString("car_type"));
            var expiry = rs.getDate("insurance_expiry");
            if (expiry != null) v.setInsuranceExpiry(expiry.toLocalDate());
            v.setActive(rs.getBoolean("active"));
            return v;
        }
    }
}
