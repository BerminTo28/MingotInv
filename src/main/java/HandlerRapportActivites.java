import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.Part;

@MultipartConfig(
        fileSizeThreshold = 1024 * 1024,
        maxFileSize = 20L * 1024 * 1024,
        maxRequestSize = 25L * 1024 * 1024)
public class HandlerRapportActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER =
            Logger.getLogger(HandlerRapportActivites.class.getName());

    private static final String MODULE        = "rapports";
    private static final String SESS_USER     = "currentUser";
    private static final String SESS_ACCES    = "currentAcces";
    private static final String SESS_CSRF     = "csrfToken";
    private static final String SESS_ATTEMPTS = "handlerRapportActivitesAttempts";
    private static final String REQ_THEMES    = "themesDisponibles";

    private static final int  MAX_ATTEMPTS      = 20;
    private static final long ATTEMPTS_RESET_MS = 5 * 60_000L;

    private static final String PAGE_LISTE = "/ui-rapports-activites";
    private static final String PAGE_FORM  = "/ui-form-rapport-activites";
    private static final String PAGE_LOGIN = "/login";

    private static final Set<String> ACTIONS =
            Set.of("add", "update", "delete");

    private static final int MAX_THEME_LEN        = 200;
    private static final int MAX_DESCRIPTION_LEN  = 2000;
    private static final int MAX_TYPE_LEN         = 100;
    private static final int MAX_TECHNICIENS_CNT  = 500;
    private static final int MAX_LIEU_LEN         = 255;
    private static final int MAX_ORGANISATION_LEN = 255;

    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ HandlerRapportActivites initialisé");
    }

    @Override
    protected void doOptions(HttpServletRequest request,
                             HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    // =========================================================
    // GET
    // =========================================================

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {
        appliquerHeadersSecurite(response);

        List<String> themes = chargerThemesDynamiques(request);
        request.setAttribute(REQ_THEMES, themes);

        String destination = request.getContextPath() + PAGE_FORM;
        LOGGER.info("Transmission de " + themes.size()
                + " thème(s) et redirection vers : " + destination);
        response.sendRedirect(response.encodeRedirectURL(destination));
    }

    // =========================================================
    // POST
    // =========================================================

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("doPost() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");

            appliquerHeadersSecurite(response);

            AuthContext auth = requireAuth(request, response);
            if (auth == null) return;

            if (!validerCsrf(request)) {
                LOGGER.warning("CSRF invalide");
                incrementerEchec(request.getSession(false));
                redirectFail(request, response,
                        "Jeton CSRF invalide ou manquant");
                return;
            }

            HttpSession session = request.getSession(false);
            if (estBloqueTemporairement(session)) {
                redirectFail(request, response,
                        "Trop de tentatives. Réessayez dans 5 minutes.");
                return;
            }

            if (!auth.acces.isAccesConnexion()
                    || !auth.acces.hasRead(MODULE)) {
                redirectFail(request, response, "Accès refusé");
                return;
            }

            List<String> themesDisponibles = chargerThemesDynamiques(request);
            request.setAttribute(REQ_THEMES, themesDisponibles);

            String action = safeParam(request.getParameter("action"), 16);
            if (action == null || !ACTIONS.contains(action)) {
                redirectFail(request, response, "Action invalide");
                return;
            }

            LOGGER.info("Action = " + action);

            switch (action) {
                case "add"    -> handleAdd(request, response, auth, themesDisponibles);
                case "update" -> handleUpdate(request, response, auth, themesDisponibles);
                case "delete" -> handleDelete(request, response, auth);
                default       -> redirectFail(request, response, "Action invalide");
            }

            LOGGER.info("doPost() END");

        } catch (IllegalArgumentException e) {
            LOGGER.warning("Données rejetées : " + e.getMessage());
            redirectFail(request, response, safeMessage(e.getMessage()));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur inattendue dans HandlerRapportActivites", e);
            redirectFail(request, response,
                    "Une erreur technique est survenue. Réessayez.");
        }
    }

    // =========================================================
    // AJOUT
    // =========================================================

    private void handleAdd(HttpServletRequest request,
                           HttpServletResponse response,
                           AuthContext auth,
                           List<String> themesDisponibles)
            throws IOException, ServletException {

        LOGGER.info("handleAdd() | user=" + auth.userEmail());

        if (!auth.acces.hasCreate(MODULE)) {
            LOGGER.warning("handleAdd() | user=" + auth.userEmail()
                    + " | Droit de création refusé");
            redirectFail(request, response, "Droit de création requis");
            return;
        }

        final RapportActivites nouveau;
        final List<Integer> technicienIds;
        final String fichier;
        try {
            nouveau = extractRapportAndValidate(
                    request, -1, auth.userEmail(), themesDisponibles);
            technicienIds = extraireTechnicienIds(request);
            fichier = StockageDocuments.sauvegarder(lirePart(request));
        } catch (IllegalArgumentException e) {
            LOGGER.warning("handleAdd() | user=" + auth.userEmail()
                    + " | VALIDATION REFUSÉE : " + e.getMessage());
            incrementerEchec(request.getSession(false));
            redirectFail(request, response, e.getMessage());
            return;
        }

        if (fichier != null) {
            nouveau.setDocumentActivite(fichier);
        }

        executerAction(request, response, () -> {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                conn.setAutoCommit(false);
                try {
                    RapportActivitesData dao = new RapportActivitesData(conn);
                    nouveau.setParticipants(dao.nomsTechniciens(technicienIds));
                    int newId = dao.inserer(nouveau);
                    dao.enregistrerTechniciens(newId, technicienIds);
                    conn.commit();
                    return true;
                } catch (Exception e) {
                    conn.rollback();
                    StockageDocuments.supprimer(fichier);
                    throw e;
                }
            }
        }, "Rapport d'activités ajouté avec succès", "Échec de l'insertion");
    }

    // =========================================================
    // MODIFICATION
    // =========================================================

    private void handleUpdate(HttpServletRequest request,
                              HttpServletResponse response,
                              AuthContext auth,
                              List<String> themesDisponibles)
            throws IOException, ServletException {

        int id = parseIdSafe(request.getParameter("id"));
        LOGGER.info("handleUpdate() | user=" + auth.userEmail()
                + " | id=" + id);

        if (!auth.acces.hasModify(MODULE)) {
            LOGGER.warning("handleUpdate() | user=" + auth.userEmail()
                    + " | id=" + id + " | Droit de modification refusé");
            redirectFail(request, response, "Droit de modification requis");
            return;
        }

        if (id <= 0) {
            LOGGER.warning("handleUpdate() | user=" + auth.userEmail()
                    + " | ID invalide : " + request.getParameter("id"));
            redirectFail(request, response, "ID invalide");
            return;
        }

        final RapportActivites modifie;
        final List<Integer> technicienIds;
        final String nouveauFichier;
        try {
            modifie = extractRapportAndValidate(
                    request, id, auth.userEmail(), themesDisponibles);
            technicienIds = extraireTechnicienIds(request);
            nouveauFichier = StockageDocuments.sauvegarder(lirePart(request));
        } catch (IllegalArgumentException e) {
            LOGGER.warning("handleUpdate() | user=" + auth.userEmail()
                    + " | id=" + id
                    + " | VALIDATION REFUSÉE : " + e.getMessage());
            incrementerEchec(request.getSession(false));
            redirectFail(request, response, e.getMessage());
            return;
        }

        executerAction(request, response, () -> {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                conn.setAutoCommit(false);
                try {
                    RapportActivitesData dao = new RapportActivitesData(conn);

                    RapportActivites existant = dao.trouverParId(id);
                    if (existant == null) {
                        conn.rollback();
                        StockageDocuments.supprimer(nouveauFichier);
                        return false;
                    }

                    String ancienDoc = existant.getDocumentActivite();
                    modifie.setDocumentActivite(
                            nouveauFichier != null
                                    ? nouveauFichier
                                    : (ancienDoc == null ? "" : ancienDoc));
                    modifie.setParticipants(dao.nomsTechniciens(technicienIds));

                    boolean ok = dao.mettreAJour(id, modifie);
                    if (ok) {
                        dao.modifierTechniciens(id, technicienIds);
                    }
                    conn.commit();

                    if (ok && nouveauFichier != null) {
                        StockageDocuments.supprimer(ancienDoc);
                    }
                    return ok;
                } catch (Exception e) {
                    conn.rollback();
                    StockageDocuments.supprimer(nouveauFichier);
                    throw e;
                }
            }
        }, "Rapport d'activités modifié avec succès", "Échec de la mise à jour");
    }

    // =========================================================
    // SUPPRESSION
    // =========================================================

    private void handleDelete(HttpServletRequest request,
                              HttpServletResponse response,
                              AuthContext auth) throws IOException {

        int id = parseIdSafe(request.getParameter("id"));
        LOGGER.info("handleDelete() | user=" + auth.userEmail()
                + " | id=" + id);

        if (!auth.acces.hasDelete(MODULE)) {
            LOGGER.warning("handleDelete() | user=" + auth.userEmail()
                    + " | id=" + id + " | Droit de suppression refusé");
            redirectFail(request, response, "Droit de suppression requis");
            return;
        }

        if (id <= 0) {
            LOGGER.warning("handleDelete() | user=" + auth.userEmail()
                    + " | ID invalide : " + request.getParameter("id"));
            redirectFail(request, response, "ID invalide");
            return;
        }

        executerAction(request, response, () -> {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                RapportActivitesData dao = new RapportActivitesData(conn);
                RapportActivites existant = dao.trouverParId(id);
                boolean ok = dao.supprimer(id); // liaisons supprimées en CASCADE
                if (ok && existant != null) {
                    StockageDocuments.supprimer(existant.getDocumentActivite());
                }
                return ok;
            }
        }, "Rapport d'activités supprimé avec succès", "Échec de la suppression");
    }

    // =========================================================
    // THÈMES
    // =========================================================

    private List<String> chargerThemesDynamiques(HttpServletRequest request) {
        Set<String> themes = new LinkedHashSet<>();

        Object reqThemes = request.getAttribute(REQ_THEMES);
        if (reqThemes instanceof List<?> listeReq) {
            ajouterThemesValides(themes, listeReq);
        }

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object sessThemes = session.getAttribute(REQ_THEMES);
            if (sessThemes instanceof List<?> listeSess) {
                ajouterThemesValides(themes, listeSess);
            }
        }

        if (themes.isEmpty()) {
            String sql = "SELECT libelle FROM themes_activite "
                       + "WHERE actif = TRUE ORDER BY libelle ASC";

            try (Connection conn = DatabaseConnection.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    String lib = sanitizeInput(rs.getString("libelle"), MAX_THEME_LEN);
                    if (lib != null) {
                        themes.add(lib);
                    }
                }
            } catch (SQLException | IllegalArgumentException e) {
                LOGGER.log(Level.WARNING,
                        "Chargement des thèmes depuis themes_activite impossible : "
                        + e.getMessage());
            }
        }

        if (themes.isEmpty()) {
            themes.add("Formation");
            themes.add("Atelier");
            themes.add("Séminaire");
            themes.add("Suivi & Évaluation");
        }

        List<String> resultat = Collections.unmodifiableList(new ArrayList<>(themes));
        request.setAttribute(REQ_THEMES, resultat);
        return resultat;
    }

    private void ajouterThemesValides(Set<String> cible, List<?> source) {
        for (Object item : source) {
            if (item instanceof String s) {
                String clean = sanitizeInput(s, MAX_THEME_LEN);
                if (clean != null) {
                    cible.add(clean);
                }
            }
        }
    }

    // =========================================================
    // EXTRACTION ET VALIDATION
    // =========================================================

    /**
     * Les participants et le document sont renseignés ensuite
     * par handleAdd / handleUpdate (techniciens cochés + fichier envoyé).
     */
    private RapportActivites extractRapportAndValidate(HttpServletRequest request,
                                                       int currentId,
                                                       String userEmail,
                                                       List<String> themesDisponibles) {

        RapportActivites r = new RapportActivites();

        // 1. Thème
        String theme = sanitizeInput(
                request.getParameter("themeActivite"), MAX_THEME_LEN);
        if (theme == null) {
            throw logEtLance("themeActivite manquant", currentId, userEmail);
        }
        String themeCorrespondant = resoudreTheme(theme, themesDisponibles);
        if (themeCorrespondant == null) {
            throw logEtLance("themeActivite non autorisé : " + theme,
                    currentId, userEmail);
        }
        r.setThemeActivite(themeCorrespondant);

        // 2. Description
        String description = sanitizeInput(
                request.getParameter("description"), MAX_DESCRIPTION_LEN);
        if (description == null) {
            throw logEtLance("description manquante", currentId, userEmail);
        }
        r.setDescription(description);

        // 3. Dates
        LocalDate dateDebut = parseDateStrict(
                request.getParameter("dateDebut"), "dateDebut");
        if (dateDebut == null) {
            throw logEtLance("dateDebut manquante", currentId, userEmail);
        }
        LocalDate dateFin = parseDateStrict(
                request.getParameter("dateFin"), "dateFin");
        if (dateFin != null && dateFin.isBefore(dateDebut)) {
            throw logEtLance("dateFin antérieure à dateDebut",
                    currentId, userEmail);
        }
        r.setDateDebut(dateDebut);
        r.setDateFin(dateFin);

        // 4. Type d'activité
        String typeActivite = sanitizeInput(
                request.getParameter("typeActivite"), MAX_TYPE_LEN);
        r.setTypeActivite(typeActivite == null ? "" : typeActivite);

        // 5. Participants et document : renseignés par l'appelant
        r.setParticipants(new ArrayList<>());
        r.setDocumentActivite("");

        // 6. Lieu
        String lieuExecution = sanitizeInput(
                request.getParameter("lieuExecution"), MAX_LIEU_LEN);
        if (lieuExecution == null) {
            throw logEtLance("lieuExecution manquant", currentId, userEmail);
        }
        r.setLieuExecution(lieuExecution);

        // 7. Organisation
        String nomOrganisation = sanitizeInput(
                request.getParameter("nomOrganisation"), MAX_ORGANISATION_LEN);
        if (nomOrganisation == null) {
            throw logEtLance("nomOrganisation manquant", currentId, userEmail);
        }
        r.setNomOrganisation(nomOrganisation);

        return r;
    }

    private String resoudreTheme(String themeSaisi, List<String> themesDisponibles) {
        if (themeSaisi == null || themesDisponibles == null || themesDisponibles.isEmpty()) {
            return null;
        }
        for (String t : themesDisponibles) {
            if (t.equalsIgnoreCase(themeSaisi)) {
                return t;
            }
        }
        return null;
    }

    /** Lit les cases cochées « technicienIds » (sélection multiple). */
    private List<Integer> extraireTechnicienIds(HttpServletRequest request) {
        Set<Integer> ids = new LinkedHashSet<>();
        String[] valeurs = request.getParameterValues("technicienIds");

        if (valeurs != null) {
            for (String v : valeurs) {
                int id = parseIdSafe(v);
                if (id > 0) {
                    ids.add(id);
                }
                if (ids.size() > MAX_TECHNICIENS_CNT) {
                    throw new IllegalArgumentException(
                            "Trop de techniciens (maximum "
                            + MAX_TECHNICIENS_CNT + ").");
                }
            }
        }
        return new ArrayList<>(ids);
    }

    /** Retourne le fichier envoyé, ou null si la requête n'est pas multipart. */
    private Part lirePart(HttpServletRequest request)
            throws IOException, ServletException {
        String ct = request.getContentType();
        if (ct == null || !ct.toLowerCase(Locale.ROOT).startsWith("multipart/")) {
            return null;
        }
        return request.getPart("fichierActivite");
    }

    private LocalDate parseDateStrict(String raw, String nomChamp) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Format de date invalide pour " + nomChamp
                    + " (attendu AAAA-MM-JJ).");
        }
    }

    private IllegalArgumentException logEtLance(String raison,
                                                int currentId,
                                                String userEmail) {
        String msg = String.format(Locale.ROOT,
                "VALIDATION | id=%d | user=%s | raison=%s",
                currentId, userEmail, raison);
        LOGGER.warning(msg);
        return new IllegalArgumentException(raison);
    }

    // =========================================================
    // EXÉCUTION D'UNE ACTION MÉTIER
    // =========================================================

    @FunctionalInterface
    private interface ActionMetier {
        boolean executer() throws Exception;
    }

    private void executerAction(HttpServletRequest request,
                                HttpServletResponse response,
                                ActionMetier action,
                                String messageSucces,
                                String messageEchec) throws IOException {

        HttpSession session = request.getSession(false);
        String actionParam = request.getParameter("action");
        String idParam     = request.getParameter("id");
        String userEmail   = null;

        if (session != null) {
            Object u = session.getAttribute(SESS_USER);
            if (u instanceof User usr) userEmail = usr.getEmail();
        }

        boolean success;
        try {
            success = action.executer();
        } catch (IllegalArgumentException e) {
            LOGGER.warning(String.format(Locale.ROOT,
                    "ACTION=%s | id=%s | user=%s | VALIDATION REFUSÉE : %s",
                    actionParam, idParam, userEmail, e.getMessage()));
            incrementerEchec(session);
            redirectFail(request, response, safeMessage(e.getMessage()));
            return;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, String.format(Locale.ROOT,
                    "ACTION=%s | id=%s | user=%s | ERREUR SQL",
                    actionParam, idParam, userEmail), e);
            incrementerEchec(session);
            redirectFail(request, response,
                    "Erreur base de données lors du traitement.");
            return;
        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, String.format(Locale.ROOT,
                    "ACTION=%s | id=%s | user=%s | ERREUR MÉTIER",
                    actionParam, idParam, userEmail), t);
            incrementerEchec(session);
            redirectFail(request, response,
                    messageEchec + " : " + safeMessage(t.getMessage()));
            return;
        }

        if (success) {
            resetAttempts(session);
            redirectSuccess(request, response, messageSucces);
        } else {
            incrementerEchec(session);
            redirectFail(request, response, messageEchec);
        }
    }

    // =========================================================
    // AUTHENTIFICATION
    // =========================================================

    private record AuthContext(String userEmail, Acces acces) {}

    private AuthContext requireAuth(HttpServletRequest request,
                                    HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            safeRedirect(request, response,
                    PAGE_LOGIN + "?error=" + encode("Session expirée"));
            return null;
        }

        User user = (User) session.getAttribute(SESS_USER);
        if (user == null || user.getEmail() == null
                || user.getEmail().isBlank()) {
            safeRedirect(request, response,
                    PAGE_LOGIN + "?error=" + encode("Session expirée"));
            return null;
        }

        Acces acces = (Acces) session.getAttribute(SESS_ACCES);
        if (acces == null) {
            try (AccesData accesData = new AccesData()) {
                acces = accesData.read(user.getEmail());
                if (acces != null) {
                    session.setAttribute(SESS_ACCES, acces);
                }
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE,
                        "Erreur chargement permissions", e);
            }
        }
        if (acces == null) {
            safeRedirect(request, response,
                    PAGE_LOGIN + "?error=" + encode("Permissions introuvables"));
            return null;
        }
        return new AuthContext(user.getEmail(), acces);
    }

    private boolean validerCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;

        Object stored = session.getAttribute(SESS_CSRF);
        if (!(stored instanceof String expected) || expected.isBlank()) {
            return false;
        }

        String received = request.getParameter("csrfToken");
        if (received == null || received.isBlank() || received.length() > 128) {
            return false;
        }

        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    // =========================================================
    // ANTI-BRUTE-FORCE
    // =========================================================

    private static final class Attempts {
        int count;
        long lastReset;
    }

    private Attempts getAttempts(HttpSession session) {
        if (session == null) return new Attempts();
        synchronized (session) {
            Object obj = session.getAttribute(SESS_ATTEMPTS);
            if (obj instanceof Attempts a) return a;
            Attempts a = new Attempts();
            a.lastReset = System.currentTimeMillis();
            session.setAttribute(SESS_ATTEMPTS, a);
            return a;
        }
    }

    private boolean estBloqueTemporairement(HttpSession session) {
        if (session == null) return false;
        synchronized (session) {
            Attempts a = getAttempts(session);
            long now = System.currentTimeMillis();
            if (now - a.lastReset > ATTEMPTS_RESET_MS) {
                a.count = 0;
                a.lastReset = now;
                session.setAttribute(SESS_ATTEMPTS, a);
            }
            return a.count >= MAX_ATTEMPTS;
        }
    }

    private void incrementerEchec(HttpSession session) {
        if (session == null) return;
        synchronized (session) {
            Attempts a = getAttempts(session);
            a.count++;
            session.setAttribute(SESS_ATTEMPTS, a);
        }
    }

    private void resetAttempts(HttpSession session) {
        if (session == null) return;
        synchronized (session) {
            Attempts a = new Attempts();
            a.lastReset = System.currentTimeMillis();
            session.setAttribute(SESS_ATTEMPTS, a);
        }
    }

    // =========================================================
    // HEADERS ET REDIRECTIONS
    // =========================================================

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-XSS-Protection", "0");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
        response.setHeader("Permissions-Policy",
                "geolocation=(), microphone=(), camera=()");
        response.setHeader("Cache-Control",
                "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void redirectSuccess(HttpServletRequest request,
                                 HttpServletResponse response,
                                 String message) throws IOException {
        safeRedirect(request, response,
                PAGE_LISTE + "?success=" + encode(message));
    }

    private void redirectFail(HttpServletRequest request,
                              HttpServletResponse response,
                              String message) throws IOException {
        safeRedirect(request, response,
                PAGE_LISTE + "?error=" + encode(message));
    }

    private void safeRedirect(HttpServletRequest request,
                              HttpServletResponse response,
                              String path) throws IOException {
        try {
            if (response.isCommitted()) {
                LOGGER.warning("Redirection impossible : réponse déjà envoyée.");
                return;
            }
            if (path == null || path.isBlank()) path = PAGE_LISTE;
            if (!path.startsWith("/")) path = "/" + path;

            String contextPath = request.getContextPath();
            if (contextPath == null) contextPath = "";

            String destination = response.encodeRedirectURL(contextPath + path);
            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location", destination);
            response.setHeader("Cache-Control",
                    "no-store, no-cache, must-revalidate, private");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);
            response.flushBuffer();
        } catch (IOException | IllegalStateException e) {
            LOGGER.log(Level.SEVERE, "Erreur dans safeRedirect", e);
            if (!response.isCommitted()) {
                response.sendError(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur de redirection.");
            }
        }
    }

    // =========================================================
    // UTILITAIRES
    // =========================================================

    private String sanitizeInput(String s, int maxLen) {
        if (s == null) return null;

        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\t' || (c >= 32 && c != 127)) {
                sb.append(c);
            }
        }

        String clean = sb.toString().trim();
        if (clean.isEmpty()) return null;

        if (clean.length() > maxLen) {
            throw new IllegalArgumentException(
                    "La longueur maximale autorisée est de "
                    + maxLen + " caractères.");
        }
        return clean;
    }

    private String safeParam(String s, int maxLen) {
        return sanitizeInput(s, maxLen);
    }

    private int parseIdSafe(String val) {
        if (val == null || val.isBlank()) return -1;
        try {
            int id = Integer.parseInt(val.trim());
            return (id > 0 && id < Integer.MAX_VALUE) ? id : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private String safeMessage(String msg) {
        if (msg == null || msg.isBlank()) {
            return "Erreur inconnue";
        }
        if (msg.length() > 150) {
            msg = msg.substring(0, 150) + "...";
        }
        String lower = msg.toLowerCase(Locale.ROOT);
        if (lower.contains("sqlexception")
                || lower.contains("jdbc")
                || lower.contains("nullpointerexception")
                || lower.contains("classnotfound")
                || lower.contains("stacktrace")
                || lower.contains("at java.")
                || lower.contains("at com.")
                || lower.contains("caused by:")) {
            return "Erreur technique lors du traitement des données.";
        }
        return msg;
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}