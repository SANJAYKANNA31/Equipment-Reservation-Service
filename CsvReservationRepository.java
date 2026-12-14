package com.internship.equipment.repository;

import com.internship.equipment.domain.Reservation;
import com.internship.equipment.domain.ReservationStatus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CsvReservationRepository implements ReservationRepository {
    private static final String HEADER = "reservation_id,item_id,user_id,start_date,end_date,quantity,status";
    private final Path storageFile;
    private final Map<String, Reservation> reservations = new LinkedHashMap<>();

    public CsvReservationRepository(Path storageFile) {
        this.storageFile = storageFile;
        try {
            Files.createDirectories(storageFile.toAbsolutePath().getParent());
            if (Files.notExists(storageFile)) {
                CsvFiles.writeAtomically(storageFile, List.of(HEADER));
            }
            List<String> lines = Files.readAllLines(storageFile, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !HEADER.equals(lines.get(0))) {
                throw new RepositoryException("Invalid reservation CSV header in " + storageFile);
            }
            for (int i = 1; i < lines.size(); i++) {
                List<String> values = CsvFormat.decode(lines.get(i));
                if (values.size() != 7) {
                    throw new RepositoryException(
                            "Invalid reservation CSV row " + (i + 1) + " in " + storageFile);
                }
                Reservation reservation = new Reservation(
                        values.get(0), values.get(1), values.get(2),
                        LocalDate.parse(values.get(3)), LocalDate.parse(values.get(4)),
                        Integer.parseInt(values.get(5)), ReservationStatus.valueOf(values.get(6)));
                if (reservations.putIfAbsent(reservation.id(), reservation) != null) {
                    throw new RepositoryException("Duplicate reservation ID: " + reservation.id());
                }
            }
        } catch (IOException | IllegalArgumentException | DateTimeParseException exception) {
            throw new RepositoryException("Unable to load reservations from " + storageFile, exception);
        }
    }

    @Override
    public synchronized Optional<Reservation> findById(String reservationId) {
        return Optional.ofNullable(reservations.get(reservationId));
    }

    @Override
    public synchronized List<Reservation> findAll() {
        return List.copyOf(reservations.values());
    }

    @Override
    public synchronized void save(Reservation reservation) {
        Map<String, Reservation> updated = new LinkedHashMap<>(reservations);
        updated.put(reservation.id(), reservation);
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        updated.values().forEach(value -> lines.add(CsvFormat.encode(List.of(
                value.id(), value.itemId(), value.userId(), value.startDate().toString(),
                value.endDate().toString(), Integer.toString(value.quantity()), value.status().name()))));
        CsvFiles.writeAtomically(storageFile, lines);
        reservations.clear();
        reservations.putAll(updated);
    }
}
