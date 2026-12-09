# Known issues and acceptance conditions

| Item | Status and impact |
|---|---|
| QQ Mail delivery | **NOT TESTED.** Controlled credentials and inbox were unavailable. Mock acceptance verifies scheduling and DB transitions. Acceptance by a real SMTP server is separate from inbox delivery. |
| Ambiguous SMTP | Defined behavior is `DELIVERY_UNKNOWN` with persisted diagnostic information and no automatic resend. An operator decision is required for each ambiguous message. Working DS language about reclaiming ambiguous work differs from the current user instruction. V2 preserves historical V1 states, so older `FAILED` rows retain their original exact meaning and diagnostic text. |
| Scheduled delivery across downtime | The schedule selects tomorrow's eligible stays. A crash or downtime covering the full eligibility period can miss an unsent reminder. The midnight correction handles a delayed post-commit callback with a confirmed prior-day payment. Durable event replay is outside the working design. |
| Target performance | **NOT TESTED.** The required 8 GB machine was unavailable. The 31.6 GiB host result is supplemental. |
| Independent deployment | **NOT TESTED.** No second team computer was available. Follow the [deployment instructions](DEPLOYMENT_VERIFICATION.md) to collect that evidence. |
| Design baseline | A frozen, approved Stage 2 DS was unavailable. The working DS and ERD were reviewed. Repository contracts are implemented by concrete JDBC classes and the current ambiguous-outcome policy is documented in the requirements audit. |
| Flyway compatibility advisory | The installed Flyway version prints a MySQL 8.4 advisory. Migration, constraint enforcement and repeated startup passed on MySQL 8.4.13. Recheck the database-version combination for deployment to another environment. |

The audited prototype can enter user acceptance testing with the above conditions tracked. The tested release remains a local demo with simulated payments and loopback defaults.

