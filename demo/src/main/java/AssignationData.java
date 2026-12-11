import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AssignationData {

    private static final Logger LOGGER = Logger.getLogger(AssignationData.class.getName());
    private static final String TABLE = "loadtz_assignations";


    private static final String BASE_SELECT =
            "SELECT a.id, a.loadtz_id, a.assigne_a, a.assigne_par, a.message,"
          + "       a.statut, a.priorite, a.date_assignation, a.date_lecture,"
          + "       a.date_echeance, a.date_traitement, a.commentaire_traitement,"
          + "       a.actif,"
          + "       l.reference_dgb  AS l_ref,"
          + "       l.nom_fichier    AS l_nom,"
          + "       l.entite         AS l_entite,"
          + "       CONCAT(u1.prenom,' ',u1.nom) AS dest_nom,"
          + "       CONCAT(u2.prenom,' ',u2.nom) AS src_nom "
          + "FROM " + TABLE + " a "
          + "LEFT JOIN loadtz       l  ON l.id      = a.loadtz_id "
          + "LEFT JOIN utilisateurs u1 ON u1.email  = a.assigne_a "
          + "LEFT JOIN utilisateurs u2 ON u2.email  = a.assigne_par ";

    // ============================================================
    //  CREATE
    // ============================================================
    public Long insert(AssignationLoadtz a) {
        if (a == null || a.getLoadtzId() == null
                || a.getAssigneA() == null || a.getAssigneA().isBlank()) {
            LOGGER.warning("[AssignationData] Insertion invalide");
            return null;
        }

        String sql = "INSERT INTO " + TABLE
                + " (loadtz_id, assigne_a, assigne_par, message, statut, priorite,"
                + "  date_echeance, actif) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, 1)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, a.getLoadtzId());
            ps.setString(2, a.getAssigneA());
            ps.setString(3, a.getAssignePar());
            ps.setString(4, a.getMessage());
            ps.setString(5, a.getStatut()   != null ? a.getStatut()   : "NOUVELLE");
            ps.setString(6, a.getPriorite() != null ? a.getPriorite() : "NORMALE");
            if (a.getDateEcheance() != null) {
                ps.setTimestamp(7, new Timestamp(a.getDateEcheance().getTime()));
            } else {
                ps.setNull(7, Types.TIMESTAMP);
            }

            int rows = ps.executeUpdate();
            if (rows == 0) return null;

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    Long id = keys.getLong(1);
                    LOGGER.info(() -> "✅ Assignation créée id=" + id
                            + " loadtz=" + a.getLoadtzId()
                            + " → " + a.getAssigneA());
                    return id;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ insert assignation", e);
        }
        return null;
    }

    // ============================================================
    //  READ : par ID (NOUVEAU — utilisé par HandlerAssignations)
    // ============================================================
    public AssignationLoadtz findById(int id) {
        return findById((long) id);
    }

    public AssignationLoadtz findById(Long id) {
        if (id == null) return null;

        String sql = BASE_SELECT + " WHERE a.id = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findById(" + id + ")", e);
        }
        return null;
    }

    // ============================================================
    //  READ : par destinataire
    // ============================================================
    public List<AssignationLoadtz> findByDestinataire(String email,
                                                      boolean activesSeulement) {
        List<AssignationLoadtz> list = new ArrayList<>();
        if (email == null || email.isBlank()) return list;

        String sql = BASE_SELECT
                + " WHERE a.assigne_a = ? "
                + (activesSeulement ? " AND a.actif = 1 " : "")
                + " ORDER BY a.date_assignation DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findByDestinataire", e);
        }
        return list;
    }

    // ============================================================
    //  READ : par document
    // ============================================================
    public List<AssignationLoadtz> findByLoadtz(Long loadtzId) {
        List<AssignationLoadtz> list = new ArrayList<>();
        if (loadtzId == null) return list;

        String sql = BASE_SELECT
                + " WHERE a.loadtz_id = ? ORDER BY a.date_assignation DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, loadtzId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findByLoadtz", e);
        }
        return list;
    }

    // ============================================================
    //  READ : toutes
    // ============================================================
    public List<AssignationLoadtz> findAll() {
        List<AssignationLoadtz> list = new ArrayList<>();
        String sql = BASE_SELECT + " ORDER BY a.date_assignation DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findAll assignations", e);
        }
        return list;
    }

    // ============================================================
    //  UPDATE : statut + commentaire (surcharge int — NOUVEAU)
    // ============================================================
    public boolean changerStatut(int id, String nouveauStatut,
                                 String commentaire, String emailAppelant) {
        return marquerStatut((long) id, nouveauStatut, commentaire, emailAppelant);
    }

    public boolean marquerStatut(Long id, String nouveauStatut,
                                 String commentaire, String emailAppelant) {
        if (id == null || nouveauStatut == null) return false;

        String sql = "UPDATE " + TABLE
                + " SET statut = ?, commentaire_traitement = ?,"
                + "     date_traitement = CASE WHEN ? IN ('TRAITEE','REJETEE')"
                + "                              THEN NOW() ELSE date_traitement END "
                + " WHERE id = ? AND assigne_a = ? AND actif = 1";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nouveauStatut);
            ps.setString(2, commentaire);
            ps.setString(3, nouveauStatut);
            ps.setLong(4, id);
            ps.setString(5, emailAppelant);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ marquerStatut", e);
            return false;
        }
    }

    // ============================================================
    //  RECHERCHE AVEC FILTRES
    // ============================================================
    public List<AssignationLoadtz> findWithFilters(String destinataire,
                                                   String entite,
                                                   String dateAssignation,
                                                   String statut,
                                                   String priorite,
                                                   String emetteur) {

        List<AssignationLoadtz> list = new ArrayList<>();
        if (destinataire == null || destinataire.isBlank()) return list;

        StringBuilder sql = new StringBuilder(BASE_SELECT);
        sql.append(" WHERE a.assigne_a = ? AND a.actif = 1 ");

        List<Object> params = new ArrayList<>();
        params.add(destinataire);

        if (entite != null && !entite.isBlank()) {
            sql.append(" AND l.entite = ? ");
            params.add(entite);
        }
        if (dateAssignation != null && !dateAssignation.isBlank()) {
            sql.append(" AND DATE(a.date_assignation) = ? ");
            params.add(dateAssignation);
        }
        if (statut != null && !statut.isBlank()) {
            sql.append(" AND a.statut = ? ");
            params.add(statut);
        }
        if (priorite != null && !priorite.isBlank()) {
            sql.append(" AND a.priorite = ? ");
            params.add(priorite);
        }
        if (emetteur != null && !emetteur.isBlank()) {
            sql.append(" AND CONCAT(u2.prenom,' ',u2.nom) = ? ");
            params.add(emetteur);
        }

        sql.append(" ORDER BY a.date_assignation DESC");

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findWithFilters", e);
        }
        return list;
    }

    // ============================================================
    //  FILTRES : liste distincte des émetteurs
    // ============================================================
    public List<String> findDistinctEmetteurs(String emailDestinataire) {
        List<String> result = new ArrayList<>();
        if (emailDestinataire == null || emailDestinataire.isBlank()) return result;

        String sql = "SELECT DISTINCT CONCAT(u.prenom,' ',u.nom) AS nom "
                   + "FROM " + TABLE + " a "
                   + "LEFT JOIN utilisateurs u ON u.email = a.assigne_par "
                   + "WHERE a.assigne_a = ? AND a.actif = 1 "
                   + "  AND a.assigne_par IS NOT NULL "
                   + "  AND u.prenom IS NOT NULL AND u.nom IS NOT NULL "
                   + "ORDER BY nom";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, emailDestinataire);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String nom = rs.getString("nom");
                    if (nom != null && !nom.isBlank()) result.add(nom.trim());
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findDistinctEmetteurs", e);
        }
        return result;
    }

    // ============================================================
    //  UPDATE : marquer comme lu (surcharge int — NOUVEAU)
    // ============================================================
    public boolean marquerLu(int id, String emailAppelant) {
        return marquerLu((long) id, emailAppelant);
    }

    public boolean marquerLu(Long id, String emailAppelant) {
        String sql = "UPDATE " + TABLE
                + " SET date_lecture = COALESCE(date_lecture, NOW())"
                + " WHERE id = ? AND assigne_a = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setString(2, emailAppelant);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ marquerLu", e);
            return false;
        }
    }

    // ============================================================
    //  DELETE logique (surcharge int — NOUVEAU)
    // ============================================================
    public boolean supprimer(int id) {
        // Suppression logique (actif = 0) sans contrôle d'appelant :
        // le HandlerAssignations a déjà validé la propriété.
        String sql = "UPDATE " + TABLE + " SET actif = 0 WHERE id = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ supprimer(" + id + ")", e);
            return false;
        }
    }

    public boolean desactiver(Long id, String emailAppelant) {
        String sql = "UPDATE " + TABLE + " SET actif = 0"
                + " WHERE id = ? AND (assigne_par = ? OR assigne_a = ?)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setString(2, emailAppelant);
            ps.setString(3, emailAppelant);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ desactiver", e);
            return false;
        }
    }

    // ============================================================
    //  Comptage pour badge "notifications"
    // ============================================================
    public int countActives(String email) {
        if (email == null || email.isBlank()) return 0;
        String sql = "SELECT COUNT(*) FROM " + TABLE
                + " WHERE assigne_a = ? AND actif = 1 AND statut IN ('NOUVELLE','EN_COURS')";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ countActives", e);
            return 0;
        }
    }

    // ============================================================
    //  Mapping ResultSet → AssignationLoadtz
    // ============================================================
    private AssignationLoadtz map(ResultSet rs) throws SQLException {
        AssignationLoadtz a = new AssignationLoadtz();
        a.setId(rs.getLong("id"));
        a.setLoadtzId(rs.getLong("loadtz_id"));
        a.setAssigneA(rs.getString("assigne_a"));
        a.setAssignePar(rs.getString("assigne_par"));
        a.setMessage(rs.getString("message"));
        a.setStatut(rs.getString("statut"));
        a.setPriorite(rs.getString("priorite"));
        a.setDateAssignation(rs.getTimestamp("date_assignation"));
        a.setDateLecture(rs.getTimestamp("date_lecture"));
        a.setDateEcheance(rs.getTimestamp("date_echeance"));
        a.setDateTraitement(rs.getTimestamp("date_traitement"));
        a.setCommentaireTraitement(rs.getString("commentaire_traitement"));
        a.setActif(rs.getBoolean("actif"));

        a.setLoadtzReference(rs.getString("l_ref"));
        a.setLoadtzNomFichier(rs.getString("l_nom"));
        a.setLoadtzEntite(rs.getString("l_entite"));
        a.setAssigneANomComplet(rs.getString("dest_nom"));
        a.setAssigneParNomComplet(rs.getString("src_nom"));
        return a;
    }
}