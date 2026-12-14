package com.lnt.ridedesk.admin;

public class PaymentReversalRequest {

    private String reason;
    private String method;
    private String paymentDate;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }

    public String getPaymentDate() { return paymentDate; }
    public void setPaymentDate(String paymentDate) { this.paymentDate = paymentDate; }
}
