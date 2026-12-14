package com.lnt.ridedesk.admin;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class SavedDriverService {

    private final SavedDriverRepository repository;

    public SavedDriverService(SavedDriverRepository repository) {
        this.repository = repository;
    }

    public List<SavedDriver> findAll() {
        return repository.findAll();
    }

    public SavedDriver findForAssignment(String rawPhone) {
        String phone = normalizePhone(rawPhone);
        SavedDriver driver = repository.findByPhoneForUpdate(phone)
                .orElseThrow(() -> new IllegalArgumentException(
                        "This saved driver is no longer available. Refresh the list and try again."));
        if (!driver.active()) {
            throw new IllegalArgumentException("This driver is inactive and cannot be assigned.");
        }
        if (isBlank(driver.vehicleNumber()) || isBlank(driver.vehicleModel())) {
            throw new IllegalArgumentException(
                    "This saved driver has no vehicle yet. Edit the saved driver's vehicle before assigning.");
        }
        return new SavedDriver(driver.name(), driver.phone(),
                normalizeVehicleNumber(driver.vehicleNumber()), driver.vehicleModel().trim(), driver.active());
    }

    public SavedDriver resolveManualDetails(String rawName, String rawPhone,
                                            String rawVehicleNumber, String rawVehicleModel) {
        String name = requiredText(rawName, "Driver name", 100);
        String phone = normalizePhone(rawPhone);
        String vehicleNumber = normalizeVehicleNumber(rawVehicleNumber);
        String vehicleModel = requiredText(rawVehicleModel, "Vehicle model", 100);

        SavedDriver phoneMatch = repository.findByPhone(phone).orElse(null);
        if (phoneMatch != null) {
            if (!phoneMatch.active()) {
                throw new IllegalArgumentException("This driver is inactive and cannot be assigned.");
            }
            if (!name.equalsIgnoreCase(phoneMatch.name())) {
                throw new IllegalArgumentException(
                        "Driver phone " + phone + " is already saved to "
                                + phoneMatch.name() + ". Select that saved driver or use a different phone.");
            }
            if (isBlank(phoneMatch.vehicleNumber()) || isBlank(phoneMatch.vehicleModel())) {
                throw new IllegalArgumentException(
                        "This driver phone is already saved without a complete vehicle. Edit that saved driver's vehicle first.");
            }
            if (!vehicleNumber.equals(normalizeVehicleNumber(phoneMatch.vehicleNumber()))) {
                throw new IllegalArgumentException(
                        "This driver phone is already saved with vehicle "
                                + phoneMatch.vehicleNumber()
                                + ". Select that saved driver or edit its vehicle first.");
            }
            if (!vehicleModel.equalsIgnoreCase(phoneMatch.vehicleModel())) {
                throw new IllegalArgumentException(
                        "This vehicle number is already saved with model "
                                + phoneMatch.vehicleModel()
                                + ". Edit the saved vehicle details first.");
            }
            return phoneMatch;
        }

        SavedDriver vehicleMatch = repository.findByVehicleNumber(vehicleNumber).orElse(null);
        if (vehicleMatch != null) {
            throw new IllegalArgumentException(
                    "Vehicle number " + vehicleNumber + " is already saved to "
                            + vehicleMatch.name() + " (" + vehicleMatch.phone() + ").");
        }
        return new SavedDriver(name, phone, vehicleNumber, vehicleModel, true);
    }

    @Transactional
    public SavedDriver create(SavedDriver request) {
        SavedDriver driver = normalizeDashboardDriver(request);
        if (repository.findByPhone(driver.phone()).isPresent()) {
            throw new IllegalArgumentException("Driver phone " + driver.phone() + " is already saved.");
        }
        SavedDriver vehicleMatch = repository.findByVehicleNumber(driver.vehicleNumber()).orElse(null);
        if (vehicleMatch != null) {
            throw vehicleConflict(driver.vehicleNumber(), vehicleMatch);
        }
        try {
            repository.insert(driver);
        } catch (DuplicateKeyException e) {
            throw duplicatePairError(e);
        }
        return driver;
    }

    @Transactional
    public SavedDriver update(String rawCurrentPhone, SavedDriver request) {
        String currentPhone = normalizePhone(rawCurrentPhone);
        if (repository.findByPhoneForUpdate(currentPhone).isEmpty()) {
            throw new IllegalArgumentException("Saved driver not found.");
        }
        SavedDriver driver = normalizeDashboardDriver(request);

        SavedDriver phoneMatch = repository.findByPhone(driver.phone()).orElse(null);
        if (phoneMatch != null && !phoneMatch.phone().equals(currentPhone)) {
            throw new IllegalArgumentException("Driver phone " + driver.phone() + " is already saved.");
        }
        SavedDriver vehicleMatch = repository.findByVehicleNumber(driver.vehicleNumber()).orElse(null);
        if (vehicleMatch != null && !vehicleMatch.phone().equals(currentPhone)) {
            throw vehicleConflict(driver.vehicleNumber(), vehicleMatch);
        }

        try {
            if (repository.update(currentPhone, driver) != 1) {
                throw new IllegalArgumentException("Saved driver not found.");
            }
        } catch (DuplicateKeyException e) {
            throw duplicatePairError(e);
        }
        return driver;
    }

    @Transactional
    public void saveIfRequested(SavedDriver driver) {
        SavedDriver validated = resolveManualDetails(driver.name(), driver.phone(),
                driver.vehicleNumber(), driver.vehicleModel());
        if (repository.findByPhone(validated.phone()).isPresent()) return;
        try {
            repository.insert(validated);
        } catch (DuplicateKeyException e) {
            throw duplicatePairError(e);
        }
    }

    @Transactional
    public SavedDriver updateVehicle(String rawPhone, String rawVehicleNumber, String rawVehicleModel) {
        String phone = normalizePhone(rawPhone);
        String vehicleNumber = normalizeVehicleNumber(rawVehicleNumber);
        String vehicleModel = requiredText(rawVehicleModel, "Vehicle model", 100);

        SavedDriver driver = repository.findByPhone(phone)
                .orElseThrow(() -> new IllegalArgumentException("Saved driver not found."));
        SavedDriver vehicleMatch = repository.findByVehicleNumber(vehicleNumber).orElse(null);
        if (vehicleMatch != null && !vehicleMatch.phone().equals(phone)) {
            throw new IllegalArgumentException(
                    "Vehicle number " + vehicleNumber + " is already saved to "
                            + vehicleMatch.name() + " (" + vehicleMatch.phone() + ").");
        }

        try {
            repository.updateVehicle(phone, vehicleNumber, vehicleModel);
        } catch (DuplicateKeyException e) {
            throw duplicatePairError(e);
        }
        return new SavedDriver(driver.name(), driver.phone(), vehicleNumber, vehicleModel, driver.active());
    }

    private SavedDriver normalizeDashboardDriver(SavedDriver request) {
        if (request == null) throw new IllegalArgumentException("Driver details are required.");
        String name = requiredText(request.name(), "Driver name", 100);
        String phone = normalizePhone(request.phone());
        String vehicleNumber = normalizeVehicleNumber(request.vehicleNumber());
        String vehicleModel = requiredText(request.vehicleModel(), "Vehicle model", 100);
        return new SavedDriver(name, phone, vehicleNumber, vehicleModel, request.active());
    }

    private IllegalArgumentException vehicleConflict(String vehicleNumber, SavedDriver owner) {
        return new IllegalArgumentException(
                "Vehicle number " + vehicleNumber + " is already saved to "
                        + owner.name() + " (" + owner.phone() + ").");
    }

    private String normalizePhone(String raw) {
        String phone = requiredText(raw, "Driver phone", 15);
        if (!phone.matches("\\d{10}"))
            throw new IllegalArgumentException("Driver phone must be 10 digits.");
        return phone;
    }

    private String normalizeVehicleNumber(String raw) {
        return requiredText(raw, "Vehicle number", 20).toUpperCase(Locale.ROOT);
    }

    private String requiredText(String raw, String label, int maxLength) {
        if (raw == null || raw.isBlank())
            throw new IllegalArgumentException(label + " is required.");
        String value = raw.trim();
        if (value.length() > maxLength)
            throw new IllegalArgumentException(label + " must be " + maxLength + " characters or fewer.");
        return value;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private IllegalArgumentException duplicatePairError(DuplicateKeyException cause) {
        return new IllegalArgumentException(
                "That driver phone or vehicle number is already saved to another driver. "
                        + "Refresh the saved-driver list and try again.", cause);
    }
}
