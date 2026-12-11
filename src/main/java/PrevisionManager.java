
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PrevisionManager {

    private static final Logger LOGGER =
            Logger.getLogger(PrevisionManager.class.getName());

    private static final String INDICATEUR_ALLOUE = "Alloué";
    private static final String INDICATEUR_COUT = "Coût Projet";

    private final InvestissementData investissementDao;
    private final ActiviteData activiteData;
    private final ProjetData projetData;

    private List<Investissement> allInvestments;

    private final Map<String, Long> cacheCouts = new HashMap<>();

    public PrevisionManager() {
        this.investissementDao = new InvestissementData();
        this.activiteData = new ActiviteData();
        this.projetData = new ProjetData();

        this.allInvestments = new ArrayList<>();

        chargerDonnees();
    }

 
    public final void chargerDonnees() {
        chargerInvestissements();
        chargerCoutsProjets();
    }

    private void chargerInvestissements() {
        try {
            List<Investissement> donnees =
                    investissementDao.findAllAlineas();

            if (donnees == null) {
                allInvestments = new ArrayList<>();
            } else {
                allInvestments = new ArrayList<>(donnees);
            }

            LOGGER.info("Investissements chargés : "
                    + allInvestments.size());

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors du chargement des investissements", e);

            allInvestments = new ArrayList<>();
        }
    }

    /**
     * Charge les coûts depuis activites_projet.
     *
     * Cette méthode ne dépend pas de l'existence d'une allocation
     * dans la table investissements.
     */
    private void chargerCoutsProjets() {
        try {
            Map<String, Long> couts =
                    activiteData.calculerCoutsTotauxParProjet();

            cacheCouts.clear();

            if (couts != null) {
                for (Map.Entry<String, Long> entry : couts.entrySet()) {
                    String projetId = normaliser(entry.getKey());

                    if (!projetId.isEmpty()) {
                        cacheCouts.put(
                                projetId,
                                entry.getValue() == null
                                        ? 0L
                                        : entry.getValue()
                        );
                    }
                }
            }

            LOGGER.info("Coûts de projets chargés : "
                    + cacheCouts.size());

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors du chargement des coûts des projets", e);
        }
    }

    public List<Investissement> getAllInvestments() {
        return Collections.unmodifiableList(allInvestments);
    }

    /**
     * Recharge les données à la demande.
     */
    public void actualiserDonnees() {
        chargerDonnees();
    }

    // =========================================================
    // COÛT D'UN PROJET
    // =========================================================

    public long getCoutProjet(String projetId) {
        String id = normaliser(projetId);

        if (id.isEmpty()) {
            return 0L;
        }

        Long cout = cacheCouts.get(id);

        if (cout != null) {
            return cout;
        }

        /*
         * Le projet peut avoir des activités même s'il ne figure
         * pas encore dans le cache.
         */
        try {
            long montant = activiteData.calculerMontantTotal(id);
            cacheCouts.put(id, montant);
            return montant;

        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "Impossible de calculer le coût du projet " + id, e);
            return 0L;
        }
    }

    /**
     * Retourne les coûts de tous les projets connus dans
     * activites_projet, y compris ceux sans investissement.
     */
    public Map<String, Long> getCoutsProjets() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(cacheCouts)
        );
    }

    // =========================================================
    // AGRÉGATION ANNUELLE
    // =========================================================

    /**
     * Construit les séries annuelles.
     *
     * Alloué :
     * somme des investissements par exercice.
     *
     * Coût Projet :
     * coût d'un projet attribué à un exercice uniquement lorsque
     * le projet n'apparaît que dans un seul exercice dans la table
     * projets.
     *
     * Si un projet apparaît sur plusieurs exercices, son coût
     * n'est pas répété artificiellement.
     */
    public Map<String, Map<String, Double>> agregerDonnees(
            List<Investissement> investissements) {

        Map<String, Map<String, Double>> resultat =
                new TreeMap<>();

        if (investissements == null || investissements.isEmpty()) {
            LOGGER.warning("Aucun investissement à agréger.");
            return resultat;
        }

        /*
         * 1. Agrégation des allocations.
         * La source est exclusivement investissements.
         */
        Set<String> projetsInvestisParExercice = new HashSet<>();

        for (Investissement inv : investissements) {
            if (inv == null) {
                continue;
            }

            String exercice = normaliser(inv.getExerciceFiscal());
            String projetId = normaliser(inv.getProjetId());

            if (exercice.isEmpty()) {
                continue;
            }

            double montant = Math.max(0L, inv.getTtAllocations());

            Map<String, Double> valeurs =
                    resultat.computeIfAbsent(
                            exercice,
                            k -> nouvelleLigneAnnuelle()
                    );

            valeurs.merge(
                    INDICATEUR_ALLOUE,
                    montant,
                    Double::sum
            );

            if (!projetId.isEmpty()) {
                projetsInvestisParExercice.add(
                        cleProjetExercice(projetId, exercice)
                );
            }
        }

        /*
         * 2. Récupération des projets par exercice depuis projets.
         *
         * On utilise les exercices réellement présents dans
         * les investissements pour interroger ProjetData.
         */
        Map<String, Set<String>> exercicesParProjet =
                new HashMap<>();

        Map<String, Set<String>> projetsParExercice =
                new HashMap<>();

        for (String exercice : resultat.keySet()) {
            try {
                List<Projet> projets =
                        projetData.listerProjets(exercice, null);

                if (projets == null) {
                    continue;
                }

                for (Projet projet : projets) {
                    if (projet == null) {
                        continue;
                    }

                    String id = normaliser(projet.getProjetId());

                    if (id.isEmpty()) {
                        continue;
                    }

                    projetsParExercice
                            .computeIfAbsent(
                                    exercice,
                                    k -> new HashSet<>()
                            )
                            .add(id);

                    exercicesParProjet
                            .computeIfAbsent(
                                    id,
                                    k -> new HashSet<>()
                            )
                            .add(exercice);
                }

            } catch (Exception e) {
                LOGGER.log(Level.WARNING,
                        "Erreur de lecture des projets pour l'exercice "
                                + exercice, e);
            }
        }

        /*
         * 3. Attribution prudente des coûts.
         *
         * Un projet présent dans plusieurs exercices n'est pas
         * comptabilisé plusieurs fois avec son coût global.
         */
        for (Map.Entry<String, Set<String>> entry
                : exercicesParProjet.entrySet()) {

            String projetId = entry.getKey();
            Set<String> exercices = entry.getValue();

            if (exercices == null || exercices.size() != 1) {
                continue;
            }

            String exercice = exercices.iterator().next();

            long cout = getCoutProjet(projetId);

            Map<String, Double> valeurs =
                    resultat.computeIfAbsent(
                            exercice,
                            k -> nouvelleLigneAnnuelle()
                    );

            valeurs.merge(
                    INDICATEUR_COUT,
                    (double) cout,
                    Double::sum
            );
        }

        /*
         * 4. Garantir la présence des deux indicateurs.
         */
        for (Map<String, Double> valeurs : resultat.values()) {
            valeurs.putIfAbsent(INDICATEUR_ALLOUE, 0.0);
            valeurs.putIfAbsent(INDICATEUR_COUT, 0.0);
        }

        LOGGER.info("Agrégation terminée : "
                + resultat.size() + " exercices.");

        return resultat;
    }

    private Map<String, Double> nouvelleLigneAnnuelle() {
        Map<String, Double> valeurs = new LinkedHashMap<>();
        valeurs.put(INDICATEUR_ALLOUE, 0.0);
        valeurs.put(INDICATEUR_COUT, 0.0);
        return valeurs;
    }

    private String cleProjetExercice(String projetId, String exercice) {
        return projetId + "|" + exercice;
    }

    // =========================================================
    // PRÉVISIONS GLOBALES
    // =========================================================

    public Map<String, PrevisionSerie> calculerPrevisionsGlobales(
            Map<String, Map<String, Double>> donneesAnnuelles,
            int horizon) {

        Map<String, PrevisionSerie> resultats =
                new LinkedHashMap<>();

        if (donneesAnnuelles == null || donneesAnnuelles.isEmpty()) {
            LOGGER.warning("Aucune donnée annuelle pour les prévisions.");
            return resultats;
        }

        if (horizon <= 0) {
            LOGGER.warning("Horizon de prévision invalide.");
            return resultats;
        }

        List<String> indicateurs = new ArrayList<>();
        indicateurs.add(INDICATEUR_ALLOUE);
        indicateurs.add(INDICATEUR_COUT);

        for (String indicateur : indicateurs) {
            Map<String, Double> historique = new TreeMap<>();

            for (Map.Entry<String, Map<String, Double>> entry
                    : donneesAnnuelles.entrySet()) {

                String exercice = entry.getKey();
                Map<String, Double> valeurs = entry.getValue();

                if (valeurs == null || !valeurs.containsKey(indicateur)) {
                    continue;
                }

                Double montant = valeurs.get(indicateur);

                if (montant != null && Double.isFinite(montant)) {
                    historique.put(exercice, montant);
                }
            }

            PrevisionSerie serie =
                    construirePrevision(indicateur, historique, horizon);

            resultats.put(indicateur, serie);
        }

        return resultats;
    }

    // =========================================================
    // PRÉVISIONS PAR DIMENSION
    // =========================================================

    /**
     * Dimensions prises en charge :
     *
     * departement
     * entite
     * secteur
     * pouvoir
     * bailleur
     */
    public Map<String, PrevisionSerie> calculerPrevisionsDimension(
            List<Investissement> investissements,
            String dimension,
            int horizon) {

        Map<String, PrevisionSerie> resultats =
                new LinkedHashMap<>();

        if (investissements == null
                || investissements.isEmpty()
                || dimension == null
                || dimension.isBlank()
                || horizon <= 0) {
            return resultats;
        }

        /*
         * Structure :
         * dimension -> exercice -> montant
         */
        Map<String, Map<String, Double>> donnees =
                new TreeMap<>();

        for (Investissement inv : investissements) {
            if (inv == null) {
                continue;
            }

            String exercice = normaliser(inv.getExerciceFiscal());

            if (exercice.isEmpty()) {
                continue;
            }

            long montant = Math.max(0L, inv.getTtAllocations());

            if ("bailleur".equalsIgnoreCase(dimension)) {
                ajouterMontantsBailleurs(donnees, exercice, inv);
                continue;
            }

            String valeur = extraireDimension(inv, dimension);

            if (valeur.isEmpty()) {
                valeur = "Non renseigné";
            }

            donnees
                    .computeIfAbsent(valeur, k -> new TreeMap<>())
                    .merge(exercice, (double) montant, Double::sum);
        }

        /*
         * Une série de prévision par valeur de dimension.
         */
        for (Map.Entry<String, Map<String, Double>> entry
                : donnees.entrySet()) {

            PrevisionSerie serie = construirePrevision(
                    entry.getKey(),
                    entry.getValue(),
                    horizon
            );

            resultats.put(entry.getKey(), serie);
        }

        return resultats;
    }

    private void ajouterMontantsBailleurs(
            Map<String, Map<String, Double>> donnees,
            String exercice,
            Investissement inv) {

        if (inv.getBailleursMontants() == null
                || inv.getBailleursMontants().isEmpty()) {

            String bailleur = "Non renseigné";

            donnees
                    .computeIfAbsent(bailleur, k -> new TreeMap<>())
                    .merge(
                            exercice,
                            (double) Math.max(0L, inv.getTtAllocations()),
                            Double::sum
                    );
            return;
        }

        /*
         * Les montants par bailleur sont utilisés directement.
         * On ne répète pas le montant total de l'investissement
         * pour chacun des bailleurs.
         */
        for (BailleurMontant bailleurMontant
                : inv.getBailleursMontants()) {

            if (bailleurMontant == null) {
                continue;
            }

            String sigle =
                    normaliser(bailleurMontant.getSigleBailleur());

            if (sigle.isEmpty()) {
                sigle = "Non renseigné";
            }

            long montant = Math.max(0L, bailleurMontant.getMontant());

            donnees
                    .computeIfAbsent(sigle, k -> new TreeMap<>())
                    .merge(exercice, (double) montant, Double::sum);
        }
    }

  private String extraireDimension(Investissement investissement, String dimension) {

    if (investissement == null || dimension == null) {
        return "Non renseigné";
    }

    String projetId = investissement.getProjetId();

    switch (dimension.toLowerCase()) {

        case "pouvoir":
            return extrairePouvoir(projetId);

        case "secteur":
            return extraireSecteur(projetId);

        case "departement":
            String departement = investissement.getDepartement();
            String code = Constantes.normalizeDepartmentCode(departement);
            return code != null
                    ? Constantes.getDepartementLibelle(code)
                    : "Non renseigné";

        case "ministere":
            if (projetId != null && projetId.length() == 11) {
                String codeMinistere = projetId.substring(0, 4);
                return Constantes.getSigleFromCode(codeMinistere) != null
                        ? Constantes.getSigleFromCode(codeMinistere)
                        : "Non renseigné";
            }
            return "Non renseigné";

        default:
            return "Non renseigné";
    }
}
    private PrevisionSerie construirePrevision(
            String indicateur,
            Map<String, Double> historique,
            int horizon) {

        PrevisionSerie serie = new PrevisionSerie(indicateur);

        if (historique == null || historique.isEmpty()) {
            return serie;
        }

        TreeMap<String, Double> historiqueTrie =
                new TreeMap<>(historique);

        serie.historique.putAll(historiqueTrie);

        String derniereAnnee =
                historiqueTrie.lastKey();

        serie.derniereAnneeHistorique = derniereAnnee;

        /*
         * Les exercices doivent être interprétables sous forme
         * d'années numériques, par exemple 2024 ou 2024-2025.
         */
        List<Integer> annees = new ArrayList<>();
        List<Double> montants = new ArrayList<>();

        for (Map.Entry<String, Double> entry
                : historiqueTrie.entrySet()) {

            Integer annee = extraireAnneeNumerique(entry.getKey());

            if (annee == null) {
                continue;
            }

            annees.add(annee);
            montants.add(entry.getValue());
        }

        /*
         * Une régression sur une seule année n'est pas pertinente.
         */
        if (annees.size() < 2) {
            serie.valide = false;
            serie.r2 = 0.0;
            return serie;
        }

        int[] x = new int[annees.size()];
        double[] y = new double[montants.size()];

        for (int i = 0; i < annees.size(); i++) {
            x[i] = annees.get(i);
            y[i] = montants.get(i);
        }

        RegressionResult regression =
                executerRegression(x, y);

        if (regression == null) {
            return serie;
        }

        serie.r2 = regression.r2;
        serie.valide = regression.r2 >= 0.30;

        double dernierMontant =
                historiqueTrie.get(derniereAnnee);

        int derniereAnneeNumerique =
                annees.get(annees.size() - 1);

        for (int i = 1; i <= horizon; i++) {

            int anneeFuture = derniereAnneeNumerique + i;

            double valeur =
                    regression.a + regression.b * anneeFuture;

            /*
             * Empêcher les prévisions négatives.
             */
            valeur = Math.max(0.0, valeur);

            /*
             * Éviter une croissance anormalement élevée.
             * Plafond : trois fois la dernière valeur historique.
             */
            if (dernierMontant > 0) {
                valeur = Math.min(valeur, dernierMontant * 3.0);
            }

            String exerciceFuture =
                    construireLibelleExercice(
                            derniereAnnee,
                            anneeFuture,
                            i
                    );

            serie.prevision.put(exerciceFuture, valeur);
        }

        return serie;
    }

private String extrairePouvoir(String projetId) {
    if (projetId == null || projetId.length() != Constantes.PROJET_ID_LENGTH) {
        return "Inconnu";
    }

    int code = Character.getNumericValue(projetId.charAt(0));
    return Constantes.getPouvoirLibelle(code);
}

private String extraireSecteur(String projetId) {
    if (projetId == null || projetId.length() != Constantes.PROJET_ID_LENGTH) {
        return "Inconnu";
    }

    int code = Character.getNumericValue(projetId.charAt(1));
    return Constantes.getSecteurLibelle(code);
}
    private RegressionResult executerRegression(
            int[] x,
            double[] y) {

        if (x == null || y == null
                || x.length != y.length
                || x.length < 2) {
            return null;
        }

        int n = x.length;

        double sommeX = 0.0;
        double sommeY = 0.0;
        double sommeXY = 0.0;
        double sommeX2 = 0.0;

        for (int i = 0; i < n; i++) {
            sommeX += x[i];
            sommeY += y[i];
            sommeXY += x[i] * y[i];
            sommeX2 += (double) x[i] * x[i];
        }

        double denominateur =
                n * sommeX2 - sommeX * sommeX;

        if (Math.abs(denominateur) < 0.0000001) {
            return null;
        }

        /*
         * y = a + bx
         */
        double b =
                (n * sommeXY - sommeX * sommeY)
                        / denominateur;

        double a =
                (sommeY - b * sommeX) / n;

        double moyenneY = sommeY / n;

        double sommeTotale = 0.0;
        double sommeResiduelle = 0.0;

        for (int i = 0; i < n; i++) {

            double predit = a + b * x[i];

            sommeTotale +=
                    Math.pow(y[i] - moyenneY, 2);

            sommeResiduelle +=
                    Math.pow(y[i] - predit, 2);
        }

        double r2;

        if (sommeTotale < 0.0000001) {
            r2 = sommeResiduelle < 0.0000001 ? 1.0 : 0.0;
        } else {
            r2 = 1.0 - sommeResiduelle / sommeTotale;
        }

        /*
         * R² doit rester dans [0,1] pour l'affichage.
         */
        r2 = Math.max(0.0, Math.min(1.0, r2));

        return new RegressionResult(a, b, r2);
    }

    // =========================================================
    // GESTION DES EXERCICES FISCAUX
    // =========================================================

    private Integer extraireAnneeNumerique(String exercice) {
        if (exercice == null || exercice.isBlank()) {
            return null;
        }

        String valeur = exercice.trim();

        if (valeur.length() < 4) {
            return null;
        }

        try {
            return Integer.parseInt(valeur.substring(0, 4));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Si le libellé est de type 2024-2025, les prévisions
     * seront 2025-2026, 2026-2027, etc.
     *
     * Si le libellé est de type 2024, les prévisions seront
     * 2025, 2026, etc.
     */
    private String construireLibelleExercice(
            String dernierExercice,
            int anneeFuture,
            int decalage) {

        if (dernierExercice != null
                && dernierExercice.matches("\\d{4}-\\d{4}")) {

            int fin = anneeFuture + 1;

            return anneeFuture + "-" + fin;
        }

        return String.valueOf(anneeFuture);
    }

    private String normaliser(String valeur) {
        return valeur == null ? "" : valeur.trim();
    }

    // =========================================================
    // CLASSES INTERNES
    // =========================================================

    public static class PrevisionSerie {

        public final String indicateur;

        public final Map<String, Double> historique =
                new LinkedHashMap<>();

        public final Map<String, Double> prevision =
                new LinkedHashMap<>();

        public String derniereAnneeHistorique = "";

        public double r2 = 0.0;

        public boolean valide = false;

        public PrevisionSerie(String indicateur) {
            this.indicateur = indicateur;
        }
    }

    private static class RegressionResult {

        final double a;
        final double b;
        final double r2;

        RegressionResult(double a, double b, double r2) {
            this.a = a;
            this.b = b;
            this.r2 = r2;
        }
    }
}
