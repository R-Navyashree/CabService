package com.lnt.ridedesk.admin;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

// Calculates a suggested fare from the rates table.
// All arithmetic uses BigDecimal — no floating point at any step.
@Service
public class FareService {

    private final RateRepository rateRepo;

    public FareService(RateRepository rateRepo) {
        this.rateRepo = rateRepo;
    }

    // Returns the suggested fare for a given car type, trip type and distance.
    // Throws IllegalArgumentException if no rate exists for that combination.
    public FareEstimate estimate(String carType, String tripType, BigDecimal distanceKm) {

        if (distanceKm == null || distanceKm.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Distance must be greater than zero.");
        }

        Optional<Rate> rateOpt = rateRepo.findByCarAndTrip(carType, tripType);
        if (rateOpt.isEmpty()) {
            throw new IllegalArgumentException(
                "No rate set for " + carType + " / " + tripType +
                ". Set a rate in the Rates tab first."
            );
        }

        Rate rate = rateOpt.get();

        // suggested = baseFare + (distanceKm × perKmRate)
        // then apply the floor: MAX(suggested, minFare)
        BigDecimal calculated = rate.getBaseFare()
                .add(distanceKm.multiply(rate.getPerKmRate()))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal suggested = calculated.max(rate.getMinFare());

        return new FareEstimate(suggested, rate);
    }

    // Returned to the controller — carries the fare and the rate that was used.
    public record FareEstimate(BigDecimal suggestedFare, Rate rate) {}
}
