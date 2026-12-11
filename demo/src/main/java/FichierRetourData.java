import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

public class FichierRetourData {

    private static final Logger LOGGER = Logger.getLogger(FichierRetourData.class.getName());
    private static final String TABLE = "fichier_retour";
    private static final String TABLE_MOTIFS = "fichier_retour_motifs";

    private final String institutionId;

    public FichierRetourData(String institutionId) {
        if (institutionId == null || institutionId.isBlank()) {
            throw new IllegalArgumentException("institutionId requis");
        }
        this.institutionId = institutionId;
    }

    private Connection getConnection() throws SQLException {
        return DatabaseConnection.getInstance().getConnection();
    }

    // ==================== CREATE ====================
    public String enregistrer(FichierRetour f) throws SQLException {
        String id = UUID.randomUUID().toString();
        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false);

            try {
                String sql = "INSERT INTO " + TABLE + " ("
                        + "institution_id, id, entite, projet_id, libelle_projet, code_visa, "
                        + "motif, code_demande, nif_beneficiaire, nom_beneficiaire, montant, "
                        + "type_demande, remarques, responsable_sectoriel, vu_et_approuve_par, "
                        + "mail_user, source) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    int i = 1;
                    ps.setString(i++, institutionId);
                    ps.setString(i++, id);
                    ps.setString(i++, f.getEntite());
                    ps.setString(i++, f.getProjetId());
                    ps.setString(i++, f.getLibelleProjet());
                    ps.setString(i++, f.getCodeVisa());
                    ps.setString(i++, f.getMotif());
                    ps.setString(i++, f.getCodeDemande());
                    ps.setString(i++, f.getNifBeneficiaire());
                    ps.setString(i++, f.getNomBeneficiaire());
                    ps.setLong(i++, f.getMontant());
                    ps.setString(i++, f.getTypeDemande());
                    ps.setString(i++, f.getRemarques());
                    ps.setString(i++, f.getResponsableSectoriel());
                    ps.setString(i++, f.getVuEtApprouvePar());
                    ps.setString(i++, f.getMailUser());
                    ps.setString(i, "LOCAL");
                    ps.executeUpdate();
                }

                enregistrerMotifs(conn, id, f.getMotifsRetour());

                conn.commit();
                LOGGER.info(() -> "✅ FichierRetour enregistré : " + id);
                return id;

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } finally {
            if (conn != null) try { conn.close(); } catch (SQLException ignored) {}
        }
    }

    private void enregistrerMotifs(Connection conn, String fichierId, List<MotifRetour> motifs)
            throws SQLException {
        if (motifs == null || motifs.isEmpty()) return;

        String sql = "INSERT INTO " + TABLE_MOTIFS + " ("
                + "institution_id, fichier_id, motif_code, coche) "
                + "VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (MotifRetour m : motifs) {
                int i = 1;
                ps.setString(i++, institutionId);
                ps.setString(i++, fichierId);
                ps.setString(i++, m.getCode());
                ps.setBoolean(i, m.isCoche());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    // ==================== READ ====================
    public FichierRetour findById(String id) throws SQLException {
        if (id == null || id.isBlank()) return null;

        String sql = "SELECT * FROM " + TABLE + " WHERE institution_id = ? AND id = ?";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                ps.setString(2, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        FichierRetour f = mapResultSet(rs);
                        f.setMotifsRetour(lireMotifs(conn, id));
                        return f;
                    }
                }
            }
        } finally {
            if (conn != null) try { conn.close(); } catch (SQLException ignored) {}
        }
        return null;
    }

    public List<FichierRetour> findAll() throws SQLException {
        List<FichierRetour> list = new ArrayList<>();
        String sql = "SELECT * FROM " + TABLE
        + " WHERE institution_id = ? ORDER BY last_modified DESC";

        Connection conn = null;
        try {
            conn = getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, institutionId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        FichierRetour f = mapResultSet(rs);
                        f.setMotifsRetour(lireMotifs(conn, f.getId()));
                        list.add(f);
                    }
                }
            }
        } finally {
            if (conn != null) try { conn.close(); } catch (SQLException ignored) {}
        }
        return list;
    }

    private List<MotifRetour> lireMotifs(Connection conn, String fichierId) throws SQLException {
        List<MotifRetour> motifs = new ArrayList<>();
        String sql = "SELECT motif_code, coche FROM " + TABLE_MOTIFS
                + " WHERE institution_id = ? AND fichier_id = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, institutionId);
            ps.setString(2, fichierId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String code = rs.getString("motif_code");
                    MotifsRetourDefinitions.MotifDef def = MotifsRetourDefinitions.getByCode(code);
                    if (def != null) {
                        MotifRetour m = new MotifRetour(def.code(), def.libelle());
                        m.setCoche(rs.getBoolean("coche"));
                        motifs.add(m);
                    }
                }
            }
        }
        return motifs;
    }

    // ==================== MAPPING ====================
    private FichierRetour mapResultSet(ResultSet rs) throws SQLException {
        FichierRetour f = new FichierRetour();
        f.setId(rs.getString("id"));
        f.setInstitutionId(rs.getString("institution_id"));
        f.setEntite(rs.getString("entite"));
        f.setProjetId(rs.getString("projet_id"));
        f.setLibelleProjet(rs.getString("libelle_projet"));
        f.setCodeVisa(rs.getString("code_visa"));
        f.setMotif(rs.getString("motif"));
        f.setCodeDemande(rs.getString("code_demande"));
        f.setNifBeneficiaire(rs.getString("nif_beneficiaire"));
        f.setNomBeneficiaire(rs.getString("nom_beneficiaire"));
        f.setMontant(rs.getLong("montant"));
        f.setTypeDemande(rs.getString("type_demande"));
        f.setRemarques(rs.getString("remarques"));
        f.setResponsableSectoriel(rs.getString("responsable_sectoriel"));
        f.setVuEtApprouvePar(rs.getString("vu_et_approuve_par"));
        f.setMailUser(rs.getString("mail_user"));
        f.setSource(rs.getString("source"));
        return f;
    }

    // ==================== DELETE ====================
    public boolean supprimer(String id) throws SQLException {
        if (id == null || id.isBlank()) return false;
        Connection conn = null;
        try {
            conn = getConnection();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "DELETE FROM " + TABLE_MOTIFS
                        + " WHERE institution_id = ? AND fichier_id = ?")) {
                    ps.setString(1, institutionId);
                    ps.setString(2, id);
                    ps.executeUpdate();
                }
                int deleted;
                try (PreparedStatement ps = conn.prepareStatement(
                        "DELETE FROM " + TABLE
                        + " WHERE institution_id = ? AND id = ?")) {
                    ps.setString(1, institutionId);
                    ps.setString(2, id);
                    deleted = ps.executeUpdate();
                }
                conn.commit();
                return deleted > 0;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        } finally {
            if (conn != null) try { conn.close(); } catch (SQLException ignored) {}
        }
    }

    // ==================== UPDATE ====================
public boolean update(FichierRetour f) throws SQLException {
    if (f == null || f.getId() == null || f.getId().isBlank()) {
        return false;
    }

    Connection conn = null;
    try {
        conn = getConnection();
        conn.setAutoCommit(false);

        try {
            String sql = "UPDATE " + TABLE + " SET "
                    + "entite = ?, projet_id = ?, libelle_projet = ?, code_visa = ?, "
                    + "motif = ?, code_demande = ?, nif_beneficiaire = ?, nom_beneficiaire = ?, "
                    + "montant = ?, type_demande = ?, remarques = ?, "
                    + "responsable_sectoriel = ?, vu_et_approuve_par = ?, "
                    + "last_modified = CURRENT_TIMESTAMP "
                    + "WHERE institution_id = ? AND id = ?";

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int i = 1;
                ps.setString(i++, f.getEntite());
                ps.setString(i++, f.getProjetId());
                ps.setString(i++, f.getLibelleProjet());
                ps.setString(i++, f.getCodeVisa());
                ps.setString(i++, f.getMotif());
                ps.setString(i++, f.getCodeDemande());
                ps.setString(i++, f.getNifBeneficiaire());
                ps.setString(i++, f.getNomBeneficiaire());
                ps.setLong(i++, f.getMontant());
                ps.setString(i++, f.getTypeDemande());
                ps.setString(i++, f.getRemarques());
                ps.setString(i++, f.getResponsableSectoriel());
                ps.setString(i++, f.getVuEtApprouvePar());
                ps.setString(i++, institutionId);
                ps.setString(i, f.getId());

                int rows = ps.executeUpdate();
                if (rows == 0) {
                    conn.rollback();
                    return false;
                }
            }

            // Mise à jour des motifs : suppression puis réinsertion
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM " + TABLE_MOTIFS
                    + " WHERE institution_id = ? AND fichier_id = ?")) {
                ps.setString(1, institutionId);
                ps.setString(2, f.getId());
                ps.executeUpdate();
            }
            enregistrerMotifs(conn, f.getId(), f.getMotifsRetour());

            conn.commit();
            LOGGER.info(() -> "✅ FichierRetour mis à jour : " + f.getId());
            return true;

        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(true);
        }
    } finally {
        if (conn != null) try { conn.close(); } catch (SQLException ignored) {}
    }
}
}