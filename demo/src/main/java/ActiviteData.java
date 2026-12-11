
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ActiviteData {

    private static final Logger LOGGER =
            Logger.getLogger(ActiviteData.class.getName());

    private static final String TABLE_NAME = "activites_projet";

    /**
     * Source de vérité pour l'existence d'un projet.
     * Toute activité doit référencer un projet enregistré
     * dans la table nom_projet.
     */
    private final NomProjetData nomProjetData;

    public ActiviteData() {
        this(new NomProjetData());
    }

    public ActiviteData(NomProjetData nomProjetData) {
        this.nomProjetData = Objects.requireNonNull(
                nomProjetData,
                "NomProjetData ne peut pas être null."
        );
    }

    // ============================================================
    // VALIDATION STRICTE DU PROJET ID
    // ============================================================

    /**
     * Vérifie :
     * 1. La présence du Projet ID.
     * 2. Son format strict.
     * 3. Son existence réelle dans nom_projet.
     *
     * @throws IllegalArgumentException si le format est incorrect
     *         ou si le projet n'existe pas.
     * @throws IllegalStateException si la vérification SQL échoue.
     */
    private String projetIdValide(String projetId) {

        if (projetId == null || projetId.isBlank()) {
            throw new IllegalArgumentException(
                    "L'identifiant du projet est obligatoire."
            );
        }

        String id = projetId.trim();

        // Validation du format : exactement 11 chiffres
        // et règles métier définies dans Constantes.
        Constantes.validerProjetId(id);

        // Vérification de l'existence réelle du projet.
        try {

            if (!nomProjetData.exists(id)) {

                LOGGER.warning(
                        "[ACTIVITES] Projet inexistant en base : " + id
                );

                throw new IllegalArgumentException(
                        "Le projet " + id
                        + " n'existe pas. Créez-le d'abord via "
                        + "le formulaire de projet."
                );
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Impossible de vérifier l'existence "
                    + "du projet : " + id,
                    e
            );

            throw new IllegalStateException(
                    "Vérification du projet impossible pour " + id,
                    e
            );
        }

        return id;
    }

    // ============================================================
    // VALIDATION D'UNE ACTIVITÉ
    // ============================================================

    private void validerActivite(ActiviteMontant activite) {

        if (activite == null) {
            throw new IllegalArgumentException(
                    "L'activité est obligatoire."
            );
        }

        if (activite.getNom() == null
                || activite.getNom().isBlank()) {

            throw new IllegalArgumentException(
                    "Le nom de l'activité est obligatoire."
            );
        }

        if (activite.getMontant() < 0) {

            throw new IllegalArgumentException(
                    "Le montant ne peut pas être négatif."
            );
        }
    }

    // ============================================================
    // CALCUL DU MONTANT TOTAL D'UN PROJET
    // ============================================================

    /**
     * Retourne le montant total des activités d'un projet existant.
     *
     * Un projet existant sans activité retourne 0.
     *
     * Une erreur SQL provoque une IllegalStateException :
     * elle ne doit jamais être confondue avec un montant nul.
     */
    public long calculerMontantTotal(String projetId) {

        String id = projetIdValide(projetId);

        String sql =
                "SELECT COALESCE(SUM(montant), 0) AS montant_total "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ?";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql)
        ) {

            ps.setString(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    long total = rs.getLong("montant_total");

                    LOGGER.info(
                            "[ACTIVITES] Calcul du montant total"
                            + " | Projet : " + id
                            + " | Montant total : " + total
                    );

                    return total;
                }

                return 0L;
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de calcul du montant total"
                    + " | Projet : " + id,
                    e
            );

            throw new IllegalStateException(
                    "Impossible de calculer le montant total "
                    + "des activités du projet " + id,
                    e
            );
        }
    }

    // ============================================================
    // AJOUT D'UNE ACTIVITÉ
    // ============================================================

    public long ajouter(
            String projetId,
            ActiviteMontant activite) {

        String idProjet = projetIdValide(projetId);

        validerActivite(activite);

        String sql =
                "INSERT INTO " + TABLE_NAME
                + " (projet_id, nom_activite, montant) "
                + "VALUES (?, ?, ?)";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(
                                sql,
                                Statement.RETURN_GENERATED_KEYS
                        )
        ) {

            ps.setString(1, idProjet);
            ps.setString(2, activite.getNom().trim());
            ps.setLong(3, activite.getMontant());

            int lignes = ps.executeUpdate();

            if (lignes != 1) {

                LOGGER.warning(
                        "[ACTIVITES] Aucune activité enregistrée."
                        + " Projet : " + idProjet
                );

                return -1;
            }

            try (ResultSet rs = ps.getGeneratedKeys()) {

                if (rs.next()) {

                    long generatedId = rs.getLong(1);

                    activite.setId(generatedId);
                    activite.setProjetId(idProjet);

                    LOGGER.info(
                            "[ACTIVITES] Activité enregistrée"
                            + " | ID : " + generatedId
                            + " | Projet : " + idProjet
                            + " | Nom : " + activite.getNom()
                            + " | Montant : " + activite.getMontant()
                    );

                    return generatedId;
                }
            }

            LOGGER.warning(
                    "[ACTIVITES] Activité enregistrée sans clé générée."
            );

            return -1;

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL lors de l'ajout"
                    + " | Projet : " + idProjet,
                    e
            );

            return -1;
        }
    }

    // ============================================================
    // AJOUT GROUPÉ ET TRANSACTIONNEL
    // ============================================================

    public boolean ajouterToutes(
            String projetId,
            List<ActiviteMontant> activites) {

        String idProjet = projetIdValide(projetId);

        if (activites == null || activites.isEmpty()) {

            throw new IllegalArgumentException(
                    "La liste des activités est obligatoire."
            );
        }

        for (ActiviteMontant activite : activites) {
            validerActivite(activite);
        }

        String sql =
                "INSERT INTO " + TABLE_NAME
                + " (projet_id, nom_activite, montant) "
                + "VALUES (?, ?, ?)";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection()
        ) {

            boolean ancienAutoCommit = connection.getAutoCommit();

            try {

                connection.setAutoCommit(false);

                try (
                        PreparedStatement ps =
                                connection.prepareStatement(
                                        sql,
                                        Statement.RETURN_GENERATED_KEYS
                                )
                ) {

                    for (ActiviteMontant activite : activites) {

                        ps.setString(1, idProjet);
                        ps.setString(2, activite.getNom().trim());
                        ps.setLong(3, activite.getMontant());

                        int lignes = ps.executeUpdate();

                        if (lignes != 1) {

                            throw new SQLException(
                                    "Échec de l'enregistrement de l'activité : "
                                    + activite.getNom()
                            );
                        }

                        try (ResultSet rs = ps.getGeneratedKeys()) {

                            if (!rs.next()) {

                                throw new SQLException(
                                        "Identifiant non généré pour : "
                                        + activite.getNom()
                                );
                            }

                            activite.setId(rs.getLong(1));
                            activite.setProjetId(idProjet);
                        }
                    }
                }

                connection.commit();

                LOGGER.info(
                        "[ACTIVITES] Enregistrement groupé réussi"
                        + " | Projet : " + idProjet
                        + " | Nombre d'activités : " + activites.size()
                );

                return true;

            } catch (SQLException | RuntimeException e) {

                try {

                    connection.rollback();

                    LOGGER.warning(
                            "[ACTIVITES] Transaction annulée"
                            + " | Projet : " + idProjet
                    );

                } catch (SQLException rollbackException) {

                    e.addSuppressed(rollbackException);
                }

                throw e;

            } finally {

                try {

                    connection.setAutoCommit(ancienAutoCommit);

                } catch (SQLException e) {

                    LOGGER.log(
                            Level.WARNING,
                            "[ACTIVITES] Impossible de restaurer autoCommit.",
                            e
                    );
                }
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur d'enregistrement groupé"
                    + " | Projet : " + idProjet,
                    e
            );

            return false;
        }
    }

    // ============================================================
    // MODIFICATION
    // ============================================================

    public boolean modifier(ActiviteMontant activite) {

        if (activite == null || activite.getId() <= 0) {

            throw new IllegalArgumentException(
                    "Activité ou identifiant invalide."
            );
        }

        validerActivite(activite);

        // Relire l'activité pour obtenir son véritable projet_id.
        ActiviteMontant existante = rechercherParId(activite.getId());

        if (existante == null) {

            LOGGER.warning(
                    "[ACTIVITES] Modification impossible : activité absente"
                    + " | ID : " + activite.getId()
            );

            return false;
        }

        String idProjet = projetIdValide(existante.getProjetId());

        activite.setProjetId(idProjet);

        String sql =
                "UPDATE " + TABLE_NAME
                + " SET nom_activite = ?, montant = ? "
                + "WHERE id = ? AND projet_id = ?";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql)
        ) {

            ps.setString(1, activite.getNom().trim());
            ps.setLong(2, activite.getMontant());
            ps.setLong(3, activite.getId());
            ps.setString(4, idProjet);

            int lignes = ps.executeUpdate();

            LOGGER.info(
                    "[ACTIVITES] Modification"
                    + " | ID : " + activite.getId()
                    + " | Projet : " + idProjet
                    + " | Nom : " + activite.getNom()
                    + " | Montant : " + activite.getMontant()
                    + " | Lignes : " + lignes
            );

            return lignes > 0;

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de modification"
                    + " | ID : " + activite.getId(),
                    e
            );

            return false;
        }
    }

    // ============================================================
    // LISTING GLOBAL
    // ============================================================

    public List<ActiviteMontant> listerTout() {

        List<ActiviteMontant> activites = new ArrayList<>();

        String sql = """
                SELECT a.id, a.projet_id, a.nom_activite, a.montant
                FROM activites_projet a
                INNER JOIN nom_projet p
                    ON p.projet_id COLLATE utf8mb4_unicode_ci
                     = a.projet_id COLLATE utf8mb4_unicode_ci
                ORDER BY a.projet_id ASC, a.id ASC
                """;

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql);

                ResultSet rs = ps.executeQuery()
        ) {

            while (rs.next()) {
                activites.add(mapper(rs));
            }

            LOGGER.info(
                    "[ACTIVITES] Listing global"
                    + " | Nombre : " + activites.size()
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur du listing global.",
                    e
            );
        }

        return activites;
    }

    // ============================================================
    // LISTING AVEC FILTRE
    // ============================================================

    public List<ActiviteMontant> listerParProjetFiltre(
            String projetId) {

        if (projetId == null || projetId.isBlank()) {
            return listerTout();
        }

        return listerParProjet(projetId);
    }

    // ============================================================
    // PROJETS DISTINCTS
    // ============================================================

    public List<String> findDistinctProjets() {

        List<String> liste = new ArrayList<>();

        String sql = """
                SELECT DISTINCT a.projet_id
                FROM activites_projet a
                INNER JOIN nom_projet p
                    ON p.projet_id COLLATE utf8mb4_unicode_ci
                     = a.projet_id COLLATE utf8mb4_unicode_ci
                WHERE a.projet_id IS NOT NULL
                  AND TRIM(a.projet_id) <> ''
                ORDER BY a.projet_id ASC
                """;

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql);

                ResultSet rs = ps.executeQuery()
        ) {

            while (rs.next()) {

                String id = rs.getString("projet_id");

                if (id != null && !id.isBlank()) {
                    liste.add(id);
                }
            }

            LOGGER.info(
                    "[ACTIVITES] Projets distincts trouvés : "
                    + liste.size()
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur findDistinctProjets.",
                    e
            );
        }

        return liste;
    }

    // ============================================================
    // SUPPRESSION PAR IDENTIFIANT
    // ============================================================

    public boolean supprimer(long id) {

        if (id <= 0) {

            throw new IllegalArgumentException(
                    "Identifiant de l'activité invalide."
            );
        }

        ActiviteMontant existante = rechercherParId(id);

        if (existante == null) {

            LOGGER.warning(
                    "[ACTIVITES] Suppression impossible : activité absente"
                    + " | ID : " + id
            );

            return false;
        }

        String idProjet = projetIdValide(existante.getProjetId());

        String sql =
                "DELETE FROM " + TABLE_NAME
                + " WHERE id = ? AND projet_id = ?";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql)
        ) {

            ps.setLong(1, id);
            ps.setString(2, idProjet);

            int lignes = ps.executeUpdate();

            LOGGER.info(
                    "[ACTIVITES] Suppression"
                    + " | ID : " + id
                    + " | Projet : " + idProjet
                    + " | Lignes : " + lignes
            );

            return lignes > 0;

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de suppression"
                    + " | ID : " + id,
                    e
            );

            return false;
        }
    }

    // ============================================================
    // SUPPRESSION PAR PROJET
    // ============================================================

    public boolean supprimerParProjet(String projetId) {

        String idProjet = projetIdValide(projetId);

        String sql =
                "DELETE FROM " + TABLE_NAME
                + " WHERE projet_id = ?";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql)
        ) {

            ps.setString(1, idProjet);

            int lignes = ps.executeUpdate();

            LOGGER.info(
                    "[ACTIVITES] Suppression par projet"
                    + " | Projet : " + idProjet
                    + " | Nombre supprimé : " + lignes
            );

            return true;

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de suppression par projet"
                    + " | Projet : " + idProjet,
                    e
            );

            return false;
        }
    }

    // ============================================================
    // RECHERCHE PAR IDENTIFIANT
    // ============================================================

    /**
     * Retourne null si l'activité n'existe pas ou si elle est orpheline.
     * Une erreur SQL est propagée sous forme d'IllegalStateException.
     */
    public ActiviteMontant rechercherParId(long id) {

        if (id <= 0) {

            throw new IllegalArgumentException(
                    "Identifiant de l'activité invalide."
            );
        }

        String sql =
                "SELECT id, projet_id, nom_activite, montant "
                + "FROM " + TABLE_NAME
                + " WHERE id = ?";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql)
        ) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    return null;
                }

                ActiviteMontant activite = mapper(rs);

                String idProjet = activite.getProjetId();

                if (idProjet == null || idProjet.isBlank()) {

                    LOGGER.warning(
                            "[ACTIVITES] Activité orpheline ignorée"
                            + " | ID : " + id
                    );

                    return null;
                }

                try {

                    if (!nomProjetData.exists(idProjet)) {

                        LOGGER.warning(
                                "[ACTIVITES] Activité liée à un projet "
                                + "inexistant"
                                + " | ID : " + id
                                + " | Projet : " + idProjet
                        );

                        return null;
                    }

                } catch (SQLException e) {

                    LOGGER.log(
                            Level.SEVERE,
                            "[ACTIVITES] Vérification du projet impossible"
                            + " | ID : " + id,
                            e
                    );

                    throw new IllegalStateException(
                            "Impossible de vérifier le projet "
                            + idProjet,
                            e
                    );
                }

                return activite;
            }

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de recherche"
                    + " | ID : " + id,
                    e
            );

            throw new IllegalStateException(
                    "Impossible de rechercher l'activité " + id,
                    e
            );
        }
    }

    // ============================================================
    // LISTING DES ACTIVITÉS D'UN PROJET
    // ============================================================

    /**
     * Important :
     *
     * - Projet inexistant : IllegalArgumentException.
     * - Projet existant sans activité : liste vide.
     * - Projet existant avec activités : liste des activités.
     * - Erreur SQL : IllegalStateException.
     *
     * Cette distinction est essentielle pour le traitement AJAX.
     */
    public List<ActiviteMontant> listerParProjet(String projetId) {

        String idProjet = projetIdValide(projetId);

        List<ActiviteMontant> activites = new ArrayList<>();

        String sql =
                "SELECT id, projet_id, nom_activite, montant "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ? ORDER BY id ASC";

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql)
        ) {

            ps.setString(1, idProjet);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    activites.add(mapper(rs));
                }
            }

            LOGGER.info(
                    "[ACTIVITES] Chargement par projet"
                    + " | Projet : " + idProjet
                    + " | Nombre : " + activites.size()
            );

            // Une liste vide est un résultat valide :
            // cela signifie que le projet existe, mais n'a aucune activité.
            return activites;

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de chargement"
                    + " | Projet : " + idProjet,
                    e
            );

            throw new IllegalStateException(
                    "Impossible de charger les activités du projet "
                    + idProjet,
                    e
            );
        }
    }

    // ============================================================
    // AGRÉGATION DES COÛTS PAR PROJET
    // ============================================================

    public Map<String, Long> calculerCoutsTotauxParProjet() {

        Map<String, Long> resultats = new LinkedHashMap<>();

        String sql = """
                SELECT a.projet_id,
                       COALESCE(SUM(a.montant), 0) AS cout_total
                FROM activites_projet a
                INNER JOIN nom_projet p
                    ON p.projet_id COLLATE utf8mb4_unicode_ci
                     = a.projet_id COLLATE utf8mb4_unicode_ci
                WHERE a.projet_id IS NOT NULL
                  AND TRIM(a.projet_id) <> ''
                GROUP BY a.projet_id
                ORDER BY a.projet_id ASC
                """;

        try (
                Connection connection =
                        DatabaseConnection.getInstance().getConnection();

                PreparedStatement ps =
                        connection.prepareStatement(sql);

                ResultSet rs = ps.executeQuery()
        ) {

            while (rs.next()) {

                resultats.put(
                        rs.getString("projet_id"),
                        rs.getLong("cout_total")
                );
            }

            LOGGER.info(
                    "[ACTIVITES] Coûts totaux calculés pour "
                    + resultats.size() + " projets."
            );

        } catch (SQLException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur SQL de calcul des coûts "
                    + "totaux par projet.",
                    e
            );
        }

        return resultats;
    }

    // ============================================================
    // MAPPER
    // ============================================================

    private ActiviteMontant mapper(ResultSet rs)
            throws SQLException {

        ActiviteMontant activite = new ActiviteMontant();

        activite.setId(rs.getLong("id"));

        activite.setProjetId(
                rs.getString("projet_id")
        );

        activite.setNom(
                rs.getString("nom_activite")
        );

        activite.setMontant(
                rs.getLong("montant")
        );

        return activite;
    }


  public String trouverNomActiviteParAlinea(String projetId, int alineaId) {

    if (projetId == null || projetId.isBlank() || alineaId <= 0) {
        return null;
    }

    String sql = "SELECT nom_activite FROM activites_projet "
               + "WHERE projet_id = ? AND alinea_id = ? LIMIT 1";

    try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {

        ps.setString(1, projetId.trim());
        ps.setInt(2, alineaId);

        try (ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                String nom = rs.getString("nom_activite");
                return (nom != null && !nom.isBlank()) ? nom : null;
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE,
                "Erreur trouverNomActiviteParAlinea " + projetId + "/" + alineaId, e);
    }
    return null;
}

public boolean upsertActivitePourAlinea(Connection conn,
                                        String projetId,
                                        int alineaId,
                                        String nomActivite,
                                        long montant) throws SQLException {

    if (projetId == null || projetId.isBlank()
            || alineaId <= 0
            || nomActivite == null || nomActivite.isBlank()) {
        return false;
    }

    String sql = "INSERT INTO activites_projet "
               + "(projet_id, alinea_id, nom_activite, montant) "
               + "VALUES (?, ?, ?, ?) "
               + "ON DUPLICATE KEY UPDATE "
               + "  nom_activite = VALUES(nom_activite), "
               + "  montant      = VALUES(montant)";

    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, projetId.trim());
        ps.setInt(2, alineaId);
        ps.setString(3, nomActivite.trim());
        ps.setLong(4, montant);
        return ps.executeUpdate() > 0;
    }
}
}
