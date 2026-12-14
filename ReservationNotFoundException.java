package com.internship.equipment.domain;

public class ReservationNotFoundException extends DomainException {
    public ReservationNotFoundException(String reservationId) {
        super("Reservation not found: " + reservationId);
    }
}
