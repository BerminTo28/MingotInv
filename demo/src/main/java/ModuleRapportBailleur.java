import java.text.NumberFormat;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class ModuleRapportBailleur {

    private static final Logger LOGGER =
            Logger.getLogger(ModuleRapportBailleur.class.getName());
    public static String buildTable(List<Investissement> data) {
        return buildTable(data, (ActiviteData) null);
    }

   
public static String buildTable(
        List<Investissement> data,
        ActiviteData activiteData) {

    if (data == null || data.isEmpty()) {
        return "<div class='empty-report'>"
                + "Aucune donnée à afficher pour la synthèse par bailleur."
                + "</div>";
    }
    Map<String, Long> couts = chargerCouts(data, activiteData);
    Map<String, BailleurAgg> aggregats = new TreeMap<>();
    Set<String> projetsGlobaux = new HashSet<>();
    for (Investissement inv : data) {

        if (inv == null) {
            continue;
        }

        String projetId = safe(inv.getProjetId());

        if (!projetId.isEmpty()) {
            projetsGlobaux.add(projetId);
        }

        List<BailleurMontant> bailleurs = inv.getBailleursMontants();

        if (bailleurs == null || bailleurs.isEmpty()) {
            BailleurAgg agg = aggregats.computeIfAbsent(
                    "(Non renseigné)",
                    k -> new BailleurAgg()
            );

            agg.nbAlineas++;
            agg.totalAllocations += inv.getTtAllocations();

            if (!projetId.isEmpty() && agg.projetIds.add(projetId)) {
                agg.totalCoutProjet += couts.getOrDefault(projetId, 0L);
            }

            continue;
        }

        for (BailleurMontant bm : bailleurs) {
            if (bm == null) {
                continue;
            }
            String bailleur = safe(bm.getSigleBailleur());
            if (bailleur.isEmpty()) {
                bailleur = "(Non renseigné)";
            }
            BailleurAgg agg = aggregats.computeIfAbsent(
                    bailleur,
                    k -> new BailleurAgg()
            );
            agg.nbAlineas++;
            agg.totalAllocations += bm.getMontant();
            if (!projetId.isEmpty() && agg.projetIds.add(projetId)) {
                agg.totalCoutProjet += couts.getOrDefault(projetId, 0L);
            }
        }
    }
    long totalCoutGlobal = projetsGlobaux.stream()
            .mapToLong(pid -> couts.getOrDefault(pid, 0L))
            .sum();

    long totalAllocGlobal = aggregats.values().stream()
            .mapToLong(a -> a.totalAllocations)
            .sum();
    long totalProjetsGlobal = projetsGlobaux.size();
    long totalAlineasGlobal = data.stream()
            .filter(Objects::nonNull)
            .count();
    StringBuilder sb = new StringBuilder(8192);

    sb.append("<table class='rapport-table bailleur-table'>");

    sb.append("<thead><tr>");
    sb.append("<th style='width:28%;'>Bailleur</th>");
    sb.append("<th style='width:10%;'>Nb projets</th>");
    sb.append("<th style='width:10%;'>Nb alinéas</th>");
    sb.append("<th style='width:15%;'>Total Alloué (HTG)</th>");
    sb.append("<th style='width:15%;'>Coût Projet (HTG)</th>");
    sb.append("<th style='width:12%;'>Part (%)</th>");
    sb.append("<th style='width:10%;'>Écart</th>");
    sb.append("</tr></thead><tbody>");
    List<Map.Entry<String, BailleurAgg>> sorted =
            aggregats.entrySet().stream()
                    .sorted((a, b) -> {

                        int comparaison = Long.compare(
                                b.getValue().totalCoutProjet,
                                a.getValue().totalCoutProjet
                        );
                        if (comparaison != 0) {
                            return comparaison;
                        }

                        return a.getKey().compareToIgnoreCase(b.getKey());
                    })
                    .collect(Collectors.toList());

    // =====================================================
    // AFFICHAGE DES BAILLEURS
    // =====================================================

    for (Map.Entry<String, BailleurAgg> entry : sorted) {

        String bailleur = entry.getKey();
        BailleurAgg agg = entry.getValue();

        double part = totalCoutGlobal > 0
                ? agg.totalCoutProjet * 100.0 / totalCoutGlobal
                : 0.0;

        long ecart = agg.totalCoutProjet - agg.totalAllocations;

        String ecartClass = ecart >= 0
                ? "ecart-positif"
                : "ecart-negatif";

        sb.append("<tr>");

        sb.append("<td class='td-left'><b>")
                .append(esc(bailleur))
                .append("</b></td>");

        sb.append("<td class='td-center'>")
                .append(agg.projetIds.size())
                .append("</td>");

        sb.append("<td class='td-center'>")
                .append(agg.nbAlineas)
                .append("</td>");

        sb.append("<td class='td-right'>")
                .append(fmtMoney(agg.totalAllocations))
                .append("</td>");

        sb.append("<td class='td-right'>")
                .append(fmtMoney(agg.totalCoutProjet))
                .append("</td>");

        sb.append("<td class='td-center'>")
                .append(fmtPct(part))
                .append("</td>");

        sb.append("<td class='td-right ")
                .append(ecartClass)
                .append("'>")
                .append(fmtMoney(ecart))
                .append("</td>");

        sb.append("</tr>");
    }

    // =====================================================
    // TOTAL GÉNÉRAL
    // =====================================================

    long ecartGlobal = totalCoutGlobal - totalAllocGlobal;

    String ecartGlobalClass = ecartGlobal >= 0
            ? "ecart-positif"
            : "ecart-negatif";

    sb.append("<tr class='total-row'>");

    sb.append("<td class='td-left'><b>TOTAL GÉNÉRAL</b></td>");

    sb.append("<td class='td-center'><b>")
            .append(totalProjetsGlobal)
            .append("</b></td>");

    sb.append("<td class='td-center'><b>")
            .append(totalAlineasGlobal)
            .append("</b></td>");

    sb.append("<td class='td-right'><b>")
            .append(fmtMoney(totalAllocGlobal))
            .append("</b></td>");

    sb.append("<td class='td-right'><b>")
            .append(fmtMoney(totalCoutGlobal))
            .append("</b></td>");

    sb.append("<td class='td-center'><b>")
            .append(fmtPct(totalCoutGlobal > 0 ? 100.0 : 0.0))
            .append("</b></td>");

    sb.append("<td class='td-right ")
            .append(ecartGlobalClass)
            .append("'><b>")
            .append(fmtMoney(ecartGlobal))
            .append("</b></td>");

    sb.append("</tr>");

    sb.append("</tbody></table>");

    sb.append("<div class='rapport-note'>");

    sb.append("Répartition des investissements par bailleur. ");

    sb.append("Le coût de chaque projet est calculé à partir de ses "
            + "activités et n'est compté qu'une seule fois par bailleur. ");

    sb.append("La colonne <b>Part (%)</b> représente le coût des projets "
            + "du bailleur rapporté au coût total des projets distincts. ");

    sb.append("Un projet cofinancé apparaît chez chacun de ses bailleurs ; "
            + "la somme des parts peut donc dépasser 100 %. ");

    sb.append("La colonne <b>Écart</b> correspond à : "
            + "Coût projet - Total alloué.");

    sb.append("</div>");

    return sb.toString();
}

    private static Map<String, Long> chargerCouts(
            List<Investissement> data,
            ActiviteData activiteData) {

        Map<String, Long> map = new HashMap<>();

        if (data == null || data.isEmpty()) {
            return map;
        }

        ActiviteData ad = activiteData;

        if (ad == null) {
            try {
                ad = new ActiviteData();
            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "ActiviteData indisponible : les coûts "
                                + "projet seront à 0.", e);
                return map;
            }
        }

        Set<String> projetsVus = new HashSet<>();

        for (Investissement inv : data) {

            if (inv == null) {
                continue;
            }

            String projetId = safe(inv.getProjetId());

            if (projetId.isEmpty()) {
                continue;
            }

            if (!projetsVus.add(projetId)) {
                continue;
            }

            try {
                long cout = ad.calculerMontantTotal(projetId);
                map.put(projetId, cout);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "Impossible de calculer le coût du projet "
                                + projetId, e);
                map.put(projetId, 0L);
            }
        }

        return map;
    }

    private static final class BailleurAgg {
        long nbAlineas = 0;
        long totalAllocations = 0L;
        long totalCoutProjet = 0L;
        final Set<String> projetIds = new TreeSet<>();
    }



    private static String fmtMoney(long valeur) {

        NumberFormat format = NumberFormat.getInstance(Locale.US);

        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        format.setGroupingUsed(true);

        return format.format((double) valeur);
    }

    private static String fmtPct(double valeur) {

        NumberFormat format = NumberFormat.getInstance(Locale.US);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        format.setGroupingUsed(true);
        return format.format(valeur);
    }


    private static String safe(String valeur) {

        return valeur == null ? "" : valeur.trim();
    }

    private static String esc(String valeur) {

        if (valeur == null) {
            return "";
        }

        return valeur.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private ModuleRapportBailleur() {
       
    }
}