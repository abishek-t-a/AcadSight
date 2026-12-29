# Database management (Flyway)

The schema is owned by Flyway (`src/main/resources/db/migration`). Hibernate runs with
`spring.jpa.hibernate.ddl-auto=validate` and only checks that the entities match.

| Migration | Content |
|---|---|
| `V1__baseline_schema.sql` | The schema exactly as Hibernate generated it before this change (13 tables, same FK names). Verified catalog-identical on PostgreSQL 16. |
| `V2__audit_corrections.sql` | `btree_gist`, `schools.version`, seeded roles, email normalisation, profile `school_id` and per-school unique numbers, composite FKs, academic-year checks, assignment `start_date`/`end_date`, exclusion constraints, indexes. |

Requires the `btree_gist` extension (shipped with PostgreSQL contrib, a trusted extension: `CREATE EXTENSION`
works for the database owner on PG 13+; otherwise run it once as a superuser).

## A. Fresh database

```sql
CREATE DATABASE acadsight;
```
```bash
export DB_PASSWORD=...
./mvnw spring-boot:run        # Flyway applies V1 then V2
```

## B. Existing development database (created earlier by `ddl-auto=update`)

Nothing is deleted or recreated. Flyway is told that the existing schema equals V1, then applies V2 on top.

1. **Back up first:** `pg_dump -U postgres -Fc acadsight > acadsight_before_v2.dump`
2. Check the data V2 will tighten (each query should return no rows, or you should review them):
   ```sql
   -- duplicate emails once lower-cased (V2 lower-cases them and would fail on a clash)
   SELECT lower(btrim(email)), count(*) FROM users GROUP BY 1 HAVING count(*) > 1;
   -- duplicate employee/admission numbers inside one school
   SELECT u.school_id, t.employee_number, count(*) FROM teacher_profiles t JOIN users u ON u.id = t.user_id
     WHERE btrim(t.employee_number) <> '' GROUP BY 1,2 HAVING count(*) > 1;
   SELECT u.school_id, s.admission_number, count(*) FROM student_profiles s JOIN users u ON u.id = s.user_id
     GROUP BY 1,2 HAVING count(*) > 1;
   -- enrollments whose year differs from their section's year
   SELECT e.id FROM student_enrollments e JOIN class_sections c ON c.id = e.class_section_id
     WHERE c.academic_year_id <> e.academic_year_id;
   -- schools whose current year belongs to another school
   SELECT s.id FROM schools s JOIN academic_years a ON a.id = s.current_academic_year_id WHERE a.school_id <> s.id;
   ```
3. Start the application once with the baseline variables (environment only, not stored in the repo):
   ```bash
   export DB_PASSWORD=...
   export SPRING_FLYWAY_BASELINE_ON_MIGRATE=true
   export SPRING_FLYWAY_BASELINE_VERSION=1
   ./mvnw spring-boot:run
   ```
   Flyway records V1 as the baseline (without running it) and then runs V2.
   Existing assignment rows get `start_date` = the start date of their section's academic year, `end_date` = NULL.
4. Afterwards unset the two variables; `flyway_schema_history` now holds the state.

If step 3 fails, V2 runs in one transaction, so nothing is half-applied; fix the data and rerun.

## C. Test database (separate)

```sql
CREATE DATABASE acadsight_test;
```
Tests use `acadsight_test` (`src/test/resources/application.properties`), build it through Flyway and truncate it
between tests. Never point it at `acadsight`.

## D. Extra checks

`docs/db/constraint-checks.sql` is a plain-SQL script that exercises every new constraint (40 checks) against a
database that has V1+V2 applied; run it on a scratch database only.

## E. V3–V5 (authentication, account security, history)

| Migration | Change |
|---|---|
| V3 `spring_session` | `spring_session`, `spring_session_attributes` and indexes. Flyway owns them; `spring.session.jdbc.initialize-schema=never`. |
| V4 `account_security` | `users.must_change_password` (default TRUE, so every existing account must change its password), `users.security_version`, `users.version`, `student_enrollments.version`, trigger rejecting STUDENT together with ADMIN/TEACHER, table `account_audit`. |
| V5 `history_and_tenant_guards` | Table `enrollment_section_transfers` (+ composite foreign keys and index), triggers rejecting cross-school links on sections, enrollments and both assignment tables. |

V4 and V5 stop with an error if existing rows already violate the new rules; nothing is deleted.
Check an upgraded database with `docs/db/new-guard-checks.sql`. To start over on a
development database only: `docs/db/reset-dev-database.sql`.
