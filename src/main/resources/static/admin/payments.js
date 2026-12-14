// payments.js — customer payment ledger and driver settlement controls

(function () {
    "use strict";

    let currentBooking = null;
    let currentPayments = [];

    const panel = document.createElement("div");
    panel.id = "paymentsPanel";
    panel.className = "inline-form";
    panel.style.display = "none";
    panel.innerHTML = `
        <h3>Trip Payments — <span id="paymentsRef"></span></h3>
        <div class="form-row">
            <div class="form-group"><label>Amount Due</label><strong id="paymentsDue">—</strong></div>
            <div class="form-group"><label>Received</label><strong id="paymentsReceived">—</strong></div>
            <div class="form-group"><label>Balance Due</label><strong id="paymentsBalance">—</strong></div>
            <div class="form-group"><label>Status</label><strong id="paymentsStatus">—</strong></div>
        </div>
        <div class="form-error" id="paymentsMessage" role="status"></div>
        <h3>Customer payments</h3>
        <div id="paymentsDueWarning" class="form-error"></div>
        <div class="table-wrapper">
            <table class="bookings-table">
                <thead><tr><th>Date</th><th>Type</th><th>Amount</th><th>Method</th><th>Note / Reversal Reason</th><th>Action</th></tr></thead>
                <tbody id="customerPaymentsBody"></tbody>
            </table>
        </div>
        <div id="customerPaymentForm">
            <div class="form-row">
                <div class="form-group">
                    <label for="customerPaymentType">Type *</label>
                    <select id="customerPaymentType">
                        <option value="ADVANCE">Advance</option>
                        <option value="BALANCE">Balance</option>
                        <option value="REFUND">Refund</option>
                    </select>
                </div>
                <div class="form-group">
                    <label for="customerPaymentAmount">Amount ₹ *</label>
                    <input type="number" id="customerPaymentAmount" min="0" step="0.01" required />
                </div>
                <div class="form-group">
                    <label for="customerPaymentMethod">Method *</label>
                    <select id="customerPaymentMethod">
                        <option value="CASH">Cash</option>
                        <option value="UPI">UPI</option>
                        <option value="BANK">Bank</option>
                        <option value="OTHER">Other</option>
                    </select>
                </div>
                <div class="form-group">
                    <label for="customerPaymentDate">Date *</label>
                    <input type="date" id="customerPaymentDate" required />
                </div>
                <div class="form-group" style="flex:2;">
                    <label for="customerPaymentNote">Short Note</label>
                    <input type="text" id="customerPaymentNote" maxlength="255" />
                </div>
            </div>
            <div class="form-actions">
                <button class="btn-primary-sm" id="customerPaymentSave">Record Payment</button>
            </div>
        </div>
        <h3>Driver settlement</h3>
        <div id="driverSettlementDetails"></div>
        <div id="driverSettlementForm" style="display:none;">
            <div class="form-row">
                <div class="form-group">
                    <label for="driverPaidDate">Paid Date *</label>
                    <input type="date" id="driverPaidDate" required />
                </div>
                <div class="form-group">
                    <label for="driverPaidMethod">Method *</label>
                    <select id="driverPaidMethod">
                        <option value="CASH">Cash</option>
                        <option value="UPI">UPI</option>
                        <option value="BANK">Bank</option>
                        <option value="OTHER">Other</option>
                    </select>
                </div>
            </div>
            <div class="form-actions">
                <button class="btn-primary-sm" id="driverPaidSave">Mark Driver Paid</button>
            </div>
        </div>
        <div class="form-actions">
            <button class="btn-cancel-sm" id="paymentsClose">Close</button>
        </div>
    `;

    const tableSection = document.querySelector("#tab-bookings .table-section");
    tableSection.parentNode.insertBefore(panel, tableSection);

    document.getElementById("paymentsClose").addEventListener("click", closePanel);
    document.getElementById("customerPaymentSave").addEventListener("click", recordPayment);
    document.getElementById("driverPaidSave").addEventListener("click", markDriverPaid);

    window.openPaymentsPanel = function (booking) {
        currentBooking = booking;
        document.getElementById("paymentsRef").textContent = booking.reference;
        document.getElementById("paymentsMessage").textContent = "";
        document.getElementById("customerPaymentAmount").value = "";
        document.getElementById("customerPaymentNote").value = "";
        document.getElementById("customerPaymentDate").value = localDateToday();
        document.getElementById("driverPaidDate").value = localDateToday();
        const typeSelect = document.getElementById("customerPaymentType");
        Array.from(typeSelect.options).forEach(function (option) {
            option.disabled = booking.status === "CANCELLED" && option.value !== "REFUND";
        });
        if (booking.status === "CANCELLED") typeSelect.value = "REFUND";
        loadHistory();
        renderDriverSettlement(booking);
        panel.style.display = "block";
        panel.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };

    function loadHistory() {
        if (!currentBooking) return;
        fetch(`/api/admin/bookings/${currentBooking.id}/payments`, { credentials: "same-origin" })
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
                    document.getElementById("paymentsMessage").textContent =
                        result.data.error || "Could not load payment history.";
                    return;
                }
                renderHistory(result.data);
            })
            .catch(function () {
                document.getElementById("paymentsMessage").textContent =
                    "Network error while loading payment history.";
            });
    }

    function renderHistory(data) {
        currentPayments = data.payments;
        const summary = data.summary;
        document.getElementById("paymentsDue").textContent = moneyOrUnknown(data.amountDue);
        document.getElementById("paymentsReceived").textContent =
            moneyOrUnknown(summary.amountReceived);
        document.getElementById("paymentsBalance").textContent =
            moneyOrUnknown(summary.balanceDue);
        document.getElementById("paymentsStatus").textContent = summary.status || "Unavailable";

        const dueWarning = document.getElementById("paymentsDueWarning");
        const form = document.getElementById("customerPaymentForm");
        if (data.amountDue == null) {
            dueWarning.textContent =
                "Payment entry is unavailable until an agreed fare or final bill is recorded.";
            form.style.display = "none";
        } else {
            dueWarning.textContent = "";
            form.style.display = currentBooking.status === "REJECTED" ? "none" : "block";
        }

        const body = document.getElementById("customerPaymentsBody");
        const reversalIds = new Set(data.payments
            .filter(payment => payment.reversalOfPaymentId != null)
            .map(payment => payment.reversalOfPaymentId));
        body.innerHTML = data.payments.length === 0
            ? `<tr><td colspan="6">No customer payments recorded.</td></tr>`
            : data.payments.map(function (payment) {
                const isReversal = payment.reversalOfPaymentId != null;
                const canReverse = !reversalIds.has(payment.id);
                const description = [payment.note, payment.reason].filter(Boolean).join(" · ");
                return `<tr>
                    <td>${escapeHtml(payment.paymentDate)}</td>
                    <td>${escapeHtml(isReversal ? "REVERSAL · " + payment.paymentType : payment.paymentType)}</td>
                    <td>₹ ${escapeHtml(payment.amount)}</td>
                    <td>${escapeHtml(payment.method)}</td>
                    <td>${escapeHtml(description || "—")}</td>
                    <td>${canReverse
                        ? `<button class="action-btn btn-edit btn-reverse-payment" data-id="${payment.id}">Reverse</button>`
                        : "—"}</td>
                </tr>`;
            }).join("");

        body.querySelectorAll(".btn-reverse-payment").forEach(function (button) {
            button.addEventListener("click", function () {
                reversePayment(parseInt(button.dataset.id));
            });
        });
    }

    function renderDriverSettlement(booking) {
        const details = document.getElementById("driverSettlementDetails");
        const form = document.getElementById("driverSettlementForm");
        if (booking.status !== "COMPLETED" || booking.driverAmountOwed == null) {
            details.textContent = "Driver settlement is available after a trip has a final amount.";
            form.style.display = "none";
            return;
        }
        details.textContent = booking.driverPaymentStatus === "PAID"
            ? "Paid ₹ " + booking.driverAmountOwed + " on "
                + (booking.driverPaidDate || "date unavailable") + " via "
                + (booking.driverPaymentMethod || "method unavailable")
            : "Pending — amount owed: ₹ " + booking.driverAmountOwed;
        form.style.display = booking.driverPaymentStatus === "PAID" ? "none" : "block";
    }

    function recordPayment() {
        const message = document.getElementById("paymentsMessage");
        message.textContent = "";
        if (!currentBooking) return;
        if (!window._csrf) {
            message.textContent = "CSRF token not ready. Please refresh.";
            return;
        }
        const body = {
            paymentType: document.getElementById("customerPaymentType").value,
            amount: document.getElementById("customerPaymentAmount").value.trim(),
            method: document.getElementById("customerPaymentMethod").value,
            paymentDate: document.getElementById("customerPaymentDate").value,
            note: document.getElementById("customerPaymentNote").value.trim()
        };
        sendStateChange(`/api/admin/bookings/${currentBooking.id}/payments`, body,
            "Payment recorded.");
    }

    function reversePayment(paymentId) {
        const payment = currentPayments.find(item => item.id === paymentId);
        const reason = window.prompt("Why are you reversing this payment?");
        if (reason == null || !reason.trim()) return;
        if (!window.confirm("Add a reversing entry? The original payment will remain in the ledger.")) return;
        if (!currentBooking || !window._csrf) return;
        const body = {
            reason: reason.trim(),
            method: payment ? payment.method : "OTHER",
            paymentDate: localDateToday()
        };
        sendStateChange(`/api/admin/bookings/${currentBooking.id}/payments/${paymentId}/reverse`,
            body, "Reversal recorded.");
    }

    function markDriverPaid() {
        const body = {
            paidDate: document.getElementById("driverPaidDate").value,
            method: document.getElementById("driverPaidMethod").value
        };
        sendStateChange(`/api/admin/bookings/${currentBooking.id}/driver-payment`,
            body, "Driver payment recorded.");
    }

    function sendStateChange(url, body, successMessage) {
        const message = document.getElementById("paymentsMessage");
        message.textContent = "";
        if (!window._csrf) {
            message.textContent = "CSRF token not ready. Please refresh.";
            return;
        }
        fetch(url, {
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
                message.textContent = result.data.error || "Payment action failed.";
                return;
            }
            message.textContent = successMessage;
            if (url.endsWith("/driver-payment") && currentBooking) {
                currentBooking.driverPaymentStatus = result.data.status;
                currentBooking.driverAmountOwed = result.data.amountOwed;
                currentBooking.driverPaidDate = result.data.paidDate;
                currentBooking.driverPaymentMethod = result.data.method;
                renderDriverSettlement(currentBooking);
            }
            loadHistory();
            if (typeof window.reloadBookings === "function") window.reloadBookings();
        })
        .catch(function () {
            message.textContent = "Network error. Please try again.";
        });
    }

    function closePanel() {
        panel.style.display = "none";
        currentBooking = null;
        currentPayments = [];
    }

    function moneyOrUnknown(amount) {
        return amount == null ? "Unavailable" : "₹ " + amount;
    }

    function localDateToday() {
        const date = new Date();
        date.setMinutes(date.getMinutes() - date.getTimezoneOffset());
        return date.toISOString().slice(0, 10);
    }

    function escapeHtml(value) {
        if (value == null) return "";
        return String(value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }
})();
