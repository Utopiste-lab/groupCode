# Group 8 Holiday Resort Booking System

Stage 3 runnable prototype for RS v2.0. The local app uses Java 17, Spring Boot 3.5.8, Spring MVC, Spring Security, Thymeleaf, Bootstrap 5, Maven and MySQL 8. Spring JDBC and Flyway implement the Stage 2 relational design.

- [Source inventory and decisions](docs/source-inventory.md)
- [Requirements and implementation mapping](docs/requirements.md)
- [Post-repair audit](docs/POST_REPAIR_AUDIT_REPORT.md)
- [Final test execution results](docs/FINAL_TEST_RESULTS.md)
- [Frontend redesign changelog](docs/FRONTEND_CHANGELOG.md)
- [Frontend regression and screenshots](docs/FRONTEND_REGRESSION.md)

## First run on Windows

Install a Java 17 JDK, Maven 3.9 and MySQL 8 with its command-line client. Start MySQL on loopback. Run these commands from the project root in PowerShell. The examples use port 3306 for MySQL and 8080 for the website.

```powershell
java -version
mvn -version
Get-Content db/create-databases.sql | mysql --host=127.0.0.1 --port=3306 --user=root --password
mysql --host=127.0.0.1 --port=3306 --user=root --password
```

In the MySQL prompt, create the local application account with a password of your choice. Grant it access to the application and dedicated test schemas.

```sql
CREATE USER 'group8_local'@'127.0.0.1' IDENTIFIED BY 'REPLACE_WITH_A_LOCAL_PASSWORD';
GRANT ALL ON group8_resort.* TO 'group8_local'@'127.0.0.1';
GRANT ALL ON group8_resort_test.* TO 'group8_local'@'127.0.0.1';
EXIT;
```

Build and start the app. Flyway applies the [schema migration](src/main/resources/db/migration/V1__create_core_schema.sql) on startup.

```powershell
$env:RESORT_DB_URL = 'jdbc:mysql://127.0.0.1:3306/group8_resort?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:RESORT_DB_USER = 'group8_local'
$env:RESORT_DB_PASSWORD = Read-Host 'Enter the local MySQL application password' -MaskInput
mvn -DskipTests package
java -jar target/resort-1.0.0.jar
```

In a second PowerShell window at the project root, load the optional sample data once, after startup completes.

```powershell
Get-Content db/sample-data.sql | mysql --host=127.0.0.1 --port=3306 --user=group8_local --password group8_resort
Start-Process 'http://127.0.0.1:8080/'
```

Use password `ResortDemo8` for these local demo accounts. Guests can search and view rooms before signing in.

| Email | Role |
|---|---|
| `customer@example.test` | Customer |
| `member@example.test` | Customer with active membership |
| `staff@example.test` | Pre-created staff |

## Demonstrate the workflows

1. Search dates starting tomorrow or later in Asia/Shanghai. Open a room and reserve it with an optional note. The pending record displays its 10-minute deadline.
2. Pay with Alipay or Wechat and open the receipt. Join membership separately for CNY 99.00. The 10% discount applies when a new booking is created.
3. Sign in as staff to edit the catalogue, inspect occupancy on a selected date, search bookings, or update a special request. The customer can see the updated status in their booking.
4. Confirm a booking for tomorrow in the default mock mail mode. Check the process log for `Mock SMTP accepted reminder for booking ...`, or check `reminder_log` in MySQL. The mock records a transport outcome and sends no external email.

The simulator defaults to success. Set `RESORT_PAYMENT_SUCCESS=false` before starting the app to demonstrate failed booking and membership payments. Set it back to `true` and restart to pay an eligible hold. No payment credentials are collected.

SMTP is opt-in via `RESORT_MAIL_MODE=smtp`, `RESORT_SMTP_USER` and `RESORT_SMTP_PASSWORD` for a configured QQ Mail account. The defaults are `smtp.qq.com` and TLS port 465. Set `RESORT_CONTACT` to the resort's actual arrival contact instructions for live testing. Ambiguous SMTP outcomes are recorded as `DELIVERY_UNKNOWN` and are not automatically retried under the current design decision. See the [source inventory](docs/source-inventory.md).

## Run tests

Use a dedicated disposable `group8_resort_test` schema. The suite clears its fixture tables before each case. The application database is separate.

```powershell
$env:RESORT_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/group8_resort_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
mvn verify
```

Set `RESORT_DB_USER` and `RESORT_DB_PASSWORD` in this shell as above. Surefire XML and text reports are under `target/surefire-reports`. Without a valid test-schema URL, the MySQL integration class is skipped. The test suite uses a fixed clock and mock payment and mail adapters. It also sends 100 HTTP searches against the embedded web server and MySQL.

The optional [browser smoke test](scripts/browser-smoke.cjs) requires Node.js, Playwright and installed Chrome and Edge. Run it against the running, seeded demo database. It creates test accounts, catalogue records and confirmed bookings so that persistence can be inspected.

```powershell
npm.cmd install --prefix target/browser-tools playwright
$env:NODE_PATH = Join-Path (Get-Location) 'target/browser-tools/node_modules'
$env:RESORT_BROWSER_URL = 'http://127.0.0.1:8080'
node scripts/browser-smoke.cjs chrome
node scripts/browser-smoke.cjs msedge
```

## Code map

| Directory | Responsibility |
|---|---|
| `src/main/java/group8/resort/web` | Spring MVC routes and form handling |
| `src/main/java/group8/resort/service` | Rules, services and transaction boundaries |
| `src/main/java/group8/resort/domain` | Q6 Payment, records and enums |
| `src/main/java/group8/resort/repository` | Parameterized MySQL queries |
| `src/main/java/group8/resort/integration` | Simulated payment and SMTP adapters |
| `src/main/java/group8/resort/scheduler` | Hold expiration, completion and reminder jobs |
| `src/main/resources/templates` | Browser views |
| `src/test` | JUnit 5, Mockito and Spring Boot tests |


## Forward schema migrations

Flyway applies all migrations in `src/main/resources/db/migration/` in version order. The original V1 schema is retained unchanged; V2 adds the distinct `DELIVERY_UNKNOWN` reminder state for ambiguous SMTP outcomes. Do not edit an already-applied migration: add a new versioned migration for future schema changes.
