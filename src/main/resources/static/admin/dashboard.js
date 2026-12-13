// dashboard.js — booking list, status actions, tabs, CSRF

(function () {
    "use strict";

    // --- CSRF token (fetched once on load, reused for all state-changing requests) ---
    window._csrf = null;
    fetch("/api/admin/csrf", { credentials: "same-origin" })
        .then(r => r.json())
        .then(data => {
            window._csrf = data;
            document.getElementById("logoutCsrf").value = data.token;
        });

    // --- Tab switching ---
    document.querySelectorAll(".tab-btn").forEach(function (btn) {
        btn.addEventListener("click", function () {
            document.querySelectorAll(".tab-btn").forEach(b => b.classList.remove("active"));
            document.querySelectorAll(".tab-panel").forEach(p => p.style.display = "none");
            btn.classList.add("active");
            document.getElementById("tab-" + btn.dataset.tab).style.display = "block";
        });
    });

    // --- Element references ---
    const tbody      = document.getElementById("bookingsBody");
    const table      = document.getElementById("bookingsTable");
    const loadingMsg = document.getElementById("loadingMsg");
    const emptyMsg   = document.getElementById("emptyMsg");
    const summaryBar = document.getElementById("summaryBar");
    const actionMsg  = document.getElementById("actionMsg");

    const filterDate   = document.getElementById("filterDate");
    const filterStatus = document.getElementById("filterStatus");

    document.getElementById("applyFilter").addEventListener("click", loadBookings);
    document.getElementById("clearFilter").addEventListener("click", function () {
        filterDate.value = "";
        filterStatus.value = "";
        loadBookings();
    });

    // Exposed so assign.js can trigger a reload after a successful assignment
    window.reloadBookings = loadBookings;

    // --- Initial load ---
    loadBookings();

    // --- Fetch and render bookings ---
    function loadBookings() {
        showLoading();
        const params = new URLSearchParams();
        if (filterDate.value)   params.set("date",   filterDate.value);
        if (filterStatus.value) params.set("status", filterStatus.value);

        fetch("/api/admin/bookings" + (params.toString() ? "?" + params : ""), { credentials: "same-origin" })
            .then(function (r) {
                if (r.status === 401 || r.status === 403) { window.location.href = "/admin/login"; return null; }
                return r.json();
            })
            .then(function (bookings) {
                if (!bookings) return;
                renderTable(bookings);
                renderSummary(bookings);
            })
            .catch(function () {
                loadingMsg.textContent = "Failed to load bookings. Please refresh.";
            });
    }

    // --- Render table ---
    function renderTable(bookings) {
        loadingMsg.style.display = "none";
        if (bookings.length === 0) {
            table.style.display = "none";
            emptyMsg.style.display = "block";
            return;
        }
        emptyMsg.style.display = "none";
        table.style.display = "table";
        tbody.innerHTML = "";

        bookings.forEach(function (b) {
            const tr = document.createElement("tr");
            tr.innerHTML = `
                <td class="ref-cell">${esc(b.reference)}</td>
                <td>${esc(b.customerName)}</td>
                <td>${esc(b.phone)}</td>
                <td>${packageLabel(b.tripType)}</td>
                <td>${esc(b.pickup)}</td>
                <td>${esc(b.dropLocation)}</td>
                <td>${formatDt(b.pickupTime)}</td>
                <td>${esc(b.carType)}</td>
                <td>${esc(b.source)}</td>
                <td><span class="status-badge status-${b.status.toLowerCase()}">${esc(b.status)}</span></td>
                <td>${esc(b.driverName   || "—")}</td>
                <td>${esc(b.vehicleNumber || "—")}</td>
                <td>${b.distanceKm  != null ? esc(String(b.distanceKm))  : "—"}</td>
                <td>${b.agreedFare  != null ? "₹\u00A0" + esc(String(b.agreedFare)) : "—"}</td>
                <td>${b.driverPayout   != null ? "₹\u00A0" + esc(String(b.driverPayout))   : "—"}</td>
                <td>${b.outstationBata != null ? "₹\u00A0" + esc(String(b.outstationBata)) : "—"}</td>
                <td>${commission(b)}</td>
                <td>${esc(b.tollParkingNote || "—")}</td>
                <td class="action-cell">${buildActions(b)}</td>
            `;
            tbody.appendChild(tr);
        });

        // Attach button listeners after rows are in the DOM
        tbody.querySelectorAll(".action-btn[data-status]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                changeStatus(parseInt(btn.dataset.id), btn.dataset.status, btn.dataset.label);
            });
        });

        tbody.querySelectorAll(".btn-assign").forEach(function (btn) {
            btn.addEventListener("click", function () {
                // Find the booking object by id and open the assign panel
                const id = parseInt(btn.dataset.id);
                const booking = bookings.find(bk => bk.id === id);
                if (booking && typeof window.openAssignPanel === "function") {
                    window.openAssignPanel(booking);
                }
            });
        });

        tbody.querySelectorAll(".btn-whatsapp-driver, .btn-whatsapp-customer").forEach(function (btn) {
            btn.addEventListener("click", function () {
                openWhatsApp(parseInt(btn.dataset.id), btn.dataset.target);
            });
        });

        tbody.querySelectorAll(".btn-payout").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const id = parseInt(btn.dataset.id);
                const booking = bookings.find(bk => bk.id === id);
                if (booking && typeof window.openPayoutPanel === "function") {
                    window.openPayoutPanel(booking);
                }
            });
        });
    }

    // --- Build action buttons for a row ---
    function buildActions(b) {
        const parts = [];

        if (b.status === "REQUESTED") {
            parts.push(actionBtn(b.id, "ACCEPTED",  "Accept", "btn-accept"));
            parts.push(actionBtn(b.id, "REJECTED",  "Reject", "btn-reject"));
        }
        if (b.status === "ACCEPTED") {
            parts.push(actionBtn(b.id, "CANCELLED", "Cancel", "btn-cancel-action"));
            // Assign button opens the inline form — handled separately, no data-status
            parts.push(
                `<button class="action-btn btn-assign" data-id="${b.id}">Assign</button>`
            );
        }
        if (b.status === "ASSIGNED") {
            parts.push(actionBtn(b.id, "COMPLETED", "Complete", "btn-complete"));
            parts.push(actionBtn(b.id, "CANCELLED", "Cancel",   "btn-cancel-action"));
            parts.push(
                `<button class="action-btn btn-whatsapp-driver"   data-id="${b.id}" data-target="driver">📲 Driver</button>`
            );
            parts.push(
                `<button class="action-btn btn-whatsapp-customer" data-id="${b.id}" data-target="customer">📲 Customer</button>`
            );
            parts.push(
                `<button class="action-btn btn-payout" data-id="${b.id}">₹ Payout</button>`
            );
        }

        // Allow payout editing on completed trips too
        if (b.status === "COMPLETED") {
            parts.push(
                `<button class="action-btn btn-payout" data-id="${b.id}">₹ Payout</button>`
            );
        }

        return parts.length > 0 ? parts.join(" ") : "—";
    }

    function actionBtn(id, status, label, cls) {
        return `<button class="action-btn ${cls}"
                        data-id="${id}"
                        data-status="${status}"
                        data-label="${label}">${label}</button>`;
    }

    // --- Send status change ---
    function changeStatus(id, newStatus, label) {
        if (!window._csrf) { showActionMsg("CSRF token not ready. Please refresh.", "error"); return; }

        fetch(`/api/admin/bookings/${id}/status`, {
            method: "PATCH",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify({ status: newStatus })
        })
        .then(function (r) {
            if (r.status === 401 || r.status === 403) { window.location.href = "/admin/login"; return null; }
            return r.json().then(data => ({ ok: r.ok, data }));
        })
        .then(function (result) {
            if (!result) return;
            if (result.ok) {
                showActionMsg(`Booking marked as ${newStatus.toLowerCase()}.`, "success");
                loadBookings();
            } else {
                showActionMsg(result.data.error || "Action failed.", "error");
            }
        })
        .catch(function () { showActionMsg("Network error. Please try again.", "error"); });
    }

    // --- Open WhatsApp with pre-filled message ---
    function openWhatsApp(bookingId, target) {
        fetch(`/api/admin/bookings/${bookingId}/whatsapp`, { credentials: "same-origin" })
            .then(r => r.json())
            .then(function (data) {
                if (data.error) { showActionMsg(data.error, "error"); return; }
                const phone   = target === "driver" ? data.driverPhone   : data.customerPhone;
                const message = target === "driver" ? data.toDriver       : data.toCustomer;
                const url = "https://wa.me/91" + phone +
                            "?text=" + encodeURIComponent(message);
                window.open(url, "_blank");
            })
            .catch(function () { showActionMsg("Could not load WhatsApp message.", "error"); });
    }

    // Commission = agreed_fare − driver_payout − outstation_bata
    // Shown only when all three values are present.
    function commission(b) {
        if (b.agreedFare == null || b.driverPayout == null) return "—";
        const bata = b.outstationBata != null ? parseFloat(b.outstationBata) : 0;
        const comm = parseFloat(b.agreedFare) - parseFloat(b.driverPayout) - bata;
        return "₹\u00A0" + comm.toFixed(2);
    }

    // --- Summary chips ---
    function renderSummary(bookings) {
        const counts = {};
        bookings.forEach(b => { counts[b.status] = (counts[b.status] || 0) + 1; });
        const order = ["REQUESTED","ACCEPTED","ASSIGNED","COMPLETED","CANCELLED","REJECTED"];
        summaryBar.innerHTML = order
            .filter(s => counts[s])
            .map(s => `<span class="summary-chip status-${s.toLowerCase()}">${s} <strong>${counts[s]}</strong></span>`)
            .join("");
    }

    // --- Action feedback ---
    function showActionMsg(text, type) {
        actionMsg.textContent = text;
        actionMsg.className   = "action-msg action-msg-" + type;
        actionMsg.style.display = "block";
        setTimeout(() => { actionMsg.style.display = "none"; }, 4000);
    }

    function showLoading() {
        loadingMsg.style.display = "block";
        loadingMsg.textContent   = "Loading bookings…";
        table.style.display      = "none";
        emptyMsg.style.display   = "none";
        tbody.innerHTML          = "";
        summaryBar.innerHTML     = "";
    }

    function esc(str) {
        if (str == null) return "";
        return String(str)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;");
    }

    function formatDt(isoString) {
        if (!isoString) return "—";
        const d = new Date(isoString);
        return d.toLocaleString("en-IN", {
            day: "2-digit", month: "short", year: "numeric",
            hour: "2-digit", minute: "2-digit", hour12: false
        });
    }

    // Package label map — stored value → human label
    const PACKAGE_LABELS = {
        "4HR":              "4 Hr Package",
        "8HR":              "8 Hr Package",
        "SHORT_DROP":       "Short Drop",
        "OUTSTATION":       "Outstation",
        "LOCAL":            "Local",
        "AIRPORT_TRANSFER": "Airport Transfer"
    };
    function packageLabel(code) {
        return PACKAGE_LABELS[code] || esc(code);
    }

    // ================================================================
    // Add Booking form (owner adds a CALL or WHATSAPP booking)
    // ================================================================

    const addBookingBtn       = document.getElementById("addBookingBtn");
    const addBookingForm      = document.getElementById("addBookingForm");
    const addBookingSaveBtn   = document.getElementById("addBookingSaveBtn");
    const addBookingCancelBtn = document.getElementById("addBookingCancelBtn");
    const addBookingError     = document.getElementById("addBookingError");

    // Set minimum pickup time to now
    const abPickupTime = document.getElementById("abPickupTime");
    const nowLocal = new Date();
    nowLocal.setMinutes(nowLocal.getMinutes() - nowLocal.getTimezoneOffset());
    abPickupTime.min = nowLocal.toISOString().slice(0, 16);

    addBookingBtn.addEventListener("click", function () {
        addBookingForm.style.display = addBookingForm.style.display === "none" ? "block" : "none";
        addBookingError.textContent = "";
    });

    addBookingCancelBtn.addEventListener("click", function () {
        addBookingForm.style.display = "none";
        addBookingError.textContent  = "";
    });

    addBookingSaveBtn.addEventListener("click", function () {
        addBookingError.textContent = "";

        if (!window._csrf) { addBookingError.textContent = "CSRF token not ready. Please refresh."; return; }

        const body = {
            source:       document.getElementById("abSource").value,
            customerName: document.getElementById("abName").value.trim(),
            phone:        document.getElementById("abPhone").value.trim(),
            tripType:     document.getElementById("abTripType").value,
            carType:      document.getElementById("abCarType").value,
            pickup:       document.getElementById("abPickup").value.trim(),
            dropLocation: document.getElementById("abDrop").value.trim(),
            pickupTime:   document.getElementById("abPickupTime").value,
        };

        addBookingSaveBtn.disabled    = true;
        addBookingSaveBtn.textContent = "Saving…";

        fetch("/api/admin/bookings", {
            method: "POST",
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                [window._csrf.headerName]: window._csrf.token
            },
            body: JSON.stringify(body)
        })
        .then(function (r) {
            if (r.status === 401 || r.status === 403) { window.location.href = "/admin/login"; return null; }
            return r.json().then(data => ({ ok: r.ok, data }));
        })
        .then(function (result) {
            addBookingSaveBtn.disabled    = false;
            addBookingSaveBtn.textContent = "Save Booking";
            if (!result) return;
            if (result.ok) {
                // Reset form fields
                ["abSource","abName","abPhone","abTripType","abCarType","abPickup","abDrop","abPickupTime"]
                    .forEach(id => { document.getElementById(id).value = ""; });
                addBookingForm.style.display = "none";
                showActionMsg("Booking " + result.data.reference + " added.", "success");
                loadBookings();
            } else {
                addBookingError.textContent = result.data.error || "Save failed.";
            }
        })
        .catch(function () {
            addBookingSaveBtn.disabled    = false;
            addBookingSaveBtn.textContent = "Save Booking";
            addBookingError.textContent   = "Network error. Please try again.";
        });
    });

})();
