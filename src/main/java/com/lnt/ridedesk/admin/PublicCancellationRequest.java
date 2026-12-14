package com.lnt.ridedesk.admin;

public class PublicCancellationRequest {

    private String reference;
    private String phone;
    private String reason;

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
