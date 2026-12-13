package com.lnt.ridedesk.admin;

import java.math.BigDecimal;

// One row in the rates table.
// All money fields use BigDecimal — never double or float.
public class Rate {

    private Long       id;
    private String     carType;
    private String     tripType;
    private BigDecimal baseFare;    // fixed charge regardless of distance
    private BigDecimal perKmRate;   // charge per kilometre
    private BigDecimal minFare;     // floor — fare never drops below this

    public Long       getId()        { return id; }
    public void       setId(Long v)  { this.id = v; }

    public String     getCarType()         { return carType; }
    public void       setCarType(String v) { this.carType = v; }

    public String     getTripType()         { return tripType; }
    public void       setTripType(String v) { this.tripType = v; }

    public BigDecimal getBaseFare()          { return baseFare; }
    public void       setBaseFare(BigDecimal v) { this.baseFare = v; }

    public BigDecimal getPerKmRate()           { return perKmRate; }
    public void       setPerKmRate(BigDecimal v) { this.perKmRate = v; }

    public BigDecimal getMinFare()           { return minFare; }
    public void       setMinFare(BigDecimal v) { this.minFare = v; }
}
