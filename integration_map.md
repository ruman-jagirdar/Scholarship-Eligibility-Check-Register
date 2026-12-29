# Integration Map v2: Scholarship Eligibility Check Register

J = scholarship-web/src/main/java, W = scholarship-web/src/main/webapp

```mermaid
flowchart LR
  U[Student / Clerk / Admin] --> E3[Engine 3: Web pages and AuthFilter]
  E3 --> E2[Engine 2: Servlets and EligibilityEngine]
  E2 --> E1[(Engine 1: MySQL)]
  E4[Engine 4: Testing] -.-> E3
  E4 -.-> E2
  E4 -.-> E1
```

| Engine / Subject | Where it appears (real files) | Diagram elements | Gap against v1 plan |
|---|---|---|---|
| 1. DBMS | database_queries.sql, db_documentation.md, J/DBConnection.java | ER diagram (report/diagrams/fig_4_6_er_diagram.png) | No CHECK constraints |
| 2. Data Structures and Programming | J/EligibilityEngine.java (ArrayList of failed rules), J/EligibilityCheckServlet.java (HashMap of latest rule limits) | Methodology flowchart (fig_5_1_methodology.png) | Hand-built structure from v1 dropped; uses Java ArrayList and HashMap |
| 3. Web Technologies | W/login.html, W/dashboard.html, W/clerk.html, W/admin.html, W/script.js, J/AuthFilter.java, J/StudentRegistrationServlet.java (server re-check) | Architecture and use case (fig_4_1, fig_3_1) | - |
| 4. Software Engineering and SDLC | report/Report.docx (test table), fix_report.md, logs/, Git history; test sheet on engine-4-testing branch | State diagram (fig_4_7_state_diagram.png) | Root cause notes are brief |
| Object-Oriented Programming (all engines) | EligibilityEngine, EligibilityResult (encapsulation), servlets (inheritance), AuthFilter (interface) | Class diagram (fig_4_4_class_diagram.png) | No separate Student, AcademicRecord, RuleSet, Registration or AuditLogger classes |
