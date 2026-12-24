# AcadSight backend: audit resolution report

## 0. Verification status (read first)

| Verified here | NOT verified here |
|---|---|
| `V1` is catalog-identical to Hibernate's own generated schema (PostgreSQL 16.15). | **Java compilation.** No JDK 25, no Maven Central access. A `javac` pass (JDK 21, framework jars absent) showed no errors between the project's own classes, but this is not a build. |
| `V2` applies cleanly to a fresh DB (V1+V2) and to a simulated legacy dev DB; both end with identical schemas; backfills confirmed. | **Maven tests: none were run.** The Java tests are written but have never executed. |
| `docs/db/constraint-checks.sql`: 40 PASS / 0 FAIL on PostgreSQL 16. A two-session race on overlapping open assignments produced exactly one committed row (SQLSTATE 23P01). | Hibernate `validate` against the migrated schema; JPQL and entity-graph queries; `@Version`/pessimistic-lock behaviour. |
| | Boot 4.2 specifics: starter `spring-boot-starter-flyway`, `ResponseEntityExceptionHandler.handleMethodArgumentNotValid` signature, `ProblemDetail` rendering. |
| | PostgreSQL 19 (only 16 available); Java 25. |

Expect to fix small compile or test issues on the first `./mvnw verify`. Run it with `DB_PASSWORD` set and the `acadsight_test` database created.

## 1. Finding-by-finding resolution

Status: **Fixed** (implemented; see verification column of section 0), **Partial**, **Deferred** (intentionally not done), **N/A**.

| ID | Status | Resolution |
|---|---|---|
| C-1 assignment history | Fixed | `start_date`/`end_date` (inclusive, null end = open); exclusion constraints forbid overlaps and duplicate current rows; reassign/end/correct/current/as-of/history endpoints; row/section locks plus DB backstop. DB part verified on PG16; Java part unverified. |
| C-2 per-school numbers | Fixed | `school_id` on both profiles, `(school_id, admission_number)` / `(school_id, employee_number)` unique, employee nullable, blank to null, composite FK keeps profile school = user school. DB verified. |
| C-3 dev DB cannot migrate | Fixed | Flyway baseline path documented in `DATABASE_MIGRATION.md`; tested on a simulated legacy DB. |
| M-1 unhandled 500s | Fixed | `IllegalArgumentException` replaced by 400; `DataIntegrityViolationException` mapped by SQLState (409/400); `@Size` limits match columns; framework errors share one shape. |
| M-2 error formats | Fixed | RFC 9457 `ProblemDetail` everywhere; validation keeps every violation per field in `errors[]`. |
| M-3 School race | Fixed | `@Version` on `School`, `@Transactional` on `SchoolService`; `ConcurrencyFailureException` gives 409. |
| M-4 cross-field consistency | Partial | DB-enforced: enrollment year = section year; school current year belongs to school; profile school = user school. Service-only (no composite FK): section class/year same school, assignment teacher/subject/section same school. Full tenant-aware FKs deferred as disproportionate. |
| M-5 inactive users | Partial | Inactive teachers cannot be assigned; inactive students cannot be enrolled/reinstated. No DB check that a profile's user holds the matching role (always created together by the services). |
| M-6 inconsistent behaviour | Fixed | Scoped finders; wrong school and missing both give the same 404 text; academic-year activation wrong-school is now 404. |
| M-7 API surface | Partial | GET-by-id added for academic years, sections, subjects, enrollments, assignments, teachers, students, so every `Location` resolves. Class-teacher section route moved to `/sections/{id}/class-teacher-assignments` (**breaking change for any client using the old path**). POST on class-teacher is now create-only (it used to replace). `PUT .../activate` kept. |
| M-8 DTO conventions | Partial | Jakarta field annotations only, limits match columns, duplicate/IDE-generated annotations removed, unused DTO converted. Timestamps still generated three ways (unchanged, harmless). |
| M-9 ownership boilerplate | Fixed | Scoped repository finders replace the repeated load-and-compare blocks. |
| M-10 N+1 | Fixed (unverified) | Fetch joins / entity graphs on rosters, sections, teacher/student lists, assignments. Query counts not measured. |
| M-11 sort order | Partial | Natural ordering (2 before 10) for classes, sections, roll numbers, done in the service. No numeric key or schema change (D-1b, D-6 open). |
| M-12 indexes | Partial | Added for assignments by teacher and by section, class-teacher by teacher. Existing unique constraints already serve roster lookups; no extra index on `student_enrollments.academic_year_id` or `class_sections.academic_year_id` (no endpoint needs them yet). |
| M-13 email case | Fixed | Lower-cased and trimmed on write; DB check `email = lower(btrim(email))`; V2 normalises existing rows. |
| M-A users/roles | Fixed | Create teacher/student with user, BCrypt hash (`spring-security-crypto` only) and role; roles ADMIN/TEACHER/STUDENT seeded. No ADMIN user creation (deferred with auth). |
| M-B teacher listing | Fixed | `GET /teachers?active=&unassigned=&asOf=`. "Unassigned" = no subject or class-teacher assignment active on `asOf` (default today). |
| M-C by-teacher assignments | Fixed | Both assignment types, filters by subject/section/year/as-of. |
| M-D/M-E assignment lifecycles | Fixed | Assign, reassign (history kept), end, correct, get, section current/history, teacher view. No delete. |
| M-F enrollment lifecycle | Fixed | Get, by student, roster with status filter, same-year transfer, status transitions. |
| M-G ID-only responses | Fixed | Names, section, class, academic year in all assignment/enrollment responses. |
| M-H missing reads/updates | Partial | Get-by-id added. Update endpoints for classes/subjects/sections/years and school-wide section listing were **not** added (not required by the brief; no business rules invented). |
| M-I active flags on reference data | Deferred | Needs a decision on semantics. |
| M-J year rollover | Deferred | Out of scope. |
| S-1, S-2, S-3 (open tenant list, school writes, trusted `schoolId`) | Deferred | Needs authentication, which was explicitly excluded. |
| S-4 sequential ids | Deferred | Acceptable once authorization exists. |
| S-5 existence oracle | Fixed | Identical 404 for wrong-school and nonexistent. |
| Section 8 test gaps | Fixed (unverified) | See section 4. Weak `SchoolServiceTest` tests fixed (duplicate ids, tautological `createdAt`). |
| Section 9 future risks | Documented | `docs/FUTURE_COMPATIBILITY.md`. |
| CORS origin, `show-sql` in main properties | Deferred | Not part of this task. |

## 2. Open decisions (defaults implemented where independent)

| ID | Default used / recommended | Consequence |
|---|---|---|
| D-1 roll reuse after withdrawal | Roll stays reserved (unchanged). Recommend keeping it. | Reusing needs a partial unique index on ACTIVE rows only. |
| D-1b/D-6 numeric roll/class keys | Natural-order sort only. | Sorting is in memory, fine at school scale. |
| D-2 enrolling in a non-current year | Allowed (unchanged). | Pre-enrolment works; nothing stops stale-year enrolment. |
| D-3 school bootstrap / roles as enum | Roles stay a table, with `RoleName` enum for lookups. Bootstrap deferred. | |
| D-4 year-end completion | Not implemented; completion is per enrollment. | |
| D-5 assignment edge cases | New start must be after the old start; future starts allowed; no check against academic-year dates. | Dates outside the year are accepted. |
| D-7 case-insensitive names | Email only. | "Maths" and "maths" may coexist. |
| D-8 overlapping academic years | Allowed (unchanged); only end >= start is checked. | |
| D-9 schema tool | Flyway, adopted. | |

## 3. Endpoints (base `/api/schools/{schoolId}`)

**New**
- Teachers: `POST /teachers`, `GET /teachers?active&unassigned&asOf`, `GET/PUT /teachers/{id}`, `PUT /teachers/{id}/status`
- Students: `POST /students`, `GET /students?active`, `GET/PUT /students/{id}`, `PUT /students/{id}/status`
- Subject assignments: `POST /teacher-assignments/{id}/reassign`, `POST /teacher-assignments/{id}/end`, `PUT /teacher-assignments/{id}`, `GET /teacher-assignments/{id}`, `GET /sections/{sid}/teacher-assignments/history`, `GET /teachers/{tid}/teacher-assignments?subjectId&classSectionId&academicYearId&asOf`
- Class-teacher assignments: same set under `class-teacher-assignments`, plus `GET /sections/{sid}/class-teacher-assignments`, `.../history`, `GET /teachers/{tid}/class-teacher-assignments`
- Enrollments: `GET /enrollments/{id}`, `GET /students/{id}/enrollments`, `PUT /enrollments/{id}/section`, `PUT /enrollments/{id}/status`
- Reads: `GET /academic-years/{id}`, `GET /subjects/{id}`, `GET /classes/{classId}/sections/{sectionId}`

**Modified:** `GET /sections/{sid}/teacher-assignments` (current or `asOf`, `subjectId` filter; was all rows); `GET /sections/{sid}/enrollments?status=`; `POST /teacher-assignments` and `POST /class-teacher-assignments` now require `startDate` (optional `endDate`); academic-year and section responses gain `current` / `schoolClassName`; every error body is `application/problem+json`.

**Moved:** `GET /class-teacher-assignments/sections/{id}` becomes `GET /sections/{id}/class-teacher-assignments`.

## 4. Tests written (not executed)

Unit (Mockito): `TeacherAssignmentServiceTest`, `StudentEnrollmentServiceTest`, `TeacherServiceTest`, `SchoolServiceTest` (fixed), `NaturalOrderComparatorTest`. DTO validation: `DtoValidationTest`. Controller / error format (standalone MockMvc): `TeacherAssignmentControllerTest`, `GlobalExceptionHandlerTest`. Real PostgreSQL (`@SpringBootTest`, db `acadsight_test`): `PostgresIntegrationTest` (Flyway + `validate` on context load, per-school uniqueness, overlap and exclusion constraint, reassign history and as-of lookups, inactive teacher, cross-school isolation, enrollment lifecycle and DB year/section check, school current-year check). Not covered: a concurrent-request Java test (the race was verified in SQL only), and per-class unit tests for the thin class/section/subject/year services.

## 5. Files

**Added:** `db/migration/V1__baseline_schema.sql`, `V2__audit_corrections.sql`; `config/ApplicationConfig`; `util/NaturalOrderComparator`; `entity/RoleName`; `repository/{User,Role,UserRole}Repository`; `service/{User,Teacher,Student}Service`; `controller/{Teacher,Student}Controller`; DTOs `CreateTeacherRequest, UpdateTeacherRequest, CreateStudentRequest, UpdateStudentRequest, UpdateActiveStatusRequest, StudentResponse, ReassignAssignmentRequest, EndAssignmentRequest, CorrectAssignmentRequest, TransferEnrollmentRequest, UpdateEnrollmentStatusRequest`; tests listed above; `docs/*`.

**Modified:** `pom.xml` (Flyway, flyway-database-postgresql, spring-security-crypto; Java 25 unchanged), both `application.properties`, `School`, `StudentProfile`, `TeacherProfile`, `TeacherAssignment`, `ClassTeacherAssignment`, all repositories, `SchoolService`, `AcademicYearService`, `SchoolClassService`, `ClassSectionService`, `SubjectService`, `StudentEnrollmentService`, both assignment services (rewritten), `GlobalExceptionHandler` (rewritten), the academic-year/section/subject/enrollment/assignment controllers, and the DTOs they use.

**Removed:** nothing. The unused `findAllByUser_School_Id` and the old unique-based assignment finders were replaced by the new queries.

## 6. Remaining limitations

No authentication, so the school id in the URL is still trusted (S-1..S-3). Section transfer keeps no history. Natural sorting is in memory. Flyway V2 fails, by design, if existing data violates a new constraint; run the pre-checks in `DATABASE_MIGRATION.md`.
