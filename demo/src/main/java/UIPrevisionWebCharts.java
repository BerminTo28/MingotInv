import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

final class UIPrevisionWebCharts {

    private UIPrevisionWebCharts() {}

    static String buildLabelsJson(List<PrevisionManager.PrevisionSerie> series) {
        Set<String> years = new TreeSet<>();
        for (PrevisionManager.PrevisionSerie s : series) {
            years.addAll(s.historique.keySet());
            years.addAll(s.prevision.keySet());
        }
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (String y : years) {
            if (!first) sb.append(",");
            first = false;
            sb.append("\"").append(escapeJson(y)).append("\"");
        }
        return sb.append("]").toString();
    }

    static String buildDatasetsJson(List<PrevisionManager.PrevisionSerie> series,
                                    String label, ThemeDefined theme) {

        StringBuilder sb = new StringBuilder("[");

        Map<String, String> couleurs = Map.of(
                "Alloué",      theme.getPrimaire(),
                "Coût Projet", theme.get("success"),
                "Bailleur",    theme.getAccent()
        );
        String defaultColor = theme.get("text-secondary");

        Set<String> allYearsSet = new TreeSet<>();
        for (PrevisionManager.PrevisionSerie s : series) {
            allYearsSet.addAll(s.historique.keySet());
            allYearsSet.addAll(s.prevision.keySet());
        }
        List<String> allYears = new ArrayList<>(allYearsSet);

        boolean first = true;
        for (PrevisionManager.PrevisionSerie s : series) {
            String color = couleurs.getOrDefault(s.indicateur, defaultColor);
            String suffix = (label.startsWith("Département")
                          || label.startsWith("Entité")
                          || label.startsWith("Bailleur"))
                    ? " (" + label + ")" : "";
            String name = s.indicateur + suffix;

            // Historique
            if (!first) sb.append(",");
            first = false;
            sb.append("{");
            sb.append("\"label\":\"").append(escapeJson(name)).append("\",");
            sb.append("\"data\":[");
            for (int i = 0; i < allYears.size(); i++) {
                Double v = s.historique.get(allYears.get(i));
                sb.append(v != null ? v : "null");
                if (i < allYears.size() - 1) sb.append(",");
            }
            sb.append("],");
            sb.append("\"borderColor\":\"").append(color).append("\",");
            sb.append("\"backgroundColor\":\"").append(withAlpha(color, 0.15)).append("\",");
            sb.append("\"borderWidth\":2.5,");
            sb.append("\"pointRadius\":5,");
            sb.append("\"pointBackgroundColor\":\"").append(color).append("\",");
            sb.append("\"tension\":0.3,");
            sb.append("\"fill\":true");
            sb.append("}");

            // Prévision
            sb.append(",");
            sb.append("{");
            sb.append("\"label\":\"").append(escapeJson(name)).append(" (prévision)\",");
            sb.append("\"data\":[");
            for (int i = 0; i < allYears.size(); i++) {
                String year = allYears.get(i);
                Double v = s.prevision.get(year);
                if (v == null && year.equals(s.derniereAnneeHistorique)) {
                    v = s.historique.get(year);
                }
                sb.append(v != null ? v : "null");
                if (i < allYears.size() - 1) sb.append(",");
            }
            sb.append("],");
            sb.append("\"borderColor\":\"").append(color).append("\",");
            sb.append("\"backgroundColor\":\"transparent\",");
            sb.append("\"borderWidth\":2,");
            sb.append("\"borderDash\":[6,5],");
            sb.append("\"pointRadius\":3,");
            sb.append("\"tension\":0.3,");
            sb.append("\"fill\":false");
            sb.append("}");
        }
        return sb.append("]").toString();
    }

    static void printChartScript(PrintWriter out, String labelsJson,
                                 String datasetsJson, ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());
        String textColor  = theme.get("text-secondary");

        out.println("<script>");
        out.println("(function() {");
        out.println("  const labels   = " + labelsJson + ";");
        out.println("  const datasets = " + datasetsJson + ";");
        out.println("  const ctx = document.getElementById('chartCanvas');");
        out.println("  if (!ctx) return;");
        out.println("  new Chart(ctx.getContext('2d'), {");
        out.println("    type: 'line',");
        out.println("    data: { labels: labels, datasets: datasets },");
        out.println("    options: {");
        out.println("      responsive: true,");
        out.println("      maintainAspectRatio: false,");
        out.println("      interaction: { mode: 'index', intersect: false },");
        out.println("      plugins: {");
        out.println("        legend: {");
        out.println("          position: 'top',");
        out.println("          labels: {");
        out.println("            font: { family: 'Inter', size: 12, weight: '600' },");
        out.println("            padding: 14,");
        out.println("            usePointStyle: true,");
        out.println("            color: 'var(--color-text-primary)'");
        out.println("          }");
        out.println("        },");
        out.println("        tooltip: {");
        out.println("          backgroundColor: 'var(--color-text-primary)',");
        out.println("          padding: 12,");
        out.println("          cornerRadius: 8,");
        out.println("          titleFont: { size: 13, weight: '700' },");
        out.println("          bodyFont: { size: 12 },");
        out.println("          callbacks: {");
        out.println("            label: function(context) {");
        out.println("              if (context.parsed.y === null) return null;");
        out.println("              return context.dataset.label + ' : ' +");
        out.println("                     Number(context.parsed.y).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' HTG';");
        out.println("            }");
        out.println("          }");
        out.println("        }");
        out.println("      },");
        out.println("      scales: {");
        out.println("        x: {");
        out.println("          grid: { display: false },");
        out.println("          ticks: {");
        out.println("            font: { family: 'Inter', size: 11, weight: '600' },");
        out.println("            color: 'var(--color-text-secondary)'");
        out.println("          }");
        out.println("        },");
        out.println("        y: {");
        out.println("          beginAtZero: true,");
        out.println("          grid: { color: 'rgba(" + primaryRgb + ", 0.10)' },");
        out.println("          ticks: {");
        out.println("            font: { family: 'Inter', size: 11 },");
        out.println("            color: '" + escapeJs(textColor) + "',");
        out.println("            callback: function(v) {");
        out.println("              if (v >= 1e9) return (v/1e9).toFixed(1) + ' G';");
        out.println("              if (v >= 1e6) return (v/1e6).toFixed(1) + ' M';");
        out.println("              if (v >= 1e3) return (v/1e3).toFixed(0) + ' k';");
        out.println("              return v;");
        out.println("            }");
        out.println("          }");
        out.println("        }");
        out.println("      }");
        out.println("    }");
        out.println("  });");
        out.println("})();");
        out.println("</script>");
    }

    // ============================================================
    //  Utilitaires
    // ============================================================
    static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    static String escapeJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'");
    }

    static String withAlpha(String hex, double alpha) {
        if (hex == null || !hex.startsWith("#") || hex.length() != 7) return "transparent";
        try {
            int r = Integer.parseInt(hex.substring(1, 3), 16);
            int g = Integer.parseInt(hex.substring(3, 5), 16);
            int b = Integer.parseInt(hex.substring(5, 7), 16);
            return "rgba(" + r + "," + g + "," + b + "," + alpha + ")";
        } catch (NumberFormatException e) {
            return "transparent";
        }
    }
}