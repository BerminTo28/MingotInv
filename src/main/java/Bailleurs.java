
public class Bailleurs {

    private String nomBailleur;
    private String sigleBailleur;
    private boolean isLocal;
    private String paysOrigine;


    public Bailleurs() {
    }


    public Bailleurs(String nomBailleur, String sigleBailleur,
                     boolean isLocal, String paysOrigine) {
        this.nomBailleur = nomBailleur;
        this.sigleBailleur = sigleBailleur;
        this.isLocal = isLocal;
        this.paysOrigine = paysOrigine;
    }

    // Getters
    public String getNomBailleur() {
        return nomBailleur;
    }

    public String getSigleBailleur() {
        return sigleBailleur;
    }

    public boolean isLocal() {
        return isLocal;
    }

    public String getPaysOrigine() {
        return paysOrigine;
    }

    // Setters
    public void setNomBailleur(String nomBailleur) {
        this.nomBailleur = nomBailleur;
    }

    public void setSigleBailleur(String sigleBailleur) {
        this.sigleBailleur = sigleBailleur;
    }

    public void setLocal(boolean isLocal) {
        this.isLocal = isLocal;
    }

    public void setPaysOrigine(String paysOrigine) {
        this.paysOrigine = paysOrigine;
    }

    // Méthodes pratiques
    public boolean isExterne() {
        return !isLocal;
    }

    public String getTypeBailleur() {
        return isLocal ? "LOCAL" : "EXTERNE";
    }

    public void setTypeBailleur(String type) {
        if (type != null) {
            this.isLocal = "LOCAL".equalsIgnoreCase(type.trim());
        }
    }

}
