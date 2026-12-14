// completion-correction.js — fill missing completion details on older completed bookings

(function () {
    "use strict";

    let currentBooking = null;
    const panel = document.createElement("div");
    panel.id = "completionCorrectionPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>Record Missing Trip Details — <span id="correctionReference"></span></h3>
        <p>Only missing completion details can be added. Existing fare and payout values cannot be changed here.</p>
        <div class="form-row">
            <div class="form-group" id="correctionFareGroup"></div>
            <div class="form-group" id="correctionPayoutGroup"></div>
            <div class="form-group">
                <label for="correctionEndTime">Actual End Time *</label>
                <input type="datetime-local" id="correctionEndTime" required />
            </div>
            <div class="form-group">
                <label for="correctionExtraCustomer">Extra Customer Charge ₹ *</label>
                <input type="number" id="correctionExtraCustomer" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group">
                <label for="correctionExtraDriver">Extra Driver Pay ₹ *</label>
                <input type="number" id="correctionExtraDriver" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group">
                <label for="correctionToll">Toll ₹ *</label>
                <input type="number" id="correctionToll" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group">
                <label for="correctionParking">Parking ₹ *</label>
                <input type="number" id="correctionParking" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group" id="correctionBataGroup">
                <label for="correctionBataDays">Outstation Bata Days *</label>
                <input type="number" id="correctionBataDays" min="0" step="1" value="0" required />
            </div>
        </div>
        <div class="form-group">
            <label for="correctionReason">Reason for correction *</label>
            <textarea id="correctionReason" maxlength="500" required></textarea>
        </div>
        <div class="form-error" id="correctionError" role="status"></div>
        <div class="form-actions">
            <button class="btn-primary-sm" id="correctionSave">Save audited details</button>
            <button class="btn-cancel-sm" id="correctionCancel">Close</button>
        </div>
    `;

    const tableSection = document.querySelector("#tab-bookings .table-section");
    tableSection.parentNode.insertBefore(panel, tableSection);
    document.getElementById("correctionCancel").addEventListener("click", closePanel);
    document.getElementById("correctionSave").addEventListener("click", submit);

    window.openCompletionCorrection = function (booking) {
        currentBooking = booking;
        document.getElementById("correctionReference").textContent = booking.reference;
        const error = document.getElementById("correctionError");
        error.textContent = "";
        document.getElementById("correctionReason").value = "";
        document.getElementById("correctionExtraCustomer").value = "0";
        document.getElementById("correctionExtraDriver").value = "0";
        document.getElementById("correctionToll").value = "0";
        document.getElementById("correctionParking").value = "0";
        document.getElementById("correctionBataDays").value = "0";
        renderMoneyField("correctionFareGroup", "correctionAgreedFare",
            "Agreed Fare ₹ *", booking.agreedFare);
        renderMoneyField("correctionPayoutGroup", "correctionDriverPayout",
            "Driver Payout ₹ *", booking.driverPayout);

        const endTime = document.getElementById("correctionEndTime");
        const latestEnd = new Date();
        latestEnd.setSeconds(0, 0);
        endTime.max = localDateTimeValue(latestEnd);
        const pickup = booking.pickupTime ? new Date(booking.pickupTime) : null;
        if (pickup && !Number.isNaN(pickup.getTime())) {
            pickup.setSeconds(0, 0);
            pickup.setMinutes(pickup.getMinutes() + 1);
            endTime.min = localDateTimeValue(pickup);
        } else {
            endTime.min = "";
        }
        const validPickup = pickup && !Number.isNaN(pickup.getTime());
        const pickupHasPassed = validPickup && pickup <= latestEnd;
        const saveButton = document.getElementById("correctionSave");
        saveButton.disabled = !pickupHasPassed;
        if (!validPickup) {
            endTime.value = "";
            error.textContent = "Pickup time is unavailable; this booking cannot be corrected.";
        } else if (pickupHasPassed) {
            endTime.value = endTime.max;
        } else {
            endTime.value = "";
            error.textContent = "The pickup time has not passed yet. Completion details can be added afterward.";
        }
        document.getElementById("correctionBataGroup").style.display =
            String(booking.tripType).toUpperCase() === "OUTSTATION" ? "" : "none";
        panel.style.display = "block";
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };

    window.showCompletionAudit = function (bookingId) {
        fetch(`/api/admin/bookings/${bookingId}/completion-corrections`,
            { credentials: "same-origin" })
            .then(function (response) {
                if (response.status === 401 || response.status === 403) {
                    window.location.href = "/admin/login";
                    return null;
                }
                return response.json().then(data => ({ ok: response.ok, data }));
            })
            .then(function (result) {
                if (!result) return;
                if (!result.ok) throw new Error(result.data.error || "Could not load completion audit.");
                window.alert(result.data.length
                    ? JSON.stringify(result.data, null, 2)
                    : "No completion corrections recorded.");
            })
            .catch(function (error) {
                window.alert(error.message || "Could not load completion audit.");
            });
    };

    function renderMoneyField(groupId, fieldId, labelText, value) {
        const group = document.getElementById(groupId);
        group.replaceChildren();
        const label = document.createElement("label");
        label.htmlFor = fieldId;
        label.textContent = labelText;
        const input = document.createElement("input");
        input.id = fieldId;
        input.type = "number";
        input.min = "0";
        input.step = "0.01";
        input.required = value == null;
        input.readOnly = value != null;
        input.value = value == null ? "" : String(value);
        group.append(label, input);
    }

    function submit() {
        const error = document.getElementById("correctionError");
        error.textContent = "";
        if (!currentBooking) return;
        if (!window._csrf) {
            error.textContent = "CSRF token not ready. Please refresh.";
            return;
        }

        const body = {
            agreedFare: document.getElementById("correctionAgreedFare").value.trim(),
            driverPayout: document.getElementById("correctionDriverPayout").value.trim(),
            actualEndTime: document.getElementById("correctionEndTime").value,
            extraCustomerCharge: document.getElementById("correctionExtraCustomer").value.trim(),
            extraDriverPay: document.getElementById("correctionExtraDriver").value.trim(),
            toll: document.getElementById("correctionToll").value.trim(),
            parking: document.getElementById("correctionParking").value.trim(),
            outstationBataDays: document.getElementById("correctionBataDays").value.trim(),
            reason: document.getElementById("correctionReason").value.trim()
        };
        if (!body.actualEndTime || !body.reason) {
            error.textContent = "Actual end time and correction reason are required.";
            return;
        }
        const enteredEndTime = new Date(body.actualEndTime);
        const pickupTime = new Date(currentBooking.pickupTime);
        if (enteredEndTime <= pickupTime) {
            error.textContent = "Actual end time must be after the pickup time.";
            return;
        }
        if (enteredEndTime > new Date()) {
            error.textContent = "Actual end time cannot be in the future.";
            return;
        }

        fetch(`/api/admin/bookings/${currentBooking.id}/completion-corrections`, {
            method: "POST",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify(body)
        })
            .then(function (response) {
                if (response.status === 401 || response.status === 403) {
                    window.location.href = "/admin/login";
                    return null;
                }
                return response.json().then(data => ({ ok: response.ok, data }));
            })
            .then(function (result) {
                if (!result) return;
                if (!result.ok) {
                    error.textContent = result.data.error || "Could not record completion details.";
                    return;
                }
                error.textContent = result.data.message + " Final bill: ₹ "
                    + result.data.finalBill + " · Commission: ₹ " + result.data.commission;
                setTimeout(function () {
                    closePanel();
                    if (typeof window.reloadBookings === "function") window.reloadBookings();
                }, 1200);
            })
            .catch(function () {
                error.textContent = "Network error. Please try again.";
            });
    }

    function closePanel() {
        panel.style.display = "none";
        currentBooking = null;
    }

    function localDateTimeValue(date) {
        return new Date(date.getTime() - date.getTimezoneOffset() * 60000)
            .toISOString().slice(0, 16);
    }
})();
