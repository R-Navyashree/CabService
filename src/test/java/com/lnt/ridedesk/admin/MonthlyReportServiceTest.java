package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MonthlyReportServiceTest {

    private final AdminBookingRepository bookingRepository = mock(AdminBookingRepository.class);
    private final PaymentService paymentService = mock(PaymentService.class);
    private final MonthlyReportService service =
            new MonthlyReportService(bookingRepository, paymentService);

    @Test
    void calculatesCompletedTotalsAndBreakdownsFromTripCalculations() {
        Booking completed = booking("COMPLETED", "OUTSTATION", "WHATSAPP", "Ramesh");
        completed.setFinalBill(new BigDecimal("6400.00"));
        completed.setCommission(new BigDecimal("5200.00"));
        completed.setTollAmount(new BigDecimal("300.00"));
        completed.setParkingAmount(new BigDecimal("100.00"));
        completed.setTotalBata(new BigDecimal("200.00"));
        completed.setBalanceDue(new BigDecimal("4400.00"));
        Booking cancelled = booking("CANCELLED", "LOCAL", "CALL", null);
        cancelled.setBalanceDue(new BigDecimal("50.00"));
        when(bookingRepository.findForPickupMonth(YearMonth.of(2026, 12)))
                .thenReturn(List.of(completed, cancelled));
        doNothing().when(paymentService).addFinancialSummaries(List.of(completed, cancelled));

        MonthlyReport report = service.generate("2026-12");

        assertEquals(2, report.bookingsByStatus().size());
        assertEquals(1L, report.cancellations());
        assertEquals(1L, report.completedTrips());
        assertEquals(new BigDecimal("6400.00"), report.revenue());
        assertEquals(new BigDecimal("5200.00"), report.commission());
        assertEquals(new BigDecimal("600.00"), report.passThroughCollected());
        assertEquals(new BigDecimal("4450.00"), report.outstandingBalances());
        assertEquals(Map.of("OUTSTATION", 1L, "LOCAL", 1L), report.tripsByPackage());
        assertEquals(Map.of("WHATSAPP", 1L, "CALL", 1L), report.tripsBySource());
        assertEquals(Map.of("Ramesh", 1L), report.tripsPerDriver());
    }

    @Test
    void returnsZeroTotalsForAnEmptyMonth() {
        when(bookingRepository.findForPickupMonth(YearMonth.of(2026, 11))).thenReturn(List.of());

        MonthlyReport report = service.generate("2026-11");

        assertEquals(0, report.completedTrips());
        assertEquals(BigDecimal.ZERO, report.revenue());
        assertEquals(BigDecimal.ZERO, report.commission());
        assertEquals(BigDecimal.ZERO, report.outstandingBalances());
        assertEquals(Map.of(), report.bookingsByStatus());
        assertEquals(List.of(), report.trips());
    }

    @Test
    void rejectsMalformedMonth() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.generate("2026-13"));
    }

    private Booking booking(String status, String tripType, String source, String driver) {
        Booking booking = new Booking();
        booking.setId(1L);
        booking.setReference("RD-TEST");
        booking.setStatus(status);
        booking.setTripType(tripType);
        booking.setSource(source);
        booking.setPickupTime(LocalDateTime.of(2026, 12, 14, 10, 0));
        booking.setDriverName(driver);
        return booking;
    }
}
