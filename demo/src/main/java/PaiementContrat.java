public class PaiementContrat {
    private String projetId;
    private String referenceContrat;
    private double montantTrache;
    private double referenceTranche;
    private double tauxTranche;
    private double montantSaisiUtilisateur;

    public PaiementContrat(String projetId, String referenceContrat, double montantTrache, double referenceTranche, double tauxTranche, double montantSaisiUtilisateur) {
        this.projetId = projetId;
        this.referenceContrat = referenceContrat;
        this.montantTrache = montantTrache;
        this.referenceTranche = referenceTranche;
        this.tauxTranche = tauxTranche;
        this.montantSaisiUtilisateur = montantSaisiUtilisateur;
    }

    public PaiementContrat() {
    }

    public String getProjetId() {
        return projetId;
    }
    public String getReferenceContrat() {
        return referenceContrat;
    }
    public double getMontantTrache() {
        return montantTrache;       
}
public double getReferenceTranche() {
        return referenceTranche;
    }
    public double getTauxTranche() {
        return tauxTranche;
    }
    public double getMontantSaisiUtilisateur() {
        return montantSaisiUtilisateur;
    }

    public void setProjetId(String projetId) {
        this.projetId = projetId;
    }
    public void setReferenceContrat(String referenceContrat) {
        this.referenceContrat = referenceContrat;   
    }
    public void setMontantTrache(double montantTrache) {
        double montantTranche = montantTrache;
        while (montantTranche<=montantSaisiUtilisateur) {
            this.montantTrache = montantTrache;
        }
    }
    public void setReferenceTranche(double referenceTranche) {
        this.referenceTranche = referenceTranche;
}
}