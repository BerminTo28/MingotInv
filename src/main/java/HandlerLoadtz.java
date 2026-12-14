import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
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

@WebServlet(name = "HandlerLoadtz",
        urlPatterns = {"/admin/loadtz", "/admin/loadtz/*"})
@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize       = 100 * 1024 * 1024,
        maxRequestSize    = 200 * 1024 * 1024
)
public class HandlerLoadtz extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerLoadtz.class.getName());

    static final String MODULE        = "loadtz";
    static final String MODULE_ASSIGN = "assignations";

    static final String SESS_USER  = "currentUser";
    static final String SESS_ACCES = "currentAcces";
    static final String SESS_CSRF  = "csrfToken";

    static final SecureRandom RNG = new SecureRandom();

    static final String UPLOAD_DIR = System.getProperty("user.home")
            + File.separator + "dasip_uploads" + File.separator + "loadtz";

    static final long MAX_FILE_SIZE = 100L * 1024 * 1024;

    static final Set<String> ALLOWED_EXTENSIONS = new TreeSet<>(Set.of(
            ".pdf", ".txt", ".rtf", ".md", ".odt", ".ott", ".fodt",
            ".doc", ".docx", ".docm", ".dot", ".dotx", ".dotm", ".odm",
            ".xls", ".xlsx", ".xlsm", ".xlsb", ".xlt", ".xltx", ".xltm",
            ".ods", ".ots", ".fods", ".csv", ".tsv", ".tab",
            ".ppt", ".pptx", ".pptm", ".pot", ".potx", ".potm",
            ".pps", ".ppsx", ".ppsm", ".odp", ".otp", ".fodp",
            ".jpg", ".jpeg", ".jpe", ".png", ".gif", ".bmp", ".webp",
            ".tif", ".tiff", ".svg", ".ico", ".heic", ".heif",
            ".raw", ".cr2", ".nef", ".arw", ".dng",
            ".mp3", ".wav", ".ogg", ".oga", ".m4a", ".aac", ".flac",
            ".wma", ".aiff", ".aif", ".opus",
            ".mp4", ".m4v", ".avi", ".mov", ".wmv", ".flv", ".mkv",
            ".webm", ".mpg", ".mpeg", ".3gp", ".3g2", ".ogv",
            ".zip", ".rar", ".7z", ".tar", ".gz", ".tgz", ".bz2", ".tbz2",
            ".xz", ".txz", ".zst", ".lz", ".lzma", ".cab", ".iso", ".jar",
            ".war", ".ear",
            ".html", ".htm", ".xhtml", ".xml", ".json", ".yaml", ".yml",
            ".css", ".scss", ".sass", ".less",
            ".js", ".mjs", ".cjs", ".ts", ".jsx", ".tsx",
            ".java", ".class", ".jsp", ".jspx",
            ".py", ".rb", ".php", ".pl", ".cgi",
            ".c", ".h", ".cpp", ".hpp", ".cc", ".cxx",
            ".cs", ".vb", ".go", ".rs", ".swift", ".kt", ".kts",
            ".sh", ".bash", ".zsh", ".bat", ".cmd", ".ps1",
            ".sql", ".db", ".sqlite", ".sqlite3", ".mdb", ".accdb",
            ".dwg", ".dxf", ".dwf", ".dgn",
            ".psd", ".psb", ".ai", ".eps", ".indd", ".indb",
            ".sketch", ".fig", ".xd", ".afdesign", ".afphoto",
            ".epub", ".mobi", ".azw", ".azw3", ".fb2", ".djvu",
            ".log", ".conf", ".cfg", ".ini", ".properties", ".env",
            ".ics", ".vcf", ".eml", ".msg", ".pst", ".ost"
    ));

    static final String ALLOWED_EXTENSIONS_DISPLAY =
            String.join(", ", ALLOWED_EXTENSIONS);
    public static final Set<String> ALLOWED_EXTENSIONS_PUBLIC = ALLOWED_EXTENSIONS;

    private LoadtzData       dao;
    private AssignationData  assignationDao;
    private UserData         userDao;

    private HandlerLoadtzActions actions;
    private HandlerLoadtzApi     api;

    @Override
    public void init() throws ServletException {
        try {
            this.dao            = new LoadtzData();
            this.assignationDao = new AssignationData();
            this.userDao        = new UserData();

            this.actions = new HandlerLoadtzActions(dao, assignationDao, userDao);
            this.api     = new HandlerLoadtzApi(dao, assignationDao, userDao);

            Files.createDirectories(Paths.get(UPLOAD_DIR));
            LOGGER.info(() -> "📁 Répertoire upload : " + UPLOAD_DIR);
            LOGGER.info(() -> "✅ Extensions autorisées : " + ALLOWED_EXTENSIONS.size());
            LOGGER.info("✅ HandlerLoadtz initialisé (Actions + Api)");
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "❌ Impossible d'initialiser HandlerLoadtz", e);
            throw new ServletException("Impossible d'initialiser LoadtzData", e);
        }
    }

    // ============================================================
    //  GET
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        final String uri      = request.getRequestURI();
        final String pathInfo = request.getPathInfo();
        final String method   = "GET";

        LOGGER.info(() -> "▶ " + method + " " + uri
                + " | pathInfo=" + pathInfo);

        AuthContext auth = requireAuth(request, response);
        if (auth == null) {
            LOGGER.warning(() -> "⛔ " + method + " " + uri + " → auth refusée");
            return;
        }

        final String email = auth.userEmail;
        LOGGER.fine(() -> "🔑 Auth OK — user=" + email
                + " | loadtzRead=" + auth.acces.hasRead(MODULE)
                + " | assignRead=" + auth.acces.hasRead(MODULE_ASSIGN));

        if (!auth.acces.isAccesConnexion() || !auth.acces.hasRead(MODULE)) {
            LOGGER.warning(() -> "⛔ " + method + " " + uri
                    + " → lecture refusée pour " + email
                    + " (connexion=" + auth.acces.isAccesConnexion()
                    + ", read=" + auth.acces.hasRead(MODULE) + ")");
            redirectDashboardError(request, response, "Accès non autorisé");
            return;
        }

        try {
            if (pathInfo == null || pathInfo.isBlank() || pathInfo.equals("/")) {
                LOGGER.fine(() -> "↪ Redirection vers /admin/loadtz/list");
                response.sendRedirect(request.getContextPath() + "/admin/loadtz/list");
                return;
            }

            // --- Rendus HTML : chargement du thème utilisateur ---

            if (pathInfo.equals("/list")) {
                LOGGER.fine("🎨 /list — chargement du thème");
                ThemeDefined theme = chargerTheme(request);
                actions.handleList(request, response, email, theme);
                return;
            }

            if (pathInfo.equals("/new")) {
                if (!auth.acces.hasCreate(MODULE)) {
                    LOGGER.warning(() -> "⛔ /new refusé pour " + email + " (pas de CREATE)");
                    redirectListError(request, response, "Droit de création requis.");
                    return;
                }
                LOGGER.fine("🎨 /new — chargement du thème");
                ThemeDefined theme = chargerTheme(request);
                actions.handleNew(request, response, theme);
                return;
            }

            if (pathInfo.startsWith("/view/")) {
                Long id = parseId(pathInfo, "/view/");
                if (id == null) {
                    LOGGER.warning(() -> "❌ /view ID invalide dans pathInfo=" + pathInfo);
                    response.sendError(400, "ID invalide");
                    return;
                }
                LOGGER.fine(() -> "🎨 /view id=" + id + " — chargement du thème");
                ThemeDefined theme = chargerTheme(request);
                actions.handleView(request, response, id, email, auth.acces, theme);
                return;
            }

            if (pathInfo.startsWith("/edit/")) {
                if (!auth.acces.hasModify(MODULE)) {
                    LOGGER.warning(() -> "⛔ /edit refusé pour " + email + " (pas de MODIFY)");
                    redirectListError(request, response, "Droit de modification requis.");
                    return;
                }
                Long id = parseId(pathInfo, "/edit/");
                if (id == null) {
                    LOGGER.warning(() -> "❌ /edit ID invalide dans pathInfo=" + pathInfo);
                    response.sendError(400, "ID invalide");
                    return;
                }
                LOGGER.fine(() -> "🎨 /edit id=" + id + " — chargement du thème");
                ThemeDefined theme = chargerTheme(request);
                actions.handleEdit(request, response, id, auth.acces.hasDelete(MODULE), theme);
                return;
            }

            if (pathInfo.equals("/mes-assignations")) {
                if (!auth.acces.hasRead(MODULE_ASSIGN)) {
                    LOGGER.warning(() -> "⛔ /mes-assignations refusé pour " + email
                            + " (pas de READ assign)");
                    redirectListError(request, response,
                            "Droit de lecture requis sur les assignations.");
                    return;
                }
                LOGGER.fine("🎨 /mes-assignations — chargement du thème");
                ThemeDefined theme = chargerTheme(request);
                actions.handleMesAssignations(request, response, email, theme);
                return;
            }

            // --- Téléchargement : pas de HTML ---
            if (pathInfo.startsWith("/download/")) {
                Long id = parseId(pathInfo, "/download/");
                if (id == null) {
                    LOGGER.warning(() -> "❌ /download ID invalide dans pathInfo=" + pathInfo);
                    response.sendError(400, "ID invalide");
                    return;
                }
                LOGGER.info(() -> "⬇️ /download id=" + id + " par " + email);
                actions.handleDownload(response, id);
                return;
            }

            // --- API JSON : pas de HTML ---
            if (pathInfo.equals("/api/projets-pip")) {
                LOGGER.fine("🔌 /api/projets-pip");
                api.handleApiProjetsPip(request, response);
                return;
            }

            if (pathInfo.equals("/api/projets-fiop")) {
                LOGGER.fine("🔌 /api/projets-fiop");
                api.handleApiProjetsFiop(request, response);
                return;
            }

            if (pathInfo.equals("/api/utilisateurs")) {
                LOGGER.fine("🔌 /api/utilisateurs");
                api.handleApiUtilisateurs(request, response);
                return;
            }

            LOGGER.warning(() -> "❌ GET 404 — pathInfo inconnu : " + pathInfo);
            response.sendError(404, "Route non trouvée");

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur SQL GET — user=" + email
                    + " uri=" + uri + " path=" + pathInfo, e);
            response.sendError(500, "Erreur interne du serveur");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur inattendue GET — user=" + email
                    + " uri=" + uri, e);
            response.sendError(500, "Erreur interne du serveur");
        }
    }

    // ============================================================
    //  POST
    // ============================================================
  
@Override
protected void doPost(
        HttpServletRequest request,
        HttpServletResponse response)
        throws ServletException, IOException {

    final String uri = request.getRequestURI();
    final String pathInfo = request.getPathInfo();

    // Journalisation immédiate : avant toute vérification.
    LOGGER.info("================================================");
    LOGGER.info("[LOADTZ POST] REQUÊTE REÇUE");
    LOGGER.info("[LOADTZ POST] URI       : " + uri);
    LOGGER.info("[LOADTZ POST] PATH INFO : " + pathInfo);
    LOGGER.info("[LOADTZ POST] SESSION   : "
            + (request.getSession(false) != null));
    LOGGER.info("================================================");

    request.setCharacterEncoding("UTF-8");
    response.setCharacterEncoding("UTF-8");

    response.setHeader("Cache-Control", "no-store");

    try {
        // 1. Authentification
        AuthContext auth = requireAuth(request, response);

        if (auth == null) {
            LOGGER.warning("[LOADTZ POST] Authentification refusée.");

            if (!response.isCommitted()) {
                response.sendError(
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Session expirée ou utilisateur non authentifié."
                );
            }
            return;
        }

        final String email = auth.userEmail;

        LOGGER.info("[LOADTZ POST] Utilisateur : " + email);

        // 2. Vérification de l'accès général
        if (!auth.acces.isAccesConnexion()) {
            LOGGER.warning("[LOADTZ POST] Connexion interdite : " + email);

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Accès à l'application refusé."
            );
            return;
        }

        // 3. Vérification CSRF
        if (!validerCsrf(request)) {
            LOGGER.warning("[LOADTZ POST] CSRF invalide : " + email);

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Jeton CSRF invalide ou manquant."
            );
            return;
        }

        LOGGER.info("[LOADTZ POST] CSRF valide.");

        // 4. Vérification de la route
        if (pathInfo == null || pathInfo.isBlank()) {
            LOGGER.warning("[LOADTZ POST] PATH INFO absent.");

            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND,
                    "Route POST non reconnue."
            );
            return;
        }

        // ====================================================
        // SUPPRESSION
        // POST /admin/loadtz/delete/{id}
        // ====================================================
        if (pathInfo.startsWith("/delete/")) {

            LOGGER.info("[LOADTZ DELETE] Route détectée : " + pathInfo);

            // Vérification du droit DELETE
            int masque = auth.acces.getModules()
                    .getAccessForModule(MODULE);

            boolean autorise = auth.acces.hasDelete(MODULE);

            LOGGER.info("[LOADTZ DELETE] Masque permissions : " + masque);
            LOGGER.info("[LOADTZ DELETE] Droit DELETE : " + autorise);

            if (!autorise) {
                LOGGER.warning(
                        "[LOADTZ DELETE] Suppression refusée pour " + email
                );

                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Droit de suppression requis."
                );
                return;
            }

            // Extraction de l'identifiant
            Long id = parseId(pathInfo, "/delete/");

            if (id == null || id <= 0) {
                LOGGER.warning(
                        "[LOADTZ DELETE] Identifiant invalide : " + pathInfo
                );

                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Identifiant de transfert invalide."
                );
                return;
            }

            LOGGER.info(
                    "[LOADTZ DELETE] DÉBUT suppression : id=" + id
                    + " | utilisateur=" + email
            );

            // Exécution de la suppression
            actions.handleDelete(response, id);

            LOGGER.info(
                    "[LOADTZ DELETE] FIN suppression : id=" + id
                    + " | statut HTTP=" + response.getStatus()
            );

            return;
        }

        // ====================================================
        // ENREGISTREMENT
        // ====================================================
        if ("/save".equals(pathInfo)) {

            if (!auth.acces.hasCreate(MODULE)) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Droit de création requis."
                );
                return;
            }

            LOGGER.info("[LOADTZ SAVE] Enregistrement par " + email);

            actions.handleSave(request, response, email);
            return;
        }

        // ====================================================
        // MODIFICATION
        // ====================================================
        if ("/update".equals(pathInfo)) {

            if (!auth.acces.hasModify(MODULE)) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Droit de modification requis."
                );
                return;
            }

            LOGGER.info("[LOADTZ UPDATE] Modification par " + email);

            actions.handleUpdate(request, response);
            return;
        }

        // ====================================================
        // ASSIGNATION
        // ====================================================
        if ("/assigner".equals(pathInfo)) {

            if (!auth.acces.hasCreate(MODULE_ASSIGN)) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Droit d'assignation requis."
                );
                return;
            }

            LOGGER.info("[LOADTZ ASSIGNER] Utilisateur : " + email);

            api.handleAssigner(request, response, email);
            return;
        }

        // ====================================================
        // CHANGEMENT DE STATUT
        // ====================================================
        if ("/statut-assignation".equals(pathInfo)) {

            if (!auth.acces.hasModify(MODULE_ASSIGN)) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Droit de modification requis."
                );
                return;
            }

            api.handleStatutAssignation(request, response, email);
            return;
        }

        // ====================================================
        // MARQUER COMME LU
        // ====================================================
        if ("/marquer-lu".equals(pathInfo)) {

            if (!auth.acces.hasRead(MODULE_ASSIGN)) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Accès refusé."
                );
                return;
            }

            api.handleMarquerLu(request, response, email);
            return;
        }

        // ====================================================
        // DÉSASSIGNER
        // ====================================================
        if ("/desassigner".equals(pathInfo)) {

            if (!auth.acces.hasDelete(MODULE_ASSIGN)) {
                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN,
                        "Droit de désassignation requis."
                );
                return;
            }

            api.handleDesassigner(request, response, email);
            return;
        }

        LOGGER.warning(
                "[LOADTZ POST] Route inconnue : " + pathInfo
        );

        response.sendError(
                HttpServletResponse.SC_NOT_FOUND,
                "Route POST non trouvée : " + pathInfo
        );

    } catch (SQLException e) {

        LOGGER.log(
                Level.SEVERE,
                "[LOADTZ POST] ERREUR SQL : " + uri,
                e
        );

        if (!response.isCommitted()) {
            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur SQL pendant le traitement."
            );
        }

    } catch (Exception e) {

        LOGGER.log(
                Level.SEVERE,
                "[LOADTZ POST] ERREUR INATTENDUE : " + uri,
                e
        );

        if (!response.isCommitted()) {
            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur interne du serveur."
            );
        }
    }
}

    
private ThemeDefined chargerTheme(HttpServletRequest request) {

    HttpSession session = request.getSession(false);
    String email = null;
    if (session != null) {
        User u = (User) session.getAttribute(SESS_USER);
        if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
            email = u.getEmail();}}
    final String userEmail = email;
    if (userEmail != null) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            ThemeDefined t = ThemeCache.charger(conn, userEmail);
            LOGGER.fine(() -> "🎨 Thème chargé depuis cache pour " + userEmail);
            return t;
        } catch (SQLException e) {
            LOGGER.log(Level.FINE,
                    "ThemeCache indisponible pour " + userEmail
                    + " — fallback ThemeResolver", e);
        }
    }

    ThemeDefined t = ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    LOGGER.fine("🎨 Thème résolu via ThemeResolver (fallback)");
    return t;
}


    static final class AuthContext {
        final String userEmail;
        final Acces  acces;
        AuthContext(String email, Acces acces) {
            this.userEmail = email;
            this.acces = acces;
        }
    }

    private AuthContext requireAuth(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            LOGGER.warning(() -> "⛔ Auth : session absente — "
                    + request.getRequestURI());
            redirectLogin(request, response, "Session expirée");
            return null;
        }

        User user = (User) session.getAttribute(SESS_USER);
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            LOGGER.warning(() -> "⛔ Auth : user absent de la session — "
                    + request.getRequestURI());
            redirectLogin(request, response, "Session expirée");
            return null;
        }

        final String email = user.getEmail();

        Acces acces = (Acces) session.getAttribute(SESS_ACCES);
        if (acces == null) {
            try (AccesData accesData = new AccesData()) {
                acces = accesData.read(email);
                if (acces != null) {
                    session.setAttribute(SESS_ACCES, acces);
                    LOGGER.fine(() -> "🔑 Acces chargées depuis la base pour " + email);
                }
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE,
                        "Erreur chargement permissions pour " + email, e);
            }
        } else {
            LOGGER.finest(() -> "🔑 Acces récupérées depuis la session pour " + email);
        }

        if (acces == null) {
            LOGGER.warning(() -> "⛔ Auth : Acces introuvable pour " + email);
            redirectDashboardError(request, response, "Permissions non trouvées");
            return null;
        }

        return new AuthContext(email, acces);
    }

    public static String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) {
            LOGGER.warning("⛔ getOrCreateCsrfToken : session null");
            return "";
        }
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) {
            LOGGER.finest("🔐 CSRF réutilisé depuis la session");
            return s;
        }
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        LOGGER.fine("🔐 Nouveau token CSRF généré");
        return token;
    }

    private boolean validerCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            LOGGER.warning("⛔ validerCsrf : session null");
            return false;
        }
        Object stored = session.getAttribute(SESS_CSRF);
        String received = request.getParameter("csrfToken");
        if (!(stored instanceof String expected) || expected.isBlank()) {
            LOGGER.warning("⛔ validerCsrf : aucun token en session");
            return false;
        }
        if (received == null || received.isBlank()) {
            LOGGER.warning("⛔ validerCsrf : token absent du formulaire");
            return false;
        }
        boolean ok = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            LOGGER.warning(() -> "⛔ validerCsrf : token invalide (reçu="
                    + received.substring(0, Math.min(8, received.length())) + "…)");
        } else {
            LOGGER.finest("✅ validerCsrf : token valide");
        }
        return ok;
    }

    public static Long parseId(String pathInfo, String prefix) {
        if (pathInfo == null || !pathInfo.startsWith(prefix)) {
            LOGGER.warning(() -> "parseId : pathInfo invalide (" + pathInfo
                    + ") pour prefix=" + prefix);
            return null;
        }
        String s = pathInfo.substring(prefix.length());
        int slash = s.indexOf('/');
        if (slash >= 0) s = s.substring(0, slash);
        return parseLong(s);
    }

    public static Long parseLong(String s) {
        if (s == null || s.isBlank()) return null;
        try { return Long.valueOf(s.trim()); }
        catch (NumberFormatException e) {
            LOGGER.warning(() -> "parseLong : valeur invalide '" + s + "'");
            return null;
        }
    }

    public static Integer tryParseInt(String s) {
        if (s == null) return null;
        try { return Integer.valueOf(s.trim()); }
        catch (NumberFormatException e) {
            LOGGER.warning(() -> "tryParseInt : valeur invalide '" + s + "'");
            return null;
        }
    }

    public static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    public static String safeStr(String s) { return s == null ? "" : s; }

    public static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    public static String extractFileName(Part part) {
        String header = part.getHeader("content-disposition");
        if (header == null) {
            LOGGER.warning("extractFileName : header content-disposition absent");
            return "fichier";
        }
        for (String token : header.split(";")) {
            if (token.trim().startsWith("filename")) {
                String name = token.substring(token.indexOf('=') + 1)
                                   .trim().replace("\"", "");
                return new File(name).getName();
            }
        }
        LOGGER.warning("extractFileName : aucun filename trouvé dans le header");
        return "fichier";
    }

    public static String extractExtension(String filename) {
        if (filename == null || filename.isBlank()) return "";
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) return "";
        return filename.substring(dot).toLowerCase(Locale.ROOT);
    }

    public static String buildContentDisposition(String filename) {
        String safe = filename == null ? "fichier"
                : filename.replace("\n", "_").replace("\r", "_").replace("\"", "_");
        String ascii = safe.replaceAll("[^\\x20-\\x7E]", "_");
        String encoded = URLEncoder.encode(safe, StandardCharsets.UTF_8)
                                   .replace("+", "%20");
        return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + encoded;
    }

    public static String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public static String libelleStatut(String statut) {
        return switch (statut) {
            case "NOUVELLE" -> "Nouvelle";
            case "EN_COURS" -> "En cours";
            case "TRAITEE"  -> "Traitée";
            case "REJETEE"  -> "Rejetée";
            case "ARCHIVEE" -> "Archivée";
            default         -> statut;
        };
    }

    public static String getAllowedExtensionsSummary() {
        return "Documents (pdf, docx, xlsx, pptx, odt, csv…), "
             + "Images (jpg, png, gif, svg, webp, tiff…), "
             + "Audio (mp3, wav, ogg, m4a, flac…), "
             + "Vidéo (mp4, avi, mov, mkv, webm…), "
             + "Archives (zip, rar, 7z, tar, gz, iso…), "
             + "Code (html, xml, json, css, js, py, java, sql…)";
    }

    public static String getAllowedExtensionsFull() { return ALLOWED_EXTENSIONS_DISPLAY; }

    public static double parseDoubleValue(String s) {
        if (s == null) return 0.0;
        try {
            String t = s.replace(",", "")
                         .replace(" ", "")
                         .replace("\u00A0", "")
                         .replace("\u202F", "")
                         .trim();
            if (t.isEmpty()) return 0.0;

            if (t.contains(",") && t.contains(".")) {
                int lastComma = t.lastIndexOf(',');
                int lastDot = t.lastIndexOf('.');
                if (lastComma > lastDot) t = t.replace(".", "").replace(",", ".");
                else t = t.replace(",", "");
            } else if (t.contains(",")) {
                String[] parts = t.split(",");
                if (parts.length == 2 && parts[1].length() <= 2) t = parts[0] + "." + parts[1];
                else t = t.replace(",", "");
            }

            double v = Double.parseDouble(t);
            return v < 0 ? 0.0 : v;
        } catch (NumberFormatException e) {
            LOGGER.warning(() -> "parseDoubleValue : valeur invalide '" + s + "'");
            return 0.0;
        }
    }

    public static String extractProjetId(String paramName, String prefix) {
        if (paramName == null || !paramName.startsWith(prefix)) return null;
        if (!paramName.endsWith("]")) return null;
        return paramName.substring(prefix.length(), paramName.length() - 1);
    }

    // ============================================================
    //  Redirections & envoi HTML (statiques — partagés)
    // ============================================================
    public static void redirectLogin(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        LOGGER.info(() -> "↪ Redirection /login — raison=" + msg);
        res.sendRedirect(req.getContextPath() + "/login?error=" + encode(msg));
    }

    public static void redirectDashboardError(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        LOGGER.info(() -> "↪ Redirection /dashboard — raison=" + msg);
        res.sendRedirect(req.getContextPath() + "/dashboard?error=" + encode(msg));
    }

    public static void redirectListError(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        LOGGER.info(() -> "↪ Redirection /admin/loadtz/list — raison=" + msg);
        res.sendRedirect(req.getContextPath() + "/admin/loadtz/list?error=" + encode(msg));
    }

    public static void redirectFormError(HttpServletRequest req, HttpServletResponse res,
                                         Long id, String msg) throws IOException {
        LOGGER.info(() -> "↪ Redirection formulaire (id=" + id + ") — raison=" + msg);
        Flash.error(req, msg);
        String target = (id != null)
                ? "/admin/loadtz/edit/" + id
                : "/admin/loadtz/new";
        res.sendRedirect(req.getContextPath() + target);
    }

    public static void redirectViewError(HttpServletRequest req, HttpServletResponse res,
                                         Long loadtzId, String msg) throws IOException {
        LOGGER.info(() -> "↪ Redirection /view/" + loadtzId + " — raison=" + msg);
        Flash.error(req, msg);
        res.sendRedirect(req.getContextPath() + "/admin/loadtz/view/" + loadtzId);
    }

    public static void sendHtml(HttpServletResponse response, String html) throws IOException {
        response.setContentType("text/html; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        try (PrintWriter out = response.getWriter()) {
            out.write(html);
        }
        LOGGER.finest(() -> "📄 HTML envoyé — " + (html == null ? 0 : html.length()) + " caractères");
    }
}