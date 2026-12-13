// assign.js — assignment form: load drivers/cars, validate, submit

(function () {
    "use strict";

    // The assign panel is built once and reused. It sits outside the table.
    let currentBooking = null; // the booking being assigned right now

    // Build the panel HTML once and append to the bookings tab
    const panel = document.createElement("div");
    panel.id = "assignPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>Assign Driver &amp; Car — <span id="assignRef"></span></h3>
        <div class="form-row">
            <div class="form-group">
                <label>Driver *</label>
                <select id="assignDriver"><option value="">Loading…</option></select>
            </div>
            <div class="form-group">
                <label>Vehicle *</label>
                <select id="assignVehicle"><option value="">Loading…</option></select>
            </div>
            <div class="form-group">
                <label>Expected End Time *</label>
                <input type="datetime-local" id="assignEndTime" />
            </div>
        </div>
        <div class="form-row">
            <div class="form-group">
                <label>Distance (km)</label>
                <input type="number" id="assignDistance" min="0.1" step="0.1" placeholder="e.g. 42.5" />
            </div>
            <div class="form-group" style="align-self:flex-end;">
                <button class="btn-filter" id="getEstimateBtn" type="button">Get Estimate</button>
            </div>
            <div class="form-group">
                <label>Suggested Fare ₹</label>
                <input type="text" id="assignSuggested" readonly placeholder="—" style="background:#f8f9ff;" />
            </div>
            <div class="form-group">
                <label>Agreed Fare ₹</label>
                <input type="number" id="assignAgreedFare" min="0" step="0.01" placeholder="e.g. 650.00" />
            </div>
        </div>
        <div class="form-error" id="assignError"></div>
        <div class="form-actions">
            <button class="btn-primary-sm" id="assignSaveBtn">Assign</button>
            <button class="btn-cancel-sm"  id="assignCancelBtn">Cancel</button>
        </div>
    `;

    // Insert the panel before the table section inside the bookings tab
    const tableSection = document.querySelector("#tab-bookings .table-section");
    tableSection.parentNode.insertBefore(panel, tableSection);

    document.getElementById("assignCancelBtn").addEventListener("click", closePanel);
    document.getElementById("assignSaveBtn").addEventListener("click", submitAssignment);

    // --- Get fare estimate ---
    document.getElementById("getEstimateBtn").addEventListener("click", function () {
        if (!currentBooking) return;
        const distance = document.getElementById("assignDistance").value.trim();
        const suggested = document.getElementById("assignSuggested");
        suggested.value = "…";

        if (!distance || isNaN(distance) || parseFloat(distance) <= 0) {
            suggested.value = "Enter a valid distance first.";
            return;
        }

        fetch(
            "/api/admin/bookings/fare-estimate" +
            "?carType=" + encodeURIComponent(currentBooking.carType) +
            "&tripType=" + encodeURIComponent(currentBooking.tripType) +
            "&distanceKm=" + encodeURIComponent(distance),
            { credentials: "same-origin" }
        )
        .then(r => r.json())
        .then(function (data) {
            if (data.error) {
                suggested.value = data.error;
            } else {
                suggested.value = data.suggestedFare;
                // Pre-fill agreed fare with the suggestion — owner can override
                const agreedInput = document.getElementById("assignAgreedFare");
                if (!agreedInput.value) {
                    agreedInput.value = data.suggestedFare;
                }
            }
        })
        .catch(function () { suggested.value = "Could not fetch estimate."; });
    });

    // Called by dashboard.js when the Assign button on a row is clicked
    window.openAssignPanel = function (booking) {
        currentBooking = booking;
        document.getElementById("assignRef").textContent   = booking.reference;
        document.getElementById("assignError").textContent = "";

        // Set minimum end time to the booking's pickup time
        const endInput = document.getElementById("assignEndTime");
        endInput.value = "";
        endInput.min   = booking.pickupTime
            ? booking.pickupTime.substring(0, 16)
            : "";

        // Clear fare fields
        document.getElementById("assignDistance").value   = "";
        document.getElementById("assignSuggested").value  = "";
        document.getElementById("assignAgreedFare").value = "";

        loadDrivers();
        loadVehicles(booking.carType);

        panel.style.display = "block";
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };

    function closePanel() {
        panel.style.display = "none";
        currentBooking = null;
    }

    function loadDrivers() {
        const sel = document.getElementById("assignDriver");
        sel.innerHTML = "<option value=''>Loading…</option>";

        fetch("/api/admin/drivers/active", { credentials: "same-origin" })
            .then(r => r.json())
            .then(function (drivers) {
                if (drivers.length === 0) {
                    sel.innerHTML = "<option value=''>No active drivers</option>";
                    return;
                }
                sel.innerHTML = "<option value=''>-- Select driver --</option>" +
                    drivers.map(d =>
                        `<option value="${d.id}">${esc(d.name)} (${esc(d.phone)})</option>`
                    ).join("");
            })
            .catch(function () {
                sel.innerHTML = "<option value=''>Failed to load</option>";
            });
    }

    function loadVehicles(carType) {
        const sel = document.getElementById("assignVehicle");
        sel.innerHTML = "<option value=''>Loading…</option>";

        fetch(`/api/admin/vehicles/active?carType=${encodeURIComponent(carType)}`,
              { credentials: "same-origin" })
            .then(r => r.json())
            .then(function (vehicles) {
                if (vehicles.length === 0) {
                    sel.innerHTML =
                        `<option value=''>No active ${esc(carType)} vehicles</option>`;
                    return;
                }
                sel.innerHTML = "<option value=''>-- Select vehicle --</option>" +
                    vehicles.map(v =>
                        `<option value="${v.id}">${esc(v.number)} — ${esc(v.model)}</option>`
                    ).join("");
            })
            .catch(function () {
                sel.innerHTML = "<option value=''>Failed to load</option>";
            });
    }

    function submitAssignment() {
        const errEl     = document.getElementById("assignError");
        const driverId  = document.getElementById("assignDriver").value;
        const vehicleId = document.getElementById("assignVehicle").value;
        const endTime   = document.getElementById("assignEndTime").value;

        errEl.textContent = "";

        if (!driverId)  { errEl.textContent = "Please select a driver.";  return; }
        if (!vehicleId) { errEl.textContent = "Please select a vehicle."; return; }
        if (!endTime)   { errEl.textContent = "Please set the expected end time."; return; }
        if (currentBooking && endTime <= currentBooking.pickupTime.substring(0, 16)) {
            errEl.textContent = "End time must be after pickup time.";
            return;
        }

        if (!window._csrf) { errEl.textContent = "CSRF token not ready. Please refresh."; return; }

        const saveBtn = document.getElementById("assignSaveBtn");
        saveBtn.disabled = true;
        saveBtn.textContent = "Assigning…";

        fetch(`/api/admin/bookings/${currentBooking.id}/assign`, {
            method: "PATCH",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify({
                driverId:        parseInt(driverId),
                vehicleId:       parseInt(vehicleId),
                expectedEndTime: endTime,
                distanceKm:      document.getElementById("assignDistance").value.trim()   || null,
                agreedFare:      document.getElementById("assignAgreedFare").value.trim() || null
            })
        })
        .then(function (r) {
            if (r.status === 401 || r.status === 403) {
                window.location.href = "/admin/login"; return null;
            }
            return r.json().then(data => ({ ok: r.ok, data }));
        })
        .then(function (result) {
            if (!result) return;
            saveBtn.disabled = false;
            saveBtn.textContent = "Assign";
            if (result.ok) {
                closePanel();
                // dashboard.js exposes this to reload the booking list
                if (typeof window.reloadBookings === "function") window.reloadBookings();
            } else {
                errEl.textContent = result.data.error || "Assignment failed.";
            }
        })
        .catch(function () {
            saveBtn.disabled = false;
            saveBtn.textContent = "Assign";
            errEl.textContent = "Network error. Please try again.";
        });
    }

    function esc(str) {
        if (str == null) return "";
        return String(str)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }

})();
