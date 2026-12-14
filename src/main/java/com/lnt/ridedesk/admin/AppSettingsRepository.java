package com.lnt.ridedesk.admin;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AppSettingsRepository {

    private final JdbcTemplate jdbc;

    public AppSettingsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public AppSettings find() {
        return jdbc.queryForObject("""
                SELECT business_name, business_contact, unfilled_alert_minutes
                  FROM app_settings
                 WHERE setting_id = 1
                """,
                (rs, rowNum) -> new AppSettings(
                        rs.getString("business_name"),
                        rs.getString("business_contact"),
                        rs.getInt("unfilled_alert_minutes")));
    }

    public void update(AppSettings settings) {
        jdbc.update("""
                UPDATE app_settings
                   SET business_name = ?, business_contact = ?,
                       unfilled_alert_minutes = ?
                 WHERE setting_id = 1
                """,
                settings.businessName(), settings.businessContact(),
                settings.unfilledAlertMinutes());
    }
}
