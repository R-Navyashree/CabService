package com.lnt.ridedesk.booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Represents one row in the bookings table.
// Plain Java class — no JPA, no annotations needed.
public class Booking {

    private Long id;
    private String reference;       // e.g. RD-20261210-0001
    private String customerName;
    private String phone;
    private String tripType;        // AIRPORT, LOCAL, ONE_WAY, OUTSTATION
    private String pickup;
    private String dropLocation;
    private LocalDateTime pickupTime;
    private LocalDateTime expectedEndTime; // null until driver is assigned
    private String carType;         // SEDAN, SUV, INNOVA
    private String source;          // WEBSITE, CALL, WHATSAPP
    private String status;          // REQUESTED, ACCEPTED, REJECTED, ASSIGNED, COMPLETED, CANCELLED
    private Long driverId;          // null until assigned
    private Long vehicleId;         // null until assigned
    private LocalDateTime createdAt;

    // Display-only fields joined from drivers and vehicles tables (not stored in bookings)
    private String driverName;
    private String vehicleNumber;

    // Phase 7a fare fields (all BigDecimal, never double)
    private BigDecimal distanceKm;
    private BigDecimal suggestedFare;
    private BigDecimal agreedFare;

    // Phase 7b payout fields
    private BigDecimal driverPayout;
    private BigDecimal outstationBata;
    private String     tollParkingNote;

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getTripType() { return tripType; }
    public void setTripType(String tripType) { this.tripType = tripType; }

    public String getPickup() { return pickup; }
    public void setPickup(String pickup) { this.pickup = pickup; }

    public String getDropLocation() { return dropLocation; }
    public void setDropLocation(String dropLocation) { this.dropLocation = dropLocation; }

    public LocalDateTime getPickupTime() { return pickupTime; }
    public void setPickupTime(LocalDateTime pickupTime) { this.pickupTime = pickupTime; }

    public LocalDateTime getExpectedEndTime() { return expectedEndTime; }
    public void setExpectedEndTime(LocalDateTime expectedEndTime) { this.expectedEndTime = expectedEndTime; }

    public String getCarType() { return carType; }
    public void setCarType(String carType) { this.carType = carType; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }

    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }

    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }

    public BigDecimal getDistanceKm()              { return distanceKm; }
    public void       setDistanceKm(BigDecimal v)  { this.distanceKm = v; }

    public BigDecimal getSuggestedFare()               { return suggestedFare; }
    public void       setSuggestedFare(BigDecimal v)   { this.suggestedFare = v; }

    public BigDecimal getAgreedFare()              { return agreedFare; }
    public void       setAgreedFare(BigDecimal v)  { this.agreedFare = v; }

    public BigDecimal getDriverPayout()               { return driverPayout; }
    public void       setDriverPayout(BigDecimal v)   { this.driverPayout = v; }

    public BigDecimal getOutstationBata()              { return outstationBata; }
    public void       setOutstationBata(BigDecimal v)  { this.outstationBata = v; }

    public String     getTollParkingNote()              { return tollParkingNote; }
    public void       setTollParkingNote(String v)      { this.tollParkingNote = v; }
}
