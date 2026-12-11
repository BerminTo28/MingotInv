import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-form-investissement")
public class UIFormulaireInvestissement extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIFormulaireInvestissement.class.getName());

    private static final String MODULE     = "investissements";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";
    private static final String SESS_THEME = "currentTheme";

    private static final String CACHE_CONTROL =
            "no-store, no-cache, must-revalidate, private";

    private static final SecureRandom RNG = new SecureRandom();

    private final InvestissementService projetService = new InvestissementService();
    private final BailleurData bailleurData = BailleurData.getInstance();
    private final NomProjetData nomProjetData = new NomProjetData();

    // ============================================================
    // GET
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.fine("UIFormulaireInvestissement.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");

            // 1. AJAX en priorité
            String ajax = sanitizeInput(request.getParameter("ajax"), 16);
            if ("projet".equals(ajax)) {
                traiterAjax(request, response);
                return;
            }

            // 2. Contrôle de session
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
                    || !currentAcces.hasRead(MODULE)) {
                response.sendRedirect(request.getContextPath()
                        + "/?error=" + encode("Accès refusé"));
                return;
            }

            // 3. Action et identifiant
            String action  = sanitizeInput(request.getParameter("action"), 32);
            String idParam = sanitizeInput(request.getParameter("id"), 16);

            boolean isEdit = "edit".equals(action)
                    && idParam != null && !idParam.isBlank();

            if (isEdit && !currentAcces.hasModify(MODULE)) {
                redirigerListe(request, response, "Droit de modification requis");
                return;
            }
            if (!isEdit && !currentAcces.hasCreate(MODULE)) {
                redirigerListe(request, response, "Droit de création requis");
                return;
            }

            // 4. Données
            Investissement projet = null;
            long coutProjet = 0L;
            boolean projetExisteInitial = false;
            List<ActiviteMontant> activites = new ArrayList<>();
            String nomProjet = "";

            // 5. Chargement en mode modification
            if (isEdit) {
                int id = parseIdSafe(idParam);
                if (id <= 0) {
                    redirigerListe(request, response, "ID invalide");
                    return;
                }

                try {
                    projet = projetService.trouverParId(id);
                } catch (RuntimeException e) {
                    LOGGER.log(Level.SEVERE,
                            "Erreur chargement investissement id=" + id, e);
                    redirigerListe(request, response,
                            "Erreur de chargement du projet");
                    return;
                }

                if (projet == null) {
                    redirigerListe(request, response, "Projet introuvable");
                    return;
                }

                String pid = UIFormulaireInvestissementVue
                        .safe(projet.getProjetId()).trim();

                if (!pid.isEmpty()) {
                    try {
                        ActiviteData activiteData = new ActiviteData();
                        List<ActiviteMontant> liste =
                                activiteData.listerParProjet(pid);
                        if (liste != null) {
                            activites = liste;
                        }
                        coutProjet = activiteData.calculerMontantTotal(pid);
                        projetExisteInitial =
                                !activites.isEmpty() || coutProjet > 0;
                    } catch (Exception e) {
                        LOGGER.log(Level.WARNING,
                                "Impossible de charger les activités du projet "
                                        + pid, e);
                    }

                    try {
                        NomProjet np = nomProjetData.findById(pid);
                        if (np != null && np.getNomProjet() != null) {
                            nomProjet = np.getNomProjet().trim();
                        }
                    } catch (SQLException e) {
                        LOGGER.log(Level.WARNING,
                                "Impossible de charger le nom du projet " + pid, e);
                    }
                }
            } else {
                // En création : projetNomYear sera saisi manuellement par l'utilisateur
            }

            // 6. Bailleurs
            List<Bailleurs> tousLesBailleurs = new ArrayList<>();
            try {
                List<Bailleurs> liste = bailleurData.listerTous();
                if (liste != null) {
                    tousLesBailleurs = liste;
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "Impossible de charger la liste des bailleurs", e);
            }

            // 7. Préparation
            Investissement p = projet != null ? projet : new Investissement();
            String csrf    = getOrCreateCsrfToken(session);
            String success = trimOrNull(request.getParameter("success"));
            String error   = trimOrNull(request.getParameter("error"));
            ThemeDefined theme = resolveTheme(session, currentUser);

            // 8. En-têtes
            response.setContentType("text/html;charset=UTF-8");
            response.setHeader("Cache-Control", CACHE_CONTROL);
            response.setHeader("Pragma", "no-cache");
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("X-Frame-Options", "SAMEORIGIN");
            response.setDateHeader("Expires", 0);

            // 9. Affichage
            try (PrintWriter out = response.getWriter()) {
                UIFormulaireInvestissementVue.rendrePage(
                        out, request, isEdit, p, coutProjet,
                        projetExisteInitial, tousLesBailleurs, activites,
                        nomProjet, csrf, success, error, theme);
            }

            LOGGER.fine("UIFormulaireInvestissement.doGet() END");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur dans UIFormulaireInvestissement.doGet()", e);
            if (!response.isCommitted()) {
                response.sendError(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur interne");
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                "Utiliser POST vers /ajouter");
    }

    // ============================================================
    // AJAX
    // ============================================================
    private void traiterAjax(HttpServletRequest request,
                             HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            envoyerErreurAjax(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Session expirée. Veuillez vous reconnecter.");
            return;
        }

        User user = (User) session.getAttribute(SESS_USER);
        Acces acces = (Acces) session.getAttribute(SESS_ACCES);

        if (user == null || acces == null || !acces.isAccesConnexion()) {
            envoyerErreurAjax(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Session utilisateur invalide.");
            return;
        }

        if (!acces.hasRead(MODULE)
                || (!acces.hasCreate(MODULE) && !acces.hasModify(MODULE))) {
            envoyerErreurAjax(response, HttpServletResponse.SC_FORBIDDEN,
                    "Droits insuffisants pour vérifier ce projet.");
            return;
        }

        handleAjaxProjet(request, response);
    }

    private void handleAjaxProjet(HttpServletRequest request,
                                  HttpServletResponse response)
            throws IOException {

        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", CACHE_CONTROL);
        response.setHeader("X-Content-Type-Options", "nosniff");

        String projetId = request.getParameter("projetId");
        if (projetId != null) {
            projetId = projetId.trim();
        }

        if (projetId == null || projetId.isEmpty()
                || !projetId.matches("[0-9]{11}")) {

            writeJson(response,
                    "{\"success\":true,"
                    + "\"exists\":false,"
                    + "\"bailleursDisponibles\":false,"
                    + "\"coutProjet\":0,"
                    + "\"nomProjet\":\"\","
                    + "\"bailleurs\":[],"
                    + "\"activites\":[],"
                    + "\"incomplete\":true}");
            return;
        }

        try {
            ActiviteData activiteData = new ActiviteData();
            List<ActiviteMontant> activites =
                    activiteData.listerParProjet(projetId);

            if (activites == null) {
                activites = new ArrayList<>();
            }

            long coutProjet = activiteData.calculerMontantTotal(projetId);
            boolean projetExiste = true;

            String nomProjet = "";
            try {
                NomProjet np = nomProjetData.findById(projetId);
                if (np != null && np.getNomProjet() != null) {
                    nomProjet = np.getNomProjet().trim();
                }
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING,
                        "Nom projet introuvable pour " + projetId, e);
            }

            Map<String, String> bailleurs =
                    UIFormulaireInvestissementVue.dedoublonnerBailleurs(
                            bailleurData.listerTous());

            if (bailleurs == null) {
                bailleurs = new java.util.LinkedHashMap<>();
            }

            StringBuilder json = new StringBuilder(2048);

            json.append("{\"success\":true,");
            json.append("\"exists\":").append(projetExiste).append(',');
            json.append("\"bailleursDisponibles\":")
                    .append(!bailleurs.isEmpty()).append(',');
            json.append("\"coutProjet\":").append(coutProjet).append(',');
            json.append("\"nomProjet\":\"")
                    .append(UIFormulaireInvestissementScript
                            .escJson(nomProjet))
                    .append("\",");

            // Bailleurs
            json.append("\"bailleurs\":[");
            boolean first = true;
            for (Map.Entry<String, String> e : bailleurs.entrySet()) {
                if (!first) {
                    json.append(',');
                }
                json.append("{\"sigle\":\"")
                        .append(UIFormulaireInvestissementScript
                                .escJson(e.getKey()))
                        .append("\",\"nom\":\"")
                        .append(UIFormulaireInvestissementScript
                                .escJson(e.getValue()))
                        .append("\"}");
                first = false;
            }
            json.append("],");

            // Activités
            json.append("\"activites\":[");
            first = true;
            for (ActiviteMontant a : activites) {
                if (a == null) {
                    continue;
                }
                String nom = UIFormulaireInvestissementVue
                        .safe(a.getNom()).trim();
                if (nom.isEmpty()) {
                    continue;
                }
                if (!first) {
                    json.append(',');
                }
                json.append("{\"id\":\"")
                        .append(a.getId())
                        .append("\",\"nom\":\"")
                        .append(UIFormulaireInvestissementScript.escJson(nom))
                        .append("\",\"montant\":")
                        .append(a.getMontant())
                        .append('}');
                first = false;
            }
            json.append("]}");

            writeJson(response, json.toString());

            LOGGER.fine("AJAX investissement : projet valide " + projetId);

        } catch (IllegalArgumentException e) {
            LOGGER.fine("Projet inexistant ou invalide : " + projetId
                    + " - " + e.getMessage());

            writeJson(response,
                    "{\"success\":true,"
                    + "\"exists\":false,"
                    + "\"bailleursDisponibles\":false,"
                    + "\"coutProjet\":0,"
                    + "\"nomProjet\":\"\","
                    + "\"bailleurs\":[],"
                    + "\"activites\":[],"
                    + "\"error\":\"Projet introuvable. Vérifiez son identifiant.\"}");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur technique AJAX pour projetId=" + projetId, e);

            envoyerErreurAjax(response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de récupérer les informations du projet.");
        }
    }

    private void writeJson(HttpServletResponse response, String json)
            throws IOException {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json);
    }

    private void envoyerErreurAjax(HttpServletResponse response,
                                   int statut, String message)
            throws IOException {
        response.setStatus(statut);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", CACHE_CONTROL);
        response.setHeader("X-Content-Type-Options", "nosniff");

        response.getWriter().write("{"
                + "\"success\":false,\"exists\":false,"
                + "\"bailleursDisponibles\":false,\"coutProjet\":0,"
                + "\"nomProjet\":\"\","
                + "\"bailleurs\":[],\"activites\":[],"
                + "\"error\":\"" + UIFormulaireInvestissementScript.escJson(message)
                + "\"}");
    }

    // ============================================================
    // THÈME
    // ============================================================
    private static ThemeDefined resolveTheme(HttpSession session, User user) {
        if (session != null) {
            Object cached = session.getAttribute(SESS_THEME);
            if (cached instanceof ThemeDefined td) return td;
        }
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance()
                .getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            ThemeDefined theme = ThemeDefined.fromThemeConfig(cfg);
            if (session != null) session.setAttribute(SESS_THEME, theme);
            return theme;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "Thème indisponible pour " + user.getEmail()
                    + " → thème par défaut", e);
            return ThemeDefined.parDefaut();
        }
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================
    private void redirigerListe(HttpServletRequest request,
                                HttpServletResponse response,
                                String message) throws IOException {
        response.sendRedirect(request.getContextPath()
                + "/ui-investissements?error=" + encode(message));
    }

    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) return s;
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    private String sanitizeInput(String s, int maxLen) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\t' || (c >= 32 && c != 127)) sb.append(c);
        }
        String clean = sb.toString().trim();
        if (clean.isEmpty()) return null;
        if (clean.length() > maxLen) clean = clean.substring(0, maxLen);
        return clean;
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

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
