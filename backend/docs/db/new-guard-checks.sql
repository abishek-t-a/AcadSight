-- Scratch database only (rolls back). Every line should print PASS.
\set ON_ERROR_STOP off
BEGIN;
CREATE FUNCTION pg_temp.check_stmt(label text, stmt text, want text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE st text := 'ok';
BEGIN
  BEGIN EXECUTE stmt; EXCEPTION WHEN OTHERS THEN GET STACKED DIAGNOSTICS st = RETURNED_SQLSTATE; END;
  RAISE NOTICE '% % (%)', CASE WHEN st = want THEN 'PASS' ELSE 'FAIL' END, label, st;
END $$;
INSERT INTO schools (created_at,address,name) VALUES (now(),'a','G1'),(now(),'b','G2');
INSERT INTO academic_years (school_id,start_year,end_year,start_date,end_date,created_at)
  SELECT id,2026,2027,'2026-06-01','2027-04-30',now() FROM schools WHERE name IN ('G1','G2') ORDER BY name;
INSERT INTO school_classes (school_id,name) SELECT id,'C' FROM schools WHERE name IN ('G1','G2') ORDER BY name;
INSERT INTO subjects (school_id,name) SELECT id,'M' FROM schools WHERE name IN ('G1','G2') ORDER BY name;
INSERT INTO users (school_id,full_name,email,password_hash,active,created_at,updated_at)
  SELECT id,'T',lower(name)||'t@x.com','h',true,now(),now() FROM schools WHERE name IN ('G1','G2') ORDER BY name;
INSERT INTO teacher_profiles (user_id,school_id) SELECT id,school_id FROM users WHERE email LIKE 'g%t@x.com';
CREATE TEMP VIEW v AS SELECT s.name, s.id school, y.id yr, c.id cls, sub.id subj, t.id teacher, u.id usr
  FROM schools s JOIN academic_years y ON y.school_id=s.id JOIN school_classes c ON c.school_id=s.id
  JOIN subjects sub ON sub.school_id=s.id JOIN teacher_profiles t ON t.school_id=s.id JOIN users u ON u.id=t.user_id
  WHERE s.name IN ('G1','G2');

SELECT pg_temp.check_stmt('section across schools', $$INSERT INTO class_sections (school_class_id,academic_year_id,name) SELECT a.cls,b.yr,'X' FROM v a, v b WHERE a.name='G1' AND b.name='G2'$$, '23514');
SELECT pg_temp.check_stmt('section same school', $$INSERT INTO class_sections (school_class_id,academic_year_id,name) SELECT cls,yr,'A' FROM v WHERE name='G1'$$, 'ok');
SELECT pg_temp.check_stmt('foreign teacher assignment', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date) SELECT b.teacher,a.subj,s.id,'2026-06-01' FROM v a, v b, class_sections s WHERE a.name='G1' AND b.name='G2' AND s.school_class_id=a.cls$$, '23514');
SELECT pg_temp.check_stmt('foreign subject assignment', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date) SELECT a.teacher,b.subj,s.id,'2026-06-01' FROM v a, v b, class_sections s WHERE a.name='G1' AND b.name='G2' AND s.school_class_id=a.cls$$, '23514');
SELECT pg_temp.check_stmt('foreign class teacher', $$INSERT INTO class_teacher_assignments (teacher_profile_id,class_section_id,start_date) SELECT b.teacher,s.id,'2026-06-01' FROM v a, v b, class_sections s WHERE a.name='G1' AND b.name='G2' AND s.school_class_id=a.cls$$, '23514');
SELECT pg_temp.check_stmt('own assignment', $$INSERT INTO teacher_assignments (teacher_profile_id,subject_id,class_section_id,start_date) SELECT a.teacher,a.subj,s.id,'2026-06-01' FROM v a, class_sections s WHERE a.name='G1' AND s.school_class_id=a.cls$$, 'ok');
INSERT INTO student_profiles (user_id,school_id,admission_number)
  SELECT id,school_id,'A1' FROM users WHERE email = 'g2t@x.com';
SELECT pg_temp.check_stmt('foreign student enrollment', $$INSERT INTO student_enrollments (student_profile_id,class_section_id,academic_year_id,roll_number,enrolled_at,status) SELECT p.id,s.id,s.academic_year_id,'1',now(),'ACTIVE' FROM student_profiles p, class_sections s, v WHERE v.name='G1' AND s.school_class_id=v.cls AND p.admission_number='A1'$$, '23514');
SELECT pg_temp.check_stmt('teacher role', $$INSERT INTO user_roles (user_id,role_id) SELECT v.usr,r.id FROM v, roles r WHERE v.name='G1' AND r.name='TEACHER'$$, 'ok');
SELECT pg_temp.check_stmt('admin plus teacher', $$INSERT INTO user_roles (user_id,role_id) SELECT v.usr,r.id FROM v, roles r WHERE v.name='G1' AND r.name='ADMIN'$$, 'ok');
SELECT pg_temp.check_stmt('student plus teacher', $$INSERT INTO user_roles (user_id,role_id) SELECT v.usr,r.id FROM v, roles r WHERE v.name='G1' AND r.name='STUDENT'$$, '23514');
ROLLBACK;
