// completion.js — owner completes an assigned trip and records its final charges

(function () {
    "use strict";

    let currentBooking = null;

    const panel = document.createElement("div");
    panel.id = "completionPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>Complete Trip — <span id="completionRef"></span></h3>
        <p class="rate-formula-hint">
            Final bill = agreed fare + extra charge + toll + parking + bata.
            Commission excludes toll, parking and bata.
        </p>
        <div class="form-row">
            <div class="form-group" id="completionFareGroup"></div>
            <div class="form-group">
                <label for="completionEndTime">Actual End Time *</label>
                <input type="datetime-local" id="completionEndTime" required />
            </div>
            <div class="form-group">
                <label for="completionExtraCustomer">Extra Customer Charge ₹ *</label>
                <input type="number" id="completionExtraCustomer" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group">
                <label for="completionExtraDriver">Extra Driver Pay ₹ *</label>
                <input type="number" id="completionExtraDriver" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group">
                <label for="completionToll">Toll ₹ *</label>
                <input type="number" id="completionToll" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group">
                <label for="completionParking">Parking ₹ *</label>
                <input type="number" id="completionParking" min="0" step="0.01" value="0" required />
            </div>
            <div class="form-group" id="completionBataGroup">
                <label for="completionBataDays">Outstation Bata Days *</label>
                <input type="number" id="completionBataDays" min="0" step="1" value="0" required />
            </div>
        </div>
        <div class="form-error" id="completionError"></div>
        <div class="form-actions">
            <button class="btn-primary-sm" id="completionSaveBtn">Complete Trip</button>
            <button class="btn-cancel-sm" id="completionCancelBtn">Cancel</button>
        </div>
    `;

    const tableSection = document.querySelector("#tab-bookings .table-section");
    tableSection.parentNode.insertBefore(panel, tableSection);

    document.getElementById("completionCancelBtn").addEventListener("click", closePanel);
    document.getElementById("completionSaveBtn").addEventListener("click", submitCompletion);

    window.openCompletionPanel = function (booking) {
        currentBooking = booking;
        document.getElementById("completionRef").textContent = booking.reference;
        const error = document.getElementById("completionError");
        error.textContent = "";
        error.style.color = "";
        document.getElementById("completionExtraCustomer").value = "0";
        document.getElementById("completionExtraDriver").value = "0";
        document.getElementById("completionToll").value = "0";
        document.getElementById("completionParking").value = "0";

        const fareGroup = document.getElementById("completionFareGroup");
        fareGroup.replaceChildren();
        const fareLabel = document.createElement("label");
        const fareInput = document.createElement("input");
        fareLabel.htmlFor = "completionAgreedFare";
        fareLabel.textContent = booking.agreedFare == null ? "Agreed Fare ₹ *" : "Agreed Fare ₹";
        fareInput.id = "completionAgreedFare";
        fareInput.type = "number";
        fareInput.min = "0";
        fareInput.step = "0.01";
        fareInput.value = booking.agreedFare == null ? "" : String(booking.agreedFare);
        fareInput.required = booking.agreedFare == null;
        fareInput.readOnly = booking.agreedFare != null;
        fareGroup.append(fareLabel, fareInput);

        const endTime = document.getElementById("completionEndTime");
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

        const outstation = String(booking.tripType).toUpperCase() === "OUTSTATION";
        document.getElementById("completionBataGroup").style.display = outstation ? "" : "none";
        document.getElementById("completionBataDays").value = "0";
        const saveButton = document.getElementById("completionSaveBtn");
        const validPickup = pickup && !Number.isNaN(pickup.getTime());
        const pickupHasPassed = validPickup && pickup <= latestEnd;
        saveButton.disabled = !pickupHasPassed;
        if (!validPickup) {
            endTime.value = "";
            error.textContent = "Pickup time is unavailable; this booking cannot be completed.";
        } else if (pickupHasPassed) {
            endTime.value = endTime.max;
        } else {
            endTime.value = "";
            error.textContent = "The pickup time has not passed yet. Completion is available afterward.";
        }

        panel.style.display = "block";
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };

    function closePanel() {
        panel.style.display = "none";
        currentBooking = null;
    }

    function submitCompletion() {
        const error = document.getElementById("completionError");
        error.textContent = "";
        if (!currentBooking) return;
        if (!window._csrf) {
            error.textContent = "CSRF token not ready. Please refresh.";
            return;
        }

        const body = {
            actualEndTime: document.getElementById("completionEndTime").value,
            extraCustomerCharge: document.getElementById("completionExtraCustomer").value.trim(),
            extraDriverPay: document.getElementById("completionExtraDriver").value.trim(),
            toll: document.getElementById("completionToll").value.trim(),
            parking: document.getElementById("completionParking").value.trim(),
            outstationBataDays: document.getElementById("completionBataDays").value.trim()
        };
        if (currentBooking.agreedFare == null) {
            body.agreedFare = document.getElementById("completionAgreedFare").value.trim();
        }
        if (!body.actualEndTime) {
            error.textContent = "Actual end time is required.";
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
        if (currentBooking.agreedFare == null && !body.agreedFare) {
            error.textContent = "Agreed fare is required.";
            return;
        }

        const saveButton = document.getElementById("completionSaveBtn");
        saveButton.disabled = true;
        saveButton.textContent = "Completing…";
        fetch(`/api/admin/bookings/${currentBooking.id}/complete`, {
            method: "PATCH",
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
            if (result.ok) {
                error.textContent = "Completed. Final bill: ₹ " + result.data.finalBill
                    + " · Commission: ₹ " + result.data.commission;
                error.style.color = "#155724";
                setTimeout(function () {
                    closePanel();
                    error.style.color = "";
                    if (typeof window.reloadBookings === "function") window.reloadBookings();
                }, 1000);
            } else {
                error.textContent = result.data.error || "Completion failed.";
            }
        })
        .catch(function () {
            error.textContent = "Network error. Please try again.";
        })
        .finally(function () {
            saveButton.disabled = false;
            saveButton.textContent = "Complete Trip";
        });
    }

    function localDateTimeValue(date) {
        return new Date(date.getTime() - date.getTimezoneOffset() * 60000)
            .toISOString().slice(0, 16);
    }
})();
