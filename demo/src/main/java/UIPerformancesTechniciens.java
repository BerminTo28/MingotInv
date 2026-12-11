import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-performances-techniciens")
public class UIPerformancesTechniciens extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIPerformancesTechniciens.class.getName());

    private final AffairesTechniciensManager manager = new AffairesTechniciensManager();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // -------- Session & droits --------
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
        ThemeDefined theme = chargerTheme(request);

        // -------- Filtre --------
        String techParam = request.getParameter("technicien");
        final String selectedTechnicien =
                (techParam == null || techParam.trim().isEmpty()) ? "Tous" : techParam;

        // -------- Données --------
        List<AffairesTechniciens> allAffaires = manager.findAll();
        if (allAffaires == null) allAffaires = new ArrayList<>();

        List<AffairesTechniciens> filteredAffaires;
        if ("Tous".equals(selectedTechnicien)) {
            filteredAffaires = allAffaires;
        } else {
            filteredAffaires = allAffaires.stream()
                    .filter(a -> selectedTechnicien.equalsIgnoreCase(a.getUserEmail()))
                    .collect(Collectors.toList());
        }

        // -------- KPI --------
        String meilleurTechnicien = calculerMeilleurTechnicien(filteredAffaires);
        double delaiMoyen         = calculerDelaiMoyen(filteredAffaires);
        long dossiersSuivis       = filteredAffaires.size();
        long techniciensSuivis    = filteredAffaires.stream()
                .map(AffairesTechniciens::getUserEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .count();

        Map<String, Integer> statutCounts = filteredAffaires.stream()
                .collect(Collectors.groupingBy(
                        a -> a.getStatutDossier() != null && !a.getStatutDossier().isBlank()
                                ? a.getStatutDossier().trim() : "Non défini",
                        Collectors.summingInt(a -> 1)
                ));

        List<String> techniciens = allAffaires.stream()
                .map(AffairesTechniciens::getUserEmail)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        String[] columns = {"ID", "Projet", "Titre", "Statut", "Demande ($)", "Autorisé ($)", "Début", "Fin"};
        List<Object[]> tableData = new ArrayList<>();
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
        for (AffairesTechniciens a : filteredAffaires) {
            tableData.add(new Object[]{
                    a.getId(),
                    a.getProjetId(),
                    a.getTitreProjet(),
                    a.getStatutDossier(),
                    a.getMontantDemande(),
                    a.getMontantAutorise(),
                    a.getDateDebutAnalyse() != null ? sdf.format(a.getDateDebutAnalyse()) : "-",
                    a.getDateFinAnalyse()   != null ? sdf.format(a.getDateFinAnalyse())   : "-"
            });
        }

        // -------- Rendu --------
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request.getContextPath(), theme,
                    selectedTechnicien, techniciens,
                    meilleurTechnicien, delaiMoyen, dossiersSuivis, techniciensSuivis,
                    statutCounts, columns, tableData, currentUser);
        }
    }

    // ============================================================
    //  Chargement du thème (clé = email)
    // ============================================================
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
                LOGGER.log(Level.FINE, "ThemeCache indisponible pour " + userEmail, e);
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    // ============================================================
    //  Calculs KPI
    // ============================================================
    private String calculerMeilleurTechnicien(List<AffairesTechniciens> all) {
        if (all == null || all.isEmpty()) return "Aucun";
        Map<String, Long> countByUser = all.stream()
                .filter(a -> a.getUserEmail() != null)
                .collect(Collectors.groupingBy(AffairesTechniciens::getUserEmail, Collectors.counting()));
        return countByUser.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> e.getKey() + " (" + e.getValue() + " dossiers)")
                .orElse("Aucun");
    }

    private double calculerDelaiMoyen(List<AffairesTechniciens> list) {
        if (list == null || list.isEmpty()) return 0.0;
        long totalJours = 0;
        int count = 0;
        for (AffairesTechniciens a : list) {
            Date debut = a.getDateDebutAnalyse();
            Date fin   = a.getDateFinAnalyse();
            if (debut != null && fin != null && fin.after(debut)) {
                long diff = fin.getTime() - debut.getTime();
                totalJours += diff / (24 * 60 * 60 * 1000);
                count++;
            }
        }
        return count > 0 ? (double) totalJours / count : 0.0;
    }

    private void printPage(PrintWriter out, String ctx, ThemeDefined theme,
                           String selectedTechnicien, List<String> techniciens,
                           String meilleurTech, double delaiMoyen,
                           long dossiersSuivis, long techniciensSuivis,
                           Map<String, Integer> statutCounts,
                           String[] columns, List<Object[]> tableData,
                           User user) {
        String labelTechnicien = "Tous".equals(selectedTechnicien)
                ? "Technicien le plus actif" : "Technicien sélectionné";

        // --- Combo techniciens ---
        StringBuilder comboOptions = new StringBuilder();
        comboOptions.append("<option value=\"Tous\"")
                .append("Tous".equals(selectedTechnicien) ? " selected" : "")
                .append(">Tous les techniciens</option>");
        for (String t : techniciens) {
            boolean sel = t.equals(selectedTechnicien);
            comboOptions.append("<option value=\"").append(escapeHtml(t)).append("\"")
                    .append(sel ? " selected" : "").append(">")
                    .append(escapeHtml(t)).append("</option>");
        }

        // --- Chart.js data ---
        String labelsJson = statutCounts.keySet().stream()
                .map(s -> "\"" + escapeJson(s) + "\"")
                .collect(Collectors.joining(",", "[", "]"));
        String dataJson = statutCounts.values().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));
        String colorsJson = buildColorsJson(statutCounts.size(), theme);

        // --- Table rows ---
        StringBuilder tableRows = new StringBuilder();
        for (Object[] row : tableData) {
            tableRows.append("<tr>");
            for (int i = 0; i < row.length; i++) {
                Object cell = row[i];
                tableRows.append("<td>");
                if (i == 3) {
                    String statut = cell == null || cell.toString().isBlank()
                            ? "Non défini" : cell.toString().trim();
                    tableRows.append("<span class=\"status-badge ")
                            .append(classerStatut(statut)).append("\">")
                            .append(escapeHtml(statut)).append("</span>");
                } else {
                    tableRows.append(cell != null ? escapeHtml(cell.toString()) : "-");
                }
                tableRows.append("</td>");
            }
            tableRows.append("</tr>");
        }

        // ============================================================
        //  HEAD
        // ============================================================
        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<title>Performance des Techniciens - DASIP</title>");
        out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.0/dist/chart.umd.min.js\"></script>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");

        printStyles(out, theme);

        out.println("</head>");
        out.println("<body>");

        // ============================================================
        //  HEADER
        // ============================================================
        out.println("<header class=\"header\">");
        out.println("  <div class=\"header-copy\">");
        out.println("    <span class=\"header-kicker\">TABLEAU DE PILOTAGE</span>");
        out.println("    <h1>Performance des techniciens</h1>");
        out.println("    <p>Suivi des dossiers, des délais et de l’activité de l’équipe.</p>");
        out.println("  </div>");
        out.println("  <form method=\"get\" action=\"" + escapeHtml(ctx) + "/ui-performances-techniciens\" class=\"filter-form\">");
        out.println("    <label for=\"techSelect\">Filtrer par technicien :</label>");
        out.println("    <select id=\"techSelect\" name=\"technicien\" onchange=\"this.form.submit()\">");
        out.println(comboOptions);
        out.println("    </select>");
        out.println("  </form>");
        out.println("</header>");

        // ============================================================
        //  MAIN
        // ============================================================
        out.println("<main class=\"main\">");
        out.println("<section class=\"dashboard-intro\">");
        out.println("  <div><span class=\"section-kicker\">VUE D’ENSEMBLE</span>");
        out.println("  <h2>Activité opérationnelle</h2>");
        out.println("  <p>Les indicateurs et les dossiers ci-dessous suivent le filtre sélectionné.</p></div>");
        out.println("  <div class=\"filter-chip\"><span class=\"live-dot\"></span>"
                + escapeHtml("Tous".equals(selectedTechnicien)
                        ? "Tous les techniciens" : selectedTechnicien)
                + "</div>");
        out.println("</section>");

        // --- KPI CARDS ---
        out.println("<section class=\"kpi-grid\">");

        // Dossiers suivis
        out.println("<article class=\"kpi-card\">");
        out.println("  <span class=\"kpi-accent kpi-accent-primary\"></span>");
        out.println("  <span class=\"kpi-icon\">📁</span>");
        out.println("  <div class=\"kpi-label\">Dossiers suivis</div>");
        out.println("  <div class=\"kpi-value\">" + dossiersSuivis + "</div>");
        out.println("  <div class=\"kpi-sub\">dans la sélection actuelle</div>");
        out.println("</article>");

        // Techniciens concernés
        out.println("<article class=\"kpi-card\">");
        out.println("  <span class=\"kpi-accent kpi-accent-accent\"></span>");
        out.println("  <span class=\"kpi-icon\">👥</span>");
        out.println("  <div class=\"kpi-label\">Techniciens concernés</div>");
        out.println("  <div class=\"kpi-value\">" + techniciensSuivis + "</div>");
        out.println("  <div class=\"kpi-sub\">ayant des dossiers dans ce filtre</div>");
        out.println("</article>");

        // Technicien le plus actif
        out.println("<article class=\"kpi-card\">");
        out.println("  <span class=\"kpi-accent kpi-accent-success\"></span>");
        out.println("  <span class=\"kpi-icon\">👑</span>");
        out.println("  <div class=\"kpi-label\">" + labelTechnicien + "</div>");
        out.println("  <div class=\"kpi-value\">" + escapeHtml(meilleurTech) + "</div>");
        out.println("  <div class=\"kpi-sub\">basé sur le nombre de dossiers</div>");
        out.println("</article>");

        // Délai moyen de traitement
        out.println("<article class=\"kpi-card\">");
        out.println("  <span class=\"kpi-accent kpi-accent-info\"></span>");
        out.println("  <span class=\"kpi-icon\">⏱️</span>");
        out.println("  <div class=\"kpi-label\">Délai moyen de traitement</div>");
        out.println("  <div class=\"kpi-value\">" + String.format(Locale.FRANCE, "%.1f", delaiMoyen)
                + " <small>jours</small></div>");
        out.println("  <div class=\"kpi-sub\">entre le début et la fin d’analyse</div>");
        out.println("</article>");

        out.println("</section>");

        // --- MID SECTION : chart + table ---
        out.println("<section class=\"mid-section\">");

        // Chart box
        out.println("<div class=\"chart-box\">");
        out.println("  <h3>📈 Répartition par statut</h3>");
        out.println("  <div class=\"chart-wrapper\"><canvas id=\"pieChart\"></canvas></div>");
        out.println("</div>");

        // Table box
        out.println("<div class=\"table-box\">");
        out.println("  <h3>📋 Dossiers du technicien</h3>");
        if (tableData.isEmpty()) {
            out.println("  <div class=\"empty-msg\">Aucun dossier pour ce filtre.</div>");
        } else {
            out.println("  <div class=\"table-scroll\">");
            out.println("  <table>");
            out.println("    <thead><tr>");
            for (String col : columns) {
                out.println("      <th>" + escapeHtml(col) + "</th>");
            }
            out.println("    </tr></thead>");
            out.println("    <tbody>" + tableRows + "</tbody>");
            out.println("  </table>");
            out.println("  </div>");
        }
        out.println("</div>");

        out.println("</section>");
        out.println("</main>");

        // ============================================================
        //  FOOTER
        // ============================================================
        out.println("<footer class=\"footer\">");
        out.println("  <div>DASIP - République d'Haïti</div>");
        out.println("  <a href=\"" + escapeHtml(ctx) + "/dashboard\">⬅ Retour au tableau de bord</a>");
        out.println("  <div class=\"user-info\">"
                + escapeHtml(user.getNom() != null ? user.getNom() : "") + " "
                + escapeHtml(user.getPrenom() != null ? user.getPrenom() : "")
                + "</div>");
        out.println("</footer>");

        // ============================================================
        //  SCRIPT (Chart.js)
        // ============================================================
        out.println("<script>");
        out.println("(function(){");
        out.println("  'use strict';");
        out.println("  var ctx = document.getElementById('pieChart').getContext('2d');");
        out.println("  new Chart(ctx, {");
        out.println("    type: 'pie',");
        out.println("    data: {");
        out.println("      labels: " + labelsJson + ",");
        out.println("      datasets: [{");
        out.println("        data: " + dataJson + ",");
        out.println("        backgroundColor: " + colorsJson + ",");
        out.println("        borderWidth: 3,");
        out.println("        borderColor: getComputedStyle(document.documentElement)"
                + ".getPropertyValue('--card').trim()");
        out.println("      }]");
        out.println("    },");
        out.println("    options: {");
        out.println("      responsive: true,");
        out.println("      maintainAspectRatio: false,");
        out.println("      plugins: {");
        out.println("        legend: {");
        out.println("          position: 'bottom',");
        out.println("          labels: {");
        out.println("            font: { family: 'Inter', size: 13, weight: '600' },");
        out.println("                    color: getComputedStyle(document.documentElement).getPropertyValue('--text').trim(),");
        out.println("            padding: 15,");
        out.println("            usePointStyle: true,");
        out.println("            pointStyle: 'circle'");
        out.println("          }");
        out.println("        },");
        out.println("        tooltip: {");
        out.println("                  backgroundColor: getComputedStyle(document.documentElement).getPropertyValue('--text').trim(),");
        out.println("          padding: 12,");
        out.println("          cornerRadius: 8,");
        out.println("          titleFont: { size: 13, weight: '700' },");
        out.println("          bodyFont: { size: 12 },");
        out.println("          callbacks: {");
        out.println("            label: function(c) {");
        out.println("              var total = c.dataset.data.reduce(function(a,b){return a+b;},0);");
        out.println("              var pct = total > 0 ? ((c.parsed / total) * 100).toFixed(1) : 0;");
        out.println("              return ' ' + c.label + ' : ' + c.parsed + ' (' + pct + ' %)';");
        out.println("            }");
        out.println("          }");
        out.println("        }");
        out.println("      }");
        out.println("    }");
        out.println("  });");
        out.println("})();");
        out.println("</script>");

        out.println("</body>");
        out.println("</html>");
    }

    private String classerStatut(String statut) {
        return switch (statut.trim().toUpperCase(Locale.ROOT)) {
            case "TRAITE", "TRAITÉ" -> "status-done";
            case "EN COURS" -> "status-progress";
            case "EN ATTENTE" -> "status-pending";
            default -> "status-neutral";
        };
    }


    private void printStyles(PrintWriter out, ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());
        String accentRgb  = ThemeConfig.rgb(theme.getAccent());
        String errorRgb   = ThemeConfig.rgb(theme.get("error"));

        out.println("<style>");

        // 1) Variables --color-* du thème
        out.println(theme.toCss());

        // 2) Alias + ombres dérivées
        out.println(":root {");
        out.println("  --primary-rgb: " + primaryRgb + ";");
        out.println("  --accent-rgb:  " + accentRgb  + ";");
        out.println("  --error-rgb:   " + errorRgb   + ";");

        // Primaire
        out.println("  --primaire:        var(--color-primary);");
        out.println("  --primaire-hover:  var(--color-primary-hover);");
        out.println("  --primaire-subtle: var(--color-primary-subtle);");

        // Accent
        out.println("  --accent:          var(--color-accent);");
        out.println("  --accent-subtle:   var(--color-accent-subtle);");

        // Sémantiques
        out.println("  --success:         var(--color-success);");
        out.println("  --success-subtle:  var(--color-success-subtle);");
        out.println("  --warning:         var(--color-warning);");
        out.println("  --warning-subtle:  var(--color-warning-subtle);");
        out.println("  --error:           var(--color-error);");
        out.println("  --error-subtle:    var(--color-error-subtle);");

        // Surfaces
        out.println("  --bg:              var(--color-background-alt);");
        out.println("  --card:            var(--color-surface);");
        out.println("  --surface-alt:     var(--color-surface-alt);");
        out.println("  --border:          var(--color-border);");
        out.println("  --border-subtle:   var(--color-divider);");

        // Texte
        out.println("  --text:            var(--color-text-primary);");
        out.println("  --muted:           var(--color-text-secondary);");
        out.println("  --text-on-primary: var(--color-text-on-primary);");

        // Ombres dérivées du thème
        out.println("  --shadow-card:     0 8px 25px rgba(" + primaryRgb + ", 0.06);");
        out.println("  --shadow-card-hover: 0 12px 32px rgba(" + primaryRgb + ", 0.10);");
        out.println("  --shadow-header:   0 4px 0 rgba(" + primaryRgb + ", 0.25),");
        out.println("                     0 8px 20px rgba(" + primaryRgb + ", 0.20);");
        out.println("}");

        out.println("""
            * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', -apple-system, sans-serif; }

            html, body {
                width: 100%;
                min-height: 100vh;
                background: var(--bg);
                color: var(--text);
                font-size: 13px;
                -webkit-font-smoothing: antialiased;
            }

            body {
                display: flex;
                flex-direction: column;
            }

            .header {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-hover));
                width: 100%;
                padding: 24px 40px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                flex-wrap: wrap;
                gap: 20px;
                border-bottom: 3px solid var(--accent);
                box-shadow: var(--shadow-header);
                position: relative;
            }
            .header::before {
                content: '';
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 3px;
                background: linear-gradient(90deg,
                    rgba(255,255,255,0.4) 0%,
                    var(--text-on-primary) 50%,
                    rgba(255,255,255,0.4) 100%);
                opacity: 0.35;
            }
            .header h1 {
                color: var(--text-on-primary);
                font-size: 1.6rem;
                font-weight: 800;
                letter-spacing: -0.3px;
                margin: 0;
                text-shadow: 0 1px 2px rgba(0,0,0,0.15);
            }
            .header-copy { display: flex; flex-direction: column; gap: 5px; }
            .header-kicker {
                color: var(--text-on-primary); opacity: .78; font-size: .68rem;
                font-weight: 800; letter-spacing: 1.5px;
            }
            .header-copy p { color: var(--text-on-primary); opacity: .86; font-size: .88rem; }
            .filter-form {
                display: flex;
                align-items: center;
                gap: 12px;
                flex-wrap: wrap;
            }
            .filter-form label {
                color: var(--text-on-primary);
                opacity: 0.9;
                font-weight: 600;
                font-size: 0.85rem;
            }
            .filter-form select {
                padding: 10px 18px;
                border-radius: 10px;
                border: 2px solid rgba(255,255,255,0.3);
                font-size: 0.9rem;
                background: var(--card);
                color: var(--text);
                font-weight: 600;
                cursor: pointer;
                outline: none;
                min-width: 220px;
                transition: all .18s ease;
                box-shadow: 0 2px 0 rgba(0,0,0,0.08);
            }
            .filter-form select:hover {
                border-color: var(--accent);
                transform: translateY(-1px);
            }
            .filter-form select:focus {
                border-color: var(--accent);
                box-shadow: 0 0 0 4px rgba(255,255,255,0.25);
            }
            .main {
                flex: 1;
                padding: 30px clamp(16px, 3vw, 48px);
                width: 100%;
                max-width: none;
                margin: 0;
            }

            .dashboard-intro {
                display: flex; align-items: center; justify-content: space-between;
                gap: 18px; margin-bottom: 20px; padding: 20px 24px;
                background: var(--card); border: 1px solid var(--border);
                border-radius: 16px; box-shadow: var(--shadow-card);
            }
            .section-kicker {
                display: block; color: var(--primaire); font-size: .68rem;
                font-weight: 800; letter-spacing: 1.3px; margin-bottom: 5px;
            }
            .dashboard-intro h2 { color: var(--text); font-size: 1.2rem; margin-bottom: 4px; }
            .dashboard-intro p { color: var(--muted); font-size: .86rem; }
            .filter-chip {
                display: inline-flex; align-items: center; gap: 9px; flex-shrink: 0;
                max-width: 100%; padding: 10px 14px; border-radius: 999px;
                background: var(--primaire-subtle); color: var(--primaire);
                font-weight: 700; font-size: .82rem; overflow-wrap: anywhere;
            }
            .live-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--success); }
            .kpi-grid {
                display: grid;
                grid-template-columns: repeat(4, minmax(0, 1fr));
                gap: 22px;
                margin-bottom: 28px;
            }
            .kpi-card {
                background: var(--card);
                border-radius: 18px;
                padding: 24px 22px;
                min-height: 205px;
                box-shadow: var(--shadow-card);
                border: 1px solid var(--border);
                position: relative;
                overflow: hidden;
                transition: all .22s ease;
            }
            .kpi-card:hover {
                transform: translateY(-4px);
                box-shadow: var(--shadow-card-hover);
                border-color: var(--primaire);
            }
            .kpi-accent {
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 5px;
            }
            .kpi-accent-primary {
                background: linear-gradient(90deg, var(--primaire), var(--primaire-hover));
            }
            .kpi-accent-accent {
                background: linear-gradient(90deg, var(--accent),
                    color-mix(in srgb, var(--accent) 60%, black));
            }
            .kpi-accent-success {
                background: linear-gradient(90deg, var(--success),
                    color-mix(in srgb, var(--success) 60%, black));
            }
            .kpi-accent-info {
                background: linear-gradient(90deg, var(--primaire),
                    color-mix(in srgb, var(--primaire) 55%, var(--accent)));
            }
            .kpi-icon {
                font-size: 2.2rem;
                margin-bottom: 8px;
                display: inline-block;
                filter: drop-shadow(0 3px 4px rgba(0,0,0,0.1));
            }
            .kpi-label {
                font-size: 0.72rem;
                text-transform: uppercase;
                color: var(--muted);
                font-weight: 700;
                letter-spacing: 0.6px;
                margin-bottom: 4px;
            }
            .kpi-value {
                font-size: clamp(1.15rem, 1.45vw, 1.65rem);
                font-weight: 800;
                color: var(--text);
                margin: 6px 0 4px;
                line-height: 1.15;
                word-break: break-word;
            }
            .kpi-value small {
                font-size: 0.5em;
                color: var(--muted);
                font-weight: 600;
                margin-left: 4px;
            }
            .kpi-sub {
                font-size: 0.78rem;
                color: var(--muted);
                font-weight: 500;
                font-style: italic;
            }
            .mid-section {
                display: grid;
                grid-template-columns: minmax(300px, 1fr) 2fr;
                gap: 22px;
                align-items: start;
                width: 100%;
            }
            @media (max-width: 1100px) {
                .mid-section { grid-template-columns: 1fr; }
            }

            .chart-box,
            .table-box {
                background: var(--card);
                min-width: 0;
                border-radius: 18px;
                padding: 22px 24px;
                border: 1px solid var(--border);
                box-shadow: var(--shadow-card);
            }
            .chart-box h3,
            .table-box h3 {
                font-size: 1rem;
                color: var(--text);
                margin-bottom: 16px;
                font-weight: 800;
                display: flex;
                align-items: center;
                gap: 8px;
                padding-bottom: 10px;
                border-bottom: 2px solid var(--primaire);
            }

            .chart-wrapper {
                position: relative;
                height: 300px;
                width: 100%;
            }
            .chart-wrapper canvas {
                max-height: 100%;
                max-width: 100%;
            }
            .table-scroll {
                overflow-x: auto;
                border-radius: 10px;
            }
            table {
                width: 100%;
                border-collapse: collapse;
                font-size: 0.85rem;
            }
            thead th {
                text-align: left;
                padding: 12px 14px;
                background: var(--surface-alt);
                color: var(--text);
                font-weight: 700;
                font-size: 0.72rem;
                text-transform: uppercase;
                letter-spacing: 0.5px;
                border-bottom: 2px solid var(--border);
                white-space: nowrap;
                position: sticky;
                top: 0;
                z-index: 2;
            }
            tbody td {
                padding: 11px 14px;
                border-bottom: 1px solid var(--border-subtle);
                color: var(--text);
                vertical-align: middle;
            }
            tbody tr {
                transition: background .15s ease;
            }
            tbody tr:hover {
                background: linear-gradient(90deg,
                    var(--primaire-subtle),
                    var(--card));
                box-shadow: inset 3px 0 0 var(--primaire);
            }
            tbody tr:last-child td {
                border-bottom: none;
            }
            .empty-msg {
                padding: 40px 20px;
                color: var(--muted);
                text-align: center;
                font-style: italic;
                font-size: 0.9rem;
            }
            .status-badge {
                display: inline-flex; align-items: center; padding: 5px 10px;
                border-radius: 999px; font-size: .72rem; font-weight: 800;
                white-space: nowrap;
            }
            .status-done { background: var(--success-subtle); color: var(--success); }
            .status-progress { background: var(--primaire-subtle); color: var(--primaire); }
            .status-pending { background: var(--accent-subtle); color: var(--text); }
            .status-neutral { background: var(--surface-alt); color: var(--muted); }

            .footer {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-hover));
                width: 100%;
                color: var(--text-on-primary);
                padding: 18px 40px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                flex-wrap: wrap;
                gap: 15px;
                margin-top: 30px;
                border-top: 3px solid var(--accent);
                box-shadow: 0 -4px 12px rgba(0,0,0,0.1);
            }
            .footer a {
                color: var(--text-on-primary);
                background: rgba(0,0,0,0.25);
                padding: 10px 26px;
                border-radius: 10px;
                text-decoration: none;
                font-weight: 700;
                font-size: 0.85rem;
                border: 1px solid rgba(255,255,255,0.25);
                transition: all .18s ease;
                box-shadow: 0 3px 0 rgba(0,0,0,0.2);
            }
            .footer a:hover {
                background: rgba(0,0,0,0.4);
                transform: translateY(-2px);
                box-shadow: 0 5px 0 rgba(0,0,0,0.25);
            }
            .footer a:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 rgba(0,0,0,0.2);
            }
            .footer .user-info {
                color: var(--text-on-primary);
                opacity: 0.85;
                font-size: 0.88rem;
                font-weight: 600;
            }

            /* ============================================================
               RESPONSIVE
               ============================================================ */
            @media (max-width: 900px) {
                .header { padding: 18px 20px; }
                .header h1 { font-size: 1.3rem; }
                .filter-form { width: 100%; justify-content: stretch; }
                .filter-form select { flex: 1; min-width: 0; }
                .main { padding: 20px 16px; }
                .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px; }
                .footer { flex-direction: column; text-align: center; padding: 16px 20px; }
            }
            @media (max-width: 600px) {
                .header { flex-direction: column; align-items: stretch; }
                .header h1 { text-align: center; font-size: 1.15rem; }
                .header-copy { align-items: center; text-align: center; }
                .dashboard-intro { align-items: flex-start; flex-direction: column; padding: 16px; }
                .kpi-grid { grid-template-columns: 1fr; }
                .kpi-value { font-size: 1.4rem; }
                table { font-size: 0.75rem; }
                thead th, tbody td { padding: 8px 10px; }
            }
            """);

        out.println("</style>");
    }

    private String buildColorsJson(int count, ThemeDefined theme) {
        String[] colors = {
                theme.getPrimaire(),
                theme.getAccent(),
                theme.get("success"),
                theme.get("error"),
                theme.get("institutional-blue"),
                theme.get("institutional-yellow"),
                theme.get("institutional-red"),
                ThemeConfig.assombrir(theme.getPrimaire(), 0.2)
        };

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < count; i++) {
            sb.append("'").append(colors[i % colors.length]).append("'");
            if (i < count - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    // ============================================================
    //  Échappements
    // ============================================================
    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#039;");
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}