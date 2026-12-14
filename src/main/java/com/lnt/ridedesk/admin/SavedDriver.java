package com.lnt.ridedesk.admin;

public record SavedDriver(String name, String phone, String vehicleNumber, String vehicleModel, boolean active) {
    public SavedDriver(String name, String phone, String vehicleNumber, String vehicleModel) {
        this(name, phone, vehicleNumber, vehicleModel, true);
    }
}
