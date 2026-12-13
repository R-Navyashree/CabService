package com.lnt.ridedesk.admin;

// Body sent by the dashboard when the owner assigns a driver and car.
// distanceKm and agreedFare are optional — assignment works without fare data.
public class AssignRequest {

    private Long   driverId;
    private Long   vehicleId;
    private String expectedEndTime; // ISO local datetime string: "2026-12-15T14:00"
    private String distanceKm;      // decimal string, e.g. "42.5" — parsed to BigDecimal
    private String agreedFare;      // decimal string, e.g. "650.00" — parsed to BigDecimal

    public Long   getDriverId()          { return driverId; }
    public void   setDriverId(Long v)    { this.driverId = v; }

    public Long   getVehicleId()         { return vehicleId; }
    public void   setVehicleId(Long v)   { this.vehicleId = v; }

    public String getExpectedEndTime()          { return expectedEndTime; }
    public void   setExpectedEndTime(String v)  { this.expectedEndTime = v; }

    public String getDistanceKm()          { return distanceKm; }
    public void   setDistanceKm(String v)  { this.distanceKm = v; }

    public String getAgreedFare()          { return agreedFare; }
    public void   setAgreedFare(String v)  { this.agreedFare = v; }
}
