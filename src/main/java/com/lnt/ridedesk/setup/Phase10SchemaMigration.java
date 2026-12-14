package com.lnt.ridedesk.setup;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class Phase10SchemaMigration implements ApplicationRunner {

    private static final List<Column> COMPLETION_COLUMNS = List.of(
            new Column("actual_end_time", "DATETIME NULL"),
            new Column("extra_customer_charge", "DECIMAL(10,2) NULL"),
            new Column("extra_driver_pay", "DECIMAL(10,2) NULL"),
            new Column("toll_amount", "DECIMAL(10,2) NULL"),
            new Column("parking_amount", "DECIMAL(10,2) NULL"),
            new Column("outstation_bata_days", "INT NULL")
    );

    private final JdbcTemplate jdbc;

    public Phase10SchemaMigration(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        addMissingColumns();
    }

    private void addMissingColumns() {
        for (Column column : COMPLETION_COLUMNS) {
            Integer count = jdbc.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = DATABASE()
                      AND TABLE_NAME = 'bookings'
                      AND COLUMN_NAME = ?
                    """,
                    Integer.class,
                    column.name()
            );
            if (count != null && count == 0) {
                jdbc.execute("ALTER TABLE bookings ADD COLUMN "
                        + column.name() + " " + column.definition());
            }
        }
    }

    private record Column(String name, String definition) {}
}
