
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/check-eligibility")
public class EligibilityCheckServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null ||
            !"CLERK".equals(session.getAttribute("role"))) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write(
                "{\"success\":false,\"message\":\"Clerk access required.\"}"
            );
            return;
        }

        String usn = request.getParameter("usn");
        String schemeText = request.getParameter("schemeId");

        try {
            if (usn == null || usn.trim().isEmpty() ||
                schemeText == null || schemeText.trim().isEmpty()) {

                throw new IllegalArgumentException(
                    "Student USN and scholarship scheme are required."
                );
            }

            int schemeId = Integer.parseInt(schemeText);

            if (schemeId <= 0) {
                throw new IllegalArgumentException("Invalid scheme ID.");
            }

            try (Connection con = DBConnection.getConnection()) {

                // 1. Fetch scheme academic year and deadline

                String schemeSql =
                    "SELECT academic_year, deadline " +
                    "FROM scheme WHERE scheme_id = ?";

                String academicYear;
                LocalDate deadline;

                try (PreparedStatement ps =
                         con.prepareStatement(schemeSql)) {

                    ps.setInt(1, schemeId);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {
                            throw new IllegalArgumentException(
                                "Scholarship scheme not found."
                            );
                        }

                        academicYear = rs.getString("academic_year");
                        deadline = rs.getDate("deadline").toLocalDate();
                    }
                }

                // 2. Fetch the student's academic record

                String recordSql =
                    "SELECT marks_pct, family_income, attendance_pct, " +
                    "active_scholarship_id " +
                    "FROM academic_record " +
                    "WHERE usn = ? AND academic_year = ?";

                double marks;
                double income;
                double attendance;
                boolean hasOtherScholarship;

                try (PreparedStatement ps =
                         con.prepareStatement(recordSql)) {

                    ps.setString(1, usn.trim());
                    ps.setString(2, academicYear);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (!rs.next()) {
                            throw new IllegalArgumentException(
                                "Academic record not found for this student and academic year."
                            );
                        }

                        marks = rs.getDouble("marks_pct");
                        income = rs.getDouble("family_income");
                        attendance = rs.getDouble("attendance_pct");

                        hasOtherScholarship =
                            rs.getObject("active_scholarship_id") != null;
                    }
                }

                // 3. Fetch effective rule thresholds from MySQL

                Map<String, Double> rules = new HashMap<>();

                String ruleSql =
                    "SELECT rule_code, limit_value " +
                    "FROM rule_value " +
                    "WHERE scheme_id = ? " +
                    "AND (effective_from IS NULL " +
                    "OR effective_from <= CURRENT_DATE()) " +
                    "ORDER BY effective_from DESC, rule_id DESC";

                try (PreparedStatement ps =
                         con.prepareStatement(ruleSql)) {

                    ps.setInt(1, schemeId);

                    try (ResultSet rs = ps.executeQuery()) {

                        while (rs.next()) {
                            String code = rs.getString("rule_code");

                            if (!rules.containsKey(code)) {
                                rules.put(
                                    code,
                                    rs.getDouble("limit_value")
                                );
                            }
                        }
                    }
                }

                String[] requiredRules = {
                    "R1", "R2", "R3", "R4", "R5"
                };

                for (String code : requiredRules) {
                    if (!rules.containsKey(code)) {
                        throw new IllegalArgumentException(
                            "Missing or inactive threshold for " + code + "."
                        );
                    }
                }

                // 4. Run the existing eligibility engine

                LocalDate applicationDate = LocalDate.now();

                EligibilityResult result =
                    EligibilityEngine.checkEligibility(
                        marks,
                        income,
                        attendance,
                        hasOtherScholarship,
                        applicationDate,
                        deadline,
                        rules.get("R1"),
                        rules.get("R2"),
                        rules.get("R3")
                    );

                // 5. Save result and reasons in one transaction

                con.setAutoCommit(false);

                try {
                    String status = result.isEligible()
                        ? "ELIGIBLE"
                        : "NOT_ELIGIBLE";

                    String insertResult =
                        "INSERT INTO eligibility_result " +
                        "(usn, scheme_id, status) VALUES (?, ?, ?)";

                    int resultId;

                    try (PreparedStatement ps = con.prepareStatement(
                            insertResult,
                            Statement.RETURN_GENERATED_KEYS)) {

                        ps.setString(1, usn.trim());
                        ps.setInt(2, schemeId);
                        ps.setString(3, status);

                        ps.executeUpdate();

                        try (ResultSet keys = ps.getGeneratedKeys()) {

                            if (!keys.next()) {
                                throw new SQLException(
                                    "Could not obtain eligibility result ID."
                                );
                            }

                            resultId = keys.getInt(1);
                        }
                    }

                    // Save every failed rule

                    List<String> reasons = result.getReasons();

                    String insertReason =
                        "INSERT INTO result_reason " +
                        "(result_id, rule_code) VALUES (?, ?)";

                    try (PreparedStatement ps =
                             con.prepareStatement(insertReason)) {

                        for (String code : reasons) {
                            ps.setInt(1, resultId);
                            ps.setString(2, code);
                            ps.addBatch();
                        }

                        if (!reasons.isEmpty()) {
                            ps.executeBatch();
                        }
                    }

                    con.commit();

                    // 6. Return result and readable reasons

                    StringBuilder json = new StringBuilder();

                    json.append("{\"success\":true,");
                    json.append("\"resultId\":").append(resultId).append(",");
                    json.append("\"status\":\"").append(status).append("\",");
                    json.append("\"reasons\":[");

                    boolean first = true;

                    for (String code : reasons) {

                        if (!first) {
                            json.append(",");
                        }

                        first = false;

                        String message = code;

                        String messageSql =
                            "SELECT message FROM rule_reason " +
                            "WHERE rule_code = ?";

                        try (PreparedStatement ps =
                                 con.prepareStatement(messageSql)) {

                            ps.setString(1, code);

                            try (ResultSet rs = ps.executeQuery()) {
                                if (rs.next()) {
                                    message = rs.getString("message");
                                }
                            }
                        }

                        json.append("{\"code\":\"")
                            .append(code)
                            .append("\",\"message\":\"")
                            .append(escape(message))
                            .append("\"}");
                    }

                    json.append("]}");

                    response.getWriter().write(json.toString());

                } catch (Exception e) {
                    con.rollback();
                    throw e;
                }
            }

        } catch (IllegalArgumentException e) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                "{\"success\":false,\"message\":\"" +
                escape(e.getMessage()) + "\"}"
            );

        } catch (Exception e) {

            e.printStackTrace();

            response.setStatus(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                "{\"success\":false,\"message\":\"Eligibility check failed. Check the server error log.\"}"
            );
        }
    }

    private String escape(String value) {

        if (value == null) {
            return "";
        }

        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }
}

