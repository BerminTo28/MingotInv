import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-activites")
public class UIActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIActivites.class.getName());

    private static final String MODULE     = "projets";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    private static final String API_ACTIVITES  = "/api/activites";
    private static final String FORM_ACTIVITES = "/ui-formulaire-activites";

    private ActiviteData activiteData;

    @Override
    public void init() throws ServletException {
        activiteData = new ActiviteData();
        LOGGER.info("[UIActivites] Initialisation.");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/html;charset=UTF-8");
        appliquerHeadersSecurite(response);

        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectTo(request, response, "/login?error=" + encode("Session expirée"));
            return;
        }

        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);

        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead(MODULE)) {
            redirectTo(request, response, "/?error=" + encode("Accès refusé"));
            return;
        }

        boolean canCreate = currentAcces.hasCreate(MODULE);
        boolean canModify = currentAcces.hasModify(MODULE);
        boolean canDelete = currentAcces.hasDelete(MODULE);

        String csrfToken = getOrCreateCsrfToken(session);
        ThemeDefined theme = resolveTheme(currentUser);

        try {
            List<ActiviteMontant> activites = activiteData.listerTout();
            if (activites == null) {
                activites = new ArrayList<>();
            }

            activites.sort(
                    Comparator
                            .comparing((ActiviteMontant a) -> UIActivitesRenderer.codeMinistere(a.getProjetId()))
                            .thenComparing(a -> UIActivitesRenderer.valeur(a.getProjetId()), String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(a -> UIActivitesRenderer.valeur(a.getNom()), String.CASE_INSENSITIVE_ORDER)
            );

            UIActivitesRenderer.PageData data = new UIActivitesRenderer.PageData();
            data.contextPath = request.getContextPath();
            data.activites   = activites;
            data.csrfToken   = csrfToken;
            data.apiPath     = request.getContextPath() + API_ACTIVITES;
            data.formPath    = request.getContextPath() + FORM_ACTIVITES;
            data.currentUser = currentUser;
            data.theme       = theme;
            data.canCreate   = canCreate;
            data.canModify   = canModify;
            data.canDelete   = canDelete;

            String html = UIActivitesRenderer.render(data);
            response.getWriter().write(html);
            response.getWriter().flush();

            LOGGER.info("[UIActivites] Interface affichée. Activités : " + activites.size());

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "[UIActivites] Erreur de chargement.", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Impossible de charger les activités.");
            }
        }
    }

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible pour user=" + user.getEmail() + " → défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

    private String getOrCreateCsrfToken(HttpSession session) {
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) {
            return s;
        }
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void redirectTo(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;
        String ctx = request.getContextPath() == null ? "" : request.getContextPath();
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", ctx + path);
        response.setHeader("Cache-Control", "no-store");
    }

    private String encode(String s) {
        return s == null ? "" : URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}