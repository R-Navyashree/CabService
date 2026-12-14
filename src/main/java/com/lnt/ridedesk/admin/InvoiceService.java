package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
public class InvoiceService {

    private final AdminBookingRepository bookingRepository;
    private final AppSettingsService settingsService;
    private final PaymentService paymentService;

    public InvoiceService(AdminBookingRepository bookingRepository,
                          AppSettingsService settingsService,
                          PaymentService paymentService) {
        this.bookingRepository = bookingRepository;
        this.settingsService = settingsService;
        this.paymentService = paymentService;
    }

    public InvoiceView get(long bookingId) {
        Booking booking = bookingRepository.findById(bookingId);
        if (booking == null) throw new IllegalArgumentException("Booking not found.");
        if (!"COMPLETED".equals(booking.getStatus())) {
            throw new IllegalArgumentException("Invoices are available only for completed bookings.");
        }
        if (booking.getFinalBill() == null) {
            throw new IllegalArgumentException(
                    "Invoice totals are unavailable for this legacy completed booking.");
        }

        CustomerPaymentHistory history = paymentService.paymentHistory(bookingId);
        AppSettings settings = settingsService.get();
        return new InvoiceView(
                "INV-" + booking.getReference(),
                settings.businessName(),
                settings.businessContact(),
                booking.getCustomerName(),
                booking.getReference(),
                booking.getTripType(),
                booking.getPickup(),
                booking.getDropLocation(),
                booking.getPickupTime(),
                booking.getCarType(),
                orZero(booking.getAgreedFare()),
                orZero(booking.getExtraCustomerCharge()),
                orZero(booking.getTollAmount()),
                orZero(booking.getParkingAmount()),
                orZero(booking.getTotalBata()),
                booking.getFinalBill(),
                history.summary().amountReceived(),
                history.summary().balanceDue());
    }

    private BigDecimal orZero(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }
}
