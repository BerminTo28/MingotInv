public class Departement {
    private String code;
    private String nom;
    private String region;

    public Departement(String code, String nom, String region) {
        this.code = code;
        this.nom = nom;
        this.region = region;
    }

    public String getCode() {
        return code;
    }

    public String getNom() {
        return nom;
    }

    public String getRegion() {
        return region;
    }

    public void setCode(String code) {
        this.code = code;
    }
    public void setNom(String nom) {
        this.nom = nom;
    }
    public void setRegion(String region) {
        this.region = region;   }
}
