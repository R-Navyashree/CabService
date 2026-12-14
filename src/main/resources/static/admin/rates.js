// rates.js — set and edit fare rates per car type + trip type

(function () {
    "use strict";

    const rateForm      = document.getElementById("rateForm");
    const rateFormTitle = document.getElementById("rateFormTitle");
    const rateFormError = document.getElementById("rateFormError");
    const ratesLoading  = document.getElementById("ratesLoading");
    const ratesTable    = document.getElementById("ratesTable");
    const ratesBody     = document.getElementById("ratesBody");

    // Load rates when the tab is first opened
    document.querySelector('[data-tab="rates"]').addEventListener("click", loadRates);

    document.getElementById("addRateBtn").addEventListener("click", function () {
        openForm(null);
    });

    document.getElementById("rateSaveBtn").addEventListener("click",   saveRate);
    document.getElementById("rateCancelBtn").addEventListener("click", function () {
        rateForm.style.display = "none";
    });

    function loadRates() {
        ratesLoading.style.display = "block";
        ratesLoading.textContent   = "Loading rates…";
        ratesTable.style.display   = "none";
        ratesBody.innerHTML        = "";

        fetch("/api/admin/rates", { credentials: "same-origin" })
            .then(r => r.json())
            .then(function (rates) {
                ratesLoading.style.display = "none";
                if (rates.length === 0) {
                    ratesLoading.textContent   = "No rates set yet. Click + Set Rate to add one.";
                    ratesLoading.style.display = "block";
                    return;
                }
                ratesTable.style.display = "table";
                ratesBody.innerHTML = rates.map(function (r) {
                    return `<tr>
                        <td>${esc(window.vehicleTypeLabel(r.carType))}</td>
                        <td>${esc(r.tripType.replace("_", " "))}</td>
                        <td>₹ ${esc(String(r.baseFare))}</td>
                        <td>₹ ${esc(String(r.perKmRate))}</td>
                        <td>₹ ${esc(String(r.minFare))}</td>
                        <td><button class="action-btn btn-edit" data-car="${esc(r.carType)}" data-trip="${esc(r.tripType)}" data-base="${esc(String(r.baseFare))}" data-perkm="${esc(String(r.perKmRate))}" data-min="${esc(String(r.minFare))}">Edit</button></td>
                    </tr>`;
                }).join("");

                ratesBody.querySelectorAll(".btn-edit").forEach(function (btn) {
                    btn.addEventListener("click", function () {
                        openForm({
                            carType:    btn.dataset.car,
                            tripType:   btn.dataset.trip,
                            baseFare:   btn.dataset.base,
                            perKmRate:  btn.dataset.perkm,
                            minFare:    btn.dataset.min
                        });
                    });
                });
            })
            .catch(function () {
                ratesLoading.textContent = "Failed to load rates.";
            });
    }

    function openForm(rate) {
        rateFormError.textContent = "";
        if (rate) {
            // Editing an existing rate — lock car/trip dropdowns so the upsert key stays correct
            document.getElementById("rateCarType").value  = rate.carType;
            document.getElementById("rateTripType").value = rate.tripType;
            document.getElementById("rateCarType").disabled  = true;
            document.getElementById("rateTripType").disabled = true;
            document.getElementById("rateBaseFare").value = rate.baseFare;
            document.getElementById("ratePerKm").value    = rate.perKmRate;
            document.getElementById("rateMinFare").value  = rate.minFare;
            rateFormTitle.textContent = "Edit Rate — " + window.vehicleTypeLabel(rate.carType) + " / " + rate.tripType.replace("_", " ");
        } else {
            document.getElementById("rateCarType").value  = "";
            document.getElementById("rateTripType").value = "";
            document.getElementById("rateCarType").disabled  = false;
            document.getElementById("rateTripType").disabled = false;
            document.getElementById("rateBaseFare").value = "";
            document.getElementById("ratePerKm").value    = "";
            document.getElementById("rateMinFare").value  = "";
            rateFormTitle.textContent = "Set Rate";
        }
        rateForm.style.display = "block";
        document.getElementById("rateBaseFare").focus();
    }

    function saveRate() {
        rateFormError.textContent = "";
        if (!window._csrf) { rateFormError.textContent = "CSRF token not ready. Please refresh."; return; }

        const body = {
            carType:    document.getElementById("rateCarType").value,
            tripType:   document.getElementById("rateTripType").value,
            baseFare:   document.getElementById("rateBaseFare").value.trim(),
            perKmRate:  document.getElementById("ratePerKm").value.trim(),
            minFare:    document.getElementById("rateMinFare").value.trim()
        };

        fetch("/api/admin/rates", {
            method: "POST",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify(body)
        })
        .then(r => r.json().then(data => ({ ok: r.ok, data })))
        .then(function (result) {
            if (result.ok) {
                // Re-enable dropdowns before hiding
                document.getElementById("rateCarType").disabled  = false;
                document.getElementById("rateTripType").disabled = false;
                rateForm.style.display = "none";
                loadRates();
            } else {
                rateFormError.textContent = result.data.error || "Save failed.";
            }
        })
        .catch(function () { rateFormError.textContent = "Network error."; });
    }

    function esc(str) {
        if (str == null) return "";
        return String(str)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }

})();
