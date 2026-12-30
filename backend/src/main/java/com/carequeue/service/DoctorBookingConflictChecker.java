package com.carequeue.service;

import java.util.UUID;

/**
 * Internal hook for checking active appointment conflicts before doctor deactivation (Week 4 / Sprint 3).
 */
public interface DoctorBookingConflictChecker {
    void ensureNoActiveBookingsForDeactivation(UUID doctorId);
}
