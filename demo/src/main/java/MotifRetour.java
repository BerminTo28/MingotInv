public class MotifRetour {

    private String code;
    private String libelle;
    private boolean coche;

    public MotifRetour() {}

    public MotifRetour(String code, String libelle) {
        this.code = code;
        this.libelle = libelle;
        this.coche = false;
    }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public boolean isCoche() { return coche; }
    public void setCoche(boolean coche) { this.coche = coche; }
}