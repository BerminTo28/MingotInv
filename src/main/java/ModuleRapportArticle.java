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

public class ModuleRapportArticle {

    private static final Logger LOGGER = Logger.getLogger(ModuleRapportArticle.class.getName());

    private static final DecimalFormat DF = new DecimalFormat("#,##0.00",
            new DecimalFormatSymbols(Locale.US));

    private static final String[] PALETTE = {
        "#3498DB", "#1D3557", "#E63946", "#FFB703", "#2A9D8F",
        "#264653", "#F4A261", "#9B59B6", "#16A085", "#D35400",
        "#2980B9", "#8E44AD", "#C0392B", "#27AE60", "#F39C12"
    };

    // ============================================================
    //  ENTRÉE 1 — Investissements (table `investissements`)
    // ============================================================
    public static String buildTableFromAlineas(List<Investissement> alineas) {
        return buildTableFromAlineas(alineas, true);
    }

    public static String buildTableFromAlineas(List<Investissement> alineas, boolean afficherTitre) {
        if (alineas == null || alineas.isEmpty()) {
            return messageVide("Aucune donnée détaillée à afficher par article économique.");
        }

        Map<Integer, Double> parArticle = new LinkedHashMap<>();
        double totalGlobal = 0.0;

        for (Investissement inv : alineas) {
            if (inv == null) continue;

            int alineaId = inv.getAlineaId();
            if (alineaId <= 0) {
                LOGGER.fine(() -> "Alinéa ignoré (id=" + alineaId + ")");
                continue;
            }

            int articleCode = extraireArticle(alineaId);
            double montant = (double) inv.getTtAllocations();
            if (montant < 0) {
                LOGGER.warning(() -> "Montant négatif pour alinéa " + alineaId + " : " + montant);
            }

            parArticle.merge(articleCode, montant, Double::sum);
            totalGlobal += montant;
        }

        return buildHtml(parArticle, totalGlobal, afficherTitre);
    }

    // ============================================================
    //  ENTRÉE 2 — Réaménagements (tables `reamenagements` + `reamenagement_lignes`)
    // ============================================================
    /**
     * Construit le rapport par article économique à partir des réaménagements.
     *
     * Un réaménagement possède :
     *   - un alineaSource (débité)
     *   - une liste d'alinéas destination (crédités)
     *   - un montantTotalTransfert
     *
     * On agrège :
     *   - les MONTANTS SOURCE (débités)  → par article économique
     *   - les MONTANTS DESTINATION (crédités) → par article économique
     *
     * @param reamenagements liste des réaménagements
     * @param afficherTitre  true pour afficher l'en-tête
     */
    public static String buildTableFromReamenagements(List<Reamenagement> reamenagements,
                                                      boolean afficherTitre) {
        if (reamenagements == null || reamenagements.isEmpty()) {
            return messageVide("Aucun réaménagement à afficher par article économique.");
        }

        // --- Agrégation source et destination par article ---
        Map<Integer, Double> sourceParArticle      = new LinkedHashMap<>();
        Map<Integer, Double> destinationParArticle = new LinkedHashMap<>();
        double totalSource = 0.0;
        double totalDestination = 0.0;

        for (Reamenagement r : reamenagements) {
            if (r == null) continue;

            // ----- SOURCE : on prend le montant total du réaménagement -----
            // Note : la table `reamenagements` stocke un seul alineaSource
            //        et un montantTotalTransfert (le reste est dans les lignes).
            Integer alineaSource = r.getAlineaSource();
            if (alineaSource != null && alineaSource > 0) {
                int codeSrc = extraireArticle(alineaSource);
                double montantSrc = (double) r.getMontantTotalTransfert();
                if (montantSrc > 0) {
                    sourceParArticle.merge(codeSrc, montantSrc, Double::sum);
                    totalSource += montantSrc;
                }
            }

            // ----- DESTINATION : on parcourt les lignes -----
            List<ReamenagementLigne> lignes = r.getLignes();
            if (lignes != null) {
                for (ReamenagementLigne ligne : lignes) {
                    if (ligne == null) continue;
                    if (!"DEST".equalsIgnoreCase(ligne.getSens())) continue;

                    int alineaDest = ligne.getAlineaId();
                    if (alineaDest <= 0) continue;

                    int codeDest = extraireArticle(alineaDest);
                    double montantDest = (double) ligne.getMontant();
                    if (montantDest > 0) {
                        destinationParArticle.merge(codeDest, montantDest, Double::sum);
                        totalDestination += montantDest;
                    }
                }
            }
        }

        // --- On affiche le total des DESTINATIONS (le plus parlant) ---
        // Le total source = total destination (règle métier R1)
        return buildHtmlDouble(sourceParArticle, destinationParArticle,
                               totalSource, totalDestination, afficherTitre);
    }

    /** Variante sans titre. */
    public static String buildTableFromReamenagements(List<Reamenagement> reamenagements) {
        return buildTableFromReamenagements(reamenagements, true);
    }

    // ============================================================
    //  EXTRACTION DU CODE ARTICLE
    // ============================================================
    /**
     * Règle : alineaId = ABC → articleCode = A
     *   101 → 1
     *   205 → 2
     *   312 → 3
     *    45 → 4
     *     7 → 7
     */
    private static int extraireArticle(int alineaId) {
        if (alineaId >= 100) return alineaId / 100;
        if (alineaId >= 10)  return alineaId / 10;
        return alineaId;
    }

    // ============================================================
    //  CONSTRUCTION HTML — version simple (1 série)
    // ============================================================
    private static String buildHtml(Map<Integer, Double> parArticle,
                                    double totalGlobal,
                                    boolean afficherTitre) {

        if (parArticle.isEmpty()) {
            return messageVide("Aucun article économique exploitable dans les données fournies.");
        }

        // Convertir code → libellé
        Map<String, Double> byArticle = new LinkedHashMap<>();
        for (Map.Entry<Integer, Double> e : parArticle.entrySet()) {
            int code = e.getKey();
            String lib = Constantes.getArticleLibelle(code);
            if (lib == null || lib.isBlank()) {
                lib = "Article " + code;
            }
            byArticle.merge(lib.trim(), e.getValue(), Double::sum);
        }

        final Map<String, Double> sortedByArticle = byArticle.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        LinkedHashMap::new
                ));

        final double totalGlobalFinal = totalGlobal;

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='margin-top:30px; font-family: \"Inter\", system-ui, -apple-system, sans-serif; color: #1e293b; background: #f8fafc; padding: 24px; border-radius: 16px;'>");

        // -------- En-tête --------
        if (afficherTitre) {
            sb.append("<div style='display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");
            sb.append("<div style='font-size: 18px; font-weight: 800; color: #0f172a; display: flex; align-items: center; gap: 10px;'>")
              .append("<span style='background: #D32F2F; width: 8px; height: 24px; border-radius: 4px; display: inline-block;'></span>")
              .append("RÉPARTITION PAR ARTICLE ÉCONOMIQUE</div>");
            sb.append("<div style='font-size: 13px; font-weight: 600; background: #e0f2fe; color: #0369a1; padding: 6px 12px; border-radius: 20px;'>Article Économique</div>");
            sb.append("</div>");
        }

        // -------- Synthèse narrative --------
        String dominant = sortedByArticle.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("non défini");

        double montantDominant = sortedByArticle.getOrDefault(dominant, 0.0);
        double pctDominant = totalGlobalFinal > 0 ? (montantDominant / totalGlobalFinal) * 100 : 0;
        int nombreCategories = sortedByArticle.size();

        sb.append("<div style='background: linear-gradient(135deg, #ffffff 0%, #f1f5f9 100%); border: 1px solid #e2e8f0; border-left: 5px solid #3A6073; padding: 18px 20px; margin-bottom: 24px; border-radius: 12px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>")
          .append("<div style='display: flex; align-items: flex-start; gap: 12px;'>")
          .append("<span style='font-size: 22px;'>📋</span>")
          .append("<div style='font-size: 13.5px; line-height: 1.6; color: #334155;'>")
          .append("L'analyse consolidée des dépenses fait ressortir une ventilation répartie à travers <b>")
          .append(nombreCategories).append(" article(s) économique(s)</b> pour un volume financier global de <b>")
          .append(DF.format(totalGlobalFinal)).append(" HTG</b>. ")
          .append("Il ressort de cet examen que le poste budgétaire le plus important est l'article <b>")
          .append(escapeHtml(dominant))
          .append("</b>, qui capte à lui seul <b>")
          .append(String.format(Locale.US, "%.1f", pctDominant))
          .append("%</b> de l'enveloppe totale (soit <b>")
          .append(DF.format(montantDominant)).append(" HTG</b>). ");

        if (pctDominant > 50) {
            sb.append("Cette concentration massive témoigne d'une orientation stratégique fortement ciblée sur ce secteur d'investissement spécifique. ");
        } else {
            sb.append("Ce niveau de concentration modéré illustre une politique d'allocation diversifiée entre les différents postes de dépenses. ");
        }
        sb.append("Le graphique ci-dessous permet d'appréhender visuellement le poids relatif de chaque article au sein de l'écosystème budgétaire.");
        sb.append("</div></div></div>");

        // -------- Graphique --------
        sb.append(genererBarChart(sortedByArticle, totalGlobalFinal));

        // -------- Tableau --------
        sb.append(buildTableHtml(sortedByArticle, totalGlobalFinal));

        sb.append("</div>");
        return sb.toString();
    }

    // ============================================================
    //  CONSTRUCTION HTML — version double (source + destination)
    // ============================================================
    private static String buildHtmlDouble(Map<Integer, Double> sourceParArticle,
                                          Map<Integer, Double> destinationParArticle,
                                          double totalSource,
                                          double totalDestination,
                                          boolean afficherTitre) {

        if (sourceParArticle.isEmpty() && destinationParArticle.isEmpty()) {
            return messageVide("Aucun article économique exploitable dans les réaménagements fournis.");
        }

        // Conversion code → libellé
        Map<String, Double> sourceMap = convertirEnLibelles(sourceParArticle);
        Map<String, Double> destMap   = convertirEnLibelles(destinationParArticle);

        // Fusion des clés pour garantir le même ensemble
        java.util.Set<String> toutes = new java.util.LinkedHashSet<>();
        toutes.addAll(sourceMap.keySet());
        toutes.addAll(destMap.keySet());

        // Tri par montant destination décroissant
        List<String> triees = toutes.stream()
                .sorted((a, b) -> Double.compare(
                        destMap.getOrDefault(b, 0.0),
                        destMap.getOrDefault(a, 0.0)))
                .collect(Collectors.toList());

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='margin-top:30px; font-family: \"Inter\", system-ui, -apple-system, sans-serif; color: #1e293b; background: #f8fafc; padding: 24px; border-radius: 16px;'>");

        // -------- En-tête --------
        if (afficherTitre) {
            sb.append("<div style='display: flex; align-items: center; justify-content: space-between; margin-bottom: 24px; border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");
            sb.append("<div style='font-size: 18px; font-weight: 800; color: #0f172a; display: flex; align-items: center; gap: 10px;'>")
              .append("<span style='background: #D32F2F; width: 8px; height: 24px; border-radius: 4px; display: inline-block;'></span>")
              .append("RÉAMÉNAGEMENTS PAR ARTICLE ÉCONOMIQUE</div>");
            sb.append("<div style='font-size: 13px; font-weight: 600; background: #fef3c7; color: #92400e; padding: 6px 12px; border-radius: 20px;'>Réaménagements</div>");
            sb.append("</div>");
        }

        // -------- Synthèse --------
        sb.append("<div style='background: linear-gradient(135deg, #ffffff 0%, #f1f5f9 100%); border: 1px solid #e2e8f0; border-left: 5px solid #3A6073; padding: 18px 20px; margin-bottom: 24px; border-radius: 12px;'>")
          .append("<div style='display: flex; align-items: flex-start; gap: 12px;'>")
          .append("<span style='font-size: 22px;'>🔀</span>")
          .append("<div style='font-size: 13.5px; line-height: 1.6; color: #334155;'>")
          .append("Les réaménagements analysés représentent un volume total désaffecté de <b>")
          .append(DF.format(totalSource)).append(" HTG</b> et un volume total affecté de <b>")
          .append(DF.format(totalDestination)).append(" HTG</b> ")
          .append("réparti sur <b>").append(triees.size()).append(" article(s) économique(s)</b>. ")
          .append("Le principe de conservation budgétaire impose l'égalité parfaite entre les deux volumes.");
        sb.append("</div></div></div>");

        // -------- Graphique (barres groupées) --------
        sb.append(genererBarChartDouble(triees, sourceMap, destMap, totalSource, totalDestination));

        // -------- Tableau --------
        sb.append("<div style='background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02); margin-top: 24px;'>");
        sb.append("<div style='padding: 16px 20px; font-weight: 700; font-size: 14px; color: #0f172a; border-bottom: 1px solid #e2e8f0;'>Détail des Réaménagements par Article</div>");
        sb.append("<table style='width:100%; border-collapse:collapse; font-size:12px; text-align: left;'>");
        sb.append("<thead><tr style='background: #f8fafc; color: #475569; font-weight: 600; border-bottom: 1px solid #e2e8f0;'>")
          .append("<th style='padding: 12px 16px;'>Article Économique</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Débité (Source) HTG</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Crédité (Dest.) HTG</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Solde Net HTG</th>")
          .append("</tr></thead><tbody>");

        boolean alternate = false;
        for (String article : triees) {
            double src = sourceMap.getOrDefault(article, 0.0);
            double dst = destMap.getOrDefault(article, 0.0);
            double solde = dst - src;
            String rowBg = alternate ? "#fafafa" : "#ffffff";
            String couleurSolde = solde > 0 ? "#22c55e"
                               : solde < 0 ? "#ef4444"
                                           : "#64748b";

            sb.append("<tr style='background: ").append(rowBg).append("; border-bottom: 1px solid #f1f5f9;'>")
              .append("<td style='padding: 12px 16px; font-weight: 500; color: #1e293b;'>")
              .append(escapeHtml(article))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: right; font-weight: 600; color: #dc2626;'>")
              .append(DF.format(src))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: right; font-weight: 600; color: #16a34a;'>")
              .append(DF.format(dst))
              .append("</td>")
              .append("<td style='padding: 12px 16px; text-align: right; font-weight: 700; color: ")
              .append(couleurSolde).append(";'>")
              .append(DF.format(solde))
              .append("</td>")
              .append("</tr>");
            alternate = !alternate;
        }

        // -------- Ligne totaux --------
        sb.append("<tr style='background: #f1f5f9; font-weight: bold; border-top: 2px solid #e2e8f0;'>")
          .append("<td style='padding: 14px 16px; color: #0f172a;'>TOTAL GÉNÉRAL</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #dc2626;'>")
          .append(DF.format(totalSource)).append("</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #16a34a;'>")
          .append(DF.format(totalDestination)).append("</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #0f172a;'>")
          .append(DF.format(totalDestination - totalSource)).append("</td>")
          .append("</tr></tbody></table></div>");

        sb.append("</div>");
        return sb.toString();
    }

    // ============================================================
    //  CONVERSION CODE → LIBELLÉ
    // ============================================================
    private static Map<String, Double> convertirEnLibelles(Map<Integer, Double> parArticle) {
        Map<String, Double> byArticle = new LinkedHashMap<>();
        for (Map.Entry<Integer, Double> e : parArticle.entrySet()) {
            int code = e.getKey();
            String lib = Constantes.getArticleLibelle(code);
            if (lib == null || lib.isBlank()) lib = "Article " + code;
            byArticle.merge(lib.trim(), e.getValue(), Double::sum);
        }
        return byArticle;
    }

    // ============================================================
    //  TABLEAU HTML (version simple)
    // ============================================================
    private static String buildTableHtml(Map<String, Double> sortedByArticle, double totalGlobal) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background: #ffffff; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02); margin-top: 24px;'>");
        sb.append("<div style='padding: 16px 20px; font-weight: 700; font-size: 14px; color: #0f172a; border-bottom: 1px solid #e2e8f0;'>Détail Chiffré par Article Économique</div>");
        sb.append("<table style='width:100%; border-collapse:collapse; font-size:12px; text-align: left;'>");
        sb.append("<thead><tr style='background: #f8fafc; color: #475569; font-weight: 600; border-bottom: 1px solid #e2e8f0;'>")
          .append("<th style='padding: 12px 16px;'>Article Économique</th>")
          .append("<th style='padding: 12px 16px; text-align: right;'>Enveloppe Globale (HTG)</th>")
          .append("<th style='padding: 12px 16px; text-align: center;'>Proportion (%)</th>")
          .append("</tr></thead><tbody>");

        boolean alternate = false;
        for (Map.Entry<String, Double> e : sortedByArticle.entrySet()) {
            double pct = totalGlobal > 0 ? (e.getValue() / totalGlobal) * 100 : 0;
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
              .append("</tr>");
            alternate = !alternate;
        }

        sb.append("<tr style='background: #f1f5f9; font-weight: bold; border-top: 2px solid #e2e8f0;'>")
          .append("<td style='padding: 14px 16px; color: #0f172a;'>TOTAL GÉNÉRAL</td>")
          .append("<td style='padding: 14px 16px; text-align: right; color: #0f172a;'>")
          .append(DF.format(totalGlobal))
          .append("</td>")
          .append("<td style='padding: 14px 16px; text-align: center; color: #0f172a;'>100.0%</td>")
          .append("</tr></tbody></table></div>");

        return sb.toString();
    }

    // ============================================================
    //  MESSAGE VIDE
    // ============================================================
    private static String messageVide(String msg) {
        return "<div style='padding:20px; text-align:center; color:#718096; "
             + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
             + escapeHtml(msg)
             + "</div>";
    }

    // ============================================================
    //  GRAPHIQUE SIMPLE (barres verticales)
    // ============================================================
    private static String genererBarChart(Map<String, Double> data, double totalGlobal) {
        if (data.isEmpty()) {
            return "<p style='text-align:center; color:#64748b; padding: 20px;'>"
                 + "Aucune donnée disponible pour le graphique.</p>";
        }

        Map<String, Double> limitedData = data.entrySet().stream()
                .limit(15)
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

        String canvasId = "chartArticlesVert_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:24px; margin-bottom:24px; box-shadow: 0 4px 6px -1px rgba(0,0,0,0.02);'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:15px; margin-bottom:18px;'>📈 Répartition par Article Économique (Ordre croissant)</div>");
        sb.append("<div style='position:relative; width:100%; max-width:100%; height:480px; margin:0 auto;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function init() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el) { setTimeout(init, 300); return; }");
        sb.append("    if (typeof Chart === 'undefined') { setTimeout(init, 300); return; }");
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
        sb.append("          maxBarThickness: 32");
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
        sb.append("              label: function(c) {");
        sb.append("                var v = c.parsed.y;");
        sb.append("                var p = totalGlobal > 0 ? ((v / totalGlobal) * 100).toFixed(1) : 0;");
        sb.append("                return ' HTG ' + v.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2}) + ' (' + p + '%)';");
        sb.append("              }");
        sb.append("            }");
        sb.append("          }");
        sb.append("        },");
        sb.append("        scales: {");
        sb.append("          x: { grid: { display: false }, ticks: { maxRotation: 45, minRotation: 30, font: { size: 10 } } },");
        sb.append("          y: { beginAtZero: true, grid: { color: '#f1f5f9' }, ticks: { callback: function(v) { return v >= 1e9 ? (v/1e9).toFixed(1) + ' G' : (v >= 1e6 ? (v/1e6).toFixed(0) + ' M' : v); } } }");
        sb.append("        }");
        sb.append("      }");
        sb.append("    });");
        sb.append("  }");
        sb.append("  if (document.readyState === 'complete' || document.readyState === 'interactive') {");
        sb.append("    setTimeout(init, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(init, 300); });");
        sb.append("  }");
        sb.append("})();");
        sb.append("</script>");
        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    //  GRAPHIQUE DOUBLE (source vs destination — barres groupées)
    // ============================================================
    private static String genererBarChartDouble(List<String> articles,
                                                Map<String, Double> sourceMap,
                                                Map<String, Double> destMap,
                                                double totalSource,
                                                double totalDestination) {
        if (articles == null || articles.isEmpty()) {
            return "<p style='text-align:center; color:#64748b; padding: 20px;'>"
                 + "Aucune donnée disponible pour le graphique.</p>";
        }

        List<Double> srcValues = articles.stream()
                .map(a -> sourceMap.getOrDefault(a, 0.0))
                .collect(Collectors.toList());
        List<Double> dstValues = articles.stream()
                .map(a -> destMap.getOrDefault(a, 0.0))
                .collect(Collectors.toList());

        String canvasId = "chartReamArt_" + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();
        sb.append("<div style='background:#ffffff; border:1px solid #e2e8f0; border-radius:12px; padding:24px; margin-bottom:24px;'>");
        sb.append("<div style='font-weight:700; color:#0f172a; font-size:15px; margin-bottom:18px;'>");
        sb.append("🔀 Réaménagements : Source vs Destination par Article</div>");
        sb.append("<div style='position:relative; width:100%; height:480px;'>");
        sb.append("<canvas id='").append(canvasId).append("'></canvas>");
        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");
        sb.append("  function init() {");
        sb.append("    var el = document.getElementById('").append(canvasId).append("');");
        sb.append("    if (!el || typeof Chart === 'undefined') { setTimeout(init, 300); return; }");
        sb.append("    var ctx = el.getContext('2d');");
        sb.append("    new Chart(ctx, {");
        sb.append("      type: 'bar',");
        sb.append("      data: {");
        sb.append("        labels: ").append(toJsArray(articles)).append(",");
        sb.append("        datasets: [");
        sb.append("          { label: 'Débité (Source)',  data: ").append(toJsArrayDoubles(srcValues)).append(", backgroundColor: '#DC2626dd', borderColor: '#DC2626', borderWidth: 1.5, borderRadius: 6, maxBarThickness: 26 },");
        sb.append("          { label: 'Crédité (Dest.)', data: ").append(toJsArrayDoubles(dstValues)).append(", backgroundColor: '#16A34Add', borderColor: '#16A34A', borderWidth: 1.5, borderRadius: 6, maxBarThickness: 26 }");
        sb.append("        ]");
        sb.append("      },");
        sb.append("      options: {");
        sb.append("        responsive: true, maintainAspectRatio: false,");
        sb.append("        plugins: {");
        sb.append("          legend: { position: 'top', labels: { font: { size: 12, weight: '600' }, usePointStyle: true } },");
        sb.append("          tooltip: { backgroundColor: 'rgba(15, 23, 42, 0.9)', callbacks: { label: function(c) { return ' ' + c.dataset.label + ' : HTG ' + c.parsed.y.toLocaleString('en-US', {minimumFractionDigits: 2, maximumFractionDigits: 2}); } } }");
        sb.append("        },");
        sb.append("        scales: {");
        sb.append("          x: { grid: { display: false }, ticks: { maxRotation: 45, minRotation: 30, font: { size: 10 } } },");
        sb.append("          y: { beginAtZero: true, grid: { color: '#f1f5f9' }, ticks: { callback: function(v) { return v >= 1e9 ? (v/1e9).toFixed(1) + ' G' : (v >= 1e6 ? (v/1e6).toFixed(0) + ' M' : v); } } }");
        sb.append("        }");
        sb.append("      }");
        sb.append("    });");
        sb.append("  }");
        sb.append("  if (document.readyState === 'complete' || document.readyState === 'interactive') {");
        sb.append("    setTimeout(init, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(init, 300); });");
        sb.append("  }");
        sb.append("})();");
        sb.append("</script>");
        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    //  UTILITAIRES JS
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