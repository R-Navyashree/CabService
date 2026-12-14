package com.lnt.ridedesk.setup;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class Phase9SchemaMigration implements ApplicationRunner {

    private static final List<Column> ASSIGNMENT_COLUMNS = List.of(
            new Column("assigned_driver_name", "VARCHAR(100) NULL"),
            new Column("assigned_driver_phone", "VARCHAR(15) NULL"),
            new Column("assigned_vehicle_number", "VARCHAR(20) NULL"),
            new Column("assigned_vehicle_model", "VARCHAR(100) NULL")
    );
    private static final List<Column> SAVED_DRIVER_COLUMNS = List.of(
            new Column("vehicle_number", "VARCHAR(20) NULL"),
            new Column("vehicle_model", "VARCHAR(100) NULL"),
            new Column("active", "BOOLEAN NOT NULL DEFAULT TRUE")
    );

    private final JdbcTemplate jdbc;

    public Phase9SchemaMigration(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        addMissingColumns("bookings", ASSIGNMENT_COLUMNS);
        addMissingColumns("saved_drivers", SAVED_DRIVER_COLUMNS);
        ensureUniqueIndex("saved_drivers", "phone", "uq_saved_drivers_phone");
        ensureUniqueIndex("saved_drivers", "vehicle_number", "uq_saved_drivers_vehicle_number");
        importLegacyDrivers();
    }

    private void importLegacyDrivers() {
        jdbc.update(
                """
                INSERT INTO saved_drivers (phone, name, vehicle_number, vehicle_model, active)
                SELECT phone, name, NULL, NULL, active
                FROM drivers
                ON DUPLICATE KEY UPDATE active = VALUES(active)
                """
        );
    }

    private void addMissingColumns(String table, List<Column> columns) {
        for (Column column : columns) {
            Integer count = jdbc.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_NAME = ?
                      AND COLUMN_NAME = ?
                    """,
                    Integer.class,
                    table,
                    column.name()
            );
            if (count != null && count == 0) {
                jdbc.execute("ALTER TABLE " + table + " ADD COLUMN "
                        + column.name() + " " + column.definition());
            }
        }
    }

    private void ensureUniqueIndex(String table, String column, String indexName) {
        Integer indexCount = jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                  AND NON_UNIQUE = 0
                  AND INDEX_NAME IN (
                      SELECT INDEX_NAME
                      FROM information_schema.STATISTICS
                      WHERE TABLE_SCHEMA = DATABASE()
                        AND TABLE_NAME = ?
                      GROUP BY INDEX_NAME
                      HAVING COUNT(*) = 1
                  )
                """,
                Integer.class,
                table,
                column,
                table
        );
        if (indexCount != null && indexCount > 0) return;

        Integer duplicateGroups = jdbc.queryForObject(
                "SELECT COUNT(*) FROM (SELECT " + column
                        + " FROM " + table + " WHERE " + column
                        + " IS NOT NULL GROUP BY " + column + " HAVING COUNT(*) > 1) duplicates",
                Integer.class
        );
        if (duplicateGroups != null && duplicateGroups > 0) {
            throw new IllegalStateException("Cannot enforce unique saved-driver "
                    + column + ": existing saved_drivers rows contain duplicates. "
                    + "Resolve those saved-driver duplicates and restart; no rows were deleted.");
        }

        jdbc.execute("ALTER TABLE " + table + " ADD UNIQUE KEY " + indexName
                + " (" + column + ")");
    }

    private record Column(String name, String definition) {}
}
