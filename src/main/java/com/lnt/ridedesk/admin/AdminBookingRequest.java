package com.lnt.ridedesk.admin;

// Body sent by the owner when manually adding a booking received by phone or WhatsApp.
// Identical to the public BookingRequest but adds a required source field.
public class AdminBookingRequest {

    private String customerName;
    private String phone;
    private String tripType;
    private String pickup;
    private String dropLocation;
    private String pickupTime;   // "2026-12-15T06:00"
    private String carType;
    private String source;       // CALL or WHATSAPP

    public String getCustomerName()  { return customerName; }
    public void setCustomerName(String v)  { this.customerName = v; }

    public String getPhone()         { return phone; }
    public void setPhone(String v)         { this.phone = v; }

    public String getTripType()      { return tripType; }
    public void setTripType(String v)      { this.tripType = v; }

    public String getPickup()        { return pickup; }
    public void setPickup(String v)        { this.pickup = v; }

    public String getDropLocation()  { return dropLocation; }
    public void setDropLocation(String v)  { this.dropLocation = v; }

    public String getPickupTime()    { return pickupTime; }
    public void setPickupTime(String v)    { this.pickupTime = v; }

    public String getCarType()       { return carType; }
    public void setCarType(String v)       { this.carType = v; }

    public String getSource()        { return source; }
    public void setSource(String v)        { this.source = v; }
}
