// drivers-vehicles.js — add/edit drivers and vehicles

(function () {
    "use strict";

    // Helper: send a JSON request with the CSRF header
    function apiRequest(method, url, body) {
        if (!window._csrf) return Promise.reject(new Error("CSRF token not ready."));
        return fetch(url, {
            method,
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify(body)
        });
    }

    // ================================================================
    // DRIVERS
    // ================================================================

    const driverForm        = document.getElementById("driverForm");
    const driverFormTitle   = document.getElementById("driverFormTitle");
    const driverEditId      = document.getElementById("driverEditId");
    const driverName        = document.getElementById("driverName");
    const driverPhone       = document.getElementById("driverPhone");
    const driverLicExpiry   = document.getElementById("driverLicenceExpiry");
    const driverActive      = document.getElementById("driverActive");
    const driverActiveGroup = document.getElementById("driverActiveGroup");
    const driverFormError   = document.getElementById("driverFormError");
    const driversLoading    = document.getElementById("driversLoading");
    const driversTable      = document.getElementById("driversTable");
    const driversBody       = document.getElementById("driversBody");

    // Load drivers when the tab is first shown
    document.querySelector('[data-tab="drivers"]').addEventListener("click", loadDrivers);

    document.getElementById("addDriverBtn").addEventListener("click", function () {
        openDriverForm(null);
    });

    document.getElementById("driverSaveBtn").addEventListener("click", saveDriver);
    document.getElementById("driverCancelBtn").addEventListener("click", function () {
        driverForm.style.display = "none";
    });

    function loadDrivers() {
        driversLoading.style.display = "block";
        driversTable.style.display   = "none";
        driversBody.innerHTML        = "";

        fetch("/api/admin/drivers", { credentials: "same-origin" })
            .then(r => r.json())
            .then(function (drivers) {
                driversLoading.style.display = "none";
                if (drivers.length === 0) {
                    driversLoading.textContent   = "No drivers yet. Add one above.";
                    driversLoading.style.display = "block";
                    return;
                }
                driversTable.style.display = "table";
                driversBody.innerHTML = drivers.map(d => `
                    <tr>
                        <td>${esc(d.name)}</td>
                        <td>${esc(d.phone)}</td>
                        <td>${esc(d.licenceExpiry || "—")}</td>
                        <td><span class="status-badge ${d.active ? 'status-assigned' : 'status-cancelled'}">${d.active ? "Yes" : "No"}</span></td>
                        <td><button class="action-btn btn-edit" data-id="${d.id}">Edit</button></td>
                    </tr>
                `).join("");

                driversBody.querySelectorAll(".btn-edit").forEach(btn => {
                    btn.addEventListener("click", function () {
                        const driver = drivers.find(d => d.id === parseInt(btn.dataset.id));
                        if (driver) openDriverForm(driver);
                    });
                });
            })
            .catch(function () {
                driversLoading.textContent = "Failed to load drivers.";
            });
    }

    function openDriverForm(driver) {
        driverFormError.textContent = "";
        driverEditId.value = driver ? driver.id : "";
        driverName.value   = driver ? driver.name : "";
        driverPhone.value  = driver ? driver.phone : "";
        driverLicExpiry.value = driver ? (driver.licenceExpiry || "") : "";
        driverActive.value = driver ? String(driver.active) : "true";

        // Show the active toggle only when editing an existing driver
        driverActiveGroup.style.display = driver ? "block" : "none";
        driverFormTitle.textContent = driver ? "Edit Driver" : "Add Driver";
        driverForm.style.display = "block";
        driverName.focus();
    }

    function saveDriver() {
        driverFormError.textContent = "";
        const id   = driverEditId.value;
        const body = {
            name:          driverName.value.trim(),
            phone:         driverPhone.value.trim(),
            licenceExpiry: driverLicExpiry.value,
            active:        driverActive.value
        };

        const req = id
            ? apiRequest("PUT",  `/api/admin/drivers/${id}`, body)
            : apiRequest("POST", "/api/admin/drivers",       body);

        req.then(r => r.json().then(data => ({ ok: r.ok, data })))
           .then(function (result) {
               if (result.ok) {
                   driverForm.style.display = "none";
                   loadDrivers();
               } else {
                   driverFormError.textContent = result.data.error || "Save failed.";
               }
           })
           .catch(function () { driverFormError.textContent = "Network error."; });
    }

    // ================================================================
    // VEHICLES
    // ================================================================

    const vehicleForm          = document.getElementById("vehicleForm");
    const vehicleFormTitle     = document.getElementById("vehicleFormTitle");
    const vehicleEditId        = document.getElementById("vehicleEditId");
    const vehicleNumber        = document.getElementById("vehicleNumber");
    const vehicleModel         = document.getElementById("vehicleModel");
    const vehicleCarType       = document.getElementById("vehicleCarType");
    const vehicleInsExpiry     = document.getElementById("vehicleInsuranceExpiry");
    const vehicleActive        = document.getElementById("vehicleActive");
    const vehicleActiveGroup   = document.getElementById("vehicleActiveGroup");
    const vehicleFormError     = document.getElementById("vehicleFormError");
    const vehiclesLoading      = document.getElementById("vehiclesLoading");
    const vehiclesTable        = document.getElementById("vehiclesTable");
    const vehiclesBody         = document.getElementById("vehiclesBody");

    document.querySelector('[data-tab="vehicles"]').addEventListener("click", loadVehicles);

    document.getElementById("addVehicleBtn").addEventListener("click", function () {
        openVehicleForm(null);
    });

    document.getElementById("vehicleSaveBtn").addEventListener("click", saveVehicle);
    document.getElementById("vehicleCancelBtn").addEventListener("click", function () {
        vehicleForm.style.display = "none";
    });

    function loadVehicles() {
        vehiclesLoading.style.display = "block";
        vehiclesTable.style.display   = "none";
        vehiclesBody.innerHTML        = "";

        fetch("/api/admin/vehicles", { credentials: "same-origin" })
            .then(r => r.json())
            .then(function (vehicles) {
                vehiclesLoading.style.display = "none";
                if (vehicles.length === 0) {
                    vehiclesLoading.textContent   = "No vehicles yet. Add one above.";
                    vehiclesLoading.style.display = "block";
                    return;
                }
                vehiclesTable.style.display = "table";
                vehiclesBody.innerHTML = vehicles.map(v => `
                    <tr>
                        <td class="ref-cell">${esc(v.number)}</td>
                        <td>${esc(v.model)}</td>
                        <td>${esc(v.carType)}</td>
                        <td>${esc(v.insuranceExpiry || "—")}</td>
                        <td><span class="status-badge ${v.active ? 'status-assigned' : 'status-cancelled'}">${v.active ? "Yes" : "No"}</span></td>
                        <td><button class="action-btn btn-edit" data-id="${v.id}">Edit</button></td>
                    </tr>
                `).join("");

                vehiclesBody.querySelectorAll(".btn-edit").forEach(btn => {
                    btn.addEventListener("click", function () {
                        const vehicle = vehicles.find(v => v.id === parseInt(btn.dataset.id));
                        if (vehicle) openVehicleForm(vehicle);
                    });
                });
            })
            .catch(function () {
                vehiclesLoading.textContent = "Failed to load vehicles.";
            });
    }

    function openVehicleForm(vehicle) {
        vehicleFormError.textContent = "";
        vehicleEditId.value          = vehicle ? vehicle.id : "";
        vehicleNumber.value          = vehicle ? vehicle.number : "";
        vehicleModel.value           = vehicle ? vehicle.model : "";
        vehicleCarType.value         = vehicle ? vehicle.carType : "";
        vehicleInsExpiry.value       = vehicle ? (vehicle.insuranceExpiry || "") : "";
        vehicleActive.value          = vehicle ? String(vehicle.active) : "true";

        vehicleActiveGroup.style.display = vehicle ? "block" : "none";
        vehicleFormTitle.textContent = vehicle ? "Edit Vehicle" : "Add Vehicle";
        vehicleForm.style.display = "block";
        vehicleNumber.focus();
    }

    function saveVehicle() {
        vehicleFormError.textContent = "";
        const id   = vehicleEditId.value;
        const body = {
            number:          vehicleNumber.value.trim(),
            model:           vehicleModel.value.trim(),
            carType:         vehicleCarType.value,
            insuranceExpiry: vehicleInsExpiry.value,
            active:          vehicleActive.value
        };

        const req = id
            ? apiRequest("PUT",  `/api/admin/vehicles/${id}`, body)
            : apiRequest("POST", "/api/admin/vehicles",       body);

        req.then(r => r.json().then(data => ({ ok: r.ok, data })))
           .then(function (result) {
               if (result.ok) {
                   vehicleForm.style.display = "none";
                   loadVehicles();
               } else {
                   vehicleFormError.textContent = result.data.error || "Save failed.";
               }
           })
           .catch(function () { vehicleFormError.textContent = "Network error."; });
    }

    // Escape HTML to prevent XSS
    function esc(str) {
        if (str == null) return "";
        return String(str)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }

})();
