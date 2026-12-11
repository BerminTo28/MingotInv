import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MessagerieData {

    private static final Logger LOGGER = Logger.getLogger(MessagerieData.class.getName());

    private static final String TABLE_MESSAGES      = "messagerie";
    private static final String TABLE_DESTINATAIRES = "messagerie_destinataires";

    private static final String COLONNES =
            "id, expediteur, nom, prenom, email, objet, corps, isPublic, " +
            "dateEnvoi, dateReception, isLu, dateCreation, dateMiseAJour";


    public boolean insert(Messagerie message) {
        if (message == null
                || message.getExpediteur() == null
                || message.getExpediteur().isBlank()
                || message.getObjet() == null
                || message.getObjet().isBlank()) {
            LOGGER.warning("insert() : message invalide");
            return false;
        }

        String sql = "INSERT INTO " + TABLE_MESSAGES
                   + " (expediteur, nom, prenom, email, objet, corps, isPublic, "
                   + " dateEnvoi, dateReception, isLu, dateCreation, dateMiseAJour) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Connection conn = null;
        try {
            conn = DatabaseConnection.getInstance().getConnection();
            conn.setAutoCommit(false);

            int newId;
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, message.getExpediteur().trim());
                ps.setString(2, message.getNom());
                ps.setString(3, message.getPrenom());
                ps.setString(4, message.getEmail());
                ps.setString(5, message.getObjet().trim());
                ps.setString(6, message.getCorps());
                ps.setBoolean(7, message.isPublic());

                if (message.getDateEnvoi() != null) {
                    ps.setDate(8, java.sql.Date.valueOf(message.getDateEnvoi()));
                } else {
                    ps.setNull(8, java.sql.Types.DATE);
                }
                if (message.getDateReception() != null) {
                    ps.setDate(9, java.sql.Date.valueOf(message.getDateReception()));
                } else {
                    ps.setNull(9, java.sql.Types.DATE);
                }

                ps.setBoolean(10, message.isLu());

                LocalDateTime creation = message.getDateCreation() != null
                        ? message.getDateCreation() : LocalDateTime.now();
                LocalDateTime maj = message.getDateMiseAJour() != null
                        ? message.getDateMiseAJour() : creation;
                ps.setTimestamp(11, Timestamp.valueOf(creation));
                ps.setTimestamp(12, Timestamp.valueOf(maj));

                int rows = ps.executeUpdate();
                if (rows == 0) {
                    conn.rollback();
                    return false;
                }

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        conn.rollback();
                        return false;
                    }
                    newId = keys.getInt(1);
                }
            }

            insererDestinataires(conn, newId, message.getDestinataires());

            conn.commit();
            message.setId((long) newId);
            LOGGER.info(() -> "Message inséré id=" + message.getId());
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur insert messagerie", e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    private void insererDestinataires(Connection conn, int messageId, List<String> destinataires)
            throws SQLException {
        if (destinataires == null || destinataires.isEmpty()) return;

        String sql = "INSERT INTO " + TABLE_DESTINATAIRES
                   + " (messageId, destinataire) VALUES (?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (String d : destinataires) {
                if (d == null || d.isBlank()) continue;
                ps.setInt(1, messageId);
                ps.setString(2, d.trim());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public boolean update(Messagerie message) {
        if (message == null || message.getId() == null) {
            LOGGER.warning("update() : message ou id null");
            return false;
        }

        String sql = "UPDATE " + TABLE_MESSAGES + " SET "
                   + "expediteur = ?, nom = ?, prenom = ?, email = ?, "
                   + "objet = ?, corps = ?, isPublic = ?, "
                   + "dateEnvoi = ?, dateReception = ?, isLu = ?, "
                   + "dateMiseAJour = ? "
                   + "WHERE id = ?";

        Connection conn = null;
        try {
            conn = DatabaseConnection.getInstance().getConnection();
            conn.setAutoCommit(false);

            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, message.getExpediteur());
                ps.setString(2, message.getNom());
                ps.setString(3, message.getPrenom());
                ps.setString(4, message.getEmail());
                ps.setString(5, message.getObjet());
                ps.setString(6, message.getCorps());
                ps.setBoolean(7, message.isPublic());

                if (message.getDateEnvoi() != null) {
                    ps.setDate(8, java.sql.Date.valueOf(message.getDateEnvoi()));
                } else {
                    ps.setNull(8, java.sql.Types.DATE);
                }
                if (message.getDateReception() != null) {
                    ps.setDate(9, java.sql.Date.valueOf(message.getDateReception()));
                } else {
                    ps.setNull(9, java.sql.Types.DATE);
                }

                ps.setBoolean(10, message.isLu());
                ps.setTimestamp(11, Timestamp.valueOf(LocalDateTime.now()));
                ps.setLong(12, message.getId());

                if (ps.executeUpdate() == 0) {
                    conn.rollback();
                    return false;
                }
            }

            supprimerDestinataires(conn, message.getId());
            insererDestinataires(conn, message.getId().intValue(), message.getDestinataires());

            conn.commit();
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur update messagerie id=" + message.getId(), e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    public boolean marquerCommeLu(long id, boolean lu) {
        String sql = "UPDATE " + TABLE_MESSAGES
                   + " SET isLu = ?, dateMiseAJour = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, lu);
            ps.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
            ps.setLong(3, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur marquerCommeLu id=" + id, e);
            return false;
        }
    }


    public Messagerie findById(long id) {
        String sql = "SELECT " + COLONNES + " FROM " + TABLE_MESSAGES + " WHERE id = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Messagerie m = map(rs);
                    m.setDestinataires(lireDestinataires(conn, id));
                    return m;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findById id=" + id, e);
        }
        return null;
    }

    public List<Messagerie> findAll() {
        return lireListe("SELECT " + COLONNES + " FROM " + TABLE_MESSAGES
                + " ORDER BY dateCreation DESC", null);
    }

    public List<Messagerie> findByExpediteur(String expediteur) {
        if (expediteur == null || expediteur.isBlank()) return new ArrayList<>();
        return lireListe("SELECT " + COLONNES + " FROM " + TABLE_MESSAGES
                + " WHERE expediteur = ? ORDER BY dateCreation DESC", expediteur.trim());
    }

    public List<Messagerie> findByDestinataire(String destinataire) {
        if (destinataire == null || destinataire.isBlank()) return new ArrayList<>();

        String sql = "SELECT m." + String.join(", m.", COLONNES.split(",\\s*"))
                   + " FROM " + TABLE_MESSAGES + " m "
                   + "INNER JOIN " + TABLE_DESTINATAIRES + " d ON d.messageId = m.id "
                   + "WHERE d.destinataire = ? "
                   + "ORDER BY m.dateCreation DESC";

        List<Messagerie> result = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, destinataire.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Messagerie m = map(rs);
                    m.setDestinataires(lireDestinataires(conn, m.getId()));
                    result.add(m);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findByDestinataire", e);
        }
        return result;
    }

    public List<Messagerie> findByPublic(boolean isPublic) {
        List<Messagerie> result = new ArrayList<>();
        String sql = "SELECT " + COLONNES + " FROM " + TABLE_MESSAGES
                   + " WHERE isPublic = ? ORDER BY dateCreation DESC";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBoolean(1, isPublic);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Messagerie m = map(rs);
                    m.setDestinataires(lireDestinataires(conn, m.getId()));
                    result.add(m);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findByPublic", e);
        }
        return result;
    }

    public List<Messagerie> findByDateEnvoi(LocalDate date) {
        if (date == null) return new ArrayList<>();
        List<Messagerie> result = new ArrayList<>();
        String sql = "SELECT " + COLONNES + " FROM " + TABLE_MESSAGES
                   + " WHERE dateEnvoi = ? ORDER BY dateCreation DESC";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Messagerie m = map(rs);
                    m.setDestinataires(lireDestinataires(conn, m.getId()));
                    result.add(m);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findByDateEnvoi", e);
        }
        return result;
    }

    public List<Messagerie> search(String motCle) {
        if (motCle == null || motCle.isBlank()) return new ArrayList<>();
        String like = "%" + motCle.trim().toLowerCase() + "%";
        String sql = "SELECT " + COLONNES + " FROM " + TABLE_MESSAGES
                   + " WHERE LOWER(objet) LIKE ? OR LOWER(corps) LIKE ? "
                   + "ORDER BY dateCreation DESC";
        List<Messagerie> result = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, like);
            ps.setString(2, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Messagerie m = map(rs);
                    m.setDestinataires(lireDestinataires(conn, m.getId()));
                    result.add(m);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur search", e);
        }
        return result;
    }

    public boolean delete(long id) {
        Connection conn = null;
        try {
            conn = DatabaseConnection.getInstance().getConnection();
            conn.setAutoCommit(false);

            supprimerDestinataires(conn, id);

            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM " + TABLE_MESSAGES + " WHERE id = ?")) {
                ps.setLong(1, id);
                if (ps.executeUpdate() == 0) {
                    conn.rollback();
                    return false;
                }
            }

            conn.commit();
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur delete messagerie id=" + id, e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    private void supprimerDestinataires(Connection conn, long messageId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM " + TABLE_DESTINATAIRES + " WHERE messageId = ?")) {
            ps.setLong(1, messageId);
            ps.executeUpdate();
        }
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM " + TABLE_MESSAGES;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur count messagerie", e);
        }
        return 0;
    }

    public int countNonLus(String destinataire) {
        if (destinataire == null || destinataire.isBlank()) return 0;
        String sql = "SELECT COUNT(*) FROM " + TABLE_MESSAGES + " m "
                   + "INNER JOIN " + TABLE_DESTINATAIRES + " d ON d.messageId = m.id "
                   + "WHERE d.destinataire = ? AND m.isLu = FALSE";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, destinataire.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur countNonLus", e);
        }
        return 0;
    }

    private List<Messagerie> lireListe(String sql, String param) {
        List<Messagerie> result = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Messagerie m = map(rs);
                    m.setDestinataires(lireDestinataires(conn, m.getId()));
                    result.add(m);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lecture messagerie", e);
        }
        return result;
    }

    private List<String> lireDestinataires(Connection conn, long messageId) throws SQLException {
        List<String> list = new ArrayList<>();
        String sql = "SELECT destinataire FROM " + TABLE_DESTINATAIRES
                   + " WHERE messageId = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String d = rs.getString("destinataire");
                    if (d != null && !d.isBlank()) list.add(d);
                }
            }
        }
        return list;
    }

    private Messagerie map(ResultSet rs) throws SQLException {
        Messagerie m = new Messagerie();
        m.setId((long) rs.getInt("id"));
        m.setExpediteur(rs.getString("expediteur"));
        m.setNom(rs.getString("nom"));
        m.setPrenom(rs.getString("prenom"));
        m.setEmail(rs.getString("email"));
        m.setObjet(rs.getString("objet"));
        m.setCorps(rs.getString("corps"));
        m.setPublic(rs.getBoolean("isPublic"));

        java.sql.Date de = rs.getDate("dateEnvoi");
        if (de != null) m.setDateEnvoi(de.toLocalDate());

        java.sql.Date dr = rs.getDate("dateReception");
        if (dr != null) m.setDateReception(dr.toLocalDate());

        m.setLu(rs.getBoolean("isLu"));

        Timestamp dc = rs.getTimestamp("dateCreation");
        if (dc != null) m.setDateCreation(dc.toLocalDateTime());

        Timestamp dm = rs.getTimestamp("dateMiseAJour");
        if (dm != null) m.setDateMiseAJour(dm.toLocalDateTime());

        return m;
    }
}