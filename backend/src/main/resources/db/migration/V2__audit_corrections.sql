-- =====================================================================
-- V2 - Audit corrections
--
-- Adds, on top of the V1 baseline:
--   * optimistic locking for schools
--   * assignment history (start/end dates) with PostgreSQL exclusion
--     constraints preventing overlapping periods
--   * school-scoped admission / employee numbers (school_id on profiles)
--   * database-level consistency between related rows (composite FKs)
--   * date / normalisation CHECK constraints
--   * indexes for the implemented access paths
--   * the three agreed roles (ADMIN, TEACHER, STUDENT)
--
-- Safe for databases that already contain data: new NOT NULL columns are
-- back-filled before the NOT NULL is applied.
-- Requires the btree_gist extension (a "trusted" extension in PostgreSQL 13+,
-- installable by the database owner; it ships with the standard contrib set).
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- ---------------------------------------------------------------------
-- 1. schools: optimistic locking (prevents lost updates, e.g. a school
--    edit silently reverting a concurrent academic-year activation)
-- ---------------------------------------------------------------------
ALTER TABLE schools ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- ---------------------------------------------------------------------
-- 2. roles: seed the three agreed roles and keep the set closed
-- ---------------------------------------------------------------------
INSERT INTO roles (name) VALUES ('ADMIN'), ('TEACHER'), ('STUDENT')
ON CONFLICT (name) DO NOTHING;

ALTER TABLE roles
    ADD CONSTRAINT chk_role_name CHECK (name IN ('ADMIN', 'TEACHER', 'STUDENT'));

-- ---------------------------------------------------------------------
-- 3. users: case-insensitive global email uniqueness.
--    Emails are stored trimmed and lower-case; the existing unique
--    constraint uk_user_email then enforces case-insensitive uniqueness.
--    (id, school_id) is the target of the profile composite foreign keys.
-- ---------------------------------------------------------------------
UPDATE users SET email = lower(btrim(email)) WHERE email <> lower(btrim(email));

ALTER TABLE users
    ADD CONSTRAINT chk_user_email_normalized CHECK (email = lower(btrim(email)));

ALTER TABLE users
    ADD CONSTRAINT uk_user_id_school UNIQUE (id, school_id);

-- ---------------------------------------------------------------------
-- 4. Profiles: school_id, school-scoped identifiers, and a composite FK
--    guaranteeing the profile's school equals its user's school.
--    The composite FK subsumes the old single-column user_id FK, which is
--    dropped as redundant. user_id stays UNIQUE (one-to-one with users).
-- ---------------------------------------------------------------------
ALTER TABLE student_profiles ADD COLUMN school_id BIGINT;
UPDATE student_profiles sp SET school_id = u.school_id FROM users u WHERE u.id = sp.user_id;
ALTER TABLE student_profiles ALTER COLUMN school_id SET NOT NULL;

ALTER TABLE student_profiles
    ADD CONSTRAINT uk_student_profile_school_admission UNIQUE (school_id, admission_number);
ALTER TABLE student_profiles
    ADD CONSTRAINT chk_student_profile_admission_not_blank CHECK (btrim(admission_number) <> '');
ALTER TABLE student_profiles
    ADD CONSTRAINT fk_student_profile_user_school
    FOREIGN KEY (user_id, school_id) REFERENCES users (id, school_id);
ALTER TABLE student_profiles DROP CONSTRAINT IF EXISTS FK32koy3tgqtaujxhfsn0b9pel2;

ALTER TABLE teacher_profiles ADD COLUMN school_id BIGINT;
UPDATE teacher_profiles tp SET school_id = u.school_id FROM users u WHERE u.id = tp.user_id;
ALTER TABLE teacher_profiles ALTER COLUMN school_id SET NOT NULL;

-- Employee number is optional; PostgreSQL unique constraints allow many NULLs.
UPDATE teacher_profiles SET employee_number = NULL WHERE btrim(employee_number) = '';
ALTER TABLE teacher_profiles
    ADD CONSTRAINT uk_teacher_profile_school_employee UNIQUE (school_id, employee_number);
ALTER TABLE teacher_profiles
    ADD CONSTRAINT chk_teacher_profile_employee_not_blank
    CHECK (employee_number IS NULL OR btrim(employee_number) <> '');
ALTER TABLE teacher_profiles
    ADD CONSTRAINT fk_teacher_profile_user_school
    FOREIGN KEY (user_id, school_id) REFERENCES users (id, school_id);
ALTER TABLE teacher_profiles DROP CONSTRAINT IF EXISTS FK38hlnhfrimybow0wdfwnsfhew;

-- ---------------------------------------------------------------------
-- 5. Enrollment: the enrollment's academic year must be the academic year
--    of its section. The composite FK subsumes the single-column section
--    and academic-year FKs, which are dropped as redundant.
-- ---------------------------------------------------------------------
ALTER TABLE class_sections
    ADD CONSTRAINT uk_class_section_id_year UNIQUE (id, academic_year_id);

ALTER TABLE student_enrollments
    ADD CONSTRAINT fk_enrollment_section_year
    FOREIGN KEY (class_section_id, academic_year_id)
    REFERENCES class_sections (id, academic_year_id);
ALTER TABLE student_enrollments DROP CONSTRAINT IF EXISTS FKh01w316wdi4g7eq8eno2om7cj;
ALTER TABLE student_enrollments DROP CONSTRAINT IF EXISTS FKp9ad8wab31alfqdovdvfn9l42;

-- ---------------------------------------------------------------------
-- 6. Academic years: database backstop for the agreed validation rules and
--    a composite FK guaranteeing a school's current academic year belongs
--    to that same school (replaces the single-column FK).
-- ---------------------------------------------------------------------
ALTER TABLE academic_years
    ADD CONSTRAINT chk_academic_year_years CHECK (end_year = start_year + 1);
ALTER TABLE academic_years
    ADD CONSTRAINT chk_academic_year_dates
    CHECK (start_date < end_date
           AND EXTRACT(YEAR FROM start_date) = start_year
           AND EXTRACT(YEAR FROM end_date) = end_year);

ALTER TABLE academic_years
    ADD CONSTRAINT uk_academic_year_school_id UNIQUE (school_id, id);

ALTER TABLE schools
    ADD CONSTRAINT fk_school_current_academic_year
    FOREIGN KEY (id, current_academic_year_id) REFERENCES academic_years (school_id, id);
ALTER TABLE schools DROP CONSTRAINT IF EXISTS FKa02yjwhcl4u61q2bv4i9w1wjj;

-- ---------------------------------------------------------------------
-- 7. Subject-teacher assignment history.
--    Inclusive [start_date, end_date]; NULL end_date = open-ended.
--    The exclusion constraint forbids overlapping periods for the same
--    subject and section; because two open-ended periods always overlap,
--    it also guarantees at most one open ("current") assignment, so no
--    separate partial unique index is needed.
-- ---------------------------------------------------------------------
ALTER TABLE teacher_assignments ADD COLUMN start_date DATE;
ALTER TABLE teacher_assignments ADD COLUMN end_date DATE;

-- Existing rows predate history: they started with their academic year.
UPDATE teacher_assignments ta
   SET start_date = ay.start_date
  FROM class_sections cs
  JOIN academic_years ay ON ay.id = cs.academic_year_id
 WHERE cs.id = ta.class_section_id;

ALTER TABLE teacher_assignments ALTER COLUMN start_date SET NOT NULL;

ALTER TABLE teacher_assignments DROP CONSTRAINT uk_teacher_assignment_subject_section;

ALTER TABLE teacher_assignments
    ADD CONSTRAINT chk_teacher_assignment_dates CHECK (end_date IS NULL OR end_date >= start_date);
ALTER TABLE teacher_assignments
    ADD CONSTRAINT ex_teacher_assignment_no_overlap
    EXCLUDE USING gist (
        subject_id       WITH =,
        class_section_id WITH =,
        daterange(start_date, end_date, '[]') WITH &&
    );

CREATE INDEX ix_teacher_assignments_teacher ON teacher_assignments (teacher_profile_id);
CREATE INDEX ix_teacher_assignments_section ON teacher_assignments (class_section_id);

-- ---------------------------------------------------------------------
-- 8. Class-teacher assignment history (same semantics, per section).
--    The exclusion constraint's index also serves lookups by section.
-- ---------------------------------------------------------------------
ALTER TABLE class_teacher_assignments ADD COLUMN start_date DATE;
ALTER TABLE class_teacher_assignments ADD COLUMN end_date DATE;

UPDATE class_teacher_assignments cta
   SET start_date = ay.start_date
  FROM class_sections cs
  JOIN academic_years ay ON ay.id = cs.academic_year_id
 WHERE cs.id = cta.class_section_id;

ALTER TABLE class_teacher_assignments ALTER COLUMN start_date SET NOT NULL;

ALTER TABLE class_teacher_assignments DROP CONSTRAINT uk_class_teacher_assignment_section;

ALTER TABLE class_teacher_assignments
    ADD CONSTRAINT chk_class_teacher_assignment_dates CHECK (end_date IS NULL OR end_date >= start_date);
ALTER TABLE class_teacher_assignments
    ADD CONSTRAINT ex_class_teacher_assignment_no_overlap
    EXCLUDE USING gist (
        class_section_id WITH =,
        daterange(start_date, end_date, '[]') WITH &&
    );

CREATE INDEX ix_class_teacher_assignments_teacher ON class_teacher_assignments (teacher_profile_id);
