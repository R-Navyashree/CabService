package com.lnt.ridedesk.admin;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/bookings/{bookingId}")
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/payments")
    public ResponseEntity<?> paymentHistory(@PathVariable long bookingId) {
        try {
            return ResponseEntity.ok(paymentService.paymentHistory(bookingId));
        } catch (IllegalArgumentException e) {
            return error(e);
        }
    }

    @PostMapping("/payments")
    public ResponseEntity<?> recordPayment(@PathVariable long bookingId,
                                           @RequestBody CustomerPaymentRequest request) {
        try {
            return ResponseEntity.ok(paymentService.recordCustomerPayment(bookingId, request));
        } catch (IllegalArgumentException e) {
            return error(e);
        }
    }

    @PostMapping("/payments/{paymentId}/reverse")
    public ResponseEntity<?> reversePayment(@PathVariable long bookingId,
                                            @PathVariable long paymentId,
                                            @RequestBody PaymentReversalRequest request) {
        try {
            return ResponseEntity.ok(
                    paymentService.reverseCustomerPayment(bookingId, paymentId, request));
        } catch (IllegalArgumentException e) {
            return error(e);
        }
    }

    @PostMapping("/driver-payment")
    public ResponseEntity<?> markDriverPaid(@PathVariable long bookingId,
                                            @RequestBody DriverPaymentRequest request) {
        try {
            return ResponseEntity.ok(paymentService.markDriverPaid(bookingId, request));
        } catch (IllegalArgumentException e) {
            return error(e);
        }
    }

    private ResponseEntity<PaymentError> error(IllegalArgumentException e) {
        if ("Booking not found.".equals(e.getMessage())) {
            return ResponseEntity.status(404).body(new PaymentError(e.getMessage()));
        }
        return ResponseEntity.badRequest().body(new PaymentError(e.getMessage()));
    }

    public record PaymentError(String error) {}
}
