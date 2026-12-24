# Notes for future modules (not implemented)

* **Marks** should reference `student_enrollments.id` and the exam, and record who entered them (user id) and when.
  "Absent" and "not entered" must be distinct from `0` (nullable score plus an explicit status).
* **Authorization** can use assignment date ranges: a teacher may act on a section/subject if an assignment is active
  on the relevant date (`isActiveOn(date)`). Class-teacher assignment does not imply marks-edit rights.
* **Section transfer is in place.** `PUT /enrollments/{id}/section` overwrites `class_section_id` and `roll_number` on
  the same row and keeps no history of the previous section. Therefore historical section analytics must NOT be
  computed from an enrollment's current section, and attendance must store the section (and date/session) it was
  taken for, rather than looking it up through the enrollment later. If "which section was the student in on date X"
  becomes a requirement, add an enrollment-section history table (enrollment id, section id, valid range) before
  transfers are used in production.
* **Assignments** keep full history; the current row is the one whose range contains today. Assignment dates are not
  validated against the academic year (decision D-5).
