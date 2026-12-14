package com.lnt.ridedesk.setup;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Phase10SchemaMigrationTest {

    @Test
    void addsOnlyNullableCompletionColumnsWhenMissing() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(0);

        new Phase10SchemaMigration(jdbc).run(null);

        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN actual_end_time DATETIME NULL");
        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN "
                + "extra_customer_charge DECIMAL(10,2) NULL");
        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN extra_driver_pay DECIMAL(10,2) NULL");
        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN toll_amount DECIMAL(10,2) NULL");
        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN parking_amount DECIMAL(10,2) NULL");
        verify(jdbc).execute("ALTER TABLE bookings ADD COLUMN outstation_bata_days INT NULL");
    }
}
