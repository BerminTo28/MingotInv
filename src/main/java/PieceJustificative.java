public class PieceJustificative {

    private String code;           // "MARCHE-01"
    private String libelle;        // "Original du marché"
    private String type;           // "FACTURE" ou "MARCHE"
    
    // États des cases à cocher
    private boolean fourni;        // ☑ Fourni
    private boolean conforme;      // ☑ C (Conforme)
    private boolean nonConforme;   // ☑ NC (Non Conforme)
    private boolean sansObjet;     // ☑ S.O. (Sans Objet)

    public PieceJustificative() {}

    public PieceJustificative(String code, String libelle, String type) {
        this.code = code;
        this.libelle = libelle;
        this.type = type;
    }

    // ==================== GETTERS / SETTERS ====================
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public boolean isFourni() { return fourni; }
    public void setFourni(boolean fourni) { this.fourni = fourni; }

    public boolean isConforme() { return conforme; }
    public void setConforme(boolean conforme) { this.conforme = conforme; }

    public boolean isNonConforme() { return nonConforme; }
    public void setNonConforme(boolean nonConforme) { this.nonConforme = nonConforme; }

    public boolean isSansObjet() { return sansObjet; }
    public void setSansObjet(boolean sansObjet) { this.sansObjet = sansObjet; }

    @Override
    public String toString() {
        return "Piece{" + code + " - " + libelle + 
               " | Fourni=" + fourni + 
               " | C=" + conforme + 
               " | NC=" + nonConforme + 
               " | SO=" + sansObjet + "}";
    }
}