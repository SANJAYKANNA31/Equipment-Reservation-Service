# Architecture and use cases

## Requirements and domain model

The attached CareerSwami brief is authoritative. Inventory is P1 Projector
(2), T1 Tripod (3), and M1 Microphone (1). Reservation ranges are inclusive.
The quantities of all active reservations must be summed per item and day;
counting reservation records is not sufficient.

```text
EquipmentItem (1) ---------------- (0..*) Reservation
  id                                  id
  name                                itemId
  totalQuantity                       quantity
                                      startDate, endDate (inclusive)
                                      status: ACTIVE | CANCELLED
```

Overlap is `newStart <= existingEnd AND newEnd >= existingStart`. Its single
authoritative implementation is the documented `Reservation.overlaps` method.
The service evaluates demand at the start of the requested range and at each
overlapping reservation start within the range. Demand can only increase at
these dates, so this identifies the minimum availability across every day
without iterating through arbitrarily long date ranges.

## Layers

```text
CLI (argument parsing and output)
            |
            v
ReservationService (availability, per-day capacity, cancellation, logging)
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

### Reserve equipment

- **Preconditions:** Item exists; user/item IDs are nonblank; quantity is a
  positive integer no greater than total stock; dates are present and
  `endDate >= startDate`.
- **Success:** If requested quantity plus existing active demand fits stock on
  every inclusive day, persist an ACTIVE reservation and return its ID.
- **Failures:** Unknown item; blank identity; zero/negative or over-stock
  quantity; invalid dates; insufficient stock, reporting the first conflicting
  date; repository persistence error.

### Check availability

- **Preconditions:** Item exists; both dates are present and `endDate >=
  startDate`.
- **Success:** Return the minimum number of free units over the entire
  inclusive range, not just the value on its first day.
- **Failures:** Unknown item; invalid/missing date; repository read error.

### Cancel reservation

- **Preconditions:** Reservation exists and is ACTIVE.
- **Success:** Persist status CANCELLED; all later capacity checks stop counting
  its quantity.
- **Failures:** Unknown reservation; already cancelled; repository write error.

## Date, quantity, and status rules

For inclusive ranges, two reservations overlap when
`newStart <= existingEnd AND newEnd >= existingStart`. Thus days 2-6 and 6-9
conflict on day 6. Quantity zero or less and a reversed date range are refused
before persistence. Cancelled reservations remain for the audit trail but are
excluded from every capacity calculation.

## Persistence

On first startup, `items.csv` seeds `data/items.csv`. Active and cancelled
reservations are stored in `data/reservations.csv`. Writes use a temporary
sibling file and atomic replacement where supported. This avoids partial-file
writes but is not a cross-file transaction or backup strategy.

## Concurrency limits

`ReservationService` synchronizes each operation on its instance, so callers
sharing one service instance in a single JVM cannot race capacity checks and
writes. This is not a multi-process lock: independent processes can read stale
state and overbook. Multi-process deployments require a transactional database
and capacity checks under a database transaction/lock.

## Release notes

### 1.1.0
- Aligned the seed and usage examples with the CareerSwami inventory and
  required microphone day-6 partial-overlap refusal.
- Added conflict-date reporting and documented all operation failure paths.
