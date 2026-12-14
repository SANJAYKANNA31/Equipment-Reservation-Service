package com.internship.equipment.cli;

import com.internship.equipment.domain.DomainException;
import com.internship.equipment.domain.EquipmentItem;
import com.internship.equipment.domain.Reservation;
import com.internship.equipment.repository.CsvItemRepository;
import com.internship.equipment.repository.CsvReservationRepository;
import com.internship.equipment.repository.RepositoryException;
import com.internship.equipment.service.ReservationService;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public final class EquipmentReservationCli {
    private EquipmentReservationCli() {
    }

    public static void main(String[] args) {
        try {
            run(args);
        } catch (DomainException | RepositoryException | IllegalArgumentException | DateTimeParseException exception) {
            System.err.println("Error: " + exception.getMessage());
            System.exit(2);
        }
    }

    private static void run(String[] args) {
        if (args.length == 0) {
            printUsage();
            return;
        }
        Path root = Path.of(System.getProperty("user.dir"));
        CsvItemRepository items = new CsvItemRepository(root.resolve("items.csv"), root.resolve("data/items.csv"));
        CsvReservationRepository reservations = new CsvReservationRepository(root.resolve("data/reservations.csv"));
        ReservationService service = new ReservationService(items, reservations);
        switch (args[0]) {
            case "list-items" -> {
                requireCount(args, 1);
                for (EquipmentItem item : items.findAll()) {
                    System.out.printf("%s | %s | stock=%d%n", item.id(), item.name(), item.totalQuantity());
                }
            }
            case "availability" -> {
                requireCount(args, 4);
                int available = service.checkAvailability(args[1], LocalDate.parse(args[2]), LocalDate.parse(args[3]));
                System.out.printf("Available units: %d%n", available);
            }
            case "reserve" -> {
                requireCount(args, 6);
                Reservation reservation = service.reserve(args[1], args[2], LocalDate.parse(args[3]),
                        LocalDate.parse(args[4]), Integer.parseInt(args[5]));
                System.out.printf("Reservation created: %s (%s, quantity=%d)%n",
                        reservation.id(), reservation.status(), reservation.quantity());
            }
            case "cancel" -> {
                requireCount(args, 2);
                Reservation reservation = service.cancel(args[1]);
                System.out.printf("Reservation cancelled: %s%n", reservation.id());
            }
            case "list-reservations" -> {
                requireCount(args, 1);
                for (Reservation reservation : service.listReservations()) {
                    System.out.printf("%s | item=%s | user=%s | %s..%s | quantity=%d | %s%n",
                            reservation.id(), reservation.itemId(), reservation.userId(),
                            reservation.startDate(), reservation.endDate(), reservation.quantity(),
                            reservation.status());
                }
            }
            default -> throw new IllegalArgumentException("Unknown command: " + args[0]);
        }
    }

    private static void requireCount(String[] args, int expected) {
        if (args.length != expected) {
            throw new IllegalArgumentException("Wrong number of arguments for command " + args[0]);
        }
    }

    private static void printUsage() {
        System.out.println("""
                Equipment Reservation Service
                Commands:
                  list-items
                  availability <itemId> <startDate> <endDate>
                  reserve <itemId> <userId> <startDate> <endDate> <quantity>
                  cancel <reservationId>
                  list-reservations
                Dates must use YYYY-MM-DD. Range boundaries are inclusive.
                """);
    }
}
