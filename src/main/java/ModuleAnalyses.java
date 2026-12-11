import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-analyses")
public class ModuleAnalyses extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(ModuleAnalyses.class.getName());

    private final transient InvestissementData investissementData = new InvestissementData();

    private static final DecimalFormat df = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    // ============================================================
    //  doGet
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");
        if (currentUser == null || currentAcces == null || !currentAcces.hasRead("rapports")) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        try {
            // ✅ Source unique : tous les alinéas de la table `investissements`
            List<Investissement> allData = investissementData.findAllAlineas();
            if (allData == null) allData = new ArrayList<>();

            final String action = request.getParameter("action");
            final String[] selectedDepts    = request.getParameterValues("departements");
            final String[] selectedMins     = request.getParameterValues("ministeres");
            final String[] selectedArticles = request.getParameterValues("articles");
            final String[] selectedEtapes   = request.getParameterValues("etapes");

            List<Investissement> filtered = null;
            final ThemeDefined theme = resolveTheme(currentUser);
            final ThemeConfig.Mode mode = theme.getMode() != null
                    ? theme.getMode() : ThemeConfig.Mode.LIGHT;

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                out.println("<!DOCTYPE html>");
                out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
                out.println("<head>");
                out.println("<meta charset=\"UTF-8\">");
                out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
                out.println("<title>DASIP - Module d'Analyses Statistiques</title>");
                out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js\"></script>");
                out.println("<script src=\"https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2\"></script>");
                printStyles(out, theme);
                out.println("</head>");
                out.println("<body>");

                out.println("<form action=\"" + request.getContextPath() + "/ui-analyses\" method=\"GET\" style=\"display:flex;width:100%;height:100%;margin:0;\">");
                out.println("<input type=\"hidden\" name=\"action\" value=\"analyze\">");

                // -------- Sidebar --------
                printSidebar(out, selectedMins, selectedDepts, selectedArticles, selectedEtapes);

                // -------- Main content --------
                out.println("<div class=\"main-content\">");
                out.println("<div class=\"top-bar\">");
                out.println("<div style=\"display:flex;align-items:center;gap:20px;\">");
                out.println("<a href=\"" + request.getContextPath() + "/dashboard\" class=\"btn-back\">⬅ Retour</a>");
                out.println("<h2>ANALYSES STATISTIQUES</h2>");
                out.println("</div>");
                out.println("<div class=\"user-info\">");
                out.println("Utilisateur : " + escapeHtml(safe(currentUser.getLogin())));
                if ("analyze".equals(action)) {
                    out.println(" | <button type=\"button\" onclick=\"window.print()\" class=\"btn-print\">🖨️ Imprimer</button>");
                }
                out.println("</div>");
                out.println("</div>");

                out.println("<div class=\"preview-container\">");

                if ("analyze".equals(action)) {
                    filtered = appliquerFiltres(allData, selectedMins, selectedDepts, selectedArticles);

                    if (filtered.isEmpty()) {
                        out.println("<div class=\"welcome-card\">");
                        out.println("<h3>📭 Aucune donnée</h3>");
                        out.println("<p>Aucun enregistrement ne correspond aux critères sélectionnés.</p>");
                        out.println("</div>");
                    } else {
                        // Coûts des projets : calculés via ActiviteData
                        Map<String, Long> couts = chargerCoutsProjets(filtered);
                        out.println(buildAnalysisHTML(filtered, couts));
                    }
                } else {
                    out.println("<div class=\"welcome-card\">");
                    out.println("<h3>📊 Module d'Analyses Statistiques</h3>");
                    out.println("<p>Sélectionnez vos critères d'analyse dans le panneau de gauche, puis cliquez sur <b>Analyser</b>.</p>");
                    out.println("<p class=\"welcome-hint\">");
                    out.println("Filtres disponibles : Ministère, Département, Article Budgétaire");
                    out.println("</p>");
                    out.println("</div>");
                }

                out.println("</div>");

                // -------- Status bar --------
                out.println("<div class=\"status-bar\">");
                if ("analyze".equals(action) && filtered != null && !filtered.isEmpty()) {
                    long total = filtered.stream().mapToLong(Investissement::getTtAllocations).sum();
                    out.println("<span>📊 " + filtered.size() + " alinéa(s) | 💰 "
                            + df.format(total / 1_000_000_000.0) + " Mds HTG</span>");
                } else if ("analyze".equals(action) && filtered != null && filtered.isEmpty()) {
                    out.println("<span>📭 Aucun résultat pour ces critères</span>");
                } else {
                    out.println("<span>⏳ " + allData.size() + " alinéa(s) chargé(s)</span>");
                }
                out.println("<span class=\"version\">Version Premium</span>");
                out.println("</div>");

                out.println("</div>");
                out.println("</form>");
                out.println("</body>");
                out.println("</html>");
            }

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erreur ModuleAnalyses", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Erreur interne.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    // ============================================================
    //  Thème de l'utilisateur (ThemeData → ThemeConfig → ThemeDefined)
    // ============================================================
    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "Thème indisponible pour " + user.getEmail() + " → thème par défaut", e);
            return ThemeDefined.parDefaut();
        }
    }

    // ============================================================
    //  Coûts des projets (via ActiviteData)
    // ============================================================
    /**
     * Calcule le coût réel de chaque projet distinct présent dans
     * {@code filtered}, en interrogeant {@link ActiviteData}.
     *
     * <p>Chaque projet n'est interrogé qu'une seule fois. En cas
     * d'erreur sur un projet, son coût est mis à 0.</p>
     */
    private static Map<String, Long> chargerCoutsProjets(
            List<Investissement> filtered) {

        Map<String, Long> couts = new HashMap<>();

        if (filtered == null || filtered.isEmpty()) {
            return couts;
        }

        ActiviteData activiteData;
        try {
            activiteData = new ActiviteData();
        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "ActiviteData indisponible : les coûts projet seront à 0.", e);
            return couts;
        }

        // Projets distincts (clé trim)
        List<String> projetsDistincts = filtered.stream()
                .map(Investissement::getProjetId)
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());

        for (String projetId : projetsDistincts) {
            try {
                long cout = activiteData.calculerMontantTotal(projetId);
                couts.put(projetId, cout);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "Impossible de calculer le coût du projet " + projetId, e);
                couts.put(projetId, 0L);
            }
        }

        return couts;
    }

    private static long coutDuProjet(Map<String, Long> couts, String projetId) {
        if (projetId == null || projetId.isBlank()) return 0L;
        return couts.getOrDefault(projetId.trim(), 0L);
    }

    private static String classeTaux(double taux) {
        return taux > 70 ? "taux-high" : taux > 40 ? "taux-mid" : "taux-low";
    }

    // ============================================================
    //  Filtres
    // ============================================================
    private List<Investissement> appliquerFiltres(List<Investissement> allData,
                                                  String[] selectedMins,
                                                  String[] selectedDepts,
                                                  String[] selectedArticles) {
        List<Investissement> filtered = allData;

        if (selectedMins != null && selectedMins.length > 0) {
            filtered = filtered.stream()
                    .filter(i -> Arrays.asList(selectedMins).contains(
                            Constantes.getSigleFromCode(String.format("%04d", i.getEntite()))))
                    .collect(Collectors.toList());
        }
        if (selectedDepts != null && selectedDepts.length > 0) {
            filtered = filtered.stream()
                    .filter(i -> Arrays.asList(selectedDepts).contains(
                            Constantes.getDepartementLibelle(
                                    Constantes.normalizeDepartmentCode(i.getDepartement()))))
                    .collect(Collectors.toList());
        }
        if (selectedArticles != null && selectedArticles.length > 0) {
            List<Integer> articleCodes = new ArrayList<>();
            for (String art : selectedArticles) {
                try {
                    articleCodes.add(Integer.valueOf(art.split(" - ")[0].trim()));
                } catch (NumberFormatException ignored) { /* ignoré */ }
            }
            if (!articleCodes.isEmpty()) {
                filtered = filtered.stream()
                        .filter(i -> {
                            int alinea = i.getAlineaId();
                            int code = alinea >= 100 ? alinea / 100 : alinea;
                            return articleCodes.contains(code);
                        })
                        .collect(Collectors.toList());
            }
        }
        return filtered;
    }

  private String buildAnalysisHTML(List<Investissement> filtered, Map<String, Long> couts) {
        if (filtered == null || filtered.isEmpty()) {
            return "<div class='empty-note'>Aucune donnée disponible</div>";
        }

        // -------- KPIs --------
        double totalAlloue = filtered.stream().mapToDouble(Investissement::getTtAllocations).sum();

        // Projets distincts (clé trim) ; le coût de chaque projet n'est compté qu'une fois
        List<String> projetsDistincts = filtered.stream()
                .map(Investissement::getProjetId)
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .collect(Collectors.toList());

        double totalCoutProjet = projetsDistincts.stream()
                .mapToDouble(pid -> coutDuProjet(couts, pid))
                .sum();

        // Taux de couverture = ttAllocations / coût projet (via ActiviteData) × 100
        double tauxCouverture = totalCoutProjet > 0 ? (totalAlloue / totalCoutProjet) * 100 : 0;

        long nbProjetsDistincts = projetsDistincts.size();

        // ✅ Utilisation de la liste multi-bailleurs au lieu de getBailleur()
        long nbBailleurs = filtered.stream()
                .flatMap(i -> i.getBailleursMontants() != null ? i.getBailleursMontants().stream() : java.util.stream.Stream.empty())
                .map(BailleurMontant::getSigleBailleur)
                .filter(s -> s != null && !s.isBlank())
                .distinct()
                .count();

        StringBuilder html = new StringBuilder();
        html.append("<div style='max-width:1200px;margin:0 auto;'>");

        // -------- KPI --------
        html.append("<div class='kpi-grid'>");
        html.append("<div class='kpi-card'><div class='value'>").append(df.format(totalAlloue))
                .append("</div><div class='label'>💰 Total Alloué (HTG)</div></div>");
        html.append("<div class='kpi-card'><div class='value'>").append(df.format(totalCoutProjet))
                .append("</div><div class='label'>🏗️ Coût Projet (HTG)</div></div>");
        html.append("<div class='kpi-card'><div class='value'>").append(nbProjetsDistincts)
                .append("</div><div class='label'>📁 Projets distincts</div></div>");
        html.append("<div class='kpi-card'><div class='value'>").append(nbBailleurs)
                .append("</div><div class='label'>🏦 Bailleurs distincts</div></div>");
        html.append("</div>");

        // -------- Barre de taux de couverture --------
        String classeCouv = classeTaux(tauxCouverture);
        html.append("<div class='card coverage-card ").append(classeCouv).append("'>");
        html.append("<div class='coverage-head'>");
        html.append("<span class='coverage-title'>📈 Taux de couverture (Alloué / Coût Projet)</span>");
        html.append("<span class='coverage-pct'>")
                .append(String.format(Locale.US, "%.1f%%", tauxCouverture)).append("</span>");
        html.append("</div>");
        html.append("<div class='coverage-track'>");
        html.append("<div class='coverage-fill' style='width:")
                .append(Math.min(tauxCouverture, 100)).append("%;'></div>");
        html.append("</div>");
        html.append("</div>");

        // -------- Répartition par article --------
        html.append("<div class='card'>");
        html.append("<h3 class='card-title'>📋 Répartition par Article Économique</h3>");

        try {
            html.append(ModuleRapportArticle.buildTableFromAlineas(filtered, false));
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Erreur module article", e);
            html.append("<div class='warn-box'>");
            html.append("⚠️ Impossible d'afficher la répartition par article : ").append(escapeHtml(e.getMessage()));
            html.append("</div>");
        }
        html.append("</div>");

        // -------- Liste des alinéas --------
        html.append("<div class='card'>");
        html.append("<h3 class='card-title'>📊 Liste des Alinéas (")
                .append(filtered.size()).append(")</h3>");
        html.append("<table class='data-table'>");
        html.append("<thead><tr>");
        html.append("<th>Alinéa</th>");
        html.append("<th>Projet ID</th>");
        html.append("<th>Libellé</th>");
        html.append("<th>Département</th>");
        html.append("<th class='right'>Alloué</th>");
        html.append("<th class='right'>Coût Projet</th>");
        html.append("<th class='center'>Taux</th>");
        html.append("</tr></thead><tbody>");

        List<Investissement> limitedList = filtered.stream().limit(100).collect(Collectors.toList());
        for (Investissement inv : limitedList) {
            double alloue = inv.getTtAllocations();
            double cout = coutDuProjet(couts, inv.getProjetId());
            double taux = cout > 0 ? (alloue / cout) * 100 : 0;

            html.append("<tr>");
            html.append("<td><b>").append(inv.getAlineaId()).append("</b></td>");
            html.append("<td>").append(escapeHtml(safe(inv.getProjetId(), "-"))).append("</td>");
            html.append("<td>").append(escapeHtml(safe(inv.getLibelle(), "-"))).append("</td>");
            html.append("<td>").append(escapeHtml(safeDepartement(inv.getDepartement()))).append("</td>");
            html.append("<td class='right'>").append(df.format(alloue)).append("</td>");
            html.append("<td class='right'>").append(df.format(cout)).append("</td>");
            html.append("<td class='center'><span class='taux-val ").append(classeTaux(taux)).append("'>")
                    .append(String.format(Locale.US, "%.1f%%", taux)).append("</span></td>");
            html.append("</tr>");
        }

        if (filtered.size() > 100) {
            html.append("<tr><td colspan='7' class='more-row'>... et ")
                    .append(filtered.size() - 100).append(" autres alinéas</td></tr>");
        }

        html.append("</tbody></table>");
        html.append("</div>");
        html.append("</div>");
        return html.toString();
    }

    private void printSidebar(PrintWriter out,
                              String[] selectedMins, String[] selectedDepts,
                              String[] selectedArticles, String[] selectedEtapes) {

        out.println("<div class=\"sidebar\">");
        out.println("<div class=\"sidebar-header\">📊 CRITÈRES D'ANALYSE</div>");
        out.println("<div class=\"sidebar-content\">");

        // Ministère
        out.println("<div class=\"filter-group\">");
        out.println("<label>🏛️ Ministère</label>");
        out.println("<select name=\"ministeres\">");
        out.println("<option value=\"\">📌 Tous</option>");
        Map<String, String> sortedSigles = new LinkedHashMap<>();
        Constantes.CODE_TO_SIGLE.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .forEach(e -> sortedSigles.put(e.getKey(), e.getValue()));
        for (Map.Entry<String, String> entry : sortedSigles.entrySet()) {
            boolean sel = selectedMins != null && Arrays.asList(selectedMins).contains(entry.getValue());
            out.println("<option value=\"" + escapeHtml(entry.getValue()) + "\"" + (sel ? " selected" : "") + ">"
                    + escapeHtml(entry.getValue()) + "</option>");
        }
        out.println("</select></div>");

        // Département
        out.println("<div class=\"filter-group\">");
        out.println("<label>📍 Département</label>");
        out.println("<select name=\"departements\">");
        out.println("<option value=\"\">📌 Tous</option>");
        for (Map.Entry<String, String> entry : Constantes.DEPARTEMENTS.entrySet()) {
            boolean sel = selectedDepts != null && Arrays.asList(selectedDepts).contains(entry.getValue());
            out.println("<option value=\"" + escapeHtml(entry.getValue()) + "\"" + (sel ? " selected" : "") + ">"
                    + escapeHtml(entry.getValue()) + "</option>");
        }
        out.println("</select></div>");

        // Article
        out.println("<div class=\"filter-group\">");
        out.println("<label>📋 Article Budgétaire</label>");
        out.println("<select name=\"articles\">");
        out.println("<option value=\"\">📌 Tous</option>");
        for (int i = 1; i <= 9; i++) {
            String lib = Constantes.ARTICLES.get(i);
            String val = i + " - " + (lib != null ? lib : "(non défini)");
            boolean sel = selectedArticles != null && Arrays.asList(selectedArticles).contains(val);
            out.println("<option value=\"" + escapeHtml(val) + "\"" + (sel ? " selected" : "") + ">"
                    + escapeHtml(val) + "</option>");
        }
        out.println("</select></div>");

        // Étape
        out.println("<div class=\"filter-group\">");
        out.println("<label>⚙️ Étape du Processus</label>");
        out.println("<select name=\"etapes\">");
        out.println("<option value=\"\">📌 Tous</option>");
        String[] etapes = {
            "1 - ⚡ " + Constantes.ETAPE_AUTORISATION_LIB,
            "2 - 💰 " + Constantes.ETAPE_COMPTABILISATION_LIB,
            "3 - 📤 " + Constantes.ETAPE_TRANSFERT_LIB,
            "4 - ✓ " + Constantes.ETAPE_VERIFICATION_LIB,
            "5 - 🔄 " + Constantes.ETAPE_TRAITEMENT_LIB,
            "6 - ✏️ " + Constantes.ETAPE_SAISIE_LIB
        };
        for (String etape : etapes) {
            boolean sel = selectedEtapes != null && Arrays.asList(selectedEtapes).contains(etape);
            out.println("<option value=\"" + escapeHtml(etape) + "\"" + (sel ? " selected" : "") + ">"
                    + escapeHtml(etape) + "</option>");
        }
        out.println("</select></div>");

        out.println("</div>");

        out.println("<div class=\"sidebar-footer\">");
        out.println("<button type=\"submit\" class=\"btn-analyze\">🔍 ANALYSER</button>");
        out.println("<button type=\"reset\" class=\"btn-reset\" onclick=\"this.form.reset(); this.form.submit();\">🔄 RÉINITIALISER</button>");
        out.println("</div>");
        out.println("</div>");
    }

    // ============================================================
    //  Styles (toutes les couleurs viennent des variables du thème)
    // ============================================================
    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println(":root {");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("* { box-sizing: border-box; margin: 0; padding: 0; }");
        out.println("body { font-family: 'Segoe UI', Arial, sans-serif; background-color: var(--bg-page); color: var(--text); display: flex; height: 100vh; overflow: hidden; }");
        out.println(".sidebar { width: 340px; background: var(--card); border-right: 1px solid var(--border); display: flex; flex-direction: column; height: 100%; flex-shrink: 0; overflow: hidden; }");
        out.println(".sidebar-header { padding: 20px; background: var(--header-bg); color: var(--header-text); font-weight: bold; font-size: 14px; text-transform: uppercase; letter-spacing: 0.5px; border-bottom: 3px solid var(--danger); }");
        out.println(".sidebar-content { flex: 1; overflow-y: auto; padding: 20px; }");
        out.println(".sidebar-footer { padding: 15px 20px; background: var(--card); border-top: 1px solid var(--border-soft); }");
        out.println(".filter-group { margin-bottom: 18px; }");
        out.println(".filter-group label { display: block; font-weight: 600; font-size: 11px; color: var(--muted); text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 6px; }");
        out.println(".filter-group select { width: 100%; padding: 10px 14px; font-size: 12px; border: 1px solid var(--input-border); border-radius: 8px; background: var(--input-bg); color: var(--input-text); cursor: pointer; transition: border 0.2s; }");
        out.println(".filter-group select:focus { outline: none; border-color: var(--primaire); box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 15%, transparent); }");
        out.println(".btn-analyze { width: 100%; background: var(--danger); color: var(--text-on-primary); border: none; padding: 14px; font-size: 14px; font-weight: bold; border-radius: 8px; cursor: pointer; transition: background 0.2s; text-transform: uppercase; letter-spacing: 0.5px; }");
        out.println(".btn-analyze:hover { background: var(--danger-fonce); }");
        out.println(".btn-reset { width: 100%; background: var(--header-bg); color: var(--header-text); border: none; padding: 14px; font-size: 14px; font-weight: bold; border-radius: 8px; cursor: pointer; transition: background 0.2s; text-transform: uppercase; letter-spacing: 0.5px; margin-top: 10px; }");
        out.println(".btn-reset:hover { background: var(--header-hover); }");
        out.println(".main-content { flex: 1; display: flex; flex-direction: column; height: 100%; overflow: hidden; background: var(--card); }");
        out.println(".top-bar { padding: 15px 30px; background: var(--card); border-bottom: 1px solid var(--border-soft); display: flex; justify-content: space-between; align-items: center; flex-shrink: 0; }");
        out.println(".top-bar h2 { font-size: 18px; color: var(--titre); font-weight: 700; }");
        out.println(".top-bar .user-info { font-size: 12px; color: var(--muted); }");
        out.println(".btn-back { text-decoration: none; color: var(--titre); font-weight: 600; font-size: 13px; display: inline-flex; align-items: center; gap: 8px; }");
        out.println(".btn-print { background: var(--accent); color: var(--text-on-primary); border: none; padding: 8px 16px; font-size: 12px; font-weight: bold; border-radius: 6px; cursor: pointer; display: inline-flex; align-items: center; gap: 6px; }");
        out.println(".btn-print:hover { background: var(--accent-fonce); }");
        out.println(".preview-container { flex: 1; padding: 30px; overflow-y: auto; background: var(--bg-page); }");

        out.println(".kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 30px; }");
        out.println(".kpi-card { background: var(--card); padding: 20px; border-radius: 12px; border: 1px solid var(--border-soft); text-align: center; box-shadow: 0 2px 4px color-mix(in srgb, var(--shadow) 25%, transparent); }");
        out.println(".kpi-card .value { font-size: 20px; font-weight: 700; color: var(--titre); font-variant-numeric: tabular-nums; }");
        out.println(".kpi-card .label { font-size: 12px; color: var(--muted); margin-top: 4px; }");

        out.println(".card { background: var(--card); border-radius: 12px; border: 1px solid var(--border-soft); padding: 24px; margin-bottom: 30px; }");
        out.println(".card:last-child { margin-bottom: 0; }");
        out.println(".card-title { font-size: 15px; font-weight: 700; color: var(--titre); margin-bottom: 16px; }");

        out.println(".taux-high { --taux: var(--success); }");
        out.println(".taux-mid { --taux: var(--warning); }");
        out.println(".taux-low { --taux: var(--error); }");
        out.println(".coverage-card { padding: 20px; }");
        out.println(".coverage-head { display: flex; justify-content: space-between; align-items: center; }");
        out.println(".coverage-title { font-weight: 600; font-size: 14px; color: var(--titre); }");
        out.println(".coverage-pct { font-size: 20px; font-weight: 700; color: var(--taux); }");
        out.println(".coverage-track { margin-top: 8px; background: var(--border-soft); border-radius: 99px; height: 8px; overflow: hidden; }");
        out.println(".coverage-fill { height: 100%; background: var(--taux); border-radius: 99px; }");
        out.println(".taux-val { color: var(--taux); font-weight: 600; }");

        out.println(".warn-box { color: var(--warn-text); padding: 12px; background: var(--warn-bg); border: 1px solid var(--warn-border); border-radius: 8px; }");
        out.println(".empty-note { padding: 20px; text-align: center; color: var(--muted); }");

        out.println(".data-table { width: 100%; border-collapse: collapse; font-size: 12px; background: var(--card); border-radius: 12px; overflow: hidden; box-shadow: 0 2px 8px color-mix(in srgb, var(--shadow) 30%, transparent); }");
        out.println(".data-table th { background: var(--thead-bg); color: var(--text); padding: 12px 16px; text-align: left; font-weight: 600; font-size: 11px; text-transform: uppercase; letter-spacing: 0.3px; }");
        out.println(".data-table td { padding: 12px 16px; border-bottom: 1px solid var(--border-soft); }");
        out.println(".data-table tr:hover td { background: var(--row-hover); }");
        out.println(".data-table .right { text-align: right; font-variant-numeric: tabular-nums; }");
        out.println(".data-table .center { text-align: center; }");
        out.println(".data-table .more-row { text-align: center; color: var(--muted); font-style: italic; }");

        out.println(".welcome-card { background: var(--card); padding: 50px; border-radius: 16px; border: 1px solid var(--border-soft); text-align: center; max-width: 600px; margin: 60px auto; border-top: 4px solid var(--danger); }");
        out.println(".welcome-card h3 { color: var(--titre); font-size: 22px; margin-bottom: 12px; }");
        out.println(".welcome-card p { color: var(--muted); font-size: 14px; line-height: 1.6; }");
        out.println(".welcome-card .welcome-hint { font-size: 12px; color: var(--faint); margin-top: 10px; }");

        out.println(".status-bar { background: var(--header-bg); color: var(--status-text); padding: 12px 30px; font-size: 12px; display: flex; justify-content: space-between; align-items: center; flex-shrink: 0; }");
        out.println(".status-bar .version { font-weight: 600; font-size: 10px; color: var(--status-muted); }");

        out.println("@media print {");
        out.println("  .sidebar, .top-bar, .status-bar { display: none !important; }");
        out.println("  body { height: auto !important; overflow: visible !important; display: block !important; }");
        out.println("  .main-content { height: auto !important; overflow: visible !important; }");
        out.println("  .preview-container { padding: 20px !important; background: var(--card) !important; }");
        out.println("  .kpi-card { border: 1px solid var(--border) !important; }");
        out.println("}");
        out.println("</style>");
    }

    /**
     * Variables CSS issues uniquement de ThemeDefined / ThemeConfig.
     * Les teintes dérivées suivent le mode LIGHT / DARK.
     */
    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String error   = cfg.get("error");

        StringBuilder sb = new StringBuilder(2048);

        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");

        // Couleurs du thème de l'utilisateur
        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --accent:").append(accent).append(";\n");
        sb.append("  --accent-fonce:").append(ThemeConfig.assombrir(accent, 0.20)).append(";\n");
        sb.append("  --danger:").append(error).append(";\n");
        sb.append("  --danger-fonce:").append(ThemeConfig.assombrir(error, 0.20)).append(";\n");

        // Bandeaux (en-tête latéral, barre d'état, bouton réinitialiser)
        sb.append("  --header-bg:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --header-hover:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --header-text:").append(cfg.get("text-on-primary")).append(";\n");
        sb.append("  --status-text:").append(ThemeConfig.eclaircir(primary, 0.75)).append(";\n");
        sb.append("  --status-muted:").append(ThemeConfig.eclaircir(primary, 0.55)).append(";\n");
        sb.append("  --text-on-primary:").append(cfg.get("text-on-primary")).append(";\n");

        // Titres : primaire assombri en clair, texte principal en sombre
        sb.append("  --titre:").append(dark
                ? cfg.get("text-primary")
                : ThemeConfig.assombrir(primary, 0.40)).append(";\n");

        // Fonds, bordures, textes
        sb.append("  --bg-page:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");
        sb.append("  --border-soft:").append(cfg.get("divider")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --faint:").append(cfg.get("text-disabled")).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");

        // Champs
        sb.append("  --input-bg:").append(cfg.get("input-bg")).append(";\n");
        sb.append("  --input-text:").append(cfg.get("input-text")).append(";\n");
        sb.append("  --input-border:").append(cfg.get("input-border")).append(";\n");

        // Tableaux
        sb.append("  --thead-bg:").append(cfg.get("table-header-bg")).append(";\n");
        sb.append("  --row-hover:").append(cfg.get("table-row-hover")).append(";\n");

        // Sémantiques (taux de couverture)
        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --warning:").append(cfg.get("warning")).append(";\n");
        sb.append("  --error:").append(error).append(";\n");

        // Avertissement
        sb.append("  --warn-bg:").append(cfg.get("alert-warning-bg")).append(";\n");
        sb.append("  --warn-border:").append(cfg.get("alert-warning-border")).append(";\n");
        sb.append("  --warn-text:").append(cfg.get("alert-warning-text")).append(";\n");

        return sb.toString();
    }

    // ============================================================
    //  Utilitaires
    // ============================================================
    private String safe(String s) { return s == null ? "" : s; }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private String safeDepartement(String dept) {
        if (dept == null || dept.isBlank()) return "-";
        String lib = Constantes.getDepartementLibelle(
                Constantes.normalizeDepartmentCode(dept));
        return (lib != null) ? lib : dept;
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