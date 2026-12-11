import java.util.ArrayList;
import java.util.List;


public class Projet {

    private int id;
    private String projetId;
    private String exerciceFiscal;
    private String libelleProjet;
    private String entite;
    private String bailleurId;
    private String typeBailleur;
    private String importedBy;
    private String raisonProjet;
    private List<ProjetAlinea> lignes; 

    private long montantAlloue;
    private long montantEngage;
    private long montantAutorise;
    private long montantDecaisse;

    public Projet() {
        this.lignes = new ArrayList<>();
    }

    public Projet(String projetId, String exerciceFiscal) {
        this();
        this.projetId = projetId;
        this.exerciceFiscal = exerciceFiscal;
    }


    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getProjetId() { return projetId; }
    public void setProjetId(String projetId) { this.projetId = projetId; }

    public String getExerciceFiscal() { return exerciceFiscal; }
    public void setExerciceFiscal(String exerciceFiscal) { this.exerciceFiscal = exerciceFiscal; }

    public String getLibelleProjet() { return libelleProjet; }
    public void setLibelleProjet(String libelleProjet) { this.libelleProjet = libelleProjet; }

    public String getEntite() { return entite; }
    public void setEntite(String entite) { this.entite = entite; }

    public String getBailleurId() { return bailleurId; }
    public void setBailleurId(String bailleurId) { this.bailleurId = bailleurId; }

    public String getTypeBailleur() { return typeBailleur; }
    public void setTypeBailleur(String typeBailleur) { this.typeBailleur = typeBailleur; }

    public String getImportedBy() { return importedBy; }
    public void setImportedBy(String importedBy) { this.importedBy = importedBy; }

    public List<ProjetAlinea> getLignes() { return lignes; }
    public void setLignes(List<ProjetAlinea> lignes) {
        this.lignes = (lignes != null) ? lignes : new ArrayList<>();
        recalculerAgregats();
    }

    public long getMontantAlloue() { return montantAlloue; }
    public long getMontantEngage() { return montantEngage; }
    public long getMontantAutorise() { return montantAutorise; }
    public long getMontantDecaisse() { return montantDecaisse; }

    public String getRaisonProjet() { return raisonProjet; }
    public void setRaisonProjet(String raisonProjet) { this.raisonProjet = raisonProjet; }
    public void recalculerAgregats() {
        long alloue = 0, engage = 0, autorise = 0, decaisse = 0;
        for (ProjetAlinea l : lignes) {
            if (l == null) continue;
            alloue += l.getMontantAlloue();
            engage += l.getMontantEngage();
            autorise += l.getMontantAutorise();
            decaisse += l.getMontantDecaisse();
        }
        this.montantAlloue = alloue;
        this.montantEngage = engage;
        this.montantAutorise = autorise;
        this.montantDecaisse = decaisse;
    }

    public String valider() {
        if (lignes == null || lignes.isEmpty()) {
            return "Aucune ligne à valider.";
        }
        for (ProjetAlinea l : lignes) {
            String err = validerLigne(l);
            if (err != null) return err;
        }
        return null;
    }


    public static String validerLigne(ProjetAlinea l) {
        if (l == null) return "Ligne null.";

        long alloue   = l.getMontantAlloue();
        long engage   = l.getMontantEngage();
        long autorise = l.getMontantAutorise();
        long decaisse = l.getMontantDecaisse();

        if (alloue < 0 || engage < 0 || autorise < 0 || decaisse < 0) {
            return "Alinéa " + l.getAlinea() + " : montants négatifs interdits.";
        }
        if (engage > alloue) {
            return "Alinéa " + l.getAlinea()
                    + " : montantEngage (" + engage + ") > montantAlloue (" + alloue + ").";
        }
        if (autorise > alloue) {
            return "Alinéa " + l.getAlinea()
                    + " : montantAutorise (" + autorise + ") > montantAlloue (" + alloue + ").";
        }
        if (decaisse > alloue) {
            return "Alinéa " + l.getAlinea()
                    + " : montantDecaisse (" + decaisse + ") > montantAlloue (" + alloue + ").";
        }
        if (autorise > engage) {
            return "Alinéa " + l.getAlinea()
                    + " : montantAutorise (" + autorise + ") > montantEngage (" + engage + ").";
        }
        return null;
    }


  
}