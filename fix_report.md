# ScholarshipRegister Fix Report

Date: 2026-12-23  
Backups:
- Folder: `C:\Users\jagir\mini project\ScholarshipRegister_backup_20261222`
- Database: `C:\Users\jagir\mini project\scholarship_register_backup_20261223.sql`

## Known Issues Verification

| Issue | Status | Notes |
| --- | --- | --- |
| `database_queries.sql` missing `app_user.usn` & `registration.application_status` | Fixed | Confirmed against live `scholarship_register` DB. Added `app_user.usn` (`UNIQUE KEY`, FK `fk_app_user_student`) and `registration.application_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'`. `schema_fix.sql` was not found under `C:\Users\jagir`. |
| `src/RuleTest.java` JDBC URL | No change needed | Line 8 already uses `jdbc:mysql://localhost:3306/scholarship_register`. Compiled and passed against live DB. |
| Sample scheme deadline `2026-12-31` | Updated | Changed to `2027-03-31` in both `database_queries.sql` and live `scheme` table (`scheme_id = 1`) after confirmation. |
| No Clerk/Admin accounts seeded | Documented | Added Section 11 in `database_queries.sql` showing how to insert `CLERK`/`ADMIN` accounts with a BCrypt hash. Live DB already has `clerk_test` (`CLERK`) and `admin_test` (`ADMIN`). |

## Bugs Fixed

| Bug | File | Fix | Test Result |
| --- | --- | --- | --- |
| Stray markdown fences ```` ```html ```` and ```` ``` ```` wrapping HTML | `scholarship-web/src/main/webapp/clerk.html` | Removed lines 1 and 300 | PASS (WAR built & deployed) |
| Login error banner stayed hidden (`display: none` in `login.css`) | `scholarship-web/src/main/webapp/login.js` | Added `messageBox.classList.add("error")` and `display = "block"` in `showMessage()` | PASS (browser verified on `?error=invalid` and `?error=login`, 0 console errors) |
| Malformed error JSON (`:"..."` missing `"message"` key) | `scholarship-web/src/main/java/AdminAuditLogsServlet.java` | Changed to `{"success":false,"message":"Unable to fetch audit logs."}` | PASS (compiled & deployed) |
| Hardcoded `"REGISTERED"` status instead of DB value | `scholarship-web/src/main/java/StudentApplicationsServlet.java` | Selected and returned `r.application_status` (default `PENDING`) | PASS (compiled & deployed) |
| Rule query/check mismatch between eligibility check and registration | `scholarship-web/src/main/java/StudentRegistrationServlet.java` | Added `AND (effective_from IS NULL OR effective_from <= CURRENT_DATE())` and required `R1`–`R5` to match `EligibilityCheckServlet` & `StudentEligibilityServlet` | PASS (compiled & deployed) |
| Missing server-side input validation before `BCrypt.hashpw` / `parseInt` | `scholarship-web/src/main/java/RegisterServlet.java` | Validated required fields, 10-digit contact, username 4–30 chars, password ≥ 8, semester 1–8 | PASS (`curl` invalid POST → HTTP `400`) |
| `NaN`/`Infinity` bypassed range checks; unescaped JSON error message | `scholarship-web/src/main/java/AcademicRecordServlet.java` | Added `Double.isFinite` checks and `escape()` helper | PASS (compiled & deployed) |
| `BCrypt.checkpw` unguarded against null/malformed hash | `scholarship-web/src/main/java/LoginServlet.java` | Guarded with `$2` prefix check and `IllegalArgumentException` catch | PASS (wrong login → `302 login.html?error=invalid`) |
| `escapeJson` didn't handle `null` or `\n`, `\r`, `\t` | `scholarship-web/src/main/java/AdminSchemesServlet.java`, `AdminUsersServlet.java` | Handled `null` and control characters | PASS (compiled & deployed) |
| Schema drift vs live DB | `database_queries.sql` | Added `app_user.usn`, `UNIQUE KEY usn`, `fk_app_user_student`, `registration.application_status`, deadline `2027-03-31`, and Section 11 account setup docs | PASS (all 10 tables matched `information_schema.COLUMNS`) |

## Test Results (Executed)

- **Maven Build**: `mvn clean package -o` → **BUILD SUCCESS** (`scholarship-register.war`).
- **Tomcat 10.1.61 Deploy**: Deployed to `webapps\scholarship-register.war` on **port 8081** (note: Jenkins occupies port `8080`).
- **Live DB Tests**:
  - `RuleTest.java` → **PASS** (`R1=60.00, R2=250000.00, R3=75.00, R4=0.00, R5=0.00`).
  - `DBConnectionTest.java` → **PASS** (11 student rows retrieved).
- **Eligibility Rule Boundary Tests** (`EligibilityEngine.checkEligibility`): **10/10 PASS**
  - `ALL_PASS_BOUNDARY` (60, 250000, 75, false, on deadline) → ELIGIBLE
  - `R1_59_99` → NOT_ELIGIBLE `[R1]` | `R1_60_00` → ELIGIBLE
  - `R2_250000_01` → NOT_ELIGIBLE `[R2]` | `R2_250000_00` → ELIGIBLE
  - `R3_74_99` → NOT_ELIGIBLE `[R3]` | `R3_75_00` → ELIGIBLE
  - `R4_TRUE` → NOT_ELIGIBLE `[R4]`
  - `R5_AFTER` (`deadline+1`) → NOT_ELIGIBLE `[R5]` | `R5_ON_DAY` → ELIGIBLE
- **HTTP Smoke Tests (`http://localhost:8081/scholarship-register/`)**:
  - `index.html`, `login.html`, `register.html` → `200`
  - Unauthenticated `dashboard.html`, `clerk.html`, `admin.html`, `admin/users` → `302` → `login.html?error=login`
  - Wrong login → `302` → `login.html?error=invalid`
  - Missing login → `302` → `login.html?error=missing`
  - Invalid registration POST → `400`
  - `/logout` → `302` → `login.html`
- **Browser UI Tests (`http://localhost:8081/scholarship-register/`)**:
  - `index.html` load & criteria card → **PASS**
  - `login.html?error=invalid` error banner visible → **PASS** (fixed `login.js` after first run failed!)
  - `login.html?error=login` error banner visible → **PASS**
  - Logged-out redirects on `dashboard.html`, `clerk.html`, `admin.html` → **PASS**
  - `register.html` mismatched password validation → **PASS**
  - Console JS errors → **None**
- **Authenticated Clerk Browser Flow (`clerk_test`)**: **PASS**
  - Login → `clerk.html` (no stray ```` ```html ```` fences); stats (`4` total, `0` pending, `4` approved, `0` rejected) & `/clerk-applications` (`200`) loaded.
  - `Review` button populated details (`ID 5`, `sonu`, `01fe24bca002`, `ELIGIBLE`, `Approved`).
  - Cross-role block on `admin.html` & `dashboard.html` → `HTTP 403`.
  - Logout → `login.html`; revisiting `clerk.html` → `login.html?error=login`.
- **Authenticated Admin Browser Flow (`admin_test`)**: **PASS**
  - Login → `admin.html`; stats (`10` users, `1` scheme, `4` registrations, `4` eligible) loaded.
  - `/admin/users` (`10` rows), `/admin/schemes` (`Merit Scholarship`, deadline `2027-03-31`), `/admin/reports`, `/admin/audit-logs` (`12` rows) all `200 OK`.
  - Cross-role block on `dashboard.html` → `HTTP 403`.
  - Logout → `login.html`; revisiting `admin.html` → `login.html?error=login` (visible message shown).
  - Console JS errors → **None**.
- **Authenticated Student End-to-End Flow (`teststudent1` / `TESTSTU01`)**: **PASS**
  - Registered via `register.html` → `POST /register` `200` (`"Registration successful!"`).
  - Clerk entered academic record (`2026-2027`, marks `75`, attendance `85`, income `180000`) → `POST /academic-record` `200`.
  - Login → `dashboard.html` (`"Welcome, teststudent1"`).
  - Profile loaded (`TESTSTU01`, `Test Student`, `BCA`, `5`, `General`, `9876543210`).
  - Check eligibility (`POST /student-check-eligibility`) → `ELIGIBLE`, showed `"Register for Scholarship"` button.
  - Register (`POST /student-register`) → `200` (`"Registration completed successfully."`, `resultId: 40`).
  - My Applications & Recent Application Status both showed `Application Status: PENDING` (fix verified!).
  - Notifications showed both `Eligibility checked` (`ELIGIBLE`) and `Registration successful` (waiting for clerk review).
  - Cross-role block on `clerk.html` & `admin.html` → `HTTP 403`.
  - Logout → `login.html`; revisiting `dashboard.html` → `login.html?error=login` (visible message shown).
  - Console JS errors → **None**.

## Not Tested / Notes

- **Destructive/mutating Clerk & Admin actions** (approve/reject existing apps, add/delete schemes) were skipped to preserve live data.
- **Test data added (as approved)**: Student `TESTSTU01` (`teststudent1`) and its academic record / eligibility results / pending registration remain in the live DB (nothing was deleted).
- **Note**: `AuthFilter.java` protects `/admin*`, `/clerk*`, `/dashboard*` by role and redirects unauthenticated requests; API servlets enforce role checks inside each servlet. `DBTestServlet` (`/dbtest`) requires login (any role). `EligibilityCheckServlet` allows `CLERK` only (not `ADMIN`).
