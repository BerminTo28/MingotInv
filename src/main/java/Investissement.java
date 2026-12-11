import java.util.ArrayList;
import java.util.List;

public class Investissement {
    private int id;
    private String exerciceFiscal;
    private String departement;
    private String projetId;
    private String libelle;
    private int chapitre;
    private long coutAnnuel;
    private int section;
    private int programme;
    private int pouvoir;
    private String grandChantier;
    private int secteur;
    private int entite;
    private long ttAllocations;
    private int alineaId;
    private String dureeProjet;
    private String projetNomYear;
    @Deprecated
    private String bailleur; 

    private List<BailleurMontant> bailleursMontants = new ArrayList<>(); 

    private String importedBy;
    private String activite;

    // --- Getters / Setters ---

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getExerciceFiscal() { return exerciceFiscal; }
    public void setExerciceFiscal(String exerciceFiscal) { this.exerciceFiscal = exerciceFiscal; }

    public String getDepartement() { return departement; }
    public void setDepartement(String departement) { this.departement = departement; }

    public String getProjetId() { return projetId; }
    public void setProjetId(String projetId) { this.projetId = projetId; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public int getChapitre() { return chapitre; }
    public void setChapitre(int chapitre) { this.chapitre = chapitre; }

    public int getSection() { return section; }
    public void setSection(int section) { this.section = section; }

    public int getProgramme() { return programme; }
    public void setProgramme(int programme) { this.programme = programme; }

    public int getPouvoir() { return pouvoir; }
    public void setPouvoir(int pouvoir) { this.pouvoir = pouvoir; }

    public int getSecteur() { return secteur; }
    public void setSecteur(int secteur) { this.secteur = secteur; }

    public int getEntite() { return entite; }
    public void setEntite(int entite) { this.entite = entite; }

    public long getTtAllocations() { return ttAllocations; }
    public void setTtAllocations(long ttAllocations) { this.ttAllocations = ttAllocations; }

    public int getAlineaId() { return alineaId; }
    public void setAlineaId(int alineaId) { this.alineaId = alineaId; }

    public String getDureeProjet() { return dureeProjet; }
    public void setDureeProjet(String dureeProjet) { this.dureeProjet = dureeProjet; }

    @Deprecated
    public String getBailleur() { return bailleur; }
    @Deprecated
    public void setBailleur(String bailleur) { this.bailleur = bailleur; }

    public List<BailleurMontant> getBailleursMontants() { return bailleursMontants; }
    public void setBailleursMontants(List<BailleurMontant> bailleursMontants) { 
        this.bailleursMontants = bailleursMontants != null ? bailleursMontants : new ArrayList<>(); 
    }

    public void ajouterBailleurMontant(String sigleBailleur, long montant) {
        this.bailleursMontants.add(new BailleurMontant(sigleBailleur, montant));
    }

    public String getGrandChantier() { return grandChantier; }
    public void setGrandChantier(String grandChantier) { this.grandChantier = grandChantier; }

    public String getImportedBy() { return importedBy; }
    public void setImportedBy(String importedBy) { this.importedBy = importedBy; }
   
    public long getCoutAnnuel(){return coutAnnuel;}
    public void setCoutAnnuel(long coutAnnuel){this.coutAnnuel=coutAnnuel;}

    public String getActivite() { return activite; }
    public void setActivite(String activite) { this.activite = activite; }

    public String getProjetNomYear(){return projetNomYear;}
    public void setProjetNomYear(String projetNomYear){this.projetNomYear=projetNomYear;}

    public String construireProjetNomYear() {
        String nom = (libelle != null && !libelle.isBlank()) ? libelle.trim() : projetId;
        String ex = (exerciceFiscal != null && !exerciceFiscal.isBlank()) ? exerciceFiscal.trim() : "";
        if (nom == null || nom.isBlank()) {
            return ex;
        }
        return ex.isEmpty() ? nom : nom + " (" + ex + ")";
    }
}