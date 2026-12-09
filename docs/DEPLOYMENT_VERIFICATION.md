# Deployment and database verification

## Environment

The specified repaired project built and ran on Windows, Java 17.0.1, Maven 3.9.11, Spring Boot 3.5.8 and MySQL Community 8.4.13. The system PATH initially pointed at Java 11 and lacked Maven and MySQL clients. The checks used local binaries and per-process environment variables. The default application URL targets MySQL port 3306, which had no listener. The existing local application and test schemas were on port 3307. The audit used port 3311 and a separate MySQL data directory.

Data on port 3307 was treated as existing development data to preserve. A consistent InnoDB dump was made with `mysqldump --single-transaction --quick --no-tablespaces --set-gtid-purged=OFF --skip-lock-tables --databases`. Both files are nonempty and have completion trailers. The application dump was successfully restored into the isolated audit instance. No destructive test ran against the original schemas. The original app and test schemas still had Flyway V1 and retained their initial booking counts of 3 and 1. [Post-audit query](audit-evidence/original-databases-after.txt)

| Protected database | Local backup relative to project root | Bytes | SHA-256 |
|---|---|---:|---|
| `group8_resort` | `docs/audit-evidence/backups/group8_resort-before-audit.sql` | 17,272 | `80783f1a4c4493c52bf6e38ae2e01a8b6874051d60304e58bc63512b9c29586f` |
| `group8_resort_test` | `docs/audit-evidence/backups/group8_resort_test-before-audit.sql` | 14,368 | `1343ed7b374415536ae441b3cbd34f94dbb91401e6b03372c4959291e028389c` |

Both dumps are local backups containing account and booking data and are ignored by Git. The historical pre-repair archive was read for comparison only.

## Migration

1. On empty `group8_resort_test` at port 3311, Flyway applied V1 and V2 to completion. [Log](audit-evidence/maven-baseline.log)
2. On a restored V1 application schema, V1 validated at checksum `1638635727` and V2 applied at checksum `-2043161512`. All three existing SENT rows remained unchanged. The schema retained nine business tables, seven foreign keys, the attempt-count CHECK from V1 and the enforced six-state CHECK from V2. [Before](audit-evidence/migration-before.txt) · [After](audit-evidence/migration-after.txt)
3. The constraint rejected an invalid state with error 3819. A real scheduler sweep persisted DELIVERY_UNKNOWN, error text, one attempt, a cleared lease and no next attempt. Restart left those values unchanged. [Constraint](audit-evidence/migration-invalid-state.txt) · [Persistence](audit-evidence/delivery-unknown-after-restart.txt)
4. Both the upgraded clone and the fresh browser schema started again using the final JAR. Flyway validated both files and reported nothing pending. The restarted browser app reopened the three confirmed bookings and receipts. [Upgraded restart](audit-evidence/upgrade-restarted-app.log) · [Browser restart](audit-evidence/browser-restarted-app.log)

No Flyway history rows were edited manually.

## Repeat on a second Windows computer

1. Install Java 17, Maven 3.9 and MySQL 8. Verify that Maven reports Java 17. Use a disposable MySQL test schema named `group8_resort_test` separate from the app's `group8_resort`. Create both using [db/create-databases.sql](../db/create-databases.sql) and grant the chosen DB user access as described in the [README](../README.md).
2. In PowerShell 7.2 or newer, run from this project root. Adjust the port to match the local MySQL server.

```powershell
$env:RESORT_DB_USER = 'group8_local'
$env:RESORT_DB_PASSWORD = Read-Host 'Enter the MySQL application password' -MaskInput
$env:RESORT_TEST_DB_URL = 'jdbc:mysql://127.0.0.1:3306/group8_resort_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
mvn clean verify
$env:RESORT_DB_URL = 'jdbc:mysql://127.0.0.1:3306/group8_resort?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:RESORT_PORT = '8088'
$env:RESORT_MAIL_MODE = 'mock'
java -jar target/resort-1.0.0.jar
```

3. After Flyway starts successfully, load [db/sample-data.sql](../db/sample-data.sql) once into the empty demo schema as documented in the README. Open `http://127.0.0.1:8088/`. For the original browser smoke tests, use the README's Playwright setup and set `RESORT_BROWSER_URL` to that address.
4. Save Maven, migration and Chrome/Edge evidence from the new computer. Run the 8 GB workload on the specified hardware. For a live QQ test, use approved credentials through environment variables and a controlled recipient inbox.

**Cross-device status: NOT TESTED.** The audit demo is served on port 8088 from the repaired JAR and the isolated browser schema on port 3311. The earlier local demo process was stopped to free port 8088 after its databases were backed up. Its original database was left available on port 3307.

