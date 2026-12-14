package com.internship.equipment.domain;

public record EquipmentItem(String id, String name, int totalQuantity) {
    public EquipmentItem {
        requireText(id, "Item ID");
        requireText(name, "Item name");
        if (totalQuantity <= 0) {
            throw new InvalidEquipmentItemException("Total quantity must be positive");
        }
    }

    private static void requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new InvalidEquipmentItemException(label + " must not be blank");
        }
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new InvalidEquipmentItemException(label + " must not contain line breaks");
        }
    }

    public void requireValidQuantity(int quantity) {
        if (quantity <= 0) {
            throw new InvalidReservationException("Reservation quantity must be positive");
        }
        if (quantity > totalQuantity) {
            throw new InvalidReservationException(
                    "Reservation quantity cannot exceed total stock of " + totalQuantity);
        }
    }
}
