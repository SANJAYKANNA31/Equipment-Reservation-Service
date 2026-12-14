package com.internship.equipment.domain;

public class InsufficientAvailabilityException extends DomainException {
    public InsufficientAvailabilityException(String itemId, int requested, int available) {
        super("Insufficient availability for item " + itemId + ": requested "
                + requested + ", available " + available);
    }
}
