package com.lnt.ridedesk.admin;

public class DriverPaymentRequest {

    private String paidDate;
    private String method;

    public String getPaidDate() { return paidDate; }
    public void setPaidDate(String paidDate) { this.paidDate = paidDate; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
}
