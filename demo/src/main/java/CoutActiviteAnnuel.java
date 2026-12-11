public class CoutActiviteAnnuel {

    private long id;              // ← AJOUT
    private String anneeFiscale;
    private String projetId;
    private String activite;
    private long coutAnnuelActivite;

    public CoutActiviteAnnuel() {}

    public CoutActiviteAnnuel(String anneeFiscale, String projetId,
                              String activite, long coutAnnuelActivite) {
        this.anneeFiscale = anneeFiscale;
        this.projetId = projetId;
        this.activite = activite;
        this.coutAnnuelActivite = coutAnnuelActivite;
    }

    public long getId() { return id; }                 // ← AJOUT
    public void setId(long id) { this.id = id; }       // ← AJOUT

    public String getExerciceBudgetaire() { return anneeFiscale; }
    public String getProjetId() { return projetId; }
    public String getActivite() { return activite; }
    public long getCoutAnnuelActivite() { return coutAnnuelActivite; }

    public void setExerciceBudgetaire(String anneeFiscale) { this.anneeFiscale = anneeFiscale; }
    public void setProjetId(String projetId) { this.projetId = projetId; }
    public void setActivite(String activite) { this.activite = activite; }
    public void setCoutAnnuelActivite(long coutAnnuelActivite) { this.coutAnnuelActivite = coutAnnuelActivite; }
}