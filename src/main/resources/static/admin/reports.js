(function () {
    "use strict";

    const monthInput = document.getElementById("reportMonth");
    const reportMessage = document.getElementById("reportMessage");
    const settingsMessage = document.getElementById("settingsMessage");
    let csrf = null;

    const now = new Date();
    monthInput.value = now.getFullYear() + "-" + String(now.getMonth() + 1).padStart(2, "0");

    fetch("/api/admin/csrf", { credentials: "same-origin" })
        .then(readJson)
        .then(function (data) { csrf = data; })
        .catch(function () { settingsMessage.textContent = "Could not load the security token. Refresh and retry."; });

    document.getElementById("loadReport").addEventListener("click", loadReport);
    document.getElementById("exportCsv").addEventListener("click", function (event) {
        if (!monthInput.value) {
            event.preventDefault();
            reportMessage.textContent = "Choose a month first.";
        }
    });
    document.getElementById("saveSettings").addEventListener("click", saveSettings);

    loadSettings();
    loadReport();

    function loadSettings() {
        fetch("/api/admin/settings", { credentials: "same-origin" })
            .then(readJson)
            .then(function (settings) {
                document.getElementById("businessName").value = settings.businessName || "";
                document.getElementById("businessContact").value = settings.businessContact || "";
                document.getElementById("alertMinutes").value = settings.unfilledAlertMinutes;
            })
            .catch(function () { settingsMessage.textContent = "Could not load settings."; });
    }

    function saveSettings() {
        settingsMessage.textContent = "";
        if (!csrf) {
            settingsMessage.textContent = "Security token not ready. Refresh and retry.";
            return;
        }
        const body = {
            businessName: document.getElementById("businessName").value.trim(),
            businessContact: document.getElementById("businessContact").value.trim(),
            unfilledAlertMinutes: Number(document.getElementById("alertMinutes").value)
        };
        fetch("/api/admin/settings", {
            method: "PUT",
            credentials: "same-origin",
            headers: { "Content-Type": "application/json", [csrf.headerName]: csrf.token },
            body: JSON.stringify(body)
        })
            .then(readJson)
            .then(function (result) {
                settingsMessage.textContent = result.error || "Settings saved.";
            })
            .catch(function () { settingsMessage.textContent = "Could not save settings."; });
    }

    function loadReport() {
        reportMessage.textContent = "";
        const month = monthInput.value;
        if (!month) {
            reportMessage.textContent = "Choose a month.";
            return;
        }
        document.getElementById("exportCsv").href =
            "/api/admin/reports/monthly.csv?month=" + encodeURIComponent(month);
        fetch("/api/admin/reports/monthly?month=" + encodeURIComponent(month),
            { credentials: "same-origin" })
            .then(readJson)
            .then(function (report) {
                if (report.error) throw new Error(report.error);
                renderReport(report);
            })
            .catch(function (error) {
                reportMessage.textContent = error.message || "Could not load monthly report.";
            });
    }

    function renderReport(report) {
        const totals = [
            ["Completed trips", report.completedTrips],
            ["Revenue (final bills)", money(report.revenue)],
            ["Commission", money(report.commission)],
            ["Pass-through collected", money(report.passThroughCollected)],
            ["Outstanding balances", money(report.outstandingBalances)],
            ["Cancellations", report.cancellations]
        ];
        document.getElementById("reportTotals").innerHTML = totals.map(function (item) {
            return `<div class="report-card">${escapeHtml(item[0])}<strong>${escapeHtml(item[1])}</strong></div>`;
        }).join("");

        const breakdowns = [];
        addBreakdown(breakdowns, "Bookings by status", report.bookingsByStatus);
        addBreakdown(breakdowns, "Trips by package", report.tripsByPackage);
        addBreakdown(breakdowns, "Trips by source", report.tripsBySource);
        addBreakdown(breakdowns, "Trips per driver", report.tripsPerDriver);
        document.getElementById("reportBreakdowns").innerHTML = breakdowns.join("");

        document.getElementById("reportTrips").innerHTML = report.trips.length
            ? report.trips.map(function (trip) {
                const invoice = trip.status === "COMPLETED" && trip.finalBill != null
                    ? `<a href="/admin/invoices/${trip.id}">Print</a>` : "—";
                return `<tr>
                    <td>${escapeHtml(trip.reference)}</td>
                    <td>${escapeHtml(trip.pickupTime || "—")}</td>
                    <td>${escapeHtml(trip.status)}</td>
                    <td>${escapeHtml(trip.tripType)}</td>
                    <td>${escapeHtml(trip.source)}</td>
                    <td>${escapeHtml(trip.driverName || "—")}</td>
                    <td>${moneyOrDash(trip.finalBill)}</td>
                    <td>${moneyOrDash(trip.commission)}</td>
                    <td>${moneyOrDash(trip.balanceDue)}</td>
                    <td>${invoice}</td>
                </tr>`;
            }).join("")
            : `<tr><td colspan="10">No trips for this month.</td></tr>`;
    }

    function addBreakdown(rows, title, values) {
        const entries = Object.entries(values || {});
        rows.push(`<tr><th colspan="2">${escapeHtml(title)}</th></tr>`);
        if (entries.length === 0) rows.push("<tr><td>—</td><td>0</td></tr>");
        entries.forEach(function (entry) {
            rows.push(`<tr><td>${escapeHtml(entry[0])}</td><td>${escapeHtml(entry[1])}</td></tr>`);
        });
    }

    function money(value) { return "₹ " + escapeHtml(value == null ? "0.00" : value); }
    function moneyOrDash(value) { return value == null ? "—" : money(value); }
    function escapeHtml(value) {
        return String(value == null ? "" : value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }
    function readJson(response) {
        if (response.status === 401 || response.status === 403) {
            window.location.href = "/admin/login";
            throw new Error("Please sign in as owner.");
        }
        return response.json().then(function (data) {
            if (!response.ok) throw new Error(data.error || "Request failed.");
            return data;
        });
    }
})();
