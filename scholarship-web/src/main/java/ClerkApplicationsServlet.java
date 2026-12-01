
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/clerk-applications")
public class ClerkApplicationsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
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

        String sql =
            "SELECT " +
            "r.registration_id, " +
            "r.usn, " +
            "s.name, " +
            "r.scheme_id, " +
            "sc.name AS scholarship, " +
            "r.academic_year, " +
            "a.marks_pct, " +
            "a.attendance_pct, " +
            "a.family_income, " +
            "er.status AS eligibility, " +
            "r.application_status " +
            "FROM registration r " +
            "JOIN student s ON s.usn = r.usn " +
            "JOIN scheme sc ON sc.scheme_id = r.scheme_id " +
            "LEFT JOIN academic_record a " +
            "ON a.usn = r.usn " +
            "AND a.academic_year = r.academic_year " +
            "LEFT JOIN eligibility_result er " +
            "ON er.result_id = r.result_id " +
            "ORDER BY r.registered_on DESC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            StringBuilder json = new StringBuilder();

            json.append(
                "{\"success\":true,\"applications\":["
            );

            boolean first = true;

            while (rs.next()) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                int registrationId =
                    rs.getInt("registration_id");

                String status =
                    rs.getString("application_status");

                if (status == null) {
                    status = "PENDING";
                }

                // Convert database status to display format
                if ("PENDING".equalsIgnoreCase(status)) {
                    status = "Pending";
                } else if ("APPROVED".equalsIgnoreCase(status)) {
                    status = "Approved";
                } else if ("REJECTED".equalsIgnoreCase(status)) {
                    status = "Rejected";
                }

                String eligibility =
                    rs.getString("eligibility");

                if (eligibility == null) {
                    eligibility = "Not Checked";
                }

                json.append("{");

                json.append("\"id\":")
                    .append(registrationId)
                    .append(",");

                json.append("\"registrationId\":")
                    .append(registrationId)
                    .append(",");

                json.append("\"usn\":\"")
                    .append(escape(rs.getString("usn")))
                    .append("\",");

                json.append("\"name\":\"")
                    .append(escape(rs.getString("name")))
                    .append("\",");

                json.append("\"schemeId\":")
                    .append(rs.getInt("scheme_id"))
                    .append(",");

                json.append("\"scholarship\":\"")
                    .append(escape(rs.getString("scholarship")))
                    .append("\",");

                json.append("\"academicYear\":")
                    .append(jsonValue(rs.getString("academic_year")))
                    .append(",");

                json.append("\"marks\":")
                    .append(jsonValue(rs.getString("marks_pct")))
                    .append(",");

                json.append("\"attendance\":")
                    .append(jsonValue(rs.getString("attendance_pct")))
                    .append(",");

                json.append("\"familyIncome\":")
                    .append(jsonValue(rs.getString("family_income")))
                    .append(",");

                json.append("\"eligibility\":\"")
                    .append(escape(eligibility))
                    .append("\",");

                json.append("\"status\":\"")
                    .append(escape(status))
                    .append("\"");

                json.append("}");
            }

            json.append("]}");

            response.getWriter().write(json.toString());

        } catch (SQLException e) {

            e.printStackTrace();

            response.setStatus(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                "{\"success\":false,\"message\":\"Unable to fetch applications.\"}"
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

    private String jsonValue(String value) {

        if (value == null) {
            return "null";
        }

        return "\"" + escape(value) + "\"";
    }
}
