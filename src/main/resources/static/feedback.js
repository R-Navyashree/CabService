(function () {
    "use strict";

    const tokenMatch = window.location.pathname.match(/\/feedback\/([A-Za-z0-9_-]{43})$/);
    const form = document.getElementById("feedbackForm");
    const error = document.getElementById("feedbackError");
    let csrf = null;
    if (!tokenMatch) {
        error.textContent = "This feedback link is invalid, expired or already used.";
        return;
    }
    const token = tokenMatch[1];

    Promise.all([
        fetch("/api/csrf", { credentials: "same-origin" }).then(response => response.json()),
        fetch(`/api/feedback/${token}`, { credentials: "same-origin" })
            .then(response => response.json().then(data => ({ ok: response.ok, data })))
    ])
        .then(function (results) {
            csrf = results[0];
            if (!results[1].ok) throw new Error(results[1].data.error || "Feedback link unavailable.");
            document.getElementById("feedbackReference").textContent =
                "Booking " + results[1].data.bookingReference;
            form.style.display = "block";
        })
        .catch(function (failure) { error.textContent = failure.message; });

    form.addEventListener("submit", function (event) {
        event.preventDefault();
        error.textContent = "";
        if (!csrf) {
            error.textContent = "Security token not ready. Refresh and retry.";
            return;
        }
        fetch(`/api/feedback/${token}`, {
            method: "POST",
            credentials: "same-origin",
            headers: { "Content-Type": "application/json", [csrf.headerName]: csrf.token },
            body: JSON.stringify({
                rating: Number(document.getElementById("feedbackRating").value),
                comment: document.getElementById("feedbackComment").value.trim()
            })
        })
            .then(response => response.json().then(data => ({ ok: response.ok, data })))
            .then(function (response) {
                if (!response.ok) {
                    error.textContent = response.data.error || "Could not submit feedback.";
                    return;
                }
                form.style.display = "none";
                document.getElementById("feedbackComplete").style.display = "block";
            })
            .catch(function () { error.textContent = "Could not submit feedback. Try again later."; });
    });
})();
