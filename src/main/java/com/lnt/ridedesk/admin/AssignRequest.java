package com.lnt.ridedesk.admin;

// Body sent by the dashboard when the owner assigns a driver and car.
public class AssignRequest {

    private Long driverId;
    private Long vehicleId;
    private String expectedEndTime; // ISO local datetime string: "2026-12-15T14:00"

    public Long getDriverId() { return driverId; }
    public void setDriverId(Long driverId) { this.driverId = driverId; }

    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }

    public String getExpectedEndTime() { return expectedEndTime; }
    public void setExpectedEndTime(String expectedEndTime) { this.expectedEndTime = expectedEndTime; }
}
