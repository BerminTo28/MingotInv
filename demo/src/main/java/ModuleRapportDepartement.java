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

public class ModuleRapportDepartement {

    private static final Logger LOGGER = Logger.getLogger(ModuleRapportDepartement.class.getName());

    private static final DecimalFormat DF = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    private static final String[] PALETTE = {
        "#3b82f6", "#10b981", "#f59e0b", "#ef4444", "#8b5cf6",
        "#ec4899", "#14b8a6", "#f97316", "#6366f1", "#84cc16",
        "#0ea5e9", "#a855f7", "#22c55e", "#eab308", "#06b6d4"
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

        // -------- Agrégation par département --------
        Map<String, Double> byDept = new LinkedHashMap<>();
        double totalGlobal = 0;

        for (Investissement inv : filtered) {
            if (inv == null) continue;

            String deptLibBrut = Constantes.getDepartementLibelle(inv.getDepartement());
final String deptLib;
if (deptLibBrut == null || deptLibBrut.isBlank()) {
    deptLib = "Département " + inv.getDepartement();
} else {
    deptLib = deptLibBrut.trim();
}

final double montant = inv.getTtAllocations();
if (montant < 0) {
    LOGGER.warning(() -> "Montant négatif pour département " + deptLib + " : " + montant);
}

byDept.merge(deptLib, montant, Double::sum);
totalGlobal += montant;
        }

        if (byDept.isEmpty()) {
            return "<div style='padding:20px; text-align:center; color:#718096; "
                 + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                 + "Aucun département exploitable dans les données fournies."
                 + "</div>";
        }

        final double totalGlobalFinal = totalGlobal;

        // -------- Tri décroissant --------
        final Map<String, Double> sortedByDept = byDept.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        // -------- Construction HTML --------
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='font-family: \"Inter\", system-ui, -apple-system, sans-serif; color: #1e293b; background: #f8fafc; padding: 24px; border-radius: 16px;'>");

        // -------- En-tête de section (optionnel) --------
        if (afficherTitre) {
            sb.append("<div style='display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");
            sb.append("<div style='font-size: 18px; font-weight: 800; color: #0f172a; display: flex; align-items: center; gap: 10px;'>")
              .append("<span style='background: #3b82f6; width: 8px; height: 24px; border-radius: 4px; display: inline-block;'></span>")
              .append("CONSOLIDATIONS DÉPARTEMENTALES</div>");
            sb.append("<div style='font-size: 13px; font-weight: 600; background: #e0f2fe; color: #0369a1; padding: 6px 12px; border-radius: 20px;'>Vue Territoriale</div>");
            sb.append("</div>");
        }

        // -------- Synthèse narrative --------
        String dominant = sortedByDept.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("non défini");

        double montantDominant = sortedByDept.getOrDefault(dominant, 0.0);
        double pctDominant = totalGlobalFinal > 0 ? (montantDominant / totalGlobalFinal) * 100 : 0;
        int nbDepts = sortedByDept.size();

        sb.append("<div style='background: linear-gradient(135deg, #ffffff 0%, #f1f5f9 100%); border: 1px solid #e2e8f0; border-left: 5px solid #3b82f6; padding: 18px 20px; margin-bottom: 24px; border-radius: 12px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>")
          .append("<div style='display: flex; align-items: flex-start; gap: 12px;'>")
          .append("<span style='font-size: 22px;'>📊</span>")
          .append("<div style='font-size: 13.5px; line-height: 1.6; color: #334155;'>")
          .append("L'analyse territoriale couvre <b>").append(nbDepts).append(" département(s)</b>. ")
          .append("Le département <b>").append(escapeHtml(dominant)).append("</b> concentre à lui seul <b>")
          .append(String.format(Locale.US, "%.1f", pctDominant))
          .append("%</b> des crédits globaux (soit <b>")
          .append(DF.format(montantDominant))
          .append(" HTG</b>). ");

        if (pctDominant > 50) {
            sb.append("Cette forte concentration territoriale invite à examiner l'équilibre du développement régional. ");
        } else {
            sb.append("La répartition territoriale apparaît globalement diversifiée entre les différents pôles régionaux. ");
        }
        sb.append("</div></div></div>");

        // -------- Graphique --------
        sb.append(genererBarChart(sortedByDept));

        // -------- Grille d'intensité (ex-carte géographique) --------
        sb.append(genererCarteIntensite(sortedByDept));

        // -------- Tableau --------
        sb.append("<div style='background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02); margin-top: 24px;'>");
        sb.append("<div style='padding: 16px 20px; font-weight: 700; font-size: 14px; color: #0f172a; border-bottom: 1px solid #e2e8f0;'>Détail Chiffré par Département</div>");
        sb.append("<table style='width: 100%; border-collapse: collapse; font-size: 13px; text-align: left;'>");
        sb.append("<thead><tr style='background: #f8fafc; color: #475569; font-weight: 600; border-bottom: 1px solid #e2e8f0;'>")
          .append("<th style='padding: 12px 16px;'>Département</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Enveloppe (HTG)</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Part (%)</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Indicateur visuel</th>")
          .append("</tr></thead><tbody>");

        boolean alternate = false;
        for (Map.Entry<String, Double> e : sortedByDept.entrySet()) {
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

        sb.append("<tr style='background: #f1f5f9; font-weight: bold; border-top: 2px solid #e2e8f0;'>")
          .append("<td style='padding: 14px 16px; color: #0f172a;'>TOTAL GÉNÉRAL</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #0f172a;'>")
          .append(DF.format(totalGlobalFinal))
          .append("</td>")
          .append("<td style='padding: 14px 16px; text-align: center; color: #0f172a;'>100.0%</td>")
          .append("<td style='padding: 14px 16px;'></td>")
          .append("</tr></tbody></table></div>");

        sb.append("</div>");
        return sb.toString();
    }

    // ============================================================
    //  Barre de progression
    // ============================================================
    private static String genererBarre(double pourcentage) {
        // Minimum visuel : 3px
        int largeur = (int) Math.max(3, Math.min(pourcentage * 1.5, 120));
        String couleur = "#3b82f6";
        if (pourcentage > 50) couleur = "#ef4444";
        else if (pourcentage > 25) couleur = "#f59e0b";

        return "<div style='background:#e2e8f0; width:120px; height:8px; border-radius:4px; overflow:hidden; display:inline-block; vertical-align: middle;'>"
             + "<div style='background:" + couleur + "; width:" + largeur + "px; height:8px; border-radius:4px;'></div>"
             + "</div>";
    }

    // ============================================================
    //  Graphique en barres
    // ============================================================
    private static String genererBarChart(Map<String, Double> data) {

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

        // ✅ ID unique
        String canvasId = "chartDepartement_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:24px; margin-bottom:24px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:15px; margin-bottom:18px; display:flex; align-items:center; gap:8px;'>");
        sb.append("📈 Diagramme des Enveloppes par Département</div>");
        sb.append("<div style='width:100%; max-width:100%; height:380px; margin:0 auto; position:relative;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function initDeptChart() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el) { setTimeout(initDeptChart, 300); return; }");
        sb.append("    if (typeof Chart === 'undefined') { setTimeout(initDeptChart, 300); return; }");
        sb.append("    var ctx = el.getContext('2d');");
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
        sb.append("          maxBarThickness: 45");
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
        sb.append("                return ' Enveloppe : HTG ' + context.parsed.y.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2});");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        },");
        sb.append("        scales: {");
        sb.append("          x: {");
        sb.append("            grid: { display: false },");
        sb.append("            ticks: { font: { family: 'Inter', size: 11 }, color: '#64748b' }");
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
        sb.append("    setTimeout(initDeptChart, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(initDeptChart, 300); });");
        sb.append("  }");
        sb.append("})();");
        sb.append("</script>");
        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    //  Grille d'intensité (ex-carte géographique)
    // ============================================================
    private static String genererCarteIntensite(Map<String, Double> data) {

        if (data == null || data.isEmpty()) return "";

        double maxVal = data.values().stream().max(Double::compareTo).orElse(1.0);

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:20px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:14px; margin-bottom:15px;'>");
        sb.append("🗺️ Indicateurs Synthétiques par Pôle Régional</div>");
        sb.append("<div style='display:grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap:12px;'>");

        for (Map.Entry<String, Double> e : data.entrySet()) {
            double pct = maxVal > 0 ? (e.getValue() / maxVal) * 100 : 0;
            String couleur;
            String badgeBg;
            if (pct < 33) {
                couleur = "#10b981";
                badgeBg = "#ecfdf5";
            } else if (pct < 66) {
                couleur = "#f59e0b";
                badgeBg = "#fffbeb";
            } else {
                couleur = "#ef4444";
                badgeBg = "#fef2f2";
            }

            sb.append("<div style='background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 14px; text-align: left;'>")
              .append("<div style='font-weight: 600; font-size: 13px; color: #334155; margin-bottom: 6px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;'>")
              .append(escapeHtml(e.getKey()))
              .append("</div>")
              .append("<div style='font-size: 16px; font-weight: 800; color: #0f172a; margin-bottom: 8px;'>")
              .append(DF.format(e.getValue()))
              .append("</div>")
              .append("<div style='display: flex; justify-content: space-between; align-items: center;'>")
              .append("<span style='font-size: 10px; font-weight: 700; padding: 2px 8px; border-radius: 4px; background: ")
              .append(badgeBg).append("; color: ").append(couleur).append(";'>Intensité</span>")
              .append("</div>")
              .append("<div style='margin-top:8px; background:#e2e8f0; border-radius:4px; overflow:hidden; height:6px;'>")
              .append("<div style='width:").append((int) pct).append("%; background:").append(couleur)
              .append("; height:6px; border-radius:4px;'></div></div>")
              .append("</div>");
        }

        sb.append("</div>");
        sb.append("<div style='margin-top:14px; font-size:11px; color:#64748b; text-align:right; display: flex; gap: 15px; justify-content: flex-end;'>");
        sb.append("<span>🟢 Activité modérée</span><span>🟠 Activité moyenne</span><span>🔴 Forte concentration</span>");
        sb.append("</div>");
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