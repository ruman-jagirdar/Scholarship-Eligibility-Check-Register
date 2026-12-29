# Root Cause Analysis: Major Defects

Source: logs/member1_work_log.md and fix_report.md

| # | Symptom | Investigation (how found or traced) | Root cause | Fix | Verification |
|---|---|---|---|---|---|
| 1 | Foreign keys did not work | Relationship problem traced to the table storage engine | Some tables used MyISAM, which does not enforce foreign keys | Converted to InnoDB and restored the keys | Keys restored (work log, Entry 1) |
| 2 | Invalid student USN accepted | Seen while adding integrity constraints | No foreign key from academic records to student | Added the foreign key | Work log, Entry 2 |
| 3 | Login error banner stayed hidden | Browser test failed; traced to login.css and login.js | CSS hid the banner and login.js did not add the error class | Added the class and display style in showMessage() | Browser re-test passed |
| 4 | Registration and eligibility check could use different rules | Compared the rule query with the other eligibility servlets | StudentRegistrationServlet did not filter by effective_from or require R1-R5 | Added the same filter and required-rule check | Compiled and deployed |
| 5 | Application status always showed REGISTERED | Found in code review of StudentApplicationsServlet | Status was hardcoded | Read application_status from the database | Compiled and deployed |
| 6 | SQL script did not match the live database | Compared columns with information_schema.COLUMNS | Script was not updated after database changes | Added the missing columns and keys | All 10 tables matched |
