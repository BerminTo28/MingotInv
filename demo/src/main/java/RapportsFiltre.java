import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public final class RapportsFiltre {

    private static final Logger LOGGER = Logger.getLogger(RapportsFiltre.class.getName());

    private RapportsFiltre() {}

    public static String[] normaliser(String[] valeurs) {
        if (valeurs == null || valeurs.length == 0) return null;
        List<String> propres = new ArrayList<>();
        for (String v : valeurs) {
            if (v == null) continue;
            String t = v.trim();
            if (t.isEmpty()) continue;
            if (!propres.contains(t)) propres.add(t);
        }
        return propres.isEmpty() ? null : propres.toArray(new String[0]);
    }

    public static String normaliserValeur(String s) {
        if (s == null) return "";
        return s.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-/_.]", "");
    }

    public static List<Investissement> filtrer(List<Investissement> allData,
                                               String[] annees, String[] bailleurs, String[] pouvoirs,
                                               String[] secteurs, String[] ministeres, String[] chapitres,
                                               String[] programmes, String[] departements,
                                               boolean formulaireSoumis) {
        if (allData == null) return new ArrayList<>();

        return allData.stream().filter(inv -> {
            if (inv == null) return false;

            boolean matchAnnee       = matchCritereStrict(annees,       safe(inv.getExerciceFiscal()), formulaireSoumis);
            boolean matchBailleur    = matchBailleurMulti(bailleurs, inv);
            boolean matchPouvoir     = matchCriterePermissif(pouvoirs,  safe(Constantes.getPouvoirLibelle(inv.getPouvoir())));
            boolean matchSecteur     = matchCriterePermissif(secteurs,  safe(Constantes.getSecteurLibelle(inv.getSecteur())));
            boolean matchMinistere   = matchCriterePermissif(ministeres,safe(Constantes.getSigleFromCode(String.format("%04d", inv.getEntite()))));
            boolean matchChapitre    = matchCriterePermissif(chapitres, safe(Constantes.getChapitreCode(inv.getProjetId())));
            boolean matchProgramme   = matchCriterePermissif(programmes,safe(Constantes.getProgrammeCode(inv.getProjetId())));
            boolean matchDepartement = matchCriterePermissif(departements, safe(
                    Constantes.getDepartementLibelle(Constantes.normalizeDepartmentCode(inv.getDepartement()))));

            return matchAnnee && matchBailleur && matchPouvoir && matchSecteur
                    && matchMinistere && matchChapitre && matchProgramme && matchDepartement;
        }).collect(Collectors.toList());
    }

    // ============================================================
    // MULTI-BAILLEURS
    // ============================================================

    /**
     * Vrai si le filtre bailleur est vide, ou si AU MOINS UN des bailleurs
     * de l'investissement correspond à l'un des sigles sélectionnés.
     *
     * L'investissement peut porter N bailleurs (liste {@code bailleursMontants}).
     * On ne se rabat sur le champ legacy {@code getBailleur()} que si la liste
     * est absente — ce qui ne devrait arriver que pour des objets construits
     * hors base (tests, imports anciens).
     */
   private static boolean matchBailleurMulti(
        String[] selections,
        Investissement inv) {

    if (inv == null) return false;

    // Aucun filtre : tous les investissements passent
    if (selections == null || selections.length == 0) {
        return true;
    }

    List<BailleurMontant> liste = inv.getBailleursMontants();

    // Aucun bailleur enregistré : ne correspond à aucune sélection
    if (liste == null || liste.isEmpty()) {
        return false;
    }

    for (BailleurMontant bm : liste) {

        if (bm == null) continue;

        String sigle = bm.getSigleBailleur();

        if (sigle == null || sigle.isBlank()) continue;

        if (matchValeur(selections, sigle.trim())) {
            return true;
        }
    }

    return false;
}


    private static boolean matchCritereStrict(String[] selections, String valeur, boolean formulaireSoumis) {
        if (selections == null || selections.length == 0) return !formulaireSoumis;
        return matchValeur(selections, valeur);
    }

    private static boolean matchCriterePermissif(String[] selections, String valeur) {
        if (selections == null || selections.length == 0) return true;
        return matchValeur(selections, valeur);
    }

    private static boolean matchValeur(String[] selections, String valeur) {
        if (valeur == null || valeur.isEmpty()) return false;
        String valeurNorm = normaliserValeur(valeur);
        if (valeurNorm.isEmpty()) return false;
        for (String s : selections) {
            if (s == null) continue;
            if (normaliserValeur(s).equals(valeurNorm)) return true;
        }
        return false;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    // ============================================================
    // DEBUG
    // ============================================================

    public static void logDebugExercices(List<Investissement> allData, String[] selectedAnnees) {
        LOGGER.info(() -> "DEBUG - Filtre années actif : " + Arrays.toString(selectedAnnees));
        long distincts = allData.stream()
                .map(Investissement::getExerciceFiscal)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        LOGGER.info(() -> "DEBUG - Nombre d'exercices distincts en base : " + distincts);
        allData.stream()
                .map(Investissement::getExerciceFiscal)
                .filter(Objects::nonNull)
                .distinct()
                .limit(20)
                .forEach(e -> {
                    String norm = normaliserValeur(e);
                    LOGGER.info(() -> "DEBUG - exercice en base : '" + e
                            + "' (normalisé='" + norm + "', longueur=" + e.length() + ")");
                });
    }
}