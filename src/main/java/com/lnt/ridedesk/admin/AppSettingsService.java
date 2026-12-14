package com.lnt.ridedesk.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AppSettingsService {

    private final AppSettingsRepository repository;

    public AppSettingsService(AppSettingsRepository repository) {
        this.repository = repository;
    }

    public AppSettings get() {
        return repository.find();
    }

    @Transactional
    public AppSettings update(AppSettingsRequest request) {
        if (request == null) throw new IllegalArgumentException("Settings are required.");
        String businessName = text(request.getBusinessName(), "Business name", 150, true);
        String businessContact = text(request.getBusinessContact(), "Business contact", 100, false);
        Integer alertMinutes = request.getUnfilledAlertMinutes();
        if (alertMinutes == null || alertMinutes < 0 || alertMinutes > 10080) {
            throw new IllegalArgumentException(
                    "Alert threshold must be between 0 and 10080 minutes.");
        }
        AppSettings settings = new AppSettings(businessName, businessContact, alertMinutes);
        repository.update(settings);
        return settings;
    }

    private String text(String raw, String label, int maxLength, boolean required) {
        String value = raw == null ? "" : raw.trim();
        if (required && value.isEmpty()) {
            throw new IllegalArgumentException(label + " is required.");
        }
        if (value.length() > maxLength) {
            throw new IllegalArgumentException(label + " must be " + maxLength + " characters or fewer.");
        }
        return value;
    }
}
