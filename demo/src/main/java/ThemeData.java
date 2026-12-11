import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLSyntaxErrorException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Accès aux thèmes par utilisateur (table `themes`, clé user_email).
 *
 * Prérequis : la table doit contenir la colonne theme_mode :
 *   ALTER TABLE themes ADD COLUMN theme_mode VARCHAR(10) NOT NULL DEFAULT 'LIGHT' AFTER danger;
 */
public class ThemeData {

    private static final Logger LOGGER = Logger.getLogger(ThemeData.class.getName());

    /** Log unique si le schéma est cassé (évite le spam). */
    private static final AtomicBoolean SCHEMA_WARNED = new AtomicBoolean(false);

    private static final String COL_PRIMAIRE = "primaire";
    private static final String COL_ACCENT   = "accent";
    private static final String COL_DANGER   = "danger";
    private static final String COL_MODE     = "theme_mode";

    private static final String KEY_PRIMARY  = "primary";
    private static final String KEY_ACCENT   = "accent";
    private static final String KEY_ERROR    = "error";

    /** Code MySQL : violation de clé étrangère (Cannot add or update a child row). */
    private static final int MYSQL_FK_VIOLATION = 1452;

    private final Connection conn;
    private final String userEmail;

    public ThemeData(Connection conn, String userEmail) {
        this.conn = Objects.requireNonNull(conn, "conn");
        this.userEmail = Objects.requireNonNull(userEmail, "userEmail").trim();
    }

    // ============================================================
    //  Chargement
    // ============================================================
    public ThemeConfig charger() throws SQLException {
        return chargerOptional().orElseGet(() -> new ThemeConfig(ThemeConfig.Mode.LIGHT));
    }

    public Optional<ThemeConfig> chargerOptional() throws SQLException {
        String sql = "SELECT primaire, accent, danger, theme_mode FROM themes WHERE user_email = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, userEmail);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    LOGGER.info("Aucun thème en base pour '" + userEmail + "'");
                    return Optional.empty();
                }

                Map<String, String> overrides = new LinkedHashMap<>(3);
                putIfNotBlank(overrides, KEY_PRIMARY, rs.getString(COL_PRIMAIRE));
                putIfNotBlank(overrides, KEY_ACCENT,  rs.getString(COL_ACCENT));
                putIfNotBlank(overrides, KEY_ERROR,   rs.getString(COL_DANGER));

                ThemeConfig.Mode mode = parseMode(rs.getString(COL_MODE));
                return Optional.of(ThemeConfig.fromMap(overrides, mode));
            }
        } catch (SQLSyntaxErrorException e) {
            // Inclut l'erreur 1054 : colonne theme_mode absente (migration non appliquée)
            if (SCHEMA_WARNED.compareAndSet(false, true)) {
                LOGGER.log(Level.SEVERE,
                        "Table 'themes' incompatible (colonne theme_mode absente ? "
                        + "exécutez la migration). Thème par défaut utilisé.", e);
            } else {
                LOGGER.fine(() -> "Table 'themes' toujours incompatible : " + e.getMessage());
            }
            return Optional.empty();
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Erreur chargement thème pour user=" + userEmail, e);
            throw e;
        }
    }

    // ============================================================
    //  Sauvegarde (transaction explicite + vérification)
    // ============================================================
    public void sauvegarder(ThemeConfig theme, String updatedBy) throws SQLException {
        if (theme == null) throw new IllegalArgumentException("theme ne peut pas être null");

        String primaire = theme.get(KEY_PRIMARY);
        String accent   = theme.get(KEY_ACCENT);
        String danger   = theme.get(KEY_ERROR);
        String mode     = theme.getMode() != null ? theme.getMode().name() : "LIGHT";

        String sql = "INSERT INTO themes "
                + "(user_email, primaire, accent, danger, theme_mode, updated_by, source) "
                + "VALUES (?, ?, ?, ?, ?, ?, 'LOCAL') "
                + "ON DUPLICATE KEY UPDATE "
                + "  primaire      = VALUES(primaire), "
                + "  accent        = VALUES(accent), "
                + "  danger        = VALUES(danger), "
                + "  theme_mode    = VALUES(theme_mode), "
                + "  updated_by    = VALUES(updated_by), "
                + "  last_modified = CURRENT_TIMESTAMP";

        boolean autoCommitInitial = conn.getAutoCommit();
        LOGGER.info("💾 sauvegarder : user='" + userEmail + "' mode=" + mode
                + " primaire=" + primaire + " accent=" + accent + " danger=" + danger
                + " | autoCommit initial=" + autoCommitInitial);

        try {
            conn.setAutoCommit(false); // transaction explicite

            int lignes;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, userEmail);
                ps.setString(2, primaire);
                ps.setString(3, accent);
                ps.setString(4, danger);
                ps.setString(5, mode);
                ps.setString(6, updatedBy);
                lignes = ps.executeUpdate();
            }

            // Relecture : la ligne doit exister avec les valeurs écrites
            try (PreparedStatement chk = conn.prepareStatement(
                    "SELECT primaire, accent, danger, theme_mode FROM themes WHERE user_email = ?")) {
                chk.setString(1, userEmail);
                try (ResultSet rs = chk.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Thème introuvable après écriture pour '"
                                + userEmail + "' (lignes=" + lignes + ")");
                    }
                    if (!Objects.equals(primaire, rs.getString(1))
                            || !Objects.equals(accent, rs.getString(2))
                            || !Objects.equals(danger, rs.getString(3))
                            || !Objects.equals(mode,   rs.getString(4))) {
                        throw new SQLException("Valeurs relues différentes de celles écrites pour '"
                                + userEmail + "'");
                    }
                }
            }

            conn.commit();
            LOGGER.info("✅ Thème commité en base pour '" + userEmail
                    + "' (lignes affectées=" + lignes + ")");

        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ignore) { /* rien à faire */ }

            if (e.getErrorCode() == MYSQL_FK_VIOLATION) {
                String msg = "Utilisateur '" + userEmail
                        + "' absent de la table utilisateurs (clé étrangère fk_themes_user)";
                LOGGER.log(Level.SEVERE, msg, e);
                throw new SQLException(msg, e.getSQLState(), e.getErrorCode(), e);
            }
            LOGGER.log(Level.SEVERE, "Erreur sauvegarde thème pour user=" + userEmail, e);
            throw e;

        } finally {
            try { conn.setAutoCommit(autoCommitInitial); } catch (SQLException ignore) { }
        }
    }

    // ============================================================
    //  Suppression / existence
    // ============================================================
    public boolean supprimer() throws SQLException {
        String sql = "DELETE FROM themes WHERE user_email = ?";
        boolean autoCommitInitial = conn.getAutoCommit();
        try {
            conn.setAutoCommit(false);
            boolean supprime;
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, userEmail);
                supprime = ps.executeUpdate() > 0;
            }
            conn.commit();
            return supprime;
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ignore) { }
            throw e;
        } finally {
            try { conn.setAutoCommit(autoCommitInitial); } catch (SQLException ignore) { }
        }
    }

    public boolean existe() throws SQLException {
        String sql = "SELECT 1 FROM themes WHERE user_email = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, userEmail);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // ============================================================
    //  Helpers
    // ============================================================
    private static ThemeConfig.Mode parseMode(String value) {
        if (value == null || value.isBlank()) return ThemeConfig.Mode.LIGHT;
        try {
            return ThemeConfig.Mode.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            LOGGER.warning("theme_mode inconnu '" + value + "' → LIGHT");
            return ThemeConfig.Mode.LIGHT;
        }
    }

    private static void putIfNotBlank(Map<String, String> map, String key, String value) {
        if (value != null && !value.isBlank()) map.put(key, value);
    }

    @Deprecated
    public void sauvegarder(ThemeDefined theme, String updatedBy) throws SQLException {
        if (theme == null) throw new IllegalArgumentException("theme ne peut pas être null");
        sauvegarder(theme.toThemeConfig(), updatedBy);
    }
}