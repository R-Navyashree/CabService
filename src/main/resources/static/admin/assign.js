// assign.js — collect per-trip driver/vehicle details, validate, submit

(function () {
    "use strict";

    let currentBooking = null; // the booking being assigned right now
    let savedDrivers = [];
    let selectedSavedDriver = null;
    let editingSavedVehicle = false;

    const panel = document.createElement("div");
    panel.id = "assignPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>Assign Driver &amp; Vehicle — <span id="assignRef"></span></h3>
        <div class="form-row">
            <div class="form-group">
                <label for="assignSavedDriver">Saved driver (optional)</label>
                <select id="assignSavedDriver">
                    <option value="">-- Enter trip details --</option>
                </select>
            </div>
            <div class="form-group">
                <label for="assignDriverName">Driver name *</label>
                <input type="text" id="assignDriverName" maxlength="100" />
            </div>
            <div class="form-group">
                <label for="assignDriverPhone">Driver phone *</label>
                <input type="tel" id="assignDriverPhone" maxlength="10" inputmode="numeric" />
            </div>
        </div>
        <div class="form-row">
            <div class="form-group">
                <label for="assignVehicleNumber">Vehicle number *</label>
                <input type="text" id="assignVehicleNumber" maxlength="20" />
            </div>
            <div class="form-group">
                <label for="assignVehicleModel">Vehicle model *</label>
                <input type="text" id="assignVehicleModel" maxlength="100" />
            </div>
            <div class="form-group" style="align-self:flex-end;">
                <label>
                    <input type="checkbox" id="assignSaveDriver" />
                    Save driver for reuse
                </label>
            </div>
            <div class="form-group" style="align-self:flex-end;">
                <button class="btn-filter" id="assignEditSavedVehicle" type="button" style="display:none;">
                    Edit saved driver's vehicle
                </button>
                <button class="btn-filter" id="assignSaveSavedVehicle" type="button" style="display:none;">
                    Save vehicle
                </button>
                <button class="btn-cancel-sm" id="assignCancelSavedVehicleEdit" type="button" style="display:none;">
                    Cancel edit
                </button>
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
    document.getElementById("assignSavedDriver").addEventListener("change", function () {
        const index = this.value;
        selectedSavedDriver = index === "" ? null : savedDrivers[Number(index)];
        editingSavedVehicle = false;
        document.getElementById("assignError").textContent = "";
        updateSavedDriverForm();
    });
    document.getElementById("assignEditSavedVehicle")
        .addEventListener("click", beginSavedVehicleEdit);
    document.getElementById("assignSaveSavedVehicle")
        .addEventListener("click", saveSavedVehicle);
    document.getElementById("assignCancelSavedVehicleEdit")
        .addEventListener("click", cancelSavedVehicleEdit);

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

    window.openAssignPanel = function (booking) {
        currentBooking = booking;
        document.getElementById("assignRef").textContent   = booking.reference;
        document.getElementById("assignError").textContent = "";
        document.getElementById("assignSavedDriver").value = "";
        selectedSavedDriver = null;
        editingSavedVehicle = false;
        document.getElementById("assignDriverName").value = "";
        document.getElementById("assignDriverPhone").value = "";
        document.getElementById("assignVehicleNumber").value = "";
        document.getElementById("assignVehicleModel").value = "";
        document.getElementById("assignSaveDriver").checked = false;
        updateSavedDriverForm();

        // Clear fare fields
        document.getElementById("assignDistance").value   = "";
        document.getElementById("assignSuggested").value  = "";
        document.getElementById("assignAgreedFare").value = "";

        loadSavedDrivers();

        panel.style.display = "block";
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };

    function closePanel() {
        panel.style.display = "none";
        currentBooking = null;
    }

    function loadSavedDrivers() {
        const select = document.getElementById("assignSavedDriver");
        select.innerHTML = "<option value=''>-- Enter trip details --</option>";
        savedDrivers = [];

        fetch("/api/admin/saved-drivers", { credentials: "same-origin" })
            .then(function (response) {
                if (!response.ok) throw new Error("Saved drivers could not be loaded.");
                return response.json();
            })
            .then(function (drivers) {
                savedDrivers = drivers.filter(driver => driver.active);
                savedDrivers.forEach(function (driver, index) {
                    const option = document.createElement("option");
                    option.value = String(index);
                    option.textContent = driver.name + " (" + driver.phone + ")" +
                        (driver.vehicleNumber ? " — " + driver.vehicleNumber : " — vehicle needed");
                    select.appendChild(option);
                });
            })
            .catch(function () {
                document.getElementById("assignError").textContent =
                    "Saved drivers could not be loaded. You can still enter driver details manually.";
            });
    }

    function updateSavedDriverForm() {
        const hasSavedDriver = selectedSavedDriver !== null;
        const driverName = document.getElementById("assignDriverName");
        const driverPhone = document.getElementById("assignDriverPhone");
        const vehicleNumber = document.getElementById("assignVehicleNumber");
        const vehicleModel = document.getElementById("assignVehicleModel");
        const saveDriver = document.getElementById("assignSaveDriver");
        const editButton = document.getElementById("assignEditSavedVehicle");
        const saveButton = document.getElementById("assignSaveSavedVehicle");
        const cancelButton = document.getElementById("assignCancelSavedVehicleEdit");
        const assignButton = document.getElementById("assignSaveBtn");

        if (hasSavedDriver) {
            driverName.value = selectedSavedDriver.name;
            driverPhone.value = selectedSavedDriver.phone;
            vehicleNumber.value = selectedSavedDriver.vehicleNumber || "";
            vehicleModel.value = selectedSavedDriver.vehicleModel || "";
        }

        driverName.disabled = hasSavedDriver;
        driverPhone.disabled = hasSavedDriver;
        vehicleNumber.disabled = hasSavedDriver && !editingSavedVehicle;
        vehicleModel.disabled = hasSavedDriver && !editingSavedVehicle;
        saveDriver.disabled = hasSavedDriver;
        saveDriver.checked = hasSavedDriver ? false : saveDriver.checked;

        editButton.style.display = hasSavedDriver && !editingSavedVehicle ? "" : "none";
        saveButton.style.display = hasSavedDriver && editingSavedVehicle ? "" : "none";
        cancelButton.style.display = hasSavedDriver && editingSavedVehicle ? "" : "none";
        if (hasSavedDriver && !editingSavedVehicle
                && (!selectedSavedDriver.vehicleNumber || !selectedSavedDriver.vehicleModel)) {
            document.getElementById("assignError").textContent =
                "This saved driver needs a vehicle. Edit the saved driver's vehicle before assigning.";
        }
        assignButton.disabled = editingSavedVehicle
            || (hasSavedDriver && (!selectedSavedDriver.vehicleNumber || !selectedSavedDriver.vehicleModel));
    }

    function beginSavedVehicleEdit() {
        if (!selectedSavedDriver) return;
        editingSavedVehicle = true;
        document.getElementById("assignError").textContent = "";
        updateSavedDriverForm();
    }

    function cancelSavedVehicleEdit() {
        editingSavedVehicle = false;
        document.getElementById("assignError").textContent = "";
        updateSavedDriverForm();
    }

    function saveSavedVehicle() {
        if (!selectedSavedDriver || !editingSavedVehicle) return;
        const errEl = document.getElementById("assignError");
        const vehicleNumber = document.getElementById("assignVehicleNumber").value.trim();
        const vehicleModel = document.getElementById("assignVehicleModel").value.trim();
        if (!vehicleNumber || !vehicleModel) {
            errEl.textContent = "Vehicle number and model are required.";
            return;
        }
        if (!window._csrf) {
            errEl.textContent = "CSRF token not ready. Please refresh.";
            return;
        }

        const saveButton = document.getElementById("assignSaveSavedVehicle");
        saveButton.disabled = true;
        saveButton.textContent = "Saving…";
        fetch(`/api/admin/saved-drivers/${encodeURIComponent(selectedSavedDriver.phone)}/vehicle`, {
            method: "PUT",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify({ vehicleNumber: vehicleNumber, vehicleModel: vehicleModel })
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
            saveButton.disabled = false;
            saveButton.textContent = "Save vehicle";
            if (!result.ok) {
                errEl.textContent = result.data.error || "Saved vehicle could not be updated.";
                return;
            }
            selectedSavedDriver = result.data;
            const index = savedDrivers.findIndex(driver => driver.phone === selectedSavedDriver.phone);
            if (index >= 0) {
                savedDrivers[index] = selectedSavedDriver;
                const option = document.querySelector(
                    `#assignSavedDriver option[value="${index}"]`);
                if (option) {
                    option.textContent = selectedSavedDriver.name + " (" + selectedSavedDriver.phone
                        + ") — " + selectedSavedDriver.vehicleNumber;
                }
            }
            editingSavedVehicle = false;
            errEl.textContent = "Saved vehicle updated.";
            updateSavedDriverForm();
        })
        .catch(function () {
            saveButton.disabled = false;
            saveButton.textContent = "Save vehicle";
            errEl.textContent = "Network error. Please try again.";
        });
    }

    function submitAssignment() {
        const errEl = document.getElementById("assignError");
        const driverName = document.getElementById("assignDriverName").value.trim();
        const driverPhone = document.getElementById("assignDriverPhone").value.trim();
        const vehicleNumber = document.getElementById("assignVehicleNumber").value.trim();
        const vehicleModel = document.getElementById("assignVehicleModel").value.trim();

        errEl.textContent = "";

        if (!driverName) { errEl.textContent = "Driver name is required."; return; }
        if (!selectedSavedDriver && !/^\d{10}$/.test(driverPhone)) {
            errEl.textContent = "Driver phone must be 10 digits."; return;
        }
        if (!vehicleNumber) { errEl.textContent = "Vehicle number is required."; return; }
        if (!vehicleModel) { errEl.textContent = "Vehicle model is required."; return; }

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
                driverName:      driverName,
                driverPhone:     driverPhone,
                vehicleNumber:   vehicleNumber,
                vehicleModel:    vehicleModel,
                savedDriverPhone: selectedSavedDriver ? selectedSavedDriver.phone : null,
                saveDriver:      !selectedSavedDriver && document.getElementById("assignSaveDriver").checked,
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

})();
