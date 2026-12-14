package com.internship.equipment.service;

import com.internship.equipment.domain.EquipmentItem;
import com.internship.equipment.domain.InsufficientAvailabilityException;
import com.internship.equipment.domain.ItemNotFoundException;
import com.internship.equipment.domain.InvalidReservationException;
import com.internship.equipment.domain.Reservation;
import com.internship.equipment.domain.ReservationNotFoundException;
import com.internship.equipment.domain.ReservationStatus;
import com.internship.equipment.repository.ItemRepository;
import com.internship.equipment.repository.ReservationRepository;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ReservationService {
    private static final Logger LOGGER = Logger.getLogger(ReservationService.class.getName());
    private final ItemRepository itemRepository;
    private final ReservationRepository reservationRepository;

    public ReservationService(ItemRepository itemRepository, ReservationRepository reservationRepository) {
        this.itemRepository = itemRepository;
        this.reservationRepository = reservationRepository;
    }

    public synchronized int checkAvailability(String itemId, LocalDate startDate, LocalDate endDate) {
        EquipmentItem item = requireItem(itemId);
        validateRange(startDate, endDate);
        long peakReserved = peakReservedQuantity(itemId, startDate, endDate);
        return (int) Math.max(0, item.totalQuantity() - peakReserved);
    }

    public synchronized Reservation reserve(
            String itemId, String userId, LocalDate startDate, LocalDate endDate, int quantity) {
        EquipmentItem item = requireItem(itemId);
        item.requireValidQuantity(quantity);
        validateRange(startDate, endDate);
        long available = Math.max(0, item.totalQuantity() - peakReservedQuantity(itemId, startDate, endDate));
        if (quantity > available) {
            InsufficientAvailabilityException exception =
                    new InsufficientAvailabilityException(itemId, quantity, (int) available);
            LOGGER.log(Level.WARNING, "Reservation rejected for item {0}: {1}",
                    new Object[]{itemId, exception.getMessage()});
            throw exception;
        }
        Reservation reservation = Reservation.active(
                UUID.randomUUID().toString(), itemId, userId, startDate, endDate, quantity);
        reservationRepository.save(reservation);
        LOGGER.log(Level.INFO, "Reservation {0} created for item {1}",
                new Object[]{reservation.id(), itemId});
        return reservation;
    }

    public synchronized Reservation cancel(String reservationId) {
        Reservation existing = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ReservationNotFoundException(reservationId));
        Reservation cancelled = existing.cancel();
        reservationRepository.save(cancelled);
        LOGGER.log(Level.INFO, "Reservation {0} cancelled", reservationId);
        return cancelled;
    }

    public synchronized List<Reservation> listReservations() {
        return reservationRepository.findAll().stream()
                .sorted(Comparator.comparing(Reservation::startDate).thenComparing(Reservation::id))
                .toList();
    }

    private EquipmentItem requireItem(String itemId) {
        return itemRepository.findById(itemId).orElseThrow(() -> new ItemNotFoundException(itemId));
    }

    private long peakReservedQuantity(String itemId, LocalDate startDate, LocalDate endDate) {
        List<Reservation> active = reservationRepository.findAll().stream()
                .filter(reservation -> reservation.itemId().equals(itemId))
                .filter(reservation -> reservation.status() == ReservationStatus.ACTIVE)
                .filter(reservation -> reservation.overlaps(startDate, endDate))
                .toList();
        long peak = 0;
        for (LocalDate candidate : active.stream()
                .map(Reservation::startDate)
                .filter(date -> !date.isBefore(startDate) && !date.isAfter(endDate))
                .distinct()
                .toList()) {
            long reservedAtDate = active.stream()
                    .filter(reservation -> !reservation.startDate().isAfter(candidate)
                            && !reservation.endDate().isBefore(candidate))
                    .mapToLong(Reservation::quantity)
                    .sum();
            peak = Math.max(peak, reservedAtDate);
        }
        long reservedAtStart = active.stream()
                .filter(reservation -> !reservation.startDate().isAfter(startDate)
                        && !reservation.endDate().isBefore(startDate))
                .mapToLong(Reservation::quantity)
                .sum();
        return Math.max(peak, reservedAtStart);
    }

    private static void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new InvalidReservationException("Start date and end date are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new InvalidReservationException("End date must be on or after start date");
        }
    }
}
