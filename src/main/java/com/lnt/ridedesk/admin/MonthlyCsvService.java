package com.lnt.ridedesk.admin;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MonthlyCsvService {

    private static final DateTimeFormatter PICKUP_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MonthlyReportService reportService;

    public MonthlyCsvService(MonthlyReportService reportService) {
        this.reportService = reportService;
    }

    public byte[] export(String month) {
        MonthlyReport report = reportService.generate(month);
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of("Reference", "Pickup date/time", "Status", "Package", "Source",
                "Driver", "Final bill", "Commission", "Balance due"));
        for (MonthlyTripRow trip : report.trips()) {
            rows.add(List.of(
                    safe(trip.reference()),
                    trip.pickupTime() == null ? "" : trip.pickupTime().format(PICKUP_FORMAT),
                    safe(trip.status()),
                    safe(trip.tripType()),
                    safe(trip.source()),
                    safe(trip.driverName()),
                    money(trip.finalBill()),
                    money(trip.commission()),
                    money(trip.balanceDue())));
        }
        return CsvExporter.toUtf8Csv(rows);
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String money(java.math.BigDecimal value) {
        return value == null ? "" : value.toPlainString();
    }
}
