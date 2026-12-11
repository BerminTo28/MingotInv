import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CoutAnnuelActiviteData {

    private static final Logger LOGGER =
            Logger.getLogger(CoutAnnuelActiviteData.class.getName());

    private static final String TABLE_NAME = "cout_activite_annuel";

    private final ActiviteData activiteData;

    public CoutAnnuelActiviteData() {
        this(new ActiviteData());
    }

    public CoutAnnuelActiviteData(ActiviteData activiteData) {
        this.activiteData = Objects.requireNonNull(
                activiteData,
                "ActiviteData ne peut pas être null."
        );
    }

    private void validerCout(CoutActiviteAnnuel cout) {

        if (cout == null) {
            throw new IllegalArgumentException(
                    "Le coût annuel de l'activité est obligatoire."
            );
        }

        if (cout.getExerciceBudgetaire() == null
                || cout.getExerciceBudgetaire().isBlank()) {
            throw new IllegalArgumentException(
                    "L'exercice budgétaire est obligatoire."
            );
        }

        if (cout.getProjetId() == null || cout.getProjetId().isBlank()) {
            throw new IllegalArgumentException(
                    "L'identifiant du projet est obligatoire."
            );
        }

        if (cout.getActivite() == null || cout.getActivite().isBlank()) {
            throw new IllegalArgumentException(
                    "Le nom de l'activité est obligatoire."
            );
        }

        if (cout.getCoutAnnuelActivite() < 0) {
            throw new IllegalArgumentException(
                    "Le coût annuel ne peut pas être négatif."
            );
        }
    }


    private long montantPlafondActivite(String projetId, String nomActivite) {

        List<ActiviteMontant> activites =
                activiteData.listerParProjet(projetId);

        if (activites == null) return -1L;

        for (ActiviteMontant a : activites) {
            if (a != null
                    && a.getNom() != null
                    && a.getNom().trim().equalsIgnoreCase(
                            nomActivite.trim())) {
                return a.getMontant();
            }
        }
        return -1L;
    }

    private long sommeCoutsExistants(Connection connection,
                                     String projetId,
                                     String activite,
                                     long idExclu) throws SQLException {

        String sql =
                "SELECT COALESCE(SUM(cout_annuel_activite), 0) AS total "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ?"
                + "   AND activite = ?";

        if (idExclu > 0) {
            sql += " AND id <> ?";
        }

        try (PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            ps.setString(2, activite.trim());

            if (idExclu > 0) {
                ps.setLong(3, idExclu);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("total");
                }
                return 0L;
            }
        }
    }

    private void verifierPlafond(Connection connection,
                                 CoutActiviteAnnuel cout,
                                 long idExclu) throws SQLException {

        String projetId = cout.getProjetId().trim();
        String activite = cout.getActivite().trim();

        long plafond = montantPlafondActivite(projetId, activite);

        if (plafond < 0) {
            throw new IllegalStateException(
                    "L'activité « " + activite
                    + " » n'existe pas pour le projet " + projetId + "."
            );
        }

        long dejaAlloue = sommeCoutsExistants(
                connection, projetId, activite, idExclu);

        long total;
        try {
            total = Math.addExact(dejaAlloue, cout.getCoutAnnuelActivite());
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Dépassement numérique : total des coûts annuels "
                    + "hors limites pour l'activité « " + activite + " ».",
                    e
            );
        }

        if (total > plafond) {
            throw new IllegalArgumentException(
                    "Plafond dépassé pour l'activité « " + activite
                    + " » (projet " + projetId + ") : "
                    + "cumul des coûts annuels = " + total
                    + " > montant plafond = " + plafond + "."
            );
        }
    }

    public long ajouter(CoutActiviteAnnuel cout) {

        validerCout(cout);

        String projetId = cout.getProjetId().trim();
        String activite = cout.getActivite().trim();
        String exercice = cout.getExerciceBudgetaire().trim();

        String sql =
                "INSERT INTO " + TABLE_NAME
                + " (annee_fiscale, projet_id, activite, cout_annuel_activite) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection()) {

            boolean ancienAutoCommit = connection.getAutoCommit();

            try {
                connection.setAutoCommit(false);

                // Règle métier AVANT insertion
                verifierPlafond(connection, cout, 0L);

                try (PreparedStatement ps =
                             connection.prepareStatement(
                                     sql, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, exercice);
                    ps.setString(2, projetId);
                    ps.setString(3, activite);
                    ps.setLong(4, cout.getCoutAnnuelActivite());

                    int lignes = ps.executeUpdate();

                    if (lignes != 1) {
                        connection.rollback();
                        LOGGER.warning(
                                "[COUT_ANNUEL] Aucune ligne insérée"
                                + " | Projet : " + projetId
                                + " | Activité : " + activite
                                + " | Exercice : " + exercice
                        );
                        return -1L;
                    }

                    long id;
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (!rs.next()) {
                            connection.rollback();
                            return -1L;
                        }
                        id = rs.getLong(1);
                    }

                    connection.commit();

                    LOGGER.info(
                            "[COUT_ANNUEL] Ajout réussi"
                            + " | ID : " + id
                            + " | Projet : " + projetId
                            + " | Activité : " + activite
                            + " | Exercice : " + exercice
                            + " | Montant : " + cout.getCoutAnnuelActivite()
                    );
                    return id;
                }

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rb) {
                    e.addSuppressed(rb);
                }
                throw e;
            } finally {
                try {
                    connection.setAutoCommit(ancienAutoCommit);
                } catch (SQLException e) {
                    LOGGER.log(Level.WARNING,
                            "[COUT_ANNUEL] Restauration autoCommit échouée.", e);
                }
            }

        } catch (IllegalArgumentException | IllegalStateException e) {
            LOGGER.warning("[COUT_ANNUEL] Ajout refusé : " + e.getMessage());
            throw e;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL d'ajout"
                    + " | Projet : " + projetId, e);
            return -1L;
        }
    }

    // ============================================================
    // MODIFICATION
    // ============================================================

    public boolean modifier(long id, CoutActiviteAnnuel cout) {

        if (id <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant du coût annuel invalide."
            );
        }

        validerCout(cout);

        String projetId = cout.getProjetId().trim();
        String activite = cout.getActivite().trim();
        String exercice = cout.getExerciceBudgetaire().trim();

        String sql =
                "UPDATE " + TABLE_NAME
                + " SET annee_fiscale = ?, projet_id = ?, "
                + "    activite = ?, cout_annuel_activite = ? "
                + "WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection()) {

            boolean ancienAutoCommit = connection.getAutoCommit();

            try {
                connection.setAutoCommit(false);

                // Règle métier AVANT update : exclure la ligne courante
                verifierPlafond(connection, cout, id);

                try (PreparedStatement ps =
                             connection.prepareStatement(sql)) {

                    ps.setString(1, exercice);
                    ps.setString(2, projetId);
                    ps.setString(3, activite);
                    ps.setLong(4, cout.getCoutAnnuelActivite());
                    ps.setLong(5, id);

                    int lignes = ps.executeUpdate();

                    if (lignes != 1) {
                        connection.rollback();
                        LOGGER.warning(
                                "[COUT_ANNUEL] Modification : aucune ligne"
                                + " | ID : " + id
                        );
                        return false;
                    }

                    connection.commit();

                    LOGGER.info(
                            "[COUT_ANNUEL] Modification réussie"
                            + " | ID : " + id
                            + " | Projet : " + projetId
                            + " | Activité : " + activite
                            + " | Exercice : " + exercice
                            + " | Montant : " + cout.getCoutAnnuelActivite()
                    );
                    return true;
                }

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rb) {
                    e.addSuppressed(rb);
                }
                throw e;
            } finally {
                try {
                    connection.setAutoCommit(ancienAutoCommit);
                } catch (SQLException e) {
                    LOGGER.log(Level.WARNING,
                            "[COUT_ANNUEL] Restauration autoCommit échouée.", e);
                }
            }

        } catch (IllegalArgumentException | IllegalStateException e) {
            LOGGER.warning("[COUT_ANNUEL] Modification refusée : "
                    + e.getMessage());
            throw e;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de modification"
                    + " | ID : " + id, e);
            return false;
        }
    }

    // ============================================================
    // SUPPRESSION
    // ============================================================

    public boolean supprimer(long id) {

        if (id <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant du coût annuel invalide."
            );
        }

        String sql = "DELETE FROM " + TABLE_NAME + " WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setLong(1, id);

            int lignes = ps.executeUpdate();

            LOGGER.info(
                    "[COUT_ANNUEL] Suppression"
                    + " | ID : " + id
                    + " | Lignes : " + lignes
            );
            return lignes > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de suppression"
                    + " | ID : " + id, e);
            return false;
        }
    }

    public boolean supprimerParProjetEtActivite(String projetId,
                                                String activite) {

        if (projetId == null || projetId.isBlank()
                || activite == null || activite.isBlank()) {
            throw new IllegalArgumentException(
                    "Projet et activité sont obligatoires."
            );
        }

        String sql =
                "DELETE FROM " + TABLE_NAME
                + " WHERE projet_id = ? AND activite = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            ps.setString(2, activite.trim());

            int lignes = ps.executeUpdate();

            LOGGER.info(
                    "[COUT_ANNUEL] Suppression par projet/activité"
                    + " | Projet : " + projetId
                    + " | Activité : " + activite
                    + " | Lignes : " + lignes
            );
            return lignes > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de suppression par projet/activité",
                    e);
            return false;
        }
    }

    // ============================================================
    // RECHERCHE PAR ID
    // ============================================================

    public CoutActiviteAnnuel rechercherParId(long id) {

        if (id <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant du coût annuel invalide."
            );
        }

        String sql =
                "SELECT id, annee_fiscale, projet_id, activite, "
                + "       cout_annuel_activite "
                + "FROM " + TABLE_NAME
                + " WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setLong(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapper(rs);
                }
                return null;
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de recherche"
                    + " | ID : " + id, e);
            throw new IllegalStateException(
                    "Impossible de rechercher le coût annuel " + id, e);
        }
    }

    // ============================================================
    // RECHERCHE PAR TRIPLET (exercice, projet, activité)
    // ============================================================

    public CoutActiviteAnnuel trouverParTriplet(String exercice,
                                                String projetId,
                                                String activite) {

        if (exercice == null || exercice.isBlank()
                || projetId == null || projetId.isBlank()
                || activite == null || activite.isBlank()) {
            return null;
        }

        String sql =
                "SELECT id, annee_fiscale, projet_id, activite, "
                + "       cout_annuel_activite "
                + "FROM " + TABLE_NAME
                + " WHERE annee_fiscale = ? AND projet_id = ? "
                + "   AND activite = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, exercice.trim());
            ps.setString(2, projetId.trim());
            ps.setString(3, activite.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapper(rs);
                }
                return null;
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de recherche par triplet", e);
            return null;
        }
    }

    // ============================================================
    // LISTINGS
    // ============================================================

    public List<CoutActiviteAnnuel> listerParProjet(String projetId) {

        if (projetId == null || projetId.isBlank()) {
            return new ArrayList<>();
        }

        String sql =
                "SELECT id, annee_fiscale, projet_id, activite, "
                + "       cout_annuel_activite "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ?"
                + " ORDER BY activite ASC, annee_fiscale ASC";

        List<CoutActiviteAnnuel> resultat = new ArrayList<>();

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }

            LOGGER.info(
                    "[COUT_ANNUEL] Listing par projet"
                    + " | Projet : " + projetId
                    + " | Lignes : " + resultat.size()
            );

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de listing par projet"
                    + " | Projet : " + projetId, e);
        }

        return resultat;
    }

    public List<CoutActiviteAnnuel> listerParProjetEtExercice(
            String projetId, String exercice) {

        if (projetId == null || projetId.isBlank()
                || exercice == null || exercice.isBlank()) {
            return new ArrayList<>();
        }

        String sql =
                "SELECT id, annee_fiscale, projet_id, activite, "
                + "       cout_annuel_activite "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ? AND annee_fiscale = ?"
                + " ORDER BY activite ASC";

        List<CoutActiviteAnnuel> resultat = new ArrayList<>();

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            ps.setString(2, exercice.trim());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de listing projet/exercice", e);
        }

        return resultat;
    }

    public List<CoutActiviteAnnuel> listerParProjetEtActivite(
            String projetId, String activite) {

        if (projetId == null || projetId.isBlank()
                || activite == null || activite.isBlank()) {
            return new ArrayList<>();
        }

        String sql =
                "SELECT id, annee_fiscale, projet_id, activite, "
                + "       cout_annuel_activite "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ? AND activite = ?"
                + " ORDER BY annee_fiscale ASC";

        List<CoutActiviteAnnuel> resultat = new ArrayList<>();

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            ps.setString(2, activite.trim());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultat.add(mapper(rs));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de listing projet/activité", e);
        }

        return resultat;
    }


  
    public long calculerTotalParActivite(String projetId, String activite) {

        if (projetId == null || projetId.isBlank()
                || activite == null || activite.isBlank()) {
            return 0L;
        }

        String sql =
                "SELECT COALESCE(SUM(cout_annuel_activite), 0) AS total "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ? AND activite = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());
            ps.setString(2, activite.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong("total");
                }
                return 0L;
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de calcul du total par activité",
                    e);
            return 0L;
        }
    }


    public Map<String, Long> calculerTotauxParActivite(String projetId) {

        Map<String, Long> resultats = new LinkedHashMap<>();

        if (projetId == null || projetId.isBlank()) {
            return resultats;
        }

        String sql =
                "SELECT activite, "
                + "       COALESCE(SUM(cout_annuel_activite), 0) AS total "
                + "FROM " + TABLE_NAME
                + " WHERE projet_id = ?"
                + " GROUP BY activite"
                + " ORDER BY activite ASC";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {

            ps.setString(1, projetId.trim());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultats.put(
                            rs.getString("activite"),
                            rs.getLong("total")
                    );
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL de calcul des totaux par activité",
                    e);
        }

        return resultats;
    }



    public int enregistrerLot(String exercice,
                              String projetId,
                              List<CoutActiviteAnnuel> lignes) {

        if (exercice == null || exercice.isBlank()) {
            throw new IllegalArgumentException(
                    "L'exercice budgétaire est obligatoire.");
        }
        if (projetId == null || projetId.isBlank()) {
            throw new IllegalArgumentException(
                    "L'identifiant du projet est obligatoire.");
        }
        if (lignes == null || lignes.isEmpty()) {
            throw new IllegalArgumentException(
                    "Aucune ligne de coût annuel à enregistrer.");
        }

        final String exerciceTrim = exercice.trim();
        final String projetTrim   = projetId.trim();

        // 1) Valider chaque ligne et construire la map (activité normalisée → ligne)
        Map<String, CoutActiviteAnnuel> parActivite = new LinkedHashMap<>();
        for (CoutActiviteAnnuel l : lignes) {
            if (l == null) continue;
            if (l.getActivite() == null || l.getActivite().isBlank()) {
                throw new IllegalArgumentException(
                        "Une ligne a une activité vide.");
            }
            if (l.getCoutAnnuelActivite() < 0) {
                throw new IllegalArgumentException(
                        "Le coût annuel de l'activité « "
                        + l.getActivite() + " » ne peut pas être négatif.");
            }
            String cle = l.getActivite().trim().toLowerCase(java.util.Locale.ROOT);
            parActivite.put(cle, l);
        }

        if (parActivite.isEmpty()) {
            throw new IllegalArgumentException(
                    "Aucune ligne valide à enregistrer.");
        }

        String sqlSelect =
                "SELECT id, cout_annuel_activite "
                + "FROM " + TABLE_NAME
                + " WHERE annee_fiscale = ? AND projet_id = ? AND activite = ?";

        String sqlInsert =
                "INSERT INTO " + TABLE_NAME
                + " (annee_fiscale, projet_id, activite, cout_annuel_activite) "
                + "VALUES (?, ?, ?, ?)";

        String sqlUpdate =
                "UPDATE " + TABLE_NAME
                + " SET cout_annuel_activite = ? "
                + "WHERE id = ?";

        int totalLignes = 0;

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection()) {

            boolean ancienAutoCommit = connection.getAutoCommit();

            try {
                connection.setAutoCommit(false);

                try (PreparedStatement psSelect =
                             connection.prepareStatement(sqlSelect);
                     PreparedStatement psInsert =
                             connection.prepareStatement(sqlInsert);
                     PreparedStatement psUpdate =
                             connection.prepareStatement(sqlUpdate)) {

                    for (Map.Entry<String, CoutActiviteAnnuel> e
                            : parActivite.entrySet()) {

                        CoutActiviteAnnuel ligne = e.getValue();
                        String activite = ligne.getActivite().trim();

                        // ----- Vérification du plafond -----
                        long plafond = montantPlafondActivite(projetTrim, activite);
                        if (plafond < 0) {
                            throw new IllegalStateException(
                                    "L'activité « " + activite
                                    + " » n'existe pas pour le projet "
                                    + projetTrim + ".");
                        }

                        // Ligne existante (pour UPDATE) — on garde le montant
                        // pour le log de traçabilité.
                        long idExistant = 0L;
                        long montantExistant = 0L;

                        psSelect.setString(1, exerciceTrim);
                        psSelect.setString(2, projetTrim);
                        psSelect.setString(3, activite);
                        try (ResultSet rs = psSelect.executeQuery()) {
                            if (rs.next()) {
                                idExistant = rs.getLong("id");
                                montantExistant = rs.getLong("cout_annuel_activite");
                            }
                        }

                        long cumulAutres = sommeCoutsExistants(
                                connection, projetTrim, activite, idExistant);

                        long total;
                        try {
                            total = Math.addExact(
                                    cumulAutres, ligne.getCoutAnnuelActivite());
                        } catch (ArithmeticException ex) {
                            throw new IllegalArgumentException(
                                    "Dépassement numérique pour l'activité « "
                                    + activite + " ».", ex);
                        }

                        if (total > plafond) {
                            throw new IllegalArgumentException(
                                    "Plafond dépassé pour l'activité « "
                                    + activite + " » : cumul = " + total
                                    + " > plafond = " + plafond + ".");
                        }

                        if (idExistant > 0) {
                            psUpdate.setLong(1, ligne.getCoutAnnuelActivite());
                            psUpdate.setLong(2, idExistant);
                            totalLignes += psUpdate.executeUpdate();

                            LOGGER.fine(
                                    "[COUT_ANNUEL] UPDATE"
                                    + " | Activité : " + activite
                                    + " | Ancien : " + montantExistant
                                    + " | Nouveau : " + ligne.getCoutAnnuelActivite());
                        } else {
                            psInsert.setString(1, exerciceTrim);
                            psInsert.setString(2, projetTrim);
                            psInsert.setString(3, activite);
                            psInsert.setLong(4, ligne.getCoutAnnuelActivite());
                            totalLignes += psInsert.executeUpdate();

                            LOGGER.fine(
                                    "[COUT_ANNUEL] INSERT"
                                    + " | Activité : " + activite
                                    + " | Montant : " + ligne.getCoutAnnuelActivite());
                        }
                    }
                }

                connection.commit();

                LOGGER.info(
                        "[COUT_ANNUEL] Lot enregistré"
                        + " | Projet : " + projetTrim
                        + " | Exercice : " + exerciceTrim
                        + " | Lignes : " + totalLignes);

                return totalLignes;

            } catch (SQLException | RuntimeException ex) {
                try {
                    connection.rollback();
                } catch (SQLException rb) {
                    ex.addSuppressed(rb);
                }
                throw ex;
            } finally {
                try {
                    connection.setAutoCommit(ancienAutoCommit);
                } catch (SQLException ex) {
                    LOGGER.log(Level.WARNING,
                            "[COUT_ANNUEL] Restauration autoCommit échouée.", ex);
                }
            }

        } catch (IllegalArgumentException | IllegalStateException ex) {
            LOGGER.warning("[COUT_ANNUEL] Lot refusé : " + ex.getMessage());
            throw ex;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE,
                    "[COUT_ANNUEL] Erreur SQL lot"
                    + " | Projet : " + projetTrim, ex);
            return -1;
        }
    }

private CoutActiviteAnnuel mapper(ResultSet rs) throws SQLException {
    CoutActiviteAnnuel c = new CoutActiviteAnnuel();
    c.setId(rs.getLong("id"));
    c.setExerciceBudgetaire(rs.getString("annee_fiscale"));
    c.setProjetId(rs.getString("projet_id"));
    c.setActivite(rs.getString("activite"));
    c.setCoutAnnuelActivite(
            rs.getLong("cout_annuel_activite")
    );
    return c;
}

}