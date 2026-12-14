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
    private static final LocalDate START = LocalDate.of(2026, 12, 20);
    private MemoryItems items;
    private MemoryReservations reservations;
    private ReservationService service;

    @BeforeEach
    void setUp() {
        items = new MemoryItems(new EquipmentItem("projector-01", "Projector", 2));
        reservations = new MemoryReservations();
        service = new ReservationService(items, reservations);
    }

    @Test
    void createsSuccessfulReservation() {
        Reservation reservation = service.reserve("projector-01", "user-1", START, START.plusDays(1), 1);
        assertEquals(1, reservation.quantity());
        assertEquals(1, service.checkAvailability("projector-01", START, START.plusDays(1)));
    }

    @Test
    void acceptsNonOverlappingReservationsOnSameItem() {
        service.reserve("projector-01", "user-1", START, START, 2);
        Reservation second = service.reserve("projector-01", "user-2", START.plusDays(1), START.plusDays(2), 2);
        assertEquals(2, second.quantity());
    }

    @Test
    void touchingBoundariesOverlapUnderInclusiveConvention() {
        service.reserve("projector-01", "user-1", START, START.plusDays(1), 2);
        assertThrows(InsufficientAvailabilityException.class,
                () -> service.reserve("projector-01", "user-2", START.plusDays(1), START.plusDays(2), 1));
    }

    @Test
    void acceptsConcurrentOverlappingReservationsWithinStock() {
        service.reserve("projector-01", "user-1", START, START.plusDays(2), 1);
        Reservation second = service.reserve("projector-01", "user-2", START.plusDays(1), START.plusDays(3), 1);
        assertEquals(1, second.quantity());
        assertEquals(0, service.checkAvailability("projector-01", START.plusDays(1), START.plusDays(2)));
    }

    @Test
    void rejectsOverbooking() {
        service.reserve("projector-01", "user-1", START, START.plusDays(2), 2);
        assertThrows(InsufficientAvailabilityException.class,
                () -> service.reserve("projector-01", "user-2", START.plusDays(1), START.plusDays(3), 1));
    }

    @Test
    void rejectsZeroAndNegativeQuantities() {
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("projector-01", "user-1", START, START, 0));
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("projector-01", "user-1", START, START, -1));
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("projector-01", "user-1", START.plusDays(1), START, 1));
    }

    @Test
    void rejectsUnknownItemId() {
        assertThrows(ItemNotFoundException.class,
                () -> service.reserve("unknown", "user-1", START, START, 1));
    }

    @Test
    void cancellationRestoresAvailability() {
        Reservation reservation = service.reserve("projector-01", "user-1", START, START.plusDays(1), 2);
        assertEquals(0, service.checkAvailability("projector-01", START, START.plusDays(1)));
        service.cancel(reservation.id());
        assertEquals(2, service.checkAvailability("projector-01", START, START.plusDays(1)));
    }

    @Test
    void duplicateCancellationIsReported() {
        Reservation reservation = service.reserve("projector-01", "user-1", START, START, 1);
        service.cancel(reservation.id());
        assertThrows(ReservationAlreadyCancelledException.class, () -> service.cancel(reservation.id()));
    }

    @Test
    void fileRepositoryStateSurvivesRecreation(@TempDir Path temp) throws Exception {
        Path seed = temp.resolve("items-seed.csv");
        Path itemFile = temp.resolve("data/items.csv");
        Path reservationFile = temp.resolve("data/reservations.csv");
        Files.writeString(seed, "item_id,name,total_quantity\nprojector-01,Projector,2\n");
        Reservation created = new ReservationService(
                new CsvItemRepository(seed, itemFile), new CsvReservationRepository(reservationFile))
                .reserve("projector-01", "user-1", START, START.plusDays(1), 1);

        ReservationService restarted = new ReservationService(
                new CsvItemRepository(seed, itemFile), new CsvReservationRepository(reservationFile));
        assertEquals(created, restarted.listReservations().get(0));
        assertEquals(1, restarted.checkAvailability("projector-01", START, START.plusDays(1)));
    }

    @Test
    void rejectsBlankUserId() {
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("projector-01", " ", START, START, 1));
        assertThrows(InvalidReservationException.class,
                () -> service.reserve("projector-01", "user\ninvalid", START, START, 1));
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
            service.reserve("projector-01", Thread.currentThread().getName(), START, START, 2);
            return true;
        } catch (InsufficientAvailabilityException exception) {
            return false;
        }
    }

    private static final class MemoryItems implements ItemRepository {
        private final Map<String, EquipmentItem> values = new LinkedHashMap<>();

        private MemoryItems(EquipmentItem item) {
            values.put(item.id(), item);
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
