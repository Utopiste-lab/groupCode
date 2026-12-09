# Final requirements audit

RS v2.0 §§2.3, 3, 5 and 6 are the functional baseline. The Stage 2 working DS, class and repository contracts, schema notes and ERD were used for implementation review. The user-specified no-resend policy controls ambiguous SMTP outcomes. Test IDs below link to observed evidence in the [final test results](FINAL_TEST_RESULTS.md).

| Requirement | Classification | Verified behavior and evidence |
|---|---|---|
| FR-01 Room search | PASS | Dates, room type, capacity, no availability, holds and exclusive checkout were checked. TC-01, WEB-01/02. |
| FR-02 Details and member rate | PASS | Room number, type, rate, facilities, capacity and selected-stay availability. Members saw 10% off, including CNY 108.00 from 120.00. TC-02, WEB-01/02. |
| FR-03 Registration and login | PASS | Required fields, weak password, duplicate/staff email, BCrypt and user/staff sign-in. TC-03, WEB-01/02/04. |
| FR-04 Membership | PASS | CNY 99, fee separate from booking, failure leaves inactive, one activation, status and start date. TC-04, WEB-01/02. |
| FR-05 Booking and holds | PASS | One room, guest data, 1–30 nights, quote discount, deadline and concurrent overlap/capacity guards. TC-01/02/05, TC-10-D, WEB-03. |
| FR-06 Booking access and lifecycle | PASS | Owner details/history, refusal for other customer, pending/expired/confirmed/completed and exclusive checkout. TC-05/06, WEB-03/04, DEP-04. |
| FR-07 Simulated payment | PASS | Failed payment keeps hold payable, retries succeed, duplicate submissions return the stored receipt. TC-07, TC-10-B, WEB-03/04. |
| FR-08 Amount and Q6 | PASS | Q6 field and API comparison, persisted amount lookup, mismatched and nonfinite rejection, HTTP precision guard. TC-08, TC-NFR-03. |
| FR-09 Method validation | PASS | Exact Alipay and Wechat accepted. Null, blank, case variants and trailing spaces rejected. TC-09, TC-NFR-03. |
| FR-10 Staff room management | PASS | Staff CRUD, unique number and conflict guards, capacity repair, history after soft delete. TC-10-A/B/C/D, WEB-01/02/03/04. |
| FR-11 Room availability status | PASS | Manual available, unavailable and maintenance states, guard for active bookings, derived occupancy. TC-11, WEB-01/02. |
| FR-12 Staff booking management | PASS | Booking ID, customer, within-stay date and status filters with role protection. TC-12, TC-NFR-02, WEB-01/02. |
| FR-13 Reminders | PARTIAL | Mock dispatch, catch-up, bounded definite retries, error retention, ambiguity and token fencing verified. Live QQ dispatch and controlled inbox verification remain NOT TESTED. TC-13-A/B/E/F/G/H, SMTP-MOCK, DEP-04. |
| FR-14 Special requests | PASS | Plain-text optional note, empty/500/501 boundaries, staff updates and customer-visible progress. TC-14, WEB-01/02. |
| NFR-01 Performance | NOT TESTED | Required 8 GB laptop unavailable. The same 100-room, 10-client, 100-search workload passed locally on the 31.6 GiB host and is supplemental evidence. PERF-LOCAL. |
| NFR-02 Security | PASS | BCrypt, Spring Security role restrictions and CSRF, owner-scoped DB reads, escaped text, DB/SMTP env settings and no payment secrets. TC-03/12, TC-NFR-02, WEB-03/04. |
| NFR-03 Reliability | PASS | Transactional conflict prevention and payment rollback, mock reminder error handling and restart persistence. TC-05/07/10-D/13-A/13-B, TC-NFR-03, DEP-04. |
| NFR-04 Usability | PASS | Labels, validation, local CNY/date display, keyboard navigation, Chrome and Edge at 1366×768. TC-NFR-04, WEB-01/02/03/04. |
| NFR-05 Maintainability and portability | PARTIAL | Layering, environment config, local Maven build and date/currency formats verified. Second-computer deployment remains NOT TESTED. DEP-01/02/04/05. |

Functional coverage is 13 PASS and 1 PARTIAL. Non-functional coverage is 3 PASS, 1 PARTIAL and 1 NOT TESTED. Out-of-scope Stage 4 behavior was excluded.

