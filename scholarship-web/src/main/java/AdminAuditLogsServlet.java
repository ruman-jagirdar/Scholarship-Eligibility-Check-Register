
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

@WebServlet("/admin/audit-logs")
public class AdminAuditLogsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null ||
            !"ADMIN".equals(session.getAttribute("role"))) {

            response.setStatus(HttpServletResponse.SC_FORBIDDEN);

            response.getWriter().write(
                "{\"success\":false,\"message\":\"Admin access required.\"}"
            );

            return;
        }

        String sql =
            "SELECT al.audit_id, al.user_id, " +
            "u.username, al.action, al.details, al.at_time " +
            "FROM audit_log al " +
            "LEFT JOIN app_user u ON al.user_id = u.user_id " +
            "ORDER BY al.at_time DESC, al.audit_id DESC " +
            "LIMIT 100";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            StringBuilder json = new StringBuilder();

            json.append("{\"success\":true,\"logs\":[");

            boolean first = true;

            while (rs.next()) {

                if (!first) {
                    json.append(",");
                }

                first = false;

                String username = rs.getString("username");

                if (username == null || username.isBlank()) {
                    username = "System";
                }

                json.append("{");

                json.append("\"auditId\":")
                    .append(rs.getInt("audit_id"))
                    .append(",");

                json.append("\"user\":\"")
                    .append(escape(username))
                    .append("\",");

                json.append("\"action\":\"")
                    .append(escape(rs.getString("action")))
                    .append("\",");

                json.append("\"details\":\"")
                    .append(escape(rs.getString("details")))
                    .append("\",");

                json.append("\"atTime\":\"")
                    .append(escape(
                        rs.getTimestamp("at_time").toString()
                    ))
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
                "{\"success\":false,\"message\":\"Unable to fetch audit logs.\"}"
            );
        }
    }

    private String escape(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            switch (c) {
                case '"':
                    result.append("\\\"");
                    break;

                case '\\':
                    result.append("\\\\");
                    break;

                case '\n':
                    result.append("\\n");
                    break;

                case '\r':
                    result.append("\\r");
                    break;

                case '\t':
                    result.append("\\t");
                    break;

                default:
                    if (c < 0x20) {
                        result.append(String.format("\\u%04x", (int) c));
                    } else {
                        result.append(c);
                    }
            }
        }

        return result.toString();
    }
}
