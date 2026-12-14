package com.lnt.ridedesk.admin;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record MonthlyReport(String month,
                            Map<String, Long> bookingsByStatus,
                            long completedTrips,
                            BigDecimal revenue,
                            BigDecimal commission,
                            BigDecimal passThroughCollected,
                            BigDecimal outstandingBalances,
                            long cancellations,
                            Map<String, Long> tripsByPackage,
                            Map<String, Long> tripsBySource,
                            Map<String, Long> tripsPerDriver,
                            List<MonthlyTripRow> trips) {}
