# Stage 3 test execution results

> **Historical pre-repair run:** The 19-test results below were produced before the follow-up code repairs. They do not verify the newly added capacity and DELIVERY_UNKNOWN changes. See [FINAL_TEST_RESULTS.md](FINAL_TEST_RESULTS.md) for the completed post-repair run.

Executed on 23 November 2026 on Windows with Java 17.0.1, Maven 3.9.11, Spring Boot 3.5.8 and MySQL 8.4.13. The benchmark host had 31.6 GiB of physical memory. The final `mvn -B clean verify` completed successfully with **19 tests, 0 failures, 0 errors and 0 skipped**. The suite used a dedicated MySQL schema and a controlled clock. The browser runs used the packaged JAR and a separate seeded MySQL database.

- [JUnit, Spring Boot and Mockito test source](../src/test/java/group8/resort/ResortMySqlTest.java)
- [Chrome and Edge smoke test source](../scripts/browser-smoke.cjs)
- Pre-repair Surefire raw reports are preserved in [`pre_repair_surefire_reports/`](pre_repair_surefire_reports/). They document only the historical 19-test run, not the follow-up repair tests.

| Test ID | RS ID | Description and data | Expected | Actual | Status |
|---|---|---|---|---|---|
| TC-01 | FR-01 | Standard room with capacity 3, 0/1/30/31 nights, today vs tomorrow, overlapping and adjacent stays | Only matching available stays returned; invalid dates rejected | Invalid dates rejected, capacity/type filtered, active hold excluded and adjacent stay allowed | Passed |
| TC-02 | FR-02 | CNY 120.00/night, two nights, active membership and guest | Details plus CNY 108.00 member rate and CNY 216.00 member quote | Both amounts, facilities and availability matched | Passed |
| TC-03 | FR-03 | Mixed-case duplicate, staff email collision, weak password, valid and invalid credentials | Unique customer registration, hashed password, correct roles | BCrypt hash present, invalid registrations and login rejected, customer/staff login worked | Passed |
| TC-04 | FR-04 | CNY 98.99, failed Wechat, CNY 99.00 Alipay and duplicate join | Failed/invalid attempts leave inactive, one separate fee record on success | One active membership and fee record, zero booking payments | Passed |
| TC-05 | FR-05 | Two concurrent customers, same room/dates, exact 10-minute deadline | One hold, room available at expiry, expired payment rejected | One winner, one conflict; expiry logged and replacement hold succeeded | Passed |
| TC-06 | FR-06 | Owner and second account, checkout date and day after | Scoped history/pay/view, completion after checkout date | Non-owner denied, completion changed status only the following day | Passed |
| TC-07 | FR-07 | Failed Wechat, parallel Alipay submits and repeat after deadline | First leaves unpaid; successful retries share one receipt | One successful simulator invocation, one receipt and confirmed booking | Passed |
| TC-08 | FR-08 | Q6 CNY 239.99 vs stored 240.00, NaN, service amount 240.001 | Q6 throws, stays unprocessed; excess precision blocked | Invalid inputs rejected, no simulator call or payment row | Passed |
| TC-09 | FR-09 | Null, empty, `alipay`, `WeChat`, trailing space, Card and exact strings | Only Alipay and Wechat accepted | Six invalid inputs rejected; both exact labels processed | Passed |
| TC-10 | FR-10 | Staff creates/edits room, attempts deletion with hold and confirmation, deletes after completion | Guarded soft deletion and original booking snapshot | Conflicts blocked, room soft-deleted after stay, snapshot preserved | Passed |
| TC-11 | FR-11 | Maintenance/manual availability, active hold, arrival and exclusive checkout | Exclusion and guarded changes; derived occupancy | Search removed maintenance room; blocked change during hold; occupancy correct for both dates | Passed |
| TC-12 | FR-12 | Booking ID, partial customer name, arrival, status, checkout and unauthenticated invocation | All filters applied and nonstaff denied | Correct booking returned; exclusive checkout excluded; nonstaff denied | Passed |
| TC-13-A | FR-13 | Confirmed tomorrow, mock rejection at Shanghai 23:55, +599 s then +600 s intervals | Initial attempt and three retries only, across midnight | Four calls and one failed reminder log; booking remained confirmed | Passed |
| TC-13-B | FR-13 | Repeated scan; expired lease and stale token | Single success, stale result ignored, ambiguous lease logged without resending | Pre-repair: one successful dispatch; expired record marked FAILED for review; stale writes fenced | Passed |
| TC-13-C | FR-13 | Browser bookings #1 and #2, tomorrow arrival, mock mail mode and real scheduler wiring | Post-commit catch-up logs one mock send per booking | Both mock acceptances logged; both rows `SENT` with attempt count 1 | Passed |
| TC-13-D | FR-13 | QQ Mail credentials and controlled inbox | Real integration test captures SMTP acceptance and checks inbox separately | Credentials and controlled inbox unavailable | Blocked |
| TC-14 | FR-14 | Empty, whitespace, 500 and 501 characters; staff acknowledges or declines | Empty accepted, 500 allowed, 501 rejected, status visible, price unchanged | No row for whitespace; 500 stored, 501 rolled back; all handling statuses observed | Passed |
| TC-NFR-01-A | NFR-01 | 100 rooms, 100 HTTP requests, 10 concurrent clients on this host | At least 95 requests within 2 s | 100/100 within 2 s, p95 71.78 ms, max 81.68 ms | Passed |
| TC-NFR-01-B | NFR-01 | Same workload on specified 8 GB laptop | At least 95 within 2 s in target environment | Specified laptop unavailable | Blocked |
| TC-NFR-02 | NFR-02 | Missing CSRF, unauthorized staff route, non-owner read, staff attempting customer route, logout | Correct redirect/403/404, authorized staff allowed | All expected HTTP access results and logout observed | Passed |
| TC-NFR-03-A | NFR-03 | Invalid FK/date/method, duplicate receipt and forced confirmation write error after receipt insert | MySQL rejects invalid rows; thrown write rolls back receipt | FK, unique and CHECK enforcement observed; payment vanished on rollback and hold stayed pending | Passed |
| TC-NFR-03-B | NFR-03 | Restart packaged app after both browser bookings | Bookings, receipts, request and reminder state survive | Both owners signed in after restart and viewed confirmed CNY 108.00 receipts and acknowledged notes. Both reminder rows remained `SENT` with one attempt. | Passed |
| TC-NFR-04-A | NFR-04 | MockMvc registration, search, room details, role routes, booking, payment, history, staff routes | Routed pages render actual data and payment controls | Expected pages, membership fee, associated method label and CSRF field rendered; paid receipt visible | Passed |
| TC-NFR-04-B | NFR-04 | Headless Chrome 157.0.8103.80, 1366×768 | Complete key flows with keyboard search/payment and labeled forms | Workflow completed; confirmed booking #1 and staff acknowledgement | Passed |
| TC-NFR-04-C | NFR-04 | Headless Edge 157.0.4341.60, 1366×768 | Same workflow | Workflow completed; confirmed booking #2 and staff acknowledgement | Passed |
| TC-NFR-05-A | NFR-05 | Fresh MySQL schemas, packaged Java 17 startup and clean Maven build | Migration applies, data can be seeded, app connects and launches | Flyway V1 applied and validated, seed loaded, app served HTTP successfully, Maven built executable JAR | Passed |
| TC-NFR-05-B | NFR-05 | README on second team laptop | Clean install, connection and startup on second host | Second team laptop unavailable | Blocked |

## Follow-up decisions

- FR-13 ambiguous outcomes remain flagged for review. In the pre-repair build they were stored as FAILED; the follow-up repair adds DELIVERY_UNKNOWN as a distinct state. Post-repair execution is pending. A recorded SMTP acceptance does not prove inbox delivery. See the [design decision record](source-inventory.md).
- The earliest integration run exposed an expiry fixture crossing the business-date boundary and an incorrect assumption about Spring's SQL exception classification. The fixture and assertion were corrected and the suite rerun. Browser testing exposed label association and template rendering issues, which were corrected and rerun in both browsers. A Windows file-sharing failure during repackaging was resolved by running a separate copy of the demo JAR.
