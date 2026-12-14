package com.internship.equipment.domain;

import java.time.LocalDate;

public class InsufficientAvailabilityException extends DomainException {
    public InsufficientAvailabilityException(
            String itemId, LocalDate conflictDate, int requested, int available) {
        super("Insufficient availability for item " + itemId + " on " + conflictDate
                + ": requested " + requested + ", available " + available);
    }
}
