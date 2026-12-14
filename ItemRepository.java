package com.internship.equipment.repository;

import com.internship.equipment.domain.EquipmentItem;

import java.util.List;
import java.util.Optional;

public interface ItemRepository {
    Optional<EquipmentItem> findById(String itemId);

    List<EquipmentItem> findAll();
}
