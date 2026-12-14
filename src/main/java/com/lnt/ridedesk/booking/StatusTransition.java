package com.lnt.ridedesk.booking;

import java.util.Set;
import java.util.Map;

// Single source of truth for every allowed status move.
// Both the controller and future tests call this — the UI cannot bypass it.
public class StatusTransition {

    // Maps each status to the set of statuses it is allowed to move to.
    private static final Map<String, Set<String>> ALLOWED = Map.of(
        "REQUESTED", Set.of("ACCEPTED", "REJECTED"),
        "ACCEPTED",  Set.of("CANCELLED", "POSTED", "ASSIGNED"),
        "POSTED",    Set.of("ACCEPTED", "ASSIGNED"),
        "ASSIGNED",  Set.of("CANCELLED", "COMPLETED")
    );
    private static final Set<String> CUSTOMER_CANCELLABLE =
            Set.of("REQUESTED", "ACCEPTED", "POSTED", "ASSIGNED");

    // Returns true only if the move from → to is explicitly listed above.
    public static boolean canTransition(String from, String to) {
        if (from == null || to == null) return false;
        Set<String> allowed = ALLOWED.get(from.toUpperCase());
        return allowed != null && allowed.contains(to.toUpperCase());
    }

    public static boolean canCustomerCancel(String status) {
        return status != null && CUSTOMER_CANCELLABLE.contains(status.toUpperCase());
    }

    private StatusTransition() {} // utility class — no instances
}
