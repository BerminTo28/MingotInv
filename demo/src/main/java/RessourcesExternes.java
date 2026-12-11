import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Représente une ressource externe (financement extérieur) rattachée à un projet.
 *
 * Une ressource externe porte :
 *   - l'identifiant du projet financé,
 *   - les montants alloués / décaissés / engagés (en HTG, unités entières),
 *   - la liste des bailleurs impliqués,
 *   - le titre du projet,
 *   - la liste des activités concernées.
 *
 * Cette classe est un POJO (Plain Old Java Object) : aucune logique métier,
 * aucun accès base de données, aucun appel HTTP.
 */
public class RessourcesExternes {

    // ============================================================
    //  CHAMPS
    // ============================================================
    private String projetId;
    private long montantAlloue;
    private long montantDecaisse;
    private long montantEngage;
    private List<String> bailleur;
    private String titreProjet;
    private List<String> activites;
    private String exerciceFiscal;
    private String entite;

    // ============================================================
    //  CONSTRUCTEURS
    // ============================================================

    /** Constructeur vide (usage framework / mapping JDBC). */
    public RessourcesExternes() {
        this.bailleur  = new ArrayList<>();
        this.activites = new ArrayList<>();
    }

    /** Constructeur complet. */
    public RessourcesExternes(String projetId,
                              long montantAlloue,
                              long montantDecaisse,
                              long montantEngage,
                              List<String> bailleur,
                              String titreProjet,
                              List<String> activites) {
        this.projetId        = projetId;
        this.montantAlloue   = montantAlloue;
        this.montantDecaisse = montantDecaisse;
        this.montantEngage   = montantEngage;
        this.bailleur        = (bailleur  != null) ? new ArrayList<>(bailleur)  : new ArrayList<>();
        this.titreProjet     = titreProjet;
        this.activites       = (activites != null) ? new ArrayList<>(activites) : new ArrayList<>();
    }

    /** Constructeur minimal (identifiant + titre). */
    public RessourcesExternes(String projetId, String titreProjet) {
        this();
        this.projetId    = projetId;
        this.titreProjet = titreProjet;
    }

    // ============================================================
    //  GETTERS & SETTERS
    // ============================================================

    public String getProjetId() {
        return projetId;
    }

    public void setProjetId(String projetId) {
        this.projetId = projetId;
    }

    public long getMontantAlloue() {
        return montantAlloue;
    }

    public void setMontantAlloue(long montantAlloue) {
        this.montantAlloue = montantAlloue;
    }

    public long getMontantDecaisse() {
        return montantDecaisse;
    }

    public void setMontantDecaisse(long montantDecaisse) {
        this.montantDecaisse = montantDecaisse;
    }

    public long getMontantEngage() {
        return montantEngage;
    }

    public void setMontantEngage(long montantEngage) {
        this.montantEngage = montantEngage;
    }

    public List<String> getBailleur() {
        return bailleur;
    }

    public void setBailleur(List<String> bailleur) {
        this.bailleur = (bailleur != null) ? new ArrayList<>(bailleur) : new ArrayList<>();
    }

    public String getTitreProjet() {
        return titreProjet;
    }

    public void setTitreProjet(String titreProjet) {
        this.titreProjet = titreProjet;
    }

    public List<String> getActivites() {
        return activites;
    }

    public void setActivites(List<String> activites) {
        this.activites = (activites != null) ? new ArrayList<>(activites) : new ArrayList<>();
    }

    public String getExerciceFiscal() {
        return exerciceFiscal;
    }

    public void setExerciceFiscal(String exerciceFiscal) {
        this.exerciceFiscal = exerciceFiscal;
    }

    public String getEntite() {
        return entite;
    }

    public void setEntite(String entite) {
        this.entite = entite;
    }

    // ============================================================
    //  MÉTHODES UTILITAIRES (calculs dérivés)
    // ============================================================

    /**
     * Taux d'exécution = Décaissé / Alloué × 100.
     * Retourne 0.0 si le montant alloué est nul ou négatif.
     */
    public double getTauxExecution() {
        if (montantAlloue <= 0) return 0.0;
        return (montantDecaisse * 100.0) / montantAlloue;
    }

    /**
     * Taux d'engagement = Engagé / Alloué × 100.
     * Retourne 0.0 si le montant alloué est nul ou négatif.
     */
    public double getTauxEngagement() {
        if (montantAlloue <= 0) return 0.0;
        return (montantEngage * 100.0) / montantAlloue;
    }

    /**
     * Montant disponible = Alloué − Engagé.
     */
    public long getMontantDisponible() {
        return montantAlloue - montantEngage;
    }

    /**
     * Ajoute un bailleur s'il n'est pas déjà présent (comparaison insensible à la casse).
     */
    public void addBailleur(String b) {
        if (b == null || b.isBlank()) return;
        String trimmed = b.trim();
        for (String existing : bailleur) {
            if (existing != null && existing.equalsIgnoreCase(trimmed)) return;
        }
        bailleur.add(trimmed);
    }

    /**
     * Ajoute une activité si elle n'est pas déjà présente (comparaison insensible à la casse).
     */
    public void addActivite(String a) {
        if (a == null || a.isBlank()) return;
        String trimmed = a.trim();
        for (String existing : activites) {
            if (existing != null && existing.equalsIgnoreCase(trimmed)) return;
        }
        activites.add(trimmed);
    }

    /** Vrai si au moins un bailleur est rattaché. */
    public boolean hasBailleur() {
        return bailleur != null && !bailleur.isEmpty();
    }

    /** Vrai si au moins une activité est rattachée. */
    public boolean hasActivite() {
        return activites != null && !activites.isEmpty();
    }

    // ============================================================
    //  equals / hashCode / toString
    // ============================================================

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RessourcesExternes that)) return false;
        return Objects.equals(projetId, that.projetId)
                && Objects.equals(titreProjet, that.titreProjet)
                && montantAlloue   == that.montantAlloue
                && montantDecaisse == that.montantDecaisse
                && montantEngage   == that.montantEngage
                && Objects.equals(bailleur, that.bailleur)
                && Objects.equals(activites, that.activites);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projetId, montantAlloue, montantDecaisse,
                montantEngage, bailleur, titreProjet, activites);
    }

    @Override
    public String toString() {
        return "RessourcesExternes{" +
                "projetId='" + projetId + '\'' +
                ", montantAlloue=" + montantAlloue +
                ", montantDecaisse=" + montantDecaisse +
                ", montantEngage=" + montantEngage +
                ", bailleur=" + bailleur +
                ", titreProjet='" + titreProjet + '\'' +
                ", activites=" + activites +
                ", tauxExecution=" + String.format(java.util.Locale.US, "%.2f%%", getTauxExecution()) +
                '}';
    }
}