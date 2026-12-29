# Rule Enforcement: Scholarship Eligibility Check Register

## Eligibility rules

| Rule | Fails when | Form | Logic layer | Database |
|---|---|---|---|---|
| R1 Marks | marks < limit (60) | Range 0-100 only (clerk.html); R1 not checked | AcademicRecordServlet checks range; EligibilityEngine applies R1 | Limit in rule_value; no CHECK on marks |
| R2 Income | income > limit (250000) | Minimum 0 only; R2 not checked | AcademicRecordServlet checks >= 0; EligibilityEngine applies R2 | Limit in rule_value; no CHECK on income |
| R3 Attendance | attendance < limit (75) | Range 0-100 only; R3 not checked | AcademicRecordServlet checks range; EligibilityEngine applies R3 | Limit in rule_value; no CHECK on attendance |
| R4 Active scholarship | active_scholarship_id is not null | Optional ID, minimum 1 | EligibilityEngine applies R4 | Foreign key on active_scholarship_id |
| R5 Deadline | application date is after scheme deadline | Not checked | EligibilityEngine applies R5 | scheme.deadline stores the date |

R4 and R5 have rows in rule_value, but their limit_value is not used.

## Data integrity rules

| Rule | Form | Logic layer | Database |
|---|---|---|---|
| One registration per student, scheme and year | - | StudentRegistrationServlet checks usn and scheme | UNIQUE (usn, scheme_id, academic_year) |
| One academic record per student and year | - | Database error returned as a message | UNIQUE (usn, academic_year) |
| Unique username | required | RegisterServlet checks length 4-30 | UNIQUE (username) |
| Password at least 8 characters | minlength=8, confirm match | RegisterServlet checks length, stores BCrypt hash | Stores hash only |
| Contact has 10 digits | required | RegisterServlet checks the pattern | No constraint |
| Only PENDING applications can be decided | - | ClerkDecisionServlet updates only PENDING rows | No constraint |
