(function () {
    "use strict";

    document.getElementById("printInvoice").addEventListener("click", function () {
        window.print();
    });

    const match = window.location.pathname.match(/\/admin\/invoices\/(\d+)$/);
    if (!match) {
        document.getElementById("invoiceMessage").textContent = "Invalid invoice reference.";
        return;
    }
    fetch(`/api/admin/bookings/${match[1]}/invoice`, { credentials: "same-origin" })
        .then(function (response) {
            if (response.status === 401 || response.status === 403) {
                window.location.href = "/admin/login";
                throw new Error("Please sign in as owner.");
            }
            return response.json().then(function (data) {
                if (!response.ok) throw new Error(data.error || "Could not load invoice.");
                return data;
            });
        })
        .then(render)
        .catch(function (error) {
            document.getElementById("invoiceMessage").textContent =
                error.message || "Could not load invoice.";
        });

    function render(invoice) {
        const lines = [
            ["Agreed fare", invoice.agreedFare],
            ["Extra charge", invoice.extraCustomerCharge],
            ["Toll", invoice.toll],
            ["Parking", invoice.parking],
            ["Bata", invoice.bata]
        ];
        document.getElementById("invoiceContent").innerHTML = `
            <h1>${escapeHtml(invoice.businessName || "Business name not configured")}</h1>
            <p>${escapeHtml(invoice.businessContact || "")}</p>
            <h2>Invoice ${escapeHtml(invoice.invoiceNumber)}</h2>
            <p><strong>Customer:</strong> ${escapeHtml(invoice.customerName)}</p>
            <p><strong>Trip:</strong> ${escapeHtml(invoice.tripType)} · ${escapeHtml(window.vehicleTypeLabel(invoice.carType))}</p>
            <p><strong>Pickup:</strong> ${escapeHtml(invoice.pickup)}</p>
            <p><strong>Drop:</strong> ${escapeHtml(invoice.dropLocation)}</p>
            <p><strong>Date &amp; time:</strong> ${escapeHtml(invoice.pickupTime || "—")}</p>
            <table>
                <thead><tr><th>Item</th><th>Amount</th></tr></thead>
                <tbody>${lines.map(line => `<tr><td>${escapeHtml(line[0])}</td><td>${money(line[1])}</td></tr>`).join("")}</tbody>
            </table>
            <p class="invoice-total"><strong>Final bill: ${money(invoice.finalBill)}</strong></p>
            <p>Payments received: ${money(invoice.amountReceived)}</p>
            <p>Balance due: ${money(invoice.balanceDue)}</p>
            <p class="invoice-tax-question"><strong>Owner question:</strong> Should tax be charged on this invoice? Tax is not calculated by RideDesk.</p>
        `;
    }

    function money(amount) {
        return amount == null ? "Unavailable" : "₹ " + escapeHtml(amount);
    }

    function escapeHtml(value) {
        return String(value == null ? "" : value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }
})();
