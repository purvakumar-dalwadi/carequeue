package com.carequeue.service;

import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Default Week 3 no-op conflict checker until Sprint 3 appointments are introduced.
 */
@Component
public class NoOpDoctorBookingConflictChecker implements DoctorBookingConflictChecker {
    @Override
    public void ensureNoActiveBookingsForDeactivation(UUID doctorId) {
        // Intentional no-op in Sprint 2 Week 3; Sprint 3/4 will wire appointment conflict checks.
    }
}
