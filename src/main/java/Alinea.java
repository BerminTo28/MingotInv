import java.io.Serializable;
import java.util.Date;
import java.util.List;
public class Alinea implements Serializable {
    private static final long serialVersionUID = 1L;
private Date dateDemande;
    private String id;                 // Identifiant unique de l'alinéa (ex: "101")
    private String codeProjet;         // Identifiant ou code du projet parent (Ai)
    private String libelleProjet;      // Nom ou description du projet
    private double montantAlloue;      // Montant initialement alloué
    private double montantAutorise;    // Montant autorisé (Étape 40)
    private double montantDecaisse;    // Montant décaissé (Étape 60)
    private double montantSolde;       // Solde actuel disponible pour transfert
    private int alineaId;
    private int etapeId;
    public Alinea() {
    }

    public Alinea(String id, String codeProjet, String libelleProjet, double montantAlloue, double montantAutorise, double montantDecaisse) {
        this.id = id;
        this.codeProjet = codeProjet;
        this.libelleProjet = libelleProjet;
        this.montantAlloue = montantAlloue;
        this.montantAutorise = montantAutorise;
        this.montantDecaisse = montantDecaisse;
        // Le solde initial intègre par défaut l'allocation disponible (ajustable selon vos règles métier)
        this.montantSolde = montantAlloue; 
    }

    /**
     * Effectue un transfert de fonds depuis cet alinéa (donateur) vers un alinéa cible (récepteur).
     * Fonctionne aussi bien en intra-projet (même codeProjet) qu'en inter-projets (projets différents).
     * 
     * @param alineaCible L'alinéa récepteur (projet plus prometteur)
     * @param montant     Le montant à transférer
     * @throws IllegalArgumentException si le solde est insuffisant ou si le montant est invalide
     */
    public void transfererVers(Alinea alineaCible, double montant) {
        if (montant <= 0) {
            throw new IllegalArgumentException("Le montant du transfert doit être strictement supérieur à zéro.");
        }
        if (this.montantSolde < montant) {
            throw new IllegalArgumentException("Solde insuffisant dans l'alinéa source (ID: " + this.id + ") pour effectuer ce transfert. Solde disponible : " + this.montantSolde);
        }
        if (alineaCible == null) {
            throw new IllegalArgumentException("L'alinéa cible (récepteur) ne peut pas être null.");
        }
        if (this.id.equals(alineaCible.getId())) {
            throw new IllegalArgumentException("Impossible d'effectuer un transfert vers le même alinéa.");
        }

        // Exécution de l'opération de réallocation équilibrée
        this.montantSolde -= montant;
        alineaCible.setMontantSolde(alineaCible.getMontantSolde() + montant);
    }
public void setAlineaId(int alineaId) {
    this.alineaId = alineaId;
}

public int getEtapeId() {
    return etapeId;
}

public void setEtapeId(int etapeId) {
    this.etapeId = etapeId;
}

public int getAlineaId(){
    return alineaId;
}

public void setDateDemande(Date dateDemande) {
    this.dateDemande = dateDemande;
}
public Date getDateDemande(){
    return dateDemande;
}
    /**
     * Permet de répartir un montant depuis un alinéa donateur vers plusieurs alinéas cibles.
     */
    public static void transfererVersPlusieurs(Alinea alineaSource, List<Alinea> cibles, List<Double> montants) {
        if (cibles.size() != montants.size()) {
            throw new IllegalArgumentException("Le nombre de cibles doit correspondre au nombre de montants spécifiés.");
        }
        
        double totalDemande = 0;
        for (double m : montants) {
            totalDemande += m;
        }

        if (alineaSource.getMontantSolde() < totalDemande) {
            throw new IllegalArgumentException("Solde insuffisant pour alimenter l'ensemble des cibles demandées.");
        }

        for (int i = 0; i < cibles.size(); i++) {
            alineaSource.transfererVers(cibles.get(i), montants.get(i));
        }
    }

    // --- Getters et Setters ---

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getCodeProjet() {
        return codeProjet;
    }

    public void setCodeProjet(String codeProjet) {
        this.codeProjet = codeProjet;
    }

    public String getLibelleProjet() {
        return libelleProjet;
    }

    public void setLibelleProjet(String libelleProjet) {
        this.libelleProjet = libelleProjet;
    }

    public double getMontantAlloue() {
        return montantAlloue;
    }

    public void setMontantAlloue(double montantAlloue) {
        this.montantAlloue = montantAlloue;
    }

    public double getMontantAutorise() {
        return montantAutorise;
    }

    public void setMontantAutorise(double montantAutorise) {
        this.montantAutorise = montantAutorise;
    }

    public double getMontantDecaisse() {
        return montantDecaisse;
    }

    public void setMontantDecaisse(double montantDecaisse) {
        this.montantDecaisse = montantDecaisse;
    }

    public double getMontantSolde() {
        return montantSolde;
    }

    public void setMontantSolde(double montantSolde) {
        this.montantSolde = montantSolde;
    }

    @Override
    public String toString() {
        return "Alinea{" +
                "id='" + id + '\'' +
                ", codeProjet='" + codeProjet + '\'' +
                ", libelleProjet='" + libelleProjet + '\'' +
                ", montantAlloue=" + montantAlloue +
                ", montantAutorise=" + montantAutorise +
                ", montantDecaisse=" + montantDecaisse +
                ", montantSolde=" + montantSolde +
                '}';
    }
}