
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/academic-record")
public class AcademicRecordServlet extends HttpServlet {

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
        String academicYear = request.getParameter("academicYear");
        String marksText = request.getParameter("marks");
        String attendanceText = request.getParameter("attendance");
        String incomeText = request.getParameter("familyIncome");
        String activeScholarshipText =
                request.getParameter("activeScholarshipId");

        try {
            if (usn == null || usn.trim().isEmpty() ||
                academicYear == null ||
                !academicYear.matches("\\d{4}-\\d{4}") ||
                marksText == null || attendanceText == null ||
                incomeText == null) {

                throw new IllegalArgumentException("Please fill all required fields correctly.");
            }

            double marks = Double.parseDouble(marksText);
            double attendance = Double.parseDouble(attendanceText);
            double income = Double.parseDouble(incomeText);

            if (!Double.isFinite(marks) || !Double.isFinite(attendance) ||
                !Double.isFinite(income) ||
                marks < 0 || marks > 100 ||
                attendance < 0 || attendance > 100 ||
                income < 0) {

                throw new IllegalArgumentException("Enter valid academic values.");
            }

            Integer activeScholarshipId = null;

            if (activeScholarshipText != null &&
                !activeScholarshipText.trim().isEmpty()) {

                activeScholarshipId =
                    Integer.parseInt(activeScholarshipText);

                if (activeScholarshipId <= 0) {
                    throw new IllegalArgumentException("Invalid scholarship ID.");
                }
            }

            String sql =
                "INSERT INTO academic_record " +
                "(usn, academic_year, marks_pct, attendance_pct, " +
                "family_income, active_scholarship_id) " +
                "VALUES (?, ?, ?, ?, ?, ?)";

            try (Connection con = DBConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql)) {

                ps.setString(1, usn.trim());
                ps.setString(2, academicYear);
                ps.setDouble(3, marks);
                ps.setDouble(4, attendance);
                ps.setDouble(5, income);

                if (activeScholarshipId == null) {
                    ps.setNull(6, java.sql.Types.INTEGER);
                } else {
                    ps.setInt(6, activeScholarshipId);
                }

                ps.executeUpdate();
            }

            response.getWriter().write(
                "{\"success\":true,\"message\":\"Academic record saved successfully.\"}"
            );

        } catch (IllegalArgumentException e) {

            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write(
                "{\"success\":false,\"message\":\"" +
                escape(e.getMessage()) + "\"}"
            );

        

        } catch (SQLException e) {

            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.getWriter().write(
                "{\"success\":false,\"message\":\"Database error. Check USN, academic year and scholarship ID.\"}"
            );

            e.printStackTrace();
        }
    }

    private String escape(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                    .replace("\"", "\\\"")
                    .replace("\n", "\\n")
                    .replace("\r", "\\r");
    }
}

