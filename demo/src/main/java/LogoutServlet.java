import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@WebServlet(name = "LogoutServlet", urlPatterns = {"/logout"})
public class LogoutServlet extends HttpServlet {

    // Noms de cookies à supprimer (Jetty + Tomcat + fallback)
    private static final String[] COOKIES_A_SUPPRIMER = {
            "JSESSIONID",
            "JSESSIONIDSSO",
            "SESSION"
    };

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        System.out.println("[Logout] ========== Déconnexion demandée ==========");
        System.out.println("[Logout] URI    = " + request.getRequestURI());
        System.out.println("[Logout] Method = " + request.getMethod());

        // ---------------------------------------------------------
        // 1) Invalider la session côté serveur
        // ---------------------------------------------------------
        HttpSession session = request.getSession(false);
        if (session != null) {
            System.out.println("[Logout] Invalidation session : " + session.getId());
            try {
                session.invalidate();
                System.out.println("[Logout] ✅ Session invalidée");
            } catch (IllegalStateException e) {
                System.out.println("[Logout] ⚠️ Session déjà invalidée");
            }
        } else {
            System.out.println("[Logout] Aucune session active côté serveur");
        }
        String contextPath = request.getContextPath();
        String[] paths = {
                "/",                              // path racine (Jetty par défaut)
                contextPath.isEmpty() ? "/" : contextPath
        };

        for (String name : COOKIES_A_SUPPRIMER) {
            for (String path : paths) {
                Cookie kill = new Cookie(name, "");
                kill.setPath(path);
                kill.setHttpOnly(true);
                kill.setMaxAge(0);          // ← 0 = suppression immédiate
                response.addCookie(kill);
            }
        }
        System.out.println("[Logout] Cookies de session supprimés");


        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        String redirectUrl = contextPath + "/login";
        System.out.println("[Logout] ✅ Redirection vers : " + redirectUrl);
        response.sendRedirect(redirectUrl);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }
}