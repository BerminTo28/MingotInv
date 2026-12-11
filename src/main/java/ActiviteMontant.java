public class ActiviteMontant {

    private long id;
    private String projetId;
    private String nom;
    private long montant;
    
    public ActiviteMontant() {
    }

    public ActiviteMontant(String nom, long montant) {
        this.nom = nom;
        this.montant = montant;
    }

    public ActiviteMontant(long id, String nom, long montant) {
        this.id = id;
        this.nom = nom;
        this.montant = montant;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public long getMontant() {
        return montant;
    }

    public void setMontant(long montant) {
        this.montant = montant;
    }
    public String getProjetId(){
        return projetId;
    }
    public void setProjetId(String projetId){
        this.projetId=projetId;
    }
}