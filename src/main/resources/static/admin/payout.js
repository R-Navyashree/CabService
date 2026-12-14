// payout.js — owner sets driver payout, outstation bata, and toll/parking note

(function () {
    "use strict";

    let currentBooking = null;

    // Build the panel once and insert before the table section
    const panel = document.createElement("div");
    panel.id = "payoutPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>Set Driver Payout — <span id="payoutRef"></span></h3>
        <p class="rate-formula-hint">
            Before completion, commission = agreed fare − driver pay.
            After completion, extra customer charge and extra driver pay are included.
            Bata, toll, and parking are pass-throughs, excluded from commission.
        </p>
        <div class="form-row">
            <div class="form-group">
                <label>Agreed Fare ₹</label>
                <input type="text" id="payoutAgreed" readonly
                       style="background:#f8f9ff;color:#666;" />
            </div>
            <div class="form-group">
                <label>Driver Pay ₹ *</label>
                <input type="number" id="payoutDriverPay" min="0" step="0.01"
                       placeholder="e.g. 600.00" />
            </div>
            <div class="form-group">
                <label>Outstation Bata ₹</label>
                <input type="number" id="payoutBata" min="0" step="0.01"
                       placeholder="optional" />
            </div>
            <div class="form-group" style="flex:2;">
                <label>Toll &amp; Parking Note</label>
                <input type="text" id="payoutNote" maxlength="255"
                       placeholder="e.g. Toll extra ₹120, parking ₹50" />
            </div>
        </div>
        <div id="payoutCommissionPreview" class="rate-formula-hint" style="font-weight:600;"></div>
        <div class="form-error" id="payoutError"></div>
        <div class="form-actions">
            <button class="btn-primary-sm" id="payoutSaveBtn">Save Payout</button>
            <button class="btn-cancel-sm"  id="payoutCancelBtn">Cancel</button>
        </div>
    `;

    const tableSection = document.querySelector("#tab-bookings .table-section");
    tableSection.parentNode.insertBefore(panel, tableSection);

    document.getElementById("payoutCancelBtn").addEventListener("click", closePanel);
    document.getElementById("payoutSaveBtn").addEventListener("click",   submitPayout);

    // Called by dashboard.js when the ₹ Payout button is clicked
    window.openPayoutPanel = function (booking) {
        currentBooking = booking;
        document.getElementById("payoutRef").textContent    = booking.reference;
        document.getElementById("payoutError").textContent  = "";
        document.getElementById("payoutAgreed").value       = booking.agreedFare   != null ? booking.agreedFare   : "—";
        document.getElementById("payoutDriverPay").value    = booking.driverPayout != null ? booking.driverPayout : "";
        document.getElementById("payoutBata").value         = booking.outstationBata != null ? booking.outstationBata : "";
        document.getElementById("payoutNote").value         = booking.tollParkingNote || "";
        const commission = document.getElementById("payoutCommissionPreview");
        commission.textContent = booking.commission != null
            ? "Commission: ₹ " + booking.commission
            : "Commission will be shown after an agreed fare and payout are set.";
        panel.style.display = "block";
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };

    function closePanel() {
        panel.style.display = "none";
        currentBooking = null;
        document.getElementById("payoutCommissionPreview").textContent = "";
    }

    function submitPayout() {
        const errEl = document.getElementById("payoutError");
        errEl.textContent = "";

        if (!window._csrf) { errEl.textContent = "CSRF token not ready. Please refresh."; return; }

        const driverPay = document.getElementById("payoutDriverPay").value.trim();
        const bata      = document.getElementById("payoutBata").value.trim();
        const note      = document.getElementById("payoutNote").value.trim();

        if (!driverPay) { errEl.textContent = "Driver pay is required."; return; }

        const saveBtn = document.getElementById("payoutSaveBtn");
        saveBtn.disabled = true;
        saveBtn.textContent = "Saving…";

        fetch(`/api/admin/bookings/${currentBooking.id}/payout`, {
            method: "PATCH",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify({
                driverPayout:    driverPay,
                outstationBata:  bata  || null,
                tollParkingNote: note  || null
            })
        })
        .then(function (r) {
            if (r.status === 401 || r.status === 403) { window.location.href = "/admin/login"; return null; }
            return r.json().then(data => ({ ok: r.ok, data }));
        })
        .then(function (result) {
            saveBtn.disabled    = false;
            saveBtn.textContent = "Save Payout";
            if (!result) return;
            if (result.ok) {
                // Show the server's authoritative commission before closing
                const preview = document.getElementById("payoutCommissionPreview");
                if (result.data.commission != null) {
                    preview.textContent = result.data.finalBill != null
                        ? "Saved. Final bill: ₹ " + result.data.finalBill
                            + " · Commission: ₹ " + result.data.commission
                        : "Saved. Commission: ₹ " + result.data.commission;
                } else {
                    preview.textContent = "Payout saved. Commission is unavailable until an agreed fare is set.";
                }
                setTimeout(function () {
                    closePanel();
                    if (typeof window.reloadBookings === "function") window.reloadBookings();
                }, 800);
            } else {
                errEl.textContent = result.data.error || "Save failed.";
            }
        })
        .catch(function () {
            saveBtn.disabled    = false;
            saveBtn.textContent = "Save Payout";
            errEl.textContent   = "Network error. Please try again.";
        });
    }

})();
