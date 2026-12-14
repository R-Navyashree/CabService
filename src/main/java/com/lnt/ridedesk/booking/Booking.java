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
    private LocalDateTime expectedEndTime; // legacy field; new assignments do not set it
    private String carType;         // SEDAN, SUV, INNOVA
    private String source;          // WEBSITE, CALL, WHATSAPP
    private String status;          // REQUESTED, ACCEPTED, REJECTED, ASSIGNED, COMPLETED, CANCELLED
    private Long driverId;          // legacy relation; new assignments use detail snapshots
    private Long vehicleId;         // legacy relation; new assignments use detail snapshots
    private LocalDateTime createdAt;

    // Assignment details: snapshots for new trips, legacy join fallbacks for old assignments.
    private String driverName;
    private String driverPhone;
    private String vehicleNumber;
    private String vehicleModel;

    // Phase 7a fare fields (all BigDecimal, never double)
    private BigDecimal distanceKm;
    private BigDecimal suggestedFare;
    private BigDecimal agreedFare;

    // Phase 7b payout fields
    private BigDecimal driverPayout;
    private BigDecimal outstationBata;
    private String     tollParkingNote;

    // Phase 10 completion fields; null on legacy completed bookings.
    private LocalDateTime actualEndTime;
    private BigDecimal extraCustomerCharge;
    private BigDecimal extraDriverPay;
    private BigDecimal tollAmount;
    private BigDecimal parkingAmount;
    private Integer outstationBataDays;
    private BigDecimal totalBata;
    private BigDecimal finalBill;

    // Derived — not stored. Calculated after load: agreed_fare - driver_payout.
    // Null when either value is absent. Can be negative (a loss).
    private BigDecimal commission;

    // Phase 11 financial summaries; customer payment status is calculated, not stored.
    private BigDecimal amountReceived;
    private BigDecimal balanceDue;
    private String paymentStatus;
    private BigDecimal driverAmountOwed;
    private String driverPaymentStatus;
    private java.time.LocalDate driverPaidDate;
    private String driverPaymentMethod;
    private boolean unfilledJobAlert;
    private String unfilledJobAlertReason;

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

    public String getDriverPhone() { return driverPhone; }
    public void setDriverPhone(String driverPhone) { this.driverPhone = driverPhone; }

    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }

    public String getVehicleModel() { return vehicleModel; }
    public void setVehicleModel(String vehicleModel) { this.vehicleModel = vehicleModel; }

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

    public LocalDateTime getActualEndTime() { return actualEndTime; }
    public void setActualEndTime(LocalDateTime actualEndTime) { this.actualEndTime = actualEndTime; }

    public BigDecimal getExtraCustomerCharge() { return extraCustomerCharge; }
    public void setExtraCustomerCharge(BigDecimal extraCustomerCharge) {
        this.extraCustomerCharge = extraCustomerCharge;
    }

    public BigDecimal getExtraDriverPay() { return extraDriverPay; }
    public void setExtraDriverPay(BigDecimal extraDriverPay) { this.extraDriverPay = extraDriverPay; }

    public BigDecimal getTollAmount() { return tollAmount; }
    public void setTollAmount(BigDecimal tollAmount) { this.tollAmount = tollAmount; }

    public BigDecimal getParkingAmount() { return parkingAmount; }
    public void setParkingAmount(BigDecimal parkingAmount) { this.parkingAmount = parkingAmount; }

    public Integer getOutstationBataDays() { return outstationBataDays; }
    public void setOutstationBataDays(Integer outstationBataDays) {
        this.outstationBataDays = outstationBataDays;
    }

    public BigDecimal getTotalBata() { return totalBata; }
    public void setTotalBata(BigDecimal totalBata) { this.totalBata = totalBata; }

    public BigDecimal getFinalBill() { return finalBill; }
    public void setFinalBill(BigDecimal finalBill) { this.finalBill = finalBill; }

    public BigDecimal getCommission()              { return commission; }
    public void       setCommission(BigDecimal v)  { this.commission = v; }

    public BigDecimal getAmountReceived() { return amountReceived; }
    public void setAmountReceived(BigDecimal amountReceived) { this.amountReceived = amountReceived; }

    public BigDecimal getBalanceDue() { return balanceDue; }
    public void setBalanceDue(BigDecimal balanceDue) { this.balanceDue = balanceDue; }

    public String getPaymentStatus() { return paymentStatus; }
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    public BigDecimal getDriverAmountOwed() { return driverAmountOwed; }
    public void setDriverAmountOwed(BigDecimal driverAmountOwed) {
        this.driverAmountOwed = driverAmountOwed;
    }

    public String getDriverPaymentStatus() { return driverPaymentStatus; }
    public void setDriverPaymentStatus(String driverPaymentStatus) {
        this.driverPaymentStatus = driverPaymentStatus;
    }

    public java.time.LocalDate getDriverPaidDate() { return driverPaidDate; }
    public void setDriverPaidDate(java.time.LocalDate driverPaidDate) {
        this.driverPaidDate = driverPaidDate;
    }

    public String getDriverPaymentMethod() { return driverPaymentMethod; }
    public void setDriverPaymentMethod(String driverPaymentMethod) {
        this.driverPaymentMethod = driverPaymentMethod;
    }

    public boolean isUnfilledJobAlert() { return unfilledJobAlert; }
    public void setUnfilledJobAlert(boolean unfilledJobAlert) {
        this.unfilledJobAlert = unfilledJobAlert;
    }

    public String getUnfilledJobAlertReason() { return unfilledJobAlertReason; }
    public void setUnfilledJobAlertReason(String unfilledJobAlertReason) {
        this.unfilledJobAlertReason = unfilledJobAlertReason;
    }
}
