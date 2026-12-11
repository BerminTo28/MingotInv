import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.text.NumberFormat;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-nom-projet")
public class UINomProjet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UINomProjet.class.getName());

    private static final String MODULE     = "projets";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    private static final NumberFormat FORMAT_MONTANT = NumberFormat.getInstance(Locale.US);
    static {
        FORMAT_MONTANT.setMinimumFractionDigits(0);
        FORMAT_MONTANT.setMaximumFractionDigits(0);
        FORMAT_MONTANT.setGroupingUsed(true);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UINomProjet.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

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

            final String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = resolveTheme(currentUser);

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, canCreate, canModify, canDelete, csrf, success, error, theme);
            }

            LOGGER.info("UINomProjet.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UINomProjet.doGet() ERREUR", t);
            afficherErreurHtml(request, response, t);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser, boolean canCreate, boolean canModify, boolean canDelete,
                           String csrf, String success, String error, ThemeDefined theme) {

        String ctx = request.getContextPath();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        boolean hasActions = canModify || canDelete;
        int colSpan = hasActions ? 10 : 9;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Répertoire des projets</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        out.println("<div id=\"dynamicAlert\" class=\"alert\" style=\"display:none;\"></div>");
        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ " + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"5000\">❌ " + esc(error) + "</div>");
        }

        printSectionFiltres(out, ctx);

        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<div class=\"section-title-group\">");
        out.println("<h2>📁 Répertoire des projets</h2>");
        out.println("<span class=\"projet-pill\">Gestion des investissements et coûts</span>");
        out.println("</div>");
        out.println("<div style=\"display:flex; align-items:center; gap:8px;\">");
        out.println("<span class=\"results-count\" id=\"resultCount\">Chargement...</span>");
        if (canCreate) {
            out.println("<a href=\"" + esc(ctx) + "/ui-formulaire-nom-projet\" class=\"btn btn-primary\"><span class=\"btn-icon\">＋</span> Nouveau projet</a>");
        }
        out.println("</div>");
        out.println("</div>");

        out.println("<div class=\"section-body\">");
        out.println("<table class=\"data-table\">");
        out.println("<thead><tr>");
        out.println("<th>Projet ID</th>");
        out.println("<th>Nom du projet</th>");
        out.println("<th>Ministère</th>");
        out.println("<th>Objectif général</th>");
        out.println("<th>Objectif spécifique</th>");
        out.println("<th class=\"right\">Coût total</th>");
        out.println("<th class=\"right\">Allocation totale</th>");
        out.println("<th class=\"center\">Taux d'allocation</th>");
        out.println("<th class=\"center\">Année fiscale</th>");
        if (hasActions) {
            out.println("<th class=\"center\">Actions</th>");
        }
        out.println("</tr></thead>");
        out.println("<tbody id=\"projectTableBody\">");
        out.println("<tr><td colspan=\"" + colSpan + "\" class=\"loading-state\">Chargement des projets...</td></tr>");
        out.println("</tbody>");
        out.println("</table>");
        out.println("</div>");

        out.println("<div class=\"tableau-footer\">");
        out.println("<div class=\"regles-info\" id=\"footerCount\">Préparation de la liste...</div>");
        out.println("<div class=\"form-actions\" style=\"justify-content:flex-end;\">");
        out.println("<button type=\"button\" class=\"btn btn-ghost\" id=\"resetFilters\">Réinitialiser les filtres</button>");
        out.println("</div>");
        out.println("</div>");

        out.println("</div>");

        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("<a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\" style=\"padding:4px 10px; font-size:11px;\">← Dashboard</a>");
        out.println("</div>");

        out.println("</div>");

        if (canModify) {
            printEditModal(out);
        }

        if (canDelete) {
            printDeleteModal(out);
        }

        printScript(out, ctx, csrf, canModify, canDelete);
        out.println("</body>");
        out.println("</html>");
    }

    private void printEditModal(PrintWriter out) {
        out.println("<div id=\"editModal\" class=\"modal-backdrop\" role=\"dialog\" aria-modal=\"true\" aria-labelledby=\"editModalTitle\">");
        out.println("  <div class=\"modal-card\">");
        out.println("    <div class=\"modal-header\">");
        out.println("      <h3 id=\"editModalTitle\">✏️ Modifier le projet</h3>");
        out.println("      <button type=\"button\" class=\"modal-close\" data-close-modal=\"editModal\" aria-label=\"Fermer\">&times;</button>");
        out.println("    </div>");
        out.println("    <form id=\"editProjectForm\">");
        out.println("      <div class=\"modal-body\">");
        out.println("        <input type=\"hidden\" id=\"editProjetIdRaw\" name=\"projet_id\">");
        out.println("        <input type=\"hidden\" id=\"editCreePar\" name=\"cree_par\">");

        out.println("        <div class=\"form-group\">");
        out.println("          <label>Identifiant du projet</label>");
        out.println("          <input type=\"text\" id=\"editProjetIdDisplay\" class=\"filter-control\" readonly>");
        out.println("        </div>");

        out.println("        <div class=\"form-group\">");
        out.println("          <label for=\"editNomProjet\">Nom du projet *</label>");
        out.println("          <input type=\"text\" id=\"editNomProjet\" name=\"nom_projet\" class=\"filter-control\" maxlength=\"255\" required>");
        out.println("        </div>");

        out.println("        <div class=\"form-row-2\">");
        out.println("          <div class=\"form-group\">");
        out.println("            <label for=\"editAnneeFiscale\">Année fiscale *</label>");
        out.println("            <input type=\"text\" id=\"editAnneeFiscale\" name=\"annee_fiscale\" class=\"filter-control\" maxlength=\"20\" placeholder=\"Ex: 2025-2026\" required>");
        out.println("          </div>");

        out.println("          <div class=\"form-group\">");
        out.println("            <label for=\"editTypeBudget\">Type de budget *</label>");
        out.println("            <select id=\"editTypeBudget\" name=\"type_budget\" class=\"filter-control\" required>");
        out.println("              <option value=\"" + esc(Constantes.BUDGET_INITIAL) + "\">" + esc(Constantes.BUDGET_INITIAL) + "</option>");
        out.println("              <option value=\"" + esc(Constantes.BUDGET_RECTIFICATIF) + "\">" + esc(Constantes.BUDGET_RECTIFICATIF) + "</option>");
        out.println("              <option value=\"" + esc(Constantes.BUDGET_RECONDUIT) + "\">" + esc(Constantes.BUDGET_RECONDUIT) + "</option>");
        out.println("              <option value=\"" + esc(Constantes.BUDGET_RECTIFICATIF2) + "\">" + esc(Constantes.BUDGET_RECTIFICATIF2) + "</option>");
        out.println("            </select>");
        out.println("          </div>");
        out.println("        </div>");

        out.println("        <div class=\"form-group\">");
        out.println("          <label for=\"editObjectifGeneral\">Objectif général</label>");
        out.println("          <textarea id=\"editObjectifGeneral\" name=\"objectif_general\" class=\"filter-control modal-textarea\" maxlength=\"250\" placeholder=\"Objectif général du projet...\"></textarea>");
        out.println("        </div>");

        out.println("        <div class=\"form-group\">");
        out.println("          <label for=\"editObjectifSpecifique\">Objectif spécifique</label>");
        out.println("          <textarea id=\"editObjectifSpecifique\" name=\"objectif_specifique\" class=\"filter-control modal-textarea\" maxlength=\"250\" placeholder=\"Objectifs spécifiques du projet...\"></textarea>");
        out.println("        </div>");

        out.println("        <div id=\"editModalError\" class=\"alert alert-error\" style=\"display:none; margin-top:8px;\"></div>");
        out.println("      </div>");
        out.println("      <div class=\"modal-footer\">");
        out.println("        <button type=\"button\" class=\"btn btn-ghost\" data-close-modal=\"editModal\">Annuler</button>");
        out.println("        <button type=\"submit\" class=\"btn btn-primary\" id=\"btnSaveEdit\">💾 Enregistrer</button>");
        out.println("      </div>");
        out.println("    </form>");
        out.println("  </div>");
        out.println("</div>");
    }

    private void printDeleteModal(PrintWriter out) {
        out.println("<div id=\"deleteModal\" class=\"modal-backdrop\" role=\"dialog\" aria-modal=\"true\" aria-labelledby=\"deleteModalTitle\">");
        out.println("  <div class=\"modal-card modal-card-sm\">");
        out.println("    <div class=\"modal-header modal-header-danger\">");
        out.println("      <h3 id=\"deleteModalTitle\">🗑️ Supprimer le projet</h3>");
        out.println("      <button type=\"button\" class=\"modal-close\" data-close-modal=\"deleteModal\" aria-label=\"Fermer\">&times;</button>");
        out.println("    </div>");
        out.println("    <div class=\"modal-body\">");
        out.println("      <p style=\"line-height:1.5;\">Voulez-vous vraiment supprimer le projet <strong id=\"deleteProjetLabel\"></strong> ?</p>");
        out.println("      <p style=\"margin-top:6px; font-size:11.5px; color:var(--muted);\">Cette action est irréversible.</p>");
        out.println("      <div id=\"deleteModalError\" class=\"alert alert-error\" style=\"display:none; margin-top:10px;\"></div>");
        out.println("    </div>");
        out.println("    <div class=\"modal-footer\">");
        out.println("      <button type=\"button\" class=\"btn btn-ghost\" data-close-modal=\"deleteModal\">Annuler</button>");
        out.println("      <button type=\"button\" class=\"btn btn-danger\" id=\"btnConfirmDelete\">Supprimer définitivement</button>");
        out.println("    </div>");
        out.println("  </div>");
        out.println("</div>");
    }

    private void printSectionFiltres(PrintWriter out, String ctx) {
        out.println("<section class=\"filters-section\">");
        out.println("<div class=\"filters-row\">");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"filterMinistry\">Ministère</label>");
        out.println("<select id=\"filterMinistry\" class=\"filter-control\">");
        out.println("<option value=\"\">Tous les ministères</option>");
        for (Map.Entry<String, String> entry : Constantes.SIGLE_DEFINITIONS.entrySet()) {
            out.println("<option value=\"" + esc(entry.getKey()) + "\">" + esc(entry.getValue()) + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"filterYear\">Année fiscale</label>");
        out.println("<select id=\"filterYear\" class=\"filter-control\">");
        out.println("<option value=\"\">Toutes les années</option>");
        out.println("</select></div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"filterProject\">Projet</label>");
        out.println("<select id=\"filterProject\" class=\"filter-control\">");
        out.println("<option value=\"\">Tous les projets</option>");
        out.println("</select></div>");

        out.println("<div class=\"filter-field filter-field-wide\">");
        out.println("<label for=\"searchProject\">Recherche</label>");
        out.println("<input type=\"search\" id=\"searchProject\" class=\"filter-control\" placeholder=\"ID, nom, ministère, objectifs...\">");
        out.println("</div>");

        out.println("<div class=\"header-actions\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-investissements\" class=\"btn btn-ghost\">📊 Investissements</a>");
        out.println("<a href=\"" + esc(ctx) + "/ui-projet\" class=\"btn btn-ghost\">📁 Saisie Alinéas</a>");
        out.println("</div>");

        out.println("</div>");
        out.println("</section>");
    }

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
        out.println(".btn:disabled{opacity:0.6;cursor:not-allowed;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}");
        out.println(".btn-primary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre),0 1px 3px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        out.println(".btn-ghost:hover:not(:disabled){background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}");
        out.println(".btn-ghost:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--border);}");
        out.println(".btn-danger{background:var(--error);color:#fff;box-shadow:0 2px 0 var(--error-active);}");
        out.println(".btn-danger:hover:not(:disabled){background:var(--error-active);transform:translateY(-1px);}");

        out.println(".action-group{display:inline-flex;align-items:center;justify-content:center;gap:5px;}");
        out.println(".btn-action{display:inline-flex;align-items:center;gap:4px;padding:4px 9px;border-radius:7px;font-size:11px;font-weight:700;border:1px solid var(--border);cursor:pointer;font-family:inherit;transition:all .15s ease;white-space:nowrap;}");
        out.println(".btn-edit{background:var(--primaire-leger);color:var(--primaire);border-color:color-mix(in srgb, var(--primaire) 30%, transparent);}");
        out.println(".btn-edit:hover{background:var(--primaire);color:var(--text-on-primary);}");
        out.println(".btn-delete{background:var(--error-subtle);color:var(--error-active);border-color:color-mix(in srgb, var(--error) 30%, transparent);}");
        out.println(".btn-delete:hover{background:var(--error);color:#fff;}");

        out.println(".alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;display:flex;align-items:center;gap:10px;flex-shrink:0;}");
        out.println(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");

        out.println(".filters-section{flex-shrink:0;}");
        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 180px;min-width:130px;}");
        out.println(".filter-field-wide{flex:1 1 250px;min-width:200px;}");
        out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".filter-control{padding:7px 9px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;width:100%;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".filter-control:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
        out.println(".filter-control:hover{border-color:var(--primaire);background:var(--card);}");
        out.println(".filter-control[readonly]{opacity:0.75;cursor:not-allowed;background:var(--bg-alt);}");
        out.println(".modal-textarea{min-height:74px;line-height:1.45;resize:vertical;}");

        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
        out.println(".section-header h2{font-size:13.5px;font-weight:700;display:flex;align-items:center;gap:8px;}");
        out.println(".projet-pill{background:color-mix(in srgb, var(--text-on-primary) 16%, transparent);border:1px solid color-mix(in srgb, var(--text-on-primary) 30%, transparent);padding:2px 10px;border-radius:50px;font-size:11.5px;font-weight:600;}");
        out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:3px 10px;border-radius:50px;font-size:11px;font-weight:700;}");

        out.println(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");

        out.println(".data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}");
        out.println(".data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow);}");
        out.println(".data-table thead th.right{text-align:right;}");
        out.println(".data-table thead th.center{text-align:center;}");
        out.println(".data-table td{padding:8px 14px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease;}");
        out.println(".data-table tbody tr{position:relative;transition:transform .15s ease,box-shadow .15s ease;}");
        out.println(".data-table tbody tr:hover{transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow);z-index:2;}");
        out.println(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
        out.println(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
        out.println(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:600;}");
        out.println(".data-table .center{text-align:center;}");

        out.println(".project-id{display:inline-flex;align-items:center;padding:3px 8px;border-radius:6px;background:var(--primaire-leger);color:var(--primaire);font-family:'Courier New',monospace;font-size:11px;font-weight:800;border:1px solid var(--border);white-space:nowrap;}");
        out.println(".project-name{display:inline-block;font-weight:700;color:var(--text);max-width:240px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;vertical-align:middle;}");
        out.println(".objective-cell{display:inline-block;max-width:220px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;vertical-align:middle;color:var(--text);}");
        out.println(".amount{font-variant-numeric:tabular-nums;font-weight:600;}");
        out.println(".allocation{color:var(--success);}");

        out.println(".rate{display:inline-flex;align-items:center;justify-content:center;padding:3px 8px;border-radius:6px;font-size:11px;font-weight:800;font-variant-numeric:tabular-nums;white-space:nowrap;}");
        out.println(".rate-low{background:var(--warning-subtle);color:var(--warning-active);}");
        out.println(".rate-medium{background:var(--primaire-leger);color:var(--primaire);}");
        out.println(".rate-high{background:var(--success-subtle);color:var(--success-active);}");
        out.println(".rate-over{background:var(--error-subtle);color:var(--error-active);}");
        out.println(".rate-na{background:var(--border);color:var(--muted);}");

        out.println(".year-badge{padding:3px 8px;border-radius:6px;background:var(--bg-alt);color:var(--text);font-size:11px;font-weight:700;border:1px solid var(--border);}");

        out.println(".tableau-footer{flex-shrink:0;padding:10px 16px;border-top:1px solid var(--border);background:var(--bg-alt);display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;font-size:12px;color:var(--muted);font-weight:600;}");

        out.println(".empty-state,.loading-state,.error-state{text-align:center;padding:40px 20px;color:var(--muted);font-size:13px;font-weight:600;}");
        out.println(".error-state{color:var(--error);}");

        out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".page-footer strong{color:var(--text);}");

        out.println(".modal-backdrop{display:none;position:fixed;inset:0;z-index:1000;background:rgba(15,23,42,0.55);backdrop-filter:blur(2px);align-items:center;justify-content:center;padding:16px;}");
        out.println(".modal-backdrop.open{display:flex;}");
        out.println(".modal-card{background:var(--card);color:var(--text);border:1px solid var(--border);border-radius:14px;width:100%;max-width:520px;box-shadow:0 20px 40px rgba(0,0,0,0.25);overflow:hidden;animation:modalIn .16s ease-out;}");
        out.println(".modal-card-sm{max-width:420px;}");
        out.println("@keyframes modalIn{from{opacity:0;transform:translateY(-10px) scale(.98);}to{opacity:1;transform:translateY(0) scale(1);}}");
        out.println(".modal-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:12px 16px;display:flex;align-items:center;justify-content:space-between;}");
        out.println(".modal-header-danger{background:linear-gradient(180deg,var(--error),var(--error-active));color:#fff;}");
        out.println(".modal-header h3{font-size:14px;font-weight:700;}");
        out.println(".modal-close{background:none;border:none;color:inherit;font-size:20px;line-height:1;cursor:pointer;padding:0 4px;opacity:0.85;}");
        out.println(".modal-close:hover{opacity:1;}");
        out.println(".modal-body{padding:16px;display:flex;flex-direction:column;gap:12px;}");
        out.println(".modal-footer{padding:10px 16px;background:var(--bg-alt);border-top:1px solid var(--border);display:flex;justify-content:flex-end;gap:8px;}");
        out.println(".form-group{display:flex;flex-direction:column;gap:4px;}");
        out.println(".form-group label{font-size:11px;font-weight:700;color:var(--muted);text-transform:uppercase;letter-spacing:0.4px;}");
        out.println(".form-row-2{display:grid;grid-template-columns:1fr 1fr;gap:10px;}");

        out.println("@media(max-width:900px){");
        out.println("  .app-container{height:auto;min-height:100vh;padding:10px;}");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 45%;}");
        out.println("}");
        out.println("@media(max-width:600px){");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 100%;}");
        out.println("  .form-row-2{grid-template-columns:1fr;}");
        out.println("}");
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
        sb.append("  --primaire-clair:").append(ThemeConfig.eclaircir(primary, 0.50)).append(";\n");
        sb.append("  --primaire-leger:").append(dark
                ? ThemeConfig.assombrir(primary, 0.70)
                : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");

        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");
        sb.append("  --warning:").append(cfg.get("warning")).append(";\n");
        sb.append("  --warning-subtle:").append(cfg.get("warning-subtle")).append(";\n");
        sb.append("  --warning-active:").append(cfg.get("warning-active")).append(";\n");
        sb.append("  --info:").append(cfg.get("info")).append(";\n");
        sb.append("  --info-subtle:").append(cfg.get("info-subtle")).append(";\n");
        sb.append("  --info-active:").append(cfg.get("info-active")).append(";\n");

        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --white:").append(cfg.get("white")).append(";\n");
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
            LOGGER.log(Level.FINE, "Thème indisponible pour user=" + user.getEmail()
                    + " → thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

    private void printScript(PrintWriter out, String ctx, String csrf, boolean canModify, boolean canDelete) {
        boolean hasActions = canModify || canDelete;
        int colSpan = hasActions ? 10 : 9;

        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");

        out.println("const API_URL = '" + escJs(ctx) + "/handler-nom-projet';");
        out.println("const CSRF_TOKEN = '" + escJs(csrf) + "';");
        out.println("const CAN_MODIFY = " + canModify + ";");
        out.println("const CAN_DELETE = " + canDelete + ";");
        out.println("const HAS_ACTIONS = " + hasActions + ";");
        out.println("const COL_SPAN = " + colSpan + ";");

        out.println("let tousLesProjets = [];");
        out.println("let projetASupprimer = null;");

        out.println("const elements = {");
        out.println("  ministry: document.getElementById('filterMinistry'),");
        out.println("  year: document.getElementById('filterYear'),");
        out.println("  project: document.getElementById('filterProject'),");
        out.println("  search: document.getElementById('searchProject'),");
        out.println("  tbody: document.getElementById('projectTableBody'),");
        out.println("  count: document.getElementById('resultCount'),");
        out.println("  footer: document.getElementById('footerCount'),");
        out.println("  reset: document.getElementById('resetFilters'),");
        out.println("  dynamicAlert: document.getElementById('dynamicAlert')");
        out.println("};");

        out.println("function afficherAlerte(type, message) {");
        out.println("  if (!elements.dynamicAlert) return;");
        out.println("  elements.dynamicAlert.className = 'alert ' + (type === 'success' ? 'alert-success' : 'alert-error');");
        out.println("  elements.dynamicAlert.textContent = (type === 'success' ? '✅ ' : '❌ ') + message;");
        out.println("  elements.dynamicAlert.style.display = 'flex';");
        out.println("  elements.dynamicAlert.style.opacity = '1';");
        out.println("  clearTimeout(elements.dynamicAlert._timer);");
        out.println("  elements.dynamicAlert._timer = setTimeout(() => { elements.dynamicAlert.style.display = 'none'; }, 5000);");
        out.println("}");

        out.println("function valeur(obj, ...cles) {");
        out.println("  for (const cle of cles) {");
        out.println("    if (obj[cle] !== undefined && obj[cle] !== null) return obj[cle];");
        out.println("  }");
        out.println("  return '';");
        out.println("}");

        out.println("function texte(obj, ...cles) {");
        out.println("  const v = valeur(obj, ...cles);");
        out.println("  return String(v ?? '').trim();");
        out.println("}");

        out.println("function montant(obj, ...cles) {");
        out.println("  const v = valeur(obj, ...cles);");
        out.println("  if (v === '' || v === null || v === undefined) return 0;");
        out.println("  const n = Number(v);");
        out.println("  return Number.isFinite(n) ? n : 0;");
        out.println("}");

        out.println("function formaterProjetId(id) {");
        out.println("  const brut = String(id ?? '').trim();");
        out.println("  const chiffres = brut.replace(/\\D/g, '');");
        out.println("  if (chiffres.length !== 11) return brut || '—';");
        out.println("  return chiffres.slice(0, 4) + '-' + chiffres.slice(4, 5) + '-' + chiffres.slice(5, 7) + '-' + chiffres.slice(7, 9) + '-' + chiffres.slice(9, 11);");
        out.println("}");

        out.println("function normaliserProjet(p) {");
        out.println("  const projetId = texte(p, 'projet_id', 'projetId', 'id_projet');");
        out.println("  const projetIdFormate = formaterProjetId(projetId);");
        out.println("  const nomProjet = texte(p, 'nom_projet', 'nomProjet', 'libelle');");
        out.println("  const ministereTexte = texte(p, 'ministere', 'nom_ministere', 'nomMinistere');");
        out.println("  const objectifGeneral = texte(p, 'objectif_general', 'objectifGeneral');");
        out.println("  const objectifSpecifique = texte(p, 'objectif_specifique', 'objectifSpecifique');");
        out.println("  const creePar = texte(p, 'cree_par', 'creePar');");
        out.println("  const typeBudget = texte(p, 'type_budget', 'typeBudget') || '" + escJs(Constantes.BUDGET_INITIAL) + "';");
        out.println("  const chiffresId = projetId.replace(/\\D/g, '');");
        out.println("  const codeMinistereId = chiffresId.length >= 4 ? chiffresId.substring(0, 4) : '';");
        out.println("  const annee = texte(p, 'annee_fiscale', 'anneeFiscale', 'exerciceFiscal');");
        out.println("  const coutTotal = montant(p, 'cout_total', 'coutTotal', 'cout_activites', 'montant_total_activites');");
        out.println("  const allocationTotale = montant(p, 'allocation_totale', 'allocationTotale', 'total_allocations', 'ttAllocations');");
        out.println("  let taux = null;");
        out.println("  if (coutTotal > 0) { taux = (allocationTotale / coutTotal) * 100; }");
        out.println("  return { projetId, projetIdFormate, nomProjet, ministere: ministereTexte, objectifGeneral, objectifSpecifique, creePar, typeBudget, codeMinistereId, annee, coutTotal, allocationTotale, taux };");
        out.println("}");

        out.println("const formatMontant = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 });");
        out.println("function formaterMontant(nombre) { return formatMontant.format(nombre) + ' HTG'; }");

        out.println("function formaterTaux(taux) {");
        out.println("  if (taux === null || !Number.isFinite(taux)) return 'N/D';");
        out.println("  return taux.toLocaleString('fr-FR', { minimumFractionDigits: 1, maximumFractionDigits: 2 }) + ' %';");
        out.println("}");

        out.println("function creerCellule(contenu, classe = '') {");
        out.println("  const td = document.createElement('td');");
        out.println("  if (classe) td.className = classe;");
        out.println("  if (contenu instanceof Node) { td.appendChild(contenu); } else { td.textContent = contenu; }");
        out.println("  return td;");
        out.println("}");

        out.println("function creerBadge(contenu, classe) {");
        out.println("  const span = document.createElement('span');");
        out.println("  span.className = classe;");
        out.println("  span.textContent = contenu;");
        out.println("  return span;");
        out.println("}");

        out.println("function creerTexteTronque(texteComplet, libelleDefaut, classe) {");
        out.println("  const span = document.createElement('span');");
        out.println("  span.className = classe;");
        out.println("  span.title = texteComplet || '';");
        out.println("  span.textContent = texteComplet || libelleDefaut;");
        out.println("  return span;");
        out.println("}");

        out.println("function ouvrirModal(id) { const m = document.getElementById(id); if (m) m.classList.add('open'); }");
        out.println("function fermerModal(id) { const m = document.getElementById(id); if (m) m.classList.remove('open'); }");

        out.println("function ouvrirModalModification(projet) {");
        out.println("  if (!CAN_MODIFY) return;");
        out.println("  document.getElementById('editProjetIdRaw').value = projet.projetId;");
        out.println("  document.getElementById('editProjetIdDisplay').value = projet.projetIdFormate;");
        out.println("  document.getElementById('editCreePar').value = projet.creePar || '';");
        out.println("  document.getElementById('editNomProjet').value = projet.nomProjet || '';");
        out.println("  document.getElementById('editAnneeFiscale').value = projet.annee || '';");
        out.println("  document.getElementById('editTypeBudget').value = projet.typeBudget || '" + escJs(Constantes.BUDGET_INITIAL) + "';");
        out.println("  document.getElementById('editObjectifGeneral').value = projet.objectifGeneral || '';");
        out.println("  document.getElementById('editObjectifSpecifique').value = projet.objectifSpecifique || '';");
        out.println("  const errBox = document.getElementById('editModalError');");
        out.println("  errBox.style.display = 'none'; errBox.textContent = '';");
        out.println("  ouvrirModal('editModal');");
        out.println("}");

        out.println("function ouvrirModalSuppression(projet) {");
        out.println("  if (!CAN_DELETE) return;");
        out.println("  projetASupprimer = projet;");
        out.println("  document.getElementById('deleteProjetLabel').textContent = projet.projetIdFormate + (projet.nomProjet ? ' — ' + projet.nomProjet : '');");
        out.println("  const errBox = document.getElementById('deleteModalError');");
        out.println("  errBox.style.display = 'none'; errBox.textContent = '';");
        out.println("  ouvrirModal('deleteModal');");
        out.println("}");

        out.println("function creerLigne(projet) {");
        out.println("  const tr = document.createElement('tr');");
        out.println("  tr.appendChild(creerCellule(creerBadge(projet.projetIdFormate || '—', 'project-id')));");
        out.println("  tr.appendChild(creerCellule(creerTexteTronque(projet.nomProjet, 'Nom non renseigné', 'project-name')));");
        out.println("  tr.appendChild(creerCellule(projet.ministere || '—'));");
        out.println("  tr.appendChild(creerCellule(creerTexteTronque(projet.objectifGeneral, '—', 'objective-cell')));");
        out.println("  tr.appendChild(creerCellule(creerTexteTronque(projet.objectifSpecifique, '—', 'objective-cell')));");
        out.println("  tr.appendChild(creerCellule(formaterMontant(projet.coutTotal), 'right amount'));");
        out.println("  tr.appendChild(creerCellule(formaterMontant(projet.allocationTotale), 'right amount allocation'));");
        out.println("  let classeTaux = 'rate-na';");
        out.println("  if (projet.taux !== null) {");
        out.println("    if (projet.taux > 100) classeTaux = 'rate-over';");
        out.println("    else if (projet.taux >= 75) classeTaux = 'rate-high';");
        out.println("    else if (projet.taux >= 40) classeTaux = 'rate-medium';");
        out.println("    else classeTaux = 'rate-low';");
        out.println("  }");
        out.println("  tr.appendChild(creerCellule(creerBadge(formaterTaux(projet.taux), 'rate ' + classeTaux), 'center'));");
        out.println("  tr.appendChild(creerCellule(creerBadge(projet.annee || '—', 'year-badge'), 'center'));");

        out.println("  if (HAS_ACTIONS) {");
        out.println("    const actionsDiv = document.createElement('div');");
        out.println("    actionsDiv.className = 'action-group';");
        out.println("    if (CAN_MODIFY) {");
        out.println("      const btnEdit = document.createElement('button');");
        out.println("      btnEdit.type = 'button';");
        out.println("      btnEdit.className = 'btn-action btn-edit';");
        out.println("      btnEdit.title = 'Modifier ce projet';");
        out.println("      btnEdit.textContent = '✏️ Modifier';");
        out.println("      btnEdit.addEventListener('click', () => ouvrirModalModification(projet));");
        out.println("      actionsDiv.appendChild(btnEdit);");
        out.println("    }");
        out.println("    if (CAN_DELETE) {");
        out.println("      const btnDel = document.createElement('button');");
        out.println("      btnDel.type = 'button';");
        out.println("      btnDel.className = 'btn-action btn-delete';");
        out.println("      btnDel.title = 'Supprimer ce projet';");
        out.println("      btnDel.textContent = '🗑️ Supprimer';");
        out.println("      btnDel.addEventListener('click', () => ouvrirModalSuppression(projet));");
        out.println("      actionsDiv.appendChild(btnDel);");
        out.println("    }");
        out.println("    tr.appendChild(creerCellule(actionsDiv, 'center'));");
        out.println("  }");

        out.println("  return tr;");
        out.println("}");

        out.println("function remplirSelect(select, valeurs, libelleDefaut) {");
        out.println("  const valeurActuelle = select.value;");
        out.println("  select.replaceChildren();");
        out.println("  const optionDefaut = document.createElement('option');");
        out.println("  optionDefaut.value = '';");
        out.println("  optionDefaut.textContent = libelleDefaut;");
        out.println("  select.appendChild(optionDefaut);");
        out.println("  [...new Set(valeurs.filter(Boolean))].sort((a,b)=>a.localeCompare(b,'fr')).forEach(val => {");
        out.println("    const opt = document.createElement('option'); opt.value = val; opt.textContent = val; select.appendChild(opt);");
        out.println("  });");
        out.println("  if (valeurActuelle) select.value = valeurActuelle;");
        out.println("}");

        out.println("function mettreAJourFiltreProjets(projetsDisponibles) {");
        out.println("  const valeurActuelle = elements.project.value;");
        out.println("  elements.project.replaceChildren();");
        out.println("  const optionDefaut = document.createElement('option');");
        out.println("  optionDefaut.value = '';");
        out.println("  optionDefaut.textContent = 'Tous les projets';");
        out.println("  elements.project.appendChild(optionDefaut);");
        out.println("  const cartes = new Map();");
        out.println("  projetsDisponibles.forEach(p => { if (p.projetId) cartes.set(p.projetId, p.projetIdFormate || formaterProjetId(p.projetId)); });");
        out.println("  [...cartes.entries()].sort((a,b)=>a[1].localeCompare(b[1],'fr')).forEach(([id, libelle]) => {");
        out.println("    const opt = document.createElement('option'); opt.value = id; opt.textContent = libelle; elements.project.appendChild(opt);");
        out.println("  });");
        out.println("  if (valeurActuelle) elements.project.value = valeurActuelle;");
        out.println("}");

        out.println("function initialiserFiltres() {");
        out.println("  mettreAJourFiltreProjets(tousLesProjets);");
        out.println("  remplirSelect(elements.year, tousLesProjets.map(p => p.annee), 'Toutes les années');");
        out.println("}");

        out.println("function appliquerFiltres() {");
        out.println("  const codeMin = elements.ministry.value;");
        out.println("  const annee = elements.year.value;");
        out.println("  const projetId = elements.project.value;");
        out.println("  const recherche = elements.search.value.trim().toLocaleLowerCase('fr');");
        out.println("  let projetsPourSelect = tousLesProjets;");
        out.println("  if (codeMin) { projetsPourSelect = tousLesProjets.filter(p => p.codeMinistereId === codeMin); }");
        out.println("  mettreAJourFiltreProjets(projetsPourSelect);");
        out.println("  const resultats = tousLesProjets.filter(p => {");
        out.println("    if (codeMin && p.codeMinistereId !== codeMin) return false;");
        out.println("    if (annee && p.annee !== annee) return false;");
        out.println("    if (projetId && p.projetId !== projetId) return false;");
        out.println("    if (recherche) {");
        out.println("      const txt = [p.projetId, p.projetIdFormate, p.nomProjet, p.ministere, p.objectifGeneral, p.objectifSpecifique, p.annee].join(' ').toLocaleLowerCase('fr');");
        out.println("      if (!txt.includes(recherche)) return false;");
        out.println("    }");
        out.println("    return true;");
        out.println("  });");
        out.println("  afficherProjets(resultats);");
        out.println("}");

        out.println("function afficherProjets(projets) {");
        out.println("  elements.tbody.replaceChildren();");
        out.println("  elements.count.textContent = projets.length + ' projet(s)';");
        out.println("  elements.footer.textContent = 'Affichage de ' + projets.length + ' sur ' + tousLesProjets.length + ' projet(s)';");
        out.println("  if (projets.length === 0) {");
        out.println("    const tr = document.createElement('tr');");
        out.println("    const td = document.createElement('td');");
        out.println("    td.colSpan = COL_SPAN; td.className = 'empty-state';");
        out.println("    td.textContent = 'Aucun projet ne correspond à votre recherche.';");
        out.println("    tr.appendChild(td); elements.tbody.appendChild(tr); return;");
        out.println("  }");
        out.println("  const fragment = document.createDocumentFragment();");
        out.println("  projets.forEach(p => fragment.appendChild(creerLigne(p)));");
        out.println("  elements.tbody.appendChild(fragment);");
        out.println("}");

        out.println("async function chargerProjets() {");
        out.println("  elements.tbody.innerHTML = '<tr><td colspan=\"' + COL_SPAN + '\" class=\"loading-state\">Chargement des projets...</td></tr>';");
        out.println("  try {");
        out.println("    const res = await fetch(API_URL, { method: 'GET', headers: { 'Accept': 'application/json' }, credentials: 'same-origin', cache: 'no-store' });");
        out.println("    if (!res.ok) throw new Error('Erreur HTTP ' + res.status);");
        out.println("    const json = await res.json();");
        out.println("    const donnees = Array.isArray(json) ? json : (Array.isArray(json.data) ? json.data : []);");
        out.println("    tousLesProjets = donnees.map(normaliserProjet);");
        out.println("    initialiserFiltres();");
        out.println("    appliquerFiltres();");
        out.println("  } catch (err) {");
        out.println("    console.error(err);");
        out.println("    elements.tbody.innerHTML = '<tr><td colspan=\"' + COL_SPAN + '\" class=\"error-state\">Impossible de charger les projets.</td></tr>';");
        out.println("    elements.count.textContent = 'Erreur';");
        out.println("    elements.footer.textContent = err.message;");
        out.println("  }");
        out.println("}");

        out.println("const editForm = document.getElementById('editProjectForm');");
        out.println("if (editForm) {");
        out.println("  editForm.addEventListener('submit', async (e) => {");
        out.println("    e.preventDefault();");
        out.println("    const btn = document.getElementById('btnSaveEdit');");
        out.println("    const errBox = document.getElementById('editModalError');");
        out.println("    errBox.style.display = 'none';");
        out.println("    btn.disabled = true;");
        out.println("    try {");
        out.println("      const params = new URLSearchParams();");
        out.println("      params.set('action', 'update');");
        out.println("      params.set('csrfToken', CSRF_TOKEN);");
        out.println("      params.set('projet_id', document.getElementById('editProjetIdRaw').value.trim());");
        out.println("      params.set('nom_projet', document.getElementById('editNomProjet').value.trim());");
        out.println("      params.set('cree_par', document.getElementById('editCreePar').value.trim());");
        out.println("      params.set('annee_fiscale', document.getElementById('editAnneeFiscale').value.trim());");
        out.println("      params.set('type_budget', document.getElementById('editTypeBudget').value.trim());");
        out.println("      params.set('objectif_general', document.getElementById('editObjectifGeneral').value.trim());");
        out.println("      params.set('objectif_specifique', document.getElementById('editObjectifSpecifique').value.trim());");
        out.println("      const res = await fetch(API_URL, {");
        out.println("        method: 'POST',");
        out.println("        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8', 'Accept': 'application/json' },");
        out.println("        credentials: 'same-origin',");
        out.println("        body: params.toString()");
        out.println("      });");
        out.println("      const data = await res.json().catch(() => ({}));");
        out.println("      if (!res.ok || !data.success) {");
        out.println("        throw new Error(data.error || ('Erreur HTTP ' + res.status));");
        out.println("      }");
        out.println("      fermerModal('editModal');");
        out.println("      afficherAlerte('success', data.message || 'Projet modifié avec succès.');");
        out.println("      await chargerProjets();");
        out.println("    } catch (err) {");
        out.println("      errBox.textContent = '❌ ' + err.message;");
        out.println("      errBox.style.display = 'flex';");
        out.println("    } finally {");
        out.println("      btn.disabled = false;");
        out.println("    }");
        out.println("  });");
        out.println("}");

        out.println("const btnConfirmDelete = document.getElementById('btnConfirmDelete');");
        out.println("if (btnConfirmDelete) {");
        out.println("  btnConfirmDelete.addEventListener('click', async () => {");
        out.println("    if (!projetASupprimer) return;");
        out.println("    const errBox = document.getElementById('deleteModalError');");
        out.println("    errBox.style.display = 'none';");
        out.println("    btnConfirmDelete.disabled = true;");
        out.println("    try {");
        out.println("      const params = new URLSearchParams();");
        out.println("      params.set('action', 'delete');");
        out.println("      params.set('csrfToken', CSRF_TOKEN);");
        out.println("      params.set('projet_id', projetASupprimer.projetId);");
        out.println("      const res = await fetch(API_URL, {");
        out.println("        method: 'POST',");
        out.println("        headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8', 'Accept': 'application/json' },");
        out.println("        credentials: 'same-origin',");
        out.println("        body: params.toString()");
        out.println("      });");
        out.println("      const data = await res.json().catch(() => ({}));");
        out.println("      if (!res.ok || !data.success) {");
        out.println("        throw new Error(data.error || ('Erreur HTTP ' + res.status));");
        out.println("      }");
        out.println("      fermerModal('deleteModal');");
        out.println("      afficherAlerte('success', data.message || 'Projet supprimé avec succès.');");
        out.println("      projetASupprimer = null;");
        out.println("      await chargerProjets();");
        out.println("    } catch (err) {");
        out.println("      errBox.textContent = '❌ ' + err.message;");
        out.println("      errBox.style.display = 'flex';");
        out.println("    } finally {");
        out.println("      btnConfirmDelete.disabled = false;");
        out.println("    }");
        out.println("  });");
        out.println("}");

        out.println("document.querySelectorAll('[data-close-modal]').forEach(btn => {");
        out.println("  btn.addEventListener('click', () => fermerModal(btn.getAttribute('data-close-modal')));");
        out.println("});");
        out.println("document.querySelectorAll('.modal-backdrop').forEach(backdrop => {");
        out.println("  backdrop.addEventListener('click', (e) => { if (e.target === backdrop) backdrop.classList.remove('open'); });");
        out.println("});");
        out.println("document.addEventListener('keydown', (e) => {");
        out.println("  if (e.key === 'Escape') { fermerModal('editModal'); fermerModal('deleteModal'); }");
        out.println("});");

        out.println("if(elements.ministry) elements.ministry.addEventListener('change', () => { elements.project.value = ''; appliquerFiltres(); });");
        out.println("if(elements.year) elements.year.addEventListener('change', appliquerFiltres);");
        out.println("if(elements.project) elements.project.addEventListener('change', appliquerFiltres);");
        out.println("if(elements.search) elements.search.addEventListener('input', appliquerFiltres);");
        out.println("if(elements.reset) elements.reset.addEventListener('click', () => { elements.ministry.value = ''; elements.year.value = ''; elements.project.value = ''; elements.search.value = ''; appliquerFiltres(); });");

        out.println("document.querySelectorAll('[data-auto-hide]').forEach(function(el){");
        out.println("  var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("  setTimeout(function(){");
        out.println("    el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';");
        out.println("    el.style.opacity = '0';");
        out.println("    el.style.transform = 'translateY(-8px)';");
        out.println("    setTimeout(function(){ el.style.display = 'none'; }, 500);");
        out.println("  }, delay);");
        out.println("});");

        out.println("chargerProjets();");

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
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void afficherErreurHtml(HttpServletRequest request,
                                    HttpServletResponse response,
                                    Throwable t) {
        try {
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");
                try (PrintWriter out = response.getWriter()) {
                    out.println("<h1>Erreur</h1>");
                    out.println("<pre>" + esc(t.getMessage()) + "</pre>");
                }
            }
        } catch (Exception ignored) { }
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

    private String escJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n")
                .replace("</", "<\\/");
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private String decodeMessage(String s) {
        if (s == null) return null;
        try {
            return URLDecoder.decode(s, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
    