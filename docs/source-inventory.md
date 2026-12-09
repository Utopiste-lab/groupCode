# Source inventory and decisions

Sources live under `C:/Users/54555/stage2_source_materials`. The Stage 2 archives and historical files were consulted read-only.

| Source | Authority and implementation use |
|---|---|
| 02_Group8_Stage1.pdf, RS v2.0, 1 November 2026 | Functional authority, pages 2–5. Editable 01_Group8_Stage1_Requirements_Specification_v2.docx and revised backlog are supporting sources. |
| Group8_Stage2_Final_Integrated/documentation/05_Design_Specification_WORKING.md and _work/report | Newest located implementation design. README_WORKING and final_qa_report explicitly mark the integration unfrozen. No separately approved or frozen DS was located. |
| documentation/Requirements_Baseline.md and V1_V2_Design_Decision_Log.md | Scope, version precedence, unresolved SMTP ambiguity. |
| documentation/03_Implementation_Notes_WORKING.md | READ_COMMITTED, room locks, 10-minute holds, server-owned money, snapshot fields, reminder intervals. |
| documentation/04_Class_Contracts_WORKING.md | Class and repository contracts are combined in this file. No independent repository contract file was found. |
| documentation/Schema_Contracts_WORKING.md and diagrams/source/erd.puml | Nine InnoDB tables, FK cardinalities, enums, unique constraints and indexes. |
| diagrams/source and diagrams/rendered | 18 UML sources and image exports. Booking flow also covered by booking_concurrency, booking_state and sd05 files. No separate SD-04 source was found. |
| _work/traceability/02_Requirements_Traceability_WORKING.xlsx | Traceability, Read me and Cross Reference. 19 original requirements/test IDs are preserved in this project. |
| Group8_Stage2_Revised_Source_Package.zip | Earlier revised DS, contracts, workbook and embedded original drafts. No independent complete V1 archive located. |
| 04_SE_Group_Project_Assignment_Sheet.pdf | Q6 fixes the Payment shape and public API. |
| 06_Appendix_1_SRS_Template.pdf and 03_Appendix_2_OOD_Design_Template.pdf | Requirements and design structure references. |
| 07_Appendix_3_Test_Plan_Template.pdf and 08_Appendix_3_Test_Report_Template.pdf | Test IDs, expected and actual results, execution status. |
| Existing GitHub/local source | No matching repository, branch, build, DB configuration or history found in the supplied folders, connected GitHub search or accessible CLI repository listing. A separate local Git workspace is used. |

## Scope and unresolved decisions

Cancellation, modification and three-day reminders are Stage 4 changes. Staff manage rooms and view/search bookings. They can change special-request status. Occupancy is derived. Historical room numbers remain unique after soft deletion.

Working DS §4.4 and §6.2 propose retrying expired ambiguous leases. The supplied Stage 3 instruction explicitly withholds that policy change. Stage 3 retries definite failures only, with no automatic resend for an unknowable outcome. After the Stage 3 repair, expired leases and ambiguous SMTP errors are recorded as DELIVERY_UNKNOWN (distinct from definite FAILED outcomes) for review. Token fencing and the unique booking reminder row remain in effect. Ordinary SMTP does not provide exactly-once delivery or proof of inbox receipt.

Implementation order is schema and repositories, account/catalogue, holds and payments, membership and staff tools, reminder jobs, and MySQL integration/browser verification. Java 17 was found outside PATH. Maven and MySQL 8 are being provisioned locally for execution; no existing dependency versions were found.


## Implementation details relative to DS

- PortalController groups the public room and authentication views. CustomerController groups booking, payment and membership views. Staff authorization uses Spring Security request rules and service-level role checks. JDBC repositories are concrete implementations with constructor injection.
- The fixed Q6 fields and method signatures are unchanged. The booking repository's confirm operation takes the decision instant to guard its SQL update. Payment locks the owned booking after the room lock to serialize with the expiration job. A thrown confirmation write rolls back the preceding receipt insert.
- The Java Room record returns a replacement from its status and soft-delete operations. The repositories persist the new state. BookingService constructs the pending record with locked room snapshots explicitly because the draft factory signature exposes only a room ID and cannot supply snapshot data on its own.
- A date filter on the staff booking list means the selected date falls within the half-open stay. A submitted customer's hold keeps its original price and guest details if staff edits catalogue fields during the hold.
- The DS specifies BCrypt. Registration also enforces BCrypt's 72 UTF-8 byte limit so distinct over-limit passwords cannot be silently truncated.
- The team has not provided QQ Mail test credentials or its resort contact information. The default mock transport records the simulated acceptance. SMTP and resort contact are configured via environment variables.
- Flyway 11.7.2 reports a compatibility advisory for MySQL 8.4, but migration, validation and integration checks executed on MySQL 8.4.13. The app remains loopback-bound by default.
