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

public class ModuleRapportNomenclature {

    private static final Logger LOGGER = Logger.getLogger(ModuleRapportNomenclature.class.getName());

    private static final DecimalFormat DF = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    private static final String[] PALETTE = {
        "#3498DB", "#1D3557", "#E63946", "#FFB703", "#2A9D8F",
        "#264653", "#F4A261", "#9B59B6", "#16A085", "#D35400",
        "#2980B9", "#8E44AD", "#C0392B", "#27AE60", "#F39C12"
    };

    /** Nombre maximum d'axes affichés (les plus importants). */
    private static final int MAX_AXES_AFFICHES = 20;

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

        // -------- Agrégation par axe budgétaire (chap.+prog.) --------
        Map<String, Double> byNomenclature = new LinkedHashMap<>();
        double totalGlobal = 0;

        for (Investissement inv : filtered) {
            if (inv == null) continue;

            String pid = inv.getProjetId();
            if (pid == null || pid.isBlank()) continue;
            pid = pid.trim();

            String chapitre = Constantes.getChapitreCode(pid);
            String programme = Constantes.getProgrammeCode(pid);

            String clefNom = "Chap. " + ((chapitre == null || chapitre.isBlank()) ? "N/A" : chapitre.trim())
                           + " | Prog. " + ((programme == null || programme.isBlank()) ? "N/A" : programme.trim());

            double montant = inv.getTtAllocations();
            if (montant < 0) {
                LOGGER.warning(() -> "Montant négatif pour axe " + clefNom + " : " + montant);
            }

            byNomenclature.merge(clefNom, montant, Double::sum);
            totalGlobal += montant;
        }

        if (byNomenclature.isEmpty()) {
            return "<div style='padding:20px; text-align:center; color:#718096; "
                 + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                 + "Aucun axe budgétaire exploitable dans les données fournies."
                 + "</div>";
        }

        final double totalGlobalFinal = totalGlobal;
        final int nbAxesTotal = byNomenclature.size();

        // -------- Tri DÉCROISSANT + limite APRÈS tri --------
        // On garde les N plus gros axes, pas les N plus petits.
        final Map<String, Double> sortedByNomenclature = byNomenclature.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(MAX_AXES_AFFICHES)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        // Total partiel des axes affichés
        final double totalAffiche = sortedByNomenclature.values().stream()
                .mapToDouble(Double::doubleValue)
                .sum();

        // -------- Construction HTML --------
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='font-family: \"Inter\", system-ui, -apple-system, sans-serif; color: #1e293b; background: #f8fafc; padding: 24px; border-radius: 16px;'>");

        // -------- En-tête de section (optionnel) --------
        if (afficherTitre) {
            sb.append("<div style='display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");
            sb.append("<div style='font-size: 18px; font-weight: 800; color: #0f172a; display: flex; align-items: center; gap: 10px;'>")
              .append("<span style='background: #D32F2F; width: 8px; height: 24px; border-radius: 4px; display: inline-block;'></span>")
              .append("ANALYSE STRUCTURELLE DE LA NOMENCLATURE</div>");
            sb.append("<div style='font-size: 13px; font-weight: 600; background: #e0f2fe; color: #0369a1; padding: 6px 12px; border-radius: 20px;'>Nomenclature Budgétaire</div>");
            sb.append("</div>");
        }

        // -------- Synthèse narrative --------
        String dominant = sortedByNomenclature.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("non défini");

        double montantDominant = sortedByNomenclature.getOrDefault(dominant, 0.0);
        double pctDominant = totalGlobalFinal > 0 ? (montantDominant / totalGlobalFinal) * 100 : 0;
        int nbAxesAffiches = sortedByNomenclature.size();

        sb.append("<div style='background: linear-gradient(135deg, #ffffff 0%, #f1f5f9 100%); border: 1px solid #e2e8f0; border-left: 5px solid #3A6073; padding: 18px 20px; margin-bottom: 24px; border-radius: 12px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>")
          .append("<div style='display: flex; align-items: flex-start; gap: 12px;'>")
          .append("<span style='font-size: 22px;'>📊</span>")
          .append("<div style='font-size: 13.5px; line-height: 1.6; color: #334155;'>")
          .append("L'analyse structurelle de la nomenclature budgétaire identifie <b>")
          .append(nbAxesTotal).append(" axe(s) budgétaire(s)</b> distinct(s). ")
          .append("L'axe dominant est <b>").append(escapeHtml(dominant))
          .append("</b>, qui concentre à lui seul <b>")
          .append(String.format(Locale.US, "%.1f", pctDominant))
          .append("%</b> de l'enveloppe globale (soit <b>")
          .append(DF.format(montantDominant))
          .append(" HTG</b>). ");

        if (nbAxesTotal > MAX_AXES_AFFICHES) {
            sb.append("Les <b>").append(nbAxesAffiches)
              .append("</b> axes les plus importants sont détaillés ci-dessous, ")
              .append("représentant <b>")
              .append(String.format(Locale.US, "%.1f", totalGlobalFinal > 0 ? (totalAffiche / totalGlobalFinal) * 100 : 0))
              .append("%</b> du total général.");
        } else {
            sb.append("L'ensemble des axes budgétaires est détaillé ci-dessous.");
        }
        sb.append("</div></div></div>");

        // -------- Graphique --------
        sb.append(genererBarChart(sortedByNomenclature, totalGlobalFinal));

        // -------- Tableau --------
        sb.append("<div style='background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02); margin-top: 24px;'>");
        sb.append("<div style='padding: 16px 20px; font-weight: 700; font-size: 14px; color: #0f172a; border-bottom: 1px solid #e2e8f0;'>Détail Chiffré par Axe Budgétaire</div>");
        sb.append("<table style='width:100%; border-collapse:collapse; font-size:12px; text-align: left;'>");
        sb.append("<thead><tr style='background: #f8fafc; color: #475569; font-weight: 600; border-bottom: 1px solid #e2e8f0;'>")
          .append("<th style='padding: 12px 16px;'>Axe Budgétaire</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Enveloppe (HTG)</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Part (%)</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Indicateur visuel</th>")
          .append("</tr></thead><tbody>");

        boolean alternate = false;
        for (Map.Entry<String, Double> e : sortedByNomenclature.entrySet()) {
            double pct = totalGlobalFinal > 0 ? (e.getValue() / totalGlobalFinal) * 100 : 0;
            String barre = genererBarre(pct);
            String rowBg = alternate ? "#fafafa" : "#ffffff";

            sb.append("<tr style='background: ").append(rowBg).append("; border-bottom: 1px solid #f1f5f9;'>")
              .append("<td style='padding: 12px 16px; font-weight: 500; color: #1e293b;'>")
              .append(escapeHtml(e.getKey()))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: right; font-weight: 700; color: #0f172a;'>")
              .append(DF.format(e.getValue()))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: center;'>")
              .append("<span style='background: #f1f5f9; padding: 4px 8px; border-radius: 6px; font-weight: 600; font-size: 12px;'>")
              .append(String.format(Locale.US, "%.1f%%", pct))
              .append("</span></td>")
              .append("<td style='padding: 12px 16px; text-align: center;'>").append(barre).append("</td>")
              .append("</tr>");

            alternate = !alternate;
        }

        // -------- Ligne TOTAL (affichés + général) --------
        sb.append("<tr style='background: #f1f5f9; font-weight: bold; border-top: 2px solid #e2e8f0;'>")
          .append("<td style='padding: 14px 16px; color: #0f172a;'>TOTAL DES AXES AFFICHÉS</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #0f172a;'>")
          .append(DF.format(totalAffiche))
          .append("</td>")
          .append("<td style='padding: 14px 16px; text-align: center; color: #0f172a;'>")
          .append(String.format(Locale.US, "%.1f%%", totalGlobalFinal > 0 ? (totalAffiche / totalGlobalFinal) * 100 : 0))
          .append("</td>")
          .append("<td style='padding: 14px 16px;'></td>")
          .append("</tr>");

        if (nbAxesTotal > MAX_AXES_AFFICHES) {
            sb.append("<tr style='background: #e2e8f0; font-weight: bold;'>")
              .append("<td style='padding: 14px 16px; color: #0f172a;'>TOTAL GÉNÉRAL (tous axes)</td>")
              .append("<td style='padding: 14px 16px; text-align: right; color: #0f172a;'>")
              .append(DF.format(totalGlobalFinal))
              .append("</td>")
              .append("<td style='padding: 14px 16px; text-align: center; color: #0f172a;'>100.0%</td>")
              .append("<td style='padding: 14px 16px;'></td>")
              .append("</tr>");
        }
        sb.append("</tbody></table></div>");

        sb.append("</div>");
        return sb.toString();
    }

    // ============================================================
    //  Barre de progression
    // ============================================================
    private static String genererBarre(double pourcentage) {
        // Échelle linéaire : 100% = 120px, minimum visuel 3px
        int largeur = (int) Math.max(3, Math.min(pourcentage * 1.2, 120));
        String couleur = "#3A6073";
        if (pourcentage > 50) couleur = "#D32F2F";
        else if (pourcentage > 25) couleur = "#F57C00";

        return "<div style='background:#e2e8f0; width:120px; height:8px; border-radius:4px; overflow:hidden; display:inline-block; vertical-align: middle;'>"
             + "<div style='background:" + couleur + "; width:" + largeur + "px; height:8px; border-radius:4px;'></div>"
             + "</div>";
    }

    // ============================================================
    //  Graphique vertical
    // ============================================================
    private static String genererBarChart(Map<String, Double> data, double totalGlobal) {

        if (data == null || data.isEmpty()) {
            return "<p style='text-align:center; color:#64748b; padding: 20px;'>"
                 + "Aucune donnée disponible pour le graphique.</p>";
        }

        List<String> labels = new ArrayList<>(data.keySet());
        List<Double> valeurs = new ArrayList<>(data.values());

        List<String> colors = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            colors.add(PALETTE[i % PALETTE.length]);
        }

        String canvasId = "chartNomenclature_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:24px; margin-bottom:24px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:15px; margin-bottom:18px; display:flex; align-items:center; gap:8px;'>");
        sb.append("📈 Structure de la Nomenclature Budgétaire (Ordre décroissant)</div>");
        sb.append("<div style='position:relative; width:100%; max-width:100%; height:480px; margin:0 auto;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function initNomenclatureChart() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el) { setTimeout(initNomenclatureChart, 300); return; }");
        sb.append("    if (typeof Chart === 'undefined') { setTimeout(initNomenclatureChart, 300); return; }");
        sb.append("    var ctx = el.getContext('2d');");
        sb.append("    var totalGlobal = ").append(totalGlobal).append(";");
        sb.append("    new Chart(ctx, {");
        sb.append("      type: 'bar',");
        sb.append("      data: {");
        sb.append("        labels: ").append(toJsArray(labels)).append(",");
        sb.append("        datasets: [{");
        sb.append("          label: 'Enveloppe',");
        sb.append("          data: ").append(toJsArrayDoubles(valeurs)).append(",");
        sb.append("          backgroundColor: ").append(toJsArrayAlpha(colors)).append(",");
        sb.append("          borderColor: ").append(toJsArray(colors)).append(",");
        sb.append("          borderWidth: 1.5,");
        sb.append("          borderRadius: 6,");
        sb.append("          maxBarThickness: 32,");
        sb.append("          hoverBackgroundColor: ").append(toJsArray(colors));
        sb.append("        }]");
        sb.append("      },");
        sb.append("      options: {");
        sb.append("        responsive: true,");
        sb.append("        maintainAspectRatio: false,");
        sb.append("        plugins: {");
        sb.append("          legend: { display: false },");
        sb.append("          tooltip: {");
        sb.append("            backgroundColor: 'rgba(15, 23, 42, 0.9)',");
        sb.append("            titleFont: { family: 'Inter', size: 13, weight: 'bold' },");
        sb.append("            bodyFont: { family: 'Inter', size: 12 },");
        sb.append("            padding: 12,");
        sb.append("            cornerRadius: 8,");
        sb.append("            callbacks: {");
        sb.append("              label: function(context) {");
        sb.append("                var value = context.parsed.y;");
        sb.append("                var pct = totalGlobal > 0 ? ((value / totalGlobal) * 100).toFixed(1) : 0;");
        sb.append("                return ' Montant : HTG ' + value.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + ' (' + pct + '%)';");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        },");
        sb.append("        scales: {");
        sb.append("          x: {");
        sb.append("            grid: { display: false },");
        sb.append("            ticks: {");
        sb.append("              font: { family: 'Inter', size: 10 },");
        sb.append("              color: '#64748b',");
        sb.append("              maxRotation: 45,");
        sb.append("              minRotation: 30");
        sb.append("            }");
        sb.append("          },");
        sb.append("          y: {");
        sb.append("            beginAtZero: true,");
        sb.append("            grid: { color: '#f1f5f9' },");
        sb.append("            ticks: {");
        sb.append("              font: { family: 'Inter', size: 11 },");
        sb.append("              color: '#64748b',");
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
        sb.append("    setTimeout(initNomenclatureChart, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(initNomenclatureChart, 300); });");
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

    private static String toJsArrayAlpha(List<String> colors) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < colors.size(); i++) {
            sb.append("'").append(colors.get(i)).append("ee'");
            if (i < colors.size() - 1) sb.append(",");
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