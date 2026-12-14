import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet(name = "HandlerAssignations",
        urlPatterns = {
            "/admin/loadtz/mes-assignations",
            "/admin/assignations",
            "/admin/assignations/*",
            "/admin/loadtz/statut-assignation",
            "/admin/loadtz/marquer-lu",
            "/admin/loadtz/desassigner"
        })
public class HandlerAssignations extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerAssignations.class.getName());

    private static final String MODULE = "assignations";

    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    /** Transitions autorisées : source → cibles possibles. */
    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "NOUVELLE", Set.of("EN_COURS", "REJETEE"),
            "EN_COURS", Set.of("TRAITEE", "REJETEE"),
            "TRAITEE",  Set.of("ARCHIVEE"),
            "REJETEE",  Set.of("ARCHIVEE"),
            "ARCHIVEE", Set.of()
    );

    private AssignationData assignationDao;
    private UserData        userDao;

    @Override
    public void init() throws ServletException {
        try {
            this.assignationDao = new AssignationData();
            this.userDao        = new UserData();
            LOGGER.info("✅ HandlerAssignations initialisé");
        } catch (RuntimeException e) {
            throw new ServletException("Impossible d'initialiser HandlerAssignations", e);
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

        AuthContext auth = requireAuth(request, response);
        if (auth == null) return;

        if (!auth.acces.isAccesConnexion() || !auth.acces.hasRead(MODULE)) {
            redirectDashboardError(request, response,
                    "Droit de lecture requis sur les assignations.");
            return;
        }

        String pathInfo = request.getPathInfo();
        String servletPath = request.getServletPath();

        try {
            // Route canonique : /admin/loadtz/mes-assignations
            if ("/admin/loadtz/mes-assignations".equals(servletPath)) {
                handleMesAssignations(request, response, auth.userEmail);
                return;
            }

            // Ancienne route : /admin/assignations[/mes-taches]
            if (pathInfo == null || pathInfo.isBlank()
                    || pathInfo.equals("/") || pathInfo.equals("/mes-taches")) {
                handleMesAssignations(request, response, auth.userEmail);
                return;
            }

            if (pathInfo.equals("/api/utilisateurs")) {
                handleApiUtilisateurs(request, response);
                return;
            }

            response.sendError(404, "Route non trouvée");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur GET — user=" + auth.userEmail
                    + " path=" + pathInfo, e);
            response.sendError(500, "Erreur interne du serveur");
        }
    }

    // ============================================================
    //  POST — routage des actions
    // ============================================================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        AuthContext auth = requireAuth(request, response);
        if (auth == null) return;

        if (!auth.acces.isAccesConnexion()) {
            redirectDashboardError(request, response, "Accès non autorisé");
            return;
        }

        if (!validerCsrf(request)) {
            LOGGER.warning(() -> "CSRF invalide — user=" + auth.userEmail
                    + " path=" + request.getRequestURI());
            response.sendError(403, "Jeton CSRF invalide ou manquant.");
            return;
        }

        // Résolution de l'action
        String servletPath = request.getServletPath();
        String pathInfo    = request.getPathInfo();
        String action;

        if ("/admin/loadtz/statut-assignation".equals(servletPath)) {
            action = "statut";
        } else if ("/admin/loadtz/marquer-lu".equals(servletPath)) {
            action = "marquer-lu";
        } else if ("/admin/loadtz/desassigner".equals(servletPath)) {
            action = "desassigner";
        } else if (pathInfo != null) {
            // /admin/assignations/statut, /admin/assignations/statut-assignation, etc.
            action = pathInfo.replaceFirst("^/", "");
        } else {
            action = "";
        }

        try {
            switch (action) {
                case "statut", "statut-assignation" -> handleChangerStatut(request, response, auth);
                case "marquer-lu"                   -> handleMarquerLu(request, response, auth);
                case "desassigner"                  -> handleDesassigner(request, response, auth);
                default -> response.sendError(404, "Action inconnue: " + action);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur POST action=" + action
                    + " user=" + auth.userEmail, e);
            if (!response.isCommitted()) {
                response.sendError(500, "Erreur interne");
            }
        }
    }

    // ============================================================
    //  ACTION : changer le statut d'une assignation
    // ============================================================
    private void handleChangerStatut(HttpServletRequest request,
                                     HttpServletResponse response,
                                     AuthContext auth) throws IOException {

        String idStr  = trimOrNull(request.getParameter("id"));
        String statut = trimOrNull(request.getParameter("statut"));
        String comm   = trimOrNull(request.getParameter("commentaire"));

        if (idStr == null || statut == null) {
            response.sendError(400, "Paramètres manquants (id, statut).");
            return;
        }

        int id;
        try {
            id = Integer.parseInt(idStr);
        } catch (NumberFormatException e) {
            response.sendError(400, "Identifiant invalide.");
            return;
        }

        AssignationLoadtz a;
        try {
            a = assignationDao.findById(id);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur findById(" + id + ")", e);
            response.sendError(500, "Erreur base de données.");
            return;
        }
        if (a == null) {
            response.sendError(404, "Assignation introuvable.");
            return;
        }

        // Seul le destinataire peut changer le statut
        if (!auth.userEmail.equalsIgnoreCase(a.getAssigneA())) {
            response.sendError(403, "Seul le destinataire peut modifier le statut.");
            return;
        }

        String courant = a.getStatut();
        Set<String> autorises = TRANSITIONS.getOrDefault(courant, Set.of());
        if (!autorises.contains(statut)) {
            response.sendError(409,
                    "Transition interdite : " + courant + " → " + statut);
            return;
        }

        try {
            assignationDao.changerStatut(id, statut, comm, auth.userEmail);
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur changerStatut(" + id + ", " + statut + ")", e);
            response.sendError(500, "Échec de la mise à jour.");
        }
    }

    // ============================================================
    //  ACTION : marquer comme lu
    // ============================================================
    private void handleMarquerLu(HttpServletRequest request,
                                 HttpServletResponse response,
                                 AuthContext auth) throws IOException {

        String idStr = trimOrNull(request.getParameter("id"));
        if (idStr == null) {
            response.sendError(400, "Paramètre id manquant.");
            return;
        }

        int id;
        try {
            id = Integer.parseInt(idStr);
        } catch (NumberFormatException e) {
            response.sendError(400, "Identifiant invalide.");
            return;
        }

        AssignationLoadtz a;
        try {
            a = assignationDao.findById(id);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur findById(" + id + ")", e);
            response.sendError(500, "Erreur base de données.");
            return;
        }
        if (a == null) {
            response.sendError(404, "Assignation introuvable.");
            return;
        }
        if (!auth.userEmail.equalsIgnoreCase(a.getAssigneA())) {
            response.sendError(403, "Non autorisé.");
            return;
        }
        if (a.getDateLecture() != null) {
            // Déjà lu : idempotent
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }

        try {
            assignationDao.marquerLu(id, auth.userEmail);
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur marquerLu(" + id + ")", e);
            response.sendError(500, "Échec du marquage.");
        }
    }

    // ============================================================
    //  ACTION : désassigner (supprimer l'assignation)
    // ============================================================
    private void handleDesassigner(HttpServletRequest request,
                                   HttpServletResponse response,
                                   AuthContext auth) throws IOException {

        String idStr = trimOrNull(request.getParameter("id"));
        if (idStr == null) {
            response.sendError(400, "Paramètre id manquant.");
            return;
        }

        int id;
        try {
            id = Integer.parseInt(idStr);
        } catch (NumberFormatException e) {
            response.sendError(400, "Identifiant invalide.");
            return;
        }

        AssignationLoadtz a;
        try {
            a = assignationDao.findById(id);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur findById(" + id + ")", e);
            response.sendError(500, "Erreur base de données.");
            return;
        }
        if (a == null) {
            response.sendError(404, "Assignation introuvable.");
            return;
        }

        boolean estDestinataire = auth.userEmail.equalsIgnoreCase(a.getAssigneA());
        boolean estEmetteur     = auth.userEmail.equalsIgnoreCase(a.getAssignePar());
        if (!estDestinataire && !estEmetteur) {
            response.sendError(403, "Non autorisé.");
            return;
        }
        if ("TRAITEE".equals(a.getStatut())) {
            response.sendError(409,
                    "Impossible de retirer une assignation déjà traitée.");
            return;
        }

        try {
            assignationDao.supprimer(id);
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur supprimer(" + id + ")", e);
            response.sendError(500, "Échec de la suppression.");
        }
    }

    // ============================================================
    //  /mes-assignations — Vue principale (thème utilisateur)
    // ============================================================
    private void handleMesAssignations(HttpServletRequest request,
                                       HttpServletResponse response,
                                       String userEmail)
            throws IOException {

        String entite     = trimOrNull(request.getParameter("entite"));
        String dateAssign = trimOrNull(request.getParameter("dateAssignation"));
        String statut     = trimOrNull(request.getParameter("statut"));
        String priorite   = trimOrNull(request.getParameter("priorite"));
        String emetteur   = trimOrNull(request.getParameter("emetteur"));

        List<AssignationLoadtz> assignations = assignationDao.findWithFilters(
                userEmail, entite, dateAssign, statut, priorite, emetteur);

        List<String> entitesDispos;
        try {
            entitesDispos = new InvestissementData().findDistinctEntites();
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Erreur chargement entités", e);
            entitesDispos = new ArrayList<>();
        }

        List<String> emetteursDispos;
        try {
            emetteursDispos = assignationDao.findDistinctEmetteurs(userEmail);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Erreur chargement émetteurs", e);
            emetteursDispos = new ArrayList<>();
        }

        Map<String, String> filtres = new LinkedHashMap<>();
        filtres.put("entite",          entite);
        filtres.put("dateAssignation", dateAssign);
        filtres.put("statut",          statut);
        filtres.put("priorite",        priorite);
        filtres.put("emetteur",        emetteur);

        ThemeDefined theme = chargerTheme(request);

        String csrf = getOrCreateCsrfToken(request.getSession(false));
        String html = UIAssignations.generateMesAssignations(
                assignations,
                userEmail,
                csrf,
                request.getContextPath(),
                filtres,
                entitesDispos,
                emetteursDispos,
                theme);

        sendHtml(response, html);
    }

    // ============================================================
    //  Thème (clé = email, cache 60s)
    // ============================================================
    private ThemeDefined chargerTheme(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String userEmail = null;
        if (session != null) {
            User u = (User) session.getAttribute(SESS_USER);
            if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
                userEmail = u.getEmail();
            }
        }
        if (userEmail != null) {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                return ThemeCache.charger(conn, userEmail);
            } catch (SQLException e) {
                LOGGER.log(Level.FINE,
                        "ThemeCache indisponible pour " + userEmail, e);
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    // ============================================================
    //  API : /api/utilisateurs
    // ============================================================
    private void handleApiUtilisateurs(HttpServletRequest request,
                                       HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {

            HttpSession session = request.getSession(false);
            if (session == null || session.getAttribute(SESS_USER) == null) {
                response.setStatus(401);
                out.print("{\"ok\":false,\"error\":\"Non authentifié\"}");
                return;
            }

            String q       = trimOrNull(request.getParameter("q"));
            String role    = trimOrNull(request.getParameter("role"));
            String exclude = trimOrNull(request.getParameter("exclude"));

            int limite = 20;
            try {
                String l = request.getParameter("limite");
                if (l != null && !l.isBlank()) {
                    limite = Math.min(50, Math.max(1, Integer.parseInt(l.trim())));
                }
            } catch (NumberFormatException ignored) {}

            List<User> users;
            if (q != null) {
                users = userDao.search(q, limite);
            } else if (role != null) {
                users = userDao.findByRole(role);
                if (users.size() > limite) users = users.subList(0, limite);
            } else {
                users = userDao.findAllOrdered();
                if (users.size() > limite) users = users.subList(0, limite);
            }

            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true,\"utilisateurs\":[");
            boolean first = true;
            for (User u : users) {
                if (exclude != null && exclude.equalsIgnoreCase(u.getEmail())) continue;
                if (!first) json.append(",");
                first = false;
                String nomComplet = (safeStr(u.getPrenom()) + " " + safeStr(u.getNom())).trim();
                json.append("{")
                    .append("\"email\":\"").append(escapeJson(u.getEmail())).append("\",")
                    .append("\"nom\":\"").append(escapeJson(nomComplet)).append("\",")
                    .append("\"poste\":\"").append(escapeJson(safeStr(u.getPoste()))).append("\",")
                    .append("\"role\":\"").append(escapeJson(safeStr(u.getRole()))).append("\"")
                    .append("}");
            }
            json.append("]}");
            out.print(json.toString());
        }
    }

    // ============================================================
    //  Authentification & CSRF
    // ============================================================
    private static final class AuthContext {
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
                LOGGER.log(Level.SEVERE, "Erreur chargement permissions", e);
            }
        }
        if (acces == null) {
            redirectDashboardError(request, response, "Permissions non trouvées");
            return null;
        }

        return new AuthContext(user.getEmail(), acces);
    }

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
    //  Utilitaires
    // ============================================================
    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String safeStr(String s) { return s == null ? "" : s; }

    private void redirectLogin(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/login?error=" + encode(msg));
    }

    private void redirectDashboardError(HttpServletRequest req,
                                        HttpServletResponse res,
                                        String msg) throws IOException {
        res.sendRedirect(req.getContextPath() + "/dashboard?error=" + encode(msg));
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private void sendHtml(HttpServletResponse response, String html) throws IOException {
        response.setContentType("text/html; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        try (PrintWriter out = response.getWriter()) {
            out.write(html);
        }
    }

    private static String escapeJson(String s) {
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
}