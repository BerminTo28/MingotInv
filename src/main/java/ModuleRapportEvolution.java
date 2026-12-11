import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;

public class ModuleRapportEvolution {

    private static final Logger LOGGER =
            Logger.getLogger(ModuleRapportEvolution.class.getName());

    private static final DecimalFormat DF = new DecimalFormat(
            "#,##0.00",
            new DecimalFormatSymbols(Locale.US)
    );

    // Les coûts sont portés par les activités (table activites_projet).
    // Coût d'un projet = somme des montants de ses activités.
    private static final ActiviteData ACTIVITE_DATA = new ActiviteData();

    private static final class AnneeAgregat {

        double allocation = 0.0;
        double autorisation = 0.0;

        // Projets dont le coût a déjà été comptabilisé pour cet exercice
        final Set<String> projetsAvecCout = new HashSet<>();

        void ajouterAllocation(double montant) {
            allocation += montant;
        }

        void ajouterAutorisation(double montant) {
            autorisation += montant;
        }
    }

    private static String normaliser(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    private static String cleProjetBailleur(
            String projetId,
            String bailleurId) {

        return normaliser(bailleurId)
                + "::"
                + normaliser(projetId);
    }

    // ============================================================
    // CHARGEMENT DES COÛTS DEPUIS LES ACTIVITÉS
    // ============================================================

    /**
     * Calcule le coût de chaque projet présent dans la liste :
     * somme des montants de ses activités (ActiviteData).
     *
     * Un projet dont l'identifiant est invalide est ignoré
     * (un avertissement est journalisé).
     */
    public static Map<String, Long> chargerCoutsDepuisActivites(
            List<Investissement> investissements) {

        Map<String, Long> couts = new HashMap<>();

        if (investissements == null) {
            return couts;
        }

        for (Investissement inv : investissements) {

            if (inv == null) {
                continue;
            }

            String projetId = normaliser(inv.getProjetId());

            if (projetId.isEmpty() || couts.containsKey(projetId)) {
                continue;
            }

            try {
                couts.put(
                        projetId,
                        ACTIVITE_DATA.calculerMontantTotal(projetId)
                );
            } catch (IllegalArgumentException e) {
                LOGGER.warning("Projet ignoré (identifiant invalide) : "
                        + projetId);
            }
        }

        return couts;
    }

    // ============================================================
    // POINTS D'ENTRÉE
    // ============================================================

    public static String buildTable(List<Investissement> filtered) {
        return buildTable(filtered, true);
    }

    /**
     * Les allocations proviennent de Investissement.
     * Les coûts sont calculés depuis les activités des projets.
     */
    public static String buildTable(
            List<Investissement> filtered,
            boolean afficherTitre) {

        return buildTable(
                filtered,
                chargerCoutsDepuisActivites(filtered),
                afficherTitre
        );
    }

    /**
     * Permet de fournir des coûts déjà calculés
     * (projetId → coût total des activités).
     */
    public static String buildTable(
            List<Investissement> filtered,
            Map<String, Long> coutsParProjet) {

        return buildTable(filtered, coutsParProjet, true);
    }

   
public static String buildTable(
        List<Investissement> filtered,
        Map<String, Long> coutsParProjet,
        boolean afficherTitre) {

    // --------------------------------------------------------
    // 1. VALIDATION
    // --------------------------------------------------------

    if (filtered == null || filtered.isEmpty()) {
        return messageVide(
                "Aucune donnée disponible pour les critères sélectionnés."
        );
    }

    if (coutsParProjet == null) {
        coutsParProjet = new HashMap<>();
    }

    // --------------------------------------------------------
    // 2. INDEXATION DES COÛTS PAR PROJET
    // --------------------------------------------------------

    Map<String, Long> coutsIndex = new HashMap<>();

    for (Map.Entry<String, Long> entry : coutsParProjet.entrySet()) {

        String projetId = normaliser(entry.getKey());

        if (!projetId.isEmpty() && entry.getValue() != null) {
            coutsIndex.put(projetId, entry.getValue());
        }
    }

    // --------------------------------------------------------
    // 3. AGRÉGATION PAR EXERCICE FISCAL
    // --------------------------------------------------------

    Map<String, AnneeAgregat> byYear = new TreeMap<>(
            Comparator.comparingInt(
                    ModuleRapportEvolution::extraireAnneeDebut
            ).thenComparing(Comparator.naturalOrder())
    );

    /*
     * Évite de compter deux fois la même allocation
     * pour un même exercice, investissement et bailleur.
     */
    Set<String> allocationsDejaComptabilisees = new HashSet<>();

    double totalAllocGlobal = 0;
    double totalAutGlobal = 0;

    for (Investissement inv : filtered) {

        if (inv == null) {
            continue;
        }

        String year = normaliser(inv.getExerciceFiscal());

        if (year.isEmpty()) {
            continue;
        }

        String projetId = normaliser(inv.getProjetId());

        AnneeAgregat agg = byYear.computeIfAbsent(
                year,
                k -> new AnneeAgregat()
        );

        // ----------------------------------------------------
        // ALLOCATIONS MULTI-BAILLEURS
        // ----------------------------------------------------

        List<BailleurMontant> bailleurs = inv.getBailleursMontants();

        if (bailleurs == null || bailleurs.isEmpty()) {

            /*
             * Rétrocompatibilité :
             * si aucun détail bailleur n'est disponible,
             * on utilise l'allocation globale de l'investissement.
             */
            String cle = year + "::" + projetId + "::__SANS_BAILLEUR__";

            boolean ajouter = projetId.isEmpty()
                    || allocationsDejaComptabilisees.add(cle);

            if (ajouter) {

                double alloc = inv.getTtAllocations();

                if (Double.isFinite(alloc)) {
                    agg.ajouterAllocation(alloc);
                    totalAllocGlobal += alloc;
                } else {
                    LOGGER.warning(
                            "Allocation non valide pour le projet " + projetId
                    );
                }
            }

        } else {

            for (BailleurMontant bm : bailleurs) {

                if (bm == null) {
                    continue;
                }

                String bailleurId = normaliser(bm.getSigleBailleur());

                if (bailleurId.isEmpty()) {
                    bailleurId = "__SANS_BAILLEUR__";
                }

                String cle = year + "::"
                        + cleProjetBailleur(projetId, bailleurId);

                boolean ajouter = projetId.isEmpty()
                        || allocationsDejaComptabilisees.add(cle);

                if (!ajouter) {
                    continue;
                }

                long montant = bm.getMontant();

                if (montant < 0) {
                    LOGGER.warning(
                            "Allocation négative pour le projet "
                            + projetId + " et le bailleur " + bailleurId
                    );
                }

                agg.ajouterAllocation(montant);
                totalAllocGlobal += montant;
            }
        }

        // ----------------------------------------------------
        // COÛT DU PROJET
        // ----------------------------------------------------

        /*
         * Le coût d'un projet est comptabilisé une seule fois
         * par exercice fiscal, indépendamment du nombre
         * d'alinéas et de bailleurs.
         */

        if (!projetId.isEmpty()
                && agg.projetsAvecCout.add(projetId)) {

            Long cout = coutsIndex.get(projetId);

            if (cout != null) {

                if (cout < 0) {
                    LOGGER.warning(
                            "Coût négatif pour le projet "
                            + projetId + " : " + cout
                    );
                }

                agg.ajouterAutorisation(cout);
                totalAutGlobal += cout;

            } else {

                LOGGER.warning(
                        "Aucun coût d'activité trouvé pour le projet "
                        + projetId
                );
            }
        }
    }

    if (byYear.isEmpty()) {
        return messageVide(
                "Aucun exercice fiscal exploitable dans les données fournies."
        );
    }

    // --------------------------------------------------------
    // 4. PRÉPARATION DES INDICATEURS
    // --------------------------------------------------------

    List<String> years = new ArrayList<>(byYear.keySet());

    String premiereAnnee = years.get(0);
    String derniereAnnee = years.get(years.size() - 1);

    AnneeAgregat premiere = byYear.get(premiereAnnee);
    AnneeAgregat derniere = byYear.get(derniereAnnee);

    double variationAlloc =
            derniere.allocation - premiere.allocation;

    double pctVariationAlloc = premiere.allocation != 0
            ? variationAlloc / Math.abs(premiere.allocation) * 100
            : 0;

    double variationAut =
            derniere.autorisation - premiere.autorisation;

    double pctVariationAut = premiere.autorisation != 0
            ? variationAut / Math.abs(premiere.autorisation) * 100
            : 0;

    // --------------------------------------------------------
    // 5. CONSTRUCTION HTML
    // --------------------------------------------------------

    StringBuilder sb = new StringBuilder();

    sb.append("<div style='margin-top:30px;")
      .append("font-family:Inter,system-ui,-apple-system,sans-serif;")
      .append("color:#1e293b;background:#f8fafc;")
      .append("padding:24px;border-radius:16px;'>");

    if (afficherTitre) {

        sb.append("<div style='display:flex;align-items:center;")
          .append("justify-content:space-between;margin-bottom:24px;")
          .append("border-bottom:2px solid #e2e8f0;")
          .append("padding-bottom:12px;'>");

        sb.append("<div style='font-size:18px;font-weight:800;")
          .append("color:#0f172a;display:flex;")
          .append("align-items:center;gap:10px;'>");

        sb.append("<span style='background:#D32F2F;width:8px;")
          .append("height:24px;border-radius:4px;")
          .append("display:inline-block;'></span>");

        sb.append("ÉVOLUTION PLURIANNUELLE — ALLOCATIONS & AUTORISATIONS");

        sb.append("</div>");

        sb.append("<div style='font-size:13px;font-weight:600;")
          .append("background:#e0f2fe;color:#0369a1;")
          .append("padding:6px 12px;border-radius:20px;'>")
          .append("Pluriannuel")
          .append("</div>");

        sb.append("</div>");
    }

    // --------------------------------------------------------
    // SYNTHÈSE NARRATIVE
    // --------------------------------------------------------

    sb.append("<div style='background:linear-gradient(135deg,")
      .append("#ffffff,#f1f5f9);border:1px solid #e2e8f0;")
      .append("border-left:5px solid #3A6073;")
      .append("padding:18px 20px;margin-bottom:24px;")
      .append("border-radius:12px;'>");

    sb.append("<div style='display:flex;align-items:flex-start;gap:12px;'>");
    sb.append("<span style='font-size:22px;'>📈</span>");
    sb.append("<div style='font-size:13.5px;line-height:1.7;color:#334155;'>");

    sb.append("L'analyse pluriannuelle (<b>")
      .append(escapeHtml(premiereAnnee))
      .append(" → ")
      .append(escapeHtml(derniereAnnee))
      .append("</b>) met en perspective l'évolution conjointe des ")
      .append("<b>allocations</b> et des <b>coûts des projets</b> ")
      .append("sur <b>")
      .append(years.size())
      .append(" exercice(s) fiscal(aux)</b>. ");

    sb.append("Les allocations affichent une ");

    if (variationAlloc > 0) {

        sb.append("<b style='color:#16a34a;'>hausse de ")
          .append(String.format(Locale.US, "%.1f", pctVariationAlloc))
          .append("%</b>");

    } else if (variationAlloc < 0) {

        sb.append("<b style='color:#dc2626;'>baisse de ")
          .append(String.format(Locale.US, "%.1f", Math.abs(pctVariationAlloc)))
          .append("%</b>");

    } else {

        sb.append("<b>stabilité</b>");
    }

    sb.append(", tandis que les coûts des projets affichent une ");

    if (variationAut > 0) {

        sb.append("<b style='color:#16a34a;'>progression de ")
          .append(String.format(Locale.US, "%.1f", pctVariationAut))
          .append("%</b>");

    } else if (variationAut < 0) {

        sb.append("<b style='color:#dc2626;'>diminution de ")
          .append(String.format(Locale.US, "%.1f", Math.abs(pctVariationAut)))
          .append("%</b>");

    } else {

        sb.append("<b>stabilité</b>");
    }

    sb.append(".");

    sb.append("<br><span style='color:#64748b;font-size:12px;'>")
      .append("Les allocations proviennent des montants attribués ")
      .append("à chaque bailleur ; le coût d'un projet est la somme ")
      .append("des coûts de ses activités.")
      .append("</span>");

    sb.append("</div></div></div>");

    // --------------------------------------------------------
    // TABLEAU
    // --------------------------------------------------------

    sb.append("<div style='background:#ffffff;")
      .append("border:1px solid #e2e8f0;border-radius:12px;")
      .append("overflow:hidden;margin-bottom:24px;'>");

    sb.append("<div style='padding:16px 20px;font-weight:700;")
      .append("font-size:14px;color:#0f172a;")
      .append("border-bottom:1px solid #e2e8f0;'>")
      .append("Détail chiffré par exercice fiscal")
      .append("</div>");

    sb.append("<div style='overflow-x:auto;'>");

    sb.append("<table style='width:100%;min-width:650px;")
      .append("border-collapse:collapse;font-size:12px;text-align:left;'>");

    sb.append("<thead><tr style='background:#f8fafc;color:#475569;")
      .append("font-weight:600;border-bottom:1px solid #e2e8f0;'>");

    sb.append("<th style='padding:12px 16px;'>Année fiscale</th>");
    sb.append("<th style='padding:12px 16px;text-align:right;'>Allocations (HTG)</th>");
    sb.append("<th style='padding:12px 16px;text-align:right;'>Coûts projets (HTG)</th>");
    sb.append("<th style='padding:12px 16px;text-align:center;'>Évolution alloc.</th>");
    sb.append("<th style='padding:12px 16px;text-align:center;'>Évolution coûts</th>");

    sb.append("</tr></thead><tbody>");

    Double allocPrecedente = null;
    Double autPrecedente = null;

    boolean alternate = false;

    for (Map.Entry<String, AnneeAgregat> e : byYear.entrySet()) {

        String year = e.getKey();
        AnneeAgregat a = e.getValue();

        String evAlloc = "-";

        if (allocPrecedente != null && allocPrecedente != 0) {

            double varA = (
                    (a.allocation - allocPrecedente)
                    / Math.abs(allocPrecedente)
            ) * 100;

            evAlloc = formatEvolution(varA);
        }

        allocPrecedente = a.allocation;

        String evAut = "-";

        if (autPrecedente != null && autPrecedente != 0) {

            double varB = (
                    (a.autorisation - autPrecedente)
                    / Math.abs(autPrecedente)
            ) * 100;

            evAut = formatEvolution(varB);
        }

        autPrecedente = a.autorisation;

        String rowBg = alternate ? "#fafafa" : "#ffffff";

        sb.append("<tr style='background:")
          .append(rowBg)
          .append(";border-bottom:1px solid #f1f5f9;'>");

        sb.append("<td style='padding:12px 16px;font-weight:600;'>")
          .append(escapeHtml(year))
          .append("</td>");

        sb.append("<td style='padding:12px 16px;text-align:right;")
          .append("font-weight:700;color:#0f172a;'>")
          .append(DF.format(a.allocation))
          .append("</td>");

        sb.append("<td style='padding:12px 16px;text-align:right;")
          .append("font-weight:700;color:#2a9d8f;'>")
          .append(DF.format(a.autorisation))
          .append("</td>");

        sb.append("<td style='padding:12px 16px;text-align:center;'>")
          .append(evAlloc)
          .append("</td>");

        sb.append("<td style='padding:12px 16px;text-align:center;'>")
          .append(evAut)
          .append("</td>");

        sb.append("</tr>");

        alternate = !alternate;
    }
    sb.append("<tr style='background:#f1f5f9;font-weight:bold;")
      .append("border-top:2px solid #e2e8f0;'>");

    sb.append("<td style='padding:14px 16px;color:#0f172a;'>")
      .append("TOTAL GÉNÉRAL")
      .append("</td>");

    sb.append("<td style='padding:14px 16px;text-align:right;'>")
      .append(DF.format(totalAllocGlobal))
      .append("</td>");

    sb.append("<td style='padding:14px 16px;text-align:right;'>")
      .append(DF.format(totalAutGlobal))
      .append("</td>");
    sb.append("<td style='padding:14px 16px;'></td>");
    sb.append("<td style='padding:14px 16px;'></td>");
    sb.append("</tr></tbody></table></div></div>");
    sb.append(genererChartBarresHorizontalesEvolution(byYear));

    sb.append("</div>");

    return sb.toString();
}


    private static String formatEvolution(double variation) {

        if (variation > 0) {

            return "<span style='color:#16a34a;'>▲ +"
                    + String.format(Locale.US, "%.1f", variation)
                    + "%</span>";
        }

        if (variation < 0) {

            return "<span style='color:#dc2626;'>▼ "
                    + String.format(Locale.US, "%.1f", variation)
                    + "%</span>";
        }

        return "<span style='color:#64748b;'>— 0.0%</span>";
    }

    // ============================================================
    // EXTRACTION DE L'ANNÉE DE DÉBUT
    // ============================================================

    private static int extraireAnneeDebut(String exercice) {

        if (exercice == null || exercice.isBlank()) {
            return 0;
        }

        String trimmed = exercice.trim();

        try {

            int idx = trimmed.indexOf('-');

            String debut = idx > 0
                    ? trimmed.substring(0, idx).trim()
                    : trimmed;

            return Integer.parseInt(debut);

        } catch (NumberFormatException e) {

            LOGGER.warning("Année illisible : " + exercice);

            return 0;
        }
    }

    // ============================================================
    // GRAPHIQUE COMPARATIF
    // ============================================================

    private static String genererChartBarresHorizontalesEvolution(
            Map<String, AnneeAgregat> data) {

        if (data == null || data.isEmpty()) {
            return messageVide(
                    "Aucune donnée disponible pour le graphique."
            );
        }

        List<String> labels = new ArrayList<>(data.keySet());

        List<Double> valAlloc = new ArrayList<>();
        List<Double> valAut = new ArrayList<>();

        for (AnneeAgregat a : data.values()) {

            valAlloc.add(a.allocation);
            valAut.add(a.autorisation);
        }

        String canvasId = "chartEvolution_"
                + UUID.randomUUID().toString().replace("-", "_");

        int dynamicHeight = Math.min(
                800,
                Math.max(300, labels.size() * 65)
        );

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='background:#ffffff;")
          .append("border:1px solid #e2e8f0;border-radius:12px;")
          .append("padding:24px;'>");

        sb.append("<div style='font-weight:700;color:#0f172a;")
          .append("font-size:15px;margin-bottom:18px;'>")
          .append("📊 Diagramme comparatif pluriannuel : ")
          .append("Allocations vs Coûts des projets")
          .append("</div>");

        sb.append("<div style='font-size:12px;color:#4A5568;")
          .append("margin-bottom:18px;line-height:1.5;")
          .append("background:#f8fafc;padding:12px 16px;")
          .append("border-radius:8px;border:1px solid #e2e8f0;'>");

        sb.append("<b>Note de lecture :</b> Les allocations sont ")
          .append("comparées aux coûts des projets (somme des coûts ")
          .append("de leurs activités) pour chaque exercice fiscal.");

        sb.append("</div>");

        sb.append("<div style='position:relative;width:100%;")
          .append("max-width:900px;height:")
          .append(dynamicHeight)
          .append("px;margin:0 auto;'>");

        sb.append("<canvas id='")
          .append(canvasId)
          .append("'></canvas>");

        sb.append("</div>");

        sb.append("<script>");
        sb.append("(function(){");

        sb.append("function initEvolutionChart(){");

        sb.append("var el=document.getElementById('")
          .append(canvasId)
          .append("');");

        sb.append("if(!el){return;}");

        sb.append("if(typeof Chart==='undefined'){")
          .append("setTimeout(initEvolutionChart,300);return;}");

        sb.append("if(el.dataset.chartInitialized==='true'){return;}");

        sb.append("el.dataset.chartInitialized='true';");

        sb.append("var ctx=el.getContext('2d');");

        sb.append("new Chart(ctx,{");

        sb.append("type:'bar',");

        sb.append("data:{");

        sb.append("labels:")
          .append(toJsArray(labels))
          .append(",");

        sb.append("datasets:[");

        sb.append("{");

        sb.append("label:'Allocations (HTG)',");
        sb.append("data:")
          .append(toJsArrayDoubles(valAlloc))
          .append(",");

        sb.append("backgroundColor:'#3A6073',");
        sb.append("borderColor:'#264653',");
        sb.append("borderWidth:1,");
        sb.append("borderRadius:4");

        sb.append("},");

        sb.append("{");

        sb.append("label:'Coûts projets (HTG)',");
        sb.append("data:")
          .append(toJsArrayDoubles(valAut))
          .append(",");

        sb.append("backgroundColor:'#2a9d8f',");
        sb.append("borderColor:'#21867a',");
        sb.append("borderWidth:1,");
        sb.append("borderRadius:4");

        sb.append("}");

        sb.append("]");

        sb.append("},");

        sb.append("options:{");

        sb.append("indexAxis:'y',");
        sb.append("responsive:true,");
        sb.append("maintainAspectRatio:false,");

        sb.append("plugins:{");

        sb.append("legend:{");
        sb.append("position:'top',");
        sb.append("labels:{font:{size:12,weight:'500'},color:'#2D3748'}");
        sb.append("},");

        sb.append("tooltip:{");
        sb.append("backgroundColor:'rgba(15,23,42,0.9)',");
        sb.append("padding:12,");
        sb.append("cornerRadius:8,");

        sb.append("callbacks:{");

        sb.append("label:function(context){");

        sb.append("return ' '+context.dataset.label+' : HTG '+")
          .append("context.parsed.x.toLocaleString('en-US',")
          .append("{minimumFractionDigits:2,maximumFractionDigits:2});");

        sb.append("}");

        sb.append("}");

        sb.append("}");

        sb.append("},");

        sb.append("scales:{");

        sb.append("x:{");
        sb.append("beginAtZero:true,");
        sb.append("grid:{color:'#f1f5f9'},");
        sb.append("ticks:{");

        sb.append("callback:function(value){");

        sb.append("return value>=1e9?")
          .append("(value/1e9).toFixed(1)+' G':")
          .append("(value>=1e6?")
          .append("(value/1e6).toFixed(0)+' M':")
          .append("value.toLocaleString());");

        sb.append("},");

        sb.append("font:{size:11}");

        sb.append("}");

        sb.append("},");

        sb.append("y:{");
        sb.append("grid:{display:false},");
        sb.append("ticks:{font:{size:11,weight:'600'},color:'#2D3748'}");
        sb.append("}");

        sb.append("}");

        sb.append("}");

        sb.append("});");

        sb.append("}");

        sb.append("if(document.readyState==='complete'||")
          .append("document.readyState==='interactive'){");

        sb.append("setTimeout(initEvolutionChart,200);");

        sb.append("}else{");

        sb.append("window.addEventListener('load',function(){")
          .append("setTimeout(initEvolutionChart,300);});");

        sb.append("}");

        sb.append("})();");
        sb.append("</script>");

        sb.append("</div>");

        return sb.toString();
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

            Double v = values.get(i);

            sb.append(v == null || !Double.isFinite(v)
                    ? "0"
                    : v.toString());

            if (i < values.size() - 1) {
                sb.append(",");
            }
        }

        return sb.append("]").toString();
    }

    private static String escapeJs(String s) {

        if (s == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder(s.length());

        for (int i = 0; i < s.length(); i++) {

            char c = s.charAt(i);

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
    // UTILITAIRES HTML
    // ============================================================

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

    private static String messageVide(String message) {

        return "<div style='padding:20px;text-align:center;"
                + "color:#718096;background:#f8fafc;"
                + "border:1px dashed #cbd5e0;border-radius:8px;'>"
                + escapeHtml(message)
                + "</div>";
    }
}