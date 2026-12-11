public class BailleurMontant {
    private String sigleBailleur;
    private long montant;
    private int alineaNum;
    private String activite;
    public BailleurMontant() {}

    public BailleurMontant(String sigleBailleur, long montant) {
        this.sigleBailleur = sigleBailleur;
        this.montant = montant;
    }
    public int getAlineaNum(){return alineaNum;}
    public void setAlineaNum(int alineaNum){this.alineaNum=alineaNum;}

    public String getSigleBailleur() { return sigleBailleur; }
    public void setSigleBailleur(String sigleBailleur) { this.sigleBailleur = sigleBailleur; }

    public long getMontant() { return montant; }
    public void setMontant(long montant) { this.montant = montant; }

    public String getActivite() { return activite; }
    public void setActivite(String activite) { this.activite = activite; }
}