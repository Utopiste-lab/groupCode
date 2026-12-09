# Requirements and implementation mapping

The authority is RS v2.0 §§2.3, 3 and 5. Test IDs follow the Stage 2 workbook. The Java paths below are relative to `src/main/java/group8/resort`. See the [final requirements audit](FINAL_REQUIREMENTS_AUDIT.md) and [final test results](FINAL_TEST_RESULTS.md) for post-repair evidence.

| RS ID | Implementation | Workflow | Test ID |
|---|---|---|---|
| FR-01 | `service/RoomService`, `repository/RoomRepository` | `/rooms` filters half-open stays by date, capacity and optional type. Confirmed bookings and active holds block search. | TC-01 |
| FR-02 | `service/RoomService`, `templates/room-details.html` | `/rooms/{id}` shows catalogue attributes, full-stay availability and discounted member rate. | TC-02 |
| FR-03 | `service/AccountService`, `security/SecurityConfig` | Registration, BCrypt, email uniqueness, sign-in and sign-out. Staff use pre-created accounts. | TC-03 |
| FR-04 | `service/MembershipService`, `repository/MembershipRepository` | Separate CNY 99 transaction and fee record. Profile shows start date after success. | TC-04 |
| FR-05 | `service/BookingService`, `repository/BookingRepository` | Room-row lock, overlap recheck, snapshots, member quote and 10-minute hold. | TC-05 |
| FR-06 | `service/BookingService`, `scheduler/BookingLifecycleScheduler` | Own history and details with payment state. Expiry and completion jobs. | TC-06 |
| FR-07 | `service/PaymentService`, `integration/payment/LocalPaymentSimulator` | Failure keeps the hold payable. Duplicate success returns the stored receipt. | TC-07 |
| FR-08 | `domain/Payment`, `integration/payment/RepositoryBookingAmountLookup` | Fixed Q6 API and persisted server quote. HTTP service rejects excess decimal precision. | TC-08 |
| FR-09 | `domain/Payment`, `integration/payment/LocalPaymentSimulator` | Exact `Alipay` and `Wechat`. MySQL adds a binary-collation constraint on persisted methods. | TC-09 |
| FR-10 | `service/StaffService`, `repository/RoomRepository` | Staff create and edit rooms. Capacity reductions are rejected if active holds or future confirmed stays exceed the proposed capacity. Guarded soft deletion preserves historical booking snapshots. | TC-10-A/B/C/D |
| FR-11 | `service/StaffService`, `repository/BookingRepository` | Manual status updates have conflict guards. Staff selects occupancy date. | TC-11 |
| FR-12 | `web/StaffController`, `service/StaffService` | Staff filters joined booking results by ID, customer, date within stay and status. | TC-12 |
| FR-13 | `service/ReminderService`, `repository/ReminderRepository`, `scheduler`, `integration/mail` | Tomorrow eligibility and post-commit catch-up. Unique log, fenced lease, approved bounded retries for definite failures. Ambiguous outcomes are persisted as DELIVERY_UNKNOWN and are not automatically retried under the current decision. | TC-13-A/B/C/D/E/F/G/H |
| FR-14 | `service/BookingService`, `service/StaffService`, `repository/SpecialRequestRepository` | Optional note at booking, three staff statuses, customer status visibility. | TC-14 |
| NFR-01 | Indexed MySQL query and timed HTTP requests | Local load check covers 100 rooms and 10 concurrent clients. The specified 8 GB machine check is open. | PERF-LOCAL, PERF-8GB |
| NFR-02 | `security/SecurityConfig`, scoped repositories, `application.properties` | BCrypt, CSRF, server authorization, ownership, parameterized queries and external secrets. | TC-NFR-02 |
| NFR-03 | InnoDB, room locks, local simulator and fenced reminder logs | Concurrency, rollback, reminder and restart evidence. SMTP ambiguity remains a verification limitation. | TC-NFR-03, DEP-04 |
| NFR-04 | Thymeleaf, Bootstrap and native form controls | Required labels, error feedback, keyboard actions and decimal/ISO formats. | TC-NFR-04, WEB-01/02/03/04 |
| NFR-05 | Layered Java packages, Maven and env-based configuration | Clean local build and written setup. Second team laptop check is open. | DEP-01/02/04/05 |

Implemented scope is FR-01–FR-14, subject to the documented FR-13 SMTP decision and live test. Cancellation, booking changes, three-day reminders, live payment settlement and confirmation emails are outside RS v2.0 scope.
