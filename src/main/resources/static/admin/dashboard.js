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
    const bookingsList = document.getElementById("bookingsList");
    const loadingMsg = document.getElementById("loadingMsg");
    const emptyMsg   = document.getElementById("emptyMsg");
    const summaryBar = document.getElementById("summaryBar");
    const actionMsg  = document.getElementById("actionMsg");
    const bookingPagination = document.getElementById("bookingPagination");
    const bookingPageSummary = document.getElementById("bookingPageSummary");
    const bookingPrevPage = document.getElementById("bookingPrevPage");
    const bookingNextPage = document.getElementById("bookingNextPage");

    const filterDate   = document.getElementById("filterDate");
    const filterStatus = document.getElementById("filterStatus");
    const bookingSearch = document.getElementById("bookingSearch");
    const BOOKINGS_PER_PAGE = 25;
    let loadedBookings = [];
    let currentPage = 1;

    document.getElementById("applyFilter").addEventListener("click", function () {
        currentPage = 1;
        loadBookings();
    });
    bookingSearch.addEventListener("input", function () {
        currentPage = 1;
        renderTable(filterBookings(loadedBookings));
    });
    bookingPrevPage.addEventListener("click", function () {
        if (currentPage > 1) {
            currentPage--;
            renderTable(filterBookings(loadedBookings));
        }
    });
    bookingNextPage.addEventListener("click", function () {
        const pageCount = Math.ceil(filterBookings(loadedBookings).length / BOOKINGS_PER_PAGE);
        if (currentPage < pageCount) {
            currentPage++;
            renderTable(filterBookings(loadedBookings));
        }
    });
    document.getElementById("clearFilter").addEventListener("click", function () {
        filterDate.value = "";
        filterStatus.value = "";
        bookingSearch.value = "";
        currentPage = 1;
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
                loadedBookings = bookings;
                renderTable(filterBookings(bookings));
                renderSummary(bookings);
            })
            .catch(function () {
                loadingMsg.textContent = "Failed to load bookings. Please refresh.";
            });
    }

    function filterBookings(bookings) {
        const query = bookingSearch.value.trim().toLowerCase();
        if (!query) return bookings;
        return bookings.filter(function (booking) {
            return [
                booking.reference, booking.customerName, booking.phone,
                booking.pickup, booking.dropLocation, booking.driverName,
                booking.driverPhone, booking.vehicleNumber
            ].some(value => String(value || "").toLowerCase().includes(query));
        });
    }

    // --- Render table ---
    function renderTable(bookings) {
        loadingMsg.style.display = "none";
        if (bookings.length === 0) {
            bookingsList.style.display = "none";
            bookingPagination.style.display = "none";
            emptyMsg.style.display = "block";
            emptyMsg.textContent = bookingSearch.value.trim()
                ? "No bookings match your search."
                : "No bookings found.";
            return;
        }
        emptyMsg.style.display = "none";
        const pageCount = Math.ceil(bookings.length / BOOKINGS_PER_PAGE);
        currentPage = Math.min(currentPage, pageCount);
        const firstIndex = (currentPage - 1) * BOOKINGS_PER_PAGE;
        const pageBookings = bookings.slice(firstIndex, firstIndex + BOOKINGS_PER_PAGE);
        bookingPagination.style.display = "flex";
        bookingPageSummary.textContent =
            `Showing ${firstIndex + 1}–${Math.min(firstIndex + BOOKINGS_PER_PAGE, bookings.length)} of ${bookings.length} bookings`;
        bookingPrevPage.disabled = currentPage === 1;
        bookingNextPage.disabled = currentPage === pageCount;
        bookingsList.style.display = "block";
        bookingsList.innerHTML = "";

        pageBookings.forEach(function (booking) {
            const row = document.createElement("article");
            row.className = "booking-row";
            row.innerHTML = bookingRowMarkup(booking);
            bookingsList.appendChild(row);
        });

        // Attach button listeners after rows are in the DOM
        bookingsList.querySelectorAll(".action-btn[data-status]").forEach(function (btn) {
            btn.addEventListener("click", function () {
                changeStatus(parseInt(btn.dataset.id), btn.dataset.status, btn.dataset.label);
            });
        });

        bookingsList.querySelectorAll(".btn-complete").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const booking = pageBookings.find(bk => bk.id === parseInt(btn.dataset.id));
                if (booking && typeof window.openCompletionPanel === "function") {
                    window.openCompletionPanel(booking);
                }
            });
        });

        bookingsList.querySelectorAll(".btn-completion-correction").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const booking = pageBookings.find(bk => bk.id === parseInt(btn.dataset.id));
                if (booking && typeof window.openCompletionCorrection === "function") {
                    window.openCompletionCorrection(booking);
                }
            });
        });

        bookingsList.querySelectorAll(".btn-completion-audit").forEach(function (btn) {
            btn.addEventListener("click", function () {
                window.showCompletionAudit(parseInt(btn.dataset.id));
            });
        });

        bookingsList.querySelectorAll(".btn-assign").forEach(function (btn) {
            btn.addEventListener("click", function () {
                // Find the booking object by id and open the assign panel
                const id = parseInt(btn.dataset.id);
                const booking = pageBookings.find(bk => bk.id === id);
                if (booking && typeof window.openAssignPanel === "function") {
                    window.openAssignPanel(booking);
                }
            });
        });

        bookingsList.querySelectorAll(".btn-whatsapp-driver, .btn-whatsapp-customer").forEach(function (btn) {
            btn.addEventListener("click", function () {
                openWhatsApp(parseInt(btn.dataset.id), btn.dataset.target);
            });
        });

        bookingsList.querySelectorAll(".btn-payout").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const id = parseInt(btn.dataset.id);
                const booking = pageBookings.find(bk => bk.id === id);
                if (booking && typeof window.openPayoutPanel === "function") {
                    window.openPayoutPanel(booking);
                }
            });
        });

        bookingsList.querySelectorAll(".btn-community-post").forEach(function (btn) {
            btn.addEventListener("click", function () {
                if (typeof window.openCommunityPost === "function") {
                    window.openCommunityPost(parseInt(btn.dataset.id));
                }
            });
        });

        bookingsList.querySelectorAll(".btn-payments").forEach(function (btn) {
            btn.addEventListener("click", function () {
                const booking = pageBookings.find(bk => bk.id === parseInt(btn.dataset.id));
                if (booking && typeof window.openPaymentsPanel === "function") {
                    window.openPaymentsPanel(booking);
                }
            });
        });

        bookingsList.querySelectorAll(".btn-history").forEach(function (btn) {
            btn.addEventListener("click", function () {
                showStatusHistory(parseInt(btn.dataset.id));
            });
        });
    }

    function bookingRowMarkup(b) {
        const status = String(b.status || "").toLowerCase();
        const alert = b.unfilledJobAlert
            ? `<p class="booking-alert">⚠ ${esc(b.unfilledJobAlertReason)}</p>`
            : "";
        const amountLabel = b.finalBill != null ? "Final bill" : "Agreed fare";
        const amount = b.finalBill != null ? b.finalBill : b.agreedFare;
        const paymentSummary = b.paymentStatus
            ? paymentStatusCell(b.paymentStatus)
            : "Payment total unavailable";
        const route = `${b.pickup || "Pickup unavailable"} → ${b.dropLocation || "Drop unavailable"}`;

        return `
            <div class="booking-row-main">
                <div class="booking-row-cell booking-identity">
                    <span class="booking-reference">${esc(b.reference)}</span>
                    <strong class="booking-customer">${esc(b.customerName || "Name unavailable")}</strong>
                    <span class="booking-contact">${esc(b.phone || "Phone unavailable")}</span>
                </div>
                <div class="booking-row-cell booking-trip-cell">
                    <span class="booking-cell-label">Trip / route</span>
                    <strong>${packageLabel(b.tripType)} · ${esc(b.carType ? window.vehicleTypeLabel(b.carType) : "Car not selected")}</strong>
                    <span class="booking-route" title="${esc(route)}">${esc(route)}</span>
                </div>
                <div class="booking-row-cell">
                    <span class="booking-cell-label">Pickup</span>
                    <strong>${esc(formatDt(b.pickupTime))}</strong>
                </div>
                <div class="booking-row-cell">
                    <span class="booking-cell-label">Status</span>
                    <span class="status-badge status-${esc(status)}">${esc(b.status)}</span>
                </div>
                <div class="booking-row-cell booking-money">
                    <span class="booking-cell-label">${amountLabel}</span>
                    <strong>${moneyOrDash(amount)}</strong>
                    <span class="booking-balance">Commission ${commissionCell(b)}</span>
                    <span class="booking-balance">Received ${moneyOrDash(b.amountReceived)} · Due ${moneyOrDash(b.balanceDue)} · ${paymentSummary}</span>
                </div>
                <div class="booking-row-cell booking-row-actions-cell">
                    <span class="booking-cell-label">Actions</span>
                    <footer class="booking-card-actions">${buildActions(b)}</footer>
                </div>
            </div>
            ${alert}
            <details class="booking-details">
                <summary>Driver and financial details</summary>
                <dl class="booking-detail-grid">
                    ${detailItem("Source", esc(b.source || "—"))}
                    ${detailItem("Distance", b.distanceKm == null ? "—" : esc(String(b.distanceKm)) + " km")}
                    ${detailItem("Driver", esc(b.driverName || "Not assigned"))}
                    ${detailItem("Driver phone", esc(b.driverPhone || "—"))}
                    ${detailItem("Vehicle", esc(b.vehicleNumber || "—"))}
                    ${detailItem("Vehicle model", esc(b.vehicleModel || "—"))}
                    ${detailItem("Agreed fare", moneyOrDash(b.agreedFare))}
                    ${detailItem("Driver payout", moneyOrDash(b.driverPayout))}
                    ${detailItem("Outstation bata per day", moneyOrDash(b.outstationBata))}
                    ${detailItem("Bata days", b.outstationBataDays == null ? "—" : esc(String(b.outstationBataDays)))}
                    ${detailItem("Final bill", moneyOrDash(b.finalBill))}
                    ${detailItem("Commission", commissionCell(b))}
                    ${detailItem("Received", moneyOrDash(b.amountReceived))}
                    ${detailItem("Payment status", paymentSummary)}
                    ${detailItem("Driver amount owed", moneyOrDash(b.driverAmountOwed))}
                    ${detailItem("Driver payment", driverPaymentCell(b))}
                    ${detailItem("Toll / parking note", esc(b.tollParkingNote || "—"))}
                    ${detailItem("Actual end time", esc(formatDt(b.actualEndTime)))}
                </dl>
            </details>
        `;
    }

    function detailItem(label, value) {
        return `<div><dt>${esc(label)}</dt><dd>${value}</dd></div>`;
    }

    function moneyOrDash(value) {
        return value == null ? "Unavailable" : "₹ " + esc(String(value));
    }

    // --- Keep only the next step visible; put occasional actions under More. ---
    function buildActions(b) {
        const primary = [];
        const more = [];

        if (b.status === "REQUESTED") {
            primary.push(actionBtn(b.id, "ACCEPTED", "Accept booking", "btn-primary-action"));
            more.push(actionBtn(b.id, "REJECTED", "Reject", "btn-reject"));
        }
        if (b.status === "ACCEPTED") {
            primary.push(assignButton(b.id));
            more.push(actionBtn(b.id, "POSTED", "Mark as posted", "btn-posted"));
            more.push(actionBtn(b.id, "CANCELLED", "Cancel booking", "btn-cancel-action"));
            more.push(payoutButton(b.id), communityPostBtn(b.id));
        }
        if (b.status === "POSTED") {
            primary.push(assignButton(b.id));
            more.push(actionBtn(b.id, "ACCEPTED", "Withdraw post", "btn-cancel-action"));
            more.push(payoutButton(b.id), communityPostBtn(b.id));
        }
        if (b.status === "ASSIGNED") {
            primary.push(`<button type="button" class="action-btn btn-primary-action btn-complete" data-id="${b.id}">Complete trip</button>`);
            more.push(actionBtn(b.id, "CANCELLED", "Cancel booking", "btn-cancel-action"));
            more.push(
                `<button type="button" class="action-btn btn-whatsapp-driver" data-id="${b.id}" data-target="driver">Message driver</button>`,
                `<button type="button" class="action-btn btn-whatsapp-customer" data-id="${b.id}" data-target="customer">Message customer</button>`,
                payoutButton(b.id));
        }

        if (b.status === "COMPLETED") {
            primary.push(paymentButton(b.id));
            more.push(payoutButton(b.id));
            if (b.actualEndTime == null) {
                more.push(`<button type="button" class="action-btn btn-completion-correction" data-id="${b.id}">Add missing trip details</button>`);
            }
            more.push(`<button type="button" class="action-btn btn-completion-audit" data-id="${b.id}">Completion audit</button>`);
            if (b.phone) {
                more.push(`<button type="button" class="action-btn btn-feedback-link" data-id="${b.id}">Create feedback link</button>`);
            }
            more.push(`<button type="button" class="action-btn btn-view-feedback" data-id="${b.id}">View feedback</button>`);
        }

        if (b.status === "CANCELLED") {
            primary.push(paymentButton(b.id));
        }
        if (["ACCEPTED", "POSTED", "ASSIGNED"].includes(b.status)) {
            more.push(paymentButton(b.id));
        }
        more.push(`<button type="button" class="action-btn btn-history" data-id="${b.id}">Status history</button>`);

        const moreMenu = more.length
            ? `<details class="booking-more-actions">
                    <summary>More</summary>
                    <div class="more-actions-menu">${more.join("")}</div>
               </details>`
            : "";
        return `<div class="booking-primary-actions">${primary.join("")}</div>${moreMenu}`;
    }

    function assignButton(id) {
        return `<button type="button" class="action-btn btn-primary-action btn-assign" data-id="${id}">Assign driver</button>`;
    }

    function payoutButton(id) {
        return `<button type="button" class="action-btn btn-payout" data-id="${id}">Set payout</button>`;
    }

    function paymentButton(id) {
        return `<button type="button" class="action-btn btn-payments" data-id="${id}">Payments</button>`;
    }

    function actionBtn(id, status, label, cls) {
        return `<button type="button" class="action-btn ${cls}"
                        data-id="${id}"
                        data-status="${status}"
                        data-label="${label}">${label}</button>`;
    }

    function communityPostBtn(id) {
        return `<button type="button" class="action-btn btn-community-post" data-id="${id}">Community post</button>`;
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

    function showStatusHistory(id) {
        fetch(`/api/admin/bookings/${id}/history`, { credentials: "same-origin" })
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
                    showActionMsg(typeof result.data === "string"
                        ? result.data : "Could not load status history.", "error");
                    return;
                }
                const history = result.data.length
                    ? result.data.map(function (event) {
                        return `${event.fromStatus || "Created"} → ${event.toStatus} | ${formatDt(event.changedAt)} | ${event.ownerUsername}${event.note ? " | " + event.note : ""}`;
                    }).join("\n")
                    : "No status changes recorded yet.";
                window.alert("Status history\n\n" + history);
            })
            .catch(function () { showActionMsg("Could not load status history.", "error"); });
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

    // Commission comes from the API (calculated in Java by CommissionCalculator).
    // Null when either agreed_fare or driver_payout is absent.
    // Negative means a loss and is highlighted in red.
    function commissionCell(b) {
        if (b.commission == null) return "—";
        const val = "₹\u00A0" + esc(String(b.commission));
        const cls = parseFloat(b.commission) < 0 ? " style=\"color:#c0392b;font-weight:600;\"" : "";
        return `<span${cls}>${val}</span>`;
    }

    function paymentStatusCell(status) {
        if (!status) return "—";
        return `<span class="payment-status payment-${esc(status.toLowerCase())}">${esc(status.replace("_", " "))}</span>`;
    }

    function driverPaymentCell(b) {
        if (!b.driverPaymentStatus) return "—";
        if (b.driverPaymentStatus === "PAID") {
            const details = [b.driverPaidDate, b.driverPaymentMethod]
                .filter(Boolean).map(esc).join(" · ");
            return `Paid${details ? `<br><small>${details}</small>` : ""}`;
        }
        return esc(b.driverPaymentStatus);
    }

    // --- Summary chips ---
    function renderSummary(bookings) {
        const counts = {};
        bookings.forEach(b => { counts[b.status] = (counts[b.status] || 0) + 1; });
        const order = ["REQUESTED","ACCEPTED","ASSIGNED","COMPLETED","POSTED","CANCELLED","REJECTED"];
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
        bookingsList.style.display = "none";
        emptyMsg.style.display   = "none";
        bookingPagination.style.display = "none";
        bookingsList.innerHTML   = "";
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
        "AIRPORT_TRANSFER": "Airport Transfer",
        "AIRPORT":          "Airport Transfer",
        "ONE_WAY":          "One Way"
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
    const repeatCustomerPanel = document.getElementById("repeatCustomerPanel");
    const repeatCustomerPhone = document.getElementById("repeatCustomerPhone");
    const repeatCustomerMessage = document.getElementById("repeatCustomerMessage");
    const repeatCustomerBookings = document.getElementById("repeatCustomerBookings");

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

    document.getElementById("repeatCustomerBtn").addEventListener("click", function () {
        repeatCustomerPanel.style.display = "block";
        repeatCustomerMessage.textContent = "";
    });
    document.getElementById("repeatCustomerClose").addEventListener("click", function () {
        repeatCustomerPanel.style.display = "none";
    });
    document.getElementById("repeatCustomerSearch").addEventListener("click", searchRepeatCustomer);
    document.getElementById("anonymizeCustomer").addEventListener("click", anonymizeRepeatCustomer);

    window.prefillBooking = function (booking) {
        document.getElementById("abSource").value = "CALL";
        document.getElementById("abName").value = booking.customerName || "";
        document.getElementById("abPhone").value = booking.phone || "";
        document.getElementById("abTripType").value = booking.tripType || "";
        const carTypeSelect = document.getElementById("abCarType");
        const existingCarOption = Array.from(carTypeSelect.options)
            .find(option => option.value === booking.carType);
        if (!existingCarOption && booking.carType) {
            const option = document.createElement("option");
            option.value = booking.carType;
            option.textContent = window.vehicleTypeLabel(booking.carType) + " (existing booking)";
            option.dataset.legacy = "true";
            carTypeSelect.add(option);
        }
        carTypeSelect.value = booking.carType || "";
        document.getElementById("abPickup").value = booking.pickup || "";
        document.getElementById("abDrop").value = booking.dropLocation || "";
        document.getElementById("abPickupTime").value = "";
        addBookingError.textContent = "Choose a new future pickup date and time.";
        addBookingForm.style.display = "block";
        addBookingForm.scrollIntoView({ behavior: "smooth", block: "start" });
    };

    function searchRepeatCustomer() {
        repeatCustomerMessage.textContent = "";
        const phone = repeatCustomerPhone.value.trim();
        fetch("/api/admin/customers?phone=" + encodeURIComponent(phone),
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
                if (!result.ok) {
                    repeatCustomerMessage.textContent = result.data.error || "Search failed.";
                    return;
                }
                repeatCustomerBookings.innerHTML = result.data.length
                    ? result.data.map(function (booking) {
                        return `<tr>
                            <td>${esc(booking.reference)}</td>
                            <td>${esc(booking.pickupTime || "—")}</td>
                            <td>${esc(booking.customerName)}</td>
                            <td>${esc(booking.tripType)}</td>
                            <td>${esc(booking.pickup)}</td>
                            <td>${esc(booking.dropLocation)}</td>
                            <td>${esc(booking.status)}</td>
                            <td><button class="action-btn btn-rebook" data-id="${booking.id}">Rebook</button></td>
                        </tr>`;
                    }).join("")
                    : `<tr><td colspan="8">No past bookings found.</td></tr>`;
                repeatCustomerBookings.querySelectorAll(".btn-rebook").forEach(function (button) {
                    button.addEventListener("click", function () {
                        const booking = result.data.find(item => item.id === Number(button.dataset.id));
                        if (booking) window.prefillBooking(booking);
                    });
                });
            })
            .catch(function () { repeatCustomerMessage.textContent = "Network error."; });
    }

    function anonymizeRepeatCustomer() {
        const phone = repeatCustomerPhone.value.trim();
        if (!window._csrf) {
            repeatCustomerMessage.textContent = "CSRF token not ready. Please refresh.";
            return;
        }
        if (!window.confirm("Remove this customer's name and phone from all matching bookings? Financial totals and dates will remain. This cannot be undone.")) {
            return;
        }
        fetch(`/api/admin/customers/${encodeURIComponent(phone)}/anonymize`, {
            method: "POST",
            credentials: "same-origin",
            headers: { [window._csrf.headerName]: window._csrf.token }
        })
            .then(function (response) {
                return response.json().then(data => ({ ok: response.ok, data }));
            })
            .then(function (result) {
                if (!result.ok) {
                    repeatCustomerMessage.textContent = result.data.error || "Anonymization failed.";
                    return;
                }
                repeatCustomerMessage.textContent =
                    `Anonymized personal details for ${result.data.anonymizedBookings} booking(s).`;
                repeatCustomerBookings.innerHTML = "";
                loadBookings();
            })
            .catch(function () { repeatCustomerMessage.textContent = "Network error."; });
    }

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
                document.querySelectorAll("#abCarType option[data-legacy]").forEach(option => option.remove());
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
