package com.lnt.ridedesk.admin;

public class AppSettingsRequest {

    private String businessName;
    private String businessContact;
    private Integer unfilledAlertMinutes;

    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; }

    public String getBusinessContact() { return businessContact; }
    public void setBusinessContact(String businessContact) { this.businessContact = businessContact; }

    public Integer getUnfilledAlertMinutes() { return unfilledAlertMinutes; }
    public void setUnfilledAlertMinutes(Integer unfilledAlertMinutes) {
        this.unfilledAlertMinutes = unfilledAlertMinutes;
    }
}
