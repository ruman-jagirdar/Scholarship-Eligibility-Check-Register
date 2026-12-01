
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

@WebServlet("/clerk-decision")
public class ClerkDecisionServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        // =========================================
        // 1. Check Clerk Access
        // =========================================

        if (session == null ||
                !"CLERK".equals(session.getAttribute("role"))) {

            response.setStatus(
                    HttpServletResponse.SC_FORBIDDEN);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Clerk access required.\"}");

            return;
        }

        // =========================================
        // 2. Read Registration ID and Decision
        // =========================================

        String registrationIdText =
                request.getParameter("registrationId");

        String decision =
                request.getParameter("decision");

        if (registrationIdText == null ||
                decision == null) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Application ID and decision are required.\"}");

            return;
        }

        int registrationId;

        try {

            registrationId =
                    Integer.parseInt(registrationIdText);

            if (registrationId <= 0) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException e) {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Invalid application ID.\"}");

            return;
        }

        // =========================================
        // 3. Validate Decision
        // =========================================

        if ("Approved".equalsIgnoreCase(decision)) {

            decision = "APPROVED";

        } else if ("Rejected".equalsIgnoreCase(decision)) {

            decision = "REJECTED";

        } else {

            response.setStatus(
                    HttpServletResponse.SC_BAD_REQUEST);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Invalid decision.\"}");

            return;
        }

        // =========================================
        // 4. Get Clerk User ID
        // =========================================

        Integer clerkUserId = getClerkUserId(session);

        if (clerkUserId == null) {

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Unable to identify the logged-in clerk.\"}");

            return;
        }

        // =========================================
        // 5. Update Application and Insert Audit Log
        // =========================================

        String updateSql =
                "UPDATE registration "
                + "SET application_status = ? "
                + "WHERE registration_id = ? "
                + "AND application_status = 'PENDING'";

        String auditSql =
                "INSERT INTO audit_log "
                + "(user_id, action, details, at_time) "
                + "VALUES (?, ?, ?, CURRENT_TIMESTAMP)";

        try (Connection con = DBConnection.getConnection()) {

            con.setAutoCommit(false);

            try {

                int updatedRows;

                // Update registration status
                try (PreparedStatement ps =
                             con.prepareStatement(updateSql)) {

                    ps.setString(1, decision);
                    ps.setInt(2, registrationId);

                    updatedRows = ps.executeUpdate();
                }

                if (updatedRows != 1) {

                    con.rollback();

                    response.setStatus(
                            HttpServletResponse.SC_CONFLICT);

                    writeJson(response,
                            "{\"success\":false,"
                            + "\"message\":\"Application not found or already reviewed.\"}");

                    return;
                }

                // Create audit details
                String action;

                if ("APPROVED".equals(decision)) {

                    action = "APPLICATION_APPROVED";

                } else {

                    action = "APPLICATION_REJECTED";
                }

                String details =
                        "Clerk "
                        + ( "APPROVED".equals(decision)
                            ? "approved"
                            : "rejected")
                        + " registration ID "
                        + registrationId
                        + ".";

                // Insert audit log
                try (PreparedStatement ps =
                             con.prepareStatement(auditSql)) {

                    ps.setInt(1, clerkUserId);
                    ps.setString(2, action);
                    ps.setString(3, details);

                    ps.executeUpdate();
                }

                // Commit both operations together
                con.commit();

                writeJson(response,
                        "{\"success\":true,"
                        + "\"message\":\"Application decision and audit log saved successfully.\"}");

            } catch (SQLException e) {

                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }

                throw e;

            } finally {

                try {
                    con.setAutoCommit(true);
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();

            response.setStatus(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);

            writeJson(response,
                    "{\"success\":false,"
                    + "\"message\":\"Unable to save application decision and audit log.\"}");
        }
    }

    // =========================================
    // Find the logged-in clerk's user ID
    // =========================================

    private Integer getClerkUserId(HttpSession session) {

        // Try common user ID session attribute names.
        String[] userIdKeys = {
                "user_id",
                "userId"
        };

        for (String key : userIdKeys) {

            Object value = session.getAttribute(key);

            if (value instanceof Number) {
                return ((Number) value).intValue();
            }

            if (value instanceof String) {

                try {

                    return Integer.parseInt((String) value);

                } catch (NumberFormatException ignored) {
                    // Try username lookup below.
                }
            }
        }

        // Otherwise find the user ID using session username.
        Object usernameObject =
                session.getAttribute("username");

        if (!(usernameObject instanceof String)) {
            return null;
        }

        String username =
                ((String) usernameObject).trim();

        if (username.isEmpty()) {
            return null;
        }

        String sql =
                "SELECT user_id "
                + "FROM app_user "
                + "WHERE username = ? "
                + "AND role = 'CLERK'";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, username);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("user_id");
                }
            }

        } catch (SQLException e) {

            e.printStackTrace();
        }

        return null;
    }

    private void writeJson(HttpServletResponse response,
                           String json) throws IOException {

        response.getWriter().write(json);
    }
}
