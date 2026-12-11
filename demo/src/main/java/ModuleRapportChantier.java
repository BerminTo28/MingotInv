import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

public class ModuleRapportChantier {

    private static final Map<String, String> CHAPITRE_VERS_CHANTIER =
            new LinkedHashMap<>();

    static {
        CHAPITRE_VERS_CHANTIER.put("1", "La refondation territoriale");
        CHAPITRE_VERS_CHANTIER.put("2", "La refondation économique");
        CHAPITRE_VERS_CHANTIER.put("3", "La refondation sociale");
        CHAPITRE_VERS_CHANTIER.put("4", "La refondation institutionnelle");
    }

    private static String formatNombre(long valeur) {
        DecimalFormat df = new DecimalFormat(
                "#,##0.00",
                new DecimalFormatSymbols(Locale.US)
        );
        return df.format(valeur);
    }

    // ============================================================
    // AGRÉGAT PAR GRAND CHANTIER ET PAR BAILLEUR
    // ============================================================

    private static final class ChantierAgregat {

        long nbAlineas = 0;
        long totalAlloue = 0;
        long totalCout = 0;

        // Un projet ne compte qu'une fois dans cet agrégat.
        final Set<String> projetsDistincts = new HashSet<>();

        void ajouterInvestissement(Investissement inv) {

            if (inv == null) {
                return;
            }

            nbAlineas++;

            totalAlloue = Math.addExact(
                    totalAlloue,
                    inv.getTtAllocations()
            );

            String projetId = normaliser(inv.getProjetId());

            if (!projetId.isEmpty()) {
                projetsDistincts.add(projetId);
            }
        }

        void ajouterCoutProjet(long cout) {
            totalCout = Math.addExact(totalCout, cout);
        }
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================

    private static String normaliser(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

  private static String determinerBailleur(Investissement inv) {

        if (inv == null || inv.getBailleursMontants() == null || inv.getBailleursMontants().isEmpty()) {
            return "Bailleur non spécifié";
        }

        List<String> sigles = new ArrayList<>();
        for (BailleurMontant bm : inv.getBailleursMontants()) {
            if (bm.getSigleBailleur() != null && !bm.getSigleBailleur().isBlank()) {
                String sigle = normaliser(bm.getSigleBailleur());
                if (!sigle.isEmpty()) {
                    sigles.add(sigle);
                }
            }
        }

        return sigles.isEmpty()
                ? "Bailleur non spécifié"
                : String.join(", ", sigles);
    }

    private static String determinerGrandChantier(Investissement inv) {

        if (inv == null) {
            return "Non spécifié";
        }

        String projetId = normaliser(inv.getProjetId());

        if (projetId.isEmpty()) {
            return "Non spécifié";
        }

        String premierDigit = projetId.substring(0, 1);

        return CHAPITRE_VERS_CHANTIER.getOrDefault(
                premierDigit,
                "Autre chantier"
        );
    }

    private static String messageVide(String message) {

        return "<div style='padding:20px;text-align:center;"
                + "color:#718096;background:#f8fafc;"
                + "border:1px dashed #cbd5e0;border-radius:8px;'>"
                + escapeHtml(message)
                + "</div>";
    }

    // ============================================================
    // CALCUL DU COÛT RÉEL D'UN PROJET À PARTIR DES ACTIVITÉS
    // ============================================================

    /**
     * Calcule le coût réel d'un projet en sommant les montants
     * de ses activités via ActiviteData.
     *
     * @param activiteData  DAO des activités (ne doit pas être null)
     * @param projetId      identifiant du projet
     * @return le montant total, ou 0 si projetId invalide
     */
    private static long coutProjetDepuisActivites(
            ActiviteData activiteData,
            String projetId) {

        if (activiteData == null) {
            return 0L;
        }

        String id = normaliser(projetId);

        if (id.isEmpty()) {
            return 0L;
        }

        try {
            return activiteData.calculerMontantTotal(id);
        } catch (Exception e) {
            // On ne casse pas le rapport pour une erreur ponctuelle.
            return 0L;
        }
    }

    // ============================================================
    // MÉTHODES PUBLIQUES : COMPATIBILITÉ
    // ============================================================

    public static String buildTable(List<Investissement> data) {
        return buildTable(
                data,
                (ActiviteData) null,
                true
        );
    }

    public static String buildTable(
            List<Investissement> data,
            boolean afficherTitre) {

        return buildTable(
                data,
                (ActiviteData) null,
                afficherTitre
        );
    }

    public static String buildTable(
            List<Investissement> data,
            ActiviteData activiteData) {

        return buildTable(data, activiteData, true);
    }

    // ============================================================
    // MÉTHODE PRINCIPALE
    // ============================================================

    public static String buildTable(
            List<Investissement> data,
            ActiviteData activiteData,
            boolean afficherTitre) {

        if (data == null || data.isEmpty()) {
            return messageVide(
                    "Aucune donnée disponible pour les critères sélectionnés."
            );
        }

        /*
         * Structure :
         *
         * Grand chantier
         *      |
         *      +---- Bailleur A
         *      |         |
         *      |         +---- Projets distincts
         *      |
         *      +---- Bailleur B
         */

        Map<String, Map<String, ChantierAgregat>> donnees =
                new TreeMap<>();

        /*
         * Cette collection garantit qu'un projet n'est comptabilisé
         * qu'une fois par bailleur et par grand chantier.
         *
         * Format de la clé : bailleurId + "::" + projetId
         */

        Set<String> projetsDejaComptabilises = new HashSet<>();

        // --------------------------------------------------------
        // 1. REGROUPEMENT PAR GRAND CHANTIER ET BAILLEUR
        // --------------------------------------------------------

        for (Investissement inv : data) {

            if (inv == null) {
                continue;
            }

            String projetId = normaliser(inv.getProjetId());
            String bailleurId = determinerBailleur(inv);
            String chantier = determinerGrandChantier(inv);

            Map<String, ChantierAgregat> parBailleur =
                    donnees.computeIfAbsent(
                            chantier,
                            k -> new TreeMap<>()
                    );

            ChantierAgregat agregat = parBailleur.computeIfAbsent(
                    bailleurId,
                    k -> new ChantierAgregat()
            );

            /*
             * Un investissement sans identifiant de projet
             * ne peut pas être dédoublonné.
             */
            String cleUnique;

            if (projetId.isEmpty()) {

                cleUnique = "SANS_PROJET:"
                        + bailleurId
                        + ":"
                        + UUID.randomUUID();

            } else {

                cleUnique = bailleurId + "::" + projetId;
            }

            /*
             * IMPORTANT :
             * Si le projet est déjà enregistré pour ce bailleur,
             * on ignore la ligne supplémentaire.
             */
            if (!projetsDejaComptabilises.add(cleUnique)) {
                continue;
            }

            agregat.ajouterInvestissement(inv);
        }

        if (donnees.isEmpty()) {
            return messageVide(
                    "Aucun grand chantier exploitable dans les données."
            );
        }

        // --------------------------------------------------------
        // 2. CALCUL DES COÛTS DES PROJETS (via ActiviteData)
        // --------------------------------------------------------

        for (Map<String, ChantierAgregat> parBailleur
                : donnees.values()) {

            for (ChantierAgregat agregat : parBailleur.values()) {

                for (String projetId : agregat.projetsDistincts) {

                    long cout = coutProjetDepuisActivites(
                            activiteData,
                            projetId
                    );

                    agregat.ajouterCoutProjet(cout);
                }
            }
        }

        // --------------------------------------------------------
        // 3. CALCUL DES TOTAUX PAR GRAND CHANTIER
        // --------------------------------------------------------

        Map<String, ChantierAgregat> totauxChantiers =
                new TreeMap<>();

        long totalAlloueGlobal = 0;
        long totalCoutGlobal = 0;
        long totalAlineasGlobal = 0;

        Set<String> projetsGlobaux = new HashSet<>();
        Set<String> couplesProjetBailleur = new HashSet<>();

        for (Map.Entry<String, Map<String, ChantierAgregat>> chantierEntry
                : donnees.entrySet()) {

            ChantierAgregat totalChantier = new ChantierAgregat();

            for (Map.Entry<String, ChantierAgregat> bailleurEntry
                    : chantierEntry.getValue().entrySet()) {

                String bailleurId = bailleurEntry.getKey();
                ChantierAgregat agregat = bailleurEntry.getValue();

                totalChantier.totalAlloue = Math.addExact(
                        totalChantier.totalAlloue,
                        agregat.totalAlloue
                );

                totalChantier.totalCout = Math.addExact(
                        totalChantier.totalCout,
                        agregat.totalCout
                );

                totalChantier.nbAlineas = Math.addExact(
                        totalChantier.nbAlineas,
                        agregat.nbAlineas
                );

                for (String projetId : agregat.projetsDistincts) {

                    totalChantier.projetsDistincts.add(projetId);

                    couplesProjetBailleur.add(
                            bailleurId + "::" + projetId
                    );
                }
            }

            totauxChantiers.put(
                    chantierEntry.getKey(),
                    totalChantier
            );

            totalAlloueGlobal = Math.addExact(
                    totalAlloueGlobal,
                    totalChantier.totalAlloue
            );

            totalCoutGlobal = Math.addExact(
                    totalCoutGlobal,
                    totalChantier.totalCout
            );

            totalAlineasGlobal = Math.addExact(
                    totalAlineasGlobal,
                    totalChantier.nbAlineas
            );

            projetsGlobaux.addAll(
                    totalChantier.projetsDistincts
            );
        }

        // --------------------------------------------------------
        // 4. IDENTIFICATION DU GRAND CHANTIER DOMINANT
        // --------------------------------------------------------

        String dominant = totauxChantiers.entrySet()
                .stream()
                .max((a, b) -> Long.compare(
                        a.getValue().totalAlloue,
                        b.getValue().totalAlloue
                ))
                .map(Map.Entry::getKey)
                .orElse("Non défini");

        ChantierAgregat dom = totauxChantiers.get(dominant);

        double pctDominant = totalAlloueGlobal > 0
                ? dom.totalAlloue * 100.0 / totalAlloueGlobal
                : 0;

        // --------------------------------------------------------
        // 5. CONSTRUCTION HTML
        // --------------------------------------------------------

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='margin-top:30px;")
          .append("font-family:Inter,system-ui,sans-serif;")
          .append("color:#1e293b;background:#f8fafc;")
          .append("padding:24px;border-radius:16px;'>");

        // --------------------------------------------------------
        // EN-TÊTE
        // --------------------------------------------------------

        if (afficherTitre) {

            sb.append("<div style='display:flex;align-items:center;")
              .append("justify-content:space-between;margin-bottom:24px;")
              .append("border-bottom:2px solid #e2e8f0;")
              .append("padding-bottom:12px;'>");

            sb.append("<div style='font-size:18px;font-weight:800;")
              .append("color:#0f172a;display:flex;")
              .append("align-items:center;gap:10px;'>")
              .append("<span style='background:#D32F2F;width:8px;")
              .append("height:24px;border-radius:4px;")
              .append("display:inline-block;'></span>")
              .append("SYNTHÈSE PAR GRAND CHANTIER ET BAILLEUR (PSDH)")
              .append("</div>");

            sb.append("<div style='font-size:13px;font-weight:600;")
              .append("background:#e0f2fe;color:#0369a1;")
              .append("padding:6px 12px;border-radius:20px;'>")
              .append("Analyse financière")
              .append("</div>");

            sb.append("</div>");
        }

        // --------------------------------------------------------
        // INDICATEURS DE SYNTHÈSE
        // --------------------------------------------------------

        sb.append("<div style='background:linear-gradient(135deg,")
          .append("#ffffff,#f1f5f9);border:1px solid #e2e8f0;")
          .append("border-left:5px solid #3A6073;")
          .append("padding:18px 20px;margin-bottom:24px;")
          .append("border-radius:12px;'>");

        sb.append("<div style='display:flex;align-items:flex-start;")
          .append("gap:12px;'>");

        sb.append("<span style='font-size:22px;'>🏗️</span>");

        sb.append("<div style='font-size:13.5px;line-height:1.8;")
          .append("color:#334155;'>");

        sb.append("L'analyse couvre <b>")
          .append(totauxChantiers.size())
          .append(" grand(s) chantier(s)</b>, ")
          .append("<b>")
          .append(couplesProjetBailleur.size())
          .append(" association(s) projet-bailleur</b> et ")
          .append("<b>")
          .append(totalAlineasGlobal)
          .append(" alinéa(s)</b>, pour un montant global alloué de <b>")
          .append(formatNombre(totalAlloueGlobal))
          .append(" HTG</b>.");

        sb.append("<br>Le grand chantier dominant est <b>")
          .append(escapeHtml(dominant))
          .append("</b>, avec <b>")
          .append(String.format(Locale.US, "%.1f", pctDominant))
          .append("%</b> du total alloué, soit <b>")
          .append(formatNombre(dom.totalAlloue))
          .append(" HTG</b>.");

        if (pctDominant > 50) {
            sb.append(" Cette concentration traduit une forte priorisation financière sur cet axe.");
        } else {
            sb.append(" La répartition financière est relativement diversifiée entre les grands chantiers.");
        }

        sb.append("</div></div></div>");

        // --------------------------------------------------------
        // TABLEAU DÉTAILLÉ
        // --------------------------------------------------------

        sb.append("<div style='background:#ffffff;")
          .append("border:1px solid #e2e8f0;border-radius:12px;")
          .append("overflow:hidden;margin-bottom:24px;'>");

        sb.append("<div style='padding:16px 20px;font-weight:700;")
          .append("font-size:14px;color:#0f172a;")
          .append("border-bottom:1px solid #e2e8f0;'>")
          .append("Détail financier par grand chantier et par bailleur")
          .append("</div>");

        sb.append("<div style='overflow-x:auto;'>");

        sb.append("<table style='width:100%;min-width:850px;")
          .append("border-collapse:collapse;font-size:12px;")
          .append("text-align:left;'>");

        sb.append("<thead><tr style='background:#f8fafc;")
          .append("color:#475569;font-weight:600;")
          .append("border-bottom:1px solid #e2e8f0;'>");

        sb.append("<th style='padding:12px 16px;'>Grand chantier</th>");
        sb.append("<th style='padding:12px 16px;'>Bailleur</th>");
        sb.append("<th style='padding:12px 16px;text-align:center;'>Projets</th>");
        sb.append("<th style='padding:12px 16px;text-align:center;'>Alinéas</th>");
        sb.append("<th style='padding:12px 16px;text-align:right;'>Alloué (HTG)</th>");
        sb.append("<th style='padding:12px 16px;text-align:right;'>Coût projet (HTG)</th>");
        sb.append("<th style='padding:12px 16px;text-align:center;'>Part (%)</th>");

        sb.append("</tr></thead><tbody>");

        boolean alternate = false;

        // --------------------------------------------------------
        // LIGNES PAR CHANTIER ET BAILLEUR
        // --------------------------------------------------------

        for (Map.Entry<String, Map<String, ChantierAgregat>> chantierEntry
                : donnees.entrySet()) {

            String chantier = chantierEntry.getKey();

            for (Map.Entry<String, ChantierAgregat> bailleurEntry
                    : chantierEntry.getValue().entrySet()) {

                String bailleur = bailleurEntry.getKey();
                ChantierAgregat agregat = bailleurEntry.getValue();

                double part = totalAlloueGlobal > 0
                        ? agregat.totalAlloue * 100.0 / totalAlloueGlobal
                        : 0;

                String rowBg = alternate ? "#fafafa" : "#ffffff";

                sb.append("<tr style='background:")
                  .append(rowBg)
                  .append(";border-bottom:1px solid #f1f5f9;'>");

                sb.append("<td style='padding:12px 16px;")
                  .append("font-weight:600;color:#1e293b;'>")
                  .append(escapeHtml(chantier))
                  .append("</td>");

                sb.append("<td style='padding:12px 16px;'>")
                  .append(escapeHtml(bailleur))
                  .append("</td>");

                sb.append("<td style='padding:12px 16px;text-align:center;'>")
                  .append(agregat.projetsDistincts.size())
                  .append("</td>");

                sb.append("<td style='padding:12px 16px;text-align:center;'>")
                  .append(agregat.nbAlineas)
                  .append("</td>");

                sb.append("<td style='padding:12px 16px;text-align:right;")
                  .append("font-weight:700;color:#0f172a;'>")
                  .append(formatNombre(agregat.totalAlloue))
                  .append("</td>");

                sb.append("<td style='padding:12px 16px;text-align:right;'>")
                  .append(formatNombre(agregat.totalCout))
                  .append("</td>");

                sb.append("<td style='padding:12px 16px;text-align:center;'>")
                  .append("<span style='background:#f1f5f9;")
                  .append("padding:4px 8px;border-radius:6px;")
                  .append("font-weight:600;'>")
                  .append(String.format(Locale.US, "%.1f%%", part))
                  .append("</span></td>");

                sb.append("</tr>");

                alternate = !alternate;
            }

            // ----------------------------------------------------
            // SOUS-TOTAL DU GRAND CHANTIER
            // ----------------------------------------------------

            ChantierAgregat total = totauxChantiers.get(chantier);

            double partChantier = totalAlloueGlobal > 0
                    ? total.totalAlloue * 100.0 / totalAlloueGlobal
                    : 0;

            sb.append("<tr style='background:#eef2f7;")
              .append("font-weight:700;border-bottom:2px solid #cbd5e1;'>");

            sb.append("<td style='padding:12px 16px;' colspan='2'>")
              .append("SOUS-TOTAL : ")
              .append(escapeHtml(chantier))
              .append("</td>");

            sb.append("<td style='padding:12px 16px;text-align:center;'>")
              .append(total.projetsDistincts.size())
              .append("</td>");

            sb.append("<td style='padding:12px 16px;text-align:center;'>")
              .append(total.nbAlineas)
              .append("</td>");

            sb.append("<td style='padding:12px 16px;text-align:right;'>")
              .append(formatNombre(total.totalAlloue))
              .append("</td>");

            sb.append("<td style='padding:12px 16px;text-align:right;'>")
              .append(formatNombre(total.totalCout))
              .append("</td>");

            sb.append("<td style='padding:12px 16px;text-align:center;'>")
              .append(String.format(Locale.US, "%.1f%%", partChantier))
              .append("</td>");

            sb.append("</tr>");
        }

        // --------------------------------------------------------
        // TOTAL GÉNÉRAL
        // --------------------------------------------------------

        sb.append("<tr style='background:#dbeafe;")
          .append("font-weight:bold;border-top:2px solid #94a3b8;'>");

        sb.append("<td style='padding:14px 16px;' colspan='2'>")
          .append("TOTAL GÉNÉRAL")
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:center;'>")
          .append(couplesProjetBailleur.size())
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:center;'>")
          .append(totalAlineasGlobal)
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:right;'>")
          .append(formatNombre(totalAlloueGlobal))
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:right;'>")
          .append(formatNombre(totalCoutGlobal))
          .append("</td>");

        sb.append("<td style='padding:14px 16px;text-align:center;'>")
          .append("100.0%")
          .append("</td>");

        sb.append("</tr></tbody></table></div></div>");

        // --------------------------------------------------------
        // GRAPHIQUE GLOBAL PAR GRAND CHANTIER
        // --------------------------------------------------------

        sb.append(genererBarChart(
                totauxChantiers,
                totalAlloueGlobal
        ));

        sb.append("</div>");

        return sb.toString();
    }

    // ============================================================
    // GRAPHIQUE
    // ============================================================

    private static String genererBarChart(
            Map<String, ChantierAgregat> data,
            long totalGlobal) {

        if (data == null || data.isEmpty()) {
            return messageVide("Aucune donnée disponible pour le graphique.");
        }

        String[] palette = {
            "#3498DB", "#E63946", "#2ECC71", "#F39C12",
            "#9B59B6", "#1ABC9C", "#E67E22", "#2980B9",
            "#C0392B", "#27AE60"
        };

        List<String> labels = new ArrayList<>();
        List<Long> valeurs = new ArrayList<>();
        List<String> colors = new ArrayList<>();

        int index = 0;

        for (Map.Entry<String, ChantierAgregat> entry : data.entrySet()) {

            labels.add(entry.getKey());
            valeurs.add(entry.getValue().totalAlloue);
            colors.add(palette[index % palette.length]);

            index++;
        }

        String canvasId = "chartChantier_"
                + UUID.randomUUID().toString().replace("-", "_");

        StringBuilder sb = new StringBuilder();

        sb.append("<div style='background:#ffffff;")
          .append("border:1px solid #e2e8f0;border-radius:12px;")
          .append("padding:24px;'>");

        sb.append("<div style='font-weight:700;color:#0f172a;")
          .append("font-size:15px;margin-bottom:18px;'>")
          .append("📊 Répartition des allocations par grand chantier")
          .append("</div>");

        sb.append("<div style='position:relative;width:100%;height:420px;'>")
          .append("<canvas id='")
          .append(canvasId)
          .append("'></canvas></div>");

        sb.append("<script>");
        sb.append("(function(){");

        sb.append("function init(){");

        sb.append("var el=document.getElementById('")
          .append(canvasId)
          .append("');");

        sb.append("if(!el){return;}");

        sb.append("if(typeof Chart==='undefined'){")
          .append("setTimeout(init,300);return;}");

        sb.append("if(el.dataset.chartInitialized==='true'){return;}");
        sb.append("el.dataset.chartInitialized='true';");

        sb.append("var totalGlobal=").append(totalGlobal).append(";");

        sb.append("new Chart(el.getContext('2d'),{");

        sb.append("type:'bar',");

        sb.append("data:{");
        sb.append("labels:").append(toJsArray(labels)).append(",");
        sb.append("datasets:[{");
        sb.append("label:'Alloué (HTG)',");
        sb.append("data:").append(toJsArrayLongs(valeurs)).append(",");
        sb.append("backgroundColor:").append(toJsArray(colors)).append(",");
        sb.append("borderRadius:6,");
        sb.append("maxBarThickness:60");
        sb.append("}]");
        sb.append("},");

        sb.append("options:{");
        sb.append("responsive:true,maintainAspectRatio:false,");

        sb.append("plugins:{");
        sb.append("legend:{display:false},");
        sb.append("tooltip:{callbacks:{");
        sb.append("label:function(c){");
        sb.append("var v=c.parsed.y;");
        sb.append("var p=totalGlobal>0?((v/totalGlobal)*100).toFixed(1):0;");
        sb.append("return ' HTG '+v.toLocaleString('en-US',")
          .append("{minimumFractionDigits:2,maximumFractionDigits:2})")
          .append("+' ('+p+'%)';");
        sb.append("}");
        sb.append("}}},");

        sb.append("scales:{");
        sb.append("x:{grid:{display:false},");
        sb.append("ticks:{maxRotation:45,minRotation:30}},");
        sb.append("y:{beginAtZero:true,grid:{color:'#f1f5f9'},");
        sb.append("ticks:{callback:function(v){");
        sb.append("return v>=1e9?(v/1e9).toFixed(1)+' G':")
          .append("(v>=1e6?(v/1e6).toFixed(0)+' M':v);");
        sb.append("}}}");
        sb.append("}");

        sb.append("}");
        sb.append("});");
        sb.append("}");

        sb.append("if(document.readyState==='complete'||")
          .append("document.readyState==='interactive'){");
        sb.append("setTimeout(init,200);");
        sb.append("}else{");
        sb.append("window.addEventListener('load',function(){")
          .append("setTimeout(init,300);});");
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

    private static String toJsArrayLongs(List<Long> values) {

        StringBuilder sb = new StringBuilder("[");

        for (int i = 0; i < values.size(); i++) {

            sb.append(values.get(i) == null
                    ? "0"
                    : values.get(i).toString());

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

        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("<", "\\u003C")
                .replace(">", "\\u003E")
                .replace("&", "\\u0026");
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
}