public class Ministere {
    private String code;
    private String nom;
    private String sigle;

    public Ministere(String code, String nom, String sigle) {
        this.code = code;
        this.nom = nom;
        this.sigle = sigle;
    }

    public String getCode() {
        return code;
    }

    public String getNom() {
        return nom;
    }

    public String getSigle() {
        return sigle;
    }

    public void setCode(String code) {
        this.code = code;
    }
    public void setNom(String nom) {
        this.nom = nom;
    }
    public void setSigle(String sigle) {
        this.sigle = sigle;
    }
}
