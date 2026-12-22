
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

@WebServlet("/student-applications")
public class StudentApplicationsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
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

        // Only retrieve applications belonging to the logged-in student.
        String usn = (String) session.getAttribute("usn");

        if (usn == null || usn.trim().isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Invalid student session.\"}");

            return;
        }

        StringBuilder json = new StringBuilder();

        json.append("{\"success\":true,\"applications\":[");

        String sql =
                "SELECT r.registration_id, "
                + "s.name AS scholarship_name, "
                + "r.academic_year, "
                + "r.registered_on, "
                + "r.application_status, "
                + "er.status AS eligibility_status "
                + "FROM registration r "
                + "JOIN scheme s ON r.scheme_id = s.scheme_id "
                + "JOIN eligibility_result er "
                + "ON r.result_id = er.result_id "
                + "WHERE r.usn = ? "
                + "ORDER BY r.registered_on DESC";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, usn);

            try (ResultSet rs = ps.executeQuery()) {

                boolean first = true;

                while (rs.next()) {

                    if (!first) {
                        json.append(",");
                    }

                    first = false;

                    int registrationId =
                            rs.getInt("registration_id");

                    String scholarshipName =
                            rs.getString("scholarship_name");

                    String academicYear =
                            rs.getString("academic_year");

                    String registeredOn =
                            rs.getTimestamp("registered_on")
                                    .toString();

                    String eligibilityStatus =
                            rs.getString("eligibility_status");

                    json.append("{");

                    json.append("\"registrationId\":")
                            .append(registrationId)
                            .append(",");

                    json.append("\"scholarshipName\":\"")
                            .append(escapeJson(scholarshipName))
                            .append("\",");

                    json.append("\"academicYear\":\"")
                            .append(escapeJson(academicYear))
                            .append("\",");

                    json.append("\"registeredOn\":\"")
                            .append(escapeJson(registeredOn))
                            .append("\",");

                    String applicationStatus =
                            rs.getString("application_status");

                    if (applicationStatus == null || applicationStatus.isBlank()) {
                        applicationStatus = "PENDING";
                    }

                    json.append("\"applicationStatus\":\"")
                            .append(escapeJson(applicationStatus))
                            .append("\",");
                    
                    json.append("\"eligibilityStatus\":\"")
                            .append(escapeJson(eligibilityStatus))
                            .append("\"");

                    json.append("}");
                }
            }

            json.append("]}");

            writeJson(response, json.toString());

        } catch (SQLException e) {

            e.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Unable to load your applications.\"}");
        }
    }

    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private void writeJson(HttpServletResponse response,
                           String json) throws IOException {
        response.getWriter().write(json);
    }
}
