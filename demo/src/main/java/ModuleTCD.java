import java.io.IOException;
import java.io.PrintWriter;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-tcd")
public class ModuleTCD extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(ModuleTCD.class.getName());
    private final transient InvestissementData investissementData = new InvestissementData();

    private static final DecimalFormat df = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    // Options disponibles
    private static final String[] DIMENSIONS = {
        "Département", "Ministère (sigle)", "Article", "Année fiscale",
        "Pouvoir", "Secteur", "Programme", "Bailleur"
    };

    // ✅ Mesures adaptées au nouveau modèle
    private static final String[] VALEURS = {
        "Montant alloué", "Coût Projet", "Nombre d'alinéas"
    };

    // ============================================================
    //  DO GET
    // ============================================================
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
                || !currentAcces.hasRead("module-tcd")) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        try {
            // ✅ Source unique : alinéas de la table investissements
            List<Investissement> allData = investissementData.findAllAlineas();
            if (allData == null) allData = new ArrayList<>();

            String action = request.getParameter("action");
            String ligneDim = request.getParameter("ligneDim");
            String colonneDim = request.getParameter("colonneDim");
            String valeurMesure = request.getParameter("valeurMesure");

            // Valeurs par défaut
            if (ligneDim == null || ligneDim.isEmpty()) ligneDim = "Département";
            if (colonneDim == null || colonneDim.isEmpty()) colonneDim = "Année fiscale";
            if (valeurMesure == null || valeurMesure.isEmpty()) valeurMesure = "Montant alloué";

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                out.println("<!DOCTYPE html>");
                out.println("<html lang=\"fr\">");
                out.println("<head>");
                out.println("<meta charset=\"UTF-8\">");
                out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
                out.println("<title>DASIP - Tableaux Croisés Dynamiques (TCD)</title>");
                out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js\"></script>");
                out.println("<script src=\"https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2\"></script>");

                // ----- Styles (inchangés) -----
                out.println("<style>");
                out.println("* { box-sizing: border-box; margin: 0; padding: 0; }");
                out.println("body { font-family: 'Segoe UI', Arial, sans-serif; background-color: #f5f8fa; color: #2d3748; display: flex; height: 100vh; overflow: hidden; }");
                out.println(".sidebar { width: 320px; background: #ffffff; border-right: 1px solid #cbd5e0; display: flex; flex-direction: column; height: 100%; flex-shrink: 0; overflow: hidden; }");
                out.println(".sidebar-header { padding: 20px; background: #0a1637; color: white; font-weight: bold; font-size: 14px; text-transform: uppercase; letter-spacing: 0.5px; border-bottom: 3px solid #c80000; }");
                out.println(".sidebar-content { flex: 1; overflow-y: auto; padding: 20px; }");
                out.println(".sidebar-footer { padding: 15px 20px; background: #ffffff; border-top: 1px solid #e2e8f0; }");
                out.println(".filter-group { margin-bottom: 18px; }");
                out.println(".filter-group label { display: block; font-weight: 600; font-size: 11px; color: #64748b; text-transform: uppercase; letter-spacing: 0.5px; margin-bottom: 6px; }");
                out.println(".filter-group select { width: 100%; padding: 10px 14px; font-size: 12px; border: 1px solid #e2e8f0; border-radius: 8px; background: #ffffff; color: #1e293b; cursor: pointer; transition: border 0.2s; }");
                out.println(".filter-group select:focus { outline: none; border-color: #0a1637; box-shadow: 0 0 0 3px rgba(10, 22, 55, 0.1); }");
                out.println(".btn-generate { width: 100%; background: #c80000; color: white; border: none; padding: 14px; font-size: 14px; font-weight: bold; border-radius: 8px; cursor: pointer; transition: background 0.2s; text-transform: uppercase; letter-spacing: 0.5px; }");
                out.println(".btn-generate:hover { background: #a00000; }");
                out.println(".btn-export { width: 100%; background: #2e7d32; color: white; border: none; padding: 14px; font-size: 14px; font-weight: bold; border-radius: 8px; cursor: pointer; transition: background 0.2s; text-transform: uppercase; letter-spacing: 0.5px; margin-top: 10px; }");
                out.println(".btn-export:hover { background: #1b5e20; }");
                out.println(".main-content { flex: 1; display: flex; flex-direction: column; height: 100%; overflow: hidden; background: #ffffff; }");
                out.println(".top-bar { padding: 15px 30px; background: #ffffff; border-bottom: 1px solid #e2e8f0; display: flex; justify-content: space-between; align-items: center; flex-shrink: 0; }");
                out.println(".top-bar h2 { font-size: 18px; color: #0a1637; font-weight: 700; }");
                out.println(".top-bar .user-info { font-size: 12px; color: #64748b; }");
                out.println(".btn-back { text-decoration: none; color: #0a1637; font-weight: 600; font-size: 13px; display: inline-flex; align-items: center; gap: 8px; }");
                out.println(".preview-container { flex: 1; padding: 20px 30px; overflow-y: auto; background: #f8fafc; }");
                out.println(".data-table { width: 100%; border-collapse: collapse; font-size: 12px; background: white; border-radius: 12px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.04); }");
                out.println(".data-table th { background: #f1f5f9; color: #1e293b; padding: 12px 16px; text-align: left; font-weight: 600; font-size: 11px; text-transform: uppercase; letter-spacing: 0.3px; }");
                out.println(".data-table td { padding: 12px 16px; border-bottom: 1px solid #f1f5f9; }");
                out.println(".data-table tr:hover td { background: #f8fafc; }");
                out.println(".data-table .right { text-align: right; }");
                out.println(".data-table .center { text-align: center; }");
                out.println(".data-table .total-row { background: #f1f5f9; font-weight: bold; }");
                out.println(".data-table .total-row td { background: #f1f5f9; }");
                out.println(".welcome-card { background: white; padding: 50px; border-radius: 16px; border: 1px solid #e2e8f0; text-align: center; max-width: 600px; margin: 60px auto; border-top: 4px solid #c80000; }");
                out.println(".welcome-card h3 { color: #0a1637; font-size: 22px; margin-bottom: 12px; }");
                out.println(".welcome-card p { color: #64748b; font-size: 14px; line-height: 1.6; }");
                out.println(".chart-container { background: white; border-radius: 12px; border: 1px solid #e2e8f0; padding: 20px; margin-top: 20px; }");
                out.println(".chart-container h4 { font-size: 14px; color: #0a1637; margin-bottom: 15px; }");
                out.println(".status-bar { background: #0a1637; color: #c8d8ff; padding: 12px 30px; font-size: 12px; display: flex; justify-content: space-between; align-items: center; flex-shrink: 0; }");
                out.println(".status-bar .version { font-weight: 600; font-size: 10px; color: #8aa3c0; }");
                out.println("@media print { .sidebar, .top-bar, .status-bar { display: none !important; } body { height: auto !important; overflow: visible !important; display: block !important; } .main-content { height: auto !important; overflow: visible !important; } .preview-container { padding: 20px !important; background: white !important; } }");
                out.println("</style>");
                out.println("</head>");
                out.println("<body>");

                // ----- Formulaire -----
                out.println("<form action=\"" + request.getContextPath() + "/ui-tcd\" method=\"GET\" style=\"display: flex; width: 100%; height: 100%; margin: 0;\">");
                out.println("<input type=\"hidden\" name=\"action\" value=\"generate\">");

                // ----- Sidebar -----
                out.println("<div class=\"sidebar\">");
                out.println("<div class=\"sidebar-header\">📊 CONFIGURATION TCD</div>");
                out.println("<div class=\"sidebar-content\">");

                // Lignes
                out.println("<div class=\"filter-group\">");
                out.println("<label>📋 Lignes (dimension)</label>");
                out.println("<select name=\"ligneDim\">");
                for (String dim : DIMENSIONS) {
                    boolean sel = dim.equals(ligneDim);
                    out.println("<option value=\"" + dim + "\"" + (sel ? " selected" : "") + ">" + dim + "</option>");
                }
                out.println("</select></div>");

                // Colonnes
                out.println("<div class=\"filter-group\">");
                out.println("<label>📋 Colonnes (dimension)</label>");
                out.println("<select name=\"colonneDim\">");
                for (String dim : DIMENSIONS) {
                    boolean sel = dim.equals(colonneDim);
                    out.println("<option value=\"" + dim + "\"" + (sel ? " selected" : "") + ">" + dim + "</option>");
                }
                out.println("</select></div>");

                // Valeur
                out.println("<div class=\"filter-group\">");
                out.println("<label>💰 Valeur à agréger</label>");
                out.println("<select name=\"valeurMesure\">");
                for (String val : VALEURS) {
                    boolean sel = val.equals(valeurMesure);
                    out.println("<option value=\"" + val + "\"" + (sel ? " selected" : "") + ">" + val + "</option>");
                }
                out.println("</select></div>");

                out.println("</div>");
                out.println("<div class=\"sidebar-footer\">");
                out.println("<button type=\"submit\" class=\"btn-generate\">📊 GÉNÉRER LE TABLEAU</button>");
                if ("generate".equals(action)) {
                    out.println("<button type=\"button\" class=\"btn-export\" onclick=\"exportCSV()\">📥 EXPORTER EN CSV</button>");
                }
                out.println("</div>");
                out.println("</div>");

                // ----- Main content -----
                out.println("<div class=\"main-content\">");
                out.println("<div class=\"top-bar\">");
                out.println("<div style=\"display:flex; align-items:center; gap:20px;\">");
                out.println("<a href=\"" + request.getContextPath() + "/dashboard\" class=\"btn-back\">⬅ Retour</a>");
                out.println("<h2>TABLEAUX CROISÉS DYNAMIQUES (TCD)</h2>");
                out.println("</div>");
                out.println("<div class=\"user-info\">");
                out.println("Utilisateur : " + safeHtml(currentUser.getLogin()));
                out.println("</div>");
                out.println("</div>");

                out.println("<div class=\"preview-container\">");

                if ("generate".equals(action)) {
                    if (ligneDim.equals(colonneDim)) {
                        out.println("<div class=\"welcome-card\">");
                        out.println("<h3>⚠️ Configuration invalide</h3>");
                        out.println("<p>La dimension des lignes et des colonnes doit être différente.</p>");
                        out.println("</div>");
                    } else if (allData.isEmpty()) {
                        out.println("<div class=\"welcome-card\">");
                        out.println("<h3>📭 Aucune donnée</h3>");
                        out.println("<p>Aucune donnée disponible dans la base.</p>");
                        out.println("</div>");
                    } else {
                        out.println(generateTCDHTML(allData, ligneDim, colonneDim, valeurMesure));
                    }
                } else {
                    out.println("<div class=\"welcome-card\">");
                    out.println("<h3>📊 Tableaux Croisés Dynamiques</h3>");
                    out.println("<p>Configurez votre croisement dans le panneau de gauche, puis cliquez sur <b>Générer le Tableau</b>.</p>");
                    out.println("<p style=\"font-size:12px; color:#94a3b8; margin-top:10px;\">");
                    out.println("Dimensions disponibles : " + String.join(", ", DIMENSIONS));
                    out.println("</p>");
                    out.println("</div>");
                }

                out.println("</div>");

                // ----- Status Bar -----
                out.println("<div class=\"status-bar\">");
                if ("generate".equals(action)) {
                    out.println("<span>📊 " + allData.size() + " alinéa(s) analysé(s)</span>");
                } else {
                    out.println("<span>⏳ Prêt. Sélectionnez les dimensions et générez le tableau.</span>");
                }
                out.println("<span class=\"version\">Version Premium</span>");
                out.println("</div>");

                out.println("</div>");
                out.println("</form>");

                // ----- Scripts -----
                out.println("<script>");
                out.println("function exportCSV() {");
                out.println("  var table = document.getElementById('tcdTable');");
                out.println("  if (!table) { alert('Aucun tableau à exporter.'); return; }");
                out.println("  var csv = [];");
                out.println("  var rows = table.querySelectorAll('tr');");
                out.println("  for (var i = 0; i < rows.length; i++) {");
                out.println("    var row = [];");
                out.println("    var cols = rows[i].querySelectorAll('td, th');");
                out.println("    for (var j = 0; j < cols.length; j++) {");
                out.println("      row.push('\"' + cols[j].textContent.trim() + '\"');");
                out.println("    }");
                out.println("    csv.push(row.join(';'));");
                out.println("  }");
                out.println("  var csvContent = csv.join('\\n');");
                out.println("  var blob = new Blob(['\\uFEFF' + csvContent], { type: 'text/csv;charset=utf-8;' });");
                out.println("  var link = document.createElement('a');");
                out.println("  link.href = URL.createObjectURL(blob);");
                out.println("  link.download = 'tcd_dasip.csv';");
                out.println("  link.click();");
                out.println("}");

                if ("generate".equals(action) && !allData.isEmpty()) {
                    out.println("document.addEventListener('DOMContentLoaded', function() {");
                    out.println("  var ctx = document.getElementById('chartCanvas');");
                    out.println("  if (!ctx) return;");
                    out.println("  var labels = " + getChartLabels(allData, ligneDim) + ";");
                    out.println("  var datasets = " + getChartDatasets(allData, ligneDim, colonneDim, valeurMesure) + ";");
                    out.println("  new Chart(ctx, {");
                    out.println("    type: 'bar',");
                    out.println("    data: { labels: labels, datasets: datasets },");
                    out.println("    options: {");
                    out.println("      responsive: true,");
                    out.println("      maintainAspectRatio: false,");
                    out.println("      plugins: {");
                    out.println("        legend: { position: 'top' },");
                    out.println("        tooltip: {");
                    out.println("          callbacks: {");
                    out.println("            label: function(context) {");
                    out.println("              return context.dataset.label + ': ' + context.parsed.y.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });");
                    out.println("            }");
                    out.println("          }");
                    out.println("        }");
                    out.println("      },");
                    out.println("      scales: {");
                    out.println("        y: {");
                    out.println("          beginAtZero: true,");
                    out.println("          ticks: {");
                    out.println("            callback: function(value) {");
                    out.println("              return value >= 1e9 ? (value / 1e9).toFixed(1) + 'G' : value >= 1e6 ? (value / 1e6).toFixed(0) + 'M' : value;");
                    out.println("            }");
                    out.println("          }");
                    out.println("        }");
                    out.println("      }");
                    out.println("    }");
                    out.println("  });");
                    out.println("});");
                }
                out.println("</script>");

                out.println("</body>");
                out.println("</html>");
            }

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erreur ModuleTCD", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Erreur interne.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    // ============================================================
    //  GÉNÉRATION DU TCD EN HTML
    // ============================================================
    private String generateTCDHTML(List<Investissement> allData, String ligneDim,
                                   String colonneDim, String valeurMesure) {
        StringBuilder html = new StringBuilder();

        try {
            Map<String, Map<String, Double>> pivotMap = new HashMap<>();
            Set<String> ligneSet = new TreeSet<>();
            Set<String> colonneSet = new TreeSet<>();

            for (Investissement inv : allData) {
                if (inv == null) continue;
                String ligneValue   = getDimensionValue(inv, ligneDim);
                String colonneValue = getDimensionValue(inv, colonneDim);
                Double valeur       = getMeasureValue(inv, valeurMesure);

                ligneSet.add(ligneValue);
                colonneSet.add(colonneValue);

                Map<String, Double> ligneMap = pivotMap.computeIfAbsent(ligneValue, k -> new HashMap<>());
                ligneMap.merge(colonneValue, valeur, Double::sum);
            }

            List<String> lignes   = new ArrayList<>(ligneSet);
            List<String> colonnes = new ArrayList<>(colonneSet);
            Collections.sort(lignes);
            Collections.sort(colonnes);

            html.append("<div style='max-width:100%; overflow-x:auto;'>");
            html.append("<table class='data-table' id='tcdTable'>");
            html.append("<thead><tr>");
            html.append("<th>").append(escapeHtml(ligneDim)).append(" \\ ")
                .append(escapeHtml(colonneDim)).append("</th>");
            for (String col : colonnes) {
                html.append("<th class='right'>").append(escapeHtml(col)).append("</th>");
            }
            html.append("<th class='right'>TOTAL LIGNE</th>");
            html.append("</tr></thead><tbody>");

            double grandTotal = 0.0;
            double[] colTotals = new double[colonnes.size()];

            for (String ligne : lignes) {
                html.append("<tr>");
                html.append("<td><b>").append(escapeHtml(ligne)).append("</b></td>");
                double totalLigne = 0.0;
                Map<String, Double> ligneMap = pivotMap.get(ligne);
                for (int i = 0; i < colonnes.size(); i++) {
                    String col = colonnes.get(i);
                    Double val = 0.0;
                    if (ligneMap != null && ligneMap.containsKey(col)) {
                        val = ligneMap.get(col);
                    }
                    html.append("<td class='right'>").append(df.format(val)).append("</td>");
                    totalLigne += val;
                    colTotals[i] += val;
                }
                html.append("<td class='right'><b>").append(df.format(totalLigne)).append("</b></td>");
                html.append("</tr>");
                grandTotal += totalLigne;
            }

            // Ligne de total
            html.append("<tr class='total-row'>");
            html.append("<td><b>TOTAL COLONNE</b></td>");
            for (int i = 0; i < colonnes.size(); i++) {
                html.append("<td class='right'><b>").append(df.format(colTotals[i])).append("</b></td>");
            }
            html.append("<td class='right'><b>").append(df.format(grandTotal)).append("</b></td>");
            html.append("</tr>");

            html.append("</tbody></table>");

            html.append("<p style='font-size:12px; color:#64748b; margin-top:10px;'>");
            html.append(lignes.size()).append(" lignes × ").append(colonnes.size()).append(" colonnes");
            html.append(" | Valeur : <b>").append(escapeHtml(valeurMesure)).append("</b>");
            html.append("</p>");

            // Graphique
            html.append("<div class='chart-container'>");
            html.append("<h4>📊 Analyse Graphique : ").append(escapeHtml(valeurMesure))
                .append(" par ").append(escapeHtml(ligneDim)).append("</h4>");
            html.append("<div style='position:relative; width:100%; height:400px;'>");
            html.append("<canvas id='chartCanvas'></canvas>");
            html.append("</div>");
            html.append("</div>");

            html.append("</div>");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erreur génération TCD", e);
            html.append("<div style='color:red; padding:20px;'>Erreur lors de la génération du tableau : ")
                .append(escapeHtml(e.getMessage())).append("</div>");
        }

        return html.toString();
    }

private String getDimensionValue(Investissement inv, String dimension) {
    if (inv == null) return "Non défini";

    switch (dimension) {

        case "Département": {
            String code = inv.getDepartement();
            String norm = Constantes.normalizeDepartmentCode(code);
            String lib = Constantes.getDepartementLibelle(norm);
            return (lib != null) ? lib
                    : (code != null ? code : "Non défini");
        }

        case "Ministère (sigle)": {
            int entite = inv.getEntite();
            String code4 = String.format("%04d", entite);
            String sigle = Constantes.getSigleFromCode(code4);
            return (sigle != null) ? sigle : code4;
        }

        case "Article": {
            int alineaId = inv.getAlineaId();
            int art = alineaId >= 100 ? alineaId / 100 : alineaId;
            String libArt = Constantes.getArticleLibelle(art);
            return art + " - " + (libArt != null ? libArt : "Autre");
        }

        case "Année fiscale": {
            String af = inv.getExerciceFiscal();
            return (af != null && !af.trim().isEmpty())
                    ? af.trim() : "Inconnue";
        }

        case "Pouvoir":
            return Constantes.getPouvoirLibelle(inv.getPouvoir());

        case "Secteur":
            return Constantes.getSecteurLibelle(inv.getSecteur());

        case "Programme": {
            int programme = inv.getProgramme();
            return "Prog. " + String.format("%03d", programme);
        }

        case "Bailleur":
            return "Multi-bailleurs";

        default:
            return "Non défini";
    }
}

 private double getMeasureValue(Investissement inv, String mesure) {

    if (inv == null || mesure == null) {
        return 0.0;
    }

    switch (mesure) {

        case "Montant alloué":
            return inv.getTtAllocations();

        case "Coût Projet":
            // À remplacer par la méthode de recherche réelle
            // du coût correspondant à inv.getProjetId().
            return 0.0;

        case "Nombre d'alinéas":
            return 1.0;

        default:
            return 0.0;
    }
}

    private String getChartLabels(List<Investissement> allData, String ligneDim) {
        Set<String> labels = new TreeSet<>();
        for (Investissement inv : allData) {
            if (inv == null) continue;
            labels.add(getDimensionValue(inv, ligneDim));
        }
        List<String> sortedLabels = new ArrayList<>(labels);
        Collections.sort(sortedLabels);

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < sortedLabels.size(); i++) {
            sb.append("'").append(escapeJs(sortedLabels.get(i))).append("'");
            if (i < sortedLabels.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    private String getChartDatasets(List<Investissement> allData, String ligneDim,
                                    String colonneDim, String valeurMesure) {
        Map<String, Map<String, Double>> pivotMap = new HashMap<>();
        Set<String> ligneSet = new TreeSet<>();
        Set<String> colonneSet = new TreeSet<>();

        for (Investissement inv : allData) {
            if (inv == null) continue;
            String ligneValue   = getDimensionValue(inv, ligneDim);
            String colonneValue = getDimensionValue(inv, colonneDim);
            double valeur       = getMeasureValue(inv, valeurMesure);

            ligneSet.add(ligneValue);
            colonneSet.add(colonneValue);

            Map<String, Double> ligneMap = pivotMap.computeIfAbsent(ligneValue, k -> new HashMap<>());
            ligneMap.merge(colonneValue, valeur, Double::sum);
        }

        List<String> lignes   = new ArrayList<>(ligneSet);
        List<String> colonnes = new ArrayList<>(colonneSet);
        Collections.sort(lignes);
        Collections.sort(colonnes);

        String[] colors = {
            "#3498DB", "#E74C3C", "#2ECC71", "#F39C12", "#9B59B6",
            "#1ABC9C", "#E67E22", "#2980B9", "#C0392B", "#27AE60"
        };

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < colonnes.size(); i++) {
            String col = colonnes.get(i);
            sb.append("{");
            sb.append("label: '").append(escapeJs(col)).append("',");
            sb.append("data: [");
            for (int j = 0; j < lignes.size(); j++) {
                String ligne = lignes.get(j);
                Map<String, Double> ligneMap = pivotMap.get(ligne);
                Double val = 0.0;
                if (ligneMap != null && ligneMap.containsKey(col)) {
                    val = ligneMap.get(col);
                }
                sb.append(val);
                if (j < lignes.size() - 1) sb.append(",");
            }
            sb.append("],");
            sb.append("backgroundColor: '").append(colors[i % colors.length]).append("',");
            sb.append("borderRadius: 4");
            sb.append("}");
            if (i < colonnes.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    // ============================================================
    //  HELPERS
    // ============================================================
    private String escapeJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String safeHtml(String s) { return escapeHtml(s); }
}