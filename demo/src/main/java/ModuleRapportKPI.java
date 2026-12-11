import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class ModuleRapportKPI {

    private static final Logger LOGGER =
            Logger.getLogger(ModuleRapportKPI.class.getName());

    private static final DecimalFormat DF = new DecimalFormat(
            "#,##0.00",
            new DecimalFormatSymbols(Locale.US)
    );

    // ============================================================
    // POINT D'ENTRÉE
    // ============================================================

    public static String buildKPISection(List<Investissement> filtered) {
        return buildKPISection(filtered, true, null);
    }

    public static String buildKPISection(
            List<Investissement> filtered,
            boolean afficherTitre) {
        return buildKPISection(filtered, afficherTitre, null);
    }

    public static String buildKPISection(
            List<Investissement> filtered,
            ActiviteData activiteData) {
        return buildKPISection(filtered, true, activiteData);
    }

   
public static String buildKPISection(
        List<Investissement> filtered,
        boolean afficherTitre,
        ActiviteData activiteData) {

    // ==================== CAS VIDE ====================

    if (filtered == null || filtered.isEmpty()) {

        return "<div style='padding:20px; text-align:center; color:#718096; "
                + "background:#f8fafc; border:1px dashed #cbd5e0; border-radius:8px;'>"
                + "Aucune donnée disponible pour calculer les indicateurs."
                + "</div>";
    }

    // ==================== INITIALISATION ====================

    double totalAlloue = 0.0;
    double totalCoutProjet = 0.0;

    int projetsAvecCout = 0;

    Set<String> projetsDistincts = new HashSet<>();
    Set<String> bailleursDistincts = new TreeSet<>(
            String.CASE_INSENSITIVE_ORDER
    );

    // Évite de compter deux fois le même investissement
    // pour un même bailleur.
    Set<String> allocationsDejaComptabilisees = new HashSet<>();

    // ==================== AGRÉGATION ====================

    for (Investissement inv : filtered) {

        if (inv == null) {
            continue;
        }

        String projetId = inv.getProjetId() == null
                ? ""
                : inv.getProjetId().trim();

        // Identification des projets distincts.
        if (!projetId.isEmpty()) {
            projetsDistincts.add(projetId);
        }

        // Récupération des bailleurs multiples.
        List<BailleurMontant> bailleurs = inv.getBailleursMontants();

        if (bailleurs == null || bailleurs.isEmpty()) {

            // Compatibilité avec les anciens investissements
            // qui ne possèdent pas encore de détail multi-bailleurs.
            String cle = projetId + "::__SANS_BAILLEUR__";

            if (projetId.isEmpty() || allocationsDejaComptabilisees.add(cle)) {
                totalAlloue += inv.getTtAllocations();
            }

        } else {

            for (BailleurMontant bm : bailleurs) {

                if (bm == null) {
                    continue;
                }

                String bailleur = bm.getSigleBailleur() == null
                        ? ""
                        : bm.getSigleBailleur().trim();

                if (bailleur.isEmpty()) {
                    bailleur = "(Non renseigné)";
                }

                bailleursDistincts.add(bailleur);

                String cle = projetId + "::" + bailleur.toLowerCase(Locale.ROOT);

                if (projetId.isEmpty() || allocationsDejaComptabilisees.add(cle)) {
                    totalAlloue += bm.getMontant();
                }
            }
        }
    }

    final int nbProjets = !projetsDistincts.isEmpty()
            ? projetsDistincts.size()
            : (int) filtered.stream()
                    .filter(Objects::nonNull)
                    .count();

    final int nbBailleurs = bailleursDistincts.size();

    // ==================== CHARGEMENT DES COÛTS ====================

    Map<String, Double> coutsParProjet =
            chargerCoutsProjets(projetsDistincts, activiteData);

    // Chaque projet est comptabilisé une seule fois.
    for (String projetId : projetsDistincts) {

        Double cout = coutsParProjet.get(projetId);

        if (cout != null && Double.isFinite(cout) && cout > 0) {

            totalCoutProjet += cout;
            projetsAvecCout++;
        }
    }

    // ==================== CALCUL DES INDICATEURS ====================

    final double tauxCouverture =
            safePercent(totalAlloue, totalCoutProjet);

    final double tauxProjetsAvecCout =
            safePercent(projetsAvecCout, nbProjets);

    final double montantMoyenParProjet =
            nbProjets > 0
                    ? totalAlloue / nbProjets
                    : 0.0;

    final double coutMoyenParProjet =
            nbProjets > 0
                    ? totalCoutProjet / nbProjets
                    : 0.0;

    final String periode = getPeriode(filtered);

    // ==================== CONSTRUCTION HTML ====================

    StringBuilder sb = new StringBuilder();

    sb.append("<div style='margin-top:20px; font-family: \"Inter\", system-ui, ")
            .append("-apple-system, sans-serif; color: #1e293b;'>");

    // ==================== TITRE ====================

    if (afficherTitre) {

        sb.append("<div style='display: flex; align-items: center; ")
                .append("justify-content: space-between; margin-bottom: 24px; ")
                .append("border-bottom: 2px solid #e2e8f0; padding-bottom: 12px;'>");

        sb.append("<div style='font-size: 18px; font-weight: 800; ")
                .append("color: #0f172a; display: flex; align-items: center; gap: 10px;'>");

        sb.append("<span style='background: #D32F2F; width: 8px; ")
                .append("height: 24px; border-radius: 4px; display: inline-block;'></span>");

        sb.append("INDICATEURS CLÉS DE PERFORMANCE (KPI)");

        sb.append("</div>");

        sb.append("<div style='font-size: 13px; font-weight: 600; ")
                .append("background: #e0f2fe; color: #0369a1; ")
                .append("padding: 6px 12px; border-radius: 20px;'>KPI</div>");

        sb.append("</div>");
    }

    // ==================== CARTES KPI : LIGNE 1 ====================

    sb.append("<div style='display:grid; ")
            .append("grid-template-columns:repeat(auto-fit, minmax(200px, 1fr)); ")
            .append("gap:12px; margin-bottom:15px;'>");

    sb.append(kpiCard(
            "📊 Enveloppe Totale",
            DF.format(totalAlloue) + " HTG",
            "Somme des montants attribués aux bailleurs",
            "#3A6073"
    ));

    sb.append(kpiCard(
            "🏗️ Coût Projet Global",
            DF.format(totalCoutProjet) + " HTG",
            "Coût total des projets distincts",
            "#4A7C96"
    ));

    sb.append(kpiCard(
            "📈 Taux de Couverture",
            pct(tauxCouverture),
            "Alloué / Coût projet",
            "#D32F2F"
    ));

    sb.append(kpiCard(
            "🏦 Bailleurs",
            String.valueOf(nbBailleurs),
            "Bailleurs distincts",
            "#5A8CA6"
    ));

    sb.append("</div>");

    // ==================== CARTES KPI : LIGNE 2 ====================

    sb.append("<div style='display:grid; ")
            .append("grid-template-columns:repeat(auto-fit, minmax(200px, 1fr)); ")
            .append("gap:12px; margin-bottom:15px;'>");

    sb.append(kpiCard(
            "🏗️ Nombre de Projets",
            String.valueOf(nbProjets),
            "Projets distincts analysés",
            "#264653"
    ));

    sb.append(kpiCard(
            "📌 Projets avec Coût",
            pct(tauxProjetsAvecCout),
            projetsAvecCout + "/" + nbProjets + " projets",
            "#F57C00"
    ));

    sb.append(kpiCard(
            "💰 Alloué Moyen / Projet",
            DF.format(montantMoyenParProjet) + " HTG",
            "Moyenne par projet",
            "#6B7280"
    ));
    sb.append(kpiCard(
            "💵 Coût Moyen / Projet",
            DF.format(coutMoyenParProjet) + " HTG",
            "Moyenne par projet",
            "#6B7280"
    ));
    sb.append("</div>");
    sb.append("<div style='display:grid; ")
            .append("grid-template-columns:repeat(auto-fit, minmax(200px, 1fr)); ")
            .append("gap:12px; margin-bottom:15px;'>");
    sb.append(kpiCard(
            "📅 Période",
            periode,
            "Étendue des exercices fiscaux",
            "#5A8CA6"
    ));
    sb.append("</div>");
    sb.append(genererInterpretation(
            tauxCouverture,
            nbProjets,
            nbBailleurs,
            montantMoyenParProjet,
            coutMoyenParProjet
    ));
    sb.append(genererHorizontalBarChart(
            tauxCouverture,
            tauxProjetsAvecCout
    ));
    sb.append("</div>");
    return sb.toString();
}

    private static Map<String, Double> chargerCoutsProjets(
            Set<String> projetsDistincts,
            ActiviteData activiteData) {

        Map<String, Double> couts = new LinkedHashMap<>();

        if (projetsDistincts == null || projetsDistincts.isEmpty()) {
            return couts;
        }

        ActiviteData ad = activiteData;

        if (ad == null) {
            try {
                ad = new ActiviteData();
            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "ActiviteData indisponible : les coûts projet seront à 0.",
                        e);
                return couts;
            }
        }

        for (String projetId : projetsDistincts) {

            if (projetId == null || projetId.isBlank()) {
                continue;
            }

            try {
                long montant = ad.calculerMontantTotal(projetId);

                if (montant > 0) {
                    couts.put(projetId, (double) montant);
                }

            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "Impossible de calculer le coût du projet " + projetId,
                        e);
            }
        }

        return couts;
    }

    // ============================================================
    // CARTES KPI
    // ============================================================

    private static String kpiCard(
            String label,
            String value,
            String description,
            String couleur) {

        return "<div style='background:#FFFFFF; border:1px solid #E8ECEF; "
                + "border-radius:8px; padding:14px 16px; text-align:center; "
                + "box-shadow: 0 2px 4px rgba(0,0,0,0.03);'>"

                + "<div style='font-size:11px; font-weight:600; color:#6B7280; "
                + "text-transform:uppercase; letter-spacing:0.5px; margin-bottom:4px;'>"
                + escapeHtml(label)
                + "</div>"

                + "<div style='font-size:20px; font-weight:bold; color:"
                + couleur + ";'>"
                + value
                + "</div>"

                + "<div style='font-size:10px; color:#9CA3AF; margin-top:3px;'>"
                + escapeHtml(description)
                + "</div>"

                + "</div>";
    }

    // ============================================================
    // INTERPRÉTATION
    // ============================================================

    private static String genererInterpretation(
            double tauxCouverture,
            int nbProjets,
            int nbBailleurs,
            double montantMoyen,
            double coutMoyen) {

        String niveauCouverture = tauxCouverture >= 75
                ? "excellent"
                : tauxCouverture >= 50
                        ? "moyen"
                        : "faible";

        String couleurCouverture = tauxCouverture >= 75
                ? "#16a34a"
                : tauxCouverture >= 50
                        ? "#F57C00"
                        : "#dc2626";

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='background:#F7FAFC; border-left:4px solid #3A6073; "
                + "padding:14px 18px; margin:15px 0; font-size:13px; border-radius:4px;'>");

        sb.append("<div style='font-weight:bold; color:#2D3748; margin-bottom:8px;'>"
                + "📋 Synthèse des Indicateurs</div>");

        sb.append("<div style='display:grid; grid-template-columns:1fr 1fr; gap:8px;'>");

        sb.append("<div>• <b>Taux de couverture</b> : <span style='color:")
                .append(couleurCouverture)
                .append("; font-weight:bold;'>")
                .append(pct(tauxCouverture))
                .append("</span> (")
                .append(niveauCouverture)
                .append(")</div>");

        sb.append("<div>• <b>Nombre de bailleurs</b> : <b>")
                .append(nbBailleurs)
                .append("</b></div>");

        sb.append("<div>• <b>Alloué moyen</b> : ")
                .append(DF.format(montantMoyen))
                .append(" HTG / projet</div>");

        sb.append("<div>• <b>Coût moyen</b> : ")
                .append(DF.format(coutMoyen))
                .append(" HTG / projet</div>");

        sb.append("<div style='grid-column: span 2; margin-top:4px; "
                + "padding-top:8px; border-top:1px solid #E8ECEF;'>");

        sb.append("<span style='color:#6B7280;'>📌 ")
                .append(nbProjets)
                .append(" projet(s) distinct(s) analysé(s)</span>");

        sb.append("</div>");

        sb.append("</div>");
        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    // GRAPHIQUE HORIZONTAL
    // ============================================================

    private static String genererHorizontalBarChart(
            double tauxCouverture,
            double tauxProjetsAvecCout) {

        String canvasId = "chartKPI_"
                + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='background:#FFFFFF; border:1px solid #E8ECEF; "
                + "border-radius:8px; padding:20px; margin:15px 0;'>");

        sb.append("<div style='font-weight:bold; color:#2D3748; "
                + "font-size:14px; margin-bottom:15px; text-align:center;'>");

        sb.append("📊 Vue d'ensemble des Indicateurs Clés</div>");

        sb.append("<div style='position:relative; width:100%; "
                + "max-width:650px; height:240px; margin:0 auto;'>");

        sb.append("<canvas id='").append(canvasId).append("'></canvas>");

        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function() {");

        sb.append("  function initKPIChart() {");

        sb.append("    var el = document.getElementById('")
                .append(canvasId)
                .append("');");

        sb.append("    if (!el) { setTimeout(initKPIChart, 300); return; }");

        sb.append("    if (typeof Chart === 'undefined') { setTimeout(initKPIChart, 300); return; }");

        sb.append("    if (typeof ChartDataLabels === 'undefined') { setTimeout(initKPIChart, 300); return; }");

        sb.append("    var ctx = el.getContext('2d');");

        sb.append("    new Chart(ctx, {");

        sb.append("      type: 'bar',");

        sb.append("      data: {");

        sb.append("        labels: ['Taux de Couverture', 'Projets avec Coût'],");

        sb.append("        datasets: [{");

        sb.append("          label: 'Indicateurs DASIP (%)',");

        sb.append("          data: [");

        sb.append(String.format(Locale.US, "%.1f", tauxCouverture))
                .append(",");

        sb.append(String.format(Locale.US, "%.1f", tauxProjetsAvecCout));

        sb.append("],");

        sb.append("          backgroundColor: [");
        sb.append("            'rgba(211, 47, 47, 0.75)',");
        sb.append("            'rgba(245, 124, 0, 0.75)'");
        sb.append("          ],");

        sb.append("          borderColor: ['#D32F2F', '#F57C00'],");
        sb.append("          borderWidth: 1");

        sb.append("        }]");
        sb.append("      },");

        sb.append("      plugins: [ChartDataLabels],");

        sb.append("      options: {");
        sb.append("        indexAxis: 'y',");
        sb.append("        responsive: true,");
        sb.append("        maintainAspectRatio: false,");

        sb.append("        plugins: {");
        sb.append("          legend: { display: false },");

        sb.append("          datalabels: {");
        sb.append("            anchor: 'end',");
        sb.append("            align: 'end',");
        sb.append("            formatter: function(value) { return value.toFixed(1) + '%'; },");
        sb.append("            font: { weight: 'bold', size: 11 },");
        sb.append("            color: '#2D3748'");
        sb.append("          },");

        sb.append("          tooltip: {");
        sb.append("            backgroundColor: 'rgba(15, 23, 42, 0.9)',");
        sb.append("            padding: 12,");
        sb.append("            cornerRadius: 8,");

        sb.append("            callbacks: {");
        sb.append("              label: function(context) { return ' ' + context.parsed.x.toFixed(1) + '%'; }");
        sb.append("            }");

        sb.append("          }");
        sb.append("        },");

        sb.append("        scales: {");
        sb.append("          x: {");
        sb.append("            beginAtZero: true,");
        sb.append("            max: 115,");
        sb.append("            ticks: { callback: function(value) { return value + '%'; } }");
        sb.append("          }");
        sb.append("        }");

        sb.append("      }");
        sb.append("    });");

        sb.append("  }");

        sb.append("  if (document.readyState === 'complete' || document.readyState === 'interactive') {");
        sb.append("    setTimeout(initKPIChart, 200);");
        sb.append("  } else {");
        sb.append("    window.addEventListener('load', function() { setTimeout(initKPIChart, 300); });");
        sb.append("  }");

        sb.append("})();");
        sb.append("</script>");

        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    // PÉRIODE
    // ============================================================

    private static String getPeriode(List<Investissement> filtered) {

        if (filtered == null || filtered.isEmpty()) {
            return "N/A";
        }

        List<String> annees = filtered.stream()
                .filter(Objects::nonNull)
                .map(Investissement::getExerciceFiscal)
                .filter(a -> a != null && !a.isBlank())
                .map(String::trim)
                .distinct()
                .sorted(Comparator.comparingInt(
                        ModuleRapportKPI::extraireAnneeDebut
                ))
                .collect(Collectors.toList());

        if (annees.isEmpty()) {
            return "N/A";
        }

        if (annees.size() == 1) {
            return escapeHtml(annees.get(0));
        }

        return escapeHtml(annees.get(0))
                + " → "
                + escapeHtml(annees.get(annees.size() - 1));
    }

    private static int extraireAnneeDebut(String exercice) {

        if (exercice == null || exercice.isBlank()) {
            return 0;
        }

        try {

            int idx = exercice.indexOf('-');

            String debut = idx > 0
                    ? exercice.substring(0, idx)
                    : exercice;

            return Integer.parseInt(debut.trim());

        } catch (NumberFormatException e) {

            LOGGER.warning(() -> "Année illisible : " + exercice);

            return 0;
        }
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================

    private static double safePercent(
            double numerateur,
            double denominateur) {

        if (denominateur <= 0) {
            return 0.0;
        }

        return (numerateur / denominateur) * 100.0;
    }

    private static String pct(double valeur) {
        return String.format(Locale.US, "%.1f%%", valeur);
    }

    private static String escapeHtml(String s) {

        if (s == null) {
            return "";
        }

        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}