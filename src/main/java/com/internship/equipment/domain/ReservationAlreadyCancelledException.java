package com.internship.equipment.domain;

public class ReservationAlreadyCancelledException extends DomainException {
    public ReservationAlreadyCancelledException(String reservationId) {
        super("Reservation is already cancelled: " + reservationId);
    }
}
