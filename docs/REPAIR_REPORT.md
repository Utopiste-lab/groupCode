# Stage 3 Code Audit Repair Report

## Scope and backup

- Input: the supplied `Group8_Stage3.zip` archive.
- A byte-identical pre-repair backup was created before edits as `Group8_Stage3_pre_repair_backup.zip` (SHA-256: `c2c20eed9a49471e2e3dd1741657c22d3ce1b88571432094b46cfeee1e61ab05`).
- Original Stage 1 / Stage 2 source archives and documents were not included in the supplied Stage 3 ZIP. This repair therefore addresses the concrete code findings from the preceding audit and the source inventory included in the project; it does not claim a fresh line-by-line revalidation against absent source documents.
- No source files outside the extracted Stage 3 project were modified.

## Changes made

### FIX-01 — Prevent staff from reducing room capacity below active booking guest counts

- `StaffService.editRoom` now checks active holds and future confirmed stays when capacity is reduced.
- A reduction is rejected if any active booking's `guest_count` exceeds the proposed capacity.
- Capacity reductions that still accommodate all affected bookings remain allowed.
- The check runs while holding the room row lock, using the same room-first lock order as booking creation and payment.
- Added regression tests covering a two-guest active hold, rejection of capacity 1, acceptance of capacity 2, payment-time guest-count revalidation, and rejection of a reduction that would invalidate a future confirmed stay.

### FIX-02 — Revalidate actual guest count during payment

- `PaymentService.pay` now calls `room.isBookable(booking.guestCount())`, replacing the previous hard-coded `1`.
- This is a defensive check in case inconsistent room capacity data is introduced outside the staff service path.
- Added a regression assertion that payment cannot confirm a two-guest booking if the room capacity has become one.

### FIX-03 — Persist ambiguous SMTP outcomes as DELIVERY_UNKNOWN

- Added `DELIVERY_UNKNOWN` to `ReminderState`.
- Added forward-only Flyway migration `V2__add_delivery_unknown_reminder_state.sql`; V1 remains unchanged.
- Expired SENDING leases now transition to `DELIVERY_UNKNOWN`, not `FAILED`.
- SMTP exceptions with an ambiguous outcome now transition to `DELIVERY_UNKNOWN`.
- Definite SMTP rejections continue to use the existing bounded retry policy: initial attempt plus at most three retries, with 10-minute intervals. Once the retry budget is exhausted they transition to `FAILED`.
- Ambiguous outcomes are still not automatically retried. This preserves the currently recorded project decision and does not silently adopt the proposed alternative retry policy.
- Added regression coverage for the distinct state, no automatic retry after an ambiguous exception, and stale lease-token fencing.

## Reviewed but not refactored

### Repository interfaces

The implementation retains a clear service/repository separation and parameterized JDBC repositories, but repository classes are concrete rather than each service depending on a separate repository interface. This is an architectural deviation noted in the previous audit, not a demonstrated runtime defect. The supplied Stage 3 archive does not contain the full authoritative Stage 2 class/repository contracts, and the source inventory itself identifies the integrated DS as an unfrozen working revision. A broad repository-interface refactor was therefore not made in this repair because it would introduce substantial churn without a verifiable approved contract.

## Verification status

- Static source review: performed for the changed service, repository, enum, migration and regression-test code.
- Maven build: NOT RUN in this execution environment; Maven is not installed and no Maven wrapper is included in the archive.
- MySQL migration and integration suite: NOT RUN in this execution environment; MySQL client/server are not installed or accessible.
- The previously supplied 19-test Surefire report describes the pre-repair build only. It must not be represented as proof that the new changes passed.
- The new regression tests are present but remain NOT RUN until executed against MySQL 8.
- Live SMTP, 8 GB benchmark and second-computer deployment remain NOT TESTED / BLOCKED as previously recorded.

## Required local verification before accepting the repair

From the project root, configure `RESORT_DB_USER`, `RESORT_DB_PASSWORD`, and `RESORT_TEST_DB_URL` for a disposable MySQL 8 test schema, then run:

```powershell
mvn clean verify
```

Confirm that Flyway applies V2, all tests pass, and the test count includes the added regression cases. Then run the browser smoke tests and manually verify the capacity-edit and reminder-status workflows. Do not mark the repair as verified until these commands have actually completed successfully.
