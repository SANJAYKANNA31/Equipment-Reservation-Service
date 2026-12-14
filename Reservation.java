package com.internship.equipment.domain;

import java.time.LocalDate;

public record Reservation(
        String id,
        String itemId,
        String userId,
        LocalDate startDate,
        LocalDate endDate,
        int quantity,
        ReservationStatus status) {

    public Reservation {
        requireText(id, "Reservation ID");
        requireText(itemId, "Item ID");
        requireText(userId, "User ID");
        if (startDate == null || endDate == null) {
            throw new InvalidReservationException("Start date and end date are required");
        }
        if (status == null) {
            throw new InvalidReservationException("Reservation status is required");
        }
        if (endDate.isBefore(startDate)) {
            throw new InvalidReservationException("End date must be on or after start date");
        }
        if (quantity <= 0) {
            throw new InvalidReservationException("Reservation quantity must be positive");
        }
    }

    public static Reservation active(
            String id, String itemId, String userId, LocalDate startDate, LocalDate endDate, int quantity) {
        return new Reservation(id, itemId, userId, startDate, endDate, quantity, ReservationStatus.ACTIVE);
    }

    public boolean overlaps(LocalDate requestedStart, LocalDate requestedEnd) {
        return !endDate.isBefore(requestedStart) && !startDate.isAfter(requestedEnd);
    }

    public boolean overlaps(Reservation other) {
        return overlaps(other.startDate, other.endDate);
    }

    public Reservation cancel() {
        if (status == ReservationStatus.CANCELLED) {
            throw new ReservationAlreadyCancelledException(id);
        }
        return new Reservation(id, itemId, userId, startDate, endDate, quantity, ReservationStatus.CANCELLED);
    }

    private static void requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new InvalidReservationException(label + " must not be blank");
        }
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new InvalidReservationException(label + " must not contain line breaks");
        }
    }
}
