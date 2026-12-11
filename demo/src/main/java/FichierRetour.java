    import java.time.LocalDateTime;
    import java.util.ArrayList;
    import java.util.List;

    public class FichierRetour {

        // ==================== IDENTIFICATION ====================
        private String id;
        private String institutionId;
        private String entite;
        private String projetId;
        private String libelleProjet;
        private String codeVisa;
        private String motif;
        private String codeDemande;
        private String nifBeneficiaire;
        private String nomBeneficiaire;
        private long montant;
        private String typeDemande;
        private String exerciceFiscal;
        public String getExerciceFiscal() { return exerciceFiscal; }
        public void setExerciceFiscal(String exerciceFiscal) { this.exerciceFiscal = exerciceFiscal; }
        // ==================== MOTIFS DE RETOUR ====================
        private List<MotifRetour> motifsRetour = new ArrayList<>();

        // ==================== REMARQUES ====================
        private String remarques;

        // ==================== SIGNATURES ====================
        private String responsableSectoriel;
        private String vuEtApprouvePar;

        // ==================== MÉTADONNÉES ====================
        private LocalDateTime dateCreation;
        private String source;
        private String mailUser;

        // ==================== CONSTRUCTEUR ====================
        public FichierRetour() {
            initialiserMotifsParDefaut();
        }

        /**
         * ✅ CORRECTION : Utiliser MotifsRetourDefinitions.MotifDef
         * au lieu de MotifsRetourDefinitions (classe externe)
         */
    private void initialiserMotifsParDefaut() {
        for (MotifsRetourDefinitions.MotifDef def : MotifsRetourDefinitions.TOUS_LES_MOTIFS) {
            MotifRetour motifRetour = new MotifRetour(def.code(), def.libelle());
            //           ↑
            //   Nom différent : "motifRetour"
            motifsRetour.add(motifRetour);
        }
    }

        // ==================== GETTERS / SETTERS ====================

        public String getId() { return id; }
        public void setId(String id) { this.id = id; }

        public String getInstitutionId() { return institutionId; }
        public void setInstitutionId(String institutionId) { this.institutionId = institutionId; }

        public String getEntite() { return entite; }
        public void setEntite(String entite) { this.entite = entite; }

        public String getProjetId() { return projetId; }
        public void setProjetId(String projetId) { this.projetId = projetId; }

        public String getLibelleProjet() { return libelleProjet; }
        public void setLibelleProjet(String libelleProjet) { this.libelleProjet = libelleProjet; }

        public String getCodeVisa() { return codeVisa; }
        public void setCodeVisa(String codeVisa) { this.codeVisa = codeVisa; }

        public String getMotif() { return motif; }
        public void setMotif(String motif) { this.motif = motif; }

        public String getCodeDemande() { return codeDemande; }
        public void setCodeDemande(String codeDemande) { this.codeDemande = codeDemande; }

        public String getNifBeneficiaire() { return nifBeneficiaire; }
        public void setNifBeneficiaire(String nifBeneficiaire) { this.nifBeneficiaire = nifBeneficiaire; }

        public String getNomBeneficiaire() { return nomBeneficiaire; }
        public void setNomBeneficiaire(String nomBeneficiaire) { this.nomBeneficiaire = nomBeneficiaire; }

        public long getMontant() { return montant; }
        public void setMontant(long montant) { this.montant = montant; }

        public String getTypeDemande() { return typeDemande; }
        public void setTypeDemande(String typeDemande) { this.typeDemande = typeDemande; }

        public List<MotifRetour> getMotifsRetour() { return motifsRetour; }
        public void setMotifsRetour(List<MotifRetour> motifsRetour) { this.motifsRetour = motifsRetour; }

        public String getRemarques() { return remarques; }
        public void setRemarques(String remarques) { this.remarques = remarques; }

        public String getResponsableSectoriel() { return responsableSectoriel; }
        public void setResponsableSectoriel(String responsableSectoriel) { this.responsableSectoriel = responsableSectoriel; }

        public String getVuEtApprouvePar() { return vuEtApprouvePar; }
        public void setVuEtApprouvePar(String vuEtApprouvePar) { this.vuEtApprouvePar = vuEtApprouvePar; }

        public LocalDateTime getDateCreation() { return dateCreation; }
        public void setDateCreation(LocalDateTime dateCreation) { this.dateCreation = dateCreation; }

        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }

        public String getMailUser() { return mailUser; }
        public void setMailUser(String mailUser) { this.mailUser = mailUser; }

        // ==================== MÉTHODES UTILITAIRES ====================

        public MotifRetour getMotifByCode(String code) {
            return motifsRetour.stream()
                    .filter(m -> m.getCode().equals(code))
                    .findFirst()
                    .orElse(null);
        }

        public int getNbMotifsCoches() {
            return (int) motifsRetour.stream()
                    .filter(MotifRetour::isCoche)
                    .count();
        }

        public List<MotifRetour> getMotifsCoches() {
            return motifsRetour.stream()
                    .filter(MotifRetour::isCoche)
                    .toList();
        }

        // ==================== TO STRING ====================
        @Override
        public String toString() {
            return "FichierRetour{" +
                    "id='" + id + '\'' +
                    ", entite='" + entite + '\'' +
                    ", projetId='" + projetId + '\'' +
                    ", codeDemande='" + codeDemande + '\'' +
                    ", motifsCoches=" + getNbMotifsCoches() +
                    '}';
        }
    }