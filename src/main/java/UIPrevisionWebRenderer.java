import java.io.PrintWriter;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class UIPrevisionWebRenderer {

    static final class PageData {
        String contextPath;
        User currentUser;
        ThemeDefined theme;
        String horizon, filtreGraphique, anneeFiscale, pouvoir, secteur,
               entite, chapitre, programme, departement, bailleur;
        Set<String> annees, pouvoirs, secteurs, entites, chapitres,
                    programmes, departements, bailleurs, graphFilterOptions;
        int nbGlobal, nbDept, nbMinistere, nbInvestFiltres;
        List<PrevisionManager.PrevisionSerie> seriesAfficher;
    }

    private UIPrevisionWebRenderer() {}

  static String render(PageData d) {

    java.io.StringWriter writer = new java.io.StringWriter(32_000);

    try (PrintWriter out = new PrintWriter(writer)) {

        printPage(out, d);

        out.flush();
    }

    return writer.toString();
}
    private static void printPage(PrintWriter out, PageData d) {
        String ctx = d.contextPath;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<title>Prévisions & Analyses - DASIP</title>");
        out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.0/dist/chart.umd.min.js\"></script>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, d.theme);
        out.println("</head>");
        out.println("<body>");

        // HEADER
        out.println("<header class=\"header\">");
        out.println("  <h1>📈 Prévisions & Analyses des Investissements</h1>");
        out.println("  <p>Modèle de projection linéaire basé sur l'historique budgétaire</p>");
        out.println("</header>");
        out.println("<main class=\"main\">");

        // SIDEBAR
        out.println("<aside class=\"sidebar\">");
        out.println("  <h3>Axes d'analyse</h3>");
        out.println("  <form method=\"get\" action=\"" + escapeHtml(ctx) + "/ui-prevision-web\" id=\"filterForm\">");

        printFilterSelect(out, "horizon", "Horizon analytique (ans)",
                new String[]{"3", "5", "7", "10", "12", "15"},
                new String[]{"3 ans", "5 ans", "7 ans", "10 ans", "12 ans", "15 ans"},
                d.horizon);
        printFilterSelectFromSet(out, "anneeFiscale", "Année fiscale", d.annees, d.anneeFiscale, UIPrevisionWeb.DEFAULT_ANNEE);
        printFilterSelectFromSet(out, "pouvoir", "Pouvoir", d.pouvoirs, d.pouvoir, UIPrevisionWeb.DEFAULT_POUVOIR);
        printFilterSelectFromSet(out, "secteur", "Secteur", d.secteurs, d.secteur, UIPrevisionWeb.DEFAULT_SECTEUR);
        printFilterSelectFromSet(out, "entite", "Entité (Ministère)", d.entites, d.entite, UIPrevisionWeb.DEFAULT_ENTITE);
        printFilterSelectFromSet(out, "chapitre", "Chapitre", d.chapitres, d.chapitre, UIPrevisionWeb.DEFAULT_CHAPITRE);
        printFilterSelectFromSet(out, "programme", "Programme", d.programmes, d.programme, UIPrevisionWeb.DEFAULT_PROGRAMME);
        printFilterSelectFromSet(out, "departement", "Département", d.departements, d.departement, UIPrevisionWeb.DEFAULT_DEPARTEMENT);
        printFilterSelectFromSet(out, "bailleur", "Bailleur", d.bailleurs, d.bailleur, UIPrevisionWeb.DEFAULT_BAILLEUR);

        out.println("  <div class=\"filter-group\">");
        out.println("    <label for=\"filtreGraphique\">Série à afficher</label>");
        out.println("    <select id=\"filtreGraphique\" name=\"filtreGraphique\" onchange=\"this.form.submit()\">");
        for (String opt : d.graphFilterOptions) {
            boolean sel = opt.equals(d.filtreGraphique);
            out.println("      <option value=\"" + escapeHtml(opt) + "\""
                    + (sel ? " selected" : "") + ">" + escapeHtml(opt) + "</option>");
        }
        out.println("    </select>");
        out.println("  </div>");

        out.println("  <div class=\"sidebar-actions\">");
        out.println("    <button type=\"submit\" class=\"btn btn-primary\">Recalculer</button>");
        out.println("    <a href=\"" + escapeHtml(ctx) + "/ui-prevision-web\" class=\"btn btn-secondary\">Réinitialiser</a>");
        out.println("  </div>");
        out.println("  </form>");
        out.println("</aside>");

        // CONTENT
        out.println("<section class=\"content\">");
        out.println("<div class=\"cards\">");
        out.println(kpiCard(d.nbGlobal, "Prévisions Globales", "🌐"));
        out.println(kpiCard(d.nbDept, "Prévisions par Département", "🗺️"));
        out.println(kpiCard(d.nbMinistere, "Prévisions par Entité", "🏛️"));
        out.println("</div>");

        out.println("<div class=\"info-bar\">");
        out.println("  <span>🔎 " + d.nbInvestFiltres + " alinéa(s) retenu(s) après filtrage</span>");
        out.println("</div>");

        out.println("<div class=\"chart-container\">");
        out.println("  <h3 class=\"chart-title\">" + escapeHtml(d.filtreGraphique) + "</h3>");

        if (d.seriesAfficher == null || d.seriesAfficher.isEmpty()) {
            out.println("  <div class=\"no-data\">");
            out.println("    <p>Aucune donnée disponible pour les critères sélectionnés.</p>");
            out.println("    <small>Essayez d'élargir les filtres ou de choisir une autre année fiscale.</small>");
            out.println("  </div>");
        } else {
            out.println("  <div class=\"chart-wrapper\">");
            out.println("    <canvas id=\"chartCanvas\"></canvas>");
            out.println("  </div>");
        }
        out.println("</div>");
        out.println("</section>");
        out.println("</main>");

        // FOOTER
        out.println("<footer class=\"footer\">");
        out.println("  <div>DASIP - République d'Haïti</div>");
        out.println("  <a href=\"" + escapeHtml(ctx) + "/dashboard\" class=\"btn-exit\">← Retour au Tableau de Bord</a>");
        out.println("  <div class=\"user-info\">"
                + escapeHtml(safe(d.currentUser != null ? d.currentUser.getNom() : "")) + " "
                + escapeHtml(safe(d.currentUser != null ? d.currentUser.getPrenom() : ""))
                + "</div>");
        out.println("</footer>");

        // Chart.js
        if (d.seriesAfficher != null && !d.seriesAfficher.isEmpty()) {
            String labelsJson   = UIPrevisionWebCharts.buildLabelsJson(d.seriesAfficher);
            String datasetsJson = UIPrevisionWebCharts.buildDatasetsJson(
                    d.seriesAfficher, d.filtreGraphique, d.theme);
            UIPrevisionWebCharts.printChartScript(out, labelsJson, datasetsJson, d.theme);
        }

        out.println("</body>");
        out.println("</html>");
    }

    // ============================================================
    //  Filtres HTML
    // ============================================================
    private static void printFilterSelect(PrintWriter out, String name, String label,
                                          String[] values, String[] displayValues,
                                          String selected) {
        out.println("  <div class=\"filter-group\">");
        out.println("    <label for=\"" + escapeHtml(name) + "\">" + escapeHtml(label) + "</label>");
        out.println("    <select id=\"" + escapeHtml(name) + "\" name=\"" + escapeHtml(name)
                + "\" onchange=\"this.form.submit()\">");
        for (int i = 0; i < values.length; i++) {
            boolean sel = values[i].equals(selected);
            out.println("      <option value=\"" + escapeHtml(values[i]) + "\""
                    + (sel ? " selected" : "") + ">" + escapeHtml(displayValues[i]) + "</option>");
        }
        out.println("    </select>");
        out.println("  </div>");
    }

    private static void printFilterSelectFromSet(PrintWriter out, String name, String label,
                                                 Set<String> options, String selected,
                                                 String defaultOption) {
        out.println("  <div class=\"filter-group\">");
        out.println("    <label for=\"" + escapeHtml(name) + "\">" + escapeHtml(label) + "</label>");
        out.println("    <select id=\"" + escapeHtml(name) + "\" name=\"" + escapeHtml(name)
                + "\" onchange=\"this.form.submit()\">");
        out.println("      <option value=\"" + escapeHtml(defaultOption) + "\""
                + (defaultOption.equals(selected) ? " selected" : "") + ">"
                + escapeHtml(defaultOption) + "</option>");
        if (options != null) {
            for (String opt : options.stream()
                    .filter(o -> o != null && !o.isBlank())
                    .sorted()
                    .collect(Collectors.toList())) {
                boolean sel = opt.equals(selected);
                out.println("      <option value=\"" + escapeHtml(opt) + "\""
                        + (sel ? " selected" : "") + ">" + escapeHtml(opt) + "</option>");
            }
        }
        out.println("    </select>");
        out.println("  </div>");
    }

    private static String kpiCard(int value, String label, String icon) {
        return "<div class=\"card\">"
                + "<div class=\"card-icon\">" + icon + "</div>"
                + "<div class=\"card-value\">" + value + "</div>"
                + "<div class=\"card-label\">" + escapeHtml(label) + "</div>"
                + "</div>";
    }

    // ============================================================
    //  Styles
    // ============================================================
    private static void printStyles(PrintWriter out, ThemeDefined theme) {
        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        out.println("<style>");
        out.println(theme.toCss());
        out.println(":root {");
        out.println("  --primary-rgb: " + primaryRgb + ";");
        out.println("  --primaire:        var(--color-primary);");
        out.println("  --primaire-hover:  var(--color-primary-hover);");
        out.println("  --primaire-subtle: var(--color-primary-subtle);");
        out.println("  --accent:          var(--color-accent);");
        out.println("  --accent-subtle:   var(--color-accent-subtle);");
        out.println("  --success:         var(--color-success);");
        out.println("  --warning:         var(--color-warning);");
        out.println("  --error:           var(--color-error);");
        out.println("  --bg:              var(--color-background-alt);");
        out.println("  --card:            var(--color-surface);");
        out.println("  --surface-alt:     var(--color-surface-alt);");
        out.println("  --border:          var(--color-border);");
        out.println("  --border-subtle:   var(--color-divider);");
        out.println("  --text:            var(--color-text-primary);");
        out.println("  --text-muted:      var(--color-text-secondary);");
        out.println("  --text-on-primary: var(--color-text-on-primary);");
        out.println("  --shadow-card:     0 4px 0 rgba(0,0,0,0.04), 0 8px 20px rgba(" + primaryRgb + ", 0.05);");
        out.println("  --shadow-card-hover: 0 8px 0 rgba(" + primaryRgb + ", 0.10), 0 16px 32px rgba(" + primaryRgb + ", 0.15);");
        out.println("  --shadow-header:   0 4px 0 rgba(" + primaryRgb + ", 0.30), 0 8px 20px rgba(" + primaryRgb + ", 0.20);");
        out.println("}");

        out.println("""
            *,*::before,*::after{box-sizing:border-box;margin:0;padding:0;}
            html,body{margin:0;padding:0;}
            body{font-family:'Inter',-apple-system,sans-serif;background:var(--bg);color:var(--text);
                min-height:100vh;display:flex;flex-direction:column;font-size:13px;
                -webkit-font-smoothing:antialiased;}
            .header{background:linear-gradient(135deg,var(--primaire),var(--primaire-hover));
                padding:24px 40px;text-align:center;box-shadow:var(--shadow-header);
                border-bottom:3px solid var(--accent);position:relative;}
            .header::before{content:'';position:absolute;top:0;left:0;right:0;height:3px;
                background:linear-gradient(90deg,rgba(255,255,255,0.4) 0%,
                var(--text-on-primary) 50%,rgba(255,255,255,0.4) 100%);opacity:0.35;}
            .header h1{color:var(--text-on-primary);font-size:1.6rem;font-weight:800;
                letter-spacing:.4px;text-shadow:0 1px 2px rgba(0,0,0,0.15);}
            .header p{color:var(--text-on-primary);opacity:0.85;font-size:.85rem;margin-top:6px;}
            .main{display:flex;flex:1;padding:22px;gap:22px;}
            @media (max-width:1000px){.main{flex-direction:column;padding:16px;gap:16px;}}
            .sidebar{width:320px;flex-shrink:0;background:var(--card);border-radius:16px;
                padding:22px;box-shadow:var(--shadow-card);border:1px solid var(--border);
                height:fit-content;}
            .sidebar h3{font-size:.9rem;font-weight:800;color:var(--primaire-hover);
                margin-bottom:18px;padding-bottom:10px;border-bottom:2px solid var(--primaire);
                text-transform:uppercase;letter-spacing:.6px;}
            .filter-group{margin-bottom:14px;}
            .filter-group label{display:block;font-size:.72rem;color:var(--text-muted);
                font-weight:700;margin-bottom:5px;text-transform:uppercase;letter-spacing:.4px;}
            .filter-group select{width:100%;padding:10px 12px;border:2px solid var(--border);
                border-radius:9px;font-size:.85rem;font-family:inherit;background:var(--surface-alt);
                color:var(--text);cursor:pointer;transition:all .15s ease;font-weight:500;
                box-shadow:0 2px 0 rgba(0,0,0,0.04);}
            .filter-group select:hover{border-color:var(--primaire);background:var(--card);
                transform:translateY(-1px);}
            .filter-group select:focus{outline:none;border-color:var(--primaire);
                background:var(--card);box-shadow:0 0 0 4px rgba(var(--primary-rgb), 0.15);}
            .sidebar-actions{display:flex;flex-direction:column;gap:10px;margin-top:18px;
                padding-top:18px;border-top:1px dashed var(--border);}
            .btn{padding:11px 18px;border:none;border-radius:10px;font-family:inherit;
                font-size:.85rem;font-weight:700;cursor:pointer;display:inline-flex;
                align-items:center;justify-content:center;gap:8px;text-decoration:none;
                transition:all .18s ease;letter-spacing:.3px;}
            .btn-primary{background:linear-gradient(135deg,var(--primaire),var(--primaire-hover));
                color:var(--text-on-primary);
                box-shadow:0 4px 0 var(--color-primary-active),
                    0 6px 14px rgba(var(--primary-rgb), 0.35);}
            .btn-primary:hover{transform:translateY(-2px);
                box-shadow:0 6px 0 var(--color-primary-active),
                    0 10px 20px rgba(var(--primary-rgb), 0.45);}
            .btn-secondary{background:var(--surface-alt);color:var(--text);
                border:2px solid var(--border);box-shadow:0 3px 0 var(--border);}
            .btn-secondary:hover{background:var(--card);border-color:var(--primaire);
                color:var(--primaire-hover);transform:translateY(-2px);
                box-shadow:0 5px 0 var(--primaire);}
            .content{flex:1;display:flex;flex-direction:column;gap:18px;min-width:0;}
            .cards{display:grid;grid-template-columns:repeat(3,1fr);gap:18px;}
            @media (max-width:700px){.cards{grid-template-columns:1fr;}}
            .card{background:var(--card);border-radius:16px;padding:20px 22px;
                border:1px solid var(--border);border-left:5px solid var(--primaire);
                box-shadow:var(--shadow-card);position:relative;overflow:hidden;
                transition:all .22s ease;}
            .card:nth-child(2){border-left-color:var(--accent);}
            .card:nth-child(3){border-left-color:var(--success);}
            .card:hover{transform:translateY(-3px);box-shadow:var(--shadow-card-hover);
                border-color:var(--primaire);}
            .card-icon{font-size:1.6rem;margin-bottom:6px;display:inline-block;
                filter:drop-shadow(0 2px 3px rgba(0,0,0,0.1));}
            .card-value{font-size:2rem;font-weight:800;color:var(--primaire-hover);
                font-variant-numeric:tabular-nums;line-height:1;}
            .card:nth-child(2) .card-value{color:var(--accent);}
            .card:nth-child(3) .card-value{color:var(--success);}
            .card-label{font-size:.78rem;color:var(--text-muted);font-weight:700;
                margin-top:8px;text-transform:uppercase;letter-spacing:.4px;}
            .info-bar{background:var(--primaire-subtle);border-left:4px solid var(--primaire);
                padding:12px 18px;border-radius:10px;font-size:.85rem;color:var(--primaire-hover);
                font-weight:600;box-shadow:0 2px 0 rgba(var(--primary-rgb), 0.10);}
            .chart-container{background:var(--card);border-radius:16px;padding:24px;
                border:1px solid var(--border);box-shadow:var(--shadow-card);flex:1;}
            .chart-title{font-size:1rem;font-weight:800;color:var(--text);margin-bottom:20px;
                padding-bottom:12px;border-bottom:2px solid var(--primaire);
                display:flex;align-items:center;gap:8px;}
            .chart-wrapper{position:relative;width:100%;height:420px;}
            .chart-wrapper canvas{max-width:100%;}
            .no-data{padding:70px 20px;text-align:center;color:var(--text-muted);}
            .no-data p{font-size:1rem;font-weight:700;margin-bottom:8px;color:var(--text);}
            .no-data small{font-size:.82rem;color:var(--text-muted);}
            .footer{background:linear-gradient(135deg,var(--primaire),var(--primaire-hover));
                color:var(--text-on-primary);padding:16px 40px;display:flex;
                justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;
                margin-top:auto;font-size:.85rem;border-top:3px solid var(--accent);
                box-shadow:0 -4px 12px rgba(0,0,0,0.08);}
            .btn-exit{padding:9px 22px;background:rgba(0,0,0,0.25);
                color:var(--text-on-primary);border:1px solid rgba(255,255,255,0.25);
                border-radius:9px;text-decoration:none;font-weight:700;font-size:.82rem;
                display:inline-flex;align-items:center;gap:6px;transition:all .18s ease;
                box-shadow:0 3px 0 rgba(0,0,0,0.2);}
            .btn-exit:hover{background:rgba(0,0,0,0.4);transform:translateY(-2px);
                box-shadow:0 5px 0 rgba(0,0,0,0.25);}
            .user-info{opacity:0.85;font-weight:600;}
            @media (max-width:600px){.header{padding:18px 20px;}.header h1{font-size:1.2rem;}
                .chart-wrapper{height:300px;}.footer{flex-direction:column;text-align:center;
                padding:14px 20px;}}
            """);

        out.println("</style>");
    }

    static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String safe(String s) { return s == null ? "" : s; }
}