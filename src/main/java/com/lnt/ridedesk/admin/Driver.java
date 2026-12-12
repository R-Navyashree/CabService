package com.lnt.ridedesk.admin;

import java.time.LocalDate;

// Represents one row in the drivers table.
public class Driver {

    private Long id;
    private String name;
    private String phone;
    private LocalDate licenceExpiry;
    private boolean active;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public LocalDate getLicenceExpiry() { return licenceExpiry; }
    public void setLicenceExpiry(LocalDate licenceExpiry) { this.licenceExpiry = licenceExpiry; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
