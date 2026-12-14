package com.lnt.ridedesk.admin;

// Body sent by the dashboard when the owner assigns typed driver and vehicle details.
// Fare fields and saving the driver for reuse are optional.
public class AssignRequest {

    private String driverName;
    private String driverPhone;
    private String vehicleNumber;
    private String vehicleModel;
    private String savedDriverPhone;
    private boolean saveDriver;
    private String distanceKm;      // decimal string, e.g. "42.5" — parsed to BigDecimal
    private String agreedFare;      // decimal string, e.g. "650.00" — parsed to BigDecimal

    public String getDriverName()             { return driverName; }
    public void   setDriverName(String value) { this.driverName = value; }

    public String getDriverPhone()             { return driverPhone; }
    public void   setDriverPhone(String value) { this.driverPhone = value; }

    public String getVehicleNumber()             { return vehicleNumber; }
    public void   setVehicleNumber(String value) { this.vehicleNumber = value; }

    public String getVehicleModel()             { return vehicleModel; }
    public void   setVehicleModel(String value) { this.vehicleModel = value; }

    public String getSavedDriverPhone()             { return savedDriverPhone; }
    public void   setSavedDriverPhone(String value) { this.savedDriverPhone = value; }

    public boolean isSaveDriver()             { return saveDriver; }
    public void    setSaveDriver(boolean value) { this.saveDriver = value; }

    public String getDistanceKm()          { return distanceKm; }
    public void   setDistanceKm(String v)  { this.distanceKm = v; }

    public String getAgreedFare()          { return agreedFare; }
    public void   setAgreedFare(String v)  { this.agreedFare = v; }
}
