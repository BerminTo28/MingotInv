import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;


public class GuideConformiteData {

    private static final Logger LOGGER = Logger.getLogger(GuideConformiteData.class.getName());

    private static final String TABLE_GUIDE = "guide_conformite";
    private static final String TABLE_PIECES = "guide_conformite_pieces";

    private final String institutionId;

    public GuideConformiteData(String institutionId) {
        if (institutionId == null || institutionId.isBlank()) {
            throw new IllegalArgumentException("institutionId requis");
        }
        this.institutionId = institutionId;
    }

    // =========================================================
    // CONNEXION
    // =========================================================
    private Connection getConnection() throws SQLException {
        return DatabaseConnection.getInstance().getConnection();
    }

    private void closeIfNeeded(Connection conn) {
        if (conn != null) {
            try { if (!conn.isClosed()) conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    /**
     * ✅ Détermine la source (LOCAL ou REMOTE) en fonction de l'URL de connexion.
     */
    private String getSource(Connection conn) {
        try {
            String url = conn.getMetaData().getURL();
            if (url == null) return "LOCAL";
            return url.contains("localhost") || url.contains("127.0.0.1") ? "LOCAL" : "REMOTE";
        } catch (SQLException e) {
            return "LOCAL";
        }
    }

    // =========================================================
    // CREATE — INSERT
    // =========================================================
    public String enregistrer(GuideConformite guide) throws SQLException {
        if (guide == null) {
            throw new IllegalArgumentException("GuideConformite requis");
        }

        String guideId = UUID.randomUUID().toString();

        Connection conn = null;
        try {
            conn = getConnection();
            boolean autoCommitOriginal = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String insertSql = "INSERT INTO " + TABLE_GUIDE + " ("
        + "institution_id, id, exercice_fiscal, entite, projet_id, motif, libelle, "
        + "numero_requisition, beneficiaire, matricule_fiscal, etape_id, alinea, montant, "
        + "article, nom_alinea, "  // ✅ AJOUTÉ
        + "technicien_analyse, "
        + "demande_sur_facture, demande_sur_marche, conclusion, observations, source) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

                try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                    int i = 1;
                    ps.setString(i++, institutionId);
                    ps.setString(i++, guideId);
                    ps.setString(i++, guide.getExerciceFiscal());
                    ps.setString(i++, guide.getEntite());
                    ps.setString(i++, guide.getProjetId());
                    ps.setString(i++, guide.getMotif());
                    ps.setString(i++, guide.getLibelle());
                    ps.setString(i++, guide.getNumeroRequisition());
                    ps.setString(i++, guide.getBeneficiaire());
                    ps.setString(i++, guide.getMatriculeFiscal());
                    ps.setInt(i++, guide.getEtapeId());
                    ps.setInt(i++, guide.getAlinea());
                    ps.setLong(i++, guide.getMontant());
                    ps.setInt(i++, guide.getArticle());
                    ps.setString(i++, guide.getNomAlinea());
                    ps.setString(i++,guide.getTechnicienAnalyse());
                    ps.setBoolean(i++, guide.isDemandeSurFacture());
                    ps.setBoolean(i++, guide.isDemandeSurMarche());
                    ps.setString(i++, guide.getConclusion());
                    ps.setString(i++, guide.getObservations());
                    ps.setString(i, getSource(conn));
                    ps.executeUpdate();
                }

                enregistrerPieces(conn, guideId, guide.getPieces());

                conn.commit();
                LOGGER.info(() -> "✅ GuideConformite enregistré : " + guideId);
                return guideId;

            } catch (SQLException e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Erreur enregistrer GuideConformite", e);
                throw e;
            } finally {
                conn.setAutoCommit(autoCommitOriginal);
            }

        } finally {
            closeIfNeeded(conn);
        }
    }

    private void enregistrerPieces(Connection conn, String guideId, List<PieceJustificative> pieces)
            throws SQLException {
        if (pieces == null || pieces.isEmpty()) return;

        String sql = "INSERT INTO " + TABLE_PIECES + " ("
                + "institution_id, guide_id, piece_code, libelle, type, "
                + "fourni, conforme, non_conforme, sans_objet) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (PieceJustificative p : pieces) {
                int i = 1;
                ps.setString(i++, institutionId);
                ps.setString(i++, guideId);
                ps.setString(i++, p.getCode());
                ps.setString(i++, p.getLibelle());
                ps.setString(i++, p.getType());
                ps.setBoolean(i++, p.isFourni());
                ps.setBoolean(i++, p.isConforme());
                ps.setBoolean(i++, p.isNonConforme());
                ps.setBoolean(i, p.isSansObjet());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // =========================================================
    // READ — SELECT
    // =========================================================
    public GuideConformite findById(String guideId) throws SQLException {
        if (guideId == null || guideId.isBlank()) return null;

        String sql = "SELECT * FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? AND id = ?";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                ps.setString(2, guideId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        GuideConformite guide = mapResultSetToGuide(rs);
                        guide.setPieces(lirePieces(conn, guideId));
                        return guide;
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findById GuideConformite", e);
            throw e;
        } finally {
            closeIfNeeded(conn);
        }
        return null;
    }

    public List<GuideConformite> findAll() throws SQLException {
        List<GuideConformite> list = new ArrayList<>();
        String sql = "SELECT * FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? ORDER BY exercice_fiscal DESC, numero_requisition";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        GuideConformite guide = mapResultSetToGuide(rs);
                        guide.setPieces(lirePieces(conn, guide.getId()));
                        list.add(guide);
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findAll GuideConformite", e);
            throw e;
        } finally {
            closeIfNeeded(conn);
        }
        return list;
    }

    public List<GuideConformite> findByExercice(String exerciceFiscal) throws SQLException {
        List<GuideConformite> list = new ArrayList<>();
        String sql = "SELECT * FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? AND exercice_fiscal = ? ORDER BY numero_requisition";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                ps.setString(2, exerciceFiscal);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        GuideConformite guide = mapResultSetToGuide(rs);
                        guide.setPieces(lirePieces(conn, guide.getId()));
                        list.add(guide);
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findByExercice", e);
            throw e;
        } finally {
            closeIfNeeded(conn);
        }
        return list;
    }

    public GuideConformite findByNumeroRequisition(String numeroRequisition) throws SQLException {
        String sql = "SELECT * FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? AND numero_requisition = ?";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                ps.setString(2, numeroRequisition);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        GuideConformite guide = mapResultSetToGuide(rs);
                        guide.setPieces(lirePieces(conn, guide.getId()));
                        return guide;
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findByNumeroRequisition", e);
            throw e;
        } finally {
            closeIfNeeded(conn);
        }
        return null;
    }

    private List<PieceJustificative> lirePieces(Connection conn, String guideId) throws SQLException {
        List<PieceJustificative> pieces = new ArrayList<>();
        String sql = "SELECT * FROM " + TABLE_PIECES
                + " WHERE institution_id = ? AND guide_id = ? ORDER BY piece_code";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, institutionId);
            ps.setString(2, guideId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PieceJustificative p = new PieceJustificative();
                    p.setCode(rs.getString("piece_code"));
                    p.setLibelle(rs.getString("libelle"));
                    p.setType(rs.getString("type"));
                    p.setFourni(rs.getBoolean("fourni"));
                    p.setConforme(rs.getBoolean("conforme"));
                    p.setNonConforme(rs.getBoolean("non_conforme"));
                    p.setSansObjet(rs.getBoolean("sans_objet"));
                    pieces.add(p);
                }
            }
        }
        return pieces;
    }

    // =========================================================
    // UPDATE — MODIFIER
    // =========================================================
    public boolean modifier(GuideConformite guide) throws SQLException {
        if (guide == null || guide.getId() == null || guide.getId().isBlank()) {
            throw new IllegalArgumentException("Guide avec ID requis");
        }

        Connection conn = null;
        try {
            conn = getConnection();
            boolean autoCommitOriginal = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String updateSql = "UPDATE " + TABLE_GUIDE + " SET "
        + "exercice_fiscal = ?, entite = ?, projet_id = ?, motif = ?, libelle = ?, "
        + "numero_requisition = ?, beneficiaire = ?, matricule_fiscal = ?, "
        + "etape_id = ?, alinea = ?, montant = ?, "
        + "article = ?, nom_alinea = ?, "  // ✅ AJOUTÉ
        + "technicien_analyse = ?, "
        + "demande_sur_facture = ?, demande_sur_marche = ?, "
        + "conclusion = ?, observations = ?, source = ? "
        + "WHERE institution_id = ? AND id = ?";

                try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
                    int i = 1;
                    ps.setString(i++, guide.getExerciceFiscal());
                    ps.setString(i++, guide.getEntite());
                    ps.setString(i++, guide.getProjetId());
                    ps.setString(i++, guide.getMotif());
                    ps.setString(i++, guide.getLibelle());
                    ps.setString(i++, guide.getNumeroRequisition());
                    ps.setString(i++, guide.getBeneficiaire());
                    ps.setString(i++, guide.getMatriculeFiscal());
                    ps.setInt(i++, guide.getEtapeId());
                    ps.setInt(i++, guide.getAlinea());
                    ps.setLong(i++, guide.getMontant());
                    ps.setInt(i++, guide.getArticle()); 
                    ps.setString(i++, guide.getNomAlinea());
                    ps.setString(i++, guide.getTechnicienAnalyse());
                    ps.setBoolean(i++, guide.isDemandeSurFacture());
                    ps.setBoolean(i++, guide.isDemandeSurMarche());
                    ps.setString(i++, guide.getConclusion());
                    ps.setString(i++, guide.getObservations());
                    ps.setString(i++, getSource(conn));
                    ps.setString(i++, institutionId);
                    ps.setString(i, guide.getId());

                    int updated = ps.executeUpdate();
                    if (updated == 0) {
                        conn.rollback();
                        return false;
                    }
                }

                String deleteSql = "DELETE FROM " + TABLE_PIECES
                        + " WHERE institution_id = ? AND guide_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setString(1, institutionId);
                    ps.setString(2, guide.getId());
                    ps.executeUpdate();
                }

                enregistrerPieces(conn, guide.getId(), guide.getPieces());

                conn.commit();
                LOGGER.info(() -> "✅ GuideConformite modifié : " + guide.getId());
                return true;

            } catch (SQLException e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Erreur modifier GuideConformite", e);
                throw e;
            } finally {
                conn.setAutoCommit(autoCommitOriginal);
            }

        } finally {
            closeIfNeeded(conn);
        }
    }

    public boolean modifierPieces(String guideId, List<PieceJustificative> pieces) throws SQLException {
        if (guideId == null || guideId.isBlank()) return false;

        Connection conn = null;
        try {
            conn = getConnection();
            boolean autoCommitOriginal = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String deleteSql = "DELETE FROM " + TABLE_PIECES
                        + " WHERE institution_id = ? AND guide_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                    ps.setString(1, institutionId);
                    ps.setString(2, guideId);
                    ps.executeUpdate();
                }

                enregistrerPieces(conn, guideId, pieces);

                conn.commit();
                return true;

            } catch (SQLException e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Erreur modifierPieces", e);
                throw e;
            } finally {
                conn.setAutoCommit(autoCommitOriginal);
            }

        } finally {
            closeIfNeeded(conn);
        }
    }

    // =========================================================
    // DELETE — SUPPRIMER
    // =========================================================
    public boolean supprimer(String guideId) throws SQLException {
        if (guideId == null || guideId.isBlank()) return false;

        Connection conn = null;
        try {
            conn = getConnection();
            boolean autoCommitOriginal = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String deletePiecesSql = "DELETE FROM " + TABLE_PIECES
                        + " WHERE institution_id = ? AND guide_id = ?";
                try (PreparedStatement ps = conn.prepareStatement(deletePiecesSql)) {
                    ps.setString(1, institutionId);
                    ps.setString(2, guideId);
                    ps.executeUpdate();
                }

                String deleteGuideSql = "DELETE FROM " + TABLE_GUIDE
                        + " WHERE institution_id = ? AND id = ?";
                int deleted;
                try (PreparedStatement ps = conn.prepareStatement(deleteGuideSql)) {
                    ps.setString(1, institutionId);
                    ps.setString(2, guideId);
                    deleted = ps.executeUpdate();
                }

                conn.commit();
                if (deleted > 0) {
                    LOGGER.info(() -> "✅ GuideConformite supprimé : " + guideId);
                }
                return deleted > 0;

            } catch (SQLException e) {
                conn.rollback();
                LOGGER.log(Level.SEVERE, "Erreur supprimer GuideConformite", e);
                throw e;
            } finally {
                conn.setAutoCommit(autoCommitOriginal);
            }

        } finally {
            closeIfNeeded(conn);
        }
    }

    // =========================================================
    // MÉTHODES UTILITAIRES
    // =========================================================

    public int count() throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + TABLE_GUIDE + " WHERE institution_id = ?";
        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        } finally {
            closeIfNeeded(conn);
        }
    }

    public int countByExercice(String exerciceFiscal) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? AND exercice_fiscal = ?";
        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                ps.setString(2, exerciceFiscal);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? rs.getInt(1) : 0;
                }
            }
        } finally {
            closeIfNeeded(conn);
        }
    }

    public List<String> listerExercices() throws SQLException {
        List<String> exercices = new ArrayList<>();
        String sql = "SELECT DISTINCT exercice_fiscal FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? ORDER BY exercice_fiscal DESC";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        exercices.add(rs.getString("exercice_fiscal"));
                    }
                }
            }
        } finally {
            closeIfNeeded(conn);
        }
        return exercices;
    }

    public boolean exists(String guideId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM " + TABLE_GUIDE
                + " WHERE institution_id = ? AND id = ?";
        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                ps.setString(2, guideId);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() && rs.getInt(1) > 0;
                }
            }
        } finally {
            closeIfNeeded(conn);
        }
    }

    public int supprimerParExercice(String exerciceFiscal) throws SQLException {
        Connection conn = null;
        try {
            conn = getConnection();
            boolean autoCommitOriginal = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try {
                String deletePiecesSql = "DELETE FROM " + TABLE_PIECES
                        + " WHERE institution_id = ? AND guide_id IN ("
                        + "SELECT id FROM " + TABLE_GUIDE
                        + " WHERE institution_id = ? AND exercice_fiscal = ?)";
                try (PreparedStatement ps = conn.prepareStatement(deletePiecesSql)) {
                    ps.setString(1, institutionId);
                    ps.setString(2, institutionId);
                    ps.setString(3, exerciceFiscal);
                    ps.executeUpdate();
                }

                String deleteGuideSql = "DELETE FROM " + TABLE_GUIDE
                        + " WHERE institution_id = ? AND exercice_fiscal = ?";
                int deleted;
                try (PreparedStatement ps = conn.prepareStatement(deleteGuideSql)) {
                    ps.setString(1, institutionId);
                    ps.setString(2, exerciceFiscal);
                    deleted = ps.executeUpdate();
                }

                conn.commit();
                return deleted;

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(autoCommitOriginal);
            }

        } finally {
            closeIfNeeded(conn);
        }
    }

    // =========================================================
    // MAPPING
    // =========================================================
    private GuideConformite mapResultSetToGuide(ResultSet rs) throws SQLException {
        GuideConformite guide = new GuideConformite();
        guide.setId(rs.getString("id"));
        guide.setExerciceFiscal(rs.getString("exercice_fiscal"));
        guide.setEntite(rs.getString("entite"));
        guide.setProjetId(rs.getString("projet_id"));
        guide.setMotif(rs.getString("motif"));
        guide.setLibelle(rs.getString("libelle"));
        guide.setNumeroRequisition(rs.getString("numero_requisition"));
        guide.setBeneficiaire(rs.getString("beneficiaire"));
        guide.setMatriculeFiscal(rs.getString("matricule_fiscal"));
        guide.setEtapeId(rs.getInt("etape_id"));
        guide.setAlinea(rs.getInt("alinea"));
        guide.setMontant(rs.getLong("montant"));
        guide.setArticle(rs.getInt("article"));              // ✅ AJOUTÉ
        guide.setNomAlinea(rs.getString("nom_alinea"));      // ✅ AJOUTÉ
        guide.setTechnicienAnalyse(rs.getString("technicien_analyse"));
        guide.setDemandeSurFacture(rs.getBoolean("demande_sur_facture"));
        guide.setDemandeSurMarche(rs.getBoolean("demande_sur_marche"));
        guide.setConclusion(rs.getString("conclusion"));
        guide.setObservations(rs.getString("observations"));
        return guide;
    }
}