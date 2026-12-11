
public class ReamenagementLigne {

    public static final String SENS_SOURCE = "SOURCE";
    public static final String SENS_DEST   = "DEST";

    private int id;
    private int reamenagementId;
    private String sens;  
    private int alineaId;
    private long montant;

    public ReamenagementLigne() { }

    public ReamenagementLigne(String sens, int alineaId, long montant) {
        this.sens = sens;
        this.alineaId = alineaId;
        this.montant = montant;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getReamenagementId() { return reamenagementId; }
    public void setReamenagementId(int reamenagementId) { this.reamenagementId = reamenagementId; }

    public String getSens() { return sens; }
    public void setSens(String sens) { this.sens = sens; }

    public int getAlineaId() { return alineaId; }
    public void setAlineaId(int alineaId) { this.alineaId = alineaId; }

    public long getMontant() { return montant; }
    public void setMontant(long montant) { this.montant = montant; }

    public boolean isSource() { return SENS_SOURCE.equalsIgnoreCase(sens); }
    public boolean isDest()   { return SENS_DEST.equalsIgnoreCase(sens); }

    @Override
    public String toString() {
        return "ReamenagementLigne{id=" + id + ", reamenagementId=" + reamenagementId
                + ", sens='" + sens + "', alineaId=" + alineaId + ", montant=" + montant + '}';
    }
}