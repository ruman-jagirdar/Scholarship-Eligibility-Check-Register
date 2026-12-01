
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

@WebServlet("/student-notifications")
public class StudentNotificationsServlet extends HttpServlet {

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

        String usn = (String) session.getAttribute("usn");

        if (usn == null || usn.trim().isEmpty()) {

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Invalid student session.\"}");

            return;
        }

        StringBuilder json = new StringBuilder();

        json.append("{\"success\":true,\"notifications\":[");

        boolean first = true;

        try (Connection con = DBConnection.getConnection()) {

            // =========================================
            // 1. Latest Eligibility Notification
            // =========================================

            String eligibilitySql =
                    "SELECT er.status, er.checked_on, s.name "
                    + "FROM eligibility_result er "
                    + "JOIN scheme s ON er.scheme_id = s.scheme_id "
                    + "WHERE er.usn = ? "
                    + "ORDER BY er.checked_on DESC, er.result_id DESC "
                    + "LIMIT 1";

            try (PreparedStatement ps =
                         con.prepareStatement(eligibilitySql)) {

                ps.setString(1, usn);

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        String status = rs.getString("status");
                        String schemeName = rs.getString("name");

                        String checkedOn =
                                rs.getTimestamp("checked_on").toString();

                        if (!first) {
                            json.append(",");
                        }

                        first = false;

                        json.append("{");

                        json.append("\"type\":\"ELIGIBILITY\",");
                        json.append("\"title\":\"Eligibility checked\",");
                        json.append("\"message\":\"Your eligibility result for ")
                                .append(escapeJson(schemeName))
                                .append(" is ")
                                .append(escapeJson(status))
                                .append(".\",");
                        json.append("\"date\":\"")
                                .append(escapeJson(checkedOn))
                                .append("\"");

                        json.append("}");
                    }
                }
            }

            // =========================================
            // 2. Latest Registration / Application Status
            // =========================================

            String registrationSql =
                    "SELECT r.registration_id, "
                    + "r.registered_on, "
                    + "r.application_status, "
                    + "s.name "
                    + "FROM registration r "
                    + "JOIN scheme s ON r.scheme_id = s.scheme_id "
                    + "WHERE r.usn = ? "
                    + "ORDER BY r.registered_on DESC, "
                    + "r.registration_id DESC "
                    + "LIMIT 1";

            try (PreparedStatement ps =
                         con.prepareStatement(registrationSql)) {

                ps.setString(1, usn);

                try (ResultSet rs = ps.executeQuery()) {

                    if (rs.next()) {

                        String schemeName = rs.getString("name");

                        String applicationStatus =
                                rs.getString("application_status");

                        String registeredOn =
                                rs.getTimestamp("registered_on").toString();

                        if (applicationStatus == null) {
                            applicationStatus = "PENDING";
                        }

                        applicationStatus =
                                applicationStatus.trim().toUpperCase();

                        String title;
                        String message;

                        // Pending application
                        if ("PENDING".equals(applicationStatus)) {

                            title = "Registration successful";

                            message =
                                    "Your registration for "
                                    + schemeName
                                    + " was successful. "
                                    + "Your application is waiting "
                                    + "for clerk review.";

                        }

                        // Approved application
                        else if ("APPROVED".equals(applicationStatus)) {

                            title = "Application approved";

                            message =
                                    "Congratulations! Your scholarship "
                                    + "application for "
                                    + schemeName
                                    + " has been approved.";

                        }

                        // Rejected application
                        else if ("REJECTED".equals(applicationStatus)) {

                            title = "Application rejected";

                            message =
                                    "Your scholarship application for "
                                    + schemeName
                                    + " has been rejected. "
                                    + "Please contact the scholarship "
                                    + "office for further information.";

                        }

                        // Unknown status
                        else {

                            title = "Registration successful";

                            message =
                                    "Your registration for "
                                    + schemeName
                                    + " was successful. "
                                    + "Application status: "
                                    + applicationStatus
                                    + ".";
                        }

                        if (!first) {
                            json.append(",");
                        }

                        first = false;

                        json.append("{");

                        json.append("\"type\":\"APPLICATION_STATUS\",");
                        json.append("\"title\":\"")
                                .append(escapeJson(title))
                                .append("\",");
                        json.append("\"message\":\"")
                                .append(escapeJson(message))
                                .append("\",");
                        json.append("\"date\":\"")
                                .append(escapeJson(registeredOn))
                                .append("\"");

                        json.append("}");
                    }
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
                    + "\"message\":\"Unable to load notifications.\"}");
        }
    }

    // Escape special characters for valid JSON.
    private String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder escaped = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            switch (c) {

                case '\\':
                    escaped.append("\\\\");
                    break;

                case '"':
                    escaped.append("\\\"");
                    break;

                case '\n':
                    escaped.append("\\n");
                    break;

                case '\r':
                    escaped.append("\\r");
                    break;

                case '\t':
                    escaped.append("\\t");
                    break;

                case '\b':
                    escaped.append("\\b");
                    break;

                case '\f':
                    escaped.append("\\f");
                    break;

                default:

                    if (c < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) c));
                    } else {
                        escaped.append(c);
                    }
            }
        }

        return escaped.toString();
    }

    private void writeJson(HttpServletResponse response,
                           String json) throws IOException {

        response.getWriter().write(json);
    }
}
