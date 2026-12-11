import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet(name = "HandlerThemeConfig", urlPatterns = {"/admin/parametres/theme"})
public class HandlerThemeConfig extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerThemeConfig.class.getName());

    public static final String PATH = "/admin/parametres/theme";

    private static final String FORM_PRIMAIRE = "primaire";
    private static final String FORM_ACCENT   = "accent";
    private static final String FORM_DANGER   = "danger";
    private static final String FORM_MODE     = "themeMode";

    private static final String KEY_PRIMARY = "primary";
    private static final String KEY_ACCENT  = "accent";
    private static final String KEY_ERROR   = "error";

    private static final String SESSION_MSG_KEY      = "themeFlashMessage";
    private static final String SESSION_MSG_TYPE_KEY = "themeFlashType";
    private static final int MYSQL_FK_VIOLATION      = 1452;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String userEmail = emailConnecte(request, response);
        if (userEmail == null) return;

        HttpSession session = request.getSession(false);
        LOGGER.info("🎨 [GET] Chargement du formulaire thème pour " + userEmail);

        // Récupération et consommation du message flash (succès ou erreur)
        String flashMsg  = null;
        String flashType = null;
        if (session != null) {
            Object m = session.getAttribute(SESSION_MSG_KEY);
            Object t = session.getAttribute(SESSION_MSG_TYPE_KEY);
            if (m != null) {
                flashMsg  = m.toString();
                flashType = (t != null) ? t.toString() : "success";
                session.removeAttribute(SESSION_MSG_KEY);
                session.removeAttribute(SESSION_MSG_TYPE_KEY);
            }
        }

        ThemeConfig themeCourant;
        ThemeDefined themeDefined = null;
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            themeDefined = ThemeCache.charger(conn, userEmail);
            if (themeDefined != null) {
                themeCourant = themeDefined.toThemeConfig();
            } else {
                themeCourant = new ThemeData(conn, userEmail).charger();
                themeDefined = ThemeDefined.fromThemeConfig(themeCourant);
            }
            LOGGER.info("✅ [GET] Thème chargé pour " + userEmail);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ [GET] Erreur SQL au chargement → ThemeConfig par défaut", e);
            themeCourant = new ThemeConfig();
            themeDefined = ThemeDefined.parDefaut();
            if (flashMsg == null) {
                flashType = "error";
                flashMsg  = "Impossible de lire votre thème en base : " + e.getMessage();
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ [GET] Erreur inattendue au chargement → ThemeConfig par défaut", e);
            themeCourant = new ThemeConfig();
            themeDefined = ThemeDefined.parDefaut();
        }

        if (session != null) {
            session.setAttribute("theme", themeCourant);
            session.setAttribute("themeDefined", themeDefined);
        }

        String html = UIThemeConfig.render(
                userEmail,
                themeCourant,
                themeCourant,
                flashType,
                flashMsg,
                request.getContextPath() + PATH,
                ThemeConfig.palettePourListes(),
                themeDefined);

        envoyerHtml(response, html, HttpServletResponse.SC_OK, true);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String userEmail = emailConnecte(request, response);
        if (userEmail == null) return;

        HttpSession session = request.getSession(false);
        LOGGER.info("💾 [POST] Sauvegarde du thème pour " + userEmail);

        String primaire = trim(request.getParameter(FORM_PRIMAIRE));
        String accent   = trim(request.getParameter(FORM_ACCENT));
        String danger   = trim(request.getParameter(FORM_DANGER));
        String modeStr  = trim(request.getParameter(FORM_MODE));

        modeStr = (modeStr == null || modeStr.isEmpty()) ? "LIGHT" : modeStr.toUpperCase();
        ThemeConfig.Mode mode = "DARK".equals(modeStr)
                ? ThemeConfig.Mode.DARK
                : ThemeConfig.Mode.LIGHT;

        ThemeConfig defautDuMode = new ThemeConfig(mode);
        boolean couleursFournies = (primaire != null && !primaire.isEmpty()
                && accent != null && !accent.isEmpty()
                && danger != null && !danger.isEmpty());

        boolean estPersonnalise = "CUSTOM".equals(modeStr)
                || (couleursFournies && (
                        !primaire.equalsIgnoreCase(defautDuMode.get(KEY_PRIMARY))
                        || !accent.equalsIgnoreCase(defautDuMode.get(KEY_ACCENT))
                        || !danger.equalsIgnoreCase(defautDuMode.get(KEY_ERROR))
                ));

        ThemeConfig nouveau;

        if (estPersonnalise) {
            if (!couleursFournies) {
                renderError(request, response, session, userEmail, mode,
                        "Veuillez choisir les 3 couleurs (primaire, accent, danger).");
                return;
            }
            if (!ThemeConfig.estCouleurDePalette(primaire)
                    || !ThemeConfig.estCouleurDePalette(accent)
                    || !ThemeConfig.estCouleurDePalette(danger)) {
                LOGGER.warning("❌ [POST] Couleur hors palette : " + primaire + " / " + accent + " / " + danger);
                renderError(request, response, session, userEmail, mode,
                        "Couleur invalide : choisissez une couleur dans la liste.");
                return;
            }
            nouveau = new ThemeConfig(mode);
            nouveau.set(KEY_PRIMARY, primaire);
            nouveau.set(KEY_ACCENT,  accent);
            nouveau.set(KEY_ERROR,   danger);
            modeStr = "CUSTOM";
        } else {
            nouveau = defautDuMode;
        }

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            new ThemeData(conn, userEmail).sauvegarder(nouveau, userEmail);

            ThemeDefined themeDefined = ThemeDefined.fromThemeConfig(nouveau);
            if (session != null) {
                session.setAttribute("theme", nouveau);
                session.setAttribute("themeDefined", themeDefined);
            }
            ThemeCache.invalider(userEmail);
            ThemeResolver.invalidate(request);

            String msg = "CUSTOM".equals(modeStr)
                    ? "Vos couleurs personnalisées ont bien été enregistrées et appliquées."
                    : "Le mode « " + libelleMode(modeStr) + " » a bien été enregistré et appliqué.";

            setSessionMessage(session, msg, "success");

            LOGGER.info("🎉 [POST] SUCCÈS — thème " + modeStr + " enregistré pour " + userEmail);
            response.sendRedirect(request.getContextPath() + PATH);

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ [POST] Erreur SQL sauvegarde thème", e);
            String msg = (e.getErrorCode() == MYSQL_FK_VIOLATION)
                    ? "Votre compte (" + userEmail + ") est introuvable en base."
                    : "Erreur base de données : " + e.getMessage();
            renderError(request, response, session, userEmail, mode, msg);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ [POST] Erreur inattendue sauvegarde thème", e);
            renderError(request, response, session, userEmail, mode,
                    "Erreur inattendue : " + e.getMessage());
        }
    }

    private String emailConnecte(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return null;
        }
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null || currentUser.getEmail() == null || currentUser.getEmail().isBlank()) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return null;
        }
        return currentUser.getEmail().trim();
    }

    private void renderError(HttpServletRequest request,
                             HttpServletResponse response,
                             HttpSession session,
                             String userEmail,
                             ThemeConfig.Mode mode,
                             String message) throws IOException {

        ThemeConfig actuel;
        ThemeDefined themeDefined;
        try {
            Object t = (session != null) ? session.getAttribute("theme") : null;
            actuel = (t instanceof ThemeConfig tc) ? tc : new ThemeConfig(mode);
            Object td = (session != null) ? session.getAttribute("themeDefined") : null;
            themeDefined = (td instanceof ThemeDefined def) ? def : ThemeDefined.fromThemeConfig(actuel);
        } catch (Exception e) {
            actuel = new ThemeConfig(mode);
            themeDefined = ThemeDefined.parDefaut();
        }

        String html = UIThemeConfig.renderError(message, actuel, request.getContextPath() + PATH, themeDefined);
        envoyerHtml(response, html, HttpServletResponse.SC_BAD_REQUEST, true);
    }

    private void envoyerHtml(HttpServletResponse response, String html,
                             int status, boolean noCache) throws IOException {
        response.setStatus(status);
        response.setContentType("text/html;charset=UTF-8");
        if (noCache) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
        }
        try (var out = response.getWriter()) {
            out.write(html);
        }
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static String libelleMode(String modeStr) {
        if ("DARK".equalsIgnoreCase(modeStr))   return "Sombre";
        if ("CUSTOM".equalsIgnoreCase(modeStr)) return "Personnalisé";
        return "Clair";
    }

    private void setSessionMessage(HttpSession session, String message, String type) {
        if (session == null) return;
        try {
            session.setAttribute(SESSION_MSG_KEY, message);
            session.setAttribute(SESSION_MSG_TYPE_KEY, type);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Impossible d'enregistrer le message en session", e);
        }
    }
}