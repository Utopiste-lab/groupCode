# Post-repair audit report

**Decision: CONDITIONALLY READY for user acceptance.** Final local build, database migrations and core workflows passed on 23 November 2026. Live QQ SMTP, the specified 8 GB performance environment and deployment on a second team computer remain open.

## Audited baseline

The exact project root was `C:\Users\54555\Group8_Stage3_Repaired_Source\Group8_Stage3`. It contained the expected Maven project, database scripts, docs and repair report. Git status and history were unavailable because the extracted tree had no Git metadata.

I compared the incoming files byte for byte against `C:\Users\54555\Group8_Stage3.zip` by reading archive entries in memory. The archive hash matched the pre-repair hash in the repair report and remained unchanged after the audit. No archive was re-extracted. A separate file with the report's backup filename was unavailable in the checked locations. The supplied original archive provided the byte-identical baseline.

| Incoming change | Files |
|---|---|
| Modified production code | `ReminderState.java`, `ReminderRepository.java`, `PaymentService.java`, `ReminderService.java`, `StaffService.java` |
| Modified tests and docs | `ResortMySqlTest.java`, README, requirements, source inventory and historical test report |
| Added | Flyway V2, repair report and two historical Surefire files |
| V1 and unrelated changes | V1 was byte-identical with SHA-256 `00bf0fb6d2c927ccff2248f1c8843633698f82f876bf4a00d41e157f0ead19b0`. No files were removed and the byte-level change list was confined to repair-related source, tests and documentation. |

The three original regression methods were present. The incoming baseline clean build ran 22 tests with zero failures, errors or skips. [Archive comparison](audit-evidence/source-diff.txt) · [Incoming run](audit-evidence/maven-baseline.log)

## Repair verification

- **FIX-01 capacity.** A three-guest hold and a three-guest confirmed future stay each blocked a reduction from 3 to 1. An increase to 4 and an adequate reduction to 3 succeeded. A deliberate inconsistent capacity of 1 in the disposable schema prevented payment, produced no receipt and left the hold pending. A concurrent staff reduction and three-guest booking could commit only one of the conflicting operations. Staff edits, holds and payment acquire the room row lock before checking constraints.
- **FIX-02 reminder outcome.** A definite SMTP failure entered `RETRY_WAIT`, with an initial attempt plus three retries at 10-minute intervals, including across Shanghai midnight. Exhaustion produced `FAILED`. An ambiguous mock exception produced `DELIVERY_UNKNOWN` with an error and one attempt. A scheduled sweep of an expired lease produced the same state. The second worker's token fenced all write paths from the first worker during a legitimate retry, and an expired ambiguous lease remained terminal. The expired-lease row, error, attempt count and lack of a retry survived application restart.
- The source repair report labels payment revalidation as FIX-02 and the reminder state as FIX-03. This audit groups payment revalidation under the user's FIX-01 capacity scenarios and reminders under the user's FIX-02 label.

## Defects found and corrected

1. **Midnight catch-up gap.** When async catch-up started just after Shanghai midnight, it could miss a booking confirmed just before midnight for the new day's arrival. Catch-up now checks the committed payment timestamp for a same-day arrival that was tomorrow at confirmation. The new test proves one dispatch under delayed and repeated callbacks.
2. **Existing READY row skipped.** The scheduled new-reminder query filtered out every booking with a reminder row, including an eligible unsent `READY` row. It now allows the atomic claim path to process `READY` for tomorrow's confirmed arrivals. The regression inserts a valid `READY` row and proves one dispatch over repeated sweeps.

The two new tests failed before those changes and passed afterward. The audit added separate tests for lease replacement and concurrent capacity reduction. It strengthened the incoming capacity and ambiguous-error assertions. The payment comment now describes actual capacity revalidation. Neither migration was edited. [Reproduction](audit-evidence/maven-regression-reproduction.log) · [Focused rerun](audit-evidence/maven-regression-fixed.log)

## Code review findings

- Q6 retains the five specified private fields, constructor and three public methods. The amount lookup reads the stored booking amount, currency comparison uses two decimal places, and method matching is exact. Membership records and fee payments use independent tables and a customer-row lock.
- Booking and payment use `READ_COMMITTED`. Payment locks room and owned booking, returns an existing receipt first, and writes receipt and confirmation in one transaction. Overlap and capacity guards are server-side. Failure injection after receipt insertion proved rollback.
- JDBC inputs use bound parameters. Staff routes and service operations require the staff role. Ownership reads are scoped to the authenticated customer. BCrypt, CSRF, escaping of plain-text requests, and environment-driven DB/SMTP secrets were reviewed. Demo credentials are test fixtures.
- The timers use UTC timestamps and Shanghai business dates. Typed MVC inputs are validated before updates. Spring manages JDBC statements/connections and the browser harness closes its browser. SMTP timeouts stay bounded, and actual dispatch runs after claim commit.
- The ERD's nine business tables and seven foreign keys were verified on the migrated copy. Room soft deletion retains immutable booking snapshots. Derived occupancy uses the exclusive checkout boundary. Special requests live on the booking and preserve their three staff-managed statuses.
- The working DS uses repository interfaces and describes optional ambiguous-lease reclaim. The implementation uses concrete JDBC repositories and follows the current instruction to retain ambiguous outcomes for review. An approved frozen DS was unavailable. The RS v2.0 and working DS, contracts, notes and ERD were reviewed read-only.

## Final evidence

- [Requirements audit and mapping](FINAL_REQUIREMENTS_AUDIT.md)
- [Final test results](FINAL_TEST_RESULTS.md)
- [Deployment, migration and backup verification](DEPLOYMENT_VERIFICATION.md)
- [Known issues and acceptance conditions](KNOWN_ISSUES.md)

