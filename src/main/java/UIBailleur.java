import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class UIBailleur extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIBailleur.class.getName());

    private static final String MODULE     = "bailleurs";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    private final BailleurData bailleurData = BailleurData.getInstance();

  
@Override
protected void doGet(HttpServletRequest request, HttpServletResponse response)
        throws ServletException, IOException {

    LOGGER.info("========== UIBailleur.doGet() START ==========");
    LOGGER.info("[REQUÊTE] URI : " + request.getRequestURI());
    LOGGER.info("[REQUÊTE] Query : " + request.getQueryString());

    try {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        appliquerHeadersSecurite(response);

        HttpSession session = request.getSession(false);

        if (session == null) {
            LOGGER.warning("[SESSION] Session absente ou expirée.");
            response.sendRedirect(request.getContextPath()
                    + "/login?error=" + encode("Session expirée"));
            return;
        }

        LOGGER.info("[SESSION] ID : " + session.getId());
        LOGGER.info("[SESSION] Créée : " + session.getCreationTime());
        LOGGER.info("[SESSION] Dernière activité : "
                + session.getLastAccessedTime());

        Object userObject = session.getAttribute(SESS_USER);
        Object accesObject = session.getAttribute(SESS_ACCES);

        LOGGER.info("[SESSION] currentUser présent : "
                + (userObject != null));
        LOGGER.info("[SESSION] currentAcces présent : "
                + (accesObject != null));

        if (!(userObject instanceof User currentUser)) {
            LOGGER.warning("[ACCÈS REFUSÉ] currentUser absent ou de type incorrect.");
            response.sendRedirect(request.getContextPath()
                    + "/?error=" + encode("Utilisateur non connecté"));
            return;
        }

        if (!(accesObject instanceof Acces currentAcces)) {
            LOGGER.warning("[ACCÈS REFUSÉ] currentAcces absent ou de type incorrect.");
            response.sendRedirect(request.getContextPath()
                    + "/?error=" + encode("Informations d'accès indisponibles"));
            return;
        }

        LOGGER.info("[UTILISATEUR] Email : " + currentUser.getEmail());
        LOGGER.info("[UTILISATEUR] Nom : "
                + currentUser.getNom() + " " + currentUser.getPrenom());

        boolean connexionAutorisee = currentAcces.isAccesConnexion();
        boolean lectureAutorisee = currentAcces.hasRead(MODULE);

        LOGGER.info("[PERMISSIONS] Module : " + MODULE);
        LOGGER.info("[PERMISSIONS] Accès connexion : "
                + connexionAutorisee);
        LOGGER.info("[PERMISSIONS] Lecture : " + lectureAutorisee);

        if (!connexionAutorisee) {
            LOGGER.warning("[ACCÈS REFUSÉ] Connexion non autorisée.");
            response.sendRedirect(request.getContextPath()
                    + "/?error=" + encode("Connexion non autorisée"));
            return;
        }

        if (!lectureAutorisee) {
            LOGGER.warning("[ACCÈS REFUSÉ] Permission de lecture absente pour "
                    + MODULE);
            response.sendRedirect(request.getContextPath()
                    + "/?error=" + encode("Permission de lecture refusée"));
            return;
        }

        boolean canCreate = currentAcces.hasCreate(MODULE);
        boolean canModify = currentAcces.hasModify(MODULE);
        boolean canDelete = currentAcces.hasDelete(MODULE);

        LOGGER.info("[PERMISSIONS] Création : " + canCreate);
        LOGGER.info("[PERMISSIONS] Modification : " + canModify);
        LOGGER.info("[PERMISSIONS] Suppression : " + canDelete);

        String recherche = trimOrEmpty(request.getParameter("q"));
        String typeFilter = trimOrEmpty(request.getParameter("type"));

        LOGGER.info("[FILTRES] Recherche : " + recherche);
        LOGGER.info("[FILTRES] Type : " + typeFilter);

        List<Bailleurs> bailleurs;

        if (!recherche.isEmpty()) {
            bailleurs = bailleurData.rechercherParNomOuSigle(recherche);
        } else if ("LOCAL".equalsIgnoreCase(typeFilter)) {
            bailleurs = bailleurData.listerLocaux();
        } else if ("EXTERNE".equalsIgnoreCase(typeFilter)) {
            bailleurs = bailleurData.listerExternes();
        } else {
            bailleurs = bailleurData.listerTous();
        }

        LOGGER.info("[DONNÉES] Nombre de bailleurs : "
                + bailleurs.size());

        String success = trimOrNull(request.getParameter("success"));
        String error = trimOrNull(request.getParameter("error"));
        String csrf = getOrCreateCsrfToken(session);

        LOGGER.info("[THÈME] Chargement du thème utilisateur.");

        ThemeDefined theme = resolveTheme(currentUser);

        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request, currentUser,
                    canCreate, canModify, canDelete, csrf,
                    recherche, typeFilter,
                    bailleurs,
                    success, error,
                    theme);
        }

        LOGGER.info("[RÉSULTAT] Page des bailleurs générée correctement.");

    } catch (Exception e) {
        LOGGER.log(Level.SEVERE,
                "[ERREUR] Échec du chargement de UIBailleur.", e);

        afficherErreurHtml(response, e);

    } finally {
        LOGGER.info("========== UIBailleur.doGet() END ==========");
    }
}


    private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser,
                           boolean canCreate, boolean canModify, boolean canDelete,
                           String csrf,
                           String recherche, String typeFilter,
                           List<Bailleurs> bailleurs,
                           String success, String error,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        int nb = bailleurs != null ? bailleurs.size() : 0;
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Gestion des Bailleurs</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ " + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"5000\">❌ " + esc(error) + "</div>");
        }

        // ============================================================
        // FILTRES
        // ============================================================
        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"filtersForm\" action=\"" + esc(ctx) + "/ui-bailleurs\" class=\"filters-row\">");

        out.println("<div class=\"filter-field\" style=\"flex:1 1 240px;\">");
        out.println("<label for=\"q\">Recherche</label>");
        out.println("<input type=\"text\" id=\"q\" name=\"q\" value=\"" + esc(recherche) + "\" placeholder=\"Sigle ou nom...\" class=\"filter-input\">");
        out.println("</div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"type\">Type</label>");
        out.println("<select id=\"type\" name=\"type\" class=\"auto-filter\">");
        out.println("<option value=\"\">Tous</option>");
        out.println("<option value=\"LOCAL\"" + ("LOCAL".equalsIgnoreCase(typeFilter) ? " selected" : "") + ">Local</option>");
        out.println("<option value=\"EXTERNE\"" + ("EXTERNE".equalsIgnoreCase(typeFilter) ? " selected" : "") + ">Externe</option>");
        out.println("</select></div>");

        out.println("<div class=\"filter-buttons\">");
        out.println("<button type=\"submit\" class=\"btn-filter btn-filter-primary\">Rechercher</button>");
        out.println("<a href=\"" + esc(ctx) + "/ui-bailleurs\" class=\"btn-filter btn-filter-secondary\">Réinitialiser</a>");
        out.println("</div>");

        out.println("<div class=\"header-actions\">");
        if (canCreate) {
            out.println("<a href=\"" + esc(ctx) + "/ui-formulaire-bailleur\" class=\"btn btn-primary\">➕ Ajouter</a>");
        }
        out.println("<a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        out.println("</div>");

        out.println("</form>");
        out.println("</section>");

        // ============================================================
        // TABLEAU
        // ============================================================
        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<h2>💼 Liste des bailleurs</h2>");
        out.println("<span class=\"results-count\">" + nb + " résultat(s)</span>");
        out.println("</div>");

        if (bailleurs == null || bailleurs.isEmpty()) {
            out.println("<div class=\"section-body\">");
            out.println("<div class=\"empty-state\">");
            out.println("<div class=\"empty-icon\">📭</div>");
            out.println("<h2>Aucun bailleur trouvé</h2>");
            out.println("<p>Aucun bailleur ne correspond aux critères sélectionnés.</p>");
            out.println("</div>");
            out.println("</div>");
        } else {
            out.println("<div class=\"section-body\">");
            out.println("<table class=\"data-table\">");

            out.println("<colgroup>");
            out.println("<col style=\"width:140px\">");  // Sigle
            out.println("<col style=\"width:auto\">");   // Nom
            out.println("<col style=\"width:130px\">");  // Type
            out.println("<col style=\"width:auto\">");   // Pays d'origine
            if (canModify || canDelete) {
                out.println("<col style=\"width:90px\">");
            }
            out.println("</colgroup>");

            out.println("<thead><tr>");
            out.println("<th>Sigle</th>");
            out.println("<th>Nom</th>");
            out.println("<th>Type</th>");
            out.println("<th>Pays d'origine</th>");
            if (canModify || canDelete) {
                out.println("<th class=\"center\">Actions</th>");
            }
            out.println("</tr></thead><tbody>");

            for (Bailleurs b : bailleurs) {
                if (b == null) continue;

                String type = b.getTypeBailleur();
                String badgeClass = "LOCAL".equalsIgnoreCase(type)
                        ? "badge badge-local"
                        : "badge badge-externe";

                out.println("<tr>");
                out.println("<td><span class=\"code-cell\">" + esc(safe(b.getSigleBailleur(), "-")) + "</span></td>");
                out.println("<td class=\"libelle-cell\" title=\"" + esc(safe(b.getNomBailleur(), "")) + "\">"
                        + esc(safe(b.getNomBailleur(), "-")) + "</td>");
                out.println("<td><span class=\"" + badgeClass + "\">" + esc(type) + "</span></td>");
                out.println("<td>" + esc(safe(b.getPaysOrigine(), "-")) + "</td>");

                if (canModify || canDelete) {
                    out.println("<td class=\"center actions\">");
                    if (canModify) {
                        out.println("<a href=\"" + esc(ctx)
                                + "/ui-formulaire-bailleur?action=edit&sigle="
                                + encode(b.getSigleBailleur())
                                + "\" class=\"icon-btn\" title=\"Modifier\">✏️</a>");
                    }
                    if (canDelete) {
                        out.println("<form method=\"post\" action=\"" + esc(ctx) + "/supprimer-bailleur\" "
                                + "style=\"display:inline;\" "
                                + "onsubmit=\"return confirm('Supprimer ce bailleur ?');\">");
                        out.println("<input type=\"hidden\" name=\"sigle\" value=\"" + esc(b.getSigleBailleur()) + "\">");
                        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + esc(csrf) + "\">");
                        out.println("<button type=\"submit\" class=\"icon-btn icon-danger\" title=\"Supprimer\">🗑️</button>");
                        out.println("</form>");
                    }
                    out.println("</td>");
                }

                out.println("</tr>");
            }

            out.println("</tbody></table>");
            out.println("</div>");
        }

        out.println("</div>");

        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("<span>Total : <strong>" + nb + "</strong> bailleur(s)"
                + " &nbsp;|&nbsp; Locaux : <strong>" + bailleurData.compterLocaux() + "</strong>"
                + " &nbsp;|&nbsp; Externes : <strong>" + bailleurData.compterExternes() + "</strong></span>");
        out.println("</div>");

        out.println("</div>");

        out.println("<script>");
        out.println("document.addEventListener('DOMContentLoaded', function() {");
        out.println("  var form = document.getElementById('filtersForm');");
        out.println("  document.querySelectorAll('.auto-filter').forEach(function(sel) {");
        out.println("    sel.addEventListener('change', function() { if (form) form.submit(); });");
        out.println("  });");
        out.println("  document.querySelectorAll('[data-auto-hide]').forEach(function(el) {");
        out.println("    var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("    setTimeout(function() {");
        out.println("      el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';");
        out.println("      el.style.opacity = '0';");
        out.println("      el.style.transform = 'translateY(-8px)';");
        out.println("      setTimeout(function() { el.style.display = 'none'; }, 500);");
        out.println("    }, delay);");
        out.println("  });");
        out.println("});");
        out.println("</script>");

        out.println("</body>");
        out.println("</html>");
    }

    // -------- Styles --------
    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");
        out.println(".app-container{display:flex;flex-direction:column;height:100vh;width:100%;padding:10px 16px 8px;gap:8px;}");
        out.println(".header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto;}");
        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:hover{transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        out.println(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}");
        out.println(".alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;display:flex;align-items:center;gap:10px;flex-shrink:0;}");
        out.println(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");
        out.println(".filters-section{flex-shrink:0;}");
        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 180px;min-width:120px;}");
        out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".filter-field select,.filter-input{padding:7px 9px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".filter-field select{cursor:pointer;}");
        out.println(".filter-field select:focus,.filter-input:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
        out.println(".filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}");
        out.println(".btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:8px 14px;border-radius:9px;font-family:inherit;font-size:11.5px;font-weight:800;letter-spacing:0.4px;cursor:pointer;border:none;text-decoration:none;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;text-transform:uppercase;}");
        out.println(".btn-filter-primary{background:var(--primaire);color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre);}");
        out.println(".btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire);}");
        out.println(".btn-filter-secondary:hover{transform:translateY(-1px);background:var(--primaire-leger);}");
        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".section-header h2{font-size:13.5px;font-weight:700;display:flex;align-items:center;gap:8px;}");
        out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");
        out.println(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");
        out.println(".data-table{width:100%;table-layout:fixed;border-collapse:separate;border-spacing:0;font-size:12.5px;}");
        out.println(".data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 8px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10px;letter-spacing:0.3px;vertical-align:middle;box-shadow:0 2px 4px var(--shadow);}");
        out.println(".data-table td{padding:9px 8px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}");
        out.println(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
        out.println(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
        out.println(".data-table .libelle-cell{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}");
        out.println(".data-table .center{text-align:center;}");
        out.println(".data-table .actions{white-space:nowrap;overflow:visible;}");
        out.println(".code-cell{font-family:'Courier New',monospace;font-size:11.5px;background:var(--bg-alt);padding:2px 8px;border-radius:6px;color:var(--text);border:1px solid var(--border);font-weight:600;}");
        out.println(".badge{padding:3px 10px;border-radius:20px;font-size:11px;font-weight:700;white-space:nowrap;}");
        out.println(".badge-local{background:var(--success-subtle);color:var(--success-active);}");
        out.println(".badge-externe{background:var(--info-subtle);color:var(--info-active);}");
        out.println(".icon-btn{display:inline-flex;align-items:center;justify-content:center;width:28px;height:28px;border-radius:8px;background:var(--bg);border:1px solid var(--border);cursor:pointer;margin:0 2px;font-size:13px;text-decoration:none;color:var(--text);}");
        out.println(".icon-btn:hover{background:var(--primaire-leger);border-color:var(--primaire);}");
        out.println(".icon-danger{color:var(--error);}");
        out.println(".icon-danger:hover{background:var(--error-subtle);border-color:var(--error);}");
        out.println(".empty-state{text-align:center;padding:50px 20px;color:var(--muted);}");
        out.println(".empty-icon{font-size:48px;margin-bottom:16px;}");
        out.println(".empty-state h2{font-size:18px;color:var(--text);margin-bottom:8px;}");
        out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".page-footer strong{color:var(--text);}");
        out.println("@media(max-width:900px){.app-container{height:auto;min-height:100vh;padding:10px;}.filter-field{flex:1 1 45%;}}");
        out.println("@media(max-width:600px){.filter-field{flex:1 1 100%;}.filter-buttons{flex-direction:column;}.btn-filter{width:100%;}}");
        out.println("</style>");
    }

    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;
        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");
        StringBuilder sb = new StringBuilder(2048);
        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");
        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-leger:").append(dark ? ThemeConfig.assombrir(primary, 0.70) : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");
        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --secondaire-fonce:").append(dark ? ThemeConfig.eclaircir(accent, 0.25) : ThemeConfig.assombrir(accent, 0.25)).append(";\n");
        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");
        sb.append("  --info:").append(cfg.get("info")).append(";\n");
        sb.append("  --info-subtle:").append(cfg.get("info-subtle")).append(";\n");
        sb.append("  --info-active:").append(cfg.get("info-active")).append(";\n");
        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");
        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("  --thead-text:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");
        return sb.toString();
    }

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible, thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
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
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void afficherErreurHtml(HttpServletResponse response, Throwable t) {
        try {
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");
                try (PrintWriter out = response.getWriter()) {
                    out.println("<h1>Erreur</h1><pre>" + esc(t.getMessage()) + "</pre>");
                }
            }
        } catch (Exception ignored) { }
    }

    private String trimOrEmpty(String s) { return s == null ? "" : s.trim(); }
    private String trimOrNull(String s) { if (s == null) return null; String t = s.trim(); return t.isEmpty() ? null : t; }
    private String safe(String s, String def) { return (s == null || s.isBlank()) ? def : s; }
    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}