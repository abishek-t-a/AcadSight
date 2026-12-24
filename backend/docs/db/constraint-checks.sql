\set ON_ERROR_STOP off
BEGIN;
CREATE FUNCTION pg_temp.expect_fail(label text, stmt text, want text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE st text;
BEGIN
  BEGIN
    EXECUTE stmt;
    RAISE NOTICE 'FAIL  % -> statement unexpectedly succeeded', label;
  EXCEPTION WHEN OTHERS THEN
    GET STACKED DIAGNOSTICS st = RETURNED_SQLSTATE;
    IF st = want THEN RAISE NOTICE 'PASS  % (SQLSTATE %)', label, st;
    ELSE RAISE NOTICE 'FAIL  % -> got SQLSTATE % (%), wanted %', label, st, SQLERRM, want; END IF;
  END;
END $$;
CREATE FUNCTION pg_temp.expect_ok(label text, stmt text) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
  BEGIN
    EXECUTE stmt;
    RAISE NOTICE 'PASS  % (accepted)', label;
  EXCEPTION WHEN OTHERS THEN
    RAISE NOTICE 'FAIL  % -> rejected: %', label, SQLERRM;
  END;
END $$;

-- fixture: two schools, years, classes, sections, subject, users, profiles
INSERT INTO schools (created_at,address,name) VALUES (now(),'a','S1'),(now(),'b','S2');
INSERT INTO academic_years (school_id,start_year,end_year,start_date,end_date,created_at)
  VALUES (1,2026,2027,'2026-06-01','2027-04-30',now()),(2,2026,2027,'2026-06-01','2027-04-30',now()),(1,2027,2028,'2027-06-01','2028-04-30',now());
INSERT INTO school_classes (school_id,name) VALUES (1,'C10'),(2,'C10');
INSERT INTO class_sections (school_class_id,academic_year_id,name) VALUES (1,1,'A'),(1,3,'A'),(2,2,'A');
INSERT INTO subjects (school_id,name) VALUES (1,'Maths'),(1,'Physics');
INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES
 (1,'T1','t1@x.com','h',true,now(),now()),(1,'T2','t2@x.com','h',true,now(),now()),
 (1,'S1','s1@x.com','h',true,now(),now()),(1,'S2','s2@x.com','h',true,now(),now()),(2,'T3','t3@x.com','h',true,now(),now());
INSERT INTO teacher_profiles (user_id,school_id,employee_number) VALUES (1,1,'E1'),(2,1,NULL),(5,2,'E1');
INSERT INTO student_profiles (user_id,school_id,admission_number) VALUES (3,1,'A1');

SELECT pg_temp.expect_ok('same employee number allowed in different schools', 'SELECT 1');  -- (E1 in S1 and S2 inserted above)
SELECT pg_temp.expect_ok('two NULL employee numbers allowed in one school', $$INSERT INTO teacher_profiles (user_id,school_id,employee_number) SELECT 4,1,NULL$$);
SELECT pg_temp.expect_fail('duplicate employee number in same school rejected', $$INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES (1,'T4','t4@x.com','h',true,now(),now()); INSERT INTO teacher_profiles (user_id,school_id,employee_number) SELECT max(id),1,'E1' FROM users$$, '23505');
SELECT pg_temp.expect_fail('blank employee number rejected', $$UPDATE teacher_profiles SET employee_number='  ' WHERE id=1$$, '23514');
SELECT pg_temp.expect_fail('duplicate admission number in same school rejected', $$INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES (1,'S9','s9@x.com','h',true,now(),now()); INSERT INTO student_profiles (user_id,school_id,admission_number) SELECT max(id),1,'A1' FROM users$$, '23505');
SELECT pg_temp.expect_ok('same admission number allowed in a different school', $$INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES (2,'S8','s8@x.com','h',true,now(),now()); INSERT INTO student_profiles (user_id,school_id,admission_number) SELECT max(id),2,'A1' FROM users$$);
SELECT pg_temp.expect_fail('profile school different from user school rejected', $$INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES (1,'S7','s7@x.com','h',true,now(),now()); INSERT INTO student_profiles (user_id,school_id,admission_number) SELECT max(id),2,'Z9' FROM users$$, '23503');
SELECT pg_temp.expect_fail('second profile for same user rejected (one-to-one)', $$INSERT INTO student_profiles (user_id,school_id,admission_number) VALUES (3,1,'A2')$$, '23505');
SELECT pg_temp.expect_fail('email differing only by case rejected', $$INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES (1,'D','T1@X.com','h',true,now(),now())$$, '23514');
SELECT pg_temp.expect_fail('duplicate email rejected', $$INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at) VALUES (2,'D','t1@x.com','h',true,now(),now())$$, '23505');
SELECT pg_temp.expect_fail('unknown role name rejected', $$INSERT INTO roles (name) VALUES ('PRINCIPAL')$$, '23514');

-- school current academic year ownership
SELECT pg_temp.expect_fail('school cannot point to another school''s academic year', $$UPDATE schools SET current_academic_year_id=2 WHERE id=1$$, '23503');
SELECT pg_temp.expect_ok('school can point to its own academic year', $$UPDATE schools SET current_academic_year_id=1 WHERE id=1$$);
SELECT pg_temp.expect_ok('school may have no current year (NULL)', $$UPDATE schools SET current_academic_year_id=NULL WHERE id=1$$);

-- academic year checks
SELECT pg_temp.expect_fail('end_year must be start_year+1', $$INSERT INTO academic_years (school_id,start_year,end_year,start_date,end_date,created_at) VALUES (1,2030,2032,'2030-06-01','2032-04-30',now())$$, '23514');
SELECT pg_temp.expect_fail('start_date must precede end_date', $$INSERT INTO academic_years (school_id,start_year,end_year,start_date,end_date,created_at) VALUES (1,2030,2031,'2031-04-30','2030-06-01',now())$$, '23514');
SELECT pg_temp.expect_fail('dates must match years', $$INSERT INTO academic_years (school_id,start_year,end_year,start_date,end_date,created_at) VALUES (1,2030,2031,'2029-06-01','2031-04-30',now())$$, '23514');
SELECT pg_temp.expect_fail('duplicate academic year rejected', $$INSERT INTO academic_years (school_id,start_year,end_year,start_date,end_date,created_at) VALUES (1,2026,2027,'2026-06-01','2027-04-30',now())$$, '23505');

-- enrollment: year must equal the section's year
SELECT pg_temp.expect_ok('enrollment with matching section/year accepted', $$INSERT INTO student_enrollments (student_profile_id,class_section_id,academic_year_id,roll_number,enrolled_at,status) VALUES (1,1,1,'1',now(),'ACTIVE')$$);
INSERT INTO student_profiles (user_id,school_id,admission_number) VALUES (4,1,'A5');
SELECT pg_temp.expect_fail('enrollment whose year differs from section year rejected', $$INSERT INTO student_enrollments (student_profile_id,class_section_id,academic_year_id,roll_number,enrolled_at,status) SELECT max(id),2,1,'9',now(),'ACTIVE' FROM student_profiles$$, '23503');
SELECT pg_temp.expect_ok('same student, section of the matching year accepted', $$INSERT INTO student_enrollments (student_profile_id,class_section_id,academic_year_id,roll_number,enrolled_at,status) SELECT max(id),2,3,'9',now(),'ACTIVE' FROM student_profiles$$);
SELECT pg_temp.expect_fail('second enrollment for same student+year rejected', $$INSERT INTO student_enrollments (student_profile_id,class_section_id,academic_year_id,roll_number,enrolled_at,status) VALUES (1,1,1,'2',now(),'ACTIVE')$$, '23505');
SELECT pg_temp.expect_fail('invalid enrollment status rejected', $$UPDATE student_enrollments SET status='GONE' WHERE id=1$$, '23514');

-- subject teacher assignments
SELECT pg_temp.expect_ok('first open assignment accepted', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,1,1,'2026-06-01',NULL)$$);
SELECT pg_temp.expect_fail('second open assignment (duplicate current) rejected', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (2,1,1,'2026-09-01',NULL)$$, '23P01');
SELECT pg_temp.expect_ok('close first assignment', $$UPDATE teacher_assignments SET end_date='2026-08-31' WHERE id=1$$);
SELECT pg_temp.expect_ok('reassignment starting the day after the old end accepted', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (2,1,1,'2026-09-01',NULL)$$);
SELECT pg_temp.expect_fail('overlap by one inclusive day rejected', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,1,1,'2026-08-01','2026-09-01')$$, '23P01');
SELECT pg_temp.expect_ok('historic period before existing ones accepted', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,1,1,'2026-05-01','2026-05-31')$$);
SELECT pg_temp.expect_ok('same dates for a different subject accepted', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,2,1,'2026-06-01',NULL)$$);
SELECT pg_temp.expect_ok('same subject in a different section accepted', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,1,2,'2027-06-01',NULL)$$);
SELECT pg_temp.expect_fail('end before start rejected', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,2,2,'2027-06-10','2027-06-09')$$, '23514');
SELECT pg_temp.expect_ok('single-day assignment (end = start) accepted', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date,end_date) VALUES (1,2,2,'2027-06-10','2027-06-10')$$);

-- class teacher assignments
SELECT pg_temp.expect_ok('first class teacher accepted', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date,end_date) VALUES (1,1,'2026-06-01',NULL)$$);
SELECT pg_temp.expect_fail('second current class teacher rejected', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date,end_date) VALUES (2,1,'2026-07-01',NULL)$$, '23P01');
SELECT pg_temp.expect_ok('close class teacher', $$UPDATE class_teacher_assignments SET end_date='2026-12-31' WHERE id=1$$);
SELECT pg_temp.expect_ok('new class teacher from next day accepted', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date,end_date) VALUES (2,1,'2027-01-01',NULL)$$);
SELECT pg_temp.expect_fail('class teacher overlap rejected', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date,end_date) VALUES (1,1,'2026-12-31','2026-12-31')$$, '23P01');
SELECT pg_temp.expect_ok('a teacher may be class teacher of several sections', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date,end_date) VALUES (2,2,'2027-06-01',NULL)$$);
SELECT pg_temp.expect_fail('class teacher end before start rejected', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date,end_date) VALUES (1,3,'2026-06-02','2026-06-01')$$, '23514');
ROLLBACK;
