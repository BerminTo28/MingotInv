import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@WebServlet("/ui-contrats")
public class UIContrat extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String PAGE = "/ui-contrats";
    private final ContratManager contratManager = new ContratManager();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");

        if (!accesAutorise(currentUser, currentAcces)) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }


        String search      = UIContratHtml.safeStr(request.getParameter("search")).trim();
        String exercice    = UIContratHtml.safeStr(request.getParameter("exercice")).trim();
        String entite      = UIContratHtml.safeStr(request.getParameter("entite")).trim();
        String typeContrat = UIContratHtml.safeStr(request.getParameter("typeContrat")).trim();
        String projetId    = UIContratHtml.safeStr(request.getParameter("projetId")).trim();
        String codeMinistere = Constantes.resolveMinistereCode(entite);
        List<Contrat> contrats = contratManager.trouverTous();

        if (contrats == null) {
            contrats = new ArrayList<>();
        }

        ThemeDefined theme = chargerTheme(request);

        String html = UIContratHtml.renderPage(
                request.getContextPath(),
                contrats,
                new UIContratHtml.Filtres(search, exercice, codeMinistere, typeContrat, projetId),
                request.getParameter("success"),
                request.getParameter("error"),
                currentAcces,
                theme
        );

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {
            out.print(html);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        boolean ajax = "XMLHttpRequest".equals(request.getHeader("X-Requested-With"));

        HttpSession session = request.getSession(false);

        if (session == null) {
            terminer(request, response, ajax, 401, false,
                    "Session expirée.", "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");

        if (!accesAutorise(currentUser, currentAcces)) {
            terminer(request, response, ajax, 403, false,
                    "Accès refusé.", "/login?error=Acces+refuse");
            return;
        }

        String action = request.getParameter("action");

        if (!"delete".equals(action)) {
            terminer(request, response, ajax, 400, false,
                    "Action non reconnue.", PAGE);
            return;
        }

        if (!currentAcces.hasDelete("contrat")) {
            String msg = "Droit de suppression requis.";
            terminer(request, response, ajax, 403, false, msg, versListe(false, msg));
            return;
        }

        String ref = request.getParameter("reference");

        if (ref == null || ref.trim().isEmpty()) {
            String msg = "Référence manquante.";
            terminer(request, response, ajax, 400, false, msg, versListe(false, msg));
            return;
        }

        boolean ok = contratManager.supprimerContrat(ref.trim());

        if (ok) {
            String msg = "Contrat supprimé.";
            terminer(request, response, ajax, 200, true, msg, versListe(true, msg));
        } else {
            String msg = "Échec de la suppression.";
            terminer(request, response, ajax, 500, false, msg, versListe(false, msg));
        }
    }

    private boolean accesAutorise(User user, Acces acces) {
        return user != null
                && acces != null
                && acces.isAccesConnexion()
                && acces.hasRead("contrat");
    }

    private String versListe(boolean succes, String message) {
        return PAGE + "?" + (succes ? "success" : "error")
                + "=" + UIContratHtml.urlEncode(message);
    }

    private void terminer(HttpServletRequest request,
                          HttpServletResponse response,
                          boolean ajax,
                          int statut,
                          boolean succes,
                          String message,
                          String cible) throws IOException {

        if (!ajax) {
            response.sendRedirect(request.getContextPath() + cible);
            return;
        }

        response.setStatus(statut);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        response.getWriter().write(
                "{\"success\":" + succes
                + ",\"message\":\"" + echapperJson(message) + "\"}"
        );
    }

    private String echapperJson(String s) {

        if (s == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder(s.length() + 8);

        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default   -> sb.append(c < 0x20 ? ' ' : c);
            }
        }

        return sb.toString();
    }

    private ThemeDefined chargerTheme(HttpServletRequest request) {

        HttpSession session = request.getSession(false);
        String userEmail = null;

        if (session != null) {

            User u = (User) session.getAttribute("currentUser");

            if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
                userEmail = u.getEmail();
            }
        }

        if (userEmail != null) {

            try (Connection conn =
                         DatabaseConnection.getInstance().getConnection()) {

                return ThemeCache.charger(conn, userEmail);

            } catch (SQLException e) {
                getServletContext().log(
                        "Erreur lors du chargement du thème utilisateur", e
                );
            }
        }

        return ThemeDefined.fromThemeConfig(
                ThemeResolver.resolve(request)
        );
    }
}