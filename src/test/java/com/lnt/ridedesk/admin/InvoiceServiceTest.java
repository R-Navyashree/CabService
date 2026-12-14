package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceServiceTest {

    private final AdminBookingRepository bookingRepository = mock(AdminBookingRepository.class);
    private final AppSettingsService settingsService = mock(AppSettingsService.class);
    private final PaymentService paymentService = mock(PaymentService.class);
    private final InvoiceService service =
            new InvoiceService(bookingRepository, settingsService, paymentService);

    @Test
    void buildsInvoiceFromSettingsWithoutDriverPhoneOrCommission() {
        Booking booking = new Booking();
        booking.setId(7L);
        booking.setReference("RD-7");
        booking.setStatus("COMPLETED");
        booking.setCustomerName("Customer");
        booking.setDriverPhone("9999999999");
        booking.setCommission(new BigDecimal("500.00"));
        booking.setTripType("LOCAL");
        booking.setPickup("Start");
        booking.setDropLocation("End");
        booking.setPickupTime(LocalDateTime.of(2026, 12, 14, 10, 0));
        booking.setCarType("SEDAN");
        booking.setAgreedFare(new BigDecimal("1000.00"));
        booking.setFinalBill(new BigDecimal("1200.00"));
        when(bookingRepository.findById(7L)).thenReturn(booking);
        when(settingsService.get()).thenReturn(new AppSettings("RideDesk", "08012345678", 30));
        when(paymentService.paymentHistory(7L)).thenReturn(new CustomerPaymentHistory(
                List.of(), new BigDecimal("1200.00"),
                new CustomerPaymentCalculator.Summary(
                        new BigDecimal("200.00"), new BigDecimal("1000.00"), "PART_PAID")));

        InvoiceView invoice = service.get(7L);

        assertEquals("INV-RD-7", invoice.invoiceNumber());
        assertEquals("RideDesk", invoice.businessName());
        assertEquals(new BigDecimal("1200.00"), invoice.finalBill());
        assertEquals(new BigDecimal("200.00"), invoice.amountReceived());
        assertEquals(new BigDecimal("1000.00"), invoice.balanceDue());
        assertEquals(List.of("invoiceNumber", "businessName", "businessContact", "customerName",
                        "reference", "tripType", "pickup", "dropLocation", "pickupTime", "carType",
                        "agreedFare", "extraCustomerCharge", "toll", "parking", "bata",
                        "finalBill", "amountReceived", "balanceDue"),
                java.util.Arrays.stream(InvoiceView.class.getRecordComponents())
                        .map(java.lang.reflect.RecordComponent::getName).toList());
    }

    @Test
    void onlyCreatesInvoicesForCompletedTripsWithCalculatedTotals() {
        Booking booking = new Booking();
        booking.setStatus("ASSIGNED");
        when(bookingRepository.findById(1L)).thenReturn(booking);

        assertThrows(IllegalArgumentException.class, () -> service.get(1L));
    }
}
