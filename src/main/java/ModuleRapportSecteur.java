
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class ModuleRapportSecteur {

    private static final String[] PALETTE = {
        "#1D3557", "#457B9D", "#1D839C", "#E63946", "#F4A261",
        "#2A9D8F", "#E76F51", "#264653", "#9B59B6", "#16A085",
        "#D35400", "#2980B9", "#8E44AD", "#C0392B", "#27AE60"
    };

    // ============================================================
    // AGRÉGAT PAR SECTEUR
    // ============================================================

    private static final class SecteurAgregat {

        double allocation = 0.0;

        void ajouter(double montant) {
            this.allocation += montant;
        }
    }

    // ============================================================
    // POINT D'ENTRÉE
    // ============================================================

    public static String buildTable(List<Investissement> filtered) {
        return buildTable(filtered, true, null);
    }

    public static String buildTable(
            List<Investissement> filtered,
            boolean afficherTitre) {

        return buildTable(filtered, afficherTitre, null);
    }

    /**
     * @param filtered       Liste des investissements filtrés.
     * @param afficherTitre  Indique si le titre doit être affiché.
     * @param exerciceLibelle Exemple : 2025-2026.
     */
    public static String buildTable(
            List<Investissement> filtered,
            boolean afficherTitre,
            String exerciceLibelle) {

        // --------------------------------------------------------
        // Vérification des données
        // --------------------------------------------------------

        if (filtered == null || filtered.isEmpty()) {
            return messageVide(
                    "Aucune donnée disponible pour les critères sélectionnés."
            );
        }

        // --------------------------------------------------------
        // Agrégation des allocations par secteur
        // --------------------------------------------------------

        Map<String, SecteurAgregat> bySecteur = new LinkedHashMap<>();

        double totalAllocationGlobal = 0.0;

        for (Investissement inv : filtered) {

            if (inv == null) {
                continue;
            }

            String secteur = libelleSecteur(inv);

            double allocation = inv.getTtAllocations();

            SecteurAgregat agregat = bySecteur.computeIfAbsent(
                    secteur,
                    k -> new SecteurAgregat()
            );

            agregat.ajouter(allocation);

            totalAllocationGlobal += allocation;
        }

        if (bySecteur.isEmpty()) {
            return messageVide(
                    "Aucun secteur exploitable dans les données fournies."
            );
        }

        final double totalAlloc = totalAllocationGlobal;

        // --------------------------------------------------------
        // Tri décroissant par allocation
        // --------------------------------------------------------

        Map<String, SecteurAgregat> sortedBySecteur =
                new LinkedHashMap<>();

        bySecteur.entrySet()
                .stream()
                .sorted((e1, e2) ->
                        Double.compare(
                                e2.getValue().allocation,
                                e1.getValue().allocation
                        )
                )
                .forEach(e ->
                        sortedBySecteur.put(
                                e.getKey(),
                                e.getValue()
                        )
                );

        // --------------------------------------------------------
        // Identification du secteur dominant
        // --------------------------------------------------------

        Map.Entry<String, SecteurAgregat> dominantEntry =
                sortedBySecteur.entrySet()
                        .stream()
                        .findFirst()
                        .orElse(null);

        if (dominantEntry == null) {
            return messageVide("Aucun secteur exploitable.");
        }

        String dominant = dominantEntry.getKey();

        SecteurAgregat dom = dominantEntry.getValue();

        double pctDominant = totalAlloc > 0
                ? (dom.allocation / totalAlloc) * 100
                : 0.0;

        int nbSecteurs = sortedBySecteur.size();

        // --------------------------------------------------------
        // Construction HTML
        // --------------------------------------------------------

        StringBuilder sb = new StringBuilder(12000);

        sb.append("<div style='")
          .append("margin-top:30px;")
          .append("font-family:Inter,system-ui,-apple-system,sans-serif;")
          .append("color:#1e293b;")
          .append("background:#f8fafc;")
          .append("padding:24px;")
          .append("border-radius:16px;'>");

        // --------------------------------------------------------
        // EN-TÊTE
        // --------------------------------------------------------

        if (afficherTitre) {

            sb.append("<div style='")
              .append("display:flex;")
              .append("align-items:center;")
              .append("justify-content:space-between;")
              .append("margin-bottom:24px;")
              .append("border-bottom:2px solid #e2e8f0;")
              .append("padding-bottom:12px;'>");

            sb.append("<div style='")
              .append("font-size:18px;")
              .append("font-weight:800;")
              .append("color:#0f172a;")
              .append("display:flex;")
              .append("align-items:center;")
              .append("gap:10px;'>");

            sb.append("<span style='")
              .append("background:#D32F2F;")
              .append("width:8px;")
              .append("height:24px;")
              .append("border-radius:4px;")
              .append("display:inline-block;'></span>");

            sb.append("ANALYSE DU PIP PAR SECTEUR");

            sb.append("</div>");

            sb.append("<div style='")
              .append("font-size:13px;")
              .append("font-weight:600;")
              .append("background:#e0f2fe;")
              .append("color:#0369a1;")
              .append("padding:6px 12px;")
              .append("border-radius:20px;'>");

            sb.append("Secteur");

            sb.append("</div>");
            sb.append("</div>");
        }

        // --------------------------------------------------------
        // SYNTHÈSE NARRATIVE
        // --------------------------------------------------------

        sb.append("<div style='")
          .append("background:linear-gradient(135deg,#ffffff 0%,#f1f5f9 100%);")
          .append("border:1px solid #e2e8f0;")
          .append("border-left:5px solid #3A6073;")
          .append("padding:18px 20px;")
          .append("margin-bottom:24px;")
          .append("border-radius:12px;")
          .append("box-shadow:0 4px 6px -1px rgba(0,0,0,0.02);'>");

        sb.append("<div style='display:flex;align-items:flex-start;gap:12px;'>");

        sb.append("<span style='font-size:22px;'>📊</span>");

        sb.append("<div style='font-size:13.5px;line-height:1.6;color:#334155;'>");

        sb.append("L'analyse sectorielle couvre <b>")
          .append(nbSecteurs)
          .append(" secteur(s)</b>. ");

        sb.append("Le secteur <b>")
          .append(escapeHtml(dominant))
          .append("</b> concentre à lui seul <b>")
          .append(formatPercent(pctDominant, 1))
          .append("%</b> des allocations globales, soit <b>")
          .append(formatMoney(dom.allocation))
          .append(" HTG</b>. ");

        if (pctDominant > 50) {

            sb.append("Cette concentration sectorielle marquée traduit ")
              .append("une priorisation importante de ce domaine ")
              .append("dans les allocations du PIP.");

        } else {

            sb.append("La répartition sectorielle ne présente pas ")
              .append("de concentration majoritaire sur un seul secteur.");
        }

        sb.append("</div>");
        sb.append("</div>");
        sb.append("</div>");

        // --------------------------------------------------------
        // TABLEAU SECTORIEL
        // --------------------------------------------------------

        sb.append("<div style='")
          .append("background:#ffffff;")
          .append("border:1px solid #e2e8f0;")
          .append("border-radius:12px;")
          .append("overflow:hidden;")
          .append("box-shadow:0 4px 6px -1px rgba(0,0,0,0.02);")
          .append("margin-bottom:24px;'>");

        sb.append("<div style='")
          .append("padding:16px 20px;")
          .append("font-weight:700;")
          .append("font-size:14px;")
          .append("color:#0f172a;")
          .append("border-bottom:1px solid #e2e8f0;'>");

        sb.append("Détail chiffré par secteur");

        sb.append("</div>");

        sb.append("<div style='overflow-x:auto;'>");

        sb.append("<table style='")
          .append("width:100%;")
          .append("border-collapse:collapse;")
          .append("font-size:12px;")
          .append("text-align:left;'>");

        // En-tête du tableau

        sb.append("<thead><tr style='")
          .append("background:#f8fafc;")
          .append("color:#475569;")
          .append("font-weight:600;")
          .append("border-bottom:1px solid #e2e8f0;'>");

        sb.append("<th style='padding:12px 16px;'>Secteur</th>");

        sb.append("<th style='padding:12px 16px;text-align:right;'>")
          .append("Allocation (HTG)")
          .append("</th>");

        sb.append("<th style='padding:12px 16px;text-align:center;'>")
          .append("Part (%)")
          .append("</th>");

        sb.append("</tr></thead><tbody>");

        // --------------------------------------------------------
        // Lignes du tableau
        // --------------------------------------------------------

        boolean alternate = false;

        for (Map.Entry<String, SecteurAgregat> entry
                : sortedBySecteur.entrySet()) {

            SecteurAgregat agregat = entry.getValue();

            double part = totalAlloc > 0
                    ? (agregat.allocation / totalAlloc) * 100
                    : 0.0;

            String rowBg = alternate
                    ? "#fafafa"
                    : "#ffffff";

            sb.append("<tr style='background:")
              .append(rowBg)
              .append(";border-bottom:1px solid #f1f5f9;'>");

            // Secteur

            sb.append("<td style='")
              .append("padding:12px 16px;")
              .append("font-weight:500;")
              .append("color:#1e293b;'>");

            sb.append(escapeHtml(entry.getKey()));

            sb.append("</td>");

            // Allocation

            sb.append("<td style='")
              .append("padding:12px 16px;")
              .append("text-align:right;")
              .append("font-weight:700;")
              .append("color:#0f172a;'>");

            sb.append(formatMoney(agregat.allocation));

            sb.append("</td>");

            // Part en pourcentage

            sb.append("<td style='padding:12px 16px;text-align:center;'>");

            sb.append("<span style='")
              .append("background:#f1f5f9;")
              .append("padding:4px 8px;")
              .append("border-radius:6px;")
              .append("font-weight:600;")
              .append("font-size:12px;'>");

            sb.append(formatPercent(part, 1))
              .append("%");

            sb.append("</span>");
            sb.append("</td>");

            sb.append("</tr>");

            alternate = !alternate;
        }

        // --------------------------------------------------------
        // TOTAL GÉNÉRAL
        // --------------------------------------------------------

        sb.append("<tr style='")
          .append("background:#f1f5f9;")
          .append("font-weight:bold;")
          .append("border-top:2px solid #e2e8f0;'>");

        sb.append("<td style='padding:14px 16px;color:#0f172a;'>")
          .append("TOTAL GÉNÉRAL")
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:right;color:#0f172a;'>")
          .append(formatMoney(totalAlloc))
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:center;color:#0f172a;'>")
          .append("100.0%")
          .append("</td>");

        sb.append("</tr>");

        sb.append("</tbody></table>");
        sb.append("</div>");
        sb.append("</div>");

        // --------------------------------------------------------
        // GRAPHIQUE CIRCULAIRE
        // --------------------------------------------------------

        sb.append(
                genererPieChartSecteur(
                        sortedBySecteur,
                        totalAlloc,
                        exerciceLibelle
                )
        );

        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    // LIBELLÉ DU SECTEUR
    // ============================================================

    private static String libelleSecteur(Investissement inv) {

        int secteur = inv.getSecteur();

        String libelle = Constantes.getSecteurLibelle(secteur);

        if (libelle == null || libelle.isBlank()) {
            return "Secteur " + secteur;
        }

        return libelle.trim();
    }

    // ============================================================
    // GRAPHIQUE CIRCULAIRE
    // ============================================================

    private static String genererPieChartSecteur(
            Map<String, SecteurAgregat> data,
            double totalGlobal,
            String exerciceLibelle) {

        if (data == null || data.isEmpty()) {

            return "<p style='text-align:center;color:#64748b;padding:20px;'>"
                    + "Aucune donnée disponible pour le graphique."
                    + "</p>";
        }

        List<String> labels = new ArrayList<>();

        List<Double> allocations = new ArrayList<>();

        List<String> colors = new ArrayList<>();

        int index = 0;

        for (Map.Entry<String, SecteurAgregat> entry
                : data.entrySet()) {

            labels.add(entry.getKey());

            // Un graphique circulaire ne doit pas représenter
            // des valeurs négatives.

            allocations.add(
                    Math.max(0.0, entry.getValue().allocation)
            );

            colors.add(PALETTE[index % PALETTE.length]);

            index++;
        }

        String canvasId = "chartSecteurPie_"
                + UUID.randomUUID().toString().replace("-", "_");

        String titreGraphique;

        if (exerciceLibelle != null && !exerciceLibelle.isBlank()) {

            titreGraphique =
                    "Répartition des allocations PIP par secteur ("
                    + escapeHtml(exerciceLibelle)
                    + ")";

        } else {

            titreGraphique =
                    "Répartition des allocations PIP par secteur";
        }

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='")
          .append("background:#ffffff;")
          .append("border:1px solid #e2e8f0;")
          .append("border-radius:12px;")
          .append("padding:24px;")
          .append("box-shadow:0 4px 6px -1px rgba(0,0,0,0.02);'>");

        sb.append("<div style='")
          .append("font-weight:700;")
          .append("color:#0f172a;")
          .append("font-size:15px;")
          .append("margin-bottom:18px;")
          .append("display:flex;")
          .append("align-items:center;")
          .append("gap:8px;'>");

        sb.append("📈 ")
          .append(titreGraphique);

        sb.append("</div>");

        sb.append("<div style='")
          .append("position:relative;")
          .append("width:100%;")
          .append("max-width:650px;")
          .append("margin:0 auto;")
          .append("height:420px;'>");

        sb.append("<canvas id='")
          .append(canvasId)
          .append("'></canvas>");

        sb.append("</div>");

        // --------------------------------------------------------
        // JavaScript Chart.js
        // --------------------------------------------------------

        sb.append("<script>");

        sb.append("(function() {");

        sb.append("function initChartSecteur() {");

        sb.append("var el = document.getElementById('")
          .append(canvasId)
          .append("');");

        sb.append("if (!el) { setTimeout(initChartSecteur, 300); return; }");

        sb.append("if (typeof Chart === 'undefined') {")
          .append("setTimeout(initChartSecteur, 300); return;")
          .append("}");

        sb.append("var ctx = el.getContext('2d');");

        sb.append("var dataValues = ")
          .append(toJsArrayDoubles(allocations))
          .append(";");

        sb.append("var totalGlobal = ")
          .append(toJsNumber(totalGlobal))
          .append(";");

        sb.append("new Chart(ctx, {");

        sb.append("type:'pie',");

        sb.append("data:{");

        sb.append("labels:")
          .append(toJsArray(labels))
          .append(",");

        sb.append("datasets:[{");

        sb.append("data:dataValues,");

        sb.append("backgroundColor:")
          .append(toJsArray(colors))
          .append(",");

        sb.append("borderWidth:1");

        sb.append("}]");

        sb.append("},");

        sb.append("options:{");

        sb.append("responsive:true,");

        sb.append("maintainAspectRatio:false,");

        sb.append("plugins:{");

        // Légende

        sb.append("legend:{");

        sb.append("position:'bottom',");

        sb.append("labels:{")
          .append("font:{size:11,weight:'bold'},")
          .append("padding:12")
          .append("}");

        sb.append("},");

        // Infobulles

        sb.append("tooltip:{");

        sb.append("backgroundColor:'rgba(15,23,42,0.9)',");

        sb.append("padding:12,");

        sb.append("cornerRadius:8,");

        sb.append("callbacks:{");

        sb.append("label:function(context){");

        sb.append("var value=context.parsed;");

        sb.append("var pct=totalGlobal>0")
          .append("?((value/totalGlobal)*100).toFixed(1)")
          .append(":0;");

        sb.append("var formatted=value.toLocaleString('en-US',{")
          .append("minimumFractionDigits:2,")
          .append("maximumFractionDigits:2")
          .append("});");

        sb.append("return ' '+context.label+' : '+formatted")
          .append("+' HTG ('+pct+'%)';");

        sb.append("}");

        sb.append("}");

        sb.append("}");

        sb.append("}");

        sb.append("}");

        sb.append("});");

        sb.append("}");

        sb.append("if(document.readyState==='complete' || ")
          .append("document.readyState==='interactive'){");

        sb.append("setTimeout(initChartSecteur,200);");

        sb.append("}else{");

        sb.append("window.addEventListener('load',function(){")
          .append("setTimeout(initChartSecteur,300);")
          .append("});");

        sb.append("}");

        sb.append("})();");

        sb.append("</script>");

        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    // UTILITAIRES DE FORMATAGE
    // ============================================================

    private static String formatMoney(double value) {

        DecimalFormatSymbols symbols =
                new DecimalFormatSymbols(Locale.US);

        DecimalFormat df =
                new DecimalFormat("#,##0.00", symbols);

        return df.format(value);
    }

    private static String formatPercent(double value, int decimals) {

        String pattern = decimals == 1
                ? "0.0"
                : "0.00";

        DecimalFormat df = new DecimalFormat(
                pattern,
                new DecimalFormatSymbols(Locale.US)
        );

        return df.format(value);
    }

    // ============================================================
    // UTILITAIRES JAVASCRIPT
    // ============================================================

    private static String toJsArray(List<String> values) {

        StringBuilder sb = new StringBuilder("[");

        for (int i = 0; i < values.size(); i++) {

            sb.append("'")
              .append(escapeJs(values.get(i)))
              .append("'");

            if (i < values.size() - 1) {
                sb.append(",");
            }
        }

        return sb.append("]").toString();
    }

    private static String toJsArrayDoubles(List<Double> values) {

        StringBuilder sb = new StringBuilder("[");

        for (int i = 0; i < values.size(); i++) {

            Double value = values.get(i);

            sb.append(value == null ? "0" : toJsNumber(value));

            if (i < values.size() - 1) {
                sb.append(",");
            }
        }

        return sb.append("]").toString();
    }

    private static String toJsNumber(double value) {

        if (!Double.isFinite(value)) {
            return "0";
        }

        return Double.toString(value);
    }

    private static String escapeJs(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder(value.length());

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            switch (c) {

                case '\\' -> sb.append("\\\\");

                case '\'' -> sb.append("\\'");

                case '"' -> sb.append("\\\"");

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

    // ============================================================
    // UTILITAIRE HTML
    // ============================================================

    private static String escapeHtml(String value) {

        if (value == null) {
            return "";
        }

        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // ============================================================
    // MESSAGE VIDE
    // ============================================================

    private static String messageVide(String message) {

        return "<div style='"
                + "padding:20px;"
                + "text-align:center;"
                + "color:#718096;"
                + "background:#f8fafc;"
                + "border:1px dashed #cbd5e0;"
                + "border-radius:8px;'>"
                + escapeHtml(message)
                + "</div>";
    }
}
