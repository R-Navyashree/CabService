package com.lnt.ridedesk.admin;

import com.lnt.ridedesk.booking.Booking;
import com.lnt.ridedesk.booking.BookingRepository;
import com.lnt.ridedesk.booking.BookingValidator;
import com.lnt.ridedesk.booking.StatusTransition;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

// All routes under /api/admin/** are protected by SecurityConfig — only the owner can reach them.
@RestController
@RequestMapping("/api/admin")
public class AdminBookingController {

    private static final Set<String> VALID_SOURCES = Set.of("CALL", "WHATSAPP");

    private final AdminBookingRepository bookingRepo;
    private final AdminDriverRepository  driverRepo;
    private final AdminVehicleRepository vehicleRepo;
    private final AssignmentService      assignmentService;
    private final BookingRepository      publicBookingRepo;
    private final FareService            fareService;

    public AdminBookingController(AdminBookingRepository bookingRepo,
                                  AdminDriverRepository driverRepo,
                                  AdminVehicleRepository vehicleRepo,
                                  AssignmentService assignmentService,
                                  BookingRepository publicBookingRepo,
                                  FareService fareService) {
        this.bookingRepo       = bookingRepo;
        this.driverRepo        = driverRepo;
        this.vehicleRepo       = vehicleRepo;
        this.assignmentService = assignmentService;
        this.publicBookingRepo = publicBookingRepo;
        this.fareService       = fareService;
    }

    // GET /api/admin/bookings/fare-estimate?carType=SEDAN&tripType=AIRPORT&distanceKm=42
    // Returns the suggested fare based on the rates table. Owner-only.
    @GetMapping("/bookings/fare-estimate")
    public ResponseEntity<Map<String, Object>> fareEstimate(
            @RequestParam String carType,
            @RequestParam String tripType,
            @RequestParam String distanceKm) {
        try {
            BigDecimal distance = new BigDecimal(distanceKm.trim());
            FareService.FareEstimate estimate = fareService.estimate(carType, tripType, distance);
            Rate r = estimate.rate();
            return ResponseEntity.ok(Map.of(
                "suggestedFare", estimate.suggestedFare(),
                "baseFare",      r.getBaseFare(),
                "perKmRate",     r.getPerKmRate(),
                "minFare",       r.getMinFare()
            ));
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "distanceKm must be a valid number."));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // GET /api/admin/bookings?status=REQUESTED&date=2026-12-11
    @GetMapping("/bookings")
    public List<Booking> listBookings(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String date) {
        return bookingRepo.findAll(status, date);
    }

    // POST /api/admin/bookings
    // Owner adds a booking received by phone call or direct WhatsApp.
    // Saved as ACCEPTED immediately — the owner has already confirmed it.
    @PostMapping("/bookings")
    public ResponseEntity<Map<String, String>> addBooking(@RequestBody AdminBookingRequest req) {

        // Validate source first — must be CALL or WHATSAPP
        if (BookingValidator.blank(req.getSource()) || !VALID_SOURCES.contains(req.getSource().toUpperCase())) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Source must be CALL or WHATSAPP."));
        }

        // Run the shared field validation (same rules as the public booking form)
        List<String> errors = BookingValidator.validate(
                req.getCustomerName(), req.getPhone(),
                req.getTripType(),     req.getPickup(),
                req.getDropLocation(), req.getPickupTime(),
                req.getCarType()
        );

        if (!errors.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));
        }

        // Build and save the booking
        Booking booking = new Booking();
        booking.setCustomerName(req.getCustomerName().trim());
        booking.setPhone(req.getPhone().trim());
        booking.setTripType(req.getTripType().toUpperCase());
        booking.setPickup(req.getPickup().trim());
        booking.setDropLocation(req.getDropLocation().trim());
        booking.setPickupTime(LocalDateTime.parse(req.getPickupTime()));
        booking.setCarType(req.getCarType().toUpperCase());
        booking.setSource(req.getSource().toUpperCase());
        booking.setStatus("ACCEPTED");   // owner-added bookings skip REQUESTED
        booking.setReference(publicBookingRepo.generateReference());

        publicBookingRepo.save(booking);

        return ResponseEntity.ok(Map.of("reference", booking.getReference()));
    }

    // PATCH /api/admin/bookings/{id}/status  — body: { "status": "ACCEPTED" }
    @PatchMapping("/bookings/{id}/status")
    public ResponseEntity<Map<String, String>> changeStatus(
            @PathVariable long id,
            @RequestBody Map<String, String> body) {

        String newStatus = body.get("status");
        if (newStatus == null || newStatus.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "status field is required."));
        newStatus = newStatus.toUpperCase();

        Booking booking = bookingRepo.findById(id);
        if (booking == null)
            return ResponseEntity.status(404).body(Map.of("error", "Booking not found."));

        if (!StatusTransition.canTransition(booking.getStatus(), newStatus))
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Invalid status transition: " + booking.getStatus() + " → " + newStatus));

        bookingRepo.updateStatus(id, newStatus);
        return ResponseEntity.ok(Map.of("status", newStatus));
    }

    // PATCH /api/admin/bookings/{id}/assign
    // Runs inside a transaction with SELECT ... FOR UPDATE — see AssignmentService.
    @PatchMapping("/bookings/{id}/assign")
    public ResponseEntity<Map<String, String>> assign(
            @PathVariable long id,
            @RequestBody AssignRequest req) {
        try {
            assignmentService.assign(id, req);
            return ResponseEntity.ok(Map.of("status", "ASSIGNED"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    // PATCH /api/admin/bookings/{id}/payout
    // Owner sets driver payout, outstation bata, and toll/parking note.
    // Allowed on ASSIGNED or COMPLETED bookings.
    // All money parsed as BigDecimal — never double.
    @PatchMapping("/bookings/{id}/payout")
    public ResponseEntity<Map<String, String>> setPayout(
            @PathVariable long id,
            @RequestBody PayoutRequest req) {

        Booking booking = bookingRepo.findById(id);
        if (booking == null)
            return ResponseEntity.status(404).body(Map.of("error", "Booking not found."));

        String status = booking.getStatus();
        if (!"ASSIGNED".equals(status) && !"COMPLETED".equals(status))
            return ResponseEntity.badRequest().body(Map.of(
                "error", "Payout can only be set on ASSIGNED or COMPLETED bookings."));

        // Validate and parse driverPayout (required)
        List<String> errors = new ArrayList<>();
        BigDecimal driverPayout  = parseMoney(req.getDriverPayout(),   "Driver payout", true,  errors);
        BigDecimal outstationBata = parseMoney(req.getOutstationBata(), "Outstation bata", false, errors);

        // Validate note length
        String note = req.getTollParkingNote();
        if (note != null && note.length() > 255)
            errors.add("Note must be 255 characters or fewer.");

        if (!errors.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("error", String.join(" ", errors)));

        bookingRepo.updatePayout(id, driverPayout, outstationBata,
                                 note != null && note.isBlank() ? null : note);
        return ResponseEntity.ok(Map.of("message", "Payout saved."));
    }

    // Parse a money string to BigDecimal.
    // required=true means a null/blank value is an error.
    // Never uses Double.parseDouble.
    private BigDecimal parseMoney(String raw, String label, boolean required, List<String> errors) {
        if (raw == null || raw.isBlank()) {
            if (required) errors.add(label + " is required.");
            return null;
        }
        try {
            BigDecimal v = new BigDecimal(raw.trim());
            if (v.compareTo(BigDecimal.ZERO) < 0)
                errors.add(label + " cannot be negative.");
            return v;
        } catch (NumberFormatException e) {
            errors.add(label + " must be a valid number.");
            return null;
        }
    }

    // GET /api/admin/bookings/{id}/whatsapp    // Returns pre-filled WhatsApp message text for both driver and customer.
    @GetMapping("/bookings/{id}/whatsapp")
    public ResponseEntity<Map<String, String>> whatsappMessages(@PathVariable long id) {
        Booking b = bookingRepo.findById(id);
        if (b == null)
            return ResponseEntity.status(404).body(Map.of("error", "Booking not found."));
        if (b.getDriverId() == null)
            return ResponseEntity.badRequest().body(Map.of("error", "No driver assigned yet."));

        Driver  driver  = driverRepo.findById(b.getDriverId());
        Vehicle vehicle = vehicleRepo.findById(b.getVehicleId());

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        String pickupFmt = b.getPickupTime() != null ? b.getPickupTime().format(fmt) : "—";

        String toDriver = String.join("\n",
            "New Trip Assignment",
            "Booking: "     + b.getReference(),
            "Customer: "    + b.getCustomerName(),
            "Phone: "       + b.getPhone(),
            "Pickup: "      + b.getPickup(),
            "Drop: "        + b.getDropLocation(),
            "Date & Time: " + pickupFmt,
            "Car: "         + vehicle.getNumber() + " (" + vehicle.getModel() + ")"
        );

        String toCustomer = String.join("\n",
            "Your Trip is Confirmed",
            "Booking: "      + b.getReference(),
            "Driver: "       + driver.getName(),
            "Driver Phone: " + driver.getPhone(),
            "Vehicle: "      + vehicle.getNumber() + " (" + vehicle.getModel() + ")",
            "Pickup: "       + pickupFmt
        );

        return ResponseEntity.ok(Map.of(
            "driverPhone",   driver.getPhone(),
            "customerPhone", b.getPhone(),
            "toDriver",      toDriver,
            "toCustomer",    toCustomer
        ));
    }

    // GET /api/admin/drivers/active — active drivers for the assign dropdown
    @GetMapping("/drivers/active")
    public List<Driver> activeDrivers() {
        return driverRepo.findAll().stream()
                .filter(Driver::isActive)
                .toList();
    }

    // GET /api/admin/vehicles/active?carType=SEDAN — active vehicles matching the booking car type
    @GetMapping("/vehicles/active")
    public List<Vehicle> activeVehicles(@RequestParam(required = false) String carType) {
        return vehicleRepo.findAll().stream()
                .filter(Vehicle::isActive)
                .filter(v -> carType == null || carType.isBlank()
                             || v.getCarType().equalsIgnoreCase(carType))
                .toList();
    }
}
