# Phase 1: automated test coverage review

## Status
| Item | Result |
|---|---|
| Original suite | 63 tests. Your uploaded `target/surefire-reports` shows 63 run, 0 failed, 0 skipped (Windows 11, Java 25, PostgreSQL 19) |
| New tests | 19 test methods, 31 executions (3 concurrency methods repeat 5 times). Expected total: 94 |
| New tests executed | **None.** Maven Central is blocked where they were written, so Spring cannot be built there |
| Type-check | javac 25 passed against your compiled project classes and real JUnit/AssertJ. Spring, MockMvc and Flyway were replaced by hand-written stubs, so their signatures are **not** verified |
| PostgreSQL 16 | V1+V2 apply; `constraint-checks.sql` 40 PASS / 0 FAIL; the upgrade test's legacy-data SQL upgrades and back-fills as asserted |
| Main code | Unchanged. Existing tests unchanged |

**Phase 1 closes only after `.\mvnw.cmd test` passes on your machine.**

## Existing inventory
| File | Tests | Type | Assessment |
|---|---|---|---|
| BackendApplicationTests | 1 | Context load | Overlaps PostgresIntegrationTest; harmless |
| SchoolRepositoryTest | 1 | Repository, real DB | Tests Spring Data only; low value |
| PostgresIntegrationTest | 9 | Services, real DB | The strongest tests in the suite |
| TeacherAssignmentServiceTest | 13 | Unit, mocks | Good rule coverage. `wrongSchoolAndMissing...` is misleading: both cases are the same empty mock, so it proves nothing about ownership |
| StudentEnrollmentServiceTest | 10 | Unit, mocks | Good. `studentFromAnotherSchoolIsNotFound` is mock-only for the same reason |
| TeacherServiceTest | 4 | Unit, mocks | Narrow: list filters and employee number |
| SchoolServiceTest | 5 | Unit, mocks | Simple CRUD |
| TeacherAssignmentControllerTest | 5 | Standalone MockMvc, mocked service | Routing and validation only |
| GlobalExceptionHandlerTest | 7 | Standalone MockMvc | Good error mapping coverage |
| DtoValidationTest | 5 | Unit | Fine |
| NaturalOrderComparatorTest | 3 | Unit | Fine |

`TestData` is a helper. Postman runs are manual API checks and are not counted.

## Business rules
| Rule | Before | Added | State |
|---|---|---|---|
| Overlapping subject assignments | Unit, DB | Concurrent requests | Covered |
| Overlapping class-teacher assignments | SQL script only | Lifecycle, date boundaries, DB, concurrency | Covered |
| Inactive teacher assignment | Unit, DB | Class-teacher reassign | Covered; see finding 5 |
| Duplicate enrollment | Unit, service+DB | Concurrent requests | Covered |
| Cross-school references | Partial | Writes on assignments, enrollments, people, structure | Service level only; HTTP isolation needs Phase 2-4 |
| Invalid assignment date range | Unit | Inclusive boundaries | Covered |
| Academic-year rules | SQL script only | Service rules, current-year selection | Covered |
| Duplicate roll number | Unit | Section scope, failed transfer leaves row unchanged | Covered |
| Historical preservation | Reassign, withdraw | Promotion, repeat year, class-teacher history | Covered; section transfer keeps no history |
| Invalid role combinations | None | None | **Not implemented** (finding 3) |
| Profile school = user school | SQL script only | DB test | Covered |
| V1 to V2 upgrade with data | Manual | Automated | Covered |
| Real-stack HTTP errors | None | 409, 404, malformed JSON | Covered |

StudentService and the class/section/subject services are covered through the new integration tests rather than mock tests.

## Findings from reading the code (not fixed in Phase 1, not reproduced at runtime)
1. **Lost update on enrollments.** `StudentEnrollment` has no `@Version` or lock. A transfer racing a withdrawal can write `ACTIVE` back over `WITHDRAWN`.
2. **Lost update on users.** `User` has the same gap. A profile edit racing a deactivation can re-activate the account. Must be fixed in Phase 2.
3. **Role rule not enforced.** Nothing in code or database stops STUDENT being combined with ADMIN/TEACHER. No endpoint adds roles today, so it cannot yet be triggered. Fix in Phase 3/5.
4. **Likely 500 on long non-English passwords.** `@Size(max = 72)` counts characters; BCrypt's limit is 72 bytes and recent Spring Security rejects longer input. A Tamil password of about 25+ characters would pass validation and then fail. Fix in Phase 2.
5. `correct` on an assignment that keeps the same, now inactive, teacher can extend or reopen it. Product question.
6. Assignment tables have no database guard against cross-school teacher/subject/section (service check only). Phase 4.
7. Phase 2 note: the catch-all `Exception` handler would turn a method-security `AccessDeniedException` into a 500 unless handled explicitly.

## Decisions needed before Phases 3-6 (recommendation in brackets)
1. May a teacher see students of sections they only teach a subject in? (Yes, read-only roster; full profile for the class teacher.)
2. Who can create a new school once login exists? (Command-line bootstrap creates a school and its first admin; no HTTP endpoint.)
3. How do teachers and students get passwords? (Admin sets a temporary one; change forced at first login.)
4. Is section-transfer history needed before marks/attendance exist? (Yes, add it in Phase 6.)
5. Should correcting an inactive teacher's assignment be limited to closing it? (Yes.)

Marks entry permissions cannot be implemented yet: there is no marks or exam module.

## Checkpoint
- Done: Phase 1 review and tests, pending your test run.
- Not started: Phases 2-6 and the final review.
- Resume: run the tests, fix any failures, then Phase 2 (Spring Security + Spring Session JDBC, findings 2, 4, 7).
- Phase 2 needs the Boot-managed Spring Security/Session versions, so it needs Maven Central access to build and verify.

## Run (PowerShell, from `backend`)
```powershell
# once, if missing:  psql -U postgres -c "CREATE DATABASE acadsight_test;"
$env:DB_PASSWORD = "your-password"
.\mvnw.cmd clean test
```
