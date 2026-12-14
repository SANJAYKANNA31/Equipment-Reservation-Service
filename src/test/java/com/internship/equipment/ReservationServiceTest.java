package com.internship.equipment;

import com.internship.equipment.domain.EquipmentItem;
import com.internship.equipment.domain.InsufficientAvailabilityException;
import com.internship.equipment.domain.InvalidReservationException;
import com.internship.equipment.domain.ItemNotFoundException;
import com.internship.equipment.domain.Reservation;
import com.internship.equipment.domain.ReservationAlreadyCancelledException;
import com.internship.equipment.repository.CsvItemRepository;
import com.internship.equipment.repository.CsvReservationRepository;
import com.internship.equipment.repository.ItemRepository;
import com.internship.equipment.repository.ReservationRepository;
import com.internship.equipment.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationServiceTest {
    private static final LocalDate START = LocalDate.of(2026, 12, 1);
    private MemoryItems items;
    private MemoryReservations reservations;
    private ReservationService service;

    @BeforeEach
    void setUp() {
        items = new MemoryItems(
                new EquipmentItem("P1", "Projector", 2),
                new EquipmentItem("M1", "Microphone", 1));
        reservations = new MemoryReservations();
        service = new ReservationService(items, reservations);
    }

    @Test
    void createsSuccessfulReservation() {
        Reservation reservation = service.reserve("P1", "user-1", START, START.plusDays(1), 1);
        assertEquals(1, reservation.quantity());
        assertEquals(1, service.checkAvailability("P1", START, START.plusDays(1)));
    }

    @Test
    void acceptsNonOverlappingReservationsOnSameItem() {
        service.reserve("P1", "user-1", START, START, 2);
        Reservation second = service.reserve("P1", "user-2", START.plusDays(1), START.plusDays(2), 2);
        assertEquals(2, second.quantity());
    }

    @Test
    void touchingBoundariesOverlapUnderInclusiveConvention() {
        service.reserve("P1", "user-1", START, START.plusDays(1), 2);
        assertThrows(InsufficientAvailabilityException.class,
                () -> service.reserve("P1", "user-2", START.plusDays(1), START.plusDays(2), 1));
    }

    @Test
    void acceptsConcurrentOverlappingReservationsWithinStock() {
        service.reserve("P1", "user-1", START, START.plusDays(2), 1);
        Reservation second = service.reserve("P1", "user-2", START.plusDays(1), START.plusDays(3), 1);
        assertEquals(1, second.quantity());
        assertEquals(0, service.checkAvailability("P1", START.plusDays(1), START.plusDays(2)));
    }

    @Test
    void rejectsOverbooking() {
        service.reserve("P1", "user-1", START, START.plusDays(2), 2);
        assertThrows(InsufficientAvailabilityException.class,
                () -> service.reserve("P1", "user-2", START.plusDays(1), START.plusDays(3), 1));
    }

    @Test
    void refusesPartialOverlapOnSingleMicrophoneDaySix() {
        LocalDate day2 = LocalDate.of(2026, 12, 2);
        LocalDate day6 = LocalDate.of(2026, 12, 6);
        service.reserve("M1", "user-1", day2, day6, 1);

        InsufficientAvailabilityException exception = assertThrows(InsufficientAvailabilityException.class,
                () -> service.reserve("M1", "user-2", day6, LocalDate.of(2026, 12, 9), 1));

        assertEquals("Insufficient availability for item M1 on 2026-12-06: requested 1, available 0",
                exception.getMessage());
    }

    @Test
    void rejectsZeroAndNegativeQuantities() {
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("P1", "user-1", START, START, 0));
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("P1", "user-1", START, START, -1));
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("P1", "user-1", START.plusDays(1), START, 1));
    }

    @Test
    void rejectsUnknownItemId() {
        assertThrows(ItemNotFoundException.class,
                () -> service.reserve("unknown", "user-1", START, START, 1));
    }

    @Test
    void cancellationRestoresAvailability() {
        Reservation reservation = service.reserve("P1", "user-1", START, START.plusDays(1), 2);
        assertEquals(0, service.checkAvailability("P1", START, START.plusDays(1)));
        service.cancel(reservation.id());
        assertEquals(2, service.checkAvailability("P1", START, START.plusDays(1)));
    }

    @Test
    void duplicateCancellationIsReported() {
        Reservation reservation = service.reserve("P1", "user-1", START, START, 1);
        service.cancel(reservation.id());
        assertThrows(ReservationAlreadyCancelledException.class, () -> service.cancel(reservation.id()));
    }

    @Test
    void fileRepositoryStateSurvivesRecreation(@TempDir Path temp) throws Exception {
        Path seed = temp.resolve("items-seed.csv");
        Path itemFile = temp.resolve("data/items.csv");
        Path reservationFile = temp.resolve("data/reservations.csv");
        Files.writeString(seed, "item_id,name,total_quantity\nP1,Projector,2\n");
        Reservation created = new ReservationService(
                new CsvItemRepository(seed, itemFile), new CsvReservationRepository(reservationFile))
                .reserve("P1", "user-1", START, START.plusDays(1), 1);

        ReservationService restarted = new ReservationService(
                new CsvItemRepository(seed, itemFile), new CsvReservationRepository(reservationFile));
        assertEquals(created, restarted.listReservations().get(0));
        assertEquals(1, restarted.checkAvailability("P1", START, START.plusDays(1)));
    }

    @Test
    void rejectsBlankUserId() {
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("P1", " ", START, START, 1));
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("P1", "user\ninvalid", START, START, 1));
    }

    @Test
    void concurrentCallsCannotOverbookStock() throws Exception {
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(() -> tryReserveTogether(ready, start));
            Future<Boolean> second = executor.submit(() -> tryReserveTogether(ready, start));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            int accepted = (first.get(5, TimeUnit.SECONDS) ? 1 : 0)
                    + (second.get(5, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, accepted);
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean tryReserveTogether(CountDownLatch ready, CountDownLatch start) throws InterruptedException {
        ready.countDown();
        start.await();
        try {
            service.reserve("P1", Thread.currentThread().getName(), START, START, 2);
            return true;
        } catch (InsufficientAvailabilityException exception) {
            return false;
        }
    }

    private static final class MemoryItems implements ItemRepository {
        private final Map<String, EquipmentItem> values = new LinkedHashMap<>();

        private MemoryItems(EquipmentItem... items) {
            for (EquipmentItem item : items) {
                values.put(item.id(), item);
            }
        }

        @Override
        public Optional<EquipmentItem> findById(String itemId) {
            return Optional.ofNullable(values.get(itemId));
        }

        @Override
        public List<EquipmentItem> findAll() {
            return List.copyOf(values.values());
        }
    }

    private static final class MemoryReservations implements ReservationRepository {
        private final Map<String, Reservation> values = new LinkedHashMap<>();

        @Override
        public Optional<Reservation> findById(String reservationId) {
            return Optional.ofNullable(values.get(reservationId));
        }

        @Override
        public List<Reservation> findAll() {
            return List.copyOf(values.values());
        }

        @Override
        public void save(Reservation reservation) {
            values.put(reservation.id(), reservation);
        }
    }
}
