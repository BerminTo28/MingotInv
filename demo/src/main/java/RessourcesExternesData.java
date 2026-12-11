import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.sql.DataSource;

/**
 * DAO pour la table `ressources_externes`.
 *
 * Schéma de la table :
 *   projet_id         VARCHAR(50)  PRIMARY KEY
 *   montant_alloue    BIGINT       DEFAULT 0
 *   montant_decaisse  BIGINT       DEFAULT 0
 *   montant_engage    BIGINT       DEFAULT 0
 *   bailleur          LONGTEXT     -- JSON : ["BID","Banque Mondiale"]
 *   titre_projet      VARCHAR(500)
 *   activites         LONGTEXT     -- JSON : ["Terrassement","Fondations"]
 *   last_modified     TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
 *
 * Les listes sont stockées en JSON pour rester portables (MySQL 5.7+, MariaDB, etc.)
 * tout en étant sérialisables/désérialisables facilement via Jackson.
 */
public class RessourcesExternesData {

    private static final Logger LOGGER = Logger.getLogger(RessourcesExternesData.class.getName());

    private static final String TABLE = "ressources_externes";

    /** Mapper JSON partagé — thread-safe, peut être réutilisé. */
    private static final ObjectMapper JSON = new ObjectMapper();

    private final DataSource dataSource;

    // ============================================================
    //  CONSTRUCTEURS
    // ============================================================

    public RessourcesExternesData() {
        this.dataSource = DatabaseConnection.getInstance().getDataSource();
    }

    /** Constructeur pour injection (tests). */
    public RessourcesExternesData(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // ============================================================
    //  CRUD
    // ============================================================

    /**
     * Insère une nouvelle ressource externe. Retourne false si le projetId est déjà présent.
     */
    public boolean insert(RessourcesExternes r) {
        if (r == null || r.getProjetId() == null || r.getProjetId().isBlank()) {
            LOGGER.warning("insert() : ressource ou projetId null/vide");
            return false;
        }

        String sql = "INSERT INTO " + TABLE + " "
                + "(projet_id, montant_alloue, montant_decaisse, montant_engage, "
                + " bailleur, titre_projet, activites) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int i = 1;
            ps.setString(i++, r.getProjetId().trim());
            ps.setLong  (i++, r.getMontantAlloue());
            ps.setLong  (i++, r.getMontantDecaisse());
            ps.setLong  (i++, r.getMontantEngage());
            ps.setString(i++, toJson(r.getBailleur()));
            ps.setString(i++, r.getTitreProjet());
            ps.setString(i++, toJson(r.getActivites()));

            int rows = ps.executeUpdate();
            if (rows > 0) {
                LOGGER.log(Level.INFO, "✅ Ressource externe insérée : {0}", r.getProjetId());
                return true;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ insert() : " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * Récupère une ressource externe par projetId.
     */
    public RessourcesExternes findById(String projetId) {
        if (projetId == null || projetId.isBlank()) return null;

        String sql = "SELECT * FROM " + TABLE + " WHERE projet_id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return mapResultSet(rs);
                LOGGER.log(Level.INFO, "Aucune ressource externe pour {0}", projetId);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findById() : " + e.getMessage(), e);
        }
        return null;
    }

    /**
     * Récupère toutes les ressources externes.
     */
    public List<RessourcesExternes> findAll() {
        List<RessourcesExternes> list = new ArrayList<>();
        String sql = "SELECT * FROM " + TABLE + " ORDER BY projet_id";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) list.add(mapResultSet(rs));

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findAll() : " + e.getMessage(), e);
        }
        return list;
    }

    /**
     * Met à jour une ressource externe existante.
     */
    public boolean update(RessourcesExternes r) {
        if (r == null || r.getProjetId() == null || r.getProjetId().isBlank()) {
            LOGGER.warning("update() : ressource ou projetId null/vide");
            return false;
        }

        String sql = "UPDATE " + TABLE + " SET "
                + "montant_alloue = ?, "
                + "montant_decaisse = ?, "
                + "montant_engage = ?, "
                + "bailleur = ?, "
                + "titre_projet = ?, "
                + "activites = ? "
                + "WHERE projet_id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int i = 1;
            ps.setLong  (i++, r.getMontantAlloue());
            ps.setLong  (i++, r.getMontantDecaisse());
            ps.setLong  (i++, r.getMontantEngage());
            ps.setString(i++, toJson(r.getBailleur()));
            ps.setString(i++, r.getTitreProjet());
            ps.setString(i++, toJson(r.getActivites()));
            ps.setString(i++, r.getProjetId().trim());

            int rows = ps.executeUpdate();
            if (rows > 0) {
                LOGGER.log(Level.INFO, "✅ Ressource externe mise à jour : {0}", r.getProjetId());
                return true;
            }
            LOGGER.log(Level.WARNING, "Aucune ligne mise à jour pour {0}", r.getProjetId());

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ update() : " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * Insère ou met à jour (upsert). Idéal après un import.
     */
    public boolean upsert(RessourcesExternes r) {
        if (r == null || r.getProjetId() == null || r.getProjetId().isBlank()) return false;

        String sql = "INSERT INTO " + TABLE + " "
                + "(projet_id, montant_alloue, montant_decaisse, montant_engage, "
                + " bailleur, titre_projet, activites) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE "
                + "montant_alloue = VALUES(montant_alloue), "
                + "montant_decaisse = VALUES(montant_decaisse), "
                + "montant_engage = VALUES(montant_engage), "
                + "bailleur = VALUES(bailleur), "
                + "titre_projet = VALUES(titre_projet), "
                + "activites = VALUES(activites)";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int i = 1;
            ps.setString(i++, r.getProjetId().trim());
            ps.setLong  (i++, r.getMontantAlloue());
            ps.setLong  (i++, r.getMontantDecaisse());
            ps.setLong  (i++, r.getMontantEngage());
            ps.setString(i++, toJson(r.getBailleur()));
            ps.setString(i++, r.getTitreProjet());
            ps.setString(i++, toJson(r.getActivites()));

            int rows = ps.executeUpdate();
            if (rows >= 1) {
                LOGGER.log(Level.INFO, "✅ Upsert ressource externe : {0}", r.getProjetId());
                return true;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ upsert() : " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * Supprime une ressource externe par projetId.
     */
    public boolean delete(String projetId) {
        if (projetId == null || projetId.isBlank()) return false;

        String sql = "DELETE FROM " + TABLE + " WHERE projet_id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            int rows = ps.executeUpdate();
            if (rows > 0) {
                LOGGER.log(Level.INFO, "✅ Ressource externe supprimée : {0}", projetId);
                return true;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ delete() : " + e.getMessage(), e);
        }
        return false;
    }

    /**
     * Compte le nombre d'enregistrements.
     */
    public int count() {
        String sql = "SELECT COUNT(*) FROM " + TABLE;
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ count() : " + e.getMessage(), e);
        }
        return 0;
    }

    // ============================================================
    //  RECHERCHES SPÉCIALISÉES
    // ============================================================

    /**
     * Recherche les ressources dont la liste de bailleurs contient un bailleur donné.
     * Filtre appliqué en Java (les colonnes JSON ne sont pas indexables simplement).
     */
    public List<RessourcesExternes> findByBailleur(String bailleurRecherche) {
        List<RessourcesExternes> result = new ArrayList<>();
        if (bailleurRecherche == null || bailleurRecherche.isBlank()) return result;

        String cible = bailleurRecherche.trim().toLowerCase();
        for (RessourcesExternes r : findAll()) {
            for (String b : r.getBailleur()) {
                if (b != null && b.toLowerCase().contains(cible)) {
                    result.add(r);
                    break;
                }
            }
        }
        return result;
    }

    /**
     * Recherche les ressources dont le titre contient un mot-clé (insensible à la casse).
     */
    public List<RessourcesExternes> findByTitreContient(String motCle) {
        List<RessourcesExternes> result = new ArrayList<>();
        if (motCle == null || motCle.isBlank()) return result;

        String sql = "SELECT * FROM " + TABLE + " WHERE LOWER(titre_projet) LIKE ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "%" + motCle.trim().toLowerCase() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(mapResultSet(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ findByTitreContient() : " + e.getMessage(), e);
        }
        return result;
    }

    // ============================================================
    //  MIGRATION
    // ============================================================

    /**
     * Crée la table `ressources_externes` si elle n'existe pas.
     * Appelée automatiquement par MigrationManager (à ajouter dans MainApp).
     */
    public void migrerTable() {
        String sql = "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                + "projet_id        VARCHAR(50)  NOT NULL, "
                + "montant_alloue   BIGINT       NOT NULL DEFAULT 0, "
                + "montant_decaisse BIGINT       NOT NULL DEFAULT 0, "
                + "montant_engage   BIGINT       NOT NULL DEFAULT 0, "
                + "bailleur         LONGTEXT     NULL, "
                + "titre_projet     VARCHAR(500) NULL, "
                + "activites        LONGTEXT     NULL, "
                + "last_modified    TIMESTAMP    DEFAULT CURRENT_TIMESTAMP "
                + "                              ON UPDATE CURRENT_TIMESTAMP, "
                + "PRIMARY KEY (projet_id), "
                + "INDEX idx_titre (titre_projet(255)) "
                + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;";

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            LOGGER.info("✅ Table '" + TABLE + "' vérifiée/créée.");
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "❌ Erreur lors de la création de la table " + TABLE, e);
        }
    }

    // ============================================================
    //  MAPPING ResultSet -> RessourcesExternes
    // ============================================================
    private RessourcesExternes mapResultSet(ResultSet rs) throws SQLException {
        RessourcesExternes r = new RessourcesExternes();
        r.setProjetId(rs.getString("projet_id"));
        r.setMontantAlloue(rs.getLong("montant_alloue"));
        r.setMontantDecaisse(rs.getLong("montant_decaisse"));
        r.setMontantEngage(rs.getLong("montant_engage"));
        r.setBailleur(fromJson(rs.getString("bailleur")));
        r.setTitreProjet(rs.getString("titre_projet"));
        r.setActivites(fromJson(rs.getString("activites")));
        return r;
    }

    // ============================================================
    //  HELPERS JSON
    // ============================================================

    /**
     * Sérialise une liste de chaînes en JSON.
     * Retourne "[]" pour null/vide — jamais null.
     */
    private String toJson(List<String> list) {
        if (list == null || list.isEmpty()) return "[]";
        try {
            return JSON.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.WARNING, "⚠️ Erreur sérialisation JSON", e);
            return "[]";
        }
    }

    /**
     * Désérialise un JSON en liste de chaînes.
     * Retourne une liste vide pour null/blank/JSON invalide — jamais null.
     */
    private List<String> fromJson(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return JSON.readValue(json, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            LOGGER.log(Level.WARNING, "⚠️ JSON invalide, ignoré : " + json, e);
            return new ArrayList<>();
        }
    }

    // ============================================================
    //  UTILITAIRE (optionnel) — trace de dernière modification
    // ============================================================

    /** Retourne l'horodatage de dernière modification d'une ressource, ou null. */
    public Instant getLastModified(String projetId) {
        if (projetId == null || projetId.isBlank()) return null;

        String sql = "SELECT last_modified FROM " + TABLE + " WHERE projet_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Timestamp ts = rs.getTimestamp("last_modified");
                    return (ts != null) ? ts.toInstant() : null;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ getLastModified() : " + e.getMessage(), e);
        }
        return null;
    }
}