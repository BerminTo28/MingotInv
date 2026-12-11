import java.util.Date;

public class AssignationLoadtz {

    public enum Statut   { NOUVELLE, EN_COURS, TRAITEE, REJETEE, ARCHIVEE }
    public enum Priorite { BASSE, NORMALE, HAUTE, URGENTE }
    private String loadtzEntite;
    private Long   id;
    private Long   loadtzId;
    private String assigneA;
    private String assignePar;
    private String message;
    private String statut   = Statut.NOUVELLE.name();
    private String priorite = Priorite.NORMALE.name();

    private Date dateAssignation;
    private Date dateLecture;
    private Date dateEcheance;
    private Date dateTraitement;

    private String commentaireTraitement;
    private boolean actif = true;

    // --- Champs "joints" (remplis par JOIN, non persistés) ---
    private String loadtzReference;
    private String loadtzNomFichier;
    private String assigneANomComplet;
    private String assigneParNomComplet;

    public AssignationLoadtz() {}

    // getters / setters ...
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getLoadtzEntite(){
        return loadtzEntite;
    }

    public void setLoadtzEntite(String loadtzEntite){
        this.loadtzEntite=loadtzEntite;
    }

    public Long getLoadtzId() { return loadtzId; }
    public void setLoadtzId(Long loadtzId) { this.loadtzId = loadtzId; }

    public String getAssigneA() { return assigneA; }
    public void setAssigneA(String assigneA) { this.assigneA = assigneA; }

    public String getAssignePar() { return assignePar; }
    public void setAssignePar(String assignePar) { this.assignePar = assignePar; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }

    public String getPriorite() { return priorite; }
    public void setPriorite(String priorite) { this.priorite = priorite; }

    public Date getDateAssignation() { return dateAssignation; }
    public void setDateAssignation(Date d) { this.dateAssignation = d; }

    public Date getDateLecture() { return dateLecture; }
    public void setDateLecture(Date d) { this.dateLecture = d; }

    public Date getDateEcheance() { return dateEcheance; }
    public void setDateEcheance(Date d) { this.dateEcheance = d; }

    public Date getDateTraitement() { return dateTraitement; }
    public void setDateTraitement(Date d) { this.dateTraitement = d; }

    public String getCommentaireTraitement() { return commentaireTraitement; }
    public void setCommentaireTraitement(String c) { this.commentaireTraitement = c; }

    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }

    public String getLoadtzReference() { return loadtzReference; }
    public void setLoadtzReference(String s) { this.loadtzReference = s; }

    public String getLoadtzNomFichier() { return loadtzNomFichier; }
    public void setLoadtzNomFichier(String s) { this.loadtzNomFichier = s; }

    public String getAssigneANomComplet() { return assigneANomComplet; }
    public void setAssigneANomComplet(String s) { this.assigneANomComplet = s; }

    public String getAssigneParNomComplet() { return assigneParNomComplet; }
    public void setAssigneParNomComplet(String s) { this.assigneParNomComplet = s; }
}