package com.internship.equipment.domain;

public class InvalidReservationException extends DomainException {
    public InvalidReservationException(String message) {
        super(message);
    }
}
