import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

public class ModuleRapportChapitre {

    private static final DecimalFormat df = new DecimalFormat("#,##0.00", new DecimalFormatSymbols(Locale.US));

    public static String buildTable(List<Investissement> filtered) {
        Map<String, Double> byChapitre = new LinkedHashMap<>();
        double totalGlobal = 0;

        for (Investissement inv : filtered) {
            String pid = inv.getProjetId();
            String chap = "";
            if (pid != null && pid.length() >= 5) {
                chap = pid.substring(0, 5); // 5 premiers chiffres = chapitre
            } else if (pid != null) {
                chap = pid;
            }
            
            if (chap == null || chap.trim().isEmpty()) {
                chap = "Inconnu";
            }
            
            String libelle = "Chapitre " + chap;
            double montant = inv.getTtAllocations();
            byChapitre.merge(libelle, montant, Double::sum);
            totalGlobal += montant;
        }

        // Trier par ordre décroissant
        Map<String, Double> sortedByChapitre = byChapitre.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(20) // Limiter à 20 chapitres pour la lisibilité
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='margin-top:30px;'>");
        sb.append("<div class='section-title' style='font-size:15px; font-weight:bold; color:#264653; border-left:4px solid #D32F2F; padding-left:10px;'>")
          .append("3. RÉPARTITION PAR CHAPITRE BUDGÉTAIRE</div>");

        // Synthèse narrative
        if (!sortedByChapitre.isEmpty()) {
            String dominant = sortedByChapitre.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse("non défini");
            
            double pctDominant = totalGlobal > 0 ? (sortedByChapitre.get(dominant) / totalGlobal) * 100 : 0;
            
            int nbChapitres = sortedByChapitre.size();

            sb.append("<div class='interpretation-box'>")
              .append("📊 L'analyse par chapitre budgétaire révèle une concentration des investissements sur le <b>")
              .append(dominant).append("</b> avec <b>").append(String.format(Locale.US, "%.1f", pctDominant)).append("%</b> des crédits, ")
              .append("sur un total de <b>").append(nbChapitres).append("</b> chapitres. ")
              .append("Cette répartition illustre la structure budgétaire et les priorités sectorielles de l'État.")
              .append("</div>");
        }

        // Tableau
        sb.append("<table class='data-table' style='width:100%; border-collapse:collapse; margin-bottom:15px; font-size:11px;'>");
        sb.append("<thead><tr style='background:#3A6073; color:white;'>")
          .append("<th style='padding:10px; text-align:left;'>Chapitre Budgétaire</th>")
          .append("<th style='padding:10px; text-align:right;'>Enveloppe</th>")
          .append("<th style='padding:10px; text-align:center;'>%</th>")
          .append("<th style='padding:10px; text-align:center;'>Répartition</th>")
          .append("</tr></thead><tbody>");

        for (Map.Entry<String, Double> e : sortedByChapitre.entrySet()) {
            double pct = totalGlobal > 0 ? (e.getValue() / totalGlobal) * 100 : 0;
            String barre = genererBarre(pct);
            sb.append("<tr>")
              .append("<td style='padding:8px; font-size:11px; font-weight:500;'>").append(e.getKey()).append("</td>")
              .append("<td style='padding:8px; text-align:right; font-weight:bold;'>")
              .append(df.format(e.getValue())).append("</td>")
              .append("<td style='padding:8px; text-align:center;'>")
              .append(String.format(Locale.US, "%.1f%%", pct)).append("</td>")
              .append("<td style='padding:8px;'>").append(barre).append("</td>")
              .append("</tr>");
        }

        sb.append("<tr style='background:#EDF2F7; font-weight:bold;'>")
          .append("<td style='padding:8px;'>TOTAL GÉNÉRAL</td>")
          .append("<td style='padding:8px; text-align:right;'>").append(df.format(totalGlobal)).append("</td>")
          .append("<td style='padding:8px; text-align:center;'>100.0 %</td>")
          .append("<td style='padding:8px;'></td>")
          .append("</tr></tbody></table>");

        // Graphique horizontal en barres avec Chart.js
        sb.append(genererBarChart(sortedByChapitre, totalGlobal));

        sb.append("</div>");
        return sb.toString();
    }

    /**
     * Génère une barre de progression HTML
     */
    private static String genererBarre(double pourcentage) {
        int largeur = (int) Math.min(pourcentage * 2, 200);
        String couleur = "#3A6073";
        if (pourcentage > 50) couleur = "#D32F2F";
        else if (pourcentage > 25) couleur = "#F57C00";
        
        return "<div class='bar-container'>" +
               "<div class='bar-fill' style='background:linear-gradient(90deg, " + couleur + ", #4A7C96); width:" + largeur + "px;'></div>" +
               "</div>";
    }

    /**
     * Génère un graphique horizontal en barres avec Chart.js
     */
    private static String genererBarChart(Map<String, Double> data, double totalGlobal) {
        if (data.isEmpty()) {
            return "<p style='text-align:center; color:#666;'>Aucune donnée disponible pour le graphique.</p>";
        }

        // Palette de couleurs harmonieuse
        List<String> colors = new ArrayList<>();
        String[] palette = {"#3498DB", "#1D3557", "#E63946", "#FFB703", "#4BC0C0", 
                           "#9966FF", "#FF9F40", "#2ECC71", "#3A6073", "#E76F51"};
        for (int i = 0; i < data.size(); i++) {
            colors.add(palette[i % palette.length]);
        }

        List<String> labels = new ArrayList<>(data.keySet());
        List<Double> valeurs = new ArrayList<>(data.values());

        String canvasId = "chartChapitreHoriz_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#FFFFFF; border:1px solid #E8ECEF; border-radius:8px; padding:20px; margin:15px 0;'>");
        sb.append("<div style='font-weight:bold; color:#2D3748; font-size:14px; margin-bottom:15px; text-align:center;'>");
        sb.append("📊 Répartition par Chapitre Budgétaire (Diagramme horizontal et pourcentages)</div>");
        sb.append("<div style='position:relative; width:100%; max-width:800px; margin:0 auto; height:550px;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function initHorizontalBarChartChap() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el) { setTimeout(initHorizontalBarChartChap, 300); return; }");
        sb.append("    if (typeof Chart === 'undefined') { setTimeout(initHorizontalBarChartChap, 300); return; }");
        sb.append("    var ctx = el.getContext('2d');");
        sb.append("    var totalGlobal = ").append(totalGlobal).append(";");
        sb.append("    new Chart(ctx, {");
        sb.append("      type: 'bar',");
        sb.append("      data: {");
        sb.append("        labels: [");
        for (int i = 0; i < labels.size(); i++) {
            sb.append("'").append(labels.get(i).replace("'", "\\'")).append("'");
            if (i < labels.size() - 1) sb.append(",");
        }
        sb.append("],");
        sb.append("        datasets: [{");
        sb.append("          label: 'Enveloppe (HTG)',");
        sb.append("          data: [");
        for (int i = 0; i < valeurs.size(); i++) {
            sb.append(valeurs.get(i));
            if (i < valeurs.size() - 1) sb.append(",");
        }
        sb.append("],");
        sb.append("          backgroundColor: [");
        for (int i = 0; i < colors.size(); i++) {
            sb.append("'").append(colors.get(i)).append("'");
            if (i < colors.size() - 1) sb.append(",");
        }
        sb.append("],");
        sb.append("          borderColor: [");
        for (int i = 0; i < colors.size(); i++) {
            sb.append("'").append(colors.get(i)).append("'");
            if (i < colors.size() - 1) sb.append(",");
        }
        sb.append("],");
        sb.append("          borderWidth: 1,");
        sb.append("          maxBarThickness: 20");
        sb.append("        }]");
        sb.append("      },");
        sb.append("      options: {");
        sb.append("        indexAxis: 'y',");
        sb.append("        responsive: true,");
        sb.append("        maintainAspectRatio: false,");
        sb.append("        plugins: {");
        sb.append("          legend: { display: false },");
        sb.append("          datalabels: {");
        sb.append("            anchor: 'end',");
        sb.append("            align: 'right',");
        sb.append("            formatter: function(value) {");
        sb.append("              let pct = totalGlobal > 0 ? ((value / totalGlobal) * 100).toFixed(1) : 0;");
        sb.append("              return pct + '%';");
        sb.append("            },");
        sb.append("            font: { weight: 'bold', size: 10 },");
        sb.append("            color: '#2D3748'");
        sb.append("          },");
        sb.append("          tooltip: {");
        sb.append("            callbacks: {");
        sb.append("              label: function(context) {");
        sb.append("                let value = context.parsed.x;");
        sb.append("                let pct = totalGlobal > 0 ? ((value / totalGlobal) * 100).toFixed(1) : 0;");
        sb.append("                return ' Montant : ' + value.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + ' HTG (' + pct + '%)';");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        },");
        sb.append("        scales: {");
        sb.append("          x: {");
        sb.append("            beginAtZero: true,");
        sb.append("            ticks: {");
        sb.append("              callback: function(value) {");
        sb.append("                return value >= 1e9 ? (value / 1e9).toFixed(1) + ' G HTG' : (value >= 1e6 ? (value / 1e6).toFixed(0) + ' M HTG' : value);");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        }");
        sb.append("      }");
        sb.append("    });");
        sb.append("  }");
        sb.append("  if (document.readyState === 'complete' || document.readyState === 'interactive') {");
        sb.append("    setTimeout(initHorizontalBarChartChap, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(initHorizontalBarChartChap, 300); });");
        sb.append("  }");
        sb.append("})();");
        sb.append("</script>");
        sb.append("</div>");

        return sb.toString();
    }
}