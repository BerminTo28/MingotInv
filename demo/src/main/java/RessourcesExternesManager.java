import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RessourcesExternesManager {

    private static final Logger LOGGER =
            Logger.getLogger(RessourcesExternesManager.class.getName());

    private final RessourcesExternesData data;
    private final InvestissementData investissementData;
    private final ActiviteData activiteData;

    public RessourcesExternesManager() {
        this.data = new RessourcesExternesData();
        this.investissementData = new InvestissementData();
        this.activiteData = new ActiviteData();
    }

    /** Constructeur pour injection (tests). */
    public RessourcesExternesManager(RessourcesExternesData data) {
        this.data = data;
        this.investissementData = new InvestissementData();
        this.activiteData = new ActiviteData();
    }

    public RessourcesExternesManager(RessourcesExternesData data,
                                     InvestissementData investissementData) {
        this.data = data;
        this.investissementData = investissementData;
        this.activiteData = new ActiviteData();
    }

    public RessourcesExternesManager(RessourcesExternesData data,
                                     InvestissementData investissementData,
                                     ActiviteData activiteData) {
        this.data = data;
        this.investissementData = investissementData;
        this.activiteData = activiteData;
    }

    // ============================================================
    //  CRUD
    // ============================================================

    public boolean enregistrer(RessourcesExternes r) {
        if (!valider(r)) return false;
        if (data.findById(r.getProjetId()) != null) {
            LOGGER.warning(() -> "⚠️ Ressource externe déjà existante pour projet_id="
                    + r.getProjetId());
            return false;
        }
        return data.insert(r);
    }

    public boolean mettreAJour(RessourcesExternes r) {
        if (!valider(r)) return false;
        if (data.findById(r.getProjetId()) == null) {
            LOGGER.warning(() -> "⚠️ Aucune ressource externe à mettre à jour pour projet_id="
                    + r.getProjetId());
            return false;
        }
        return data.update(r);
    }

    public boolean enregistrerOuMettreAJour(RessourcesExternes r) {
        if (!valider(r)) return false;
        return data.upsert(r);
    }

    public boolean supprimer(String projetId) {
        if (projetId == null || projetId.isBlank()) return false;
        return data.delete(projetId);
    }

    public RessourcesExternes trouverParProjetId(String projetId) {
        if (projetId == null || projetId.isBlank()) return null;
        return data.findById(projetId);
    }

    public List<RessourcesExternes> listerTous() {
        return data.findAll();
    }

    public List<RessourcesExternes> listerTousAvecContexte() {
        List<RessourcesExternes> ressources = data.findAll();
        Map<String, Investissement> contextes = new LinkedHashMap<>();

        List<Investissement> investissements = investissementData.findAllProjectContexts();
        if (investissements != null) {
            for (Investissement investissement : investissements) {
                if (investissement == null || investissement.getProjetId() == null) continue;
                contextes.putIfAbsent(investissement.getProjetId().trim(), investissement);
            }
        }

        for (RessourcesExternes ressource : ressources) {
            Investissement investissement = contextes.get(ressource.getProjetId());
            if (investissement == null) continue;
            ressource.setExerciceFiscal(investissement.getExerciceFiscal());
            ressource.setEntite(String.format("%04d", investissement.getEntite()));
        }
        return ressources;
    }

    public List<Map<String, Object>> agregerParMinistere() {
        Map<String, Investissement> projets = new LinkedHashMap<>();
        List<Investissement> investissements = investissementData.findAllAlineas();
        if (investissements != null) {
            for (Investissement investissement : investissements) {
                if (investissement == null || investissement.getProjetId() == null) continue;
                projets.putIfAbsent(investissement.getProjetId().trim(), investissement);
            }
        }

        Map<String, Agg> aggregation = new LinkedHashMap<>();
        for (RessourcesExternes ressource : data.findAll()) {
            Investissement investissement = projets.get(ressource.getProjetId());
            if (investissement == null) continue;

            String code = investissement.getEntite() > 0
                    ? String.format("%04d", investissement.getEntite())
                    : "0000";
            String sigle = Constantes.getSigleFromCode(code);
            String label = sigle != null && !sigle.isBlank()
                    ? sigle + " (" + code + ")"
                    : "Entité " + code;

            Agg agg = aggregation.computeIfAbsent(code,
                    key -> new Agg(label));
            agg.alloue += ressource.getMontantAlloue();
            agg.decaisse += ressource.getMontantDecaisse();
            agg.engage += ressource.getMontantEngage();
            agg.projets.add(ressource.getProjetId());
        }

        long totalAlloue = aggregation.values().stream()
                .mapToLong(agg -> agg.alloue)
                .sum();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Agg agg : aggregation.values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("ministere", agg.label);
            row.put("nbProjets", agg.projets.size());
            row.put("montantAlloue", agg.alloue);
            row.put("montantDecaisse", agg.decaisse);
            row.put("montantEngage", agg.engage);
            row.put("tauxExecution", agg.alloue > 0
                    ? agg.decaisse * 100.0 / agg.alloue : 0.0);
            row.put("poids", totalAlloue > 0
                    ? agg.alloue * 100.0 / totalAlloue : 0.0);
            result.add(row);
        }

        result.sort((left, right) -> Long.compare(
                (Long) right.get("montantAlloue"),
                (Long) left.get("montantAlloue")));
        return result;
    }

    public int compter() {
        return data.count();
    }


    public boolean valider(RessourcesExternes r) {
        if (r == null) {
            LOGGER.warning("❌ Validation : ressource null");
            return false;
        }
        if (r.getProjetId() == null || r.getProjetId().isBlank()) {
            LOGGER.warning("❌ Validation : projetId manquant");
            return false;
        }
        if (r.getProjetId().length() > 50) {
            LOGGER.warning("❌ Validation : projetId trop long (>50)");
            return false;
        }
        if (r.getMontantAlloue() < 0) {
            LOGGER.warning("❌ Validation : montantAlloue négatif");
            return false;
        }
        if (r.getMontantDecaisse() < 0) {
            LOGGER.warning("❌ Validation : montantDecaisse négatif");
            return false;
        }
        if (r.getMontantEngage() < 0) {
            LOGGER.warning("❌ Validation : montantEngage négatif");
            return false;
        }

        if (r.getMontantAlloue() > 0 && r.getMontantDecaisse() > r.getMontantAlloue()) {
            LOGGER.warning(() -> "⚠️ Décaissé > Alloué pour " + r.getProjetId()
                    + " (" + r.getMontantDecaisse() + " > " + r.getMontantAlloue() + ")");
        }
        if (r.getMontantAlloue() > 0 && r.getMontantEngage() > r.getMontantAlloue()) {
            LOGGER.warning(() -> "⚠️ Engagé > Alloué pour " + r.getProjetId()
                    + " (" + r.getMontantEngage() + " > " + r.getMontantAlloue() + ")");
        }

        return true;
    }

    // ============================================================
    //  RECHERCHE
    // ============================================================

    public List<RessourcesExternes> rechercherParBailleur(String bailleur) {
        return data.findByBailleur(bailleur);
    }

    public List<RessourcesExternes> rechercherParTitre(String motCle) {
        return data.findByTitreContient(motCle);
    }

    // ============================================================
    //  TOTAUX GÉNÉRAUX
    // ============================================================

    public Map<String, Object> calculerTotauxGeneraux() {
        return calculerTotauxGeneraux(data.findAll());
    }

    public Map<String, Object> calculerTotauxGeneraux(List<RessourcesExternes> tous) {
        Objects.requireNonNull(tous, "tous");

        long totalAlloue   = 0;
        long totalDecaisse = 0;
        long totalEngage   = 0;

        for (RessourcesExternes r : tous) {
            totalAlloue   += r.getMontantAlloue();
            totalDecaisse += r.getMontantDecaisse();
            totalEngage   += r.getMontantEngage();
        }

        double taux = totalAlloue > 0 ? (totalDecaisse * 100.0 / totalAlloue) : 0.0;

        Map<String, Object> totaux = new LinkedHashMap<>();
        totaux.put("nbRessources",  tous.size());
        totaux.put("totalAlloue",   totalAlloue);
        totaux.put("totalDecaisse", totalDecaisse);
        totaux.put("totalEngage",   totalEngage);
        totaux.put("tauxExecution", taux);
        return totaux;
    }

    // ============================================================
    //  AGRÉGATIONS
    // ============================================================

    public List<Map<String, Object>> agregerParBailleur() {
        List<RessourcesExternes> tous = data.findAll();

        Map<String, Agg> agg = new LinkedHashMap<>();

        for (RessourcesExternes r : tous) {
            for (String b : r.getBailleur()) {
                if (b == null || b.isBlank()) continue;
                String key = b.trim().toLowerCase();

                Agg a = agg.computeIfAbsent(key, k -> new Agg(b.trim()));
                a.add(r);
            }
        }

        long totalGlobal = agg.values().stream().mapToLong(a -> a.alloue).sum();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Agg a : agg.values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("bailleur",        a.label);
            row.put("nbProjets",       a.projets.size());
            row.put("montantAlloue",   a.alloue);
            row.put("montantDecaisse", a.decaisse);
            row.put("montantEngage",   a.engage);
            row.put("tauxExecution",   a.alloue > 0 ? (a.decaisse * 100.0 / a.alloue) : 0.0);
            row.put("poids",           totalGlobal > 0 ? (a.alloue * 100.0 / totalGlobal) : 0.0);
            result.add(row);
        }

        result.sort((x, y) -> Long.compare((Long) y.get("montantAlloue"),
                                           (Long) x.get("montantAlloue")));
        return result;
    }

    public List<Map<String, Object>> agregerParActivite() {
        List<RessourcesExternes> tous = data.findAll();

        Map<String, Agg> agg = new LinkedHashMap<>();

        for (RessourcesExternes r : tous) {
            for (String a : r.getActivites()) {
                if (a == null || a.isBlank()) continue;
                String key = a.trim().toLowerCase();

                Agg ag = agg.computeIfAbsent(key, k -> new Agg(a.trim()));
                ag.add(r);
            }
        }

        long totalGlobal = agg.values().stream().mapToLong(a -> a.alloue).sum();

        List<Map<String, Object>> result = new ArrayList<>();
        for (Agg a : agg.values()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("activite",        a.label);
            row.put("nbProjets",       a.projets.size());
            row.put("montantAlloue",   a.alloue);
            row.put("montantDecaisse", a.decaisse);
            row.put("montantEngage",   a.engage);
            row.put("tauxExecution",   a.alloue > 0 ? (a.decaisse * 100.0 / a.alloue) : 0.0);
            row.put("poids",           totalGlobal > 0 ? (a.alloue * 100.0 / totalGlobal) : 0.0);
            result.add(row);
        }

        result.sort((x, y) -> Long.compare((Long) y.get("montantAlloue"),
                                           (Long) x.get("montantAlloue")));
        return result;
    }

    public List<String> listerBailleursUniques() {
        Set<String> uniques = new HashSet<>();
        for (RessourcesExternes r : data.findAll()) {
            for (String b : r.getBailleur()) {
                if (b != null && !b.isBlank()) uniques.add(b.trim());
            }
        }
        List<String> sorted = new ArrayList<>(uniques);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return sorted;
    }

    public List<String> listerActivitesUniques() {
        Set<String> uniques = new HashSet<>();
        for (RessourcesExternes r : data.findAll()) {
            for (String a : r.getActivites()) {
                if (a != null && !a.isBlank()) uniques.add(a.trim());
            }
        }
        List<String> sorted = new ArrayList<>(uniques);
        sorted.sort(String.CASE_INSENSITIVE_ORDER);
        return sorted;
    }

    public List<RessourcesExternes> topProjets(int n) {
        List<RessourcesExternes> tous = data.findAll();
        tous.sort(Comparator.comparingLong(RessourcesExternes::getMontantAlloue).reversed());
        return tous.subList(0, Math.min(n, tous.size()));
    }

    public boolean aDesRessourcesExternes(String projetId) {
        return trouverParProjetId(projetId) != null;
    }

private Map<String, Long> chargerCoutsProjets(List<Investissement> investissements) {

    Map<String, Long> couts = new LinkedHashMap<>();

    if (investissements == null || investissements.isEmpty()) {
        return couts;
    }

    Set<String> projets = new HashSet<>();

    for (Investissement inv : investissements) {
        if (inv == null || inv.getProjetId() == null
                || inv.getProjetId().isBlank()) {
            continue;
        }

        projets.add(inv.getProjetId().trim());
    }

    for (String projetId : projets) {
        long montant = activiteData.calculerMontantTotal(projetId);
        couts.put(projetId, montant);
    }

    return couts;
}
 public List<RessourcesExternes> preparerDepuisProjets() {

    List<Investissement> tous = investissementData.findAllAlineas();

    if (tous == null || tous.isEmpty()) {
        return new ArrayList<>();
    }

    // Coût total des activités de chaque projet.
    Map<String, Long> coutsProjets = chargerCoutsProjets(tous);

    Map<String, RessourcesExternes> map = new LinkedHashMap<>();

    for (Investissement inv : tous) {

        if (inv == null) {
            continue;
        }

        String projetId = inv.getProjetId();

        if (projetId == null || projetId.isBlank()) {
            continue;
        }

        final String idProjet = projetId.trim();

        List<BailleurMontant> bailleurs = inv.getBailleursMontants();

        if (bailleurs == null || bailleurs.isEmpty()) {
            continue;
        }

        for (BailleurMontant bm : bailleurs) {

            if (bm == null) {
                continue;
            }

            String bailleur = bm.getSigleBailleur();

            if (bailleur == null || bailleur.isBlank()) {
                continue;
            }
            bailleur = bailleur.trim();
            if ("INTERNE".equalsIgnoreCase(bailleur)) {
                continue;
            }

            final String sigleBailleur = bailleur;

            RessourcesExternes r = map.computeIfAbsent(idProjet, k -> {

                RessourcesExternes nouv = new RessourcesExternes();

                nouv.setProjetId(idProjet);

                nouv.setTitreProjet(
                        inv.getLibelle() != null
                                ? inv.getLibelle().trim()
                                : idProjet
                );
                nouv.setMontantEngage(
                        coutsProjets.getOrDefault(idProjet, 0L)
                );

                return nouv;
            });
            if (bm.getMontant() > 0) {
                r.setMontantAlloue(
                        r.getMontantAlloue() + bm.getMontant()
                );
            }
            r.addBailleur(sigleBailleur);
            if (inv.getLibelle() != null
                    && !inv.getLibelle().isBlank()) {

                r.addActivite(inv.getLibelle().trim());
            }
        }
    }

    return new ArrayList<>(map.values());
}
    public int synchroniserDepuisProjets() {
        List<RessourcesExternes> liste = preparerDepuisProjets();
        int compteur = 0;
        for (RessourcesExternes r : liste) {
            if (data.upsert(r)) compteur++;
        }
        LOGGER.log(Level.INFO,
                "✅ Synchronisation terminée : {0} / {1} ressources externes upsertées.",
                new Object[]{compteur, liste.size()});
        return compteur;
    }

    public void migrerTable() {
        data.migrerTable();
    }

    private static class Agg {
        final String label;
        long alloue = 0, decaisse = 0, engage = 0;
        final Set<String> projets = new HashSet<>();

        Agg(String label) { this.label = label; }

        void add(RessourcesExternes r) {
            alloue   += r.getMontantAlloue();
            decaisse += r.getMontantDecaisse();
            engage   += r.getMontantEngage();
            if (r.getProjetId() != null) projets.add(r.getProjetId());
        }
    }
}