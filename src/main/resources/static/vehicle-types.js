(function () {
    "use strict";

    const labels = Object.freeze({
        SEDAN: "Sedan",
        SUV: "SUV",
        INNOVA: "Toyota Innova",
        INNOVA_HYCROSS: "Toyota Innova Hycross",
        INNOVA_CRYSTA: "Toyota Innova Crysta",
        ERTIGA: "Maruti Suzuki Ertiga",
        SWIFT_DZIRE: "Maruti Suzuki Swift Dzire",
        TT: "TT",
        TRAVELLER: "Traveller"
    });

    window.vehicleTypeLabel = function (value) {
        if (!value) return "Not set";
        const normalized = String(value).trim().toUpperCase();
        return labels[normalized] || String(value).trim();
    };
})();
