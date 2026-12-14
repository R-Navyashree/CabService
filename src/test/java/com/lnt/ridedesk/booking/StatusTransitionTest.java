package com.lnt.ridedesk.booking;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusTransitionTest {

    @Test
    void allowsThePostedWorkflowTransitions() {
        assertTrue(StatusTransition.canTransition("ACCEPTED", "POSTED"));
        assertTrue(StatusTransition.canTransition("POSTED", "ACCEPTED"));
        assertTrue(StatusTransition.canTransition("POSTED", "ASSIGNED"));
        assertTrue(StatusTransition.canTransition("POSTED", "assigned"));
    }

    @Test
    void rejectsTransitionsOutsideThePostedWorkflow() {
        assertFalse(StatusTransition.canTransition("POSTED", "COMPLETED"));
        assertFalse(StatusTransition.canTransition("POSTED", "CANCELLED"));
        assertFalse(StatusTransition.canTransition("ASSIGNED", "POSTED"));
        assertFalse(StatusTransition.canTransition("REJECTED", "POSTED"));
        assertFalse(StatusTransition.canTransition(null, "POSTED"));
    }

    @Test
    void allowsCustomerCancellationOnlyBeforeOrAfterAssignmentUntilCompletion() {
        assertTrue(StatusTransition.canCustomerCancel("REQUESTED"));
        assertTrue(StatusTransition.canCustomerCancel("ACCEPTED"));
        assertTrue(StatusTransition.canCustomerCancel("POSTED"));
        assertTrue(StatusTransition.canCustomerCancel("ASSIGNED"));
        assertFalse(StatusTransition.canCustomerCancel("REJECTED"));
        assertFalse(StatusTransition.canCustomerCancel("COMPLETED"));
        assertFalse(StatusTransition.canCustomerCancel("CANCELLED"));
    }
}
