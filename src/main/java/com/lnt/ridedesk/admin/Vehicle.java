package com.lnt.ridedesk.admin;

import java.time.LocalDate;

// Represents one row in the vehicles table.
public class Vehicle {

    private Long id;
    private String number;          // number plate, e.g. KA-01-AB-1234
    private String model;
    private String carType;         // SEDAN, SUV, INNOVA
    private LocalDate insuranceExpiry;
    private boolean active;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public String getCarType() { return carType; }
    public void setCarType(String carType) { this.carType = carType; }

    public LocalDate getInsuranceExpiry() { return insuranceExpiry; }
    public void setInsuranceExpiry(LocalDate insuranceExpiry) { this.insuranceExpiry = insuranceExpiry; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
