import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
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

@WebServlet("/ui-messagerie")
public class UIMessagerie extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIMessagerie.class.getName());

    private static final String MODULE     = "messagerie";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_LEN_MESSAGE = 500;

    private static final DateTimeFormatter FMT_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final MessagerieData messagerieData = new MessagerieData();
    private final UserData userData = new UserData();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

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

        String success = decodeMessage(request.getParameter("success"));
        String error   = decodeMessage(request.getParameter("error"));

        String onglet = trimOrNull(request.getParameter("onglet"));
        if (onglet == null) onglet = "recus";

        String filtre = trimOrNull(request.getParameter("filtre"));
        String recherche = trimOrNull(request.getParameter("q"));

        List<Messagerie> messages;
        try {
            if ("envoyes".equalsIgnoreCase(onglet)) {
                messages = messagerieData.findByExpediteur(currentUser.getEmail());
            } else if ("publics".equalsIgnoreCase(onglet)) {
                messages = messagerieData.findByPublic(true);
            } else {
                messages = messagerieData.findByDestinataire(currentUser.getEmail());
            }

            if (recherche != null) {
                List<Messagerie> filtres = new ArrayList<>();
                String q = recherche.toLowerCase();
                for (Messagerie m : messages) {
                    if (m.getObjet() != null && m.getObjet().toLowerCase().contains(q)) {
                        filtres.add(m);
                    } else if (m.getCorps() != null && m.getCorps().toLowerCase().contains(q)) {
                        filtres.add(m);
                    } else if (m.getExpediteur() != null
                            && m.getExpediteur().toLowerCase().contains(q)) {
                        filtres.add(m);
                    }
                }
                messages = filtres;
            }

            if ("nonLus".equalsIgnoreCase(filtre)) {
                List<Messagerie> filtres = new ArrayList<>();
                for (Messagerie m : messages) {
                    if (!m.isLu()) filtres.add(m);
                }
                messages = filtres;
            }
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur chargement messages", e);
            messages = new ArrayList<>();
            error = "Erreur lors du chargement des messages.";
        }

        int nbNonLus = 0;
        try {
            nbNonLus = messagerieData.countNonLus(currentUser.getEmail());
        } catch (RuntimeException ignored) {}

        List<User> destinatairesPotentiels = new ArrayList<>();
        if (canCreate) {
            try {
                destinatairesPotentiels = userData.findAllOrdered();
            } catch (RuntimeException ignored) {}
        }

        String csrf = getOrCreateCsrfToken(session);

        // ✅ Thème utilisateur (clé = email, cache 60s)
        ThemeDefined theme = chargerTheme(request);

        appliquerHeadersSecurite(response);
        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request, currentUser, theme,
                    canCreate, canModify, canDelete, csrf,
                    onglet, filtre, recherche,
                    messages, nbNonLus, destinatairesPotentiels,
                    success, error);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    // ============================================================
    //  ✅ Chargement du thème (clé = email, cache 60s)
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
                LOGGER.log(Level.FINE, "ThemeCache indisponible pour " + userEmail, e);
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    // ============================================================
    //  Page HTML
    // ============================================================
    private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser, ThemeDefined theme,
                           boolean canCreate, boolean canModify, boolean canDelete,
                           String csrf,
                           String onglet, String filtre, String recherche,
                           List<Messagerie> messages,
                           int nbNonLus,
                           List<User> destinatairesPotentiels,
                           String success, String error) {

        String ctx = request.getContextPath();

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Messagerie</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        out.println("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");

        printStyles(out, theme);

        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-shell\">");

        // HEADER
        out.println("<header class=\"app-header\">");
        out.println("  <div class=\"header-title\">");
        out.println("    <span class=\"header-icon\"><i class=\"fas fa-envelope\"></i></span>");
        out.println("    <div>");
        out.println("      <h1>Messagerie interne</h1>");
        out.println("      <p class=\"header-sub\">Messages reçus, envoyés et annonces publiques</p>");
        out.println("    </div>");
        out.println("  </div>");
        out.println("  <div class=\"header-actions\">");
        if (canCreate) {
            out.println("    <button type=\"button\" class=\"btn btn-primary\" onclick=\"ouvrirComposer();\">");
            out.println("      <i class=\"fas fa-paper-plane\"></i> Nouveau message");
            out.println("    </button>");
        }
        out.println("    <a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">");
        out.println("      <i class=\"fas fa-arrow-left\"></i> Dashboard");
        out.println("    </a>");
        out.println("  </div>");
        out.println("</header>");

        // ALERTS
        out.println("<div class=\"messages\">");
        if (success != null && !success.isEmpty()) {
            out.println("  <div class=\"alert alert-success\">");
            out.println("    <i class=\"fas fa-check-circle\"></i><span>" + esc(success) + "</span>");
            out.println("  </div>");
        }
        if (error != null && !error.isEmpty()) {
            out.println("  <div class=\"alert alert-error\">");
            out.println("    <i class=\"fas fa-exclamation-circle\"></i><span>" + esc(error) + "</span>");
            out.println("  </div>");
        }
        out.println("</div>");

        out.println("<div class=\"content\">");

        // SIDEBAR
        out.println("<aside class=\"sidebar\">");
        out.println("  <nav class=\"tabs\">");
        printOnglet(out, ctx, "recus",  "Boîte de réception", "fa-inbox",
                onglet, nbNonLus, true);
        printOnglet(out, ctx, "envoyes", "Envoyés", "fa-paper-plane",
                onglet, 0, false);
        printOnglet(out, ctx, "publics", "Annonces publiques", "fa-bullhorn",
                onglet, 0, false);
        out.println("  </nav>");

        out.println("  <form method=\"get\" action=\"" + esc(ctx) + "/ui-messagerie\" class=\"sidebar-filters\">");
        out.println("    <input type=\"hidden\" name=\"onglet\" value=\"" + esc(onglet) + "\">");
        out.println("    <label>Recherche</label>");
        out.println("    <input type=\"text\" name=\"q\" value=\"" + esc(safe(recherche, "")) + "\" "
                + "placeholder=\"Objet, expéditeur...\">");
        out.println("    <label>Filtre</label>");
        out.println("    <select name=\"filtre\">");
        out.println("      <option value=\"\"" + (filtre == null ? " selected" : "") + ">Tous</option>");
        out.println("      <option value=\"nonLus\"" + ("nonLus".equals(filtre) ? " selected" : "") + ">Non lus</option>");
        out.println("    </select>");
        out.println("    <button type=\"submit\" class=\"btn btn-primary btn-block\">");
        out.println("      <i class=\"fas fa-filter\"></i> Appliquer");
        out.println("    </button>");
        out.println("  </form>");
        out.println("</aside>");

        // MAIL LIST
        out.println("<main class=\"mail-list\">");

        if (messages == null || messages.isEmpty()) {
            out.println("  <div class=\"empty-state\">");
            out.println("    <div class=\"empty-icon\"><i class=\"fas fa-inbox\"></i></div>");
            out.println("    <h2>Aucun message</h2>");
            out.println("    <p>Aucun message dans cette vue.</p>");
            out.println("  </div>");
        } else {
            out.println("  <div class=\"mail-list-header\">");
            out.println("    <span>" + messages.size() + " message" + (messages.size() > 1 ? "s" : "") + "</span>");
            out.println("  </div>");
            out.println("  <ul class=\"mail-items\">");

            for (Messagerie m : messages) {
                if (m == null) continue;

                boolean estAuteur = m.getExpediteur() != null
                        && m.getExpediteur().equalsIgnoreCase(currentUser.getEmail());
                boolean peutModifier = canModify && estAuteur;
                boolean peutSupprimer = canDelete;

                String classes = "mail-item";
                if (!m.isLu()) classes += " non-lu";
                if (m.isPublic()) classes += " public";

                out.println("    <li class=\"" + classes + "\" data-id=\"" + m.getId() + "\">");

                out.println("      <div class=\"mail-header\" onclick=\"ouvrirMessage(" + m.getId() + ");\">");
                out.println("        <div class=\"mail-sender\">");
                if (!m.isLu()) {
                    out.println("          <span class=\"unread-dot\"></span>");
                }
                out.println("          <span class=\"sender-name\">"
                        + esc(safe(m.getExpediteur(), "—")) + "</span>");
                out.println("        </div>");
                out.println("        <div class=\"mail-object\">"
                        + esc(safe(m.getObjet(), "(sans objet)")) + "</div>");
                out.println("        <div class=\"mail-date\">"
                        + (m.getDateEnvoi() != null ? m.getDateEnvoi().format(FMT_DATE) : "")
                        + "</div>");
                out.println("      </div>");

                out.println("      <div class=\"mail-actions\">");
                if (m.isPublic()) {
                    out.println("        <span class=\"badge-public\"><i class=\"fas fa-bullhorn\"></i> Public</span>");
                }
                if (peutModifier) {
                    out.println("        <button type=\"button\" class=\"icon-btn\" title=\"Modifier\" "
                            + "onclick=\"ouvrirEdition(" + m.getId() + ");\">");
                    out.println("          <i class=\"fas fa-pen\"></i>");
                    out.println("        </button>");
                }
                if (peutSupprimer) {
                    out.println("        <form method=\"post\" action=\"" + esc(ctx) + "/handler-messagerie\" "
                            + "onsubmit=\"return confirm('Supprimer ce message ?');\" "
                            + "class=\"inline-form\">");
                    out.println("          <input type=\"hidden\" name=\"action\" value=\"supprimer\">");
                    out.println("          <input type=\"hidden\" name=\"id\" value=\"" + m.getId() + "\">");
                    out.println("          <input type=\"hidden\" name=\"csrfToken\" value=\"" + esc(csrf) + "\">");
                    out.println("          <button type=\"submit\" class=\"icon-btn icon-danger\" title=\"Supprimer\">");
                    out.println("            <i class=\"fas fa-trash\"></i>");
                    out.println("          </button>");
                    out.println("        </form>");
                }
                out.println("      </div>");

                out.println("      <div class=\"mail-body\">");
                out.println("        <p>" + esc(truncate(safe(m.getCorps(), ""), 140)) + "</p>");
                if (m.getDestinataires() != null && !m.getDestinataires().isEmpty()) {
                    out.println("        <p class=\"destinataires\"><strong>À :</strong> "
                            + esc(String.join(", ", m.getDestinataires())) + "</p>");
                }
                out.println("      </div>");

                out.println("    </li>");
            }

            out.println("  </ul>");
        }

        out.println("</main>");
        out.println("</div>");

        // FOOTER
        out.println("<div class=\"page-footer\">");
        out.println("  <span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("  <span>Non lus : <strong>" + nbNonLus + "</strong></span>");
        out.println("</div>");

        out.println("</div>");

        if (canCreate) {
            printComposeur(out, ctx, csrf, destinatairesPotentiels);
        }

        out.println("<script>");
        out.println("window.__CTX__ = " + jsonString(ctx) + ";");
        out.println("window.__CSRF__ = " + jsonString(csrf) + ";");
        out.println("</script>");

        printScript(out);
        out.println("</body>");
        out.println("</html>");
    }

    private void printOnglet(PrintWriter out, String ctx, String code,
                             String label, String icon,
                             String ongletCourant, int nb, boolean afficherBadge) {
        boolean actif = code.equalsIgnoreCase(ongletCourant);
        String cls = "tab" + (actif ? " active" : "");
        out.println("    <a href=\"" + esc(ctx) + "/ui-messagerie?onglet=" + code + "\" class=\"" + cls + "\">");
        out.println("      <i class=\"fas " + icon + "\"></i>");
        out.println("      <span>" + esc(label) + "</span>");
        if (afficherBadge && nb > 0) {
            out.println("      <span class=\"badge-count\">" + nb + "</span>");
        }
        out.println("    </a>");
    }

    private void printComposeur(PrintWriter out, String ctx, String csrf,
                                List<User> destinatairesPotentiels) {

        out.println("<div id=\"modalComposer\" class=\"modal-overlay\" style=\"display:none;\">");
        out.println("  <div class=\"modal-content\">");
        out.println("    <div class=\"modal-header\">");
        out.println("      <h2 id=\"modalTitle\"><i class=\"fas fa-paper-plane\"></i> Nouveau message</h2>");
        out.println("      <button type=\"button\" class=\"modal-close\" onclick=\"fermerComposer();\">✕</button>");
        out.println("    </div>");
        out.println("    <form id=\"composerForm\" method=\"post\" action=\"" + esc(ctx) + "/handler-messagerie\">");
        out.println("      <input type=\"hidden\" name=\"csrfToken\" value=\"" + esc(csrf) + "\">");
        out.println("      <input type=\"hidden\" name=\"action\" id=\"composerAction\" value=\"envoyer\">");
        out.println("      <input type=\"hidden\" name=\"id\" id=\"composerId\" value=\"\">");
        out.println("      <div class=\"modal-body\">");

        out.println("        <div class=\"form-group\">");
        out.println("          <label for=\"composerDestinataires\">Destinataires</label>");
        out.println("          <select id=\"composerDestinataires\" name=\"destinataires[]\" multiple size=\"6\">");
        for (User u : destinatairesPotentiels) {
            if (u == null || u.getEmail() == null) continue;
            String label = safe(u.getNom(), "") + " " + safe(u.getPrenom(), "");
            label = label.trim();
            if (label.isEmpty()) label = u.getEmail();
            out.println("            <option value=\"" + esc(u.getEmail()) + "\">"
                    + esc(label + " — " + u.getEmail()) + "</option>");
        }
        out.println("          </select>");
        out.println("          <small class=\"field-help\">Ctrl+clic pour sélectionner plusieurs destinataires.</small>");
        out.println("        </div>");

        out.println("        <div class=\"form-group form-checkbox\">");
        out.println("          <label>");
        out.println("            <input type=\"checkbox\" id=\"composerPublic\" name=\"isPublic\" value=\"true\">");
        out.println("            Annonce publique (visible par tous)");
        out.println("          </label>");
        out.println("        </div>");

        out.println("        <div class=\"form-group\">");
        out.println("          <label for=\"composerObjet\">Objet <span class=\"required-star\">*</span></label>");
        out.println("          <input type=\"text\" id=\"composerObjet\" name=\"objet\" required "
                + "maxlength=\"255\" placeholder=\"Objet du message\">");
        out.println("        </div>");

        out.println("        <div class=\"form-group\">");
        out.println("          <label for=\"composerCorps\">Message <span class=\"required-star\">*</span></label>");
        out.println("          <textarea id=\"composerCorps\" name=\"corps\" rows=\"8\" required "
                + "placeholder=\"Votre message...\"></textarea>");
        out.println("        </div>");

        out.println("      </div>");
        out.println("      <div class=\"modal-actions\">");
        out.println("        <button type=\"button\" class=\"btn btn-ghost\" onclick=\"fermerComposer();\">Annuler</button>");
        out.println("        <button type=\"submit\" class=\"btn btn-primary\">");
        out.println("          <i class=\"fas fa-paper-plane\"></i> <span id=\"composerSubmitLabel\">Envoyer</span>");
        out.println("        </button>");
        out.println("      </div>");
        out.println("    </form>");
        out.println("  </div>");
        out.println("</div>");
    }

    // ============================================================
    //  Styles — 100% pilotés par le thème
    // ============================================================
    private void printStyles(PrintWriter out, ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());
        String errorRgb   = ThemeConfig.rgb(theme.get("error"));
        String successRgb = ThemeConfig.rgb(theme.get("success"));

        out.println("<style>");

        // 1) Variables --color-* du thème
        out.println(theme.toCss());

        // 2) Aliases + ombres dérivées
        out.println(":root {");
        out.println("  --primary-rgb: " + primaryRgb + ";");
        out.println("  --error-rgb:   " + errorRgb   + ";");
        out.println("  --success-rgb: " + successRgb + ";");
        out.println("  --primaire:        var(--color-primary);");
        out.println("  --primaire-hover:  var(--color-primary-hover);");
        out.println("  --primaire-subtle: var(--color-primary-subtle);");
        out.println("  --accent:          var(--color-accent);");
        out.println("  --accent-subtle:   var(--color-accent-subtle);");
        out.println("  --success:         var(--color-success);");
        out.println("  out.println();");
        out.println("}");

        out.println("""
            *{box-sizing:border-box;margin:0;padding:0;}
            html,body{
                font-family:'Inter','Segoe UI',Arial,sans-serif;
                background:var(--color-background-alt);
                color:var(--color-text-primary);
                height:100vh;
                overflow:hidden;
                font-size:13px;
                -webkit-font-smoothing:antialiased;
            }

            .app-shell{
                display:flex;
                flex-direction:column;
                height:100vh;
                padding:16px 20px;
                gap:14px;
            }

            /* HEADER */
            .app-header{
                display:flex;
                justify-content:space-between;
                align-items:center;
                gap:16px;
                flex-wrap:wrap;
                background:var(--color-surface);
                padding:16px 22px;
                border-radius:14px;
                border:1px solid var(--color-border);
                box-shadow:0 2px 8px var(--color-shadow);
                flex-shrink:0;
            }
            .header-title{display:flex;align-items:center;gap:14px;}
            .header-icon{
                width:44px;height:44px;border-radius:12px;
                background:linear-gradient(135deg,var(--color-primary),var(--color-primary-hover));
                color:var(--color-text-on-primary);
                display:flex;align-items:center;justify-content:center;
                font-size:18px;
                box-shadow:0 4px 10px color-mix(in srgb,var(--color-primary) 25%,transparent);
            }
            .header-title h1{font-size:17px;font-weight:800;color:var(--color-text-primary);line-height:1.2;}
            .header-sub{font-size:12px;color:var(--color-text-secondary);margin-top:2px;}
            .header-actions{display:flex;gap:8px;flex-wrap:wrap;}

            /* BOUTONS */
            .btn{
                display:inline-flex;align-items:center;gap:8px;
                padding:9px 16px;border-radius:9px;
                font-size:12.5px;font-weight:600;font-family:inherit;
                border:none;cursor:pointer;text-decoration:none;
                transition:all .15s ease;white-space:nowrap;
            }
            .btn-primary{
                background:linear-gradient(135deg,var(--color-primary),var(--color-primary-hover));
                color:var(--color-text-on-primary);
                box-shadow:0 3px 8px color-mix(in srgb,var(--color-primary) 25%,transparent);
            }
            .btn-primary:hover{
                transform:translateY(-1px);
                box-shadow:0 5px 14px color-mix(in srgb,var(--color-primary) 35%,transparent);
            }
            .btn-ghost{
                background:var(--color-surface);
                color:var(--color-text-secondary);
                border:1px solid var(--color-border);
            }
            .btn-ghost:hover{
                background:var(--color-surface-alt);
                border-color:var(--color-text-secondary);
                color:var(--color-text-primary);
            }
            .btn-block{width:100%;justify-content:center;}

            /* ALERTS */
            .messages{display:flex;flex-direction:column;gap:8px;flex-shrink:0;}
            .alert{
                display:flex;align-items:center;gap:10px;
                padding:11px 16px;border-radius:10px;
                font-size:12.5px;font-weight:600;
            }
            .alert-success{
                background:var(--color-alert-success-bg);
                color:var(--color-alert-success-text);
                border:1px solid var(--color-alert-success-border);
            }
            .alert-error{
                background:var(--color-alert-error-bg);
                color:var(--color-alert-error-text);
                border:1px solid var(--color-alert-error-border);
            }

            /* LAYOUT */
            .content{display:grid;grid-template-columns:260px 1fr;gap:14px;flex:1;min-height:0;}

            /* SIDEBAR */
            .sidebar{
                background:var(--color-surface);
                border:1px solid var(--color-border);
                border-radius:14px;
                padding:14px;
                display:flex;flex-direction:column;gap:14px;
                box-shadow:0 2px 8px var(--color-shadow);
                overflow:auto;
            }
            .tabs{display:flex;flex-direction:column;gap:4px;}
            .tab{
                display:flex;align-items:center;gap:10px;
                padding:10px 12px;border-radius:9px;
                text-decoration:none;
                color:var(--color-text-secondary);
                font-size:13px;font-weight:600;
                transition:all .15s ease;
                position:relative;
            }
            .tab:hover{background:var(--color-surface-alt);color:var(--color-text-primary);}
            .tab.active{background:var(--color-primary-subtle);color:var(--color-primary-hover);}
            .tab i{width:16px;text-align:center;}
            .badge-count{
                background:var(--color-primary);
                color:var(--color-text-on-primary);
                font-size:10.5px;font-weight:800;
                padding:2px 7px;border-radius:20px;
                margin-left:auto;
            }

            .sidebar-filters{
                display:flex;flex-direction:column;gap:6px;
                padding-top:12px;
                border-top:1px solid var(--color-border);
            }
            .sidebar-filters label{
                font-size:10.5px;font-weight:800;
                color:var(--color-text-secondary);
                text-transform:uppercase;letter-spacing:0.5px;
            }
            .sidebar-filters input,
            .sidebar-filters select{
                padding:8px 10px;
                border:1.5px solid var(--color-border);
                border-radius:8px;
                font-size:12.5px;font-family:inherit;
                background:var(--color-surface-alt);
                color:var(--color-text-primary);
                transition:all .15s ease;
            }
            .sidebar-filters input:focus,
            .sidebar-filters select:focus{
                outline:none;
                border-color:var(--color-primary);
                background:var(--color-surface);
                box-shadow:0 0 0 3px color-mix(in srgb,var(--color-primary) 10%,transparent);
            }

            /* MAIL LIST */
            .mail-list{
                background:var(--color-surface);
                border:1px solid var(--color-border);
                border-radius:14px;
                box-shadow:0 2px 8px var(--color-shadow);
                overflow:auto;min-height:0;
            }
            .mail-list-header{
                padding:14px 20px;
                border-bottom:1px solid var(--color-border);
                font-size:12.5px;font-weight:700;
                color:var(--color-text-secondary);
                background:var(--color-surface-alt);
                position:sticky;top:0;z-index:1;
            }
            .mail-items{list-style:none;}

            .mail-item{
                border-bottom:1px solid var(--color-divider);
                padding:14px 20px;
                display:flex;flex-direction:column;gap:8px;
                cursor:pointer;
                transition:background .15s ease;
            }
            .mail-item:hover{background:color-mix(in srgb,var(--color-primary) 5%,var(--color-surface));}
            .mail-item.non-lu{background:color-mix(in srgb,var(--color-primary) 3%,var(--color-surface));}
            .mail-item.non-lu .mail-object{font-weight:800;}
            .mail-item.public{box-shadow:inset 4px 0 0 var(--color-institutional-blue);}

            .mail-header{
                display:grid;
                grid-template-columns:180px 1fr auto;
                align-items:center;gap:12px;
            }
            .mail-sender{display:flex;align-items:center;gap:8px;font-size:12.5px;color:var(--color-text-secondary);}
            .sender-name{font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}
            .unread-dot{width:8px;height:8px;border-radius:50%;background:var(--color-primary);flex-shrink:0;}
            .mail-object{font-size:13px;color:var(--color-text-primary);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}
            .mail-date{font-size:11.5px;color:var(--color-text-secondary);font-variant-numeric:tabular-nums;white-space:nowrap;}

            .mail-actions{display:flex;align-items:center;gap:6px;justify-content:flex-end;}
            .badge-public{
                background:var(--color-institutional-blue-pale);
                color:var(--color-institutional-blue);
                font-size:10.5px;font-weight:700;
                padding:2px 8px;border-radius:10px;
                display:inline-flex;align-items:center;gap:4px;
            }
            .icon-btn{
                display:inline-flex;align-items:center;justify-content:center;
                width:28px;height:28px;border-radius:6px;
                background:transparent;border:none;cursor:pointer;
                color:var(--color-text-secondary);
                transition:all .15s ease;font-size:12px;
            }
            .icon-btn:hover{background:var(--color-surface-alt);color:var(--color-text-primary);}
            .icon-danger{color:var(--color-error);}
            .icon-danger:hover{background:var(--color-alert-error-bg);}
            .inline-form{display:inline;}

            .mail-body{color:var(--color-text-secondary);font-size:12.5px;line-height:1.5;}
            .mail-body .destinataires{margin-top:6px;font-size:11.5px;color:var(--color-text-disabled);}

            /* EMPTY */
            .empty-state{
                display:flex;flex-direction:column;align-items:center;justify-content:center;
                padding:60px 20px;text-align:center;gap:14px;
                color:var(--color-text-secondary);
            }
            .empty-icon{
                width:72px;height:72px;border-radius:50%;
                background:var(--color-primary-subtle);
                color:var(--color-primary);
                display:flex;align-items:center;justify-content:center;
                font-size:28px;
            }
            .empty-state h2{font-size:16px;font-weight:700;color:var(--color-text-primary);}
            .empty-state p{font-size:13px;}

            /* MODAL */
            .modal-overlay{
                position:fixed;inset:0;z-index:1000;
                background:var(--color-overlay);
                display:none;align-items:center;justify-content:center;padding:20px;
            }
            .modal-content{
                background:var(--color-surface);
                border-radius:14px;
                width:100%;max-width:640px;max-height:90vh;
                display:flex;flex-direction:column;
                box-shadow:0 20px 60px var(--color-shadow);
                overflow:hidden;
            }
            .modal-header{
                background:linear-gradient(135deg,var(--color-primary),var(--color-primary-hover));
                color:var(--color-text-on-primary);
                padding:14px 20px;
                display:flex;justify-content:space-between;align-items:center;
            }
            .modal-header h2{font-size:15px;font-weight:700;display:flex;align-items:center;gap:10px;}
            .modal-close{
                background:rgba(255,255,255,0.2);
                color:var(--color-text-on-primary);
                border:none;width:28px;height:28px;border-radius:50%;
                cursor:pointer;font-size:12px;font-weight:700;
            }
            .modal-close:hover{background:rgba(255,255,255,0.35);}
            .modal-body{padding:18px 20px;display:flex;flex-direction:column;gap:14px;overflow:auto;flex:1;}
            .modal-actions{
                display:flex;justify-content:flex-end;gap:10px;
                padding:14px 20px;
                background:var(--color-surface-alt);
                border-top:1px solid var(--color-border);
            }

            /* FORM */
            .form-group{display:flex;flex-direction:column;gap:5px;}
            .form-group label{
                font-size:11px;font-weight:700;
                color:var(--color-text-secondary);
                text-transform:uppercase;letter-spacing:0.5px;
            }
            .form-group input[type=text],
            .form-group textarea,
            .form-group select{
                padding:9px 12px;
                border:1.5px solid var(--color-border);
                border-radius:8px;
                font-size:13px;font-family:inherit;
                background:var(--color-surface-alt);
                color:var(--color-text-primary);
                transition:all .15s ease;
            }
            .form-group input[type=text]:focus,
            .form-group textarea:focus,
            .form-group select:focus{
                outline:none;
                border-color:var(--color-primary);
                background:var(--color-surface);
                box-shadow:0 0 0 3px color-mix(in srgb,var(--color-primary) 10%,transparent);
            }
            .form-group textarea{resize:vertical;min-height:120px;}
            .form-group select[multiple]{min-height:120px;}
            .form-checkbox label{
                display:flex;align-items:center;gap:8px;
                font-size:12.5px;font-weight:500;
                color:var(--color-text-primary);
                text-transform:none;letter-spacing:0;cursor:pointer;
            }
            .form-checkbox input[type=checkbox]{
                width:16px;height:16px;cursor:pointer;
                accent-color:var(--color-primary);
            }
            .field-help{font-size:11px;color:var(--color-text-secondary);}
            .required-star{color:var(--color-error);font-weight:800;}

            /* FOOTER */
            .page-footer{
                display:flex;justify-content:space-between;align-items:center;
                padding:10px 4px;
                font-size:12px;
                color:var(--color-text-secondary);
                border-top:1px solid var(--color-border);
                flex-wrap:wrap;gap:8px;flex-shrink:0;
            }
            .page-footer strong{color:var(--color-text-primary);}

            @media(max-width:900px){
                .app-shell{padding:12px;}
                .content{grid-template-columns:1fr;}
                .sidebar{flex-direction:row;flex-wrap:wrap;}
                .tabs{flex-direction:row;flex-wrap:wrap;}
                .sidebar-filters{flex-direction:row;flex-wrap:wrap;align-items:flex-end;padding-top:0;border-top:none;}
                .sidebar-filters > *{flex:1 1 120px;}
                .mail-header{grid-template-columns:1fr auto;}
                .mail-sender{grid-column:1 / -1;}
            }
            """);

        out.println("</style>");
    }

    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");

        out.println("var CTX = window.__CTX__ || '';");
        out.println("var CSRF = window.__CSRF__ || '';");
        out.println("var messagesCache = {};");

        out.println("window.ouvrirComposer = function(){");
        out.println("  var modal = document.getElementById('modalComposer');");
        out.println("  if(!modal) return;");
        out.println("  document.getElementById('composerAction').value = 'envoyer';");
        out.println("  document.getElementById('composerId').value = '';");
        out.println("  document.getElementById('modalTitle').innerHTML = '<i class=\"fas fa-paper-plane\"></i> Nouveau message';");
        out.println("  document.getElementById('composerSubmitLabel').textContent = 'Envoyer';");
        out.println("  var form = document.getElementById('composerForm');");
        out.println("  if(form) form.reset();");
        out.println("  modal.style.display = 'flex';");
        out.println("  setTimeout(function(){");
        out.println("    var o = document.getElementById('composerObjet');");
        out.println("    if(o) o.focus();");
        out.println("  }, 50);");
        out.println("};");

        out.println("window.fermerComposer = function(){");
        out.println("  var modal = document.getElementById('modalComposer');");
        out.println("  if(modal) modal.style.display = 'none';");
        out.println("};");

        out.println("window.ouvrirMessage = function(id){");
        out.println("  if(!id) return;");
        out.println("  var token = CSRF;");
        out.println("  fetch(CTX + '/handler-messagerie', {");
        out.println("    method: 'POST',");
        out.println("    headers: {'Content-Type':'application/x-www-form-urlencoded','Accept':'application/json'},");
        out.println("    credentials: 'same-origin',");
        out.println("    body: 'action=marquerLu&id=' + encodeURIComponent(id) + '&csrfToken=' + encodeURIComponent(token)");
        out.println("  })");
        out.println("  .then(function(r){ return r.json(); })");
        out.println("  .then(function(data){");
        out.println("    if(data && data.success){");
        out.println("      var item = document.querySelector('.mail-item[data-id=\"' + id + '\"]');");
        out.println("      if(item){");
        out.println("        item.classList.remove('non-lu');");
        out.println("        var dot = item.querySelector('.unread-dot');");
        out.println("        if(dot) dot.remove();");
        out.println("      }");
        out.println("    }");
        out.println("  })");
        out.println("  .catch(function(){});");
        out.println("};");

        out.println("window.ouvrirEdition = function(id){");
        out.println("  if(!id) return;");
        out.println("  fetch(CTX + '/handler-messagerie?action=lire&id=' + encodeURIComponent(id), {");
        out.println("    headers: {'Accept':'application/json'},");
        out.println("    credentials: 'same-origin'");
        out.println("  }).then(function(r){ return r.json(); })");
        out.println("  .then(function(data){");
        out.println("    if(!data || !data.success) return;");
        out.println("    var modal = document.getElementById('modalComposer');");
        out.println("    if(!modal) return;");
        out.println("    document.getElementById('composerAction').value = 'modifier';");
        out.println("    document.getElementById('composerId').value = id;");
        out.println("    document.getElementById('modalTitle').innerHTML = '<i class=\"fas fa-pen\"></i> Modifier le message';");
        out.println("    document.getElementById('composerSubmitLabel').textContent = 'Enregistrer';");
        out.println("    document.getElementById('composerObjet').value = data.objet || '';");
        out.println("    document.getElementById('composerCorps').value = data.corps || '';");
        out.println("    document.getElementById('composerPublic').checked = !!data.isPublic;");
        out.println("    modal.style.display = 'flex';");
        out.println("  })");
        out.println("  .catch(function(){});");
        out.println("};");

        out.println("document.addEventListener('DOMContentLoaded', function(){");
        out.println("  var modal = document.getElementById('modalComposer');");
        out.println("  if(modal){");
        out.println("    modal.addEventListener('click', function(e){");
        out.println("      if(e.target === modal) window.fermerComposer();");
        out.println("    });");
        out.println("  }");
        out.println("  document.addEventListener('keydown', function(e){");
        out.println("    if((e.key === 'Escape' || e.key === 'Esc')) window.fermerComposer();");
        out.println("  });");
        out.println("});");

        out.println("})();");
        out.println("</script>");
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

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void redirectTo(HttpServletRequest request, HttpServletResponse response,
                            String path) throws IOException {
        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;
        String ctx = request.getContextPath() == null ? "" : request.getContextPath();
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", ctx + path);
        response.setHeader("Cache-Control", "no-store");
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private String jsonString(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private String decodeMessage(String s) {
        if (s == null) return null;
        try {
            String decoded = URLDecoder.decode(s, StandardCharsets.UTF_8);
            if (decoded.length() > MAX_LEN_MESSAGE) decoded = decoded.substring(0, MAX_LEN_MESSAGE) + "…";
            return decoded;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, max).trim() + "…";
    }
}