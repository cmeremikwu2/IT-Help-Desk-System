package src;

import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class TicketServlet extends HttpServlet {

    private boolean canManageTickets(HttpSession session) {
        String role = (String) session.getAttribute("role");
        return "ADMIN".equals(role) || "TECHNICIAN".equals(role);
    }

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("user_id") == null) {
            response.sendError(401);
            return;
        }

        int userId = (Integer) session.getAttribute("user_id");
        boolean canManage = canManageTickets(session);

        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();

        String sql = canManage
                ? "SELECT * FROM tickets ORDER BY ticket_id DESC"
                : "SELECT * FROM tickets WHERE user_id = ? ORDER BY ticket_id DESC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (!canManage) {
                stmt.setInt(1, userId);
            }

            try (ResultSet rs = stmt.executeQuery()) {

                while (rs.next()) {

                    int id = rs.getInt("ticket_id");

                    out.println("<div class='ticket'>");
                    out.println("<h3>Ticket #" + id + "</h3>");

                    out.println("<p><strong>Problem:</strong> "
                            + escapeHtml(rs.getString("problem")) + "</p>");

                    out.println("<p><strong>Description:</strong> "
                            + escapeHtml(rs.getString("description")) + "</p>");

                    out.println("<p><strong>Priority:</strong> "
                            + escapeHtml(rs.getString("priority")) + "</p>");

                    out.println("<p><strong>Status:</strong> "
                            + escapeHtml(rs.getString("status")) + "</p>");

                    if (canManage) {

                        out.println("<button onclick=\"updateStatus("
                                + id + ", 'In Progress')\">Start Working</button>");

                        out.println("<button onclick=\"updateStatus("
                                + id + ", 'Resolved')\">Resolve</button>");
                    }

                    out.println("</div>");
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
            response.setStatus(500);
            out.println("Unable to load tickets.");
        }
    }

    private String escapeHtml(String value) {

        if (value == null) return "";

        return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&#39;");
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("user_id") == null) {
            response.sendError(401);
            return;
        }

        int userId = (Integer) session.getAttribute("user_id");

        request.setCharacterEncoding("UTF-8");

        String problem = request.getParameter("problem");
        String description = request.getParameter("description");
        String priority = request.getParameter("priority");

        if (problem == null || problem.isBlank()
                || problem.length() > 150
                || description == null || description.isBlank()
                || !("Low".equals(priority)
                || "Medium".equals(priority)
                || "High".equals(priority))) {

            response.sendError(400, "Invalid ticket information");
            return;
        }

        String sql = "INSERT INTO tickets "
                + "(user_id, problem, description, priority, status) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            stmt.setString(2, problem);
            stmt.setString(3, description);
            stmt.setString(4, priority);
            stmt.setString(5, "Open");

            stmt.executeUpdate();

            response.sendRedirect(request.getContextPath() + "/tickets");

        } catch (Exception e) {
            e.printStackTrace();
            response.sendError(500, "Unable to create ticket");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("user_id") == null) {
            response.sendError(401);
            return;
        }

        if (!canManageTickets(session)) {
            response.sendError(403, "Permission denied");
            return;
        }

        String status = request.getParameter("status");
        int ticketId;

        try {
            ticketId = Integer.parseInt(request.getParameter("ticket_id"));
        } catch (NumberFormatException e) {
            response.sendError(400, "Invalid ticket ID");
            return;
        }

        if (!("Open".equals(status)
                || "In Progress".equals(status)
                || "Resolved".equals(status))) {

            response.sendError(400, "Invalid status");
            return;
        }

        String sql = "UPDATE tickets SET status = ? WHERE ticket_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, status);
            stmt.setInt(2, ticketId);

            int rows = stmt.executeUpdate();

            if (rows == 0) {
                response.sendError(404, "Ticket not found");
                return;
            }

            response.setStatus(200);

        } catch (Exception e) {
            e.printStackTrace();
            response.sendError(500, "Unable to update ticket");
        }
    }
}