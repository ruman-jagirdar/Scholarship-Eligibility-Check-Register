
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

@WebServlet("/admin/reports")
public class AdminReportsServlet extends HttpServlet {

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
            "SELECT " +
            "COUNT(*) AS total_registrations, " +
            "SUM(CASE WHEN er.status = 'ELIGIBLE' " +
            "THEN 1 ELSE 0 END) AS eligible_registrations, " +
            "SUM(CASE WHEN er.status = 'NOT_ELIGIBLE' " +
            "THEN 1 ELSE 0 END) AS not_eligible_registrations " +
            "FROM registration r " +
            "JOIN eligibility_result er ON r.result_id = er.result_id";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {

                int total = rs.getInt("total_registrations");
                int eligible = rs.getInt("eligible_registrations");
                int notEligible = rs.getInt("not_eligible_registrations");

                String json =
                    "{\"success\":true," +
                    "\"totalRegistrations\":" + total + "," +
                    "\"eligibleRegistrations\":" + eligible + "," +
                    "\"notEligibleRegistrations\":" + notEligible +
                    "}";

                response.getWriter().write(json);

            } else {
                response.getWriter().write(
                    "{\"success\":true," +
                    "\"totalRegistrations\":0," +
                    "\"eligibleRegistrations\":0," +
                    "\"notEligibleRegistrations\":0}"
                );
            }

        } catch (SQLException e) {

            e.printStackTrace();

            response.setStatus(
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR
            );

            response.getWriter().write(
                "{\"success\":false,\"message\":\"Unable to fetch application reports.\"}"
            );
        }
    }
}
