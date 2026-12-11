public class NomProjet {
    private String projetId;
    private String nomProjet;
    private String creePar;
    private String anneeFiscale;
    private String typeBudget;
    private String ministere;
    private double coutTotal;        // Somme de activites_projet
    private double allocationTotale; // Somme de ttAllocations
    private String objectifGeneral;
    private String objectifSpecifique;
    public NomProjet() {}

    public NomProjet(String projetId, String nomProjet, String creePar, String anneeFiscale, String typeBudget) {
        this.projetId = projetId;
        this.nomProjet = nomProjet;
        this.creePar = creePar;
        this.anneeFiscale = anneeFiscale;
        this.typeBudget = typeBudget;
    }

    public NomProjet(String projetId, String nomProjet, String creePar, String anneeFiscale, String typeBudget, String ministere) {
        this.projetId = projetId;
        this.nomProjet = nomProjet;
        this.creePar = creePar;
        this.anneeFiscale = anneeFiscale;
        this.typeBudget = typeBudget;
        this.ministere = ministere;
    }

    public NomProjet(String projetId, String nomProjet, String creePar, String anneeFiscale, String typeBudget, String ministere,
        String objectifGeneral, String objectifSpecifique) {
        this.projetId = projetId;
        this.nomProjet = nomProjet;
        this.creePar = creePar;
        this.anneeFiscale = anneeFiscale;
        this.typeBudget = typeBudget;
        this.ministere = ministere;
        this.objectifGeneral= objectifGeneral;
        this.objectifSpecifique= objectifSpecifique;
    }

    // Getters
    public String getProjetId() { return projetId; }
    public String getNomProjet() { return nomProjet; }
    public String getCreePar() { return creePar; }
    public String getAnneeFiscale() { return anneeFiscale; }
    public String getTypeBudget() { return typeBudget; }
    public String getMinistere() { return ministere; }
    public double getCoutTotal() { return coutTotal; }
    public double getAllocationTotale() { return allocationTotale; }
    public String getObjectifGeneral() { return objectifGeneral; }
    public String getObjectifSpecifique() { return objectifSpecifique; }

    // Setters
    public void setProjetId(String projetId) { this.projetId = projetId; }
    public void setNomProjet(String nomProjet) { this.nomProjet = nomProjet; }
    public void setCreePar(String creePar) { this.creePar = creePar; }
    public void setAnneeFiscale(String anneeFiscale) { this.anneeFiscale = anneeFiscale; }
    public void setTypeBudget(String typeBudget) { this.typeBudget = typeBudget; }
    public void setMinistere(String ministere) { this.ministere = ministere; }
    public void setCoutTotal(double coutTotal) { this.coutTotal = coutTotal; }
    public void setAllocationTotale(double allocationTotale) { this.allocationTotale = allocationTotale; }
    public void setObjectifGeneral(String objectifGeneral) { this.objectifGeneral = objectifGeneral; }
    public void setObjectifSpecifique(String objectifSpecifique) { this.objectifSpecifique = objectifSpecifique; }
}