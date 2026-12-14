package com.internship.equipment.repository;

import com.internship.equipment.domain.Reservation;

import java.util.List;
import java.util.Optional;

public interface ReservationRepository {
    Optional<Reservation> findById(String reservationId);

    List<Reservation> findAll();

    void save(Reservation reservation);
}
