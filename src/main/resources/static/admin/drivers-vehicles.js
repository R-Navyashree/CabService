// drivers-vehicles.js — manage the unified driver and vehicle directory

(function () {
    "use strict";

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

    const driverForm = document.getElementById("driverForm");
    const driverFormTitle = document.getElementById("driverFormTitle");
    const driverEditId = document.getElementById("driverEditId");
    const driverName = document.getElementById("driverName");
    const driverPhone = document.getElementById("driverPhone");
    const driverVehicleNumber = document.getElementById("driverVehicleNumber");
    const driverVehicleModel = document.getElementById("driverVehicleModel");
    const driverActive = document.getElementById("driverActive");
    const driverActiveGroup = document.getElementById("driverActiveGroup");
    const driverFormError = document.getElementById("driverFormError");
    const driversLoading = document.getElementById("driversLoading");
    const driversTable = document.getElementById("driversTable");
    const driversBody = document.getElementById("driversBody");

    document.querySelector('[data-tab="drivers"]').addEventListener("click", loadDrivers);
    document.getElementById("addDriverBtn").addEventListener("click", function () {
        openDriverForm(null);
    });
    document.getElementById("driverSaveBtn").addEventListener("click", saveDriver);
    document.getElementById("driverCancelBtn").addEventListener("click", function () {
        driverForm.style.display = "none";
    });

    function loadDrivers() {
        driversLoading.textContent = "Loading drivers…";
        driversLoading.style.display = "block";
        driversTable.style.display = "none";
        driversBody.innerHTML = "";

        fetch("/api/admin/saved-drivers", { credentials: "same-origin" })
            .then(function (response) {
                if (!response.ok) throw new Error("Failed to load drivers.");
                return response.json();
            })
            .then(function (drivers) {
                if (drivers.length === 0) {
                    driversLoading.textContent = "No drivers yet. Add one above.";
                    return;
                }

                driversLoading.style.display = "none";
                driversTable.style.display = "table";
                driversBody.innerHTML = drivers.map(function (driver) {
                    const status = driver.active ? "Active" : "Inactive";
                    return `
                        <tr>
                            <td>${esc(driver.name)}</td>
                            <td>${esc(driver.phone)}</td>
                            <td>${esc(driver.vehicleNumber || "—")}</td>
                            <td>${esc(driver.vehicleModel || "—")}</td>
                            <td><span class="status-badge ${driver.active ? "status-assigned" : "status-cancelled"}">${status}</span></td>
                            <td><button class="action-btn btn-edit" data-phone="${esc(driver.phone)}">Edit</button>
                                <button class="action-btn btn-history" data-phone="${esc(driver.phone)}">History</button></td>
                        </tr>
                    `;
                }).join("");

                driversBody.querySelectorAll(".btn-edit").forEach(function (button) {
                    button.addEventListener("click", function () {
                        const driver = drivers.find(item => item.phone === button.dataset.phone);
                        if (driver) openDriverForm(driver);
                    });
                    driversBody.querySelectorAll(".btn-history").forEach(function (button) {
                        button.addEventListener("click", function () {
                            showHistory(button.dataset.phone);
                        });
                    });
                });
            })
            .catch(function () {
                driversLoading.textContent = "Failed to load drivers.";
            });
    }

    function openDriverForm(driver) {
        driverFormError.textContent = "";
        driverEditId.value = driver ? driver.phone : "";
        driverName.value = driver ? driver.name : "";
        driverPhone.value = driver ? driver.phone : "";
        driverVehicleNumber.value = driver ? (driver.vehicleNumber || "") : "";
        driverVehicleModel.value = driver ? (driver.vehicleModel || "") : "";
        driverActive.value = driver ? String(driver.active) : "true";
        driverActiveGroup.style.display = driver ? "block" : "none";
        driverFormTitle.textContent = driver ? "Edit Driver" : "Add Driver";
        driverForm.style.display = "block";
        driverName.focus();
    }

    function saveDriver() {
        driverFormError.textContent = "";
        const currentPhone = driverEditId.value;
        const body = {
            name: driverName.value.trim(),
            phone: driverPhone.value.trim(),
            vehicleNumber: driverVehicleNumber.value.trim(),
            vehicleModel: driverVehicleModel.value.trim(),
            active: driverActive.value === "true"
        };

        if (!body.name || !body.phone || !body.vehicleNumber || !body.vehicleModel) {
            driverFormError.textContent = "Name, phone, vehicle number and vehicle model are required.";
            return;
        }

        function showHistory(phone) {
            fetch(`/api/admin/saved-drivers/${encodeURIComponent(phone)}/history`,
                { credentials: "same-origin" })
                .then(response => response.json().then(data => ({ ok: response.ok, data })))
                .then(function (result) {
                    if (!result.ok) {
                        driverFormError.textContent = result.data.error || "Could not load driver history.";
                        return;
                    }
                    const history = result.data;
                    const summary = [
                        "Completed trips: " + history.completedTrips,
                        "Cancelled after assignment: " + history.cancelledAfterAssignment,
                        "Last trip date: " + (history.lastTripDate || "—"),
                        "",
                        "Owner note (max 500 characters):"
                    ].join("\n");
                    const note = window.prompt(summary, history.ownerNote || "");
                    if (note == null) return;
                    apiRequest("PUT", `/api/admin/saved-drivers/${encodeURIComponent(phone)}/note`,
                        { note: note })
                        .then(response => response.json().then(data => ({ ok: response.ok, data })))
                        .then(function (saved) {
                            if (!saved.ok) {
                                window.alert(saved.data.error || "Could not save driver note.");
                                return;
                            }
                            window.alert("Driver note saved.");
                        })
                        .catch(function () { window.alert("Could not save driver note."); });
                })
                .catch(function () { driverFormError.textContent = "Could not load driver history."; });
        }

        const url = currentPhone
            ? `/api/admin/saved-drivers/${encodeURIComponent(currentPhone)}`
            : "/api/admin/saved-drivers";
        const method = currentPhone ? "PUT" : "POST";

        apiRequest(method, url, body)
            .then(response => response.json().then(data => ({ ok: response.ok, data })))
            .then(function (result) {
                if (result.ok) {
                    driverForm.style.display = "none";
                    loadDrivers();
                } else {
                    driverFormError.textContent = result.data.error || "Save failed.";
                }
            })
            .catch(function () {
                driverFormError.textContent = "Network error.";
            });
    }

    function esc(value) {
        if (value == null) return "";
        return String(value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }
})();
