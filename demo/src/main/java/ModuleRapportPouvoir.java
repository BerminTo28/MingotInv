import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class ModuleRapportPouvoir {

    private static final Logger LOGGER = Logger.getLogger(ModuleRapportPouvoir.class.getName());

    private static final DecimalFormat DF = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    private static final String[] PALETTE = {
        "#264653", "#2A9D8F", "#E76F51", "#4A7C96", "#F4A261",
        "#D32F2F", "#3A6073", "#6B7280", "#84A98C", "#52796F"
    };

    // ============================================================
    //  Point d'entrée
    // ============================================================
    public static String buildTable(List<Investissement> filtered) {
        return buildTable(filtered, true);
    }

    public static String buildTable(List<Investissement> filtered, boolean afficherTitre) {

        // -------- Cas vide --------
        if (filtered == null || filtered.isEmpty()) {
            return "<div style='padding:20px; text-align:center; color:#718096; "
                 + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                 + "Aucune donnée disponible pour les critères sélectionnés."
                 + "</div>";
        }

        // -------- Agrégation par pouvoir --------
        Map<String, Double> byPouvoir = new LinkedHashMap<>();
        double cumulTotal = 0;

        for (Investissement inv : filtered) {
            if (inv == null) continue;

            int pouvoir = inv.getPouvoir();
            String libelle = Constantes.getPouvoirLibelle(pouvoir);
            if (libelle == null || libelle.isBlank()) {
                libelle = "Pouvoir " + pouvoir;
            } else {
                libelle = libelle.trim();
            }

            double montant = inv.getTtAllocations();
            if (montant < 0) {
                LOGGER.warning(() -> "Montant négatif pour pouvoir " + pouvoir + " : " + montant);
            }

            byPouvoir.merge(libelle, montant, Double::sum);
            cumulTotal += montant;
        }

        if (byPouvoir.isEmpty()) {
            return "<div style='padding:20px; text-align:center; color:#718096; "
                 + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                 + "Aucun pouvoir exploitable dans les données fournies."
                 + "</div>";
        }

        final double totalGlobal = cumulTotal;

        // -------- Tri décroissant --------
        final Map<String, Double> sortedByPouvoir = byPouvoir.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        // -------- Construction HTML --------
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='margin-top:30px; font-family: \"Inter\", system-ui, -apple-system, sans-serif; color: #1e293b; background: #f8fafc; padding: 24px; border-radius: 16px;'>");

        // -------- En-tête de section (optionnel) --------
        if (afficherTitre) {
            sb.append("<div style='display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");
            sb.append("<div style='font-size: 18px; font-weight: 800; color: #0f172a; display: flex; align-items: center; gap: 10px;'>")
              .append("<span style='background: #D32F2F; width: 8px; height: 24px; border-radius: 4px; display: inline-block;'></span>")
              .append("RÉPARTITION PAR POUVOIR DE L'ÉTAT</div>");
            sb.append("<div style='font-size: 13px; font-weight: 600; background: #e0f2fe; color: #0369a1; padding: 6px 12px; border-radius: 20px;'>Pouvoir</div>");
            sb.append("</div>");
        }

        // -------- Synthèse narrative --------
        String dominant = sortedByPouvoir.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("non défini");

        double montantDominant = sortedByPouvoir.getOrDefault(dominant, 0.0);
        double pctDominant = totalGlobal > 0 ? (montantDominant / totalGlobal) * 100 : 0;
        int nbPouvoirs = sortedByPouvoir.size();

        sb.append("<div style='background: linear-gradient(135deg, #ffffff 0%, #f1f5f9 100%); border: 1px solid #e2e8f0; border-left: 5px solid #3A6073; padding: 18px 20px; margin-bottom: 24px; border-radius: 12px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>")
          .append("<div style='display: flex; align-items: flex-start; gap: 12px;'>")
          .append("<span style='font-size: 22px;'>⚖️</span>")
          .append("<div style='font-size: 13.5px; line-height: 1.6; color: #334155;'>")
          .append("L'examen de la répartition des investissements publics par pouvoir de l'État met en évidence une concentration des ressources au profit de <b>")
          .append(escapeHtml(dominant))
          .append("</b>, lequel représente à lui seul <b>")
          .append(String.format(Locale.US, "%.1f", pctDominant))
          .append("%</b> de l'enveloppe globale (soit <b>")
          .append(DF.format(montantDominant))
          .append(" HTG</b>). ");

        if (pctDominant > 50) {
            sb.append("Cette hégémonie budgétaire traduit la centralisation des grands chantiers d'infrastructure et des responsabilités opérationnelles de l'exécutif dans la mise en œuvre des politiques publiques. ");
        } else {
            sb.append("Cette répartition équilibrée illustre un partage collégial des responsabilités budgétaires entre les différentes branches institutionnelles. ");
        }
        sb.append("Le graphique et le tableau ci-dessous permettent d'appréhender le poids relatif de chaque pouvoir au sein de l'écosystème budgétaire (")
          .append(nbPouvoirs).append(" pouvoir(s) identifié(s)).");
        sb.append("</div></div></div>");

        // -------- Tableau --------
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; overflow:hidden; box-shadow:0 4px 6px -1px rgba(0,0,0,0.02); margin-bottom:24px;'>");
        sb.append("<div style='padding:16px 20px; font-weight:700; font-size:14px; color:#0f172a; border-bottom:1px solid #e2e8f0;'>Détail Chiffré par Pouvoir</div>");
        sb.append("<table style='width:100%; border-collapse:collapse; font-size:12px; text-align:left;'>");
        sb.append("<thead><tr style='background:#f8fafc; color:#475569; font-weight:600; border-bottom:1px solid #e2e8f0;'>")
          .append("<th style='padding:12px 16px;'>Pouvoir de l'État</th>")
          .append("<th style='padding:12px 16px; text-align:right;'>Enveloppe Globale (HTG)</th>")
          .append("<th style='padding:12px 16px; text-align:center;'>Proportion (%)</th>")
          .append("<th style='padding:12px 16px; text-align:center;'>Répartition</th>")
          .append("</tr></thead><tbody>");

        boolean alternate = false;
        for (Map.Entry<String, Double> e : sortedByPouvoir.entrySet()) {
            double pct = totalGlobal > 0 ? (e.getValue() / totalGlobal) * 100 : 0;
            String barre = genererBarre(pct);
            String rowBg = alternate ? "#fafafa" : "#ffffff";

            sb.append("<tr style='background:").append(rowBg).append("; border-bottom:1px solid #f1f5f9;'>")
              .append("<td style='padding:12px 16px; font-weight:500; color:#1e293b;'>")
              .append(escapeHtml(e.getKey()))
              .append("</td>")
              .append("<td style='padding:12px 16px; text-align:right; font-weight:700; color:#0f172a;'>")
              .append(DF.format(e.getValue()))
              .append("</td>")
              .append("<td style='padding:12px 16px; text-align:center;'>")
              .append("<span style='background:#f1f5f9; padding:4px 8px; border-radius:6px; font-weight:600; font-size:12px;'>")
              .append(String.format(Locale.US, "%.1f%%", pct))
              .append("</span></td>")
              .append("<td style='padding:12px 16px; text-align:center;'>").append(barre).append("</td>")
              .append("</tr>");

            alternate = !alternate;
        }

        sb.append("<tr style='background:#f1f5f9; font-weight:bold; border-top:2px solid #e2e8f0;'>")
          .append("<td style='padding:14px 16px; color:#0f172a;'>TOTAL GÉNÉRAL</td>")
          .append("<td style='padding:14px 16px; text-align:right; color:#0f172a;'>")
          .append(DF.format(totalGlobal))
          .append("</td>")
          .append("<td style='padding:14px 16px; text-align:center; color:#0f172a;'>100.0%</td>")
          .append("<td style='padding:14px 16px;'></td>")
          .append("</tr></tbody></table></div>");

        // -------- Graphique --------
        sb.append(genererPieChart(sortedByPouvoir, totalGlobal));

        sb.append("</div>");
        return sb.toString();
    }

    // ============================================================
    //  Barre de progression
    // ============================================================
    private static String genererBarre(double pourcentage) {
        // Minimum visuel : 4px
        int largeur = (int) Math.max(4, Math.min(pourcentage * 2, 200));
        String couleur = "#3A6073";
        if (pourcentage > 50) couleur = "#D32F2F";
        else if (pourcentage > 25) couleur = "#F57C00";

        return "<div style='background:#E8ECEF; width:200px; height:14px; border-radius:7px; overflow:hidden; display:inline-block; vertical-align:middle;'>"
             + "<div style='background:linear-gradient(90deg, " + couleur + ", #4A7C96); width:" + largeur + "px; height:14px; border-radius:7px;'></div>"
             + "</div>";
    }

    // ============================================================
    //  Graphique semi-circulaire
    // ============================================================
    private static String genererPieChart(Map<String, Double> data, double totalGlobal) {

        if (data == null || data.isEmpty()) {
            return "<p style='text-align:center; color:#64748b; padding:20px;'>"
                 + "Aucune donnée disponible pour le graphique.</p>";
        }

        // Limiter à 10 parts
        Map<String, Double> limitedData = data.entrySet().stream()
                .limit(10)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        List<String> labels = new ArrayList<>(limitedData.keySet());
        List<Double> valeurs = new ArrayList<>(limitedData.values());

        List<String> colors = new ArrayList<>();
        for (int i = 0; i < limitedData.size(); i++) {
            colors.add(PALETTE[i % PALETTE.length]);
        }

        String canvasId = "chartPouvoirPie_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:24px; box-shadow:0 4px 6px -1px rgba(0,0,0,0.02);'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:15px; margin-bottom:18px; display:flex; align-items:center; gap:8px;'>");
        sb.append("📊 Part relative des Pouvoirs de l'État</div>");
        sb.append("<div style='position:relative; width:100%; max-width:550px; margin:0 auto; height:320px;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function initPouvoirPieChart() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el) { setTimeout(initPouvoirPieChart, 300); return; }");
        sb.append("    if (typeof Chart === 'undefined') { setTimeout(initPouvoirPieChart, 300); return; }");
        sb.append("    var ctx = el.getContext('2d');");
        sb.append("    var dataValues = ").append(toJsArrayDoubles(valeurs)).append(";");
        sb.append("    var totalGlobal = ").append(totalGlobal).append(";");
        sb.append("    new Chart(ctx, {");
        sb.append("      type: 'doughnut',");
        sb.append("      data: {");
        sb.append("        labels: ").append(toJsArray(labels)).append(",");
        sb.append("        datasets: [{");
        sb.append("          data: dataValues,");
        sb.append("          backgroundColor: ").append(toJsArray(colors)).append(",");
        sb.append("          borderWidth: 2,");
        sb.append("          borderColor: '#FFFFFF'");
        sb.append("        }]");
        sb.append("      },");
        sb.append("      options: {");
        sb.append("        responsive: true,");
        sb.append("        maintainAspectRatio: false,");
        sb.append("        circumference: 180,");
        sb.append("        rotation: -90,");
        sb.append("        plugins: {");
        sb.append("          legend: {");
        sb.append("            position: 'bottom',");
        sb.append("            labels: { font: { size: 11, weight: '500' }, boxWidth: 14, padding: 15 }");
        sb.append("          },");
        sb.append("          datalabels: {");
        sb.append("            color: '#FFFFFF',");
        sb.append("            font: { weight: 'bold', size: 11 },");
        sb.append("            formatter: function(value) {");
        sb.append("              var sum = dataValues.reduce(function(a, b) { return a + b; }, 0);");
        sb.append("              return sum > 0 ? ((value * 100) / sum).toFixed(1) + '%' : '';");
        sb.append("            }");
        sb.append("          },");
        sb.append("          tooltip: {");
        sb.append("            backgroundColor: 'rgba(15, 23, 42, 0.9)',");
        sb.append("            padding: 12,");
        sb.append("            cornerRadius: 8,");
        sb.append("            callbacks: {");
        sb.append("              label: function(context) {");
        sb.append("                var value = context.parsed;");
        sb.append("                var pct = totalGlobal > 0 ? ((value / totalGlobal) * 100).toFixed(1) : 0;");
        sb.append("                return ' ' + context.label + ': HTG ' + value.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + ' (' + pct + '%)';");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        },");
        sb.append("        cutout: '45%'");
        sb.append("      }");
        sb.append("    });");
        sb.append("  }");
        sb.append("  if (document.readyState === 'complete' || document.readyState === 'interactive') {");
        sb.append("    setTimeout(initPouvoirPieChart, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(initPouvoirPieChart, 300); });");
        sb.append("  }");
        sb.append("})();");
        sb.append("</script>");
        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    //  Utilitaires JS
    // ============================================================
    private static String toJsArray(List<String> values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            sb.append("'").append(escapeJs(values.get(i))).append("'");
            if (i < values.size() - 1) sb.append(",");
        }
        return sb.append("]").toString();
    }

    private static String toJsArrayDoubles(List<Double> values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) {
            Double v = values.get(i);
            sb.append(v == null ? "0" : v.toString());
            if (i < values.size() - 1) sb.append(",");
        }
        return sb.append("]").toString();
    }

    private static String escapeJs(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\'' -> sb.append("\\'");
                case '"'  -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\u2028' -> sb.append("\\u2028");
                case '\u2029' -> sb.append("\\u2029");
                case '<' -> sb.append("\\u003C");
                case '>' -> sb.append("\\u003E");
                case '&' -> sb.append("\\u0026");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}