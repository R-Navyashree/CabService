// booking.js — handles form submission, validation feedback, and WhatsApp link

(function () {
    "use strict";

    const revealElements = document.querySelectorAll("[data-reveal]");
    if (typeof window.IntersectionObserver === "function") {
        document.documentElement.classList.add("js-motion");
        const revealObserver = new IntersectionObserver(function (entries) {
            entries.forEach(function (entry) {
                if (entry.isIntersecting) {
                    entry.target.classList.add("is-visible");
                    revealObserver.unobserve(entry.target);
                }
            });
        }, { threshold: 0.12, rootMargin: "0px 0px -24px 0px" });

        revealElements.forEach(function (element, index) {
            element.style.setProperty("--reveal-delay", `${(index % 3) * 80}ms`);
            revealObserver.observe(element);
        });
    } else {
        revealElements.forEach(element => element.classList.add("is-visible"));
    }

    const form       = document.getElementById("bookingForm");
    const submitBtn  = document.getElementById("submitBtn");
    const formError  = document.getElementById("form-error");
    const formSection    = document.getElementById("form-section");
    const successSection = document.getElementById("success-section");
    const referenceDisplay = document.getElementById("referenceDisplay");
    const whatsappBtn    = document.getElementById("whatsappBtn");
    const newBookingBtn  = document.getElementById("newBookingBtn");
    const contactFallback = document.getElementById("contactFallback");

    document.querySelectorAll("[data-trip-type]").forEach(function (link) {
        link.addEventListener("click", function () {
            document.getElementById("tripType").value = link.dataset.tripType;
            if (link.dataset.carType) {
                document.getElementById("carType").value = link.dataset.carType;
            }
        });
    });

    const businessWhatsAppLinks = document.querySelectorAll("[data-business-whatsapp]");
    if (businessWhatsAppLinks.length > 0) {
        fetch("/api/config", { credentials: "same-origin" })
            .then(function (response) {
                if (!response.ok) throw new Error("Could not load contact details.");
                return response.json();
            })
            .then(function (config) {
                const number = String(config.whatsappNumber || "").replace(/\D/g, "");
                if (!number) throw new Error("WhatsApp contact is not configured.");
                businessWhatsAppLinks.forEach(function (link) {
                    link.href = "https://wa.me/" + number;
                    link.target = "_blank";
                    link.rel = "noopener noreferrer";
                    link.style.display = "inline-flex";
                });
            })
            .catch(function () {
                contactFallback.textContent =
                    "WhatsApp contact is unavailable right now. You can still send a booking request above.";
            });
    }

    // Set the datetime-local minimum to right now so past times are blocked in the picker
    const pickupTimeInput = document.getElementById("pickupTime");
    const now = new Date();
    now.setMinutes(now.getMinutes() - now.getTimezoneOffset()); // local time
    pickupTimeInput.min = now.toISOString().slice(0, 16);

    // --- Form submission ---
    form.addEventListener("submit", async function (e) {
        e.preventDefault();
        clearErrors();

        const data = {
            customerName:  field("customerName"),
            phone:         field("phone"),
            tripType:      field("tripType"),
            pickup:        field("pickup"),
            dropLocation:  field("dropLocation"),
            pickupTime:    field("pickupTime"),   // sent as "2026-12-15T06:00"
            carType:       field("carType"),
            website:       field("website"),
        };

        // Client-side validation (mirrors the server checks)
        const errors = validate(data);
        if (Object.keys(errors).length > 0) {
            showFieldErrors(errors);
            return;
        }

        submitBtn.disabled = true;
        submitBtn.textContent = "Submitting…";

        try {
            const csrfResponse = await fetch("/api/csrf", { credentials: "same-origin" });
            const csrf = await csrfResponse.json();
            if (!csrfResponse.ok) throw new Error("Could not load security token.");
            const response = await fetch("/api/bookings", {
                method: "POST",
                credentials: "same-origin",
                headers: {
                    "Content-Type": "application/json",
                    [csrf.headerName]: csrf.token
                },
                body: JSON.stringify(data),
            });

            const result = await response.json();

            if (response.ok) {
                showSuccess(result.reference, data);
            } else {
                formError.textContent = result.error || "Something went wrong. Please try again.";
                submitBtn.disabled = false;
                submitBtn.textContent = "Request Booking";
            }
        } catch (err) {
            formError.textContent = "Could not reach the server. Check your connection and try again.";
            submitBtn.disabled = false;
            submitBtn.textContent = "Request Booking";
        }
    });

    // --- Show success panel ---
    function showSuccess(reference, data) {
        formSection.style.display = "none";
        successSection.style.display = "block";
        referenceDisplay.textContent = reference;

        // Build the WhatsApp message
        const message = buildWhatsAppMessage(reference, data);

        // Fetch the business number from the server, then set the button href
        fetch("/api/config")
            .then(r => r.json())
            .then(config => {
                const url = `https://wa.me/${config.whatsappNumber}?text=${encodeURIComponent(message)}`;
                whatsappBtn.onclick = () => window.open(url, "_blank");
            })
            .catch(() => {
                // If config fetch fails, hide the WhatsApp button gracefully
                whatsappBtn.style.display = "none";
            });
    }

    // --- Build pre-filled WhatsApp message ---
    function buildWhatsAppMessage(reference, data) {
        // Format "2026-12-15T06:00" → "2026-12-15 06:00"
        const dateTime = data.pickupTime.replace("T", " ");

        return [
            "New Booking Request",
            `Reference: ${reference}`,
            `Name: ${data.customerName}`,
            `Phone: ${data.phone}`,
            `Trip: ${data.tripType.replace("_", " ")}`,
            `Pickup: ${data.pickup}`,
            `Drop: ${data.dropLocation}`,
            `Date & Time: ${dateTime}`,
            `Car: ${window.vehicleTypeLabel(data.carType)}`,
        ].join("\n");
    }

    // --- Reset form for another booking ---
    newBookingBtn.addEventListener("click", function () {
        form.reset();
        clearErrors();
        submitBtn.disabled = false;
        submitBtn.textContent = "Request Booking";
        successSection.style.display = "none";
        formSection.style.display = "block";
    });

    // --- Client-side validation ---
    function validate(data) {
        const errors = {};
        if (!data.customerName) errors.customerName = "Name is required.";
        else if (data.customerName.length > 100) errors.customerName = "Name is too long.";
        if (!data.phone)        errors.phone = "Phone is required.";
        else if (!/^\d{10}$/.test(data.phone)) errors.phone = "Must be a 10-digit number.";
        if (!data.tripType)     errors.tripType = "Select a trip type.";
        if (!data.pickup)       errors.pickup = "Pickup location is required.";
        else if (data.pickup.length > 255) errors.pickup = "Pickup location is too long.";
        if (!data.dropLocation) errors.dropLocation = "Drop location is required.";
        else if (data.dropLocation.length > 255) errors.dropLocation = "Drop location is too long.";
        if (!data.pickupTime)   errors.pickupTime = "Select a pickup date and time.";
        else if (new Date(data.pickupTime) <= new Date()) errors.pickupTime = "Must be a future date and time.";
        if (!data.carType)      errors.carType = "Select a car type.";
        return errors;
    }

    // --- Helpers ---
    function field(id) {
        return document.getElementById(id).value.trim();
    }

    function clearErrors() {
        document.querySelectorAll(".field-error").forEach(el => el.textContent = "");
        document.querySelectorAll(".invalid").forEach(el => el.classList.remove("invalid"));
        formError.textContent = "";
    }

    function showFieldErrors(errors) {
        Object.entries(errors).forEach(([fieldName, message]) => {
            const errEl = document.getElementById("err-" + fieldName);
            const inputEl = document.getElementById(fieldName);
            if (errEl) errEl.textContent = message;
            if (inputEl) inputEl.classList.add("invalid");
        });
    }

})();
