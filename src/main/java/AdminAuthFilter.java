import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class AdminAuthFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest  request  = (HttpServletRequest)  req;
        HttpServletResponse response = (HttpServletResponse) res;

        HttpSession session = request.getSession(false);

        if (session == null) {
            redirect(request, response, "Session expirée");
            return;
        }

        User  user  = (User)  session.getAttribute("currentUser");
        Acces acces = (Acces) session.getAttribute("currentAcces");

        if (user == null || acces == null) {
            redirect(request, response, "Session expirée");
            return;
        }

        if (!acces.isAccesConnexion()) {
            redirect(request, response, "Accès refusé");
            return;
        }

        chain.doFilter(req, res);
    }


    private void redirect(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        UrlUtils.redirectWithError(res, req, "/login", msg);
    }
}