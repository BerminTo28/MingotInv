import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-affaires-technicien")
public class UIAffaireTechnicien extends HttpServlet {

    private final HandlerAffaireTechnicien handler = new HandlerAffaireTechnicien();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("currentUser") == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("techniciendossiers")) {
            response.sendRedirect(request.getContextPath() + "/dashboard?error=Acces+refuse");
            return;
        }

        String action   = request.getParameter("action");
        String idParam  = request.getParameter("id");
        String successMsg = request.getParameter("success");
        String errorMsg   = request.getParameter("error");

        // ============================================================
        //  2) Action DELETE : vérification hasDelete AVANT toute action
        // ============================================================
        if ("delete".equals(action) && idParam != null) {
            if (!currentAcces.hasDelete("techniciendossiers")) {
                response.sendRedirect(request.getContextPath()
                        + "/ui-affaires-technicien?error=Droit+de+suppression+requis");
                return;
            }
            try {
                int id = Integer.parseInt(idParam);
                handler.supprimer(id, currentUser.getEmail());
                response.sendRedirect(request.getContextPath()
                        + "/ui-affaires-technicien?success=Suppression+reussie");
                return;
            } catch (NumberFormatException e) {
                response.sendRedirect(request.getContextPath()
                        + "/ui-affaires-technicien?error=Identifiant+invalide");
                return;
            }
        }

        List<AffairesTechniciens> dossiers = handler.listerParUtilisateur(currentUser.getEmail());

        // ✅ Thème admin (cache 60s, fallback resolver)
        ThemeDefined theme = chargerTheme(request);

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");

        try (PrintWriter out = response.getWriter()) {
            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"fr\">");
            out.println("<head>");
            out.println("<meta charset=\"UTF-8\">");
            out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
            out.println("<title>Mes Dossiers Techniques - DASIP</title>");
            out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");
            out.println("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");

            printStyles(out, theme);

            out.println("</head>");
            out.println("<body>");

            // HEADER
            out.println("<div class=\"header\">");
            out.println("<h1><i class=\"fas fa-folder-open\"></i> Mes Dossiers Techniques</h1>");
            out.println("<p>Gestion des dossiers d'analyse technique des investissements</p>");
            out.println("</div>");

            // CONTAINER
            out.println("<div class=\"container\">");

            if (successMsg != null) {
                out.println("<div class=\"alert alert-success\"><i class=\"fas fa-check-circle\"></i> "
                        + escapeHtml(successMsg.replace("+", " ")) + "</div>");
            }
            if (errorMsg != null) {
                out.println("<div class=\"alert alert-error\"><i class=\"fas fa-exclamation-circle\"></i> "
                        + escapeHtml(errorMsg.replace("+", " ")) + "</div>");
            }

            // Barre d'actions
            out.println("<div class=\"actions-bar\">");
            out.println("<div class=\"left\">");
            if (currentAcces.hasCreate("techniciendossiers")) {
                out.println("<a href=\"" + request.getContextPath()
                        + "/ui-affaire-technicien-formulaire\" class=\"btn btn-success\">"
                        + "<i class=\"fas fa-plus\"></i> Nouveau Dossier</a>");
            }
            out.println("</div>");
            out.println("<div>");
            out.println("<span class=\"count-badge\"><i class=\"fas fa-file-alt\"></i> Total : "
                    + dossiers.size() + " dossier(s)</span>");
            out.println("</div>");
            out.println("</div>");

            if (dossiers.isEmpty()) {
                out.println("<div class=\"empty-state\">");
                out.println("<i class=\"fas fa-inbox\"></i>");
                out.println("<h3>Aucun dossier technique</h3>");
                out.println("<p>Cliquez sur <strong>Nouveau Dossier</strong> pour créer votre premier dossier d'analyse technique.</p>");
                out.println("</div>");
            } else {
                out.println("<div class=\"table-container\">");
                out.println("<table class=\"table\">");
                out.println("<thead>");
                out.println("<tr>");
                out.println("<th>ID</th>");
                out.println("<th>Projet</th>");
                out.println("<th>Titre</th>");
                out.println("<th>Statut</th>");
                out.println("<th>Demandeur</th>");
                out.println("<th>Montant Demande</th>");
                out.println("<th>Actions</th>");
                out.println("</tr>");
                out.println("</thead>");
                out.println("<tbody>");

                for (AffairesTechniciens a : dossiers) {
                    String statut = a.getStatutDossier() != null ? a.getStatutDossier() : "NON DEFINI";
                    String badgeClass;
                    badgeClass = switch (statut.toUpperCase()) {
                        case "EN ATTENTE" -> "badge-attente";
                        case "EN COURS"   -> "badge-cours";
                        case "TRAITE"     -> "badge-traite";
                        case "BLOQUE"     -> "badge-bloque";
                        default           -> "badge-default";
                    };

                    String nomDemandeur    = a.getNomDemandeur()    != null ? a.getNomDemandeur()    : "-";
                    String prenomDemandeur = a.getPrenomDemandeur() != null ? a.getPrenomDemandeur() : "";
                    String demandeurFull   = nomDemandeur + " " + prenomDemandeur;

                    out.println("<tr>");
                    out.println("<td>" + a.getId() + "</td>");
                    out.println("<td>" + escapeHtml(a.getProjetId()   != null ? a.getProjetId()   : "-") + "</td>");
                    out.println("<td style=\"text-align:left;\">"
                            + escapeHtml(a.getTitreProjet() != null ? a.getTitreProjet() : "-") + "</td>");
                    out.println("<td><span class=\"badge " + badgeClass + "\">"
                            + escapeHtml(statut) + "</span></td>");
                    out.println("<td>" + escapeHtml(demandeurFull) + "</td>");
                    out.println("<td>" + String.format("%,d", a.getMontantDemande()) + " Gdes</td>");
                    out.println("<td class=\"actions-cell\">");

                    if (currentAcces.hasModify("techniciendossiers")) {
                        out.println("<a href=\"" + request.getContextPath()
                                + "/ui-affaire-technicien-formulaire?id=" + a.getId()
                                + "\" class=\"btn btn-primary btn-sm\" title=\"Modifier\">"
                                + "<i class=\"fas fa-edit\"></i></a>");
                    }

                    out.println("<a href=\"" + request.getContextPath()
                            + "/ui-affaire-technicien-detail?id=" + a.getId()
                            + "\" class=\"btn btn-secondary btn-sm\" title=\"Détails\">"
                            + "<i class=\"fas fa-eye\"></i></a>");

                    if (currentAcces.hasDelete("techniciendossiers")) {
                        String deleteUrl = request.getContextPath()
                                + "/ui-affaires-technicien?action=delete&id=" + a.getId();
                        out.println("<a href=\"" + deleteUrl
                                + "\" class=\"btn btn-danger btn-sm\" title=\"Supprimer\""
                                + " onclick=\"return confirm('Supprimer définitivement ce dossier ?')\">"
                                + "<i class=\"fas fa-trash-alt\"></i></a>");
                    }

                    out.println("</td>");
                    out.println("</tr>");
                }

                out.println("</tbody>");
                out.println("</table>");
                out.println("</div>");
            }

            out.println("</div>"); // fin container

            // FOOTER
            out.println("<div class=\"footer\">");
            out.println("<div><i class=\"fas fa-building\"></i> DASIP - République d'Haïti</div>");
            out.println("<a href=\"" + request.getContextPath()
                    + "/dashboard\" class=\"btn-exit\"><i class=\"fas fa-arrow-left\"></i> RETOUR TABLEAU DE BORD</a>");
            out.println("<div><i class=\"fas fa-user\"></i> "
                    + escapeHtml(currentUser.getNom()) + " "
                    + escapeHtml(currentUser.getPrenom()) + "</div>");
            out.println("</div>");

            out.println("</body>");
            out.println("</html>");
        }
    }


    private ThemeDefined chargerTheme(HttpServletRequest request) {
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        String primaryRgb     = ThemeConfig.rgb(theme.getPrimaire());
        String successRgb     = ThemeConfig.rgb(theme.get("success"));
        String errorRgb       = ThemeConfig.rgb(theme.get("error"));
        out.println("<style>");
        out.println(theme.toCss());
        out.println(":root {");
        out.println("  --header-bg-start:     var(--color-primary-active);");
        out.println("  --header-bg-end:       var(--color-primary);");
        out.println("  --header-border:       var(--color-accent);");
        // Surfaces
        out.println("  --bg-page:             var(--color-background-alt);");
        out.println("  --bg-card:             var(--color-surface);");
        out.println("  --bg-soft:             var(--color-surface-alt);");
        out.println("  --bg-hover:            var(--color-surface-hover);");
        // Texte
        out.println("  --txt-main:            var(--color-text-primary);");
        out.println("  --txt-soft:            var(--color-text-secondary);");
        out.println("  --txt-on-dark:         var(--color-text-on-primary);");
        // Bordures
        out.println("  --bdr:                 var(--color-border);");
        out.println("  --bdr-strong:          var(--color-accent);");
        // Boutons sémantiques
        out.println("  --btn-primary:         var(--color-primary);");
        out.println("  --btn-primary-hover:   var(--color-primary-hover);");
        out.println("  --btn-success:         var(--color-success);");
        out.println("  --btn-success-hover:   var(--color-success-hover);");
        out.println("  --btn-secondary:       var(--color-text-secondary);");
        out.println("  --btn-secondary-hover: var(--color-text-primary);");
        out.println("  --btn-danger:          var(--color-error);");
        out.println("  --btn-danger-hover:    var(--color-error-hover);");
        // Halos (calculés depuis le thème)
        out.println("  --shadow-container:    0 4px 15px rgba(" + primaryRgb + ", 0.05);");
        out.println("  --shadow-primary:      0 4px 10px rgba(" + primaryRgb + ", 0.30);");
        out.println("  --shadow-success:      0 4px 10px rgba(" + successRgb + ", 0.30);");
        out.println("  --shadow-danger:       0 4px 10px rgba(" + errorRgb   + ", 0.30);");
        out.println("}");

        // 3) Reset & layout
        out.println("* { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', sans-serif; }");
        out.println("body { background: var(--bg-page); color: var(--txt-main); "
                + "min-height: 100vh; display: flex; flex-direction: column; }");

        // 4) Header (gradient institutionnel + bordure)
        out.println(".header { background: linear-gradient(135deg, "
                + "var(--header-bg-start), var(--header-bg-end)); "
                + "padding: 20px 40px; border-bottom: 3px solid var(--header-border); "
                + "text-align: center; }");
        out.println(".header h1 { color: var(--txt-on-dark); font-size: 1.6rem; margin-bottom: 4px; }");
        out.println(".header p { color: var(--txt-on-dark); opacity: 0.9; font-size: 0.9rem; }");

        // 5) Container
        out.println(".container { width: 98%; margin: 20px auto; padding: 20px; "
                + "background: var(--bg-card); border-radius: 12px; "
                + "box-shadow: var(--shadow-container); flex: 1; }");

        // 6) Barre d'actions
        out.println(".actions-bar { display: flex; justify-content: space-between; "
                + "align-items: center; margin-bottom: 25px; flex-wrap: wrap; gap: 15px; }");
        out.println(".actions-bar .left { display: flex; align-items: center; gap: 15px; }");

        // 7) Boutons
        out.println(".btn { padding: 10px 20px; border: none; border-radius: 8px; "
                + "font-weight: 600; font-size: 0.85rem; cursor: pointer; "
                + "text-decoration: none; display: inline-flex; align-items: center; "
                + "gap: 8px; transition: all 0.2s ease; }");
        out.println(".btn-success { background: var(--btn-success); color: var(--txt-on-dark); }");
        out.println(".btn-success:hover { background: var(--btn-success-hover); "
                + "transform: translateY(-2px); box-shadow: var(--shadow-success); }");
        out.println(".btn-primary { background: var(--btn-primary); color: var(--txt-on-dark); }");
        out.println(".btn-primary:hover { background: var(--btn-primary-hover); "
                + "transform: translateY(-2px); box-shadow: var(--shadow-primary); }");
        out.println(".btn-secondary { background: var(--btn-secondary); color: var(--txt-on-dark); }");
        out.println(".btn-secondary:hover { background: var(--btn-secondary-hover); "
                + "transform: translateY(-2px); }");
        out.println(".btn-danger { background: var(--btn-danger); color: var(--txt-on-dark); }");
        out.println(".btn-danger:hover { background: var(--btn-danger-hover); "
                + "transform: translateY(-2px); box-shadow: var(--shadow-danger); }");
        out.println(".btn-sm { padding: 6px 12px; font-size: 0.75rem; }");

        // 8) Tableau
        out.println(".table-container { overflow-x: auto; }");
        out.println(".table { width: 100%; border-collapse: collapse; margin-top: 10px; "
                + "font-size: 0.85rem; }");
        out.println(".table th { background: var(--bg-soft); color: var(--txt-main); "
                + "font-weight: 600; padding: 12px 10px; text-align: center; "
                + "border-bottom: 2px solid var(--bdr-strong); }");
        out.println(".table td { padding: 10px; text-align: center; "
                + "border-bottom: 1px solid var(--bdr); color: var(--txt-main); }");
        out.println(".table tr:hover { background: var(--bg-hover); }");

        // 9) Badges (sémantiques du thème)
        out.println(".badge { display: inline-block; padding: 4px 12px; border-radius: 20px; "
                + "font-size: 0.7rem; font-weight: 600; text-transform: uppercase; "
                + "letter-spacing: 0.3px; }");
        out.println(".badge-attente { background: var(--color-warning); "
                + "color: var(--color-black); }");
        out.println(".badge-cours { background: var(--color-info); "
                + "color: var(--txt-on-dark); }");
        out.println(".badge-traite { background: var(--color-success); "
                + "color: var(--txt-on-dark); }");
        out.println(".badge-bloque { background: var(--color-error); "
                + "color: var(--txt-on-dark); }");
        out.println(".badge-default { background: var(--bg-soft); color: var(--txt-soft); }");

        out.println(".actions-cell { display: flex; gap: 6px; justify-content: center; flex-wrap: wrap; }");

        // 10) Footer
        out.println(".footer { background: var(--header-bg-start); color: var(--txt-on-dark); "
                + "padding: 12px 40px; display: flex; justify-content: space-between; "
                + "align-items: center; flex-wrap: wrap; gap: 10px; margin-top: auto; }");
        out.println(".footer .btn-exit { background: var(--btn-primary); "
                + "color: var(--txt-on-dark); border: none; border-radius: 8px; "
                + "padding: 8px 24px; font-weight: 600; cursor: pointer; "
                + "text-decoration: none; transition: background 0.2s; }");
        out.println(".footer .btn-exit:hover { background: var(--btn-primary-hover); }");

        // 11) Alertes (sémantiques thème)
        out.println(".alert { padding: 12px 20px; border-radius: 8px; margin-bottom: 20px; "
                + "font-weight: 500; display: flex; align-items: center; gap: 10px; }");
        out.println(".alert-success { background: var(--color-alert-success-bg); "
                + "color: var(--color-alert-success-text); "
                + "border-left: 4px solid var(--color-alert-success-border); }");
        out.println(".alert-error { background: var(--color-alert-error-bg); "
                + "color: var(--color-alert-error-text); "
                + "border-left: 4px solid var(--color-alert-error-border); }");
        out.println(".alert i { font-size: 1.2rem; }");

        // 12) Empty state
        out.println(".empty-state { text-align: center; padding: 60px 20px; "
                + "color: var(--txt-soft); }");
        out.println(".empty-state i { font-size: 4rem; color: var(--color-primary); "
                + "margin-bottom: 20px; }");
        out.println(".empty-state h3 { font-size: 1.3rem; margin-bottom: 10px; "
                + "color: var(--txt-main); }");
        out.println(".empty-state p { font-size: 0.95rem; }");

        out.println(".count-badge { background: var(--bg-soft); padding: 4px 14px; "
                + "border-radius: 20px; font-size: 0.8rem; font-weight: 600; "
                + "color: var(--txt-soft); }");

        // 13) Responsive
        out.println("@media (max-width: 768px) {");
        out.println("  .header { padding: 15px 20px; }");
        out.println("  .container { margin: 10px; padding: 15px; width: 100%; }");
        out.println("  .actions-bar { flex-direction: column; align-items: stretch; }");
        out.println("  .actions-bar .left { justify-content: center; }");
        out.println("  .table { font-size: 0.75rem; }");
        out.println("  .table th, .table td { padding: 6px; }");
        out.println("  .footer { flex-direction: column; text-align: center; }");
        out.println("}");

        out.println("</style>");
    }


    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}