package com.internship.equipment.domain;

public class ItemNotFoundException extends DomainException {
    public ItemNotFoundException(String itemId) {
        super("Equipment item not found: " + itemId);
    }
}
