import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class ModuleRapportMinistere {

    private static final DecimalFormat DF = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    private static final String[] PALETTE = {
        "#3498DB", "#1D3557", "#E63946", "#FFB703", "#2A9D8F",
        "#264653", "#F4A261", "#9B59B6", "#16A085", "#D35400",
        "#2980B9", "#8E44AD", "#C0392B", "#27AE60", "#F39C12"
    };

    // ============================================================
    //  Point d'entrée
    // ============================================================
    public static String buildTable(List<Investissement> data) {
        return buildTable(data, true);
    }

    public static String buildTable(List<Investissement> data, boolean afficherTitre) {

        // -------- Cas vide --------
        if (data == null || data.isEmpty()) {
            return "<div style='padding:20px; text-align:center; color:#718096; "
                 + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                 + "Aucune donnée disponible pour les critères sélectionnés."
                 + "</div>";
        }

        // -------- Agrégation par ministère --------
        Map<String, List<Investissement>> grouped = data.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(
                        ModuleRapportMinistere::libelleMinistere,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        if (grouped.isEmpty()) {
            return "<div style='padding:20px; text-align:center; color:#718096; "
                 + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                 + "Aucun ministère exploitable dans les données fournies."
                 + "</div>";
        }

        // -------- Total global (via ttAllocations) --------
        double totalGlobal = data.stream()
                .filter(Objects::nonNull)
                .mapToDouble(Investissement::getTtAllocations)
                .sum();

        // -------- Tri décroissant par montant --------
        List<Map.Entry<String, List<Investissement>>> sortedEntries = grouped.entrySet().stream()
                .sorted(Comparator.comparingDouble(
                        (Map.Entry<String, List<Investissement>> e) ->
                                e.getValue().stream()
                                        .mapToDouble(Investissement::getTtAllocations)
                                        .sum()
                ).reversed())
                .collect(Collectors.toList());

        // -------- Construction du HTML --------
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='margin-top:30px; font-family: \"Inter\", system-ui, -apple-system, sans-serif; color: #1e293b; background: #f8fafc; padding: 24px; border-radius: 16px;'>");

        // -------- En-tête --------
        if (afficherTitre) {
            sb.append("<div style='display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");
            sb.append("<div style='font-size: 18px; font-weight: 800; color: #0f172a; display: flex; align-items: center; gap: 10px;'>")
              .append("<span style='background: #D32F2F; width: 8px; height: 24px; border-radius: 4px; display: inline-block;'></span>")
              .append("SYNTHÈSE PAR MINISTÈRE / ENTITÉ</div>");
            sb.append("<div style='font-size: 13px; font-weight: 600; background: #e0f2fe; color: #0369a1; padding: 6px 12px; border-radius: 20px;'>Ministère</div>");
            sb.append("</div>");
        }

        // -------- Synthèse narrative --------
        Map.Entry<String, List<Investissement>> dominant = sortedEntries.get(0);
        double montantDominant = dominant.getValue().stream()
                .mapToDouble(Investissement::getTtAllocations).sum();
        double pctDominant = totalGlobal > 0 ? (montantDominant / totalGlobal) * 100 : 0;
        int nbMinisteres = sortedEntries.size();

        sb.append("<div style='background: linear-gradient(135deg, #ffffff 0%, #f1f5f9 100%); border: 1px solid #e2e8f0; border-left: 5px solid #3A6073; padding: 18px 20px; margin-bottom: 24px; border-radius: 12px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>")
          .append("<div style='display: flex; align-items: flex-start; gap: 12px;'>")
          .append("<span style='font-size: 22px;'>🏛️</span>")
          .append("<div style='font-size: 13.5px; line-height: 1.6; color: #334155;'>")
          .append("Le portefeuille consolidé couvre <b>").append(nbMinisteres)
          .append(" ministère(s) / entité(s)</b> pour un volume global de <b>")
          .append(DF.format(totalGlobal)).append(" HTG</b>. ")
          .append("Le ministère le plus doté est <b>").append(escapeHtml(dominant.getKey()))
          .append("</b>, avec <b>").append(String.format(Locale.US, "%.1f", pctDominant))
          .append("%</b> du total (soit <b>").append(DF.format(montantDominant))
          .append(" HTG</b>).");

        if (pctDominant > 50) {
            sb.append(" Cette forte concentration invite à examiner la soutenabilité budgétaire sur cet acteur clé. ");
        } else {
            sb.append(" La répartition apparaît globalement diversifiée entre les différents ministères. ");
        }
        sb.append("</div></div></div>");

        // -------- Graphique --------
        sb.append(genererBarChart(sortedEntries, totalGlobal));

        // -------- Tableau --------
        sb.append("<div style='background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02); margin-top: 24px;'>");
        sb.append("<div style='padding: 16px 20px; font-weight: 700; font-size: 14px; color: #0f172a; border-bottom: 1px solid #e2e8f0;'>Détail Chiffré par Ministère / Entité</div>");
        sb.append("<table style='width:100%; border-collapse:collapse; font-size:12px; text-align: left;'>");
        sb.append("<thead><tr style='background: #f8fafc; color: #475569; font-weight: 600; border-bottom: 1px solid #e2e8f0;'>")
          .append("<th style='padding: 12px 16px;'>Ministère / Entité</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Nombre de Projets</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Montant Total (HTG)</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Proportion (%)</th>")
          .append("</tr></thead><tbody>");

        boolean alternate = false;
        for (Map.Entry<String, List<Investissement>> e : sortedEntries) {
            String ministere = e.getKey();
            List<Investissement> list = e.getValue();

            // Nombre de projets DISTINCTS
            Set<String> projetsDistincts = list.stream()
                    .map(Investissement::getProjetId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            int nbProjets = projetsDistincts.isEmpty() ? list.size() : projetsDistincts.size();

            double totalMontant = list.stream()
                    .mapToDouble(Investissement::getTtAllocations)
                    .sum();
            double pct = totalGlobal > 0 ? (totalMontant / totalGlobal) * 100 : 0;

            String rowBg = alternate ? "#fafafa" : "#ffffff";

            sb.append("<tr style='background: ").append(rowBg).append("; border-bottom: 1px solid #f1f5f9;'>")
              .append("<td style='padding: 12px 16px; font-weight: 500; color: #1e293b;'>")
              .append(escapeHtml(ministere))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: center;'>")
              .append(nbProjets)
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: right; font-weight: 700; color: #0f172a;'>")
              .append(DF.format(totalMontant))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: center;'>")
              .append("<span style='background: #f1f5f9; padding: 4px 8px; border-radius: 6px; font-weight: 600; font-size: 12px;'>")
              .append(String.format(Locale.US, "%.1f%%", pct))
              .append("</span></td>")
              .append("</tr>");

            alternate = !alternate;
        }

        sb.append("<tr style='background: #f1f5f9; font-weight: bold; border-top: 2px solid #e2e8f0;'>")
          .append("<td style='padding: 14px 16px; color: #0f172a;'>TOTAL GÉNÉRAL</td>")
          .append("<td style='padding: 14px 16px; text-align: center; color: #0f172a;'>")
          .append(nbMinisteres)
          .append("</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #0f172a;'>")
          .append(DF.format(totalGlobal))
          .append("</td>")
          .append("<td style='padding: 14px 16px; text-align: center; color: #0f172a;'>100.0%</td>")
          .append("</tr></tbody></table></div>");

        sb.append("</div>");
        return sb.toString();
    }

    // ============================================================
    //  Helpers
    // ============================================================
    private static String libelleMinistere(Investissement inv) {
        int entite = inv.getEntite();
        String code = String.format("%04d", entite);
        String sigle = Constantes.getSigleFromCode(code);
        if (sigle == null || sigle.isBlank()) {
            return "Code: " + code;
        }
        return sigle.trim();
    }

    // ============================================================
    //  Graphique
    // ============================================================
    private static String genererBarChart(
            List<Map.Entry<String, List<Investissement>>> sortedEntries,
            double totalGlobal) {

        if (sortedEntries == null || sortedEntries.isEmpty()) {
            return "<p style='text-align:center; color:#64748b; padding: 20px;'>"
                 + "Aucune donnée disponible pour le graphique.</p>";
        }

        List<Map.Entry<String, List<Investissement>>> limited = sortedEntries.stream()
                .limit(15)
                .collect(Collectors.toList());

        List<String> labels = new ArrayList<>();
        List<Double> valeurs = new ArrayList<>();

        for (Map.Entry<String, List<Investissement>> e : limited) {
            labels.add(e.getKey());
            valeurs.add(e.getValue().stream()
                    .mapToDouble(Investissement::getTtAllocations)
                    .sum());
        }

        List<String> colors = new ArrayList<>();
        for (int i = 0; i < limited.size(); i++) {
            colors.add(PALETTE[i % PALETTE.length]);
        }

        String canvasId = "chartMinisteres_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:24px; margin-bottom:24px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:15px; margin-bottom:18px;'>");
        sb.append("📈 Répartition par Ministère (Ordre décroissant)</div>");
        sb.append("<div style='position:relative; width:100%; max-width:100%; height:480px; margin:0 auto;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function initMinistereChart() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el) { setTimeout(initMinistereChart, 300); return; }");
        sb.append("    if (typeof Chart === 'undefined') { setTimeout(initMinistereChart, 300); return; }");
        sb.append("    var ctx = el.getContext('2d');");
        sb.append("    var totalGlobal = ").append(totalGlobal).append(";");
        sb.append("    new Chart(ctx, {");
        sb.append("      type: 'bar',");
        sb.append("      data: {");
        sb.append("        labels: ").append(toJsArray(labels)).append(",");
        sb.append("        datasets: [{");
        sb.append("          label: 'Montant',");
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
        sb.append("            callbacks: {");
        sb.append("              label: function(context) {");
        sb.append("                var value = context.parsed.y;");
        sb.append("                var pct = totalGlobal > 0 ? ((value / totalGlobal) * 100).toFixed(1) : 0;");
        sb.append("                return ' HTG ' + value.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + ' (' + pct + '%)';");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        },");
        sb.append("        scales: {");
        sb.append("          x: { grid: { display: false }, ticks: { maxRotation: 45, minRotation: 30 } },");
        sb.append("          y: { beginAtZero: true, grid: { color: '#f1f5f9' }, ticks: { callback: function(v) { return v >= 1e9 ? (v/1e9).toFixed(1) + ' G' : (v >= 1e6 ? (v/1e6).toFixed(0) + ' M' : v); } } }");
        sb.append("        }");
        sb.append("      }");
        sb.append("    });");
        sb.append("  }");
        sb.append("  if (document.readyState === 'complete' || document.readyState === 'interactive') {");
        sb.append("    setTimeout(initMinistereChart, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(initMinistereChart, 300); });");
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