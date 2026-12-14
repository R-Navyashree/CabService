(function () {
    "use strict";

    const form = document.getElementById("statusForm");
    const error = document.getElementById("statusError");
    const result = document.getElementById("statusResult");
    const cancellationActions = document.getElementById("cancellationActions");
    const showCancellation = document.getElementById("showCancellation");
    const cancellationForm = document.getElementById("cancellationForm");
    const cancellationReason = document.getElementById("cancellationReason");
    const cancellationError = document.getElementById("cancellationError");
    const cancellationSuccess = document.getElementById("cancellationSuccess");
    const cancellableStatuses = new Set(["REQUESTED", "ACCEPTED", "POSTED", "ASSIGNED"]);
    let verifiedBooking = null;

    async function getCsrfToken() {
        const response = await fetch("/api/csrf", { credentials: "same-origin" });
        if (!response.ok) throw new Error("Could not load security token.");
        return response.json();
    }

    form.addEventListener("submit", async function (event) {
        event.preventDefault();
        error.textContent = "";
        result.style.display = "none";
        cancellationActions.style.display = "none";
        cancellationForm.style.display = "none";
        showCancellation.style.display = "inline-block";
        cancellationReason.value = "";
        cancellationError.textContent = "";
        cancellationSuccess.style.display = "none";
        verifiedBooking = null;
        const submitButton = document.getElementById("statusSubmit");
        submitButton.disabled = true;

        try {
            const csrf = await getCsrfToken();
            const reference = document.getElementById("statusReference").value.trim();
            const phone = document.getElementById("statusPhone").value.trim();

            const response = await fetch("/api/public/booking-status", {
                method: "POST",
                credentials: "same-origin",
                headers: { "Content-Type": "application/json", [csrf.headerName]: csrf.token },
                body: JSON.stringify({ reference: reference, phone: phone })
            });

            if (response.status === 403) {
                error.textContent = "Security check failed. Refresh the page and try again.";
                return;
            }

            const data = await response.json();
            if (!response.ok) {
                error.textContent = data.error || "Status check failed.";
                return;
            }

            document.getElementById("statusValue").textContent = data.status;
            document.getElementById("tripDateValue").textContent = data.tripDate;
            verifiedBooking = { reference: reference, phone: phone, status: data.status };
            cancellationActions.style.display =
                cancellableStatuses.has(String(data.status).toUpperCase()) ? "block" : "none";
            result.style.display = "block";
        } catch {
            error.textContent = "Could not check status. Refresh the page and try again.";
        } finally {
            submitButton.disabled = false;
        }
    });

    showCancellation.addEventListener("click", function () {
        showCancellation.style.display = "none";
        cancellationForm.style.display = "block";
        cancellationReason.focus();
    });

    document.getElementById("keepBooking").addEventListener("click", function () {
        cancellationForm.style.display = "none";
        cancellationReason.value = "";
        cancellationError.textContent = "";
        showCancellation.style.display = "inline-block";
    });

    cancellationForm.addEventListener("submit", async function (event) {
        event.preventDefault();
        cancellationError.textContent = "";
        if (!verifiedBooking || !cancellationReason.value.trim()) {
            cancellationError.textContent = "Please provide a reason for cancellation.";
            return;
        }

        const bookingToCancel = verifiedBooking;
        const reason = cancellationReason.value.trim();
        const submitButton = document.getElementById("submitCancellation");
        submitButton.disabled = true;
        try {
            const csrf = await getCsrfToken();
            const response = await fetch("/api/public/booking-status/cancel", {
                method: "POST",
                credentials: "same-origin",
                headers: { "Content-Type": "application/json", [csrf.headerName]: csrf.token },
                body: JSON.stringify({
                    reference: bookingToCancel.reference,
                    phone: bookingToCancel.phone,
                    reason: reason
                })
            });

            if (response.status === 403) {
                cancellationError.textContent = "Security check failed. Refresh the page and try again.";
                return;
            }

            const data = await response.json();
            if (!response.ok) {
                cancellationError.textContent = data.error || "Could not cancel this booking.";
                return;
            }

            verifiedBooking.status = "CANCELLED";
            document.getElementById("statusValue").textContent = "CANCELLED";
            cancellationForm.style.display = "none";
            cancellationActions.style.display = "block";
            showCancellation.style.display = "none";
            cancellationSuccess.textContent = data.message;
            cancellationSuccess.style.display = "block";
        } catch {
            cancellationError.textContent = "Could not cancel this booking. Please try again.";
        } finally {
            submitButton.disabled = false;
        }
    });
})();
