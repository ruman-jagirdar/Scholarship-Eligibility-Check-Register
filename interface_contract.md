# Interface Contract Between Engines

Engine 1: Data and Integrity (MySQL). Engine 2: Logic and Rules (Java). Engine 3: Interface and Access (web pages, AuthFilter).

## Engine 3 to Engine 2 (HTTP)

| Endpoint | Input | Success output | Error cases |
|---|---|---|---|
| POST /register | usn, fullName, course, semester, category, contact, username, password | Text: Registration successful! | 400 invalid or duplicate data |
| POST /login | username, password, role | Redirect to role page; session created | Redirect with ?error=missing or ?error=invalid |
| POST /academic-record (clerk) | usn, academicYear, marks, attendance, familyIncome, activeScholarshipId (optional) | {success:true, message} | 403 not clerk; 400 invalid value; 500 database error |
| POST /check-eligibility (clerk) | usn, schemeId | {success, resultId, status, reasons[{code,message}]} | 403; 400 missing input, scheme, record or rule; 500 |
| POST /student-check-eligibility | none (usn from session, scheme 1) | Same as above | 403 not student; 401 no usn; 400 missing scheme, record or rule; 500 |
| POST /student-register | none (usn from session, scheme 1) | {success, registered, status, message} | 401 not logged in as student; 400 no academic record; 200 with success:false if already registered; 500 |
| POST /clerk-decision | registrationId, decision (Approved or Rejected) | {success:true, message} | 403; 400 invalid input; 409 not found or already reviewed; 500 |

AuthFilter also redirects requests without a session on protected paths to the login page.

## Engine 2 internal: EligibilityEngine.checkEligibility

Input: marks, familyIncome, attendance, hasOtherActiveScholarship, applicationDate, deadline, minimumMarks, maximumIncome, minimumAttendance.
Output: EligibilityResult (isEligible, list of failed codes R1-R5). No database access.

## Engine 2 to Engine 1 (JDBC, PreparedStatement)

| Operation | Reads | Writes | On failure |
|---|---|---|---|
| Registration of account | - | student, app_user | Rollback both |
| Eligibility check | scheme, academic_record, rule_value, rule_reason | eligibility_result, result_reason | Rollback |
| Scholarship registration | registration, scheme, academic_record, rule_value | eligibility_result, result_reason, registration, audit_log | Rollback |
| Clerk decision | app_user (if needed) | registration, audit_log | Rollback |
