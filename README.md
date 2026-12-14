# Equipment Reservation Service

Local Java service for the CareerSwami Java & Enterprise Software internship
project. It reserves equipment against finite stock and checks every day of
each inclusive date range.

## Toolchain

- JDK 17 (tested with Temurin 17.0.21.1+2)
- Apache Maven 3.9.11
- JUnit Jupiter 5.10.2 (pinned in `pom.xml`)

The Maven compiler, Surefire, and exec plugin versions are also pinned in
`pom.xml`.

## Build and test

Run in PowerShell from the project root:

```powershell
cd "D:\internship project"
mvn test
mvn package
```

## Run the CLI

```powershell
mvn exec:java "-Dexec.args=list-items"
mvn exec:java "-Dexec.args=availability P1 2026-12-10 2026-12-12"
mvn exec:java "-Dexec.args=reserve P1 demo-user 2026-12-10 2026-12-11 1"
mvn exec:java "-Dexec.args=list-reservations"
mvn exec:java "-Dexec.args=cancel <reservationId>"
```

Replace `<reservationId>` with the ID printed by `reserve`. Dates use
`YYYY-MM-DD`. To match the brief's example day numbers, this README represents
day N as `2026-12-N` (day 6 is `2026-12-06`).

## Reproducible walkthrough

The root `items.csv` seeds two projectors (P1), three tripods (T1), and one
microphone (M1). To start with clean state, remove only the runtime copies:

```powershell
Remove-Item .\data\items.csv, .\data\reservations.csv -ErrorAction SilentlyContinue
```

The next command seeds inventory from `items.csv` and creates an empty
reservation store.

### Availability, successful reservation, and cancellation

```powershell
mvn exec:java "-Dexec.args=availability P1 2026-12-10 2026-12-12"
mvn exec:java "-Dexec.args=reserve P1 demo-user 2026-12-10 2026-12-11 1"
```

Copy the printed reservation ID, then cancel it:

```powershell
mvn exec:java "-Dexec.args=cancel <reservationId-from-output>"
mvn exec:java "-Dexec.args=availability P1 2026-12-10 2026-12-12"
```

The cancelled reservation remains in the audit trail, but no longer consumes
stock. `evidence-log.csv` contains the captured run outputs.

### Required partial-overlap refusal: microphone, day 6

Day 2-6 is represented as `2026-12-02` through `2026-12-06`; day 6-9 starts
on the shared inclusive boundary:

```powershell
mvn exec:java "-Dexec.args=reserve M1 user-one 2026-12-02 2026-12-06 1"
mvn exec:java "-Dexec.args=reserve M1 user-two 2026-12-06 2026-12-09 1"
```

The second request is refused with a message naming `2026-12-06`: two units
would be demanded against M1 stock of one.

### The other required refusals

```powershell
mvn exec:java "-Dexec.args=reserve P1 user-zero 2026-12-10 2026-12-11 0"
mvn exec:java "-Dexec.args=reserve P1 user-reversed 2026-12-11 2026-12-10 1"
```

The first reports that quantity must be positive; the second reports that the
end date must be on or after the start date. Both exit nonzero and store
nothing.

## Reset data

Stop other instances, then remove `data\items.csv` and
`data\reservations.csv`. The next CLI command copies the clean seed from
`items.csv` and creates an empty reservation store. Edit the root seed before
resetting if inventory itself should change.

## Design and evidence

- Domain invariants are guarded at construction; the service owns per-day
  capacity and cancellation rules.
- `Reservation.overlaps` is the single documented inclusive overlap method.
- Repository interfaces isolate CSV storage; reservation state survives
  application restarts.
- Calls synchronize within one service instance in one JVM. CSV files do not
  coordinate separate application processes.
- `docs/ARCHITECTURE.md` documents the domain model, use cases, preconditions,
  success outcomes, failure modes, and concurrency limits.
- `worksheet-01.csv` through `worksheet-06.csv`, `file-index.csv`, and
  `evidence-log.csv` are the milestone handover records.
- AI assistance was used to develop this project. The implementation and
  documentation were AI-assisted; Maven tests and the CLI examples were run
  and their actual outputs recorded. The intern should review and understand
  the code and independently confirm the submission details before submitting.

Evidence establishes the listed JUnit cases and captured local CLI flows. It
does not establish multi-process locking, production deployment readiness, or
database transaction guarantees.
