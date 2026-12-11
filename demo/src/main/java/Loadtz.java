import java.io.File;
import java.util.Date;
import java.util.Objects;

/**
 * POJO représentant un envoi ou une réception de fichier.
 * 
 * Utilisé pour tracker les transferts de fichiers entre institutions.
 */
public class Loadtz {

    // ============================================================
    // IDENTIFIANTS
    // ============================================================
    private Long id;                    // identifiant technique (BDD)
    private String code;                // code métier unique du transfert
    private Date dateReception;         // date à laquelle le fichier a été reçu
    private Date dateEnvoi; 
    private String typeBudget;        
    private String referenceDGB; 
    private String referenceMEF;
    private String referenceCorrespondance;          // référence du courrier / document
    private String entite;              // institution émettrice / réceptrice
    private String anneeFiscale;        // exercice budgétaire concerné
    private String objet;               // objet / sujet du transfert

    // ============================================================
    // PROJET ASSOCIÉ
    // ============================================================
    private String projetId;            // code du projet PIP
    private String libelleProjet;       // libellé du projet PIP

    // ============================================================
    // UTILISATEUR
    // ============================================================
    private User user;                  // utilisateur émetteur / récepteur
    private String mailUser;            // email de l'utilisateur (dénormalisé)

    // ============================================================
    // FICHIER
    // ============================================================
    private String typeFichier;         // type métier : "FACTURE", "CONTRAT", ...
    private File typeFile;              // fichier physique (java.io.File)
    private String cheminFichier;       // chemin absolu ou relatif (pour stockage)
    private String nomFichier;          // nom du fichier
    private long tailleFichier;         // taille en octets
    private String mimeType;            // type MIME (application/pdf, ...)

    // ============================================================
    // STATUT / MÉTADONNÉES
    // ============================================================
    private String sens;                // "ENVOI" ou "RECEPTION"
    private String statut;              // "EN_ATTENTE", "TRAITE", "ERREUR", ...
    private String commentaire;         // commentaire libre
    private String source;              // "LOCAL" ou "DISTANT"
    private String typeFiop;  
    // ============================================================
    // CONSTRUCTEURS
    // ============================================================
    public Loadtz() {
        // constructeur par défaut
    }

    public Loadtz(String code, String reference, String entite, Date dateEnvoi) {
        this.code = code;
        this.referenceDGB = reference;
        this.entite = entite;
        this.dateEnvoi = dateEnvoi;
    }

    // ============================================================
    // GETTERS / SETTERS
    // ============================================================
    public String getTypeBudget() { return typeBudget; }
    public void setTypeBudget(String typeBudget) { this.typeBudget = typeBudget; }
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public Date getDateReception() { return dateReception; }
    public void setDateReception(Date dateReception) { this.dateReception = dateReception; }

    public Date getDateEnvoi() { return dateEnvoi; }
    public void setDateEnvoi(Date dateEnvoi) { this.dateEnvoi = dateEnvoi; }

public String getTypeFiop() { return typeFiop; }
public void setTypeFiop(String typeFiop) { this.typeFiop = typeFiop; }

    public String getReference() { return referenceDGB; }
    public void setReference(String reference) { this.referenceDGB = reference; }

    public String getEntite() { return entite; }
    public void setEntite(String entite) { this.entite = entite; }

    public String getAnneeFiscale() { return anneeFiscale; }
    public void setAnneeFiscale(String anneeFiscale) { this.anneeFiscale = anneeFiscale; }

    public String getObjet() { return objet; }
    public void setObjet(String objet) { this.objet = objet; }

    public String getProjetId() { return projetId; }
    public void setProjetId(String projetId) { this.projetId = projetId; }

    public String getLibelleProjet() { return libelleProjet; }
    public void setLibelleProjet(String libelleProjet) { this.libelleProjet = libelleProjet; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getMailUser() { return mailUser; }
    public void setMailUser(String mailUser) { this.mailUser = mailUser; }

    public String getTypeFichier() { return typeFichier; }
    public void setTypeFichier(String typeFichier) { this.typeFichier = typeFichier; }

    public File getTypeFile() { return typeFile; }
    public void setTypeFile(File typeFile) { this.typeFile = typeFile; }

    public String getCheminFichier() { return cheminFichier; }
    public void setCheminFichier(String cheminFichier) { this.cheminFichier = cheminFichier; }

    public String getNomFichier() { return nomFichier; }
    public void setNomFichier(String nomFichier) { this.nomFichier = nomFichier; }

    public long getTailleFichier() { return tailleFichier; }
    public void setTailleFichier(long tailleFichier) { this.tailleFichier = tailleFichier; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public String getSens() { return sens; }
    public void setSens(String sens) { this.sens = sens; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    // ============================================================
    // MÉTHODES UTILITAIRES
    // ============================================================

    /** Indique si le transfert est un envoi. */
    public boolean isEnvoi() {
        return "ENVOI".equalsIgnoreCase(sens);
    }

    public String getReferenceMef() {
        return referenceMEF;
    }
    public void setReferenceMef(String referenceMEF) {
        this.referenceMEF = referenceMEF;
    }
    public String getReferenceCorrespondance() {
        return referenceCorrespondance;
    }
    public void setReferenceCorrespondance(String referenceCorrespondance) {
        this.referenceCorrespondance = referenceCorrespondance;
    }

    /** Indique si le transfert est une réception. */
    public boolean isReception() {
        return "RECEPTION".equalsIgnoreCase(sens)
            || "RÉCEPTION".equalsIgnoreCase(sens);
    }

    /** Indique si un fichier est attaché. */
    public boolean hasFichier() {
        return typeFile != null || (cheminFichier != null && !cheminFichier.isBlank());
    }

    /** Retourne la date effective (réception OU envoi). */
    public Date getDateEffective() {
        return dateReception != null ? dateReception : dateEnvoi;
    }

    /** Formate la taille du fichier en Ko / Mo / Go. */
    public String getTailleFormatee() {
        if (tailleFichier < 1024) return tailleFichier + " o";
        if (tailleFichier < 1024 * 1024) return String.format("%.1f Ko", tailleFichier / 1024.0);
        if (tailleFichier < 1024 * 1024 * 1024) return String.format("%.1f Mo", tailleFichier / (1024.0 * 1024));
        return String.format("%.2f Go", tailleFichier / (1024.0 * 1024 * 1024));
    }

    // ============================================================
    // TO STRING / EQUALS / HASHCODE
    // ============================================================
    @Override
    public String toString() {
        return "Loadtz{" +
                "id=" + id +
                ", code='" + code + '\'' +
                ", dateReception=" + dateReception +
                ", dateEnvoi=" + dateEnvoi +
                ", reference='" + referenceDGB + '\'' +
                ", entite='" + entite + '\'' +
                ", anneeFiscale='" + anneeFiscale + '\'' +
                ", objet='" + objet + '\'' +
                ", projetId='" + projetId + '\'' +
                ", libelleProjet='" + libelleProjet + '\'' +
                ", mailUser='" + mailUser + '\'' +
                ", typeFichier='" + typeFichier + '\'' +
                ", nomFichier='" + nomFichier + '\'' +
                ", tailleFichier=" + tailleFichier +
                ", sens='" + sens + '\'' +
                ", typeFiop='" + typeFiop + '\'' +
                ", statut='" + statut + '\'' +
                ", source='" + source + '\'' +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Loadtz)) return false;
        Loadtz loadtz = (Loadtz) o;
        return Objects.equals(id, loadtz.id)
            && Objects.equals(code, loadtz.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, code);
    }
}