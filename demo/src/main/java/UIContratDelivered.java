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

@WebServlet("/ui-contrats-delivered")
public class UIContratDelivered extends HttpServlet {

    private static final long serialVersionUID = 1L;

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

        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("contrat")) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        String search      = UIContratDeliveredHtml.safeStr(request.getParameter("search")).trim();
        String exercice    = UIContratDeliveredHtml.safeStr(request.getParameter("exercice")).trim();
        String entite      = UIContratDeliveredHtml.safeStr(request.getParameter("entite")).trim();
        String typeContrat = UIContratDeliveredHtml.safeStr(request.getParameter("typeContrat")).trim();
        String statut      = UIContratDeliveredHtml.safeStr(request.getParameter("statut")).trim();
        String projetId    = UIContratDeliveredHtml.safeStr(request.getParameter("projetId")).trim();

        String codeMinistere = Constantes.resolveMinistereCode(entite);

        List<Contrat> tousLesContrats = contratManager.trouverTous();
        if (tousLesContrats == null) {
            tousLesContrats = new ArrayList<>();
        }

        ThemeDefined theme = chargerTheme(request);

        String html = UIContratDeliveredHtml.renderPage(
                request.getContextPath(),
                tousLesContrats,
                new UIContratDeliveredHtml.Filtres(
                        search, exercice, codeMinistere, typeContrat, statut, projetId
                ),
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
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                return ThemeCache.charger(conn, userEmail);
            } catch (SQLException e) {
                getServletContext().log("Erreur lors du chargement du thème utilisateur", e);
            }
        }

        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }
}