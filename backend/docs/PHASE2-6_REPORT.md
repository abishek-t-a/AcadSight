# AcadSight: Phases 2–6 report

## Completion assessment
**Implemented but not compiled or run (Java). Database migrations verified.**
Maven Central was blocked in the build environment, so Spring dependencies were unavailable.
No phase from 2 to 6 is complete until `clean test` passes on your machine.

## A. Phases
| Phase | Implemented | Tests written (not run) |
|---|---|---|
| 1 Test review | closed: you ran 94 tests, 0 failures | |
| 2 Authentication | session login/logout, Spring Session JDBC, CSRF, CORS, PBKDF2 with BCrypt upgrade, forced password change, session revocation | `AuthenticationHttpTest` (11), `SessionSchemaIntegrationTest` (1) |
| 3 RBAC | URL rules plus `@PreAuthorize` on every school handler, data minimisation | `AuthorizationHttpTest` (6, shared with phase 4) |
| 4 School isolation | path school must equal the account's school; database triggers against cross-school links | same, and `new-guard-checks.sql` (run) |
| 5 Provisioning | command-line bootstrap, admin management, temporary passwords, last-admin protection, role rule | `ProvisioningIntegrationTest` (6) |
| 6 History | transfer history, atomic promotion/repeat, inactive-teacher correction, optimistic locking | `PromotionAndHistoryIntegrationTest` (6) |

## B. Architecture
Unchanged layered modular monolith, one PostgreSQL database. Added package `security`
(principal, account-state filter, tenant interceptor, access policy), `SecurityConfig`, `WebConfig`,
`BootstrapRunner`. No JWT, no Redis.

## C. Database
See `DATABASE_MIGRATION.md` section E. V1 and V2 are unchanged.

## D. API and authorization
See `SECURITY_AND_API.md`, including breaking changes. The frontend needs changes before it
will work with this backend.

## E. Tests
| | Count |
|---|---|
| Before this work (run by you, passed) | 94 |
| New test executions | 30 |
| Expected total | 124 |
| Executed on the phase 2–6 code | 0 |

Adjusted existing tests: password hash prefix, password length limit, enrollment service test
constructor, table cleanup, and the HTTP error test (now a real HTTP client with a login).

Executed here, on PostgreSQL 16 (you use 19):
- V1–V5 on a fresh database
- upgrade of V1 data through V5 in a separate schema
- `new-guard-checks.sql` 10/10 and `constraint-checks.sql` 40/40
- dev reset script, including its refusal of an unknown database

A `javac` pass without the libraries showed no errors in references between project classes, apart
from methods inherited from Spring Data. It cannot check any use of Spring APIs, so compile
errors there are still possible.

## F. Security and tenant isolation
Designed and covered by tests, **not verified by execution**, except the database triggers
(role combination and cross-school links). No independent review was done.

## G. Promotion, repeat year, transfer, history
Promotion and repeat create a new enrollment and mark the old one COMPLETED; transfers append a
history row. Covered by tests that have not run. Transfers made before this change have no history.

## H. Decisions
Yours: subject-teacher read-only rosters, fuller class-teacher view, CLI provisioning, temporary
passwords, transfer history, close-only correction for inactive teachers, PBKDF2 with BCrypt
compatibility, removal of `POST /api/schools`.

Mine (change if you disagree):
- students cannot read reference data (classes, subjects) or assignment lists
- teacher access depends on an assignment active today in the current academic year
- subject teachers see active students only, without admission numbers
- promotion is all-or-nothing, at most 200, into the next start year only
- transfer date defaults to today, kept within the year, never in the future
- you cannot deactivate yourself or remove your own admin role
- `add-admin` works only when a school has no active admin
- all existing accounts must change password after V4

## I. Limitations and risks
No login rate limiting (add before public deployment), no email password reset, no MFA, no purge
or read API for `account_audit`. Each authenticated request re-reads the account, a few extra
queries. SameSite=Lax needs frontend and API on the same site. Existing accounts with no admin
need `add-admin`.

## J. Local verification (PowerShell)
Extract into a **new** folder: `config/CorsConfig.java` was deleted and must not survive.

```powershell
java -version                       # 25
$env:DB_PASSWORD = "<password>"
# once, if missing:  psql -U postgres -c "CREATE DATABASE acadsight_test;"
.\mvnw.cmd clean test               # expect 124 tests
psql -U postgres -d acadsight_test -f docs\db\new-guard-checks.sql
.\mvnw.cmd clean package
```
Back up a development database you care about, start the application once to migrate it, then
create a school with the command in `SECURITY_AND_API.md`. If Flyway reports a failure in the
test database, reset it: `psql -U postgres -d acadsight_test -f docs\db\reset-dev-database.sql`.

## Checkpoint
Next step: run `clean test` and share the first compile error or failing test output.
