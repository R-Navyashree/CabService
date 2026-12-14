package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class SavedDriverRepository {

    private final JdbcTemplate jdbc;

    public SavedDriverRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<SavedDriver> findAll() {
        return jdbc.query(
                """
                SELECT name, phone, vehicle_number, vehicle_model, active
                FROM saved_drivers
                ORDER BY name
                """,
                (rs, rowNum) -> map(rs.getString("name"), rs.getString("phone"),
                        rs.getString("vehicle_number"), rs.getString("vehicle_model"),
                        rs.getBoolean("active"))
        );
    }

    public Optional<SavedDriver> findByPhone(String phone) {
        return findOne(
                """
                SELECT name, phone, vehicle_number, vehicle_model, active
                FROM saved_drivers
                WHERE phone = ?
                """,
                phone
        );
    }

    public Optional<SavedDriver> findByPhoneForUpdate(String phone) {
        return findOne(
                """
                SELECT name, phone, vehicle_number, vehicle_model, active
                FROM saved_drivers
                WHERE phone = ?
                FOR UPDATE
                """,
                phone
        );
    }

    private Optional<SavedDriver> findOne(String sql, String phone) {
        List<SavedDriver> results = jdbc.query(
                sql,
                (rs, rowNum) -> map(rs.getString("name"), rs.getString("phone"),
                        rs.getString("vehicle_number"), rs.getString("vehicle_model"),
                        rs.getBoolean("active")),
                phone
        );
        return results.stream().findFirst();
    }

    public Optional<SavedDriver> findByVehicleNumber(String vehicleNumber) {
        List<SavedDriver> results = jdbc.query(
                """
                SELECT name, phone, vehicle_number, vehicle_model, active
                FROM saved_drivers
                WHERE vehicle_number = ?
                """,
                (rs, rowNum) -> map(rs.getString("name"), rs.getString("phone"),
                        rs.getString("vehicle_number"), rs.getString("vehicle_model"),
                        rs.getBoolean("active")),
                vehicleNumber
        );
        return results.stream().findFirst();
    }

    public void insert(SavedDriver driver) {
        jdbc.update(
                """
                INSERT INTO saved_drivers (phone, name, vehicle_number, vehicle_model, active)
                VALUES (?, ?, ?, ?, ?)
                """,
                driver.phone(), driver.name(), driver.vehicleNumber(), driver.vehicleModel(), driver.active()
        );
    }

    public int update(String currentPhone, SavedDriver driver) {
        return jdbc.update(
                """
                UPDATE saved_drivers
                SET phone = ?, name = ?, vehicle_number = ?, vehicle_model = ?, active = ?
                WHERE phone = ?
                """,
                driver.phone(), driver.name(), driver.vehicleNumber(), driver.vehicleModel(),
                driver.active(), currentPhone
        );
    }

    public int updateVehicle(String phone, String vehicleNumber, String vehicleModel) {
        return jdbc.update(
                """
                UPDATE saved_drivers
                SET vehicle_number = ?, vehicle_model = ?
                WHERE phone = ?
                """,
                vehicleNumber, vehicleModel, phone
        );
    }

    private SavedDriver map(String name, String phone, String vehicleNumber, String vehicleModel, boolean active) {
        return new SavedDriver(name, phone, vehicleNumber, vehicleModel, active);
    }
}
