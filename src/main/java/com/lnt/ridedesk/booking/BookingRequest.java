package com.lnt.ridedesk.booking;

// Holds the JSON fields sent by the booking form.
// Kept separate from Booking so the controller only receives what the customer can supply.
public class BookingRequest {

    private String customerName;
    private String phone;
    private String tripType;
    private String pickup;
    private String dropLocation;
    private String pickupTime;   // received as a string, e.g. "2026-12-15T06:00"
    private String carType;
    private String website;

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

    public String getPickupTime() { return pickupTime; }
    public void setPickupTime(String pickupTime) { this.pickupTime = pickupTime; }

    public String getCarType() { return carType; }
    public void setCarType(String carType) { this.carType = carType; }

    public String getWebsite() { return website; }
    public void setWebsite(String website) { this.website = website; }
}
