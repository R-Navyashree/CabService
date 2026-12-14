package com.lnt.ridedesk.setup;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Phase9SchemaMigrationTest {

    @Test
    void addsOnlyAdditiveColumnsAndUniqueIndexesWhenMissing() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(0);
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(0);

        new Phase9SchemaMigration(jdbc).run(null);

        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN assigned_driver_name VARCHAR(100) NULL");
        verify(jdbc).execute("ALTER TABLE saved_drivers ADD COLUMN vehicle_number VARCHAR(20) NULL");
        verify(jdbc).execute("ALTER TABLE saved_drivers ADD COLUMN vehicle_model VARCHAR(100) NULL");
        verify(jdbc).execute("ALTER TABLE saved_drivers ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE");
        verify(jdbc).execute("ALTER TABLE saved_drivers ADD UNIQUE KEY uq_saved_drivers_phone (phone)");
        verify(jdbc).execute("ALTER TABLE saved_drivers ADD UNIQUE KEY "
                + "uq_saved_drivers_vehicle_number (vehicle_number)");
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains(
                "SELECT phone, name, NULL, NULL, active"));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains(
                "ON DUPLICATE KEY UPDATE active = VALUES(active)"));
        verify(jdbc, never()).execute(org.mockito.ArgumentMatchers.contains("ALTER TABLE drivers"));
        verify(jdbc, never()).execute(org.mockito.ArgumentMatchers.contains("ALTER TABLE vehicles"));
    }

    @Test
    void doesNotAlterLegacyTablesOrReadLegacyVehicleMappings() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    Object[] parameters = invocation.getArguments();
                    if (parameters.length > 2) {
                        String table = String.valueOf(parameters[2]);
                        if ("drivers".equals(table) || "vehicles".equals(table))
                            throw new AssertionError("Legacy tables must not be queried by this migration.");
                    }
                    return 1;
                });
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(0);

        new Phase9SchemaMigration(jdbc).run(null);

        verify(jdbc, never()).execute(org.mockito.ArgumentMatchers.contains("ALTER TABLE drivers"));
        verify(jdbc, never()).execute(org.mockito.ArgumentMatchers.contains("ALTER TABLE vehicles"));
        verify(jdbc).update(org.mockito.ArgumentMatchers.contains("FROM drivers"));
        verify(jdbc, never()).update(org.mockito.ArgumentMatchers.contains("FROM vehicles"));
    }

    @Test
    void refusesToCreateUniqueVehicleIndexWhenSavedRowsAlreadyConflict() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    String sql = invocation.getArgument(0);
                    if (sql.contains("information_schema.COLUMNS")) return 1;
                    Object[] parameters = invocation.getArguments();
                    String column = String.valueOf(parameters[3]);
                    return "phone".equals(column) ? 1 : 0;
                });
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> new Phase9SchemaMigration(jdbc).run(null));

        verify(jdbc, never()).execute(org.mockito.ArgumentMatchers.contains("ADD UNIQUE KEY"));
    }
}
