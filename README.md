# Equipment Reservation Service

A Java 17/Maven command-line service for reserving equipment against a
quantity-limited inventory. This workspace had no supplied brief or worksheets;
the baseline assumptions and worksheet headers are recorded in
[`starter-brief.txt`](starter-brief.txt).

## Prerequisites

- JDK 17 or newer (`java -version`)
- Maven 3.8 or newer (`mvn -version`)

## Build and test

From the project root:

```powershell
mvn test
mvn package
```

## Run

Maven runs the CLI with `exec:java`:

```powershell
mvn exec:java "-Dexec.args=list-items"
mvn exec:java "-Dexec.args=availability projector-01 2026-12-20 2026-12-22"
```

Dates use ISO format (`YYYY-MM-DD`). Runtime files are created under `data\`.
The inventory is copied from root `items.csv` to `data\items.csv` on first
launch; later launches retain the persisted copy. Reservations are stored in
`data\reservations.csv`.

## Demo walkthrough

Use the seeded `projector-01` item, which has two units. In PowerShell, clear
existing runtime state first if you want to reproduce the demo from a clean
start:

```powershell
Remove-Item data\items.csv, data\reservations.csv -ErrorAction SilentlyContinue
```

Make a successful two-unit reservation:

```powershell
mvn exec:java "-Dexec.args=reserve projector-01 demo-user 2026-12-20 2026-12-22 2"
```

The output includes the generated reservation ID. Now try to reserve one more
unit over an overlapping date:

```powershell
mvn exec:java "-Dexec.args=reserve projector-01 another-user 2026-12-22 2026-12-24 1"
```

This is rejected: ranges are **inclusive**, so both requests cover
`2026-12-22`. Availability can be inspected with:

```powershell
mvn exec:java "-Dexec.args=availability projector-01 2026-12-20 2026-12-22"
```

Other commands:

```powershell
mvn exec:java "-Dexec.args=list-reservations"
mvn exec:java "-Dexec.args=cancel <reservationId>"
```

## Reset data

Stop other application instances, then remove `data\items.csv` and
`data\reservations.csv`. The next invocation re-seeds the runtime item file
from the root `items.csv` and creates an empty reservations file. To reset
inventory values, edit root `items.csv` before deleting the runtime copy.

## Design rationale

- Domain invariants are guarded in constructors; stock availability is
  coordinated by the reservation service.
- `ItemRepository` and `ReservationRepository` isolate persistence from the
  service; CSV adapters preserve state across process restarts.
- Service calls synchronize capacity checks and writes within one JVM instance.
  The file-backed implementation does not coordinate multiple processes.
- Domain failures are explicit exceptions and CLI errors are printed to stderr
  with a non-zero exit status.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for use cases, layers,
date behavior, concurrency limits, and release notes.

## Project file index

See [`file-index.csv`](file-index.csv) for the file-by-file inventory.
Milestone records are `worksheet-01.csv` through `worksheet-06.csv`, and
[`evidence-log.csv`](evidence-log.csv) is reserved for actual command/test
outputs captured during this project build.
