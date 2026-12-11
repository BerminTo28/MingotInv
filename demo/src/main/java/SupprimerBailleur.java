import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/supprimer-bailleur")
public class SupprimerBailleur extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER =
            Logger.getLogger(SupprimerBailleur.class.getName());

    private static final String MODULE     = "bailleurs";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";

    private final BailleurData bailleurData = BailleurData.getInstance();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath()
                    + "/login?error=" + encode("Session expirée"));
            return;
        }

        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasDelete(MODULE)) {
            response.sendRedirect(request.getContextPath()
                    + "/ui-bailleurs?error=" + encode("Accès refusé"));
            return;
        }

        String sigle = request.getParameter("sigle");
        if (sigle == null || sigle.isBlank()) {
            response.sendRedirect(request.getContextPath()
                    + "/ui-bailleurs?error=" + encode("Sigle manquant"));
            return;
        }

        boolean ok = bailleurData.supprimer(sigle.trim());
        LOGGER.info("Suppression bailleur " + sigle + " => " + ok);

        String msg = ok
                ? "Bailleur supprimé avec succès."
                : "Suppression impossible : bailleur introuvable.";

        response.sendRedirect(request.getContextPath()
                + "/ui-bailleurs?"
                + (ok ? "success=" : "error=") + encode(msg));
    }

    private static String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}