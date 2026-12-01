
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/student-profile")
public class StudentProfileServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
                         throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null || !"STUDENT".equals(session.getAttribute("role"))) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String usn = (String) session.getAttribute("usn");

        if (usn == null || usn.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND,
                    "Student USN not found in session.");
            return;
        }

        String sql = "SELECT usn, name, course, semester, category, contact " +
                     "FROM student WHERE usn = ?";

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, usn);

            try (ResultSet rs = ps.executeQuery();
                 PrintWriter out = response.getWriter()) {

                if (rs.next()) {
                    out.print("{");
                    out.print("\"usn\":\"" + escape(rs.getString("usn")) + "\",");
                    out.print("\"name\":\"" + escape(rs.getString("name")) + "\",");
                    out.print("\"course\":\"" + escape(rs.getString("course")) + "\",");
                    out.print("\"semester\":" + rs.getInt("semester") + ",");
                    out.print("\"category\":\"" + escape(rs.getString("category")) + "\",");
                    out.print("\"contact\":\"" + escape(rs.getString("contact")) + "\"");
                    out.print("}");
                } else {
                    response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                    out.print("{\"error\":\"Student record not found.\"}");
                }
            }

        } catch (Exception e) {
            throw new ServletException("Unable to retrieve student profile.", e);
        }
    }

    private static String escape(String value) {
        if (value == null) return "";

        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r")
                    .replace("\t", "\\t");
    }
}

