# Frontend regression and visual verification

The redesign was tested against the repaired Spring Boot application using Java 17.0.1, Maven 3.9.11 and an isolated MySQL 8.4.13 instance. The new demo is available locally at `http://127.0.0.1:8088/`.

## Automated regression

`mvn -B clean verify` succeeded. Surefire reported **26 tests, 26 passed, 0 failures, 0 errors, 0 skipped**. The local 100-room search workload returned 100 of 100 responses within two seconds on the current host. The earlier 8 GB acceptance check remains outside this frontend run. [Maven log](frontend-evidence/maven-verify.log) · [Surefire XML](frontend-evidence/surefire/TEST-group8.resort.ResortMySqlTest.xml)

## Browser workflows

| Viewport | Chrome 157.0.8103.80 | Edge 157.0.4341.60 |
|---|---|---|
| 1366 × 768 | [Passed](frontend-evidence/smoke-chrome-1366x768.log) | [Passed](frontend-evidence/smoke-msedge-1366x768.log) |
| 1920 × 1080 | [Passed](frontend-evidence/smoke-chrome-1920x1080.log) | [Passed](frontend-evidence/smoke-msedge-1920x1080.log) |
| 390 × 844 | [Passed](frontend-evidence/smoke-chrome-390x844.log) | [Passed](frontend-evidence/smoke-msedge-390x844.log) |

Every run covered registration, login, keyboard search and payment, room details, the booking hold, membership purchase and member pricing, history, staff room add/edit/status/removal, staff booking filters, request acknowledgement and role restrictions. The browser checks cancelled a removal first, then confirmed it. MySQL showed one receipt per confirmed booking and one mock reminder for each eligible smoke booking. [MySQL check](frontend-evidence/browser-db-check.txt)

| Supplemental check | Result |
|---|---|
| Homepage date form and featured-room filter | Passed in Chrome. Submitted dates went to the existing search and the selected room details loaded. [Log](frontend-evidence/public-check.log) |
| Payment decline and retry | Passed. The simulated decline left a three-guest booking unpaid and pending. Switching to the success simulator and submitting twice yielded one CNY 640.00 receipt. Staff capacity restrictions and member ownership isolation held. [Decline](frontend-evidence/payment-failure.log) · [Retry](frontend-evidence/payment-recovery.log) |
| JavaScript disabled | Passed at 390 × 844 in Chrome. Manually entered homepage dates submitted through the real form and the Add room link opened the existing CSRF-protected full-page editor. [Log](frontend-evidence/no-js.log) |

## Before and after

The screenshot harness took 60 before and 60 after captures across the two browsers and three sizes. Final captures covered the homepage, rooms, room details, login, account, booking details, membership, staff dashboard, room management and special requests. The after checks reported no broken images, unexpected browser errors or document-level horizontal overflow. Wide staff tables scroll within their own region. [Chrome visual log](frontend-evidence/after-chrome.log) · [Edge visual log](frontend-evidence/after-edge.log)

| View | Before | After |
|---|---|---|
| Homepage, Chrome desktop | [Before](frontend-evidence/before/chrome/1366x768-home.png) | [After](frontend-evidence/after/chrome/1366x768-home.png) |
| Homepage, Edge large desktop | [Before](frontend-evidence/before/msedge/1920x1080-home.png) | [After](frontend-evidence/after/msedge/1920x1080-home.png) |
| Search results, Chrome mobile | [Before](frontend-evidence/before/chrome/390x844-rooms.png) | [After](frontend-evidence/after/chrome/390x844-rooms.png) |
| Booking details, Edge desktop | [Before](frontend-evidence/before/msedge/1366x768-booking.png) | [After](frontend-evidence/after/msedge/1366x768-booking.png) |
| Staff rooms, Chrome desktop | [Before](frontend-evidence/before/chrome/1366x768-staff-rooms.png) | [After](frontend-evidence/after/chrome/1366x768-staff-rooms.png) |
| Staff rooms, Edge mobile | [Before](frontend-evidence/before/msedge/390x844-staff-rooms.png) | [After](frontend-evidence/after/msedge/390x844-staff-rooms.png) |

[All before captures](frontend-evidence/before/) · [All after captures](frontend-evidence/after/) · [Room editor dialog](frontend-evidence/chrome-1366x768-room-editor.png) · [Payment decline](frontend-evidence/payment/chrome-payment-failure.png) · [Payment receipt](frontend-evidence/payment/chrome-confirmed-receipt.png)

