# Final test results

Run date 23 November 2026, Asia/Shanghai. The final `mvn -B clean verify` completed successfully with **26 executed, 26 passed, 0 failures, 0 errors, 0 skipped**. Counts come from Surefire on Java 17.0.1, Maven 3.9.11 and MySQL 8.4.13. The incoming repaired archive initially ran 22 passing tests. Two additional reminder cases reproduced defects before the corrections and passed on targeted rerun. The final suite includes those cases and separate capacity-concurrency and lease-replacement tests.

[Final Maven log](audit-evidence/maven-final-verified.log) · [Surefire XML](audit-evidence/surefire-final/TEST-group8.resort.ResortMySqlTest.xml) · [Independent test discovery](audit-evidence/surefire-final/discovery.txt)

## Automated cases

| Case | Requirement | Input and expected behavior | Observed result |
|---|---|---|---|
| TC-01 | FR-01 | Date boundary, room type, capacity and active hold tests return matching stock | PASS. Dates, type and capacity filtered, overlapping hold excluded, adjacent stay available. |
| TC-02 | FR-02/05 | Two nights at CNY 120.00, member receives 10% off | PASS. Details available. Member rate 108.00 and total 216.00. |
| TC-03 | FR-03/NFR-02 | Password rule, duplicate email, staff collision and correct/incorrect credentials | PASS. BCrypt, customer/staff role and rejection checks held. |
| TC-04 | FR-04 | CNY 98.99, simulated Wechat failure, valid Alipay and repeat | PASS. One CNY 99.00 membership payment and active membership, no booking payment. |
| TC-05 | FR-05/06 | Two simultaneous overlapping holds and time at the ten-minute deadline | PASS. One winner. Exactly expired hold released and replacement succeeded. |
| TC-06 | FR-06 | Owner vs another customer and check-out boundary | PASS. Owner checks held. Bookings completed after exclusive checkout day. |
| TC-07 | FR-07 | Decline, concurrent successful submissions and repeat after expiry | PASS. Failed attempt left unpaid. Successful responses shared one receipt. |
| TC-08 | FR-08 | Stored 240.00 vs 239.99, nonfinite amount and 240.001 | PASS. Rejections produced no charge or receipt. |
| TC-09 | FR-09 | Exact Alipay/Wechat and six invalid methods | PASS. Only the two exact labels processed. |
| TC-10-A | FR-10 | Staff create/edit/delete with hold, confirmation and completed historical booking | PASS. Conflicts blocked. Soft deletion retained old number in the booking. |
| TC-10-B | FR-05/07/10 | Three-guest hold, 3→1 rejection, 3→4→3 accepted and capacity 1 forced in disposable schema | PASS. Staff guard and valid edits worked. Payment rejected, zero receipts, still pending. |
| TC-10-C | FR-10 | Three-guest future confirmed stay and reduction 3→1 | PASS. Rejected. Capacity 3 and confirmation retained. |
| TC-10-D | FR-05/10/NFR-03 | Staff reduction and three-guest booking race | PASS. One conflicting operation succeeded. Persisted state upheld capacity. |
| TC-11 | FR-11 | Manual availability, active booking guard and date-derived occupation | PASS. Maintenance excluded. Confirmed stay blocked conflicting change and excluded checkout from occupancy. |
| TC-12 | FR-12 | Staff search by ID, partial customer, date, status and nonstaff caller | PASS. Filters and access restriction held. |
| TC-13-A | FR-13 | Definite SMTP failure at Shanghai 23:55 with retries spanning midnight | PASS. First attempt plus three retries at 10-minute intervals, then FAILED. Booking stayed confirmed. |
| TC-13-B | FR-13 | Repeated scans and expired SENDING lease | PASS. One normal send. Expired lease became DELIVERY_UNKNOWN and rejected stale writes. |
| TC-13-E | FR-13 | Ambiguous mock exception and a later scheduled scan | PASS. DELIVERY_UNKNOWN and error retained, one send only. |
| TC-13-F | FR-13 | Payment at 23:59:59 and catch-up after midnight | PASS. One dispatch across repeated callbacks. |
| TC-13-G | FR-13 | Tomorrow's confirmed booking already has a READY row | PASS. One dispatch across repeated sweeps and final SENT state. |
| TC-13-H | FR-13 | Definite failed attempt followed by legitimate retry lease | PASS. Five old-token write paths refused, including expiry. Current token recorded SENT. |
| TC-14 | FR-14 | Whitespace, 500 and 501 characters, staff acknowledgement and decline | PASS. Boundaries held and customer saw updates at the same price. |
| PERF-LOCAL | NFR-01 supplement | 100 rooms, 10 concurrent clients, 100 requests on this host | PASS locally. 100/100 within 2 s, p95 92.66 ms, max 144.77 ms on 31.6 GiB host. |
| TC-NFR-02 | NFR-02 | Missing CSRF, unauthenticated access, cross-customer and staff role boundaries | PASS. Expected redirect, 403, 404 and sign-out behavior. |
| TC-NFR-03 | NFR-03 | MySQL FK, checks, duplicates and failure after payment insert | PASS. Invalid mutations rejected and failed confirmation rolled back payment. |
| TC-NFR-04 | NFR-04 | MVC route and label checks including payment form with CSRF | PASS. Pages and receipt rendered. |

## Browser, scheduler and deployment checks

| Case | Execution and result |
|---|---|
| WEB-01 | **PASS.** Existing smoke script, Chrome 157.0.8103.80, 1366×768. Staff room management, keyboard search and payment, registration, membership, discounted booking, booking history, staff filter and special request processing finished. Booking #2. [Log](audit-evidence/browser-smoke-chrome.log) |
| WEB-02 | **PASS.** Existing smoke script, Edge 157.0.4341.60, 1366×768. Same workflow. Booking #3. [Log](audit-evidence/browser-smoke-edge.log) |
| WEB-03 | **PASS.** Additional Chrome path. Three-guest hold displayed approximately 10 minutes at creation. Staff capacity guard refused 5→1. Wechat decline left booking #1 pending and unpaid with zero receipt rows. [Log](audit-evidence/browser-payment-failure.log) · [MySQL](audit-evidence/browser-failure-db.txt) |
| WEB-04 | **PASS.** Restarted with simulated success, resubmitted booking #1 twice, received two redirects to the same booking and exactly one MySQL receipt. Staff capacity guard still held. Customer and member staff access returned 403, staff customer access 403, and member view of another account's booking 404. [Log](audit-evidence/browser-payment-recovery.log) · [MySQL](audit-evidence/browser-success-and-expired-fixture.txt) |
| SMTP-MOCK (TC-13-C) | **PASS.** Actual packaged app logged one mock acceptance each for bookings #1–3 and stored SENT, attempt count 1. No external mail was sent. [Application log](audit-evidence/browser-success-app.log) |
| SMTP-LIVE (TC-13-D) | **NOT TESTED.** No controlled QQ Mail credentials and inbox. |
| DEP-01 | **PASS.** Final Maven package and real MySQL connection. Fresh V1+V2 applied on the initial isolated test database. [Migration and baseline log](audit-evidence/maven-baseline.log) |
| DEP-02 | **PASS.** A restored V1 snapshot upgraded without changing the three existing reminder rows. State CHECK accepted DELIVERY_UNKNOWN and rejected INVALID_STATE with MySQL error 3819. [Before](audit-evidence/migration-before.txt) · [After](audit-evidence/migration-after.txt) · [Invalid value](audit-evidence/migration-invalid-state.txt) |
| DEP-04 | **PASS.** Restarted both schemas with final JAR, both migrations validated and no migration pending. Actual HTTP login reopened each browser booking and receipt. MySQL retained terminal ambiguity, error text, one attempt and no retry. [HTTP check](audit-evidence/browser-restart-verification.txt) · [Unknown before](audit-evidence/delivery-unknown-before-restart.txt) · [Unknown after](audit-evidence/delivery-unknown-after-restart.txt) |
| DEP-05 | **NOT TESTED.** Second computer unavailable. |
| PERF-8GB | **NOT TESTED.** Actual audit host memory was 31.6 GiB. |

The supplemental browser harness initially used reload after a rejected POST, which resubmitted the invalid value. It now uses a fresh GET to check the saved capacity. The application behavior required no change for that harness correction.

[Screenshots](audit-evidence/screenshots/) · [Hold](audit-evidence/screenshots/chrome-hold.png) · [Capacity guard](audit-evidence/screenshots/chrome-capacity-hold.png) · [Payment decline](audit-evidence/screenshots/chrome-payment-failure.png) · [Receipt](audit-evidence/screenshots/chrome-confirmed-receipt.png)

