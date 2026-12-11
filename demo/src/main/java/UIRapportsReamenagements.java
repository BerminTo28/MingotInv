import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-rapports-reamenagements")
public class UIRapportsReamenagements extends HttpServlet {

    private final InvestissementData investissementData = new InvestissementData();
    private static final String API_REAMENAGEMENTS = "/rapports-reamenagements";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }
        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("rapportsreamenagements")) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        List<String> exercices = investissementData.getDistinctExercices();
        ThemeDefined theme = chargerTheme(request);

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request.getContextPath(), exercices, theme);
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
                return ThemeCache.charger(conn, userEmail);
            } catch (SQLException e) {
                // fallback
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    private void printPage(PrintWriter out, String ctx, List<String> exercices, ThemeDefined theme) {

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<title></title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        out.println("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");

        printStyles(out, theme);

        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"page\">");

        out.println("<div class=\"ecran-only\">");
        printHeader(out, ctx);
        printFiltres(out, exercices);
        out.println("</div>");

        out.println("<div class=\"print-header print-only\" id=\"printHeader\"></div>");

        out.println("<div id=\"resultats\" class=\"results-container\">");
        out.println("<div class=\"welcome-card ecran-only\">");
        out.println("<i class=\"fas fa-file-alt\"></i>");
        out.println("<h3>Rapports & Réaménagements</h3>");
        out.println("<p>Sélectionnez un exercice fiscal et un type de budget, puis choisissez les projets "
                + "à inclure dans le rapport.</p>");
        out.println("</div>");
        out.println("</div>");

        out.println("<div class=\"print-footer print-only\" id=\"printFooter\"></div>");
        out.println("</div>");

        String printHeaderHtml = DocumentHeader.buildHTML("");
        String printFooterHtml = DocumentFooter.buildHTML("");

        out.println("<script>");
        out.println("  window.__PRINT_HEADER__ = " + jsonString(printHeaderHtml) + ";");
        out.println("  window.__PRINT_FOOTER__ = " + jsonString(printFooterHtml) + ";");
        out.println("  window.__API__          = " + jsonString(ctx + API_REAMENAGEMENTS) + ";");
        out.println("</script>");

        printScript(out, ctx);

        out.println("</body>");
        out.println("</html>");
    }

    private void printHeader(PrintWriter out, String ctx) {
        out.println("<div class=\"header\">");
        out.println("<div class=\"header-title\">");
        out.println("<i class=\"fas fa-chart-bar\"></i>");
        out.println("<span>Rapports & Réaménagements</span>");
        out.println("</div>");
        out.println("<div class=\"header-actions\">");
        out.println("<button type=\"button\" class=\"btn-print\" onclick=\"imprimerRapport()\">");
        out.println("<i class=\"fas fa-print\"></i> Imprimer");
        out.println("</button>");
        out.println("<a href=\"" + ctx + "/dashboard\" class=\"btn-back\" target=\"_top\">");
        out.println("<i class=\"fas fa-arrow-left\"></i> Dashboard");
        out.println("</a>");
        out.println("</div>");
        out.println("</div>");
    }

    private void printFiltres(PrintWriter out, List<String> exercices) {

        out.println("<div class=\"filters-card\">");
        out.println("<div class=\"filters-header\">");
        out.println("<h3><i class=\"fas fa-filter\"></i> Critères du rapport</h3>");
        out.println("</div>");

        out.println("<div class=\"filters-body\">");
        out.println("<div class=\"filters-grid\">");

        // Exercice
        out.println("<div class=\"form-group\">");
        out.println("<label>Exercice fiscal <span class=\"required\">*</span></label>");
        out.println("<select id=\"fExercice\">");
        out.println("<option value=\"\">-- Sélectionner --</option>");
        if (exercices != null && !exercices.isEmpty()) {
            for (String ex : exercices) {
                out.println("<option value=\"" + escapeHtml(ex) + "\">" + escapeHtml(ex) + "</option>");
            }
        } else {
            for (int an = 2020; an <= 2026; an++) {
                String v = an + "-" + (an + 1);
                out.println("<option value=\"" + v + "\">" + v + "</option>");
            }
        }
        out.println("</select></div>");

        // Type de budget
        out.println("<div class=\"form-group\">");
        out.println("<label>Type de budget <span class=\"required\">*</span></label>");
        out.println("<select id=\"fTypeBudget\">");
        out.println("<option value=\"\">-- Sélectionner --</option>");
        for (String t : new String[]{
                Constantes.BUDGET_INITIAL,
                Constantes.BUDGET_RECTIFICATIF,
                Constantes.BUDGET_RECONDUIT}) {
            out.println("<option value=\"" + escapeHtml(t) + "\">" + escapeHtml(t) + "</option>");
        }
        out.println("</select></div>");

        // Entité
        out.println("<div class=\"form-group\">");
        out.println("<label>Entité / Ministère</label>");
        out.println("<select id=\"fEntite\">");
        out.println("<option value=\"\">-- Toutes --</option>");
        for (Map.Entry<String, String> e : Constantes.SIGLE_DEFINITIONS.entrySet()) {
            String code  = e.getKey();
            String sigle = e.getValue().split(" - ")[0];
            out.println("<option value=\"" + escapeHtml(code) + "\">"
                    + escapeHtml(code) + " - " + escapeHtml(sigle) + "</option>");
        }
        out.println("</select></div>");

        out.println("</div>");

        // Projets
        out.println("<div class=\"form-group form-group-full\">");
        out.println("<label>Projets à inclure dans le rapport</label>");
        out.println("<div class=\"projets-container\" id=\"projetsContainer\">");
        out.println("<div class=\"empty-hint\">");
        out.println("<i class=\"fas fa-info-circle\"></i>");
        out.println("Sélectionnez un <strong>exercice fiscal</strong> et un <strong>type de budget</strong>, "
                + "puis cliquez sur <strong>Charger les projets</strong>.");
        out.println("</div>");
        out.println("</div>");
        out.println("</div>");

        out.println("</div>");

        // Actions
        out.println("<div class=\"filters-actions\">");
        out.println("<button type=\"button\" class=\"btn-secondary\" onclick=\"chargerProjets()\">");
        out.println("<i class=\"fas fa-sync-alt\"></i> Charger les projets");
        out.println("</button>");
        out.println("<button type=\"button\" class=\"btn-secondary\" onclick=\"reinitialiser()\">");
        out.println("<i class=\"fas fa-undo\"></i> Réinitialiser");
        out.println("</button>");
        out.println("<button type=\"button\" class=\"btn-primary\" onclick=\"genererRapport()\">");
        out.println("<i class=\"fas fa-chart-line\"></i> Générer le rapport");
        out.println("</button>");
        out.println("</div>");

        out.println("</div>");
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {

        out.println("<style>");
        out.println(theme.toCss());

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());
        out.println(":root{");
        out.println("  --rouge:              var(--color-primary);");
        out.println("  --rouge-fonce:        var(--color-primary-hover);");
        out.println("  --rouge-clair:        var(--color-primary-subtle);");
        out.println("  --bleu-leger:         var(--color-primary-subtle);");
        out.println("  --bleu-leger-border:  var(--color-primary-disabled);");
        out.println("  --bleu-texte:         var(--color-primary-active);");
        out.println("  --blanc:              var(--color-surface);");
        out.println("  --gris-bg:            var(--color-background-alt);");
        out.println("  --gris-border:        var(--color-border);");
        out.println("  --gris-texte:         var(--color-text-secondary);");
        out.println("  --shadow:             0 2px 8px var(--color-shadow);");
        out.println("  --primary-glow:       rgba(" + primaryRgb + ", 0.25);");
        out.println("  --primary-glow-light: rgba(" + primaryRgb + ", 0.10);");
        out.println("}");

        out.println("*,*::before,*::after{box-sizing:border-box;margin:0;padding:0;}");
        out.println("html,body{margin:0;padding:0;width:100%;height:100vh;overflow:hidden;}");
        out.println("body{font-family:'Inter',-apple-system,sans-serif;"
                + "background:var(--gris-bg);color:var(--color-text-primary);font-size:13px;}");
        out.println(".page{padding:8px;width:100%;height:100vh;display:flex;"
                + "flex-direction:column;gap:8px;overflow:hidden;}");

        out.println(".header{display:flex;justify-content:space-between;align-items:center;"
                + "background:var(--rouge);color:var(--blanc);padding:12px 20px;"
                + "border-radius:6px;box-shadow:var(--shadow);gap:16px;"
                + "flex-wrap:wrap;flex-shrink:0;}");
        out.println(".header-title{font-size:16px;font-weight:800;display:flex;"
                + "align-items:center;gap:10px;}");
        out.println(".header-actions{display:flex;gap:10px;flex-wrap:wrap;}");
        out.println(".btn-print,.btn-back{padding:8px 16px;border-radius:6px;border:none;"
                + "cursor:pointer;font-family:inherit;font-size:12.5px;font-weight:600;"
                + "text-decoration:none;display:inline-flex;align-items:center;gap:8px;"
                + "transition:all .15s;}");
        out.println(".btn-print{background:var(--blanc);color:var(--rouge);}");
        out.println(".btn-print:hover{background:var(--rouge-clair);}");
        out.println(".btn-back{background:rgba(255,255,255,0.15);color:var(--blanc);"
                + "border:1px solid rgba(255,255,255,0.3);}");
        out.println(".btn-back:hover{background:rgba(255,255,255,0.25);}");

        out.println(".filters-card{background:var(--bleu-leger);"
                + "border:1px solid var(--bleu-leger-border);border-radius:6px;"
                + "box-shadow:var(--shadow);overflow:hidden;flex-shrink:0;}");
        out.println(".filters-header{background:var(--rouge);color:var(--blanc);padding:10px 20px;}");
        out.println(".filters-header h3{font-size:13.5px;font-weight:700;"
                + "display:flex;align-items:center;gap:8px;}");
        out.println(".filters-body{padding:14px 20px;}");
        out.println(".filters-grid{display:grid;grid-template-columns:repeat(3,1fr);"
                + "gap:14px;margin-bottom:12px;}");

        out.println(".form-group{display:flex;flex-direction:column;gap:5px;}");
        out.println(".form-group-full{grid-column:1 / -1;}");
        out.println(".form-group label{font-size:11.5px;font-weight:700;"
                + "color:var(--rouge-fonce);text-transform:uppercase;letter-spacing:0.3px;}");
        out.println(".form-group .required{color:var(--rouge);}");
        out.println(".form-group select,.form-group input{padding:8px 12px;"
                + "border:1px solid var(--bleu-leger-border);border-radius:5px;"
                + "font-size:12.5px;font-family:inherit;background:var(--blanc);"
                + "color:var(--color-text-primary);width:100%;}");
        out.println(".form-group select:focus,.form-group input:focus{outline:none;"
                + "border-color:var(--rouge);box-shadow:0 0 0 3px var(--primary-glow-light);}");

        out.println(".projets-container{background:var(--blanc);"
                + "border:1px solid var(--bleu-leger-border);border-radius:5px;"
                + "padding:12px;max-height:200px;overflow-y:auto;}");
        out.println(".projets-container .empty-hint{padding:20px;text-align:center;"
                + "color:var(--gris-texte);font-size:12.5px;}");
        out.println(".projets-container .empty-hint i{font-size:1.4rem;"
                + "color:var(--color-text-disabled);display:block;margin-bottom:8px;}");
        out.println(".projets-toolbar{display:flex;justify-content:space-between;"
                + "align-items:center;padding:6px 4px;border-bottom:1px solid var(--gris-border);"
                + "margin-bottom:8px;flex-wrap:wrap;gap:8px;}");
        out.println(".projets-toolbar .count{font-size:11.5px;color:var(--gris-texte);font-weight:600;}");
        out.println(".projets-toolbar .search-box{flex:1;max-width:280px;position:relative;}");
        out.println(".projets-toolbar .search-box input{width:100%;padding:6px 10px 6px 30px;"
                + "border:1px solid var(--gris-border);border-radius:5px;font-size:12px;"
                + "background:var(--blanc);}");
        out.println(".projets-toolbar .search-box i{position:absolute;left:10px;top:50%;"
                + "transform:translateY(-50%);color:var(--gris-texte);font-size:12px;}");
        out.println(".projets-list{display:grid;grid-template-columns:repeat(auto-fill,minmax(320px,1fr));gap:5px;}");
        out.println(".projet-item{display:flex;align-items:center;gap:10px;padding:7px 10px;"
                + "border-radius:5px;background:var(--blanc);border:1px solid var(--gris-border);"
                + "cursor:pointer;transition:all .12s;}");
        out.println(".projet-item:hover{background:var(--bleu-leger);border-color:var(--rouge);}");
        out.println(".projet-item input[type=checkbox]{width:15px;height:15px;"
                + "cursor:pointer;accent-color:var(--rouge);}");
        out.println(".projet-item .pid{font-family:'Courier New',monospace;font-size:11.5px;"
                + "font-weight:700;color:var(--rouge);min-width:130px;}");
        out.println(".projet-item .activite{font-size:11px;color:var(--gris-texte);flex:1;"
                + "white-space:nowrap;overflow:hidden;text-overflow:ellipsis;}");
        out.println(".select-all-row{display:flex;align-items:center;gap:10px;"
                + "padding:7px 10px;border-radius:5px;background:var(--rouge-clair);"
                + "border:1px solid var(--rouge);cursor:pointer;margin-bottom:8px;"
                + "font-weight:600;font-size:12px;color:var(--rouge-fonce);}");
        out.println(".select-all-row input[type=checkbox]{width:15px;height:15px;"
                + "cursor:pointer;accent-color:var(--rouge);}");

        out.println(".btn-primary,.btn-secondary{padding:9px 20px;border:none;"
                + "border-radius:6px;font-family:inherit;font-size:12.5px;font-weight:700;"
                + "cursor:pointer;display:inline-flex;align-items:center;gap:8px;"
                + "text-decoration:none;transition:all .15s;}");
        out.println(".btn-primary{background:var(--rouge);color:var(--blanc);"
                + "box-shadow:0 3px 8px var(--primary-glow);}");
        out.println(".btn-primary:hover{background:var(--rouge-fonce);transform:translateY(-1px);}");
        out.println(".btn-secondary{background:var(--blanc);color:var(--rouge);"
                + "border:1px solid var(--rouge);}");
        out.println(".btn-secondary:hover{background:var(--rouge-clair);}");
        out.println(".filters-actions{display:flex;gap:10px;justify-content:flex-end;"
                + "flex-wrap:wrap;padding:12px 20px;background:var(--bleu-leger);"
                + "border-top:1px solid var(--bleu-leger-border);}");

        out.println(".results-container{display:flex;flex-direction:column;gap:8px;"
                + "flex:1;min-height:0;overflow:auto;}");
        out.println(".welcome-card{background:var(--blanc);border:1px solid var(--gris-border);"
                + "border-radius:6px;padding:50px 20px;text-align:center;"
                + "box-shadow:var(--shadow);flex:1;display:flex;flex-direction:column;"
                + "align-items:center;justify-content:center;}");
        out.println(".welcome-card i{font-size:3rem;color:var(--rouge);"
                + "opacity:0.4;margin-bottom:16px;}");
        out.println(".welcome-card h3{font-size:18px;font-weight:800;"
                + "color:var(--rouge-fonce);margin-bottom:8px;}");
        out.println(".welcome-card p{color:var(--gris-texte);font-size:13px;"
                + "max-width:500px;margin:0 auto;}");

        out.println(".loading{background:var(--blanc);border:1px solid var(--gris-border);"
                + "border-radius:6px;padding:50px;text-align:center;box-shadow:var(--shadow);"
                + "flex:1;display:flex;flex-direction:column;align-items:center;"
                + "justify-content:center;}");
        out.println(".loading i{font-size:2rem;color:var(--rouge);"
                + "animation:spin 1s linear infinite;}");
        out.println("@keyframes spin{from{transform:rotate(0);}to{transform:rotate(360deg);}}");
        out.println(".loading p{margin-top:12px;color:var(--gris-texte);font-size:13px;}");

        out.println(".alert-error{background:var(--rouge-clair);border:1px solid var(--rouge);"
                + "color:var(--rouge-fonce);padding:14px;border-radius:6px;"
                + "font-size:13px;font-weight:500;}");

        out.println(".section{background:var(--blanc);border:1px solid var(--gris-border);"
                + "border-radius:6px;box-shadow:var(--shadow);overflow:hidden;"
                + "display:flex;flex-direction:column;min-height:0;}");
        out.println(".section-header{background:var(--rouge);color:var(--blanc);"
                + "padding:11px 18px;display:flex;justify-content:space-between;"
                + "align-items:center;gap:12px;flex-wrap:wrap;flex-shrink:0;}");
        out.println(".section-header h2{font-size:13px;font-weight:700;"
                + "display:flex;align-items:center;gap:8px;}");
        out.println(".section-header .badge{background:rgba(255,255,255,0.2);"
                + "padding:3px 10px;border-radius:50px;font-size:11.5px;font-weight:600;}");
        out.println(".section-body{padding:12px 16px;overflow:auto;}");

        out.println(".data-table{width:100%;border-collapse:collapse;font-size:12.5px;}");
        out.println(".data-table thead th{background:var(--bleu-leger);color:var(--rouge-fonce);"
                + "text-align:left;padding:11px 14px;font-weight:700;font-size:11px;"
                + "text-transform:uppercase;letter-spacing:.4px;border-bottom:2px solid var(--rouge);"
                + "white-space:nowrap;position:sticky;top:0;z-index:2;}");
        out.println(".data-table tbody td{padding:10px 14px;border-bottom:1px solid var(--gris-border);"
                + "vertical-align:middle;}");
        out.println(".data-table tbody tr:nth-child(even){background:var(--color-surface-alt);}");
        out.println(".data-table tbody tr:nth-child(odd){background:var(--color-surface);}");
        out.println(".data-table tbody tr:hover{background:var(--rouge-clair);}");
        out.println(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;"
                + "font-family:'Consolas','Monaco',monospace;}");
        out.println(".data-table .center{text-align:center;}");
        out.println(".data-table tfoot td{background:var(--rouge);color:var(--blanc);"
                + "padding:12px 14px;font-weight:700;font-size:12px;border:none;"
                + "font-variant-numeric:tabular-nums;}");

        out.println(".badge-alinea{display:inline-block;background:var(--rouge);"
                + "color:var(--blanc);font-weight:700;padding:3px 10px;border-radius:4px;"
                + "font-size:11.5px;font-family:'Courier New',monospace;}");

        out.println(".hors-perimetre{color:#c00;font-weight:700;}");
        out.println(".badge-warning{display:inline-block;background:#fef3c7;color:#92400e;"
                + "padding:2px 8px;border-radius:4px;font-size:10.5px;font-weight:700;"
                + "border:1px solid #fbbf24;margin-left:6px;}");

        // Layout moderne
        out.println("html,body{width:100%;min-height:100vh;height:auto;"
                + "overflow-x:hidden;overflow-y:auto;}");
        out.println("body{font-size:14px;}");
        out.println(".page{width:100%;min-height:100vh;height:auto;padding:18px;"
                + "display:flex;flex-direction:column;gap:18px;overflow:visible;}");
        out.println(".header{padding:16px 24px;border-radius:10px;}");
        out.println(".header-title{font-size:18px;}");
        out.println(".filters-card{border-radius:10px;box-shadow:0 4px 16px rgba(0,0,0,.06);}");
        out.println(".filters-header{padding:14px 22px;}");
        out.println(".filters-header h3{font-size:15px;}");
        out.println(".filters-body{padding:20px 22px;}");
        out.println(".filters-grid{grid-template-columns:repeat(3,minmax(0,1fr));gap:18px;}");
        out.println(".form-group label{font-size:12px;}");
        out.println(".form-group select{min-height:42px;border-radius:7px;font-size:13px;}");
        out.println(".projets-container{max-height:260px;padding:14px;border-radius:8px;}");
        out.println(".filters-actions{padding:15px 22px;gap:12px;}");
        out.println(".btn-primary,.btn-secondary{padding:11px 20px;border-radius:7px;font-size:13px;}");
        out.println(".results-container{display:flex;flex-direction:column;flex:1 0 auto;"
                + "min-height:300px;height:auto;gap:18px;overflow:visible;}");
        out.println(".section{width:100%;min-height:0;height:auto;overflow:visible;"
                + "border-radius:10px;box-shadow:0 4px 18px rgba(0,0,0,.06);}");
        out.println(".section-header{padding:16px 22px;border-radius:10px 10px 0 0;}");
        out.println(".section-header h2{font-size:15px;}");
        out.println(".section-body{width:100%;padding:18px;overflow-x:auto;overflow-y:visible;}");
        out.println(".data-table{width:100%;min-width:850px;border-collapse:separate;"
                + "border-spacing:0;font-size:13px;}");
        out.println(".data-table thead th{padding:15px 16px;font-size:11px;white-space:nowrap;}");
        out.println(".data-table tbody td{padding:14px 16px;line-height:1.5;}");
        out.println(".data-table tbody tr{transition:background .15s ease;}");
        out.println(".data-table tfoot td{padding:15px 16px;font-size:13px;}");
        out.println(".welcome-card{min-height:300px;border-radius:12px;}");
        out.println(".alert-error{border-radius:9px;padding:18px 22px;}");

        out.println("@media(max-width:1000px){");
        out.println("  .filters-grid{grid-template-columns:repeat(2,minmax(0,1fr));}");
        out.println("}");

        out.println("@media(max-width:650px){");
        out.println("  .page{padding:9px;gap:12px;}");
        out.println("  .header{padding:13px;}");
        out.println("  .header-title{font-size:14px;}");
        out.println("  .header-actions{width:100%;}");
        out.println("  .filters-grid{grid-template-columns:1fr;}");
        out.println("  .filters-body{padding:14px;}");
        out.println("  .filters-actions{justify-content:stretch;padding:12px;}");
        out.println("  .filters-actions button{flex:1;justify-content:center;}");
        out.println("  .section-body{padding:10px;}");
        out.println("  .section-header{padding:13px;}");
        out.println("}");

        out.println(".print-only{display:none;}");
        out.println("@media print{");
        out.println("  @page{size:A4 landscape;margin:0;}");
        out.println("  *,*::before,*::after{-webkit-print-color-adjust:exact !important;"
                + "print-color-adjust:exact !important;}");
        out.println("  html,body{height:auto !important;overflow:visible !important;"
                + "background:#fff !important;margin:0 !important;padding:0 !important;}");
        out.println("  .page{height:auto !important;padding:0 !important;"
                + "gap:0 !important;display:block !important;}");
        out.println("  .ecran-only,.header,.filters-card,.filters-actions,.welcome-card,"
                + ".loading,.alert-error,.btn-print,.btn-back,.btn-primary,.btn-secondary,"
                + ".section-header,button,select,input{display:none !important;}");
        out.println("  a,a:link,a:visited,a:hover,a:active{color:inherit !important;"
                + "text-decoration:none !important;pointer-events:none !important;"
                + "background:transparent !important;border:none !important;"
                + "font-weight:inherit !important;}");
        out.println("  .print-only{display:block !important;}");
        out.println("  .print-header{position:fixed;top:0;left:0;right:0;height:90px;"
                + "background:#fff;z-index:1000;padding:0 12mm;}");
        out.println("  .print-footer{position:fixed;bottom:0;left:0;right:0;height:70px;"
                + "background:#fff;z-index:1000;padding:0 12mm;}");
        out.println("  .results-container{padding:100px 12mm 80px 12mm !important;"
                + "display:block !important;overflow:visible !important;height:auto !important;}");
        out.println("  .section{border:1px solid #ccc !important;box-shadow:none !important;"
                + "page-break-inside:avoid;margin-bottom:12px;}");
        out.println("  .data-table{font-size:10.5px;}");
        out.println("  .data-table thead th{background:#f0f0f0 !important;color:#000 !important;}");
        out.println("  .data-table tfoot td{background:var(--rouge) !important;color:#fff !important;}");
        out.println("}");

        out.println("</style>");
    }

    // ============================================================
    // SCRIPT — filtrage strict côté client + affichage alinéas
    // ============================================================
    private void printScript(PrintWriter out, String ctx) {

        out.println("<script>");
        out.println("(function(){");
        out.println("  'use strict';");
        out.println("  var API = window.__API__;");
        out.println("  var ENTITE_FILTRE = '';");   // 4 chiffres, mis à jour à chaque action
        out.println("");

        out.println("  function injecterPrintTemplates(){");
        out.println("    var h = document.getElementById('printHeader');");
        out.println("    var f = document.getElementById('printFooter');");
        out.println("    if (h) h.innerHTML = window.__PRINT_HEADER__ || '';");
        out.println("    if (f) f.innerHTML = window.__PRINT_FOOTER__ || '';");
        out.println("  }");

        out.println("  function $(id){ return document.getElementById(id); }");

        out.println("  function esc(s){");
        out.println("    return String(s == null ? '' : s).replace(/[&<>\"']/g, function(c){");
        out.println("      return {'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;',\"'\":'&#39;'}[c];");
        out.println("    });");
        out.println("  }");

        out.println("  function fmtMontant(n){");
        out.println("    if (n == null || isNaN(n)) return '—';");
        out.println("    return Number(n).toLocaleString('fr-FR',");
        out.println("      {minimumFractionDigits:2,maximumFractionDigits:2}) + ' HTG';");
        out.println("  }");

        out.println("  function fmtPoids(n){");
        out.println("    if (n == null || isNaN(n)) return '0 %';");
        out.println("    return Number(n).toFixed(2) + ' %';");
        out.println("  }");

        // Détermine si un projetId commence par l'entité filtrée
        out.println("  function estDansPerimetre(projetId){");
        out.println("    if (!ENTITE_FILTRE) return true;");   // pas de filtre → tout OK
        out.println("    if (!projetId) return false;");
        out.println("    return String(projetId).substring(0, 4) === ENTITE_FILTRE;");
        out.println("  }");

        // ============================================================
        //  CHARGER LES PROJETS
        // ============================================================
        out.println("  window.chargerProjets = function(){");

        out.println("    var exercice = $('fExercice').value;");
        out.println("    var typeBudget = $('fTypeBudget').value;");
        out.println("    var entite = $('fEntite').value;");

        out.println("    if (!exercice) { alert('Veuillez sélectionner un exercice fiscal.'); return; }");
        out.println("    if (!typeBudget) { alert('Veuillez sélectionner un type de budget.'); return; }");

        out.println("    ENTITE_FILTRE = entite || '';");

        out.println("    var c = $('projetsContainer');");
        out.println("    c.innerHTML = '<div class=\"empty-hint\"><i class=\"fas fa-spinner fa-spin\"></i> Chargement des projets…</div>';");

        out.println("    var url = API + '?exercice=' + encodeURIComponent(exercice)");
        out.println("      + '&typeBudget=' + encodeURIComponent(typeBudget)");
        out.println("      + (entite ? '&entite=' + encodeURIComponent(entite) : '');");

        out.println("    fetch(url, {credentials:'same-origin'})");
        out.println("      .then(function(r){ if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })");
        out.println("      .then(function(res){ renderProjets(res.data); })");
        out.println("      .catch(function(e){");
        out.println("        c.innerHTML = '<div class=\"empty-hint\">Erreur : ' + esc(e.message) + '</div>';");
        out.println("      });");

        out.println("  };");

        // ============================================================
        //  RENDU DES PROJETS — filtrage strict
        // ============================================================
        out.println("  function renderProjets(data){");

        out.println("    var c = $('projetsContainer');");
        out.println("    var options = (data && data.options) || {};");
        out.println("    var list = options.projets || [];");

        // ⬇️ FILTRAGE STRICT : ne garder que les projets dont les 4 premiers chiffres = ENTITE_FILTRE
        out.println("    if (ENTITE_FILTRE) {");
        out.println("      list = list.filter(function(item){");
        out.println("        var parts = String(item).split('|');");
        out.println("        var id = parts[0] || '';");
        out.println("        return id.substring(0, 4) === ENTITE_FILTRE;");
        out.println("      });");
        out.println("    }");

        out.println("    if (!list.length) {");
        out.println("      c.innerHTML = '<div class=\"empty-hint\"><i class=\"fas fa-info-circle\"></i>"
                + " Aucun projet trouvé pour ces critères (exercice + entité + type de budget).</div>';");
        out.println("      return;");
        out.println("    }");

        out.println("    var html = '';");

        out.println("    html += '<div class=\"projets-toolbar\">';");
        out.println("    html += '<span class=\"count\">' + list.length + ' projet(s) disponible(s)</span>';");
        out.println("    html += '<div class=\"search-box\"><i class=\"fas fa-search\"></i>';");
        out.println("    html += '<input type=\"text\" id=\"projetsSearch\" placeholder=\"Filtrer…\" oninput=\"filtrerProjets()\"></div>';");
        out.println("    html += '</div>';");

        out.println("    html += '<label class=\"select-all-row\">';");
        out.println("    html += '<input type=\"checkbox\" id=\"selectAll\" onchange=\"toggleAll(this.checked)\">';");
        out.println("    html += ' Tout sélectionner</label>';");

        out.println("    html += '<div class=\"projets-list\" id=\"projetsList\">';");

        out.println("    list.forEach(function(item){");
        out.println("      var parts = item.split('|');");
        out.println("      var id = parts[0] || '';");
        out.println("      var lib = parts[1] || id;");
        out.println("      html += '<label class=\"projet-item\" data-search=\"' + esc((id + ' ' + lib).toLowerCase()) + '\">';");
        out.println("      html += '<input type=\"checkbox\" class=\"projet-cb\" value=\"' + esc(id) + '\">';");
        out.println("      html += '<span class=\"pid\">' + esc(id) + '</span>';");
        out.println("      html += '<span class=\"activite\">' + esc(lib) + '</span>';");
        out.println("      html += '</label>';");
        out.println("    });");

        out.println("    html += '</div>';");
        out.println("    c.innerHTML = html;");
        out.println("  }");

        out.println("  window.filtrerProjets = function(){");
        out.println("    var search = $('projetsSearch');");
        out.println("    if (!search) return;");
        out.println("    var q = (search.value || '').toLowerCase();");
        out.println("    document.querySelectorAll('#projetsList .projet-item').forEach(function(el){");
        out.println("      var s = el.getAttribute('data-search') || '';");
        out.println("      el.style.display = (!q || s.indexOf(q) >= 0) ? '' : 'none';");
        out.println("    });");
        out.println("  };");

        out.println("  window.toggleAll = function(v){");
        out.println("    document.querySelectorAll('.projet-cb').forEach(function(cb){ cb.checked = v; });");
        out.println("  };");

        // ============================================================
        //  GÉNÉRER LE RAPPORT
        // ============================================================
        out.println("  window.genererRapport = function(){");

        out.println("    var exercice = $('fExercice').value;");
        out.println("    var typeBudget = $('fTypeBudget').value;");
        out.println("    var entite = $('fEntite').value;");

        out.println("    if (!exercice) { alert('Veuillez sélectionner un exercice fiscal.'); return; }");
        out.println("    if (!typeBudget) { alert('Veuillez sélectionner un type de budget.'); return; }");

        out.println("    ENTITE_FILTRE = entite || '';");

        out.println("    var ids = [];");
        out.println("    document.querySelectorAll('.projet-cb:checked').forEach(function(cb){");
        out.println("      ids.push(cb.value);");
        out.println("    });");

        out.println("    if (!ids.length) { alert('Veuillez sélectionner au moins un projet.'); return; }");

        out.println("    var params = new URLSearchParams();");
        out.println("    params.set('exercice', exercice);");
        out.println("    params.set('typeBudget', typeBudget);");
        out.println("    if (entite) params.set('entite', entite);");
        out.println("    ids.forEach(function(id){ params.append('projetId', id); });");

        out.println("    var r = $('resultats');");
        out.println("    r.innerHTML = '<div class=\"loading\"><i class=\"fas fa-circle-notch fa-spin\"></i><p>Génération du rapport…</p></div>';");

        out.println("    fetch(API + '?' + params.toString(), {credentials:'same-origin'})");
        out.println("      .then(function(res){ if (!res.ok) throw new Error('HTTP ' + res.status); return res.json(); })");
        out.println("      .then(function(res){ renderRapport(res.data); })");
        out.println("      .catch(function(e){ r.innerHTML = '<div class=\"alert-error\">Erreur : ' + esc(e.message) + '</div>'; });");

        out.println("  };");

        // ============================================================
        //  RENDU DU RAPPORT — filtrage strict + alinéas
        // ============================================================
        out.println("  function renderRapport(data){");

        out.println("    var r = $('resultats');");
        out.println("    var synthese = (data && data.synthese) || [];");
        out.println("    var reamenagements = (data && data.reamenagements) || [];");

        out.println("    if (!synthese.length && !reamenagements.length) {");
        out.println("      r.innerHTML = '<div class=\"alert-error\">Aucune donnée disponible pour cette sélection.</div>';");
        out.println("      return;");
        out.println("    }");

        out.println("    var html = '';");

        // ----- Synthèse (déjà filtrée côté serveur sur projetIdSource) -----
        out.println("    if (synthese.length > 0) {");
        out.println("      html += '<div class=\"section\">';");
        out.println("      html += '<div class=\"section-header\"><h2><i class=\"fas fa-chart-pie\"></i> Synthèse par projet</h2>';");
        out.println("      html += '<span class=\"badge\">' + synthese.length + ' élément(s)</span></div>';");
        out.println("      html += '<div class=\"section-body\"><table class=\"data-table\">';");
        out.println("      html += '<thead><tr><th>Code / Projet</th><th>Libellé</th>';");
        out.println("      html += '<th class=\"center\">Réaménagements</th>';");
        out.println("      html += '<th class=\"right\">Montant Total</th><th class=\"center\">Poids</th></tr></thead><tbody>';");

        out.println("      var totalMontantGen = 0;");

        out.println("      synthese.forEach(function(s){");
        out.println("        var m = Number(s.montantTotal || 0);");
        out.println("        totalMontantGen += m;");
        out.println("        var p = Number(s.poids || 0);");
        // Marquer hors périmètre si code ne commence pas par ENTITE_FILTRE
        out.println("        var hors = !estDansPerimetre(s.code);");
        out.println("        html += '<tr>';");
        out.println("        html += '<td><strong' + (hors ? ' class=\"hors-perimetre\"' : '') + '>' + esc(s.code) + '</strong>';");
        out.println("        if (hors) html += '<span class=\"badge-warning\">HORS PÉRIMÈTRE</span>';");
        out.println("        html += '</td>';");
        out.println("        html += '<td>' + esc(s.libelle) + '</td>';");
        out.println("        html += '<td class=\"center\">' + esc(s.nbReamenagements) + '</td>';");
        out.println("        html += '<td class=\"right\">' + fmtMontant(m) + '</td>';");
        out.println("        html += '<td class=\"center\">' + fmtPoids(p) + '</td>';");
        out.println("        html += '</tr>';");
        out.println("      });");

        out.println("      html += '</tbody><tfoot><tr><td colspan=\"3\">Total Général</td>';");
        out.println("      html += '<td class=\"right\">' + fmtMontant(totalMontantGen) + '</td><td></td></tr></tfoot>';");
        out.println("      html += '</table></div></div>';");
        out.println("    }");

        // ----- Détail avec Alinéas et marquage hors périmètre -----
        out.println("    if (reamenagements.length > 0) {");

        out.println("      html += '<div class=\"section\" style=\"margin-top:15px;\">';");
        out.println("      html += '<div class=\"section-header\"><h2><i class=\"fas fa-list\"></i> Détail des transferts</h2>';");
        out.println("      html += '<span class=\"badge\">' + reamenagements.length + ' réaménagement(s)</span></div>';");

        out.println("      html += '<div class=\"section-body\"><table class=\"data-table\"><thead><tr>';");
        out.println("      html += '<th>ID</th><th>Source</th><th>Destination</th><th>Type</th>';");
        out.println("      html += '<th class=\"right\">Montant Total</th><th>Alinéas</th><th>Motif</th>';");
        out.println("      html += '</tr></thead><tbody>';");

        out.println("      reamenagements.forEach(function(ream){");

        // ⬇️ Marquer source/destination hors périmètre
        out.println("        var srcHors = !estDansPerimetre(ream.projetIdSource);");
        out.println("        var dstHors = !estDansPerimetre(ream.projetIdDestination);");

        out.println("        html += '<tr>';");
        out.println("        html += '<td><strong>#' + esc(ream.id) + '</strong></td>';");

        out.println("        html += '<td><small><strong' + (srcHors ? ' class=\"hors-perimetre\"' : '') + '>'");
        out.println("             + esc(ream.projetIdSource) + '</strong>';");
        out.println("        if (srcHors) html += '<span class=\"badge-warning\">HORS PÉRIMÈTRE</span>';");
        out.println("        html += '<br>' + esc(ream.libelleProjet) + '</small></td>';");

        out.println("        html += '<td><small><strong' + (dstHors ? ' class=\"hors-perimetre\"' : '') + '>'");
        out.println("             + esc(ream.projetIdDestination) + '</strong>';");
        out.println("        if (dstHors) html += '<span class=\"badge-warning\">HORS PÉRIMÈTRE</span>';");
        out.println("        html += '</small></td>';");

        out.println("        html += '<td>' + esc(ream.typeReamenagement) + '</td>';");
        out.println("        html += '<td class=\"right\">' + fmtMontant(ream.montantTotal) + '</td>';");

        // Alinéas
        out.println("        var lignes = ream.lignes || [];");
        out.println("        var sources = lignes.filter(function(l){ return l.sens === 'SOURCE'; });");
        out.println("        var dests   = lignes.filter(function(l){ return l.sens === 'DEST'; });");
        out.println("        var alineasHtml = '';");
        out.println("        if (sources.length) {");
        out.println("          alineasHtml += '<div style=\"margin-bottom:4px;\"><strong>Source :</strong> ';");
        out.println("          alineasHtml += sources.map(function(l){");
        out.println("            return '<span class=\"badge-alinea\">Alinéa ' + esc(l.alineaId) + '</span> ' + fmtMontant(l.montant);");
        out.println("          }).join(' &nbsp; ');");
        out.println("          alineasHtml += '</div>';");
        out.println("        }");
        out.println("        if (dests.length) {");
        out.println("          alineasHtml += '<div><strong>Destination :</strong> ';");
        out.println("          alineasHtml += dests.map(function(l){");
        out.println("            return '<span class=\"badge-alinea\">Alinéa ' + esc(l.alineaId) + '</span> ' + fmtMontant(l.montant);");
        out.println("          }).join(' &nbsp; ');");
        out.println("          alineasHtml += '</div>';");
        out.println("        }");
        out.println("        if (!alineasHtml) alineasHtml = '<em style=\"color:#999;\">—</em>';");
        out.println("        html += '<td>' + alineasHtml + '</td>';");

        out.println("        html += '<td><small>' + esc(ream.motif) + '</small></td>';");
        out.println("        html += '</tr>';");
        out.println("      });");

        out.println("      html += '</tbody></table></div></div>';");
        out.println("    }");
        out.println("    r.innerHTML = html;");
        out.println("  }");

        // ============================================================
        //  RÉINITIALISER
        // ============================================================
        out.println("  window.reinitialiser = function(){");
        out.println("    ENTITE_FILTRE = '';");
        out.println("    $('fExercice').value = '';");
        out.println("    $('fTypeBudget').value = '';");
        out.println("    $('fEntite').value = '';");
        out.println("    $('projetsContainer').innerHTML = '<div class=\"empty-hint\">'");
        out.println("      + '<i class=\"fas fa-info-circle\"></i> Sélectionnez un <strong>exercice fiscal</strong> '");
        out.println("      + 'et un <strong>type de budget</strong>, puis cliquez sur <strong>Charger les projets</strong>.'");
        out.println("      + '</div>';");
        out.println("    $('resultats').innerHTML = '<div class=\"welcome-card ecran-only\">'");
        out.println("      + '<i class=\"fas fa-file-alt\"></i><h3>Rapports &amp; Réaménagements</h3>'");
        out.println("      + '<p>Sélectionnez un exercice fiscal et un type de budget, puis choisissez les projets '");
        out.println("      + 'à inclure dans le rapport.</p></div>';");
        out.println("  };");

        // ============================================================
        //  IMPRIMER
        // ============================================================
        out.println("  window.imprimerRapport = function(){");
        out.println("    injecterPrintTemplates();");
        out.println("    setTimeout(function(){ window.print(); }, 30);");
        out.println("  };");

        out.println("  document.addEventListener('DOMContentLoaded', injecterPrintTemplates);");
        out.println("})();");
        out.println("</script>");
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String jsonString(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                case '\b': sb.append("\\b");  break;
                case '\f': sb.append("\\f");  break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
        return sb.toString();
    }
}