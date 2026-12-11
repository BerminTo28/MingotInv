import java.util.ArrayList;
import java.util.Date;
import java.util.List;


public class Reamenagement {

    public enum Type {
        INTRA, 
        INTER  
    }

    private int id;
    private Type type;
    private String exerciceFiscal;

    // --- Côté source (débit) ---
    private String projetIdSource;
    private Integer alineaSource;                  // ✅ AJOUT

    // --- Côté destination (crédit) ---
    private String projetIdDestination;

    // --- Montants ---
    private long montantAlloue;
    private long montantAutorise;
    private long montantEngage;
    private long montantDecaisse;
    private long montantTotalTransfert;

    // --- Métadonnées ---
    private String motif;
    private String typeBailleur;
    private String importedBy;
    private Date dateCreation;


    private List<ReamenagementLigne> lignes = new ArrayList<>();   // ✅ AJOUT

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }

    public String getExerciceFiscal() { return exerciceFiscal; }
    public void setExerciceFiscal(String exerciceFiscal) { this.exerciceFiscal = exerciceFiscal; }

    public String getProjetIdSource() { return projetIdSource; }
    public void setProjetIdSource(String projetIdSource) { this.projetIdSource = projetIdSource; }

    public Integer getAlineaSource() { return alineaSource; }
    public void setAlineaSource(Integer alineaSource) { this.alineaSource = alineaSource; }

    public String getProjetIdDestination() { return projetIdDestination; }
    public void setProjetIdDestination(String projetIdDestination) {
        this.projetIdDestination = projetIdDestination;
    }

    public long getMontantAlloue() { return montantAlloue; }
    public void setMontantAlloue(long montantAlloue) { this.montantAlloue = montantAlloue; }

    public long getMontantAutorise() { return montantAutorise; }
    public void setMontantAutorise(long montantAutorise) { this.montantAutorise = montantAutorise; }

    public long getMontantEngage() { return montantEngage; }
    public void setMontantEngage(long montantEngage) { this.montantEngage = montantEngage; }

    public long getMontantDecaisse() { return montantDecaisse; }
    public void setMontantDecaisse(long montantDecaisse) { this.montantDecaisse = montantDecaisse; }

    public long getMontantTotalTransfert() { return montantTotalTransfert; }
    public void setMontantTotalTransfert(long montantTotalTransfert) {
        this.montantTotalTransfert = montantTotalTransfert;
    }

    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }

    public String getTypeBailleur() { return typeBailleur; }
    public void setTypeBailleur(String typeBailleur) { this.typeBailleur = typeBailleur; }

    public String getImportedBy() { return importedBy; }
    public void setImportedBy(String importedBy) { this.importedBy = importedBy; }

    public Date getDateCreation() { return dateCreation; }
    public void setDateCreation(Date dateCreation) { this.dateCreation = dateCreation; }

    // ✅ AJOUT
    public List<ReamenagementLigne> getLignes() { return lignes; }
    public void setLignes(List<ReamenagementLigne> lignes) {
        this.lignes = (lignes == null) ? new ArrayList<>() : lignes;
    }

    /** Ajoute une ligne à ce réaménagement. */
    public void ajouterLigne(ReamenagementLigne ligne) {
        if (ligne == null) return;
        this.lignes.add(ligne);
    }

    // ============================================================
    //  Helpers
    // ============================================================
    public static String extraireProgramme(String projetId) {
        if (projetId == null) return null;
        String p = projetId.trim();
        return (p.length() >= 9) ? p.substring(0, 9) : p;
    }

    public boolean estValide() {
        if (exerciceFiscal == null || projetIdSource == null) return false;
        if (alineaSource == null || alineaSource <= 0) return false;
        if (montantTotalTransfert <= 0) return false;

        if (type == Type.INTRA) {
            if (projetIdDestination != null
                    && !projetIdDestination.equals(projetIdSource)) return false;
        } else if (type == Type.INTER) {
            if (projetIdDestination == null) return false;
            String progSrc = extraireProgramme(projetIdSource);
            String progDst = extraireProgramme(projetIdDestination);
            if (progSrc == null || !progSrc.equals(progDst)) return false;
        }
        return true;
    }

    @Override
    public String toString() {
        return "Reamenagement{" +
                "id=" + id +
                ", type=" + type +
                ", projetIdSource='" + projetIdSource + '\'' +
                ", alineaSource=" + alineaSource +
                ", projetIdDestination='" + projetIdDestination + '\'' +
                ", exerciceFiscal='" + exerciceFiscal + '\'' +
                ", montantTotalTransfert=" + montantTotalTransfert +
                ", lignes=" + (lignes == null ? 0 : lignes.size()) +
                '}';
    }
}