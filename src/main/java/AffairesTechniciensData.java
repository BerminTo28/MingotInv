import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import javax.sql.DataSource;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.TypeFactory;

public class AffairesTechniciensData {

    private final DataSource dataSource;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AffairesTechniciensData() {
        this.dataSource = DatabaseConnection.getInstance().getDataSource();
    }

    public AffairesTechniciensData(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // ==================== INSERT (46 colonnes) ====================
    public boolean insert(AffairesTechniciens affaire) {
        String sql = "INSERT INTO affaires_techniciens (" +
                "projet_id, user_email, nom_utilisateur, prenom_utilisateur, poste_technicien, mail_technicien, " +
                "secteur_responsabilite, entite_responsabilite, origine, secteur, titre_projet, " +
                "total_allocation, montant_alloue_alinea, montant_autorise_alinea, statut_dossier, " +
                "date_debut_analyse, date_fin_analyse, dossier_bloque, action_requise, " +
                "date_transmission_dgb, reference_courrier_sortant, accuse_reception, beneficiaire, " +
                "montant_demande_mpce, date_reception, entite, nom_demandeur, prenom_demandeur, " +
                "sexe_demandeur, nif_demandeur, ninu_demandeur, justification, article_id, " +
                "fournisseur_id, annee_fiscale, type_budget, montant_demande, montant_autorise, " +
                "date_demarrage, taux_execution, numero_requisition, reference, phase_traitement, " +
                "documents_fournis, remarque, alinea) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            // Définition des 46 paramètres
            int idx = 1;
            pstmt.setString(idx++, affaire.getProjetId());
            pstmt.setString(idx++, affaire.getUserEmail());
            pstmt.setString(idx++, affaire.getNomUtilisateur());
            pstmt.setString(idx++, affaire.getPrenomUtilisateur());
            pstmt.setString(idx++, affaire.getPosteTechnicien());
            pstmt.setString(idx++, affaire.getMailTechnicien());
            pstmt.setString(idx++, affaire.getSecteurResponsabilite());
            pstmt.setString(idx++, affaire.getEntiteResponsabilite());
            pstmt.setString(idx++, affaire.getOrigine());
            pstmt.setString(idx++, affaire.getSecteur());
            pstmt.setString(idx++, affaire.getTitreProjet());
            pstmt.setLong(idx++, affaire.getTotalAllocation());

            String alineaJson = objectMapper.writeValueAsString(affaire.getMontantAlloueAlinea());
            pstmt.setString(idx++, alineaJson);

            pstmt.setLong(idx++, affaire.getMontantAutoriseAlinea());
            pstmt.setString(idx++, affaire.getStatutDossier());
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateDebutAnalyse()));
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateFinAnalyse()));
            pstmt.setBoolean(idx++, affaire.isDossierBloque());
            pstmt.setString(idx++, affaire.getActionRequise());
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateTransmissionDGB()));
            pstmt.setString(idx++, affaire.getReferenceCourrierSortant());
            pstmt.setBoolean(idx++, affaire.isAccuseReception());
            pstmt.setString(idx++, affaire.getBeneficiaire());
            pstmt.setLong(idx++, affaire.getMontantDemandeMPCE());
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateReception()));
            pstmt.setString(idx++, affaire.getEntite());
            pstmt.setString(idx++, affaire.getNomDemandeur());
            pstmt.setString(idx++, affaire.getPrenomDemandeur());
            pstmt.setString(idx++, affaire.getSexeDemandeur());
            pstmt.setString(idx++, affaire.getNifDemandeur());
            pstmt.setString(idx++, affaire.getNinuDemandeur());
            pstmt.setString(idx++, affaire.getJustification());
            pstmt.setInt(idx++, affaire.getArticleId());
            pstmt.setString(idx++, affaire.getFournisseurId());
            pstmt.setString(idx++, affaire.getAnneeFiscale());
            pstmt.setString(idx++, affaire.getTypeBudget());
            pstmt.setLong(idx++, affaire.getMontantDemande());
            pstmt.setLong(idx++, affaire.getMontantAutorise());
            pstmt.setString(idx++, affaire.getDateDemarrage());
            pstmt.setString(idx++, affaire.getTauxExecution());
            pstmt.setString(idx++, affaire.getNumeroRequisition());
            pstmt.setString(idx++, affaire.getReference());
            pstmt.setString(idx++, affaire.getPhaseTraitement());

            String docsJson = objectMapper.writeValueAsString(affaire.getDocumentsFournis());
            pstmt.setString(idx++, docsJson);

            pstmt.setString(idx++, affaire.getRemarque());
            pstmt.setInt(idx++, affaire.getAlinea());

            // idx doit être 47 après cette boucle (car on a commencé à 1 et incrémenté 46 fois)
            // Si ce n'est pas le cas, on a un décalage.

            int affectedRows = pstmt.executeUpdate();

            if (affectedRows > 0) {
                try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        affaire.setId(generatedKeys.getInt(1));
                    }
                }
                return true;
            }
            return false;
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur lors de l'insertion : " + e.getMessage());
            return false;
        }
    }

    // ==================== UPDATE (45 SET + 1 WHERE = 46 paramètres) ====================
    public boolean update(AffairesTechniciens affaire) {
        String sql = "UPDATE affaires_techniciens SET " +
                "projet_id = ?, nom_utilisateur = ?, prenom_utilisateur = ?, poste_technicien = ?, mail_technicien = ?, " +
                "secteur_responsabilite = ?, entite_responsabilite = ?, origine = ?, secteur = ?, titre_projet = ?, " +
                "total_allocation = ?, montant_alloue_alinea = ?, montant_autorise_alinea = ?, statut_dossier = ?, " +
                "date_debut_analyse = ?, date_fin_analyse = ?, dossier_bloque = ?, action_requise = ?, " +
                "date_transmission_dgb = ?, reference_courrier_sortant = ?, accuse_reception = ?, beneficiaire = ?, " +
                "montant_demande_mpce = ?, date_reception = ?, entite = ?, nom_demandeur = ?, prenom_demandeur = ?, " +
                "sexe_demandeur = ?, nif_demandeur = ?, ninu_demandeur = ?, justification = ?, article_id = ?, " +
                "fournisseur_id = ?, annee_fiscale = ?, type_budget = ?, montant_demande = ?, montant_autorise = ?, " +
                "date_demarrage = ?, taux_execution = ?, numero_requisition = ?, reference = ?, phase_traitement = ?, " +
                "documents_fournis = ?, remarque = ?, alinea = ? " +
                "WHERE id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            // Définition des 45 paramètres SET (sans user_email)
            int idx = 1;
            pstmt.setString(idx++, affaire.getProjetId());
            // NE PAS METTRE user_email ici
            pstmt.setString(idx++, affaire.getNomUtilisateur());
            pstmt.setString(idx++, affaire.getPrenomUtilisateur());
            pstmt.setString(idx++, affaire.getPosteTechnicien());
            pstmt.setString(idx++, affaire.getMailTechnicien());
            pstmt.setString(idx++, affaire.getSecteurResponsabilite());
            pstmt.setString(idx++, affaire.getEntiteResponsabilite());
            pstmt.setString(idx++, affaire.getOrigine());
            pstmt.setString(idx++, affaire.getSecteur());
            pstmt.setString(idx++, affaire.getTitreProjet());
            pstmt.setLong(idx++, affaire.getTotalAllocation());

            String alineaJson = objectMapper.writeValueAsString(affaire.getMontantAlloueAlinea());
            pstmt.setString(idx++, alineaJson);

            pstmt.setLong(idx++, affaire.getMontantAutoriseAlinea());
            pstmt.setString(idx++, affaire.getStatutDossier());
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateDebutAnalyse()));
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateFinAnalyse()));
            pstmt.setBoolean(idx++, affaire.isDossierBloque());
            pstmt.setString(idx++, affaire.getActionRequise());
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateTransmissionDGB()));
            pstmt.setString(idx++, affaire.getReferenceCourrierSortant());
            pstmt.setBoolean(idx++, affaire.isAccuseReception());
            pstmt.setString(idx++, affaire.getBeneficiaire());
            pstmt.setLong(idx++, affaire.getMontantDemandeMPCE());
            pstmt.setTimestamp(idx++, toTimestamp(affaire.getDateReception()));
            pstmt.setString(idx++, affaire.getEntite());
            pstmt.setString(idx++, affaire.getNomDemandeur());
            pstmt.setString(idx++, affaire.getPrenomDemandeur());
            pstmt.setString(idx++, affaire.getSexeDemandeur());
            pstmt.setString(idx++, affaire.getNifDemandeur());
            pstmt.setString(idx++, affaire.getNinuDemandeur());
            pstmt.setString(idx++, affaire.getJustification());
            pstmt.setInt(idx++, affaire.getArticleId());
            pstmt.setString(idx++, affaire.getFournisseurId());
            pstmt.setString(idx++, affaire.getAnneeFiscale());
            pstmt.setString(idx++, affaire.getTypeBudget());
            pstmt.setLong(idx++, affaire.getMontantDemande());
            pstmt.setLong(idx++, affaire.getMontantAutorise());
            pstmt.setString(idx++, affaire.getDateDemarrage());
            pstmt.setString(idx++, affaire.getTauxExecution());
            pstmt.setString(idx++, affaire.getNumeroRequisition());
            pstmt.setString(idx++, affaire.getReference());
            pstmt.setString(idx++, affaire.getPhaseTraitement());

            String docsJson = objectMapper.writeValueAsString(affaire.getDocumentsFournis());
            pstmt.setString(idx++, docsJson);

            pstmt.setString(idx++, affaire.getRemarque());
            pstmt.setInt(idx++, affaire.getAlinea());

            // Maintenant le 46ème paramètre : WHERE id
            pstmt.setInt(idx++, affaire.getId());

            int affectedRows = pstmt.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur lors de la mise à jour : " + e.getMessage());
            return false;
        }
    }

    // ==================== DELETE ====================
    public boolean delete(int id) {
        String sql = "DELETE FROM affaires_techniciens WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            int affectedRows = pstmt.executeUpdate();
            return affectedRows > 0;
        } catch (SQLException e) {
            System.err.println("❌ Erreur lors de la suppression : " + e.getMessage());
            return false;
        }
    }

    // ==================== READ ====================
    public AffairesTechniciens findById(int id) {
        String sql = "SELECT * FROM affaires_techniciens WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSetToAffaire(rs);
                }
            }
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur findById : " + e.getMessage());
        }
        return null;
    }

    public List<AffairesTechniciens> findAll() {
        List<AffairesTechniciens> list = new ArrayList<>();
        String sql = "SELECT * FROM affaires_techniciens ORDER BY id DESC";
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(mapResultSetToAffaire(rs));
            }
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur findAll : " + e.getMessage());
        }
        return list;
    }

    public List<AffairesTechniciens> findByProjetId(String projetId) {
        List<AffairesTechniciens> list = new ArrayList<>();
        String sql = "SELECT * FROM affaires_techniciens WHERE projet_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, projetId);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAffaire(rs));
                }
            }
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur findByProjetId : " + e.getMessage());
        }
        return list;
    }

    public List<AffairesTechniciens> findByStatut(String statut) {
        List<AffairesTechniciens> list = new ArrayList<>();
        String sql = "SELECT * FROM affaires_techniciens WHERE statut_dossier = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, statut);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAffaire(rs));
                }
            }
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur findByStatut : " + e.getMessage());
        }
        return list;
    }

    public List<AffairesTechniciens> findByTechnicien(String nom, String prenom) {
        List<AffairesTechniciens> list = new ArrayList<>();
        String sql = "SELECT * FROM affaires_techniciens WHERE nom_utilisateur = ? AND prenom_utilisateur = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nom);
            pstmt.setString(2, prenom);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAffaire(rs));
                }
            }
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur findByTechnicien : " + e.getMessage());
        }
        return list;
    }

    public List<AffairesTechniciens> findByUser(String nomUtilisateur) {
        List<AffairesTechniciens> list = new ArrayList<>();
        String sql = "SELECT * FROM affaires_techniciens WHERE nom_utilisateur = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nomUtilisateur);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAffaire(rs));
                }
            }
        } catch (SQLException | JsonProcessingException e) {
            System.err.println("❌ Erreur findByUser : " + e.getMessage());
        }
        return list;
    }

    // ==================== MAPPEUR ====================
    private AffairesTechniciens mapResultSetToAffaire(ResultSet rs) throws SQLException, JsonProcessingException {
        AffairesTechniciens affaire = new AffairesTechniciens();
        affaire.setId(rs.getInt("id"));
        affaire.setProjetId(rs.getString("projet_id"));
        affaire.setUserEmail(rs.getString("user_email"));
        affaire.setNomUtilisateur(rs.getString("nom_utilisateur"));
        affaire.setPrenomUtilisateur(rs.getString("prenom_utilisateur"));
        affaire.setPosteTechnicien(rs.getString("poste_technicien"));
        affaire.setMailTechnicien(rs.getString("mail_technicien"));
        affaire.setSecteurResponsabilite(rs.getString("secteur_responsabilite"));
        affaire.setEntiteResponsabilite(rs.getString("entite_responsabilite"));
        affaire.setOrigine(rs.getString("origine"));
        affaire.setSecteur(rs.getString("secteur"));
        affaire.setTitreProjet(rs.getString("titre_projet"));
        affaire.setTotalAllocation(rs.getLong("total_allocation"));

        String alineaJson = rs.getString("montant_alloue_alinea");
        if (alineaJson != null && !alineaJson.isEmpty()) {
            List<Long> list = objectMapper.readValue(alineaJson,
                    TypeFactory.defaultInstance().constructCollectionType(List.class, Long.class));
            affaire.setMontantAlloueAlinea(list);
        }

        affaire.setMontantAutoriseAlinea(rs.getLong("montant_autorise_alinea"));
        affaire.setStatutDossier(rs.getString("statut_dossier"));
        affaire.setDateDebutAnalyse(toDate(rs.getTimestamp("date_debut_analyse")));
        affaire.setDateFinAnalyse(toDate(rs.getTimestamp("date_fin_analyse")));
        affaire.setDossierBloque(rs.getBoolean("dossier_bloque"));
        affaire.setActionRequise(rs.getString("action_requise"));
        affaire.setDateTransmissionDGB(toDate(rs.getTimestamp("date_transmission_dgb")));
        affaire.setReferenceCourrierSortant(rs.getString("reference_courrier_sortant"));
        affaire.setAccuseReception(rs.getBoolean("accuse_reception"));
        affaire.setBeneficiaire(rs.getString("beneficiaire"));
        affaire.setMontantDemandeMPCE(rs.getLong("montant_demande_mpce"));
        affaire.setDateReception(toDate(rs.getTimestamp("date_reception")));
        affaire.setEntite(rs.getString("entite"));
        affaire.setNomDemandeur(rs.getString("nom_demandeur"));
        affaire.setPrenomDemandeur(rs.getString("prenom_demandeur"));
        affaire.setSexeDemandeur(rs.getString("sexe_demandeur"));
        affaire.setNifDemandeur(rs.getString("nif_demandeur"));
        affaire.setNinuDemandeur(rs.getString("ninu_demandeur"));
        affaire.setJustification(rs.getString("justification"));
        affaire.setArticleId(rs.getInt("article_id"));
        affaire.setFournisseurId(rs.getString("fournisseur_id"));
        affaire.setAnneeFiscale(rs.getString("annee_fiscale"));
        affaire.setTypeBudget(rs.getString("type_budget"));
        affaire.setMontantDemande(rs.getLong("montant_demande"));
        affaire.setMontantAutorise(rs.getLong("montant_autorise"));
        affaire.setDateDemarrage(rs.getString("date_demarrage"));
        affaire.setTauxExecution(rs.getString("taux_execution"));
        affaire.setNumeroRequisition(rs.getString("numero_requisition"));
        affaire.setReference(rs.getString("reference"));
        affaire.setPhaseTraitement(rs.getString("phase_traitement"));

        String docsJson = rs.getString("documents_fournis");
        if (docsJson != null && !docsJson.isEmpty()) {
            List<Object> docList = objectMapper.readValue(docsJson,
                    TypeFactory.defaultInstance().constructCollectionType(List.class, Object.class));
            affaire.setDocumentsFournis(docList);
        }

        affaire.setRemarque(rs.getString("remarque"));
        affaire.setAlinea(rs.getInt("alinea"));
        return affaire;
    }

    // ==================== UTILITAIRES ====================
    private Timestamp toTimestamp(Date date) {
        return date != null ? new Timestamp(date.getTime()) : null;
    }

    private Date toDate(Timestamp timestamp) {
        return timestamp != null ? new Date(timestamp.getTime()) : null;
    }
}