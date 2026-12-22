
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/student-register")
public class StudentRegistrationServlet extends HttpServlet {

    private static final int SCHEME_ID = 1;

    @Override
    protected void doPost(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null
                || !"STUDENT".equals(session.getAttribute("role"))) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Please log in as a student.\"}");
            return;
        }

        // Get logged-in student's USN and database user ID.
        String usn = (String) session.getAttribute("usn");
        Integer userId = (Integer) session.getAttribute("userId");

        if (usn == null || usn.trim().isEmpty()
                || userId == null) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Student session is invalid.\"}");
            return;
        }

        Connection con = null;

        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);

            // 1. Check duplicate registration.
            String duplicateSql =
                    "SELECT registration_id "
                    + "FROM registration "
                    + "WHERE usn = ? AND scheme_id = ?";

            try (PreparedStatement ps =
                         con.prepareStatement(duplicateSql)) {

                ps.setString(1, usn);
                ps.setInt(2, SCHEME_ID);

                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        con.rollback();

                        writeJson(response,
                                "{\"success\":false,"
                                + "\"message\":\"You have already registered "
                                + "for this scholarship.\"}");
                        return;
                    }
                }
            }

            // 2. Get scholarship academic year and deadline.
            String academicYear;
            LocalDate deadline;

            String schemeSql =
                    "SELECT academic_year, deadline "
                    + "FROM scheme WHERE scheme_id = ?";

            try (PreparedStatement ps =
                         con.prepareStatement(schemeSql)) {

                ps.setInt(1, SCHEME_ID);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException(
                                "Scholarship scheme was not found.");
                    }

                    academicYear = rs.getString("academic_year");
                    deadline = rs.getDate("deadline").toLocalDate();
                }
            }

            // 3. Get student's academic record.
            double marks;
            double attendance;
            double familyIncome;
            boolean hasOtherScholarship;

            String recordSql =
                    "SELECT marks_pct, attendance_pct, family_income, "
                    + "active_scholarship_id "
                    + "FROM academic_record "
                    + "WHERE usn = ? AND academic_year = ?";

            try (PreparedStatement ps =
                         con.prepareStatement(recordSql)) {

                ps.setString(1, usn);
                ps.setString(2, academicYear);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        con.rollback();

                        response.setStatus(
                                HttpServletResponse.SC_BAD_REQUEST);

                        writeJson(response,
                                "{\"success\":false,"
                                + "\"message\":\"Your academic record "
                                + "is not available for this scholarship. "
                                + "Please contact the clerk.\"}");
                        return;
                    }

                    marks = rs.getDouble("marks_pct");
                    attendance = rs.getDouble("attendance_pct");
                    familyIncome = rs.getDouble("family_income");

                    hasOtherScholarship =
                            rs.getObject("active_scholarship_id") != null;
                }
            }

            // 4. Load scholarship rule values.
            Map<String, Double> ruleValues = new HashMap<>();

            String rulesSql =
                    "SELECT rule_code, limit_value "
                    + "FROM rule_value "
                    + "WHERE scheme_id = ? "
                    + "AND (effective_from IS NULL "
                    + "OR effective_from <= CURRENT_DATE()) "
                    + "ORDER BY effective_from DESC, rule_id DESC";

            try (PreparedStatement ps =
                         con.prepareStatement(rulesSql)) {

                ps.setInt(1, SCHEME_ID);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String code = rs.getString("rule_code");

                        if (!ruleValues.containsKey(code)) {
                            ruleValues.put(
                                    code,
                                    rs.getDouble("limit_value"));
                        }
                    }
                }
            }

            String[] requiredRules = {"R1", "R2", "R3", "R4", "R5"};
            for (String code : requiredRules) {
                if (!ruleValues.containsKey(code)) {
                    throw new SQLException(
                            "Required scholarship rule value missing: " + code);
                }
            }

            // 5. Recheck eligibility on the server.
            EligibilityResult eligibility =
                    EligibilityEngine.checkEligibility(
                            marks,
                            familyIncome,
                            attendance,
                            hasOtherScholarship,
                            LocalDate.now(),
                            deadline,
                            ruleValues.get("R1"),
                            ruleValues.get("R2"),
                            ruleValues.get("R3")
                    );

            List<String> failedRules =
                    eligibility.getReasons();

            String status = eligibility.isEligible()
                    ? "ELIGIBLE"
                    : "NOT_ELIGIBLE";

            // 6. Save eligibility result.
            int resultId;

            String resultSql =
                    "INSERT INTO eligibility_result "
                    + "(usn, scheme_id, status) "
                    + "VALUES (?, ?, ?)";

            try (PreparedStatement ps =
                         con.prepareStatement(
                                 resultSql,
                                 PreparedStatement.RETURN_GENERATED_KEYS)) {

                ps.setString(1, usn);
                ps.setInt(2, SCHEME_ID);
                ps.setString(3, status);

                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException(
                                "Could not save eligibility result.");
                    }

                    resultId = keys.getInt(1);
                }
            }

            // 7. Save failed rule codes.
            String reasonSql =
                    "INSERT INTO result_reason "
                    + "(result_id, rule_code) VALUES (?, ?)";

            try (PreparedStatement ps =
                         con.prepareStatement(reasonSql)) {

                for (String ruleCode : failedRules) {
                    ps.setInt(1, resultId);
                    ps.setString(2, ruleCode);
                    ps.addBatch();
                }

                if (!failedRules.isEmpty()) {
                    ps.executeBatch();
                }
            }

            // 8. If not eligible, do not register.
            if (!eligibility.isEligible()) {
                con.commit();

                writeJson(response,
                        "{\"success\":true,"
                        + "\"registered\":false,"
                        + "\"status\":\"NOT_ELIGIBLE\","
                        + "\"message\":\"You are not eligible "
                        + "for this scholarship. "
                        + "No registration was created.\"}");
                return;
            }

            // 9. Insert scholarship registration.
            String registrationSql =
                    "INSERT INTO registration "
                    + "(usn, scheme_id, academic_year, result_id) "
                    + "VALUES (?, ?, ?, ?)";

            try (PreparedStatement ps =
                         con.prepareStatement(registrationSql)) {

                ps.setString(1, usn);
                ps.setInt(2, SCHEME_ID);
                ps.setString(3, academicYear);
                ps.setInt(4, resultId);

                ps.executeUpdate();
            }

            // 10. Record the registration in audit_log.
            String auditSql =
                    "INSERT INTO audit_log "
                    + "(user_id, action, details) "
                    + "VALUES (?, ?, ?)";

            try (PreparedStatement ps =
                         con.prepareStatement(auditSql)) {

                ps.setInt(1, userId);
                ps.setString(2, "REGISTRATION_CREATED");
                ps.setString(3,
                        "Student " + usn
                        + " registered for scholarship scheme "
                        + SCHEME_ID);

                ps.executeUpdate();
            }

            // Save registration and audit log together.
            con.commit();

            writeJson(response,
                    "{\"success\":true,"
                    + "\"registered\":true,"
                    + "\"status\":\"ELIGIBLE\","
                    + "\"resultId\":" + resultId + ","
                    + "\"message\":\"Registration completed "
                    + "successfully.\"}");

        } catch (Exception e) {

            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    rollbackError.printStackTrace();
                }
            }

            e.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Registration failed. "
                    + "Please try again or contact the clerk.\"}");

        } finally {
            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    private void writeJson(HttpServletResponse response,
                           String json) throws IOException {
        response.getWriter().write(json);
    }
}
