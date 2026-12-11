import java.util.ArrayList;
import java.util.List;

public class GuideConformite {

    // ==================== IDENTIFICATION DU DOSSIER ====================
    private String id;
    private String exerciceFiscal;
    private String entite;
    private String projetId;
    private String motif;
    private String libelle;
    private String numeroRequisition;
    private String beneficiaire;
    private String matriculeFiscal;
    private int etapeId;
    private int alinea;
    private String nomAlinea;
    private long montant;
// ✅ Numéro de l'article (saisi par l'utilisateur)
   private int article;
    private String technicienAnalyse;
    // ==================== PIÈCES JUSTIFICATIVES ====================
    private List<PieceJustificative> pieces = new ArrayList<>();

    // ==================== TYPE D'AUTORISATION ====================
    private boolean demandeSurFacture;
    private boolean demandeSurMarche;

    // ==================== CONCLUSION ====================
    private String conclusion;   // "OUI", "NON", "RESERVES"
    private String observations;

    // ==================== CONSTRUCTEUR ====================
    public GuideConformite() {
        initialiserPiecesParDefaut();
    }

    private void initialiserPiecesParDefaut() {
        for (PiecesJustificatives.Piece p : PiecesJustificatives.TOUTES_LES_PIECES) {
            PieceJustificative piece = new PieceJustificative(p.code(), p.libelle(), p.type());
            piece.setConforme(p.parDefaut());
            pieces.add(piece);
        }
    }

    // ==================== GETTERS / SETTERS ====================

    public String getTechnicienAnalyse() { return technicienAnalyse; }
    public void setTechnicienAnalyse(String technicienAnalyse) {
    this.technicienAnalyse = technicienAnalyse;
    }
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
public long getMontant(){return montant;}
public void setMontant(long montant){this.montant=montant;}
    // --- Exercice fiscal ---
    public String getExerciceFiscal() { return exerciceFiscal; }
    public void setExerciceFiscal(String exerciceFiscal) { this.exerciceFiscal = exerciceFiscal; }
public String getNomAlinea() { return nomAlinea; }
public void setNomAlinea(String nomAlinea) { this.nomAlinea = nomAlinea; }

public int getArticle() { return article; }
public void setArticle(int article) { this.article = article; }
    // --- Entité ---
    public String getEntite() { return entite; }
    public void setEntite(String entite) { this.entite = entite; }

    // --- Projet ID ---
    public String getProjetId() { return projetId; }
    public void setProjetId(String projetId) { this.projetId = projetId; }

    // --- Motif ---
    public String getMotif() { return motif; }
    public void setMotif(String motif) { this.motif = motif; }

    // --- Libellé ---
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    // --- Numéro de réquisition ---
    public String getNumeroRequisition() { return numeroRequisition; }
    public void setNumeroRequisition(String numeroRequisition) { this.numeroRequisition = numeroRequisition; }

    // --- Bénéficiaire ---
    public String getBeneficiaire() { return beneficiaire; }
    public void setBeneficiaire(String beneficiaire) { this.beneficiaire = beneficiaire; }

    // --- Matricule fiscal ---
    public String getMatriculeFiscal() { return matriculeFiscal; }
    public void setMatriculeFiscal(String matriculeFiscal) { this.matriculeFiscal = matriculeFiscal; }

    // --- Étape ID ---
    public int getEtapeId() { return etapeId; }
    public void setEtapeId(int etapeId) { this.etapeId = etapeId; }

    // --- Alinéa ---
    public int getAlinea() { return alinea; }
    public void setAlinea(int alinea) { this.alinea = alinea; }

    // --- Pièces justificatives ---
    public List<PieceJustificative> getPieces() { return pieces; }
    public void setPieces(List<PieceJustificative> pieces) { this.pieces = pieces; }

    // --- Type d'autorisation ---
    public boolean isDemandeSurFacture() { return demandeSurFacture; }
    public void setDemandeSurFacture(boolean demandeSurFacture) { this.demandeSurFacture = demandeSurFacture; }

    public boolean isDemandeSurMarche() { return demandeSurMarche; }
    public void setDemandeSurMarche(boolean demandeSurMarche) { this.demandeSurMarche = demandeSurMarche; }

    // --- Conclusion ---
    public String getConclusion() { return conclusion; }
    public void setConclusion(String conclusion) { this.conclusion = conclusion; }

    // --- Observations ---
    public String getObservations() { return observations; }
    public void setObservations(String observations) { this.observations = observations; }

    // ==================== MÉTHODES UTILITAIRES ====================

    /**
     * Récupère une pièce par son code.
     */
    public PieceJustificative getPieceByCode(String code) {
        return pieces.stream()
                .filter(p -> p.getCode().equals(code))
                .findFirst()
                .orElse(null);
    }

    /**
     * Récupère les pièces d'un type donné ("FACTURE" ou "MARCHE").
     */
    public List<PieceJustificative> getPiecesByType(String type) {
        return pieces.stream()
                .filter(p -> p.getType().equals(type))
                .toList();
    }

    /**
     * Vérifie si toutes les pièces fournies sont conformes.
     */
    public boolean isDossierConforme() {
        return pieces.stream()
                .filter(PieceJustificative::isFourni)
                .allMatch(PieceJustificative::isConforme);
    }

    /**
     * Compte le nombre de pièces fournies.
     */
    public int getNbPiecesFournies() {
        return (int) pieces.stream()
                .filter(PieceJustificative::isFourni)
                .count();
    }

    /**
     * Compte le nombre de pièces conformes.
     */
    public int getNbPiecesConformes() {
        return (int) pieces.stream()
                .filter(PieceJustificative::isConforme)
                .count();
    }

    /**
     * Compte le nombre de pièces non conformes.
     */
    public int getNbPiecesNonConformes() {
        return (int) pieces.stream()
                .filter(PieceJustificative::isNonConforme)
                .count();
    }

    /**
     * Compte le nombre de pièces sans objet.
     */
    public int getNbPiecesSansObjet() {
        return (int) pieces.stream()
                .filter(PieceJustificative::isSansObjet)
                .count();
    }

    /**
     * Réinitialise toutes les pièces à leur état par défaut.
     */
    public void reinitialiserPieces() {
        pieces.clear();
        initialiserPiecesParDefaut();
    }

    /**
     * Vérifie si le dossier est complet (toutes les pièces requises fournies).
     */
    public boolean isDossierComplet() {
        return pieces.stream()
                .filter(p -> !p.isSansObjet())
                .allMatch(PieceJustificative::isFourni);
    }

    // ==================== TO STRING ====================
    @Override
    public String toString() {
        return "GuideConformite{" +
                "exerciceFiscal='" + exerciceFiscal + '\'' +
                ", entite='" + entite + '\'' +
                ", projetId='" + projetId + '\'' +
                ", motif='" + motif + '\'' +
                ", libelle='" + libelle + '\'' +
                ", numeroRequisition='" + numeroRequisition + '\'' +
                ", beneficiaire='" + beneficiaire + '\'' +
                ", matriculeFiscal='" + matriculeFiscal + '\'' +
                ", etapeId=" + etapeId +
                ", alinea=" + alinea +
                ", pieces=" + pieces.size() +
                ", demandeSurFacture=" + demandeSurFacture +
                ", demandeSurMarche=" + demandeSurMarche +
                ", conclusion='" + conclusion + '\'' +
                ", observations='" + observations + '\'' +
                '}';
    }
}