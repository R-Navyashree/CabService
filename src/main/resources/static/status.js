(function () {
    "use strict";

    const form = document.getElementById("statusForm");
    const error = document.getElementById("statusError");
    const result = document.getElementById("statusResult");
    let csrf = null;

    fetch("/api/csrf", { credentials: "same-origin" })
        .then(response => response.json().then(data => ({ ok: response.ok, data })))
        .then(function (value) {
            if (!value.ok) throw new Error("Could not load security token.");
            csrf = value.data;
        })
        .catch(function () { error.textContent = "Could not load security token. Refresh the page."; });

    form.addEventListener("submit", function (event) {
        event.preventDefault();
        error.textContent = "";
        result.style.display = "none";
        if (!csrf) {
            error.textContent = "Security token not ready. Refresh and retry.";
            return;
        }
        fetch("/api/public/booking-status", {
            method: "POST",
            credentials: "same-origin",
            headers: { "Content-Type": "application/json", [csrf.headerName]: csrf.token },
            body: JSON.stringify({
                reference: document.getElementById("statusReference").value.trim(),
                phone: document.getElementById("statusPhone").value.trim()
            })
        })
            .then(response => response.json().then(data => ({ ok: response.ok, status: response.status, data })))
            .then(function (response) {
                if (!response.ok) {
                    error.textContent = response.data.error || "Status check failed.";
                    return;
                }
                document.getElementById("statusValue").textContent = response.data.status;
                document.getElementById("tripDateValue").textContent = response.data.tripDate;
                result.style.display = "block";
            })
            .catch(function () { error.textContent = "Could not check status. Try again later."; });
    });
})();
