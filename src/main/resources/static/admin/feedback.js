(function () {
    "use strict";

    document.getElementById("bookingsList").addEventListener("click", function (event) {
        const linkButton = event.target.closest(".btn-feedback-link");
        const viewButton = event.target.closest(".btn-view-feedback");
        if (linkButton) createLink(linkButton.dataset.id);
        if (viewButton) viewFeedback(viewButton.dataset.id);
    });

    function createLink(id) {
        if (!window._csrf) {
            window.alert("CSRF token not ready. Refresh and retry.");
            return;
        }
        const popup = window.open("about:blank", "_blank");
        fetch(`/api/admin/bookings/${id}/feedback-link`, {
            method: "POST",
            credentials: "same-origin",
            headers: { [window._csrf.headerName]: window._csrf.token }
        })
            .then(readJson)
            .then(function (link) {
                const whatsapp = "https://wa.me/91" + encodeURIComponent(link.customerPhone)
                    + "?text=" + encodeURIComponent(link.message);
                if (popup) {
                    popup.location = whatsapp;
                } else {
                    window.prompt("Feedback link (copy it into WhatsApp):", link.url);
                }
            })
            .catch(function (error) {
                if (popup) popup.close();
                window.alert(error.message || "Could not create feedback link.");
            });
    }

    function viewFeedback(id) {
        fetch(`/api/admin/bookings/${id}/feedback`, { credentials: "same-origin" })
            .then(readJson)
            .then(function (feedback) {
                window.alert("Customer feedback\nRating: " + feedback.rating
                    + "\nSubmitted: " + feedback.submittedAt
                    + "\nComment: " + (feedback.comment || "—"));
            })
            .catch(function (error) {
                window.alert(error.message || "Could not load feedback.");
            });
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
