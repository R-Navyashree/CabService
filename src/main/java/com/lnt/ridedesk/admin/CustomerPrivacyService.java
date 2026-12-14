package com.lnt.ridedesk.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerPrivacyService {

    private final AdminBookingRepository bookingRepository;

    public CustomerPrivacyService(AdminBookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    public java.util.List<com.lnt.ridedesk.booking.Booking> findByPhone(String phone) {
        validatePhone(phone);
        return bookingRepository.findByCustomerPhone(phone);
    }

    @Transactional
    public int anonymizeByPhone(String phone) {
        validatePhone(phone);
        int changed = bookingRepository.anonymizeCustomer(phone);
        if (changed == 0) throw new IllegalArgumentException("No bookings found for that phone number.");
        return changed;
    }

    private void validatePhone(String phone) {
        if (phone == null || !phone.matches("\\d{10}")) {
            throw new IllegalArgumentException("Phone must be a 10-digit number.");
        }
    }
}
