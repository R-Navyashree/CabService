package com.lnt.ridedesk.admin;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/reports")
public class AdminReportController {

    private final MonthlyReportService reportService;
    private final MonthlyCsvService csvService;

    public AdminReportController(MonthlyReportService reportService,
                                 MonthlyCsvService csvService) {
        this.reportService = reportService;
        this.csvService = csvService;
    }

    @GetMapping("/monthly")
    public ResponseEntity<?> monthly(@RequestParam String month) {
        try {
            return ResponseEntity.ok(reportService.generate(month));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/monthly.csv")
    public ResponseEntity<?> monthlyCsv(@RequestParam String month) {
        try {
            byte[] csv = csvService.export(month);
            return ResponseEntity.ok()
                    .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"ridedesk-" + month + ".csv\"")
                    .body(csv);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("error", e.getMessage()));
        }
    }
}
