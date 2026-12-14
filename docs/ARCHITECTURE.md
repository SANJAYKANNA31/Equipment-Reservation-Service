# Architecture and use cases

## Context and assumptions

The initial workspace contained no starter brief or CSV inputs. The project
baseline and conventions were therefore authored in `starter-brief.txt`.
Equipment inventory is seeded from the root `items.csv`; date ranges are
inclusive (`start <= day <= end`). Consequently, a reservation ending on the
same date another begins conflicts for that date.

## Layers

```text
CLI (argument parsing and output)
            |
            v
ReservationService (availability, capacity, cancellation, logging)
       /                 \
      v                   v
ItemRepository       ReservationRepository
      |                   |
      v                   v
CSV inventory       CSV reservation state
            |
            v
Domain (EquipmentItem, Reservation, status, invariants, overlap)
```

The domain has no CLI or file-system dependencies. The service coordinates
domain rules through repository interfaces. CSV adapters implement persistence,
and the CLI only parses arguments and formats output.

## Use cases

1. **Check availability:** Resolve the item, validate the date range, find
   active reservations overlapping the requested range, and return stock minus
   the peak reserved quantity. This is the number of units available for the
   entire requested range.
2. **Reserve equipment:** Resolve the item; validate identity, dates, and
   positive quantity; compute peak overlapping demand; reject if requested
   units exceed the remaining stock; persist an active reservation.
3. **Cancel reservation:** Resolve an existing reservation, reject repeat
   cancellation, persist the cancelled state, and stop counting it against
   capacity.
4. **Restart:** On first launch, copy `items.csv` to `data/items.csv`; load that
   inventory and `data/reservations.csv` on subsequent launches.

## Date and quantity rules

Overlap is `existing.start <= requested.end && requested.start <= existing.end`.
This is inclusive on both ends. Reservation quantity and inventory quantity
must be positive. A reservation's quantity cannot exceed total inventory or
the minimum available capacity across its date range.

## Concurrency and durability

`ReservationService` synchronizes each operation on its instance, so callers
sharing one service instance in a single JVM cannot race capacity checks and
writes. This is not a multi-process lock: two independent application
processes can read stale state and overbook. Deployments requiring multiple
processes should replace the CSV adapter with a transactional database and
enforce capacity under a database transaction/lock.

CSV writes use a temporary sibling file and atomic replacement where the file
system supports it. A non-atomic replacement fallback is used if atomic moves
are unsupported. This protects against partially written files but is not a
cross-file transaction or backup strategy.

## Release notes

### 1.0.0
- Added Java 17 domain and service layers, CSV-backed inventory and reservation
  repositories, CLI commands, and JUnit 5 boundary tests.
- Established inclusive ISO date ranges and single-JVM synchronization as
  explicit project conventions.
