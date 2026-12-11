import jakarta.servlet.http.*;
import java.io.PrintWriter;

public class UIRapportServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws java.io.IOException {

        resp.setContentType("text/html;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");

        PrintWriter out = resp.getWriter();
        out.print(UIRapport.rendrePage(req.getContextPath()));
    }
}