(function () {
    "use strict";

    const body = document.getElementById("upcomingTrips");
    const message = document.getElementById("upcomingMessage");

    fetch("/api/admin/upcoming-trips", { credentials: "same-origin" })
        .then(function (response) {
            if (response.status === 401 || response.status === 403) {
                window.location.href = "/admin/login";
                return null;
            }
            if (!response.ok) throw new Error("Could not load upcoming trips.");
            return response.json();
        })
        .then(function (trips) {
            if (!trips) return;
            body.innerHTML = trips.length ? trips.map(renderTrip).join("")
                : `<tr><td colspan="9">No assigned trips in the next 24 hours.</td></tr>`;
            body.querySelectorAll("[data-reminder]").forEach(function (button) {
                button.addEventListener("click", function () {
                    const trip = trips.find(item => item.id === Number(button.dataset.id));
                    if (!trip) return;
                    const target = button.dataset.reminder;
                    const phone = target === "driver" ? trip.driverPhone : trip.phone;
                    const text = target === "driver" ? driverReminder(trip) : customerReminder(trip);
                    window.open("https://wa.me/91" + encodeURIComponent(phone)
                        + "?text=" + encodeURIComponent(text), "_blank", "noopener");
                });
            });
        })
        .catch(function (error) { message.textContent = error.message || "Network error."; });

    function renderTrip(trip) {
        const vehicle = [trip.vehicleNumber, trip.vehicleModel].filter(Boolean).join(" · ");
        return `<tr>
            <td>${escapeHtml(trip.reference)}</td>
            <td>${escapeHtml(formatDate(trip.pickupTime))}</td>
            <td>${escapeHtml(trip.customerName)}</td>
            <td>${escapeHtml(trip.phone)}</td>
            <td>${escapeHtml(trip.pickup)}</td>
            <td>${escapeHtml(trip.dropLocation)}</td>
            <td>${escapeHtml(trip.driverName)}<br>${escapeHtml(trip.driverPhone)}</td>
            <td>${escapeHtml(vehicle)}</td>
            <td><button class="action-btn" data-id="${trip.id}" data-reminder="driver">Driver</button>
                <button class="action-btn" data-id="${trip.id}" data-reminder="customer">Customer</button></td>
        </tr>`;
    }

    function driverReminder(trip) {
        return [
            "Trip reminder",
            "Booking: " + trip.reference,
            "Customer: " + trip.customerName,
            "Phone: " + trip.phone,
            "Pickup: " + formatDate(trip.pickupTime) + " — " + trip.pickup,
            "Drop: " + trip.dropLocation,
            "Vehicle: " + trip.vehicleNumber + " (" + trip.vehicleModel + ")"
        ].join("\n");
    }

    function customerReminder(trip) {
        return [
            "Trip reminder",
            "Booking: " + trip.reference,
            "Pickup: " + formatDate(trip.pickupTime) + " — " + trip.pickup,
            "Drop: " + trip.dropLocation,
            "Driver: " + trip.driverName + " (" + trip.driverPhone + ")",
            "Vehicle: " + trip.vehicleNumber + " (" + trip.vehicleModel + ")"
        ].join("\n");
    }

    function formatDate(value) {
        if (!value) return "";
        return new Date(value).toLocaleString("en-IN");
    }

    function escapeHtml(value) {
        return String(value == null ? "" : value)
            .replace(/&/g, "&amp;").replace(/</g, "&lt;")
            .replace(/>/g, "&gt;").replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }
})();
