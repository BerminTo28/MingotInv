import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TechnicienDossiersData {

    private final DataSource dataSource;

    // Constructeur par défaut (utilise la source de données globale)
    public TechnicienDossiersData() {
        this.dataSource = DatabaseConnection.getInstance().getDataSource();
    }

    // Constructeur avec injection (pour tests ou configuration)
    public TechnicienDossiersData(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // ==================== INSERT (avec détails) ====================
    public boolean insert(TechnicienDossiers dossier) {
        String sqlDossier = "INSERT INTO techniciendossiers (" +
                "nom_technicien, prenom_technicien, mail_technicien, projet_id, " +
                "date_reception, date_traitement, cout_total_projet, date_demarrage, " +
                "exercice_fiscal, numero_requisition, beneficiaire, reference, " +
                "phase_traitement, documents_soumis, remarque) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlDossier, Statement.RETURN_GENERATED_KEYS)) {

            setDossierParameters(ps, dossier);
            int affected = ps.executeUpdate();
            if (affected == 0) {
                System.err.println("❌ Échec de l'insertion du dossier.");
                return false;
            }

            // Récupérer l'ID généré
            try (ResultSet generatedKeys = ps.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    dossier.setId(generatedKeys.getInt(1));
                } else {
                    System.err.println("❌ Aucun ID généré pour le dossier.");
                    return false;
                }
            }

            // Insérer les alinéas
            return insertAlineas(dossier, conn);

        } catch (SQLException e) {
            System.err.println("❌ ERREUR SQL (insert TechnicienDossiers) : " + e.getMessage());
            return false;
        }
    }

    // Insertion en batch des alinéas
    private boolean insertAlineas(TechnicienDossiers dossier, Connection conn) throws SQLException {
        String sqlAlinea = "INSERT INTO alinea (dossier_id, alinea_id, montant_sollicite) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sqlAlinea)) {
            for (TechnicienDossiers.Alinea alinea : dossier.getAlineas()) {
                ps.setInt(1, dossier.getId());
                ps.setInt(2, alinea.getAlineaId());
                ps.setLong(3, alinea.getMontantSollicite());
                ps.addBatch();
            }
            int[] results = ps.executeBatch();
            for (int res : results) {
                if (res == Statement.EXECUTE_FAILED) {
                    System.err.println("❌ Échec de l'insertion d'un alinéa.");
                    return false;
                }
            }
            return true;
        }
    }

    // ==================== UPDATE ====================
    public boolean update(TechnicienDossiers dossier) {
        String sqlDossier = "UPDATE techniciendossiers SET " +
                "nom_technicien = ?, prenom_technicien = ?, mail_technicien = ?, projet_id = ?, " +
                "date_reception = ?, date_traitement = ?, cout_total_projet = ?, date_demarrage = ?, " +
                "exercice_fiscal = ?, numero_requisition = ?, beneficiaire = ?, reference = ?, " +
                "phase_traitement = ?, documents_soumis = ?, remarque = ? " +
                "WHERE id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sqlDossier)) {

            setDossierParameters(ps, dossier);
            ps.setInt(16, dossier.getId());
            int affected = ps.executeUpdate();
            if (affected == 0) {
                System.err.println("❌ Aucun dossier trouvé avec l'ID " + dossier.getId());
                return false;
            }

            // Mettre à jour les alinéas : on les supprime puis on les réinsère
            deleteAlineasByDossierId(dossier.getId(), conn);
            return insertAlineas(dossier, conn);

        } catch (SQLException e) {
            System.err.println("❌ ERREUR SQL (update TechnicienDossiers) : " + e.getMessage());
            return false;
        }
    }

    // ==================== DELETE ====================
    public boolean delete(int id) {
        try (Connection conn = dataSource.getConnection()) {
            // Supprimer d'abord les alinéas (contrainte FK)
            deleteAlineasByDossierId(id, conn);
            // Puis le dossier
            String sql = "DELETE FROM techniciendossiers WHERE id = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, id);
                int affected = ps.executeUpdate();
                return affected > 0;
            }
        } catch (SQLException e) {
            System.err.println("❌ ERREUR SQL (delete TechnicienDossiers) : " + e.getMessage());
            return false;
        }
    }

    // ==================== FIND BY ID ====================
    public TechnicienDossiers findById(int id) {
        String sql = "SELECT * FROM techniciendossiers WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    TechnicienDossiers dossier = mapRowToDossier(rs);
                    dossier.setAlineas(findAlineasByDossierId(id, conn));
                    return dossier;
                }
            }
        } catch (SQLException e) {
            System.err.println("❌ ERREUR SQL (findById TechnicienDossiers) : " + e.getMessage());
        }
        return null;
    }

    // ==================== FIND ALL ====================
    public List<TechnicienDossiers> findAll() {
        List<TechnicienDossiers> dossiers = new ArrayList<>();
        String sql = "SELECT * FROM techniciendossiers ORDER BY id DESC";
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                TechnicienDossiers dossier = mapRowToDossier(rs);
                dossier.setAlineas(findAlineasByDossierId(dossier.getId(), conn));
                dossiers.add(dossier);
            }
        } catch (SQLException e) {
            System.err.println("❌ ERREUR SQL (findAll TechnicienDossiers) : " + e.getMessage());
        }
        return dossiers;
    }

    // ==================== FIND BY PROJET_ID ====================
    public List<TechnicienDossiers> findByProjetId(String projetId) {
        List<TechnicienDossiers> dossiers = new ArrayList<>();
        String sql = "SELECT * FROM techniciendossiers WHERE projet_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, projetId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TechnicienDossiers dossier = mapRowToDossier(rs);
                    dossier.setAlineas(findAlineasByDossierId(dossier.getId(), conn));
                    dossiers.add(dossier);
                }
            }
        } catch (SQLException e) {
            System.err.println("❌ ERREUR SQL (findByProjetId TechnicienDossiers) : " + e.getMessage());
        }
        return dossiers;
    }

    // ==================== MÉTHODES PRIVÉES ====================

    private void setDossierParameters(PreparedStatement ps, TechnicienDossiers dossier) throws SQLException {
        ps.setString(1, dossier.getNomTechnicien());
        ps.setString(2, dossier.getPrenomTechnicien());
        ps.setString(3, dossier.getMailTechnicien());
        ps.setString(4, dossier.getProjetId());
        ps.setString(5, dossier.getDateReception());
        ps.setString(6, dossier.getDateTraitement());
        ps.setString(7, dossier.getCoutTotalProjet());
        ps.setString(8, dossier.getDateDemarrage());
        ps.setString(9, dossier.getExerciceFiscal());
        ps.setString(10, dossier.getNumeroRequisition());
        ps.setString(11, dossier.getBeneficiaire());
        ps.setString(12, dossier.getReference());
        ps.setString(13, dossier.getPhaseTraitement());
        ps.setString(14, dossier.getDocumentsSoumis());
        ps.setString(15, dossier.getRemarque());
    }

    private TechnicienDossiers mapRowToDossier(ResultSet rs) throws SQLException {
        // Le constructeur de TechnicienDossiers n'accepte pas la liste d'alinéas
        // On crée l'objet avec les paramètres de base
        return new TechnicienDossiers(
                rs.getString("nom_technicien"),
                rs.getString("prenom_technicien"),
                rs.getString("mail_technicien"),
                rs.getString("projet_id"),
                rs.getString("date_reception"),
                rs.getString("date_traitement"),
                rs.getString("cout_total_projet"),
                rs.getString("date_demarrage"),
                rs.getString("exercice_fiscal"),
                rs.getString("numero_requisition"),
                rs.getString("beneficiaire"),
                rs.getString("reference"),
                rs.getString("phase_traitement"),
                rs.getString("documents_soumis"),
                rs.getString("remarque"),
                rs.getInt("id")
                // La liste d'alinéas sera chargée ultérieurement
        );
    }

    private List<TechnicienDossiers.Alinea> findAlineasByDossierId(int dossierId, Connection conn) throws SQLException {
        List<TechnicienDossiers.Alinea> alineas = new ArrayList<>();
        String sql = "SELECT alinea_id, montant_sollicite FROM alinea WHERE dossier_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dossierId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    alineas.add(new TechnicienDossiers.Alinea(
                            rs.getInt("alinea_id"),
                            rs.getLong("montant_sollicite")
                    ));
                }
            }
        }
        return alineas;
    }

    private void deleteAlineasByDossierId(int dossierId, Connection conn) throws SQLException {
        String sql = "DELETE FROM alinea WHERE dossier_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dossierId);
            ps.executeUpdate();
        }
    }
}