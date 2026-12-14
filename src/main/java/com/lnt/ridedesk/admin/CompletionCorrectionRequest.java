package com.lnt.ridedesk.admin;

public class CompletionCorrectionRequest {

    private String agreedFare;
    private String driverPayout;
    private String actualEndTime;
    private String extraCustomerCharge;
    private String extraDriverPay;
    private String toll;
    private String parking;
    private String outstationBataDays;
    private String reason;

    public String getAgreedFare() { return agreedFare; }
    public void setAgreedFare(String agreedFare) { this.agreedFare = agreedFare; }

    public String getDriverPayout() { return driverPayout; }
    public void setDriverPayout(String driverPayout) { this.driverPayout = driverPayout; }

    public String getActualEndTime() { return actualEndTime; }
    public void setActualEndTime(String actualEndTime) { this.actualEndTime = actualEndTime; }

    public String getExtraCustomerCharge() { return extraCustomerCharge; }
    public void setExtraCustomerCharge(String extraCustomerCharge) {
        this.extraCustomerCharge = extraCustomerCharge;
    }

    public String getExtraDriverPay() { return extraDriverPay; }
    public void setExtraDriverPay(String extraDriverPay) { this.extraDriverPay = extraDriverPay; }

    public String getToll() { return toll; }
    public void setToll(String toll) { this.toll = toll; }

    public String getParking() { return parking; }
    public void setParking(String parking) { this.parking = parking; }

    public String getOutstationBataDays() { return outstationBataDays; }
    public void setOutstationBataDays(String outstationBataDays) {
        this.outstationBataDays = outstationBataDays;
    }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
