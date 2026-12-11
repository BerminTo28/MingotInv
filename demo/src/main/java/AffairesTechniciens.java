import java.util.Date;
import java.util.List;

public class AffairesTechniciens {

    private int id;
    private String projetId;
    private String nomUtilisateur;
    private String prenomUtilisateur;
    private String posteTechnicien;
    private String mailTechnicien;
    private String secteurResponsabilite;
    private String entiteResponsabilite;
    private String origine;
    private String secteur;
    private String titreProjet;
    private long totalAllocation;
    private List<Long> montantAlloueAlinea; // Stocké en JSON
    private long montantAutoriseAlinea;
    private String statutDossier;
    private Date dateDebutAnalyse;
    private Date dateFinAnalyse;
    private boolean dossierBloque;
    private String actionRequise;
    private Date dateTransmissionDGB;
    private String referenceCourrierSortant;
    private boolean accuseReception;
    private String beneficiaire;
    private long montantDemandeMPCE;
    private Date dateReception;
    private String entite;
    private String nomDemandeur;
    private String prenomDemandeur;
    private String sexeDemandeur;
    private String nifDemandeur;
    private String ninuDemandeur;
    private String justification;
    private int articleId;
    private String fournisseurId;
    private String anneeFiscale;
    private String typeBudget;
    private long montantDemande;
    private long montantAutorise;
    private String dateDemarrage;
    private String tauxExecution;
    private String numeroRequisition;
    private String reference;
    private String phaseTraitement;
    private List<Object> documentsFournis; // Stocké en JSON
    private String remarque;
    private int alinea;

    // Nouveau champ : email de l'utilisateur propriétaire (lié à User)
    private String userEmail;

    // --- Constructeurs ---

    public AffairesTechniciens() {
    }

    // --- Getters et Setters ---

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getProjetId() {
        return projetId;
    }

    public void setProjetId(String projetId) {
        this.projetId = projetId;
    }

    public String getNomUtilisateur() {
        return nomUtilisateur;
    }

    public void setNomUtilisateur(String nomUtilisateur) {
        this.nomUtilisateur = nomUtilisateur;
    }

    public String getPrenomUtilisateur() {
        return prenomUtilisateur;
    }

    public void setPrenomUtilisateur(String prenomUtilisateur) {
        this.prenomUtilisateur = prenomUtilisateur;
    }

    public String getPosteTechnicien() {
        return posteTechnicien;
    }

    public void setPosteTechnicien(String posteTechnicien) {
        this.posteTechnicien = posteTechnicien;
    }

    public String getMailTechnicien() {
        return mailTechnicien;
    }

    public void setMailTechnicien(String mailTechnicien) {
        this.mailTechnicien = mailTechnicien;
    }

    public String getSecteurResponsabilite() {
        return secteurResponsabilite;
    }

    public void setSecteurResponsabilite(String secteurResponsabilite) {
        this.secteurResponsabilite = secteurResponsabilite;
    }

    public String getEntiteResponsabilite() {
        return entiteResponsabilite;
    }

    public void setEntiteResponsabilite(String entiteResponsabilite) {
        this.entiteResponsabilite = entiteResponsabilite;
    }

    public String getOrigine() {
        return origine;
    }

    public void setOrigine(String origine) {
        this.origine = origine;
    }

    public String getSecteur() {
        return secteur;
    }

    public void setSecteur(String secteur) {
        this.secteur = secteur;
    }

    public String getTitreProjet() {
        return titreProjet;
    }

    public void setTitreProjet(String titreProjet) {
        this.titreProjet = titreProjet;
    }

    public long getTotalAllocation() {
        return totalAllocation;
    }

    public void setTotalAllocation(long totalAllocation) {
        this.totalAllocation = totalAllocation;
    }

    public List<Long> getMontantAlloueAlinea() {
        return montantAlloueAlinea;
    }

    public void setMontantAlloueAlinea(List<Long> montantAlloueAlinea) {
        this.montantAlloueAlinea = montantAlloueAlinea;
    }

    public long getMontantAutoriseAlinea() {
        return montantAutoriseAlinea;
    }

    public void setMontantAutoriseAlinea(long montantAutoriseAlinea) {
        this.montantAutoriseAlinea = montantAutoriseAlinea;
    }

    public String getStatutDossier() {
        return statutDossier;
    }

    public void setStatutDossier(String statutDossier) {
        this.statutDossier = statutDossier;
    }

    public Date getDateDebutAnalyse() {
        return dateDebutAnalyse;
    }

    public void setDateDebutAnalyse(Date dateDebutAnalyse) {
        this.dateDebutAnalyse = dateDebutAnalyse;
    }

    public Date getDateFinAnalyse() {
        return dateFinAnalyse;
    }

    public void setDateFinAnalyse(Date dateFinAnalyse) {
        this.dateFinAnalyse = dateFinAnalyse;
    }

    public boolean isDossierBloque() {
        return dossierBloque;
    }

    public void setDossierBloque(boolean dossierBloque) {
        this.dossierBloque = dossierBloque;
    }

    public String getActionRequise() {
        return actionRequise;
    }

    public void setActionRequise(String actionRequise) {
        this.actionRequise = actionRequise;
    }

    public Date getDateTransmissionDGB() {
        return dateTransmissionDGB;
    }

    public void setDateTransmissionDGB(Date dateTransmissionDGB) {
        this.dateTransmissionDGB = dateTransmissionDGB;
    }

    public String getReferenceCourrierSortant() {
        return referenceCourrierSortant;
    }

    public void setReferenceCourrierSortant(String referenceCourrierSortant) {
        this.referenceCourrierSortant = referenceCourrierSortant;
    }

    public boolean isAccuseReception() {
        return accuseReception;
    }

    public void setAccuseReception(boolean accuseReception) {
        this.accuseReception = accuseReception;
    }

    public String getBeneficiaire() {
        return beneficiaire;
    }

    public void setBeneficiaire(String beneficiaire) {
        this.beneficiaire = beneficiaire;
    }

    public long getMontantDemandeMPCE() {
        return montantDemandeMPCE;
    }

    public void setMontantDemandeMPCE(long montantDemandeMPCE) {
        this.montantDemandeMPCE = montantDemandeMPCE;
    }

    public Date getDateReception() {
        return dateReception;
    }

    public void setDateReception(Date dateReception) {
        this.dateReception = dateReception;
    }

    public String getEntite() {
        return entite;
    }

    public void setEntite(String entite) {
        this.entite = entite;
    }

    public String getNomDemandeur() {
        return nomDemandeur;
    }

    public void setNomDemandeur(String nomDemandeur) {
        this.nomDemandeur = nomDemandeur;
    }

    public String getPrenomDemandeur() {
        return prenomDemandeur;
    }

    public void setPrenomDemandeur(String prenomDemandeur) {
        this.prenomDemandeur = prenomDemandeur;
    }

    public String getSexeDemandeur() {
        return sexeDemandeur;
    }

    public void setSexeDemandeur(String sexeDemandeur) {
        this.sexeDemandeur = sexeDemandeur;
    }

    public String getNifDemandeur() {
        return nifDemandeur;
    }

    public void setNifDemandeur(String nifDemandeur) {
        this.nifDemandeur = nifDemandeur;
    }

    public String getNinuDemandeur() {
        return ninuDemandeur;
    }

    public void setNinuDemandeur(String ninuDemandeur) {
        this.ninuDemandeur = ninuDemandeur;
    }

    public String getJustification() {
        return justification;
    }

    public void setJustification(String justification) {
        this.justification = justification;
    }

    public int getArticleId() {
        return articleId;
    }

    public void setArticleId(int articleId) {
        this.articleId = articleId;
    }

    public String getFournisseurId() {
        return fournisseurId;
    }

    public void setFournisseurId(String fournisseurId) {
        this.fournisseurId = fournisseurId;
    }

    public String getAnneeFiscale() {
        return anneeFiscale;
    }

    public void setAnneeFiscale(String anneeFiscale) {
        this.anneeFiscale = anneeFiscale;
    }

    public String getTypeBudget() {
        return typeBudget;
    }

    public void setTypeBudget(String typeBudget) {
        this.typeBudget = typeBudget;
    }

    public long getMontantDemande() {
        return montantDemande;
    }

    public void setMontantDemande(long montantDemande) {
        this.montantDemande = montantDemande;
    }

    public long getMontantAutorise() {
        return montantAutorise;
    }

    public void setMontantAutorise(long montantAutorise) {
        this.montantAutorise = montantAutorise;
    }

    public String getDateDemarrage() {
        return dateDemarrage;
    }

    public void setDateDemarrage(String dateDemarrage) {
        this.dateDemarrage = dateDemarrage;
    }

    public String getTauxExecution() {
        return tauxExecution;
    }

    public void setTauxExecution(String tauxExecution) {
        this.tauxExecution = tauxExecution;
    }

    public String getNumeroRequisition() {
        return numeroRequisition;
    }

    public void setNumeroRequisition(String numeroRequisition) {
        this.numeroRequisition = numeroRequisition;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public String getPhaseTraitement() {
        return phaseTraitement;
    }

    public void setPhaseTraitement(String phaseTraitement) {
        this.phaseTraitement = phaseTraitement;
    }

    public List<Object> getDocumentsFournis() {
        return documentsFournis;
    }

    public void setDocumentsFournis(List<Object> documentsFournis) {
        this.documentsFournis = documentsFournis;
    }

    public String getRemarque() {
        return remarque;
    }

    public void setRemarque(String remarque) {
        this.remarque = remarque;
    }

    public int getAlinea() {
        return alinea;
    }

    public void setAlinea(int alinea) {
        this.alinea = alinea;
    }

    // --- Getter et Setter pour userEmail (propriétaire) ---

    public String getUserEmail() {
        return userEmail;
    }

    public void setUserEmail(String userEmail) {
        this.userEmail = userEmail;
    }

    // --- Méthode toString (utile pour le débogage) ---

    @Override
    public String toString() {
        return "AffairesTechniciens{" +
                "id=" + id +
                ", projetId='" + projetId + '\'' +
                ", nomUtilisateur='" + nomUtilisateur + '\'' +
                ", prenomUtilisateur='" + prenomUtilisateur + '\'' +
                ", titreProjet='" + titreProjet + '\'' +
                ", statutDossier='" + statutDossier + '\'' +
                ", userEmail='" + userEmail + '\'' +
                '}';
    }
}