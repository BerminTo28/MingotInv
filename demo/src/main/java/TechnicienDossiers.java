import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * POJO représentant un dossier technique.
 *
 * Contient les informations d'identification du dossier ainsi qu'une liste
 * d'alinéas (id + montant sollicité).
 */
public class TechnicienDossiers {

    // ============================================================
    //  CHAMPS
    // ============================================================
    private int id;

    private String nomTechnicien;
    private String prenomTechnicien;
    private String mailTechnicien;
    private String projetId;

    private String dateReception;
    private String dateTraitement;
    private String coutTotalProjet;
    private String dateDemarrage;
    private String exerciceFiscal;
    private String numeroRequisition;

    private String beneficiaire;
    private String reference;
    private String phaseTraitement;
    private String documentsSoumis;
    private String remarque;

    /** Liste des alinéas — jamais null (initialisée à vide). */
    private List<Alinea> alineas = new ArrayList<>();

    // ============================================================
    //  CONSTRUCTEURS
    // ============================================================

    /**
     * ✅ NOUVEAU : constructeur vide requis par le Handler corrigé
     *    (extractDossier construit l'objet puis appelle les setters).
     */
    public TechnicienDossiers() {
        // champs String restent null, alineas = new ArrayList<>()
    }

    /** Constructeur avec tous les champs sauf la liste d'alinéas. */
    public TechnicienDossiers(String nomTechnicien, String prenomTechnicien, String mailTechnicien,
                              String projetId, String dateReception, String dateTraitement,
                              String coutTotalProjet, String dateDemarrage, String exerciceFiscal,
                              String numeroRequisition, String beneficiaire, String reference,
                              String phaseTraitement, String documentsSoumis, String remarque,
                              int id) {
        this.nomTechnicien     = nomTechnicien;
        this.prenomTechnicien  = prenomTechnicien;
        this.mailTechnicien    = mailTechnicien;
        this.projetId          = projetId;
        this.dateReception     = dateReception;
        this.dateTraitement    = dateTraitement;
        this.coutTotalProjet   = coutTotalProjet;
        this.dateDemarrage     = dateDemarrage;
        this.exerciceFiscal    = exerciceFiscal;
        this.numeroRequisition = numeroRequisition;
        this.beneficiaire      = beneficiaire;
        this.reference         = reference;
        this.phaseTraitement   = phaseTraitement;
        this.documentsSoumis   = documentsSoumis;
        this.remarque          = remarque;
        this.id                = id;
    }

    /** Constructeur complet avec la liste d'alinéas. */
 public TechnicienDossiers(String nomTechnicien, String prenomTechnicien, String mailTechnicien,
                          String projetId, String dateReception, String dateTraitement,
                          String coutTotalProjet, String dateDemarrage, String exerciceFiscal,
                          String numeroRequisition, String beneficiaire, String reference,
                          String phaseTraitement, String documentsSoumis, String remarque,
                          int id, List<Alinea> alineas) {
    this(nomTechnicien, prenomTechnicien, mailTechnicien, projetId, dateReception, dateTraitement,
         coutTotalProjet, dateDemarrage, exerciceFiscal, numeroRequisition, beneficiaire,
         reference, phaseTraitement, documentsSoumis, remarque, id);

    // ✅ Affectation DIRECTE (pas d'appel de méthode overridable)
    this.alineas = (alineas != null) ? new ArrayList<>(alineas) : new ArrayList<>();
}

    // ============================================================
    //  CLASSE INTERNE : Alinea
    // ============================================================
    public static class Alinea {
        private int alineaId;
        private long montantSollicite;

        public Alinea() {}

        public Alinea(int alineaId, long montantSollicite) {
            this.alineaId         = alineaId;
            this.montantSollicite = montantSollicite;
        }

        public int getAlineaId()              { return alineaId; }
        public void setAlineaId(int id)       { this.alineaId = id; }

        public long getMontantSollicite()     { return montantSollicite; }
        public void setMontantSollicite(long m) { this.montantSollicite = m; }

        @Override
        public String toString() {
            return "Alinea{id=" + alineaId + ", montant=" + montantSollicite + "}";
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Alinea a)) return false;
            return alineaId == a.alineaId && montantSollicite == a.montantSollicite;
        }

        @Override
        public int hashCode() {
            return Objects.hash(alineaId, montantSollicite);
        }
    }

    // ============================================================
    //  MÉTHODES MÉTIER
    // ============================================================

    /** Ajoute un alinéa (avec validation minimale). */
    public void ajouterAlinea(int alineaId, long montant) {
        this.alineas.add(new Alinea(alineaId, montant));
    }

    /** Ajoute un alinéa (variante objet). */
    public void ajouterAlinea(Alinea a) {
        if (a != null) this.alineas.add(a);
    }

    /** Retourne la somme des montants sollicités. */
    public long getMontantTotal() {
        long total = 0;
        for (Alinea a : alineas) {
            if (a != null) total += a.getMontantSollicite();
        }
        return total;
    }

    // ============================================================
    //  GETTERS / SETTERS
    // ============================================================
    public int getId()                                 { return id; }
    public void setId(int id)                          { this.id = id; }

    public String getNomTechnicien()                   { return nomTechnicien; }
    public void setNomTechnicien(String v)             { this.nomTechnicien = v; }

    public String getPrenomTechnicien()                { return prenomTechnicien; }
    public void setPrenomTechnicien(String v)          { this.prenomTechnicien = v; }

    public String getMailTechnicien()                  { return mailTechnicien; }
    public void setMailTechnicien(String v)            { this.mailTechnicien = v; }

    public String getProjetId()                        { return projetId; }
    public void setProjetId(String v)                  { this.projetId = v; }

    public String getDateReception()                   { return dateReception; }
    public void setDateReception(String v)             { this.dateReception = v; }

    public String getDateTraitement()                  { return dateTraitement; }
    public void setDateTraitement(String v)            { this.dateTraitement = v; }

    public String getCoutTotalProjet()                 { return coutTotalProjet; }
    public void setCoutTotalProjet(String v)           { this.coutTotalProjet = v; }

    public String getDateDemarrage()                   { return dateDemarrage; }
    public void setDateDemarrage(String v)             { this.dateDemarrage = v; }

    public String getExerciceFiscal()                  { return exerciceFiscal; }
    public void setExerciceFiscal(String v)            { this.exerciceFiscal = v; }

    public String getNumeroRequisition()               { return numeroRequisition; }
    public void setNumeroRequisition(String v)         { this.numeroRequisition = v; }

    public String getBeneficiaire()                    { return beneficiaire; }
    public void setBeneficiaire(String v)              { this.beneficiaire = v; }

    public String getReference()                       { return reference; }
    public void setReference(String v)                 { this.reference = v; }

    public String getPhaseTraitement()                 { return phaseTraitement; }
    public void setPhaseTraitement(String v)           { this.phaseTraitement = v; }

    public String getDocumentsSoumis()                 { return documentsSoumis; }
    public void setDocumentsSoumis(String v)           { this.documentsSoumis = v; }

    public String getRemarque()                        { return remarque; }
    public void setRemarque(String v)                  { this.remarque = v; }

    /** ✅ Retourne une vue non-modifiable (plus sûr qu'une copie mutable). */
    public List<Alinea> getAlineas() {
        return Collections.unmodifiableList(alineas);
    }

    public void setAlineas(List<Alinea> alineas) {
        this.alineas = (alineas != null) ? new ArrayList<>(alineas) : new ArrayList<>();
    }

    // ============================================================
    //  toString
    // ============================================================
    @Override
    public String toString() {
        return "TechnicienDossiers{" +
                "id=" + id +
                ", projetId='" + projetId + '\'' +
                ", nomTechnicien='" + nomTechnicien + '\'' +
                ", prenomTechnicien='" + prenomTechnicien + '\'' +
                ", mailTechnicien='" + mailTechnicien + '\'' +
                ", dateReception='" + dateReception + '\'' +
                ", dateTraitement='" + dateTraitement + '\'' +
                ", coutTotalProjet='" + coutTotalProjet + '\'' +
                ", dateDemarrage='" + dateDemarrage + '\'' +
                ", exerciceFiscal='" + exerciceFiscal + '\'' +
                ", numeroRequisition='" + numeroRequisition + '\'' +
                ", beneficiaire='" + beneficiaire + '\'' +
                ", reference='" + reference + '\'' +
                ", phaseTraitement='" + phaseTraitement + '\'' +
                ", documentsSoumis='" + documentsSoumis + '\'' +
                ", remarque='" + remarque + '\'' +
                ", alineas=" + alineas +
                '}';
    }
}