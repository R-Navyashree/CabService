package com.lnt.ridedesk.admin;

// Body sent when the owner sets the driver payout for a trip.
// Money fields are received as strings and parsed to BigDecimal in the controller —
// never parsed with Double.parseDouble.
public class PayoutRequest {

    private String driverPayout;     // required, >= 0
    private String outstationBata;   // optional, >= 0 if present
    private String tollParkingNote;  // optional free text, max 255 chars

    public String getDriverPayout()              { return driverPayout; }
    public void   setDriverPayout(String v)      { this.driverPayout = v; }

    public String getOutstationBata()            { return outstationBata; }
    public void   setOutstationBata(String v)    { this.outstationBata = v; }

    public String getTollParkingNote()           { return tollParkingNote; }
    public void   setTollParkingNote(String v)   { this.tollParkingNote = v; }
}
