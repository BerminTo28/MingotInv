
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AccesData implements AutoCloseable {

    private static final Logger LOGGER =
            Logger.getLogger(AccesData.class.getName());

    private final Connection connection;

    /*
     * true  : connexion obtenue directement depuis HikariCP.
     * false : connexion injectée par une autre classe.
     */
    private final boolean ownsConnection;

    private static final String[] MODULES = {
        "dashboard",
        "projets",
        "investissements",
        "techniciendossiers",
        "reamenagements",
        "rapports",
        "analyses",
        "contrat",
        "maphaiti",
        "tableaudonnees",
        "moduletcd",
        "previsions",
        "performances",
        "guideconformite",
        "ficheretour",
        "loadtz",
        "rapportsreamenagements",
        "financementexterne",
        "assignations",
        "messagerie",
        "theme",
        "activites",
        "bailleurs",
        "ministeres",
        "departements",
        "noms",
        "coutannuelactivite",
        "rapportActivites",
        "rapportdasip"
    };

    // ============================================================
    // CONSTRUCTEUR : CONNEXION HIKARICP
    // ============================================================

    public AccesData() {

        try {
            this.connection =
                    DatabaseConnection.getInstance().getConnection();

            if (this.connection == null) {
                throw new SQLException(
                        "La connexion à la base de données est nulle.");
            }

            this.ownsConnection = true;

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Impossible d'obtenir la connexion à la base de données.",
                    e
            );

            throw new RuntimeException(
                    "Impossible d'obtenir la connexion à la base de données.",
                    e
            );
        }
    }

    // ============================================================
    // CONSTRUCTEUR : CONNEXION INJECTÉE
    // ============================================================

    public AccesData(Connection connection) {

        if (connection == null) {
            throw new IllegalArgumentException(
                    "La connexion SQL ne peut pas être nulle.");
        }

        this.connection = connection;
        this.ownsConnection = false;
    }

    // ============================================================
    // FERMETURE DE LA CONNEXION
    // ============================================================

    @Override
    public void close() {

        if (!ownsConnection) {
            return;
        }

        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();

                LOGGER.fine(
                        "Connexion AccesData libérée vers le pool HikariCP."
                );
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.WARNING,
                    "Erreur lors de la libération de la connexion AccesData.",
                    e
            );
        }
    }

    // ============================================================
    // CREATE
    // ============================================================

    public boolean create(Acces acces) {

        if (acces == null
                || acces.getIdTechnicien() == null
                || acces.getIdTechnicien().isBlank()) {

            LOGGER.warning(
                    "create() : acces ou idTechnicien null/vide."
            );

            return false;
        }

        String columns = buildColumnsList();

        String placeholders =
                buildPlaceholders(MODULES.length + 2);

        String sql = "INSERT INTO acces (" + columns
                + ") VALUES (" + placeholders + ")";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            int idx = 1;

            ps.setString(
                    idx++,
                    acces.getIdTechnicien().trim()
            );

            ps.setBoolean(
                    idx++,
                    acces.isAccesConnexion()
            );

            for (String module : MODULES) {

                int mask = getMaskForModule(acces, module);

                ps.setInt(idx++, mask);

                LOGGER.log(
                        Level.FINE,
                        "CREATE permission module={0}, mask={1}",
                        new Object[]{module, mask}
                );
            }

            int rows = ps.executeUpdate();

            if (rows > 0) {

                LOGGER.log(
                        Level.INFO,
                        "Accès insérés pour {0}",
                        acces.getIdTechnicien()
                );

                LOGGER.fine(acces.getPermissionsSummary());

                return true;
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors de l'insertion des accès pour "
                            + acces.getIdTechnicien(),
                    e
            );
        }

        return false;
    }

    // ============================================================
    // READ
    // ============================================================

    public Acces read(String idTechnicien) {

        if (idTechnicien == null || idTechnicien.isBlank()) {
            return null;
        }

        String sql = "SELECT " + buildColumnsList()
                + " FROM acces WHERE mail_technicien = ?";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setString(1, idTechnicien.trim());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    Acces acces = mapResultSetToAcces(rs);

                    LOGGER.log(
                            Level.INFO,
                            "Accès chargés pour {0}",
                            idTechnicien
                    );

                    LOGGER.fine(acces.getPermissionsSummary());

                    return acces;
                }

                LOGGER.log(
                        Level.INFO,
                        "Aucun accès trouvé pour {0}",
                        idTechnicien
                );

                return null;
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors de la lecture des accès pour "
                            + idTechnicien,
                    e
            );

            return null;
        }
    }

    // ============================================================
    // READ ALL
    // ============================================================

    public List<Acces> readAll() {

        List<Acces> list = new ArrayList<>();

        String sql =
                "SELECT " + buildColumnsList() + " FROM acces";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(mapResultSetToAcces(rs));
            }

            LOGGER.log(
                    Level.INFO,
                    "{0} enregistrement(s) d'accès chargé(s).",
                    list.size()
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors de la lecture de tous les accès.",
                    e
            );
        }

        return list;
    }

    // ============================================================
    // UPDATE
    // ============================================================

    public boolean update(String idTechnicien, Acces acces) {

        if (idTechnicien == null
                || idTechnicien.isBlank()
                || acces == null) {

            LOGGER.warning(
                    "update() : idTechnicien ou acces null/vide."
            );

            return false;
        }

        StringBuilder setClause =
                new StringBuilder("accesConnexion = ?");

        for (String module : MODULES) {
            setClause.append(", ")
                    .append(module)
                    .append("Access = ?");
        }

        String sql = "UPDATE acces SET " + setClause
                + " WHERE mail_technicien = ?";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            int idx = 1;

            ps.setBoolean(
                    idx++,
                    acces.isAccesConnexion()
            );

            for (String module : MODULES) {

                int mask = getMaskForModule(acces, module);

                ps.setInt(idx++, mask);

                LOGGER.log(
                        Level.FINE,
                        "UPDATE permission module={0}, mask={1}",
                        new Object[]{module, mask}
                );
            }

            ps.setString(
                    idx,
                    idTechnicien.trim()
            );

            int rows = ps.executeUpdate();

            if (rows > 0) {

                LOGGER.log(
                        Level.INFO,
                        "Accès mis à jour pour {0}",
                        idTechnicien
                );

                LOGGER.fine(acces.getPermissionsSummary());

                return true;
            }

            LOGGER.log(
                    Level.WARNING,
                    "Aucun enregistrement mis à jour pour {0}",
                    idTechnicien
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors de la mise à jour des accès pour "
                            + idTechnicien,
                    e
            );
        }

        return false;
    }

    // ============================================================
    // DELETE
    // ============================================================

    public boolean delete(String idTechnicien) {

        if (idTechnicien == null || idTechnicien.isBlank()) {
            return false;
        }

        String sql =
                "DELETE FROM acces WHERE mail_technicien = ?";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setString(1, idTechnicien.trim());

            int rows = ps.executeUpdate();

            if (rows > 0) {

                LOGGER.log(
                        Level.INFO,
                        "Accès supprimés pour {0}",
                        idTechnicien
                );

                return true;
            }

            LOGGER.log(
                    Level.WARNING,
                    "Aucun enregistrement à supprimer pour {0}",
                    idTechnicien
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors de la suppression des accès pour "
                            + idTechnicien,
                    e
            );
        }

        return false;
    }

    // ============================================================
    // COUNT
    // ============================================================

    public int count() {

        String sql = "SELECT COUNT(*) FROM acces";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors du comptage des accès.",
                    e
            );
        }

        return 0;
    }

    // ============================================================
    // MAPPING ResultSet → Acces
    // ============================================================

    private Acces mapResultSetToAcces(ResultSet rs)
            throws SQLException {

        Acces acces = new Acces();

        AccesModules m = acces.getModules();

        acces.setIdTechnicien(
                rs.getString("mail_technicien")
        );

        acces.setAccesConnexion(
                rs.getBoolean("accesConnexion")
        );

        m.setDashboardAccess(rs.getInt("dashboardAccess"));
        m.setProjetsAccess(rs.getInt("projetsAccess"));
        m.setInvestissementsAccess(rs.getInt("investissementsAccess"));

        m.setTechnicienDossiersAccess(
                rs.getInt("techniciendossiersAccess")
        );

        m.setReamenagementsAccess(
                rs.getInt("reamenagementsAccess")
        );

        m.setRapportsAccess(rs.getInt("rapportsAccess"));
        m.setAnalysesAccess(rs.getInt("analysesAccess"));
        m.setContratAccess(rs.getInt("contratAccess"));

        m.setBailleursAccess(rs.getInt("bailleursAccess"));
        m.setMinisteresAccess(rs.getInt("ministeresAccess"));
        m.setDepartementsAccess(rs.getInt("departementsAccess"));

        m.setMapHaitiAccess(rs.getInt("maphaitiAccess"));

        m.setTableauDonneesAccess(
                rs.getInt("tableaudonneesAccess")
        );

        m.setModuleTCDAccess(rs.getInt("moduletcdAccess"));

        m.setModulePrevisionsAccess(
                rs.getInt("previsionsAccess")
        );

        m.setModulePerformancesTechniciensAccess(
                rs.getInt("performancesAccess")
        );

        m.setModuleGuideConformite(
                rs.getInt("guideconformiteAccess")
        );

        m.setModuleFicheRetour(
                rs.getInt("ficheretourAccess")
        );

        m.setModuleLoadtz(
                rs.getInt("loadtzAccess")
        );

        m.setModuleRapportsReamenagements(
                rs.getInt("rapportsreamenagementsAccess")
        );

        m.setModuleFinancementExterne(
                rs.getInt("financementexterneAccess")
        );

        m.setModuleAssignations(
                rs.getInt("assignationsAccess")
        );

        m.setAccesModuleMessagerie(
                rs.getInt("messagerieAccess")
        );

        m.setModuleThemeAccess(
                rs.getInt("themeAccess")
        );

        m.setActivitesAccess(
                rs.getInt("activitesAccess")
        );

        m.setNomProjetAccess(
                rs.getInt("nomsAccess")
        );

        m.setCoutAnnuelActiviteAccess(
                rs.getInt("coutannuelactiviteAccess")
        );

        m.setModuleRapportDasipAccess(
                rs.getInt("rapportdasipAccess")
        );

        m.setModuleRapportActivites(
                rs.getInt("rapportActivitesAccess")
        );

        return acces;
    }

    // ============================================================
    // MAPPING MODULE → MASQUE
    // ============================================================

    private int getMaskForModule(Acces acces, String module) {

        AccesModules m = acces.getModules();

        return switch (module) {

            case "dashboard" ->
                    m.getDashboardAccess();

            case "projets" ->
                    m.getProjetsAccess();

            case "activites" ->
                    m.getActivitesAccess();

            case "investissements" ->
                    m.getInvestissementsAccess();

            case "techniciendossiers" ->
                    m.getTechnicienDossiersAccess();

            case "reamenagements" ->
                    m.getReamenagementsAccess();

            case "rapports" ->
                    m.getRapportsAccess();

            case "analyses" ->
                    m.getAnalysesAccess();

            case "contrat" ->
                    m.getContratAccess();

            case "bailleurs" ->
                    m.getBailleursAccess();

            case "ministeres" ->
                    m.getMinisteresAccess();

            case "departements" ->
                    m.getDepartementsAccess();

            case "maphaiti" ->
                    m.getMapHaitiAccess();

            case "tableaudonnees" ->
                    m.getTableauDonneesAccess();

            case "moduletcd" ->
                    m.getModuleTCDAccess();

            case "previsions" ->
                    m.getModulePrevisionsAccess();

            case "performances" ->
                    m.getModulePerformancesTechniciensAccess();

            case "guideconformite" ->
                    m.getModuleGuideConformite();

            case "ficheretour" ->
                    m.getModuleFicheRetour();

            case "loadtz" ->
                    m.getModuleLoadtz();

            case "rapportsreamenagements" ->
                    m.getModuleRapportsReamenagements();

            case "financementexterne" ->
                    m.getModuleFinancementExterne();

            case "assignations" ->
                    m.getModuleAssignations();

            case "messagerie" ->
                    m.getAccesModuleMessagerie();

            case "theme" ->
                    m.getModuleThemeAccess();

            case "noms" ->
                    m.getNomProjetAccess();

            case "coutannuelactivite" ->
                    m.getCoutAnnuelActiviteAccess();

            case "rapportActivites" ->
                    m.getModuleRapportActivites();

            case "rapportdasip" ->
                    m.getModuleRapportDasipAccess();

            default -> {
                LOGGER.warning(
                        "Module non reconnu dans getMaskForModule() : "
                                + module
                );

                yield 0;
            }
        };
    }

    // ============================================================
    // MIGRATION
    // ============================================================

    public void migrerTable() {

        try (Statement stmt = connection.createStatement()) {

            for (String module : MODULES) {

                String columnName = module + "Access";

                try {

                    if (!columnExists("acces", columnName)) {

                        stmt.executeUpdate(
                                "ALTER TABLE acces ADD COLUMN "
                                        + columnName
                                        + " INT DEFAULT 0"
                        );

                        LOGGER.log(
                                Level.INFO,
                                "Colonne {0} ajoutée à la table acces.",
                                columnName
                        );
                    }

                } catch (SQLException e) {

                    LOGGER.log(
                            Level.SEVERE,
                            "Erreur lors de l'ajout de la colonne "
                                    + columnName,
                            e
                    );
                }
            }

            try {

                if (columnExists("acces", "guideConformite")) {

                    stmt.executeUpdate(
                            "UPDATE acces SET guideconformiteAccess = "
                                    + "CASE WHEN guideConformite = TRUE "
                                    + "THEN 1 ELSE 0 END "
                                    + "WHERE guideconformiteAccess = 0"
                    );

                    LOGGER.info(
                            "Migration guideConformite -> "
                                    + "guideconformiteAccess effectuée."
                    );
                }

            } catch (SQLException e) {

                LOGGER.log(
                        Level.WARNING,
                        "Erreur lors de la migration guideConformite.",
                        e
                );
            }

            LOGGER.info(
                    "Migration de la table acces terminée."
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors de la migration de la table acces.",
                    e
            );
        }
    }

    // ============================================================
    // VÉRIFICATION EXISTENCE COLONNE
    // ============================================================

    private boolean columnExists(
            String tableName,
            String columnName
    ) throws SQLException {

        String sql =
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                + "WHERE TABLE_SCHEMA = DATABASE() "
                + "AND TABLE_NAME = ? AND COLUMN_NAME = ?";

        try (PreparedStatement ps =
                     connection.prepareStatement(sql)) {

            ps.setString(1, tableName);
            ps.setString(2, columnName);

            try (ResultSet rs = ps.executeQuery()) {

                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    // ============================================================
    // CONSTRUCTION DES COLONNES SQL
    // ============================================================

    private String buildColumnsList() {

        StringBuilder sb =
                new StringBuilder("mail_technicien, accesConnexion");

        for (String module : MODULES) {

            sb.append(", ")
                    .append(module)
                    .append("Access");
        }

        return sb.toString();
    }

    // ============================================================
    // CONSTRUCTION DES PARAMÈTRES SQL
    // ============================================================

    private String buildPlaceholders(int count) {

        StringBuilder sb =
                new StringBuilder(count * 3);

        for (int i = 0; i < count; i++) {

            if (i > 0) {
                sb.append(", ");
            }

            sb.append("?");
        }

        return sb.toString();
    }
}
