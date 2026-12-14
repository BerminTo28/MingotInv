import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

@WebServlet(name = "HandlerTableauDonnees",
        urlPatterns = {"/tableau-donnees", "/tableau-donnees/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize       = 50L * 1024 * 1024,
        maxRequestSize    = 100L * 1024 * 1024
)
public class HandlerTableauDonnees extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOG = Logger.getLogger(HandlerTableauDonnees.class.getName());
    private static final String MODULE = "tableaudonnees";

    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();
    private static final long MAX_FILE_SIZE = 50L * 1024 * 1024;

    private static final java.util.Set<String> ALLOWED_EXT =
            java.util.Set.of(".csv", ".xls", ".xlsx");

    private InvestissementData investissementData;

    @Override
    public void init() throws ServletException {
        super.init();
        this.investissementData = new InvestissementData();

        LOG.info("✅ HandlerTableauDonnees initialisé");

        ThemeConfig defautLight = new ThemeConfig(ThemeConfig.Mode.LIGHT);
        LOG.info("🎨 Thème par défaut (LIGHT) — primary=" + defautLight.get("primary")
                + " | accent=" + defautLight.get("accent")
                + " | success=" + defautLight.get("success")
                + " | error=" + defautLight.get("error"));

        ThemeConfig defautDark = new ThemeConfig(ThemeConfig.Mode.DARK);
        LOG.info("🎨 Thème par défaut (DARK) — primary=" + defautDark.get("primary")
                + " | accent=" + defautDark.get("accent")
                + " | success=" + defautDark.get("success")
                + " | error=" + defautDark.get("error"));

        // ✅ Message corrigé
        LOG.info("🎨 Thème résolu par UTILISATEUR (clé = email) via ThemeCache (TTL 60s) "
                + "au moment du rendu HTML par UITableauDonnees");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        AuthContext auth = requireAuth(request, response);
        if (auth == null) return;

        if (!auth.acces.isAccesConnexion() || !auth.acces.hasRead(MODULE)) {
            response.sendRedirect(request.getContextPath()
                    + "/dashboard?error=" + encode("Accès non autorisé"));
            return;
        }

        List<Investissement> projets;
        try {
            projets = investissementData.findAll();
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Erreur lors du chargement des projets", e);
            projets = java.util.Collections.emptyList();
        }

        // ✅ Résolution du thème PAR UTILISATEUR
        ThemeDefined theme = resolveTheme(auth.userEmail);
        LOG.fine("🎨 Thème résolu — primaire=" + theme.getPrimaire()
                + " | accent=" + theme.getAccent()
                + " | danger=" + theme.getDanger()
                + " | mode=" + theme.getMode());

        boolean canImport = auth.acces.hasCreate(MODULE);
        String csrf = getOrCreateCsrfToken(request.getSession(false));

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        String html = UITableauDonnees.generatePage(
                projets,
                request.getContextPath(),
                canImport,
                csrf,
                theme);

        html = html.replace(
                "<form id='importForm' method='post'",
                "<input type='hidden' name='csrfToken' value='" + escapeAttr(csrf) + "'>"
                        + "<form id='importForm' method='post'");

        try (PrintWriter out = response.getWriter()) {
            out.print(html);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        AuthContext auth = requireAuth(request, response);
        if (auth == null) return;

        if (!auth.acces.isAccesConnexion()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Connexion non autorisée");
            return;
        }

        String pathInfo = request.getPathInfo();
        String ctx = request.getContextPath();

        if (pathInfo == null || pathInfo.isBlank() || pathInfo.equals("/")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Route POST inconnue");
            return;
        }
        if (!pathInfo.equals("/importer")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Route POST inconnue");
            return;
        }
        if (!validerCsrf(request)) {
            LOG.warning(() -> "CSRF invalide — user=" + auth.userEmail);
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Jeton CSRF invalide ou manquant.");
            return;
        }
        if (!auth.acces.hasCreate(MODULE)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Droit d'import requis.");
            return;
        }

        try {
            Part filePart = request.getPart("fichier");
            if (filePart == null || filePart.getSize() == 0) {
                redirectWithError(request, response, "Aucun fichier fourni.");
                return;
            }
            if (filePart.getSize() > MAX_FILE_SIZE) {
                redirectWithError(request, response, "Fichier trop volumineux (max 50 Mo).");
                return;
            }

            String originalName = extractFileName(filePart);
            String extension = extractExtension(originalName);

            if (!ALLOWED_EXT.contains(extension)) {
                redirectWithError(request, response,
                        "Format non supporté (CSV, XLS, XLSX uniquement).");
                return;
            }

            int nbImportes;
            try (InputStream in = filePart.getInputStream()) {
                nbImportes = ExcelImporter.importer(in, extension);
            }

            if (nbImportes > 0) {
                LOG.info(() -> "✅ Import terminé : " + nbImportes
                        + " projet(s) importé(s) par " + auth.userEmail);
                response.sendRedirect(ctx + "/tableau-donnees?success="
                        + encode(nbImportes + " projet(s) importé(s) avec succès."));
            } else {
                redirectWithError(request, response,
                        "Aucune ligne valide trouvée dans le fichier.");
            }

        } catch (ServletException | IOException e) {
            LOG.log(Level.SEVERE, "Erreur lors de l'import", e);
            redirectWithError(request, response, "Erreur lors de l'import : " + e.getMessage());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Erreur inattendue lors de l'import", e);
            redirectWithError(request, response, "Erreur interne lors de l'import.");
        }
    }

    // ============================================================
    //  ✅ Résolution du thème PAR UTILISATEUR (clé = email)
    // ============================================================
    private static ThemeDefined resolveTheme(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            return ThemeCache.charger(conn, userEmail);
        } catch (SQLException e) {
            LOG.log(Level.FINE,
                    "🎨 Thème indisponible pour user=" + userEmail
                            + " → fallback par défaut", e);
            return ThemeDefined.parDefaut();
        }
    }

    // ============================================================
    //  Auth
    // ============================================================
    private static final class AuthContext {
        final String userEmail;
        final Acces  acces;
        AuthContext(String e, Acces a) { userEmail = e; acces = a; }
    }

    private AuthContext requireAuth(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectLogin(request, response, "Session expirée");
            return null;
        }
        User user = (User) session.getAttribute(SESS_USER);
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            redirectLogin(request, response, "Session expirée");
            return null;
        }
        Acces acces = (Acces) session.getAttribute(SESS_ACCES);
        if (acces == null) {
            try (AccesData accesData = new AccesData()) {
                acces = accesData.read(user.getEmail());
                if (acces != null) session.setAttribute(SESS_ACCES, acces);
            } catch (RuntimeException e) {
                LOG.log(Level.SEVERE, "Erreur chargement permissions", e);
            }
        }
        if (acces == null) {
            redirectLogin(request, response, "Permissions non trouvées");
            return null;
        }
        return new AuthContext(user.getEmail(), acces);
    }

    // ============================================================
    //  CSRF
    // ============================================================
    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) return s;
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    private boolean validerCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;
        Object stored = session.getAttribute(SESS_CSRF);
        String received = request.getParameter("csrfToken");
        if (!(stored instanceof String expected) || expected.isBlank()) return false;
        if (received == null || received.isBlank()) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    // ============================================================
    //  Helpers fichiers
    // ============================================================
    private String extractFileName(Part part) {
        String header = part.getHeader("content-disposition");
        if (header == null) return "fichier";
        for (String token : header.split(";")) {
            if (token.trim().startsWith("filename")) {
                String name = token.substring(token.indexOf('=') + 1)
                                   .trim().replace("\"", "");
                return new java.io.File(name).getName();
            }
        }
        return "fichier";
    }

    private String extractExtension(String filename) {
        if (filename == null || filename.isBlank()) return "";
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        return filename.substring(dot).toLowerCase(java.util.Locale.ROOT);
    }

    private void redirectLogin(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/login?error=" + encode(msg));
    }

    private void redirectWithError(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/tableau-donnees?error=" + encode(msg));
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private String escapeAttr(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}