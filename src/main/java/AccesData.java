import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Accès aux droits (table "acces").
 *
 * - Sans état : une connexion est empruntée au pool HikariCP pour chaque
 *   opération puis rendue (plus de connexion retenue à vie).
 * - Toutes les valeurs passent par des requêtes paramétrées ; les noms de
 *   colonnes viennent uniquement de la liste MODULES, validée au chargement.
 * - Une panne technique lève AccesDataException : elle n'est plus confondue
 *   avec "aucun accès".
 */
public class AccesData implements AutoCloseable {

    private static final Logger LOGGER =
            Logger.getLogger(AccesData.class.getName());

    private static final int QUERY_TIMEOUT_SECONDS = 10;
    private static final int MAX_ID_LENGTH = 254;
    private static final Pattern SQL_IDENTIFIER =
            Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,63}$");

    private static final List<String> MODULES = List.of(
            "dashboard", "projets", "investissements", "techniciendossiers",
            "reamenagements", "rapports", "analyses", "contrat", "maphaiti",
            "tableaudonnees", "moduletcd", "previsions", "performances",
            "guideconformite", "ficheretour", "loadtz",
            "rapportsreamenagements", "financementexterne", "assignations",
            "messagerie", "theme", "activites", "bailleurs", "ministeres",
            "departements", "noms", "coutannuelactivite", "rapportActivites",
            "rapportdasip"
    );

    // SQL construit une seule fois, à partir de noms validés
    private static final String COLUMNS;
    private static final String SELECT_ONE_SQL;
    private static final String SELECT_ALL_SQL;
    private static final String INSERT_SQL;
    private static final String UPDATE_SQL;

    static {
        StringBuilder cols = new StringBuilder("mail_technicien, accesConnexion");
        StringBuilder set = new StringBuilder("accesConnexion = ?");
        StringBuilder marks = new StringBuilder("?, ?");

        for (String module : MODULES) {
            String column = module + "Access";
            if (!SQL_IDENTIFIER.matcher(column).matches()) {
                throw new ExceptionInInitializerError(
                        "Nom de colonne invalide : " + column);
            }
            cols.append(", ").append(column);
            set.append(", ").append(column).append(" = ?");
            marks.append(", ?");
        }

        COLUMNS = cols.toString();
        SELECT_ONE_SQL = "SELECT " + COLUMNS
                + " FROM acces WHERE mail_technicien = ?";
        SELECT_ALL_SQL = "SELECT " + COLUMNS + " FROM acces";
        INSERT_SQL = "INSERT INTO acces (" + COLUMNS + ") VALUES ("
                + marks + ")";
        UPDATE_SQL = "UPDATE acces SET " + set
                + " WHERE mail_technicien = ?";
    }

    /** Erreur technique (base indisponible...), distincte de "aucun accès". */
    public static class AccesDataException extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        public AccesDataException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    /** null = on emprunte une connexion au pool à chaque opération. */
    private final Connection externalConnection;

    public AccesData() {
        this.externalConnection = null;
    }

    /**
     * Mode transaction : la connexion appartient à l'appelant, qui la ferme.
     * À n'utiliser que si nécessaire.
     */
    public AccesData(Connection connection) {
        this.externalConnection = Objects.requireNonNull(
                connection, "La connexion SQL ne peut pas être nulle.");
    }

    /** Conservé pour compatibilité (try-with-resources) : rien à fermer. */
    @Override
    public void close() {
        // Les connexions sont rendues au pool après chaque opération.
    }

    // ============================================================
    // EXÉCUTION AVEC CONNEXION COURTE
    // ============================================================

    private <T> T execute(String action, SqlWork<T> work) {
        if (externalConnection != null) {
            try {
                return work.run(externalConnection);
            } catch (SQLException e) {
                throw erreur(action, e);
            }
        }

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection()) {
            return work.run(connection);
        } catch (SQLException e) {
            throw erreur(action, e);
        }
    }

    private AccesDataException erreur(String action, SQLException e) {
        LOGGER.log(Level.SEVERE, "Erreur SQL (" + action + ")", e);
        // Message générique : aucun détail interne vers l'appelant
        return new AccesDataException(
                "Base de données indisponible (" + action + ")", e);
    }

    private static PreparedStatement prepare(Connection c, String sql)
            throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        ps.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
        return ps;
    }

    // ============================================================
    // VALIDATION / LOGS SÛRS
    // ============================================================

    /** Retourne l'identifiant nettoyé, ou null s'il est invalide. */
    private static String normaliserId(String id) {
        if (id == null) {
            return null;
        }
        String s = id.trim();
        if (s.isEmpty() || s.length() > MAX_ID_LENGTH) {
            return null;
        }
        return s;
    }

    /** Évite l'injection de lignes dans les logs. */
    private static String sur(String valeur) {
        if (valeur == null) {
            return "null";
        }
        String s = valeur.replaceAll("[\\r\\n\\t]", "_");
        return s.length() > 100 ? s.substring(0, 100) + "..." : s;
    }

    private static int masqueValide(int mask, String module) {
        if (mask < 0) {
            LOGGER.log(Level.WARNING,
                    "Masque négatif ignoré pour le module {0}", module);
            return 0;
        }
        return mask;
    }

    // ============================================================
    // CREATE
    // ============================================================

    public boolean create(Acces acces) {
        String id = acces == null ? null : normaliserId(acces.getIdTechnicien());
        if (id == null) {
            LOGGER.warning("create() : acces ou idTechnicien invalide.");
            return false;
        }

        return execute("create", c -> {
            try (PreparedStatement ps = prepare(c, INSERT_SQL)) {
                int idx = 1;
                ps.setString(idx++, id);
                ps.setBoolean(idx++, acces.isAccesConnexion());
                for (String module : MODULES) {
                    ps.setInt(idx++, masqueValide(
                            getMaskForModule(acces, module), module));
                }

                boolean ok = ps.executeUpdate() > 0;
                if (ok) {
                    LOGGER.log(Level.INFO, "Accès insérés pour {0}", sur(id));
                }
                return ok;

            } catch (SQLIntegrityConstraintViolationException e) {
                LOGGER.log(Level.WARNING,
                        "Accès déjà existants pour {0}", sur(id));
                return false;
            }
        });
    }

    // ============================================================
    // READ
    // ============================================================

    /**
     * @return les accès, ou null si l'utilisateur n'a AUCUN enregistrement.
     * @throws AccesDataException en cas de panne technique
     */
    public Acces read(String idTechnicien) {
        String id = normaliserId(idTechnicien);
        if (id == null) {
            return null;
        }

        return execute("read", c -> {
            try (PreparedStatement ps = prepare(c, SELECT_ONE_SQL)) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        LOGGER.log(Level.INFO,
                                "Accès chargés pour {0}", sur(id));
                        return mapResultSetToAcces(rs);
                    }
                    LOGGER.log(Level.INFO,
                            "Aucun accès trouvé pour {0}", sur(id));
                    return null;
                }
            }
        });
    }

    // ============================================================
    // READ ALL
    // ============================================================

    public List<Acces> readAll() {
        return execute("readAll", c -> {
            List<Acces> list = new ArrayList<>();
            try (PreparedStatement ps = prepare(c, SELECT_ALL_SQL);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapResultSetToAcces(rs));
                }
            }
            LOGGER.log(Level.INFO,
                    "{0} enregistrement(s) d'accès chargé(s).", list.size());
            return list;
        });
    }

    // ============================================================
    // UPDATE
    // ============================================================

    public boolean update(String idTechnicien, Acces acces) {
        String id = normaliserId(idTechnicien);
        if (id == null || acces == null) {
            LOGGER.warning("update() : idTechnicien ou acces invalide.");
            return false;
        }

        return execute("update", c -> {
            try (PreparedStatement ps = prepare(c, UPDATE_SQL)) {
                int idx = 1;
                ps.setBoolean(idx++, acces.isAccesConnexion());
                for (String module : MODULES) {
                    ps.setInt(idx++, masqueValide(
                            getMaskForModule(acces, module), module));
                }
                ps.setString(idx, id);

                boolean ok = ps.executeUpdate() > 0;
                if (ok) {
                    LOGGER.log(Level.INFO,
                            "Accès mis à jour pour {0}", sur(id));
                } else {
                    LOGGER.log(Level.WARNING,
                            "Aucun enregistrement mis à jour pour {0}",
                            sur(id));
                }
                return ok;
            }
        });
    }

    // ============================================================
    // DELETE
    // ============================================================

    public boolean delete(String idTechnicien) {
        String id = normaliserId(idTechnicien);
        if (id == null) {
            return false;
        }

        return execute("delete", c -> {
            try (PreparedStatement ps = prepare(c,
                    "DELETE FROM acces WHERE mail_technicien = ?")) {
                ps.setString(1, id);

                boolean ok = ps.executeUpdate() > 0;
                if (ok) {
                    LOGGER.log(Level.INFO,
                            "Accès supprimés pour {0}", sur(id));
                } else {
                    LOGGER.log(Level.WARNING,
                            "Aucun enregistrement à supprimer pour {0}",
                            sur(id));
                }
                return ok;
            }
        });
    }

    // ============================================================
    // COUNT
    // ============================================================

    public int count() {
        return execute("count", c -> {
            try (PreparedStatement ps =
                         prepare(c, "SELECT COUNT(*) FROM acces");
                 ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
    }

    // ============================================================
    // MAPPING ResultSet -> Acces
    // ============================================================

    private Acces mapResultSetToAcces(ResultSet rs) throws SQLException {

        Acces acces = new Acces();
        AccesModules m = acces.getModules();

        acces.setIdTechnicien(rs.getString("mail_technicien"));
        acces.setAccesConnexion(rs.getBoolean("accesConnexion"));

        m.setDashboardAccess(rs.getInt("dashboardAccess"));
        m.setProjetsAccess(rs.getInt("projetsAccess"));
        m.setInvestissementsAccess(rs.getInt("investissementsAccess"));
        m.setTechnicienDossiersAccess(rs.getInt("techniciendossiersAccess"));
        m.setReamenagementsAccess(rs.getInt("reamenagementsAccess"));
        m.setRapportsAccess(rs.getInt("rapportsAccess"));
        m.setAnalysesAccess(rs.getInt("analysesAccess"));
        m.setContratAccess(rs.getInt("contratAccess"));
        m.setBailleursAccess(rs.getInt("bailleursAccess"));
        m.setMinisteresAccess(rs.getInt("ministeresAccess"));
        m.setDepartementsAccess(rs.getInt("departementsAccess"));
        m.setMapHaitiAccess(rs.getInt("maphaitiAccess"));
        m.setTableauDonneesAccess(rs.getInt("tableaudonneesAccess"));
        m.setModuleTCDAccess(rs.getInt("moduletcdAccess"));
        m.setModulePrevisionsAccess(rs.getInt("previsionsAccess"));
        m.setModulePerformancesTechniciensAccess(rs.getInt("performancesAccess"));
        m.setModuleGuideConformite(rs.getInt("guideconformiteAccess"));
        m.setModuleFicheRetour(rs.getInt("ficheretourAccess"));
        m.setModuleLoadtz(rs.getInt("loadtzAccess"));
        m.setModuleRapportsReamenagements(rs.getInt("rapportsreamenagementsAccess"));
        m.setModuleFinancementExterne(rs.getInt("financementexterneAccess"));
        m.setModuleAssignations(rs.getInt("assignationsAccess"));
        m.setAccesModuleMessagerie(rs.getInt("messagerieAccess"));
        m.setModuleThemeAccess(rs.getInt("themeAccess"));
        m.setActivitesAccess(rs.getInt("activitesAccess"));
        m.setNomProjetAccess(rs.getInt("nomsAccess"));
        m.setCoutAnnuelActiviteAccess(rs.getInt("coutannuelactiviteAccess"));
        m.setModuleRapportDasipAccess(rs.getInt("rapportdasipAccess"));
        m.setModuleRapportActivites(rs.getInt("rapportActivitesAccess"));

        return acces;
    }

    // ============================================================
    // MAPPING MODULE -> MASQUE
    // ============================================================

    private int getMaskForModule(Acces acces, String module) {

        AccesModules m = acces.getModules();

        return switch (module) {
            case "dashboard" -> m.getDashboardAccess();
            case "projets" -> m.getProjetsAccess();
            case "activites" -> m.getActivitesAccess();
            case "investissements" -> m.getInvestissementsAccess();
            case "techniciendossiers" -> m.getTechnicienDossiersAccess();
            case "reamenagements" -> m.getReamenagementsAccess();
            case "rapports" -> m.getRapportsAccess();
            case "analyses" -> m.getAnalysesAccess();
            case "contrat" -> m.getContratAccess();
            case "bailleurs" -> m.getBailleursAccess();
            case "ministeres" -> m.getMinisteresAccess();
            case "departements" -> m.getDepartementsAccess();
            case "maphaiti" -> m.getMapHaitiAccess();
            case "tableaudonnees" -> m.getTableauDonneesAccess();
            case "moduletcd" -> m.getModuleTCDAccess();
            case "previsions" -> m.getModulePrevisionsAccess();
            case "performances" -> m.getModulePerformancesTechniciensAccess();
            case "guideconformite" -> m.getModuleGuideConformite();
            case "ficheretour" -> m.getModuleFicheRetour();
            case "loadtz" -> m.getModuleLoadtz();
            case "rapportsreamenagements" -> m.getModuleRapportsReamenagements();
            case "financementexterne" -> m.getModuleFinancementExterne();
            case "assignations" -> m.getModuleAssignations();
            case "messagerie" -> m.getAccesModuleMessagerie();
            case "theme" -> m.getModuleThemeAccess();
            case "noms" -> m.getNomProjetAccess();
            case "coutannuelactivite" -> m.getCoutAnnuelActiviteAccess();
            case "rapportActivites" -> m.getModuleRapportActivites();
            case "rapportdasip" -> m.getModuleRapportDasipAccess();
            default -> {
                LOGGER.log(Level.WARNING,
                        "Module non reconnu dans getMaskForModule() : {0}",
                        module);
                yield 0;
            }
        };
    }

    // ============================================================
    // MIGRATION (à appeler au démarrage uniquement)
    // ============================================================

    public void migrerTable() {
        execute("migration", c -> {
            try (Statement stmt = c.createStatement()) {

                for (String module : MODULES) {
                    String columnName = module + "Access"; // validé au chargement
                    try {
                        if (!columnExists(c, "acces", columnName)) {
                            stmt.executeUpdate("ALTER TABLE acces ADD COLUMN `"
                                    + columnName + "` INT NOT NULL DEFAULT 0");
                            LOGGER.log(Level.INFO,
                                    "Colonne {0} ajoutée à la table acces.",
                                    columnName);
                        }
                    } catch (SQLException e) {
                        LOGGER.log(Level.SEVERE,
                                "Erreur lors de l'ajout de la colonne "
                                        + columnName, e);
                    }
                }

                try {
                    if (columnExists(c, "acces", "guideConformite")) {
                        stmt.executeUpdate(
                                "UPDATE acces SET guideconformiteAccess = "
                                + "CASE WHEN guideConformite = TRUE "
                                + "THEN 1 ELSE 0 END "
                                + "WHERE guideconformiteAccess = 0");
                        LOGGER.info("Migration guideConformite effectuée.");
                    }
                } catch (SQLException e) {
                    LOGGER.log(Level.WARNING,
                            "Erreur lors de la migration guideConformite.", e);
                }

                LOGGER.info("Migration de la table acces terminée.");
            }
            return null;
        });
    }

    private boolean columnExists(Connection c, String table, String column)
            throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = prepare(c, sql)) {
            ps.setString(1, table);
            ps.setString(2, column);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}
