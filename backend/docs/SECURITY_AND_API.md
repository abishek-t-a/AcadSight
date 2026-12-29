# Authentication, authorization and API changes

## Sessions
- Server-side sessions (Spring Session JDBC). One-hour sliding inactivity timeout, no absolute
  lifetime, several devices allowed, logout ends only the current session.
- Cookie `SESSION`: HttpOnly, SameSite=Lax, Secure unless `SESSION_COOKIE_SECURE=false`
  (only for local plain-HTTP development if your browser refuses the cookie).
- Allowed frontend origins: `CORS_ALLOWED_ORIGINS` (default `http://localhost:5173`), no wildcard.
- SameSite=Lax means frontend and API must be on the same site (for example
  `app.example.com` and `api.example.com`).

## What the frontend must do
1. `GET /api/auth/csrf` returns `{headerName, token}`. Send that header on every POST, PUT and DELETE,
   including login. Fetch a new token after login and after a password change.
2. Send requests with credentials.
3. Heartbeat: call `GET /api/auth/me` every few minutes only while the tab is visible and the user
   is active. Do not poll from a hidden or abandoned tab, or the session never expires.
4. If `mustChangePassword` is true, show the password change screen; everything else returns 403.
5. 401 means sign in again.

## Passwords
New hashes are `{pbkdf2-v1}`: PBKDF2-HMAC-SHA256, 600,000 iterations, input NFC-normalised,
no truncation, 8–128 characters. Older BCrypt hashes still verify and are replaced at the next
successful login. A legacy BCrypt hash is not accepted for input longer than 72 bytes, because
BCrypt would ignore the rest.

## Breaking changes
| Change | Effect |
|---|---|
| Every endpoint except health, CSRF and login needs a session | 401 without one |
| `POST /api/schools` removed | 405; use the command line |
| `GET /api/schools` | returns only the caller's school (still a list) |
| Writes need the CSRF header | 403 without it |
| Teacher/student `password` on create | 8–128 characters, temporary |
| Roster for a subject teacher | ACTIVE students only; `admissionNumber`, `enrolledAt` are null |
| Student profile for a class teacher | `userId`, `createdAt` are null; history limited to own sections |
| Stale concurrent update | 409 |

## New endpoints (school paths are under `/api/schools/{schoolId}`)
| Endpoint | Body | Who |
|---|---|---|
| `GET /api/auth/csrf`, `POST /api/auth/login` | `{email,password}` | anyone |
| `GET /api/auth/me`, `POST /api/auth/logout` | | signed in |
| `POST /api/auth/password` | `{currentPassword,newPassword}` | signed in |
| `GET`, `POST /admins` | `{fullName,email,phone,password}` | admin |
| `PUT /admins/{userId}/status` | `{active}` | admin |
| `POST /admins/{userId}/password`, `/teachers/{teacherId}/password`, `/students/{studentId}/password` | `{temporaryPassword}` | admin |
| `PUT`, `DELETE /teachers/{teacherId}/admin-role` | | admin |
| `GET /enrollments/{id}/transfers` | | same as viewing the enrollment |
| `POST /promotions` | `{items:[{enrollmentId,classSectionId,rollNumber}]}` (max 200) | admin |

`PUT /enrollments/{id}/section` also accepts an optional `effectiveDate`.

## Access rules
Another school always answers 404, like a school that does not exist. The school comes from the
signed-in account, never from the request.

| Data | Admin | Teacher | Student |
|---|---|---|---|
| Own school record | read, update | read | read |
| Years, classes, sections, subjects | all | read | no |
| Teacher list | all | no (own profile only) | no |
| Assignments | all | own; a section's list if teaching it | no |
| Section roster | all | sections they teach | no |
| Student profile and enrollments | all | class teacher of that student | own |
| Student list, accounts, promotions, all writes | yes | no | no |

"Teaching" means an assignment in force today in the school's current academic year. A school with
no current academic year gives teachers no student access.

## Operator commands (there is no HTTP way to create a school)
Build with `.\mvnw.cmd clean package`, then in PowerShell:

```powershell
$env:DB_PASSWORD = "<database password>"
$env:ACADSIGHT_ADMIN_PASSWORD = "<temporary password, 8+ characters>"
java -jar target\backend-0.0.1-SNAPSHOT.jar --server.port=0 --acadsight.bootstrap=create-school `
  --school-name="ABC School" --school-address="Madurai" --admin-name="Head" --admin-email=head@abc.example
Remove-Item Env:ACADSIGHT_ADMIN_PASSWORD
```

- Each additional school is another `create-school` run.
- A school with no active admin (for example one created before this change):
  `--acadsight.bootstrap=add-admin --school-id=1 --admin-name=... --admin-email=...`
- Forgotten admin password: `--acadsight.bootstrap=reset-admin-password --admin-email=...`

## Not included
Login rate limiting or lockout, password reset by email, multi-factor authentication, automatic
purge policy for `account_audit`, and a read API for that audit table.
