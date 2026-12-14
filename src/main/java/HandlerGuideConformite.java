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
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet(name = "HandlerGuideConformite",
        urlPatterns = {"/admin/guide-conformite",
                       "/admin/guide-conformite/*"})
public class HandlerGuideConformite extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(HandlerGuideConformite.class.getName());
    private static final String SESS_THEME = "themeConfig";
    private static final String MODULE     = "guideconformite";
    private static final String SESS_USER  = "userId";
    private static final String SESS_INST  = "institutionId";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    // ============================================================
    //  THÈME : session d'abord, base de données ensuite, défaut en dernier
    // ============================================================
    private ThemeDefined resolveTheme(HttpServletRequest request, String userId) {
        HttpSession session = request.getSession(false);

        // 1) Thème en session
        if (session != null) {
            Object value = session.getAttribute(SESS_THEME);
            if (value instanceof ThemeConfig cfg) {
                return ThemeDefined.fromThemeConfig(cfg);
            }
        }

        // 2) Thème enregistré en base pour l'utilisateur (mis en cache en session)
        if (userId != null && !userId.isBlank()) {
            try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
                ThemeConfig cfg = new ThemeData(conn, userId).charger();
                if (cfg != null) {
                    if (session != null) session.setAttribute(SESS_THEME, cfg);
                    return ThemeDefined.fromThemeConfig(cfg);
                }
            } catch (Exception e) {
                LOG.log(Level.FINE, "Thème indisponible pour user=" + userId
                        + " → thème par défaut utilisé.", e);
            }
        }

        // 3) Thème par défaut
        return ThemeDefined.parDefaut();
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
            redirectDashboardError(request, response, "Accès non autorisé");
            return;
        }

        String relativePath = relativePath(request);

        try {
            GuideConformiteData dao = new GuideConformiteData(auth.institutionId);

            // ---- /list : affichage avec les trois filtres ----
            if (relativePath.endsWith("/list")) {

                String exerciceFiltre = nettoyerFiltre(request.getParameter("exercice"));
                String entiteFiltre = nettoyerFiltre(request.getParameter("entite"));
                String numeroRequisitionFiltre = nettoyerFiltre(request.getParameter("numeroRequisition"));

                List<GuideConformite> tousLesGuides = dao.findAll();
                List<GuideConformite> guides = new ArrayList<>();

                for (GuideConformite guide : tousLesGuides) {
                    if (guide == null) continue;

                    boolean exerciceCorrespond = correspond(guide.getExerciceFiscal(), exerciceFiltre);
                    boolean entiteCorrespond = correspond(guide.getEntite(), entiteFiltre);
                    boolean requisitionCorrespond = correspond(guide.getNumeroRequisition(), numeroRequisitionFiltre);

                    if (exerciceCorrespond && entiteCorrespond && requisitionCorrespond) {
                        guides.add(guide);
                    }
                }

                List<String> exercices = dao.listerExercices();
                ThemeDefined theme = resolveTheme(request, auth.userId);
                String csrf = getOrCreateCsrfToken(request.getSession(false));

                String html = UIGuideConformite.generateHTML(
                        guides,
                        exercices,
                        exerciceFiltre,
                        entiteFiltre,
                        numeroRequisitionFiltre,
                        auth.acces.hasCreate(MODULE),
                        auth.acces.hasModify(MODULE),
                        auth.acces.hasDelete(MODULE),
                        request.getParameter("error"),
                        request.getParameter("success"),
                        theme,
                        csrf
                );

                sendHtml(response, html);
                return;
            }

            // ---- /print/{id} ----
            if (relativePath.contains("/print/")) {
                String id = lastSegment(relativePath);
                if (id.isBlank()) {
                    response.sendError(400, "Identifiant manquant");
                    return;
                }
                GuideConformite guide = dao.findById(id);
                if (guide == null) {
                    response.sendError(404, "Guide non trouvé");
                    return;
                }

                ThemeDefined theme = resolveTheme(request, auth.userId);   // ✅ thème transmis
                String html = UIFicheConformite.generateHTML(guide, theme);
                sendHtml(response, html);
                return;
            }

            // ---- /edit/{id} — exige MODIFY ----
            if (relativePath.contains("/edit/")) {
                if (!auth.acces.hasModify(MODULE)) {
                    redirectListError(request, response, "Permission refusée");
                    return;
                }
                String id = lastSegment(relativePath);
                if (id.isBlank()) {
                    redirectListError(request, response, "Identifiant manquant");
                    return;
                }
                GuideConformite guide = dao.findById(id);
                if (guide == null) {
                    redirectListError(request, response, "Guide non trouvé");
                    return;
                }

                List<String> exercices = chargerExercices();
                List<Investissement> investissements = chargerInvestissements();
                String csrf = getOrCreateCsrfToken(request.getSession(false));
                ThemeDefined theme = resolveTheme(request, auth.userId);

                String html = UIFormulaireConformite.generateHTML(
                        guide,
                        exercices,
                        investissements,
                        csrf,
                        request.getContextPath(),
                        auth.acces.hasDelete(MODULE),
                        theme
                );
                sendHtml(response, html);
                return;
            }

            // ---- /new — exige CREATE ----
            if (!auth.acces.hasCreate(MODULE)) {
                redirectListError(request, response, "Permission refusée");
                return;
            }

            List<String> exercices = chargerExercices();
            List<Investissement> investissements = chargerInvestissements();
            String csrf = getOrCreateCsrfToken(request.getSession(false));
            ThemeDefined theme = resolveTheme(request, auth.userId);

            String html = UIFormulaireConformite.generateHTML(
                    null,
                    exercices,
                    investissements,
                    csrf,
                    request.getContextPath(),
                    false,
                    theme
            );
            sendHtml(response, html);

        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Erreur SQL GET — user=" + auth.userId
                    + " institution=" + auth.institutionId
                    + " path=" + relativePath, e);
            response.sendError(500, "Erreur interne du serveur");
        }
    }

    // ============================================================
    //  POST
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

        // ✅ Validation CSRF
        if (!validerCsrf(request)) {
            LOG.warning(() -> "CSRF invalide — user=" + auth.userId
                    + " institution=" + auth.institutionId
                    + " path=" + request.getRequestURI());
            response.sendError(403, "Jeton CSRF invalide ou manquant.");
            return;
        }

        String action = request.getParameter("action");
        if (action == null || action.isBlank()) action = "save";

        try {
            GuideConformiteData dao = new GuideConformiteData(auth.institutionId);

            // ---- DELETE ----
          // ---- DELETE ----
if ("delete".equals(action)) {
    if (!auth.acces.hasDelete(MODULE)) {
        redirectListError(request, response, "Permission DELETE refusée");
        return;
    }
    String id = request.getParameter("id");
    if (id == null || id.isBlank()) {
        redirectListError(request, response, "Identifiant manquant");
        return;
    }
    try {
        boolean ok = dao.supprimer(id);
        if (ok) {
            redirectListSuccess(request, response, "Guide supprimé");
        } else {
            LOG.warning(() -> "Suppression : aucune ligne pour id=" + id
                    + " institution=" + auth.institutionId);
            redirectListError(request, response, "Suppression impossible : guide introuvable");
        }
    } catch (SQLException e) {
        LOG.log(Level.SEVERE, "Erreur suppression guide id=" + id, e);
        redirectListError(request, response,
                "Suppression impossible : " + e.getMessage());
    }
    return;
}
            // ---- SAVE / UPDATE ----
            String id = request.getParameter("id");
            boolean modeModification = (id != null && !id.isBlank());

            if (modeModification && !auth.acces.hasModify(MODULE)) {
                redirectListError(request, response, "Permission UPDATE refusée");
                return;
            }
            if (!modeModification && !auth.acces.hasCreate(MODULE)) {
                redirectListError(request, response, "Permission CREATE refusée");
                return;
            }

            GuideConformite guide = new GuideConformite();
            if (modeModification) guide.setId(id);

            String numeroRequisition = request.getParameter("numeroRequisition");
            String projetId = request.getParameter("projetId");
            String entite = MinistereProjetValidation.determinerEntite(
                    numeroRequisition, projetId, "numéro de réquisition");

            guide.setExerciceFiscal(request.getParameter("exerciceFiscal"));
            guide.setNumeroRequisition(numeroRequisition);
            guide.setEntite(entite);
            guide.setBeneficiaire(request.getParameter("beneficiaire"));
            guide.setMatriculeFiscal(request.getParameter("matriculeFiscal"));
            guide.setProjetId(projetId);
            guide.setMotif(request.getParameter("motif"));
            guide.setLibelle(request.getParameter("libelle"));
            guide.setAlinea(parseInt(request.getParameter("alinea"), 460));

            String etapeStr = request.getParameter("etapeId");
            if (etapeStr != null && !etapeStr.isBlank()) {
                guide.setEtapeId(parseInt(etapeStr, 30));
            }
            String typeAut = request.getParameter("typeAutorisation");
            guide.setDemandeSurFacture("FACTURE".equals(typeAut));
            guide.setDemandeSurMarche("MARCHE".equals(typeAut));
            guide.setConclusion(request.getParameter("conclusion"));
            guide.setObservations(request.getParameter("observations"));
            guide.setTechnicienAnalyse(request.getParameter("technicienAnalyse"));
            guide.setMontant(parseLong(request.getParameter("montant"), 0));
            guide.setArticle(parseInt(request.getParameter("article"), 0));
            guide.setNomAlinea(request.getParameter("nomAlinea"));

            List<PieceJustificative> pieces = new ArrayList<>();
            for (PiecesJustificatives.Piece p : PiecesJustificatives.TOUTES_LES_PIECES) {
                PieceJustificative piece = new PieceJustificative(p.code(), p.libelle(), p.type());
                piece.setFourni(request.getParameter("fourni_" + p.code()) != null);
                piece.setConforme(request.getParameter("conforme_" + p.code()) != null);
                piece.setNonConforme(request.getParameter("nonConforme_" + p.code()) != null);
                piece.setSansObjet(request.getParameter("sansObjet_" + p.code()) != null);
                pieces.add(piece);
            }
            guide.setPieces(pieces);

            if (modeModification) {
                dao.modifier(guide);
            } else {
                guide.setId(dao.enregistrer(guide));
            }

            redirectListSuccess(request, response, "Guide enregistré");

        } catch (IllegalArgumentException e) {
            LOG.warning("Enregistrement du guide rejeté — user=" + auth.userId
                    + " : " + e.getMessage());
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Erreur SQL POST — user=" + auth.userId
                    + " institution=" + auth.institutionId
                    + " action=" + action, e);
            redirectListError(request, response, "Erreur interne lors de l'enregistrement");
        }
    }

    // ============================================================
    //  FILTRES
    // ============================================================
    private String nettoyerFiltre(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    private boolean correspond(String valeur, String filtre) {
        if (filtre == null || filtre.isBlank()) return true;
        if (valeur == null || valeur.isBlank()) return false;
        return valeur.trim().equalsIgnoreCase(filtre.trim());
    }

    // ============================================================
    //  AUTHENTIFICATION
    // ============================================================
    private static final class AuthContext {
        final String userId;
        final String institutionId;
        final Acces  acces;
        AuthContext(String u, String i, Acces a) { userId = u; institutionId = i; acces = a; }
    }

    private AuthContext requireAuth(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectLogin(request, response, "Session expirée");
            return null;
        }

        String institutionId = (String) session.getAttribute(SESS_INST);
        String userId        = (String) session.getAttribute(SESS_USER);

        if (institutionId == null || institutionId.isBlank()
                || userId == null || userId.isBlank()) {
            redirectLogin(request, response, "Session expirée");
            return null;
        }

        try {
            Acces acces = (Acces) session.getAttribute(SESS_ACCES);
            if (acces == null) {
                try (AccesData accesData = new AccesData()) {
                    acces = accesData.read(userId);
                }
                if (acces != null) session.setAttribute(SESS_ACCES, acces);
            }
            if (acces == null) {
                redirectDashboardError(request, response, "Permissions non trouvées");
                return null;
            }
            return new AuthContext(userId, institutionId, acces);

        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Erreur chargement permissions — user=" + userId, e);
            redirectDashboardError(request, response, "Permissions non trouvées");
            return null;
        }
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
    //  CHARGEMENTS
    // ============================================================
    private List<String> chargerExercices() {
        try {
            return new InvestissementData().getDistinctExercices();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur chargement exercices", e);
            return new ArrayList<>();
        }
    }

    private List<Investissement> chargerInvestissements() {
        try {
            return new InvestissementData().findAll();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur chargement investissements", e);
            return new ArrayList<>();
        }
    }

    // ============================================================
    //  UTILITAIRES
    // ============================================================
    private String relativePath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String ctx  = request.getContextPath();
        return path.substring(ctx.length());
    }

    private String lastSegment(String relativePath) {
        String p = relativePath;
        while (p.endsWith("/") && p.length() > 1) p = p.substring(0, p.length() - 1);
        int idx = p.lastIndexOf('/');
        return idx >= 0 ? p.substring(idx + 1) : p;
    }

    private void redirectLogin(HttpServletRequest request, HttpServletResponse response,
                               String message) throws IOException {
        response.sendRedirect(request.getContextPath()
                + "/login?error=" + encoder(message));
    }

    private void redirectDashboardError(HttpServletRequest request, HttpServletResponse response,
                                        String message) throws IOException {
        response.sendRedirect(request.getContextPath()
                + "/dashboard?error=" + encoder(message));
    }

    private void redirectListError(HttpServletRequest request, HttpServletResponse response,
                                   String message) throws IOException {
        response.sendRedirect(request.getContextPath()
                + "/admin/guide-conformite/list?error=" + encoder(message));
    }

    private void redirectListSuccess(HttpServletRequest request, HttpServletResponse response,
                                     String message) throws IOException {
        response.sendRedirect(request.getContextPath()
                + "/admin/guide-conformite/list?success=" + encoder(message));
    }

    private String encoder(String message) {
        return message == null ? "" : URLEncoder.encode(message, StandardCharsets.UTF_8);
    }

    private int parseInt(String s, int defaut) {
        if (s == null || s.isBlank()) return defaut;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return defaut; }
    }

    private long parseLong(String s, long defaut) {
        if (s == null || s.isBlank()) return defaut;
        try { return Long.parseLong(s.trim()); } catch (NumberFormatException e) { return defaut; }
    }

    private void sendHtml(HttpServletResponse response, String html) throws IOException {
        response.setContentType("text/html; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {
            out.print(html);
        }
    }
}