import java.io.IOException;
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
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Handler du module "Dossiers techniques" (techniciendossiers).
 */
@WebServlet(name = "HandlerTechnicienDossiers",
        urlPatterns = {"/ui-technicien-dossiers", "/technicien-dossiers"})
public class HandlerTechnicienDossiers extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(HandlerTechnicienDossiers.class.getName());

    private static final String MODULE     = "techniciendossiers";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    private final TechnicienDossiersManager manager = new TechnicienDossiersManager();

    public static final int PERMISSION_READ   = 1;
    public static final int PERMISSION_CREATE = 2;
    public static final int PERMISSION_MODIFY = 4;
    public static final int PERMISSION_DELETE = 8;

    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ HandlerTechnicienDossiers initialisé");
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
            redirectAccesRefuse(request, response);
            return;
        }

        String action = request.getParameter("action");
        String idParam = request.getParameter("id");

        if ("delete".equals(action)) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                    "La suppression doit être effectuée via POST.");
            return;
        }

        boolean isEdit = "edit".equals(action) && idParam != null && !idParam.isBlank();

        if (isEdit && !auth.acces.hasModify(MODULE)) {
            redirectListError(request, response, "Droit de modification requis.");
            return;
        }
        if (!isEdit && !auth.acces.hasCreate(MODULE)) {
            redirectListError(request, response, "Droit de création requis.");
            return;
        }

        TechnicienDossiers dossier = null;
        if (isEdit) {
            try {
                int id = Integer.parseInt(idParam);
                dossier = manager.trouverParId(id);
                if (dossier == null) {
                    LOGGER.warning(() -> "Dossier introuvable id=" + id);
                }
            } catch (NumberFormatException e) {
                LOGGER.log(Level.WARNING, "ID invalide : " + idParam, e);
                redirectListError(request, response, "Identifiant invalide.");
                return;
            }
        }
        final TechnicienDossiers safeDossier = (dossier != null) ? dossier : new TechnicienDossiers();

        String csrf = getOrCreateCsrfToken(request.getSession(false));

        // ✅ Thème admin (cache 60s, fallback resolver)
        ThemeDefined theme = chargerTheme(request);

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {
            printFormulaire(out, request.getContextPath(), isEdit, safeDossier, csrf, theme);
        }
    }

    // ============================================================
    //  POST (inchangé)
    // ============================================================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        AuthContext auth = requireAuth(request, response);
        if (auth == null) return;

        if (!auth.acces.isAccesConnexion() || !auth.acces.hasRead(MODULE)) {
            redirectAccesRefuse(request, response);
            return;
        }

        if (!validerCsrf(request)) {
            LOGGER.warning(() -> "CSRF invalide — user=" + auth.userEmail
                    + " action=" + request.getParameter("action"));
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Jeton CSRF invalide ou manquant.");
            return;
        }

        String action = request.getParameter("action");
        if (action == null || action.isBlank()) {
            redirectListError(request, response, "Action inconnue.");
            return;
        }

        switch (action) {
            case "add"    -> handleAdd(request, response, auth);
            case "update" -> handleUpdate(request, response, auth);
            case "delete" -> handleDelete(request, response, auth);
            default -> {
                LOGGER.log(Level.WARNING, "Action inconnue : {0}", action);
                redirectListError(request, response, "Action inconnue.");
            }
        }
    }

    // ============================================================
    //  HANDLERS POST (inchangés)
    // ============================================================
    private void handleAdd(HttpServletRequest request, HttpServletResponse response,
                           AuthContext auth) throws IOException {

        if (!auth.acces.hasCreate(MODULE)) {
            redirectListError(request, response, "Droit de création requis.");
            return;
        }

        TechnicienDossiers dossier = extractDossier(request);
        if (dossier == null) {
            redirectListError(request, response, "Données invalides.");
            return;
        }
        dossier.setId(0);

        boolean success = manager.enregistrer(dossier);
        if (success) {
            redirectListSuccess(request, response, "Dossier ajouté.");
        } else {
            redirectListError(request, response, "Échec de l'insertion.");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response,
                              AuthContext auth) throws IOException {

        if (!auth.acces.hasModify(MODULE)) {
            redirectListError(request, response, "Droit de modification requis.");
            return;
        }

        int id = parseIntOrMinus(request.getParameter("id"));
        if (id < 0) {
            redirectListError(request, response, "Identifiant invalide.");
            return;
        }

        TechnicienDossiers dossier = extractDossier(request);
        if (dossier == null) {
            redirectListError(request, response, "Données invalides.");
            return;
        }
        dossier.setId(id);

        boolean success = manager.enregistrer(dossier);
        if (success) {
            redirectListSuccess(request, response, "Dossier modifié.");
        } else {
            redirectListError(request, response, "Échec de la mise à jour.");
        }
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response,
                              AuthContext auth) throws IOException {

        if (!auth.acces.hasDelete(MODULE)) {
            redirectListError(request, response, "Droit de suppression requis.");
            return;
        }

        int id = parseIntOrMinus(request.getParameter("id"));
        if (id < 0) {
            redirectListError(request, response, "Identifiant invalide.");
            return;
        }

        boolean success = manager.supprimer(id);
        if (success) {
            redirectListSuccess(request, response, "Dossier supprimé.");
        } else {
            redirectListError(request, response, "Échec de la suppression.");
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
            return ThemeCache.charger(conn, userEmail);   // ← clé = email
        } catch (SQLException e) {
            // fallback ci-dessous
        }
    }
    return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
}

    // ============================================================
    //  AUTH & CSRF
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
                LOGGER.log(Level.SEVERE, "Erreur chargement permissions", e);
            }
        }
        if (acces == null) {
            redirectLogin(request, response, "Permissions non trouvées");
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
    //  RENDU FORMULAIRE
    // ============================================================
    private void printFormulaire(PrintWriter out, String ctx, boolean isEdit,
                                 TechnicienDossiers d, String csrf, ThemeDefined theme) {

        String titre = isEdit ? "Modifier le dossier" : "Nouveau dossier technique";

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        out.println("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        out.println("<title>" + esc(titre) + "</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");

        printStyles(out, theme);

        out.println("</head><body>");
        out.println("<div class=\"container\">");
        out.println("<h1>" + esc(titre) + "</h1>");
        out.println("<p class=\"subtitle\">Renseignez les informations du dossier et les alinéas associés.</p>");

        out.println("<form method=\"post\" action=\"" + esc(ctx) + "/ui-technicien-dossiers\">");
        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + esc(csrf) + "\">");
        if (isEdit) {
            out.println("<input type=\"hidden\" name=\"action\" value=\"update\">");
            out.println("<input type=\"hidden\" name=\"id\" value=\"" + d.getId() + "\">");
        } else {
            out.println("<input type=\"hidden\" name=\"action\" value=\"add\">");
        }

        // ---- Section 1 : Identité ----
        out.println("<fieldset><legend>1. Identité du technicien</legend>");
        out.println("<div class=\"form-grid\">");
        champ(out, "nomTechnicien",        "Nom *",            d.getNomTechnicien(),      true);
        champ(out, "prenomTechnicien",     "Prénom *",         d.getPrenomTechnicien(),   true);
        champ(out, "mailTechnicien",       "Email *",          d.getMailTechnicien(),     true, "email");
        champ(out, "projetId",             "Projet ID *",      d.getProjetId(),           true);
        out.println("</div></fieldset>");

        // ---- Section 2 : Administratif ----
        out.println("<fieldset><legend>2. Informations administratives</legend>");
        out.println("<div class=\"form-grid\">");
        champ(out, "dateReception",     "Date réception",    d.getDateReception(),     false, "text", "ex: 2025-01-15");
        champ(out, "dateTraitement",    "Date traitement",   d.getDateTraitement(),    false, "text", "ex: 2025-01-20");
        champ(out, "coutTotalProjet",   "Coût total projet", d.getCoutTotalProjet(),   false);
        champ(out, "dateDemarrage",     "Date démarrage",    d.getDateDemarrage(),     false, "text", "ex: 2025-02-01");
        champ(out, "exerciceFiscal",    "Exercice fiscal",   d.getExerciceFiscal(),    false, "text", "ex: 2025-2026");
        champ(out, "numeroRequisition", "N° Réquisition",    d.getNumeroRequisition(), false);
        out.println("</div></fieldset>");

        // ---- Section 3 : Références ----
        out.println("<fieldset><legend>3. Références</legend>");
        out.println("<div class=\"form-grid\">");
        champ(out, "beneficiaire",     "Bénéficiaire",      d.getBeneficiaire(),     false);
        champ(out, "reference",        "Référence",         d.getReference(),        false);
        champ(out, "phaseTraitement",  "Phase traitement",  d.getPhaseTraitement(),  false);
        out.println("</div></fieldset>");

        // ---- Section 4 : Documents ----
        out.println("<fieldset><legend>4. Documents et remarques</legend>");
        out.println("<div class=\"form-grid\">");
        champ(out, "documentsSoumis", "Documents soumis", d.getDocumentsSoumis(), false, "text", null, "span-2");
        champ(out, "remarque",        "Remarque",         d.getRemarque(),        false, "text", null, "span-2");
        out.println("</div></fieldset>");

        // ---- Section 5 : Alinéas ----
        out.println("<fieldset><legend>5. Alinéas et montants</legend>");
        out.println("<div class=\"form-grid\">");
        out.println("<div class=\"form-group span-3\">");
        out.println("<label>Liste des alinéas (format: idAlinea:montant, séparés par virgule)</label>");
        out.println("<input type=\"text\" name=\"alineas\" value=\""
                + esc(serializeAlineas(d)) + "\" placeholder=\"ex: 101:50000, 102:30000\">");
        out.println("</div></div></fieldset>");

        // ---- Actions ----
        out.println("<div class=\"form-actions\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-technicien-dossiers/list\" class=\"btn btn-secondary\">Annuler</a>");
        out.println("<button type=\"submit\" class=\"btn btn-primary\">"
                + (isEdit ? "Mettre à jour" : "Enregistrer") + "</button>");
        out.println("</div>");
        out.println("</form>");
        out.println("</div></body></html>");
    }

    // ============================================================
    //  HELPERS DE CHAMP (inchangés)
    // ============================================================
    private void champ(PrintWriter out, String name, String label, String value,
                       boolean required) {
        champ(out, name, label, value, required, "text", null, null);
    }

    private void champ(PrintWriter out, String name, String label, String value,
                       boolean required, String type) {
        champ(out, name, label, value, required, type, null, null);
    }

    private void champ(PrintWriter out, String name, String label, String value,
                       boolean required, String type, String placeholder) {
        champ(out, name, label, value, required, type, placeholder, null);
    }

    private void champ(PrintWriter out, String name, String label, String value,
                       boolean required, String type, String placeholder, String extraClass) {
        if (type == null) type = "text";
        out.println("<div class=\"form-group" + (extraClass != null ? " " + extraClass : "") + "\">");
        out.println("<label>" + esc(label) + "</label>");
        out.println("<input type=\"" + esc(type) + "\" name=\"" + esc(name) + "\" "
                + "value=\"" + esc(safeStr(value)) + "\""
                + (required ? " required" : "")
                + (placeholder != null ? " placeholder=\"" + esc(placeholder) + "\"" : "")
                + ">");
        out.println("</div>");
    }

    private String serializeAlineas(TechnicienDossiers d) {
        if (d == null) return "";
        List<TechnicienDossiers.Alinea> alineas = d.getAlineas();
        if (alineas == null || alineas.isEmpty()) return "";

        StringBuilder sb = new StringBuilder();
        for (TechnicienDossiers.Alinea a : alineas) {
            if (a == null) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(a.getAlineaId()).append(":").append(a.getMontantSollicite());
        }
        return sb.toString();
    }

    // ============================================================
    //  EXTRACTION (inchangé)
    // ============================================================
    private TechnicienDossiers extractDossier(HttpServletRequest request) {
        String nom    = trim(request.getParameter("nomTechnicien"));
        String prenom = trim(request.getParameter("prenomTechnicien"));
        String mail   = trim(request.getParameter("mailTechnicien"));
        String projet = trim(request.getParameter("projetId"));

        if (nom == null || prenom == null || mail == null || projet == null) {
            return null;
        }

        TechnicienDossiers d = new TechnicienDossiers();
        d.setNomTechnicien(nom);
        d.setPrenomTechnicien(prenom);
        d.setMailTechnicien(mail);
        d.setProjetId(projet);
        d.setDateReception(trim(request.getParameter("dateReception")));
        d.setDateTraitement(trim(request.getParameter("dateTraitement")));
        d.setCoutTotalProjet(trim(request.getParameter("coutTotalProjet")));
        d.setDateDemarrage(trim(request.getParameter("dateDemarrage")));
        d.setExerciceFiscal(trim(request.getParameter("exerciceFiscal")));
        d.setNumeroRequisition(trim(request.getParameter("numeroRequisition")));
        d.setBeneficiaire(trim(request.getParameter("beneficiaire")));
        d.setReference(trim(request.getParameter("reference")));
        d.setPhaseTraitement(trim(request.getParameter("phaseTraitement")));
        d.setDocumentsSoumis(trim(request.getParameter("documentsSoumis")));
        d.setRemarque(trim(request.getParameter("remarque")));

        String alineasParam = request.getParameter("alineas");
        if (alineasParam != null && !alineasParam.isBlank()) {
            for (String part : alineasParam.split(",")) {
                String[] kv = part.trim().split(":");
                if (kv.length != 2) continue;
                try {
                    int  idAlinea = Integer.parseInt(kv[0].trim());
                    long montant  = Long.parseLong(kv[1].trim());
                    d.ajouterAlinea(idAlinea, montant);
                } catch (NumberFormatException ignored) { }
            }
        }

        return d;
    }

    // ============================================================
    //  UTILITAIRES (inchangés)
    // ============================================================
    private void redirectLogin(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/login?error=" + encode(msg));
    }

    private void redirectAccesRefuse(HttpServletRequest req, HttpServletResponse res)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/dashboard?error=" + encode("Accès refusé"));
    }

    private void redirectListError(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/ui-technicien-dossiers?error=" + encode(msg));
    }

    private void redirectListSuccess(HttpServletRequest req, HttpServletResponse res, String msg)
            throws IOException {
        res.sendRedirect(req.getContextPath() + "/ui-technicien-dossiers?success=" + encode(msg));
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private int parseIntOrMinus(String s) {
        if (s == null || s.isBlank()) return -1;
        try { return Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    private String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safeStr(String s) { return s == null ? "" : s; }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // ============================================================
    //  STYLES — 100 % pilotés par le thème admin
    // ============================================================
    private void printStyles(PrintWriter out, ThemeDefined theme) {

        // Halo / ombres calculés depuis la couleur primaire admin
        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        out.println("<style>");

        // 1) Variables --color-* générées par le thème admin
        out.println(theme.toCss());

        // 2) Alias historiques + ombres dérivées (aucune couleur en dur)
        out.println(":root {");
        out.println("  --blue-deep:    var(--color-primary-hover);");
        out.println("  --bg-gentle:    var(--color-background-alt);");
        out.println("  --white:        var(--color-surface);");
        out.println("  --border-color: var(--color-border);");
        out.println("  --text-dark:    var(--color-text-primary);");
        out.println("  --text-muted:   var(--color-text-secondary);");
        out.println("  --bg-soft:      var(--color-surface-alt);");
        out.println("  --primary-glow-light:  0 0 0 3px rgba(" + primaryRgb + ", 0.08);");
        out.println("  --container-shadow:    0 8px 30px rgba(" + primaryRgb + ", 0.06);");
        out.println("  --button-shadow:       0 4px 12px rgba(" + primaryRgb + ", 0.20);");
        out.println("  --button-shadow-hover: 0 6px 18px rgba(" + primaryRgb + ", 0.30);");
        out.println("}");

        // 3) Reset & layout
        out.println("* { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', 'Segoe UI', sans-serif; }");
        out.println("body { background-color: var(--bg-gentle); color: var(--text-dark); "
                + "padding: 30px 15px; display: flex; justify-content: center; "
                + "align-items: flex-start; min-height: 100vh; }");
        out.println(".container { max-width: 1100px; width: 100%; background: var(--white); "
                + "border-radius: 24px; padding: 35px 40px; box-shadow: var(--container-shadow); "
                + "border: 1px solid var(--border-color); }");
        out.println("h1 { font-size: 26px; font-weight: 700; color: var(--blue-deep); "
                + "margin-bottom: 8px; text-align: center; }");
        out.println(".subtitle { color: var(--text-muted); margin-bottom: 30px; "
                + "font-size: 15px; text-align: center; }");

        // 4) Fieldsets
        out.println("fieldset { border: 1px solid var(--border-color); border-radius: 16px; "
                + "padding: 24px 28px; margin-bottom: 24px; background: var(--bg-soft); }");
        out.println("legend { font-weight: 600; color: var(--blue-deep); "
                + "padding: 0 12px; font-size: 16px; }");

        // 5) Grille formulaire
        out.println(".form-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px 18px; }");
        out.println(".form-group { display: flex; flex-direction: column; gap: 5px; }");
        out.println(".form-group.span-2 { grid-column: span 2; }");
        out.println(".form-group.span-3 { grid-column: span 3; }");
        out.println(".form-group label { font-weight: 500; font-size: 13px; color: var(--blue-deep); }");
        out.println(".form-group input, .form-group select { padding: 10px 14px; "
                + "border: 1px solid var(--border-color); border-radius: 10px; "
                + "font-size: 14px; background: var(--white); color: var(--text-dark); width: 100%; }");
        out.println(".form-group input:focus, .form-group select:focus { outline: none; "
                + "border-color: var(--blue-deep); box-shadow: var(--primary-glow-light); }");

        // 6) Boutons
        out.println(".form-actions { margin-top: 28px; display: flex; justify-content: center; "
                + "gap: 16px; flex-wrap: wrap; }");
        out.println(".btn { padding: 12px 28px; border: none; border-radius: 12px; "
                + "font-weight: 600; cursor: pointer; text-decoration: none; "
                + "font-size: 14px; transition: all 0.2s; }");
        out.println(".btn-primary { background: linear-gradient(135deg, "
                + "var(--color-primary), var(--color-primary-hover)); "
                + "color: var(--color-text-on-primary); box-shadow: var(--button-shadow); }");
        out.println(".btn-primary:hover { transform: translateY(-2px); "
                + "box-shadow: var(--button-shadow-hover); }");
        out.println(".btn-secondary { background: var(--bg-soft); color: var(--text-dark); }");
        out.println(".btn-secondary:hover { background: var(--color-surface-hover); }");

        // 7) Responsive
        out.println("@media (max-width: 768px) { "
                + ".container { padding: 20px; } "
                + ".form-grid { grid-template-columns: 1fr; } "
                + ".form-group.span-2, .form-group.span-3 { grid-column: 1; } }");

        out.println("</style>");
    }
}