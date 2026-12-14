package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MonthlyReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final AdminBookingRepository bookingRepository;
    private final PaymentService paymentService;

    public MonthlyReportService(AdminBookingRepository bookingRepository,
                                PaymentService paymentService) {
        this.bookingRepository = bookingRepository;
        this.paymentService = paymentService;
    }

    public MonthlyReport generate(String monthValue) {
        YearMonth month;
        try {
            month = YearMonth.parse(monthValue);
        } catch (DateTimeParseException | NullPointerException e) {
            throw new IllegalArgumentException("Month must use YYYY-MM format.");
        }

        List<Booking> bookings = bookingRepository.findForPickupMonth(month);
        paymentService.addFinancialSummaries(bookings);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        Map<String, Long> byPackage = new LinkedHashMap<>();
        Map<String, Long> bySource = new LinkedHashMap<>();
        Map<String, Long> byDriver = new LinkedHashMap<>();
        List<MonthlyTripRow> rows = new ArrayList<>();
        BigDecimal revenue = ZERO;
        BigDecimal commission = ZERO;
        BigDecimal passThrough = ZERO;
        BigDecimal outstanding = ZERO;
        long completed = 0;
        long cancellations = 0;

        for (Booking booking : bookings) {
            increment(byStatus, booking.getStatus());
            increment(byPackage, booking.getTripType());
            increment(bySource, booking.getSource());
            if (booking.getDriverName() != null && !booking.getDriverName().isBlank()) {
                increment(byDriver, booking.getDriverName());
            }

            if ("COMPLETED".equals(booking.getStatus())) {
                completed++;
                revenue = revenue.add(orZero(booking.getFinalBill()));
                commission = commission.add(orZero(booking.getCommission()));
                passThrough = passThrough
                        .add(orZero(booking.getTollAmount()))
                        .add(orZero(booking.getParkingAmount()))
                        .add(orZero(booking.getTotalBata()));
            }
            if ("CANCELLED".equals(booking.getStatus())) cancellations++;
            if (booking.getBalanceDue() != null && booking.getBalanceDue().compareTo(ZERO) > 0) {
                outstanding = outstanding.add(booking.getBalanceDue());
            }

            rows.add(new MonthlyTripRow(
                    booking.getId(), booking.getReference(), booking.getPickupTime(),
                    booking.getStatus(), booking.getTripType(), booking.getSource(),
                    booking.getDriverName(), booking.getFinalBill(), booking.getCommission(),
                    booking.getBalanceDue()));
        }

        return new MonthlyReport(month.toString(), byStatus, completed, revenue, commission,
                passThrough, outstanding, cancellations, byPackage, bySource, byDriver, rows);
    }

    private void increment(Map<String, Long> counts, String key) {
        String value = key == null || key.isBlank() ? "UNKNOWN" : key;
        counts.merge(value, 1L, Long::sum);
    }

    private BigDecimal orZero(BigDecimal value) {
        return value == null ? ZERO : value;
    }
}
