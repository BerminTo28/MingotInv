import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
public class ContratData {

    private static final String TABLE_NAME = "contrats";
    private static final String TABLE_TRANCHES = "tranches_contrat";
    private static final String TABLE_TAUX = "taux_contrat";
private static final Logger LOGGER =
        Logger.getLogger(ContratData.class.getName());

private static final String TABLE_INVESTISSEMENTS = "investissements";

    private static final String[] COLONNES = {
        "entreprise", "objet", "duree_mois",
        "date_entree_vigueur", "date_fin_prevue", "statut", "projet_id",
        "cout_total", "montant_brut", "montant_net", "montant_acompte",
        "decaissement_anterieur", "autorisation_exercice",
        "etat_execution", "tranche_pourcent",
        "taux_acompte", "taux_garantie", "taux_bonne_execution",
        "nombre_versements", "date_decaissement",
        "explications", "valide",
        "exercice_budgetaire", "type_contrat", "ministere"
    };

    private static final String SQL_INSERT_CONTRAT =
            "INSERT INTO " + TABLE_NAME + " (reference_contrat, "
            + String.join(", ", COLONNES) + ") VALUES (?"
            + ", ?".repeat(COLONNES.length) + ")";

    private static final String SQL_UPDATE_CONTRAT =
            "UPDATE " + TABLE_NAME + " SET "
            + String.join("=?, ", COLONNES) + "=? WHERE reference_contrat=?";

public boolean insert(Contrat contrat, String ministereAutorise) {

    // ---------- Pré-validations (chaque refus est loggué) ----------
    if (contrat == null) {
        LOGGER.warning("Insertion refusée : contrat null.");
        return false;
    }

    String reference = contrat.getReferenceContrat();

    if (ministereAutorise == null || ministereAutorise.isBlank()) {
        LOGGER.warning("Insertion refusée : ministère autorisé vide ou null"
                + " (ref=" + reference + ").");
        return false;
    }

    if (reference == null || reference.isBlank()) {
        LOGGER.warning("Insertion refusée : référence du contrat vide.");
        return false;
    }

    // Le contrat doit appartenir au ministère authentifié.
    if (!ministereAutorise.trim().equals(contrat.getMinistere())) {
        LOGGER.warning("Insertion refusée : ministère autorisé='" + ministereAutorise.trim()
                + "' différent du ministère du contrat='" + contrat.getMinistere()
                + "' (ref=" + reference + ").");
        return false;
    }

    // ---------- Écriture en base ----------
    try (Connection conn = DatabaseConnection.getInstance().getConnection()) {

        boolean autoCommitInitial = conn.getAutoCommit();

        try {
            conn.setAutoCommit(false);

            if (!projetAppartientAuMinistere(conn, contrat.getProjetId(), ministereAutorise)) {
                throw new SQLException("Le projet '" + contrat.getProjetId()
                        + "' n'existe pas dans la table " + TABLE_INVESTISSEMENTS
                        + " pour l'entité " + ministereAutorise.trim() + ".");
            }

            try (PreparedStatement ps = conn.prepareStatement(SQL_INSERT_CONTRAT)) {

                ps.setString(1, reference.trim());
                bindContract(ps, contrat, 2);

                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Échec de l'insertion du contrat (aucune ligne insérée).");
                }
            }

            insertTranches(conn, reference.trim(), contrat.getTranches());

            if (!insertTaux(conn, reference.trim(), contrat.getTauxEcheances())) {
                throw new SQLException("Échec de l'enregistrement des taux du contrat.");
            }

            conn.commit();
            LOGGER.info("Contrat inséré avec succès : " + reference.trim()
                    + " (ministère " + ministereAutorise.trim() + ")");
            return true;

        } catch (SQLException | RuntimeException e) {

            try {
                conn.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            LOGGER.log(Level.SEVERE,
                    "Erreur insertion contrat : ref=" + reference
                    + ", ministère=" + ministereAutorise
                    + ", projetId=" + contrat.getProjetId()
                    + " | cause : " + e.getMessage(), e);
            return false;

        } finally {
            try {
                conn.setAutoCommit(autoCommitInitial);
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "Restauration autoCommit impossible.", e);
            }
        }

    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE,
                "Connexion impossible pour insertion contrat ref=" + reference
                + " : " + e.getMessage(), e);
        return false;
    }
}

    private boolean projetAppartientAuMinistere(
            Connection conn,
            String projetId,
            String ministere) throws SQLException {

        if (projetId == null || projetId.isBlank()) {
            throw new SQLException("Aucun projet n'est renseigné pour ce contrat.");
        }

        if (ministere == null || ministere.isBlank()) {
            throw new SQLException("Le ministère n'est pas renseigné.");
        }

        final String code = ministere.trim();
        final String projet = projetId.trim();

        if (!code.matches("\\d{4}")) {
            throw new SQLException(
                    "Code ministère invalide (4 chiffres attendus) : '" + code + "'.");
        }

        if (!Constantes.isValidMinistereCode(code)) {
            throw new SQLException(
                    "Code ministère inconnu dans Constantes : '" + code + "'.");
        }

        final int entite = Integer.parseInt(code);

        String sql =
                "SELECT 1 FROM " + TABLE_INVESTISSEMENTS
              + " WHERE LOWER(TRIM(projetId)) = LOWER(TRIM(?))"
              + " AND entite = ?"
              + " LIMIT 1";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, projet);
            ps.setInt(2, entite);
            ps.setQueryTimeout(30);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return true;
                }
            }
        }

        diagnostiquerProjetIntrouvable(conn, projet, entite);

        return false;
    }


    private void diagnostiquerProjetIntrouvable(
            Connection conn,
            String projet,
            int entiteAttendue) {

        try {

            List<Integer> entitesTrouvees = new ArrayList<>();

            String sqlInv =
                    "SELECT DISTINCT entite FROM " + TABLE_INVESTISSEMENTS
                  + " WHERE LOWER(TRIM(projetId)) = LOWER(TRIM(?)) LIMIT 10";

            try (PreparedStatement ps = conn.prepareStatement(sqlInv)) {
                ps.setString(1, projet);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        entitesTrouvees.add(rs.getInt(1));
                    }
                }
            }

            if (!entitesTrouvees.isEmpty()) {
                LOGGER.warning("Projet '" + projet + "' présent dans "
                        + TABLE_INVESTISSEMENTS + " mais sous l'entité "
                        + entitesTrouvees + " (attendue : " + entiteAttendue + ").");
                return;
            }

            boolean dansActivites = false;

            String sqlAct =
                    "SELECT 1 FROM activites_projet"
                  + " WHERE LOWER(TRIM(projet_id)) = LOWER(TRIM(?)) LIMIT 1";

            try (PreparedStatement ps = conn.prepareStatement(sqlAct)) {
                ps.setString(1, projet);

                try (ResultSet rs = ps.executeQuery()) {
                    dansActivites = rs.next();
                }
            }

            LOGGER.warning("Projet '" + projet + "' absent de "
                    + TABLE_INVESTISSEMENTS
                    + (dansActivites
                        ? " (mais présent dans activites_projet)."
                        : " et de activites_projet."));

        } catch (SQLException e) {
            LOGGER.log(Level.WARNING,
                    "Diagnostic du projet impossible : " + e.getMessage(), e);
        }
    }
   
public boolean update(Contrat contrat, String ministereAutorise) {

    if (contrat == null) {
        LOGGER.warning("Modification refusée : contrat null.");
        return false;
    }

    String reference = contrat.getReferenceContrat();

    if (ministereAutorise == null || ministereAutorise.isBlank()) {
        LOGGER.warning("Modification refusée : ministère autorisé vide ou null"
                + " (ref=" + reference + ").");
        return false;
    }

    if (reference == null || reference.isBlank()) {
        LOGGER.warning("Modification refusée : référence du contrat vide.");
        return false;
    }

    String refClean = reference.trim();
    String minAutoriseClean = ministereAutorise.trim();

    if (!minAutoriseClean.equals(contrat.getMinistere())) {
        LOGGER.warning("Modification refusée : ministère autorisé='" + minAutoriseClean
                + "' différent du ministère du contrat='" + contrat.getMinistere()
                + "' (ref=" + refClean + ").");
        return false;
    }

    try (Connection conn = DatabaseConnection.getInstance().getConnection()) {

        boolean autoCommitInitial = conn.getAutoCommit();

        try {
            conn.setAutoCommit(false);

            String ministereExistant;
            String verification =
                    "SELECT ministere FROM " + TABLE_NAME
                  + " WHERE reference_contrat = ? FOR UPDATE";

            try (PreparedStatement ps = conn.prepareStatement(verification)) {
                ps.setString(1, refClean);

                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Contrat '" + refClean + "' introuvable.");
                    }
                    ministereExistant = rs.getString("ministere");
                    if (ministereExistant != null && !ministereExistant.isBlank()
                            && !minAutoriseClean.equals(ministereExistant.trim())) {
                        throw new SQLException("Accès non autorisé : le contrat '" + refClean
                                + "' appartient au ministère " + ministereExistant.trim() + ".");
                    }
                }
            }

            if (!projetAppartientAuMinistere(conn, contrat.getProjetId(), minAutoriseClean)) {
                throw new SQLException("Le projet '" + contrat.getProjetId()
                        + "' n'existe pas dans la table " + TABLE_INVESTISSEMENTS
                        + " pour l'entité " + minAutoriseClean + ".");
            }

            try (PreparedStatement ps = conn.prepareStatement(SQL_UPDATE_CONTRAT)) {
                int next = bindContract(ps, contrat, 1);
                ps.setString(next, refClean);

                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Modification du contrat impossible (aucune ligne mise à jour).");
                }
            }

            deleteTranches(conn, refClean);
            insertTranches(conn, refClean, contrat.getTranches());

            deleteTaux(conn, refClean);
            if (!insertTaux(conn, refClean, contrat.getTauxEcheances())) {
                throw new SQLException("Échec de l'enregistrement des taux du contrat.");
            }

            conn.commit();
            LOGGER.info("Contrat modifié avec succès : " + refClean
                    + " (ministère " + minAutoriseClean + ")");
            return true;

        } catch (SQLException | RuntimeException e) {

            try {
                conn.rollback();
            } catch (SQLException rollbackException) {
                e.addSuppressed(rollbackException);
            }

            LOGGER.log(Level.SEVERE,
                    "Erreur modification contrat : ref=" + refClean
                    + ", ministère=" + minAutoriseClean
                    + ", projetId=" + contrat.getProjetId()
                    + " | cause : " + e.getMessage(), e);
            return false;

        } finally {
            try {
                conn.setAutoCommit(autoCommitInitial);
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "Restauration autoCommit impossible.", e);
            }
        }

    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE,
                "Connexion impossible pour modification contrat ref=" + refClean
                + " : " + e.getMessage(), e);
        return false;
    }
}
  public boolean delete(String reference) {
    if (reference == null || reference.isBlank()) {
        LOGGER.warning("Suppression refusée : référence vide ou null.");
        return false;
    }

    String refClean = reference.trim();

    try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
        boolean autoCommitInitial = conn.getAutoCommit();
        try {
            conn.setAutoCommit(false);

            deleteTranches(conn, refClean);
            deleteTaux(conn, refClean);

            try (PreparedStatement psDelSupports = conn.prepareStatement(
                    "DELETE FROM supports_obligatoires WHERE reference_contrat = ?")) {
                psDelSupports.setString(1, refClean);
                psDelSupports.executeUpdate();
            }

            int affected;
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM " + TABLE_NAME + " WHERE reference_contrat = ?")) {
                ps.setString(1, refClean);
                affected = ps.executeUpdate();
            }

            if (affected <= 0) {
                conn.rollback();
                return false;
            }

            conn.commit();
            return true;

        } catch (SQLException | RuntimeException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackEx) {
                e.addSuppressed(rollbackEx);
            }
            LOGGER.log(Level.SEVERE, "Erreur DELETE contrat ref=" + refClean + " : " + e.getMessage(), e);
            return false;
        } finally {
            try {
                conn.setAutoCommit(autoCommitInitial);
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "Restauration autoCommit impossible.", e);
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "Erreur connexion DELETE contrat ref=" + refClean + " : " + e.getMessage(), e);
        return false;
    }
}

    public Contrat findByReference(String reference) {

        String sql = "SELECT * FROM " + TABLE_NAME + " WHERE reference_contrat = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, reference);

            try (ResultSet rs = ps.executeQuery()) {
                List<Contrat> liste = lireContrats(conn, rs);
                return liste.isEmpty() ? null : liste.get(0);
            }
        } catch (SQLException e) {
            System.err.println("Erreur FIND contrat : " + e.getMessage());
            return null;
        }
    }

    public List<Contrat> findAll() {
        String sql = "SELECT * FROM " + TABLE_NAME
                + " ORDER BY exercice_budgetaire DESC, reference_contrat";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return lireContrats(conn, rs);
        } catch (SQLException e) {
            System.err.println("Erreur FIND ALL contrats : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<Contrat> findByProjetId(String projetId) {

        String sql = "SELECT * FROM " + TABLE_NAME + " WHERE projet_id = ? "
                + "ORDER BY exercice_budgetaire DESC, reference_contrat";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, projetId);

            try (ResultSet rs = ps.executeQuery()) {
                return lireContrats(conn, rs);
            }

        } catch (SQLException e) {
            System.err.println("Erreur FIND BY PROJET : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<Contrat> findByExerciceBudgetaire(String exerciceBudgetaire) {

        String sql = "SELECT * FROM " + TABLE_NAME + " WHERE exercice_budgetaire = ? "
                + "ORDER BY reference_contrat";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, exerciceBudgetaire);

            try (ResultSet rs = ps.executeQuery()) {
                return lireContrats(conn, rs);
            }

        } catch (SQLException e) {
            System.err.println("Erreur FIND BY EXERCICE : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<Contrat> findByCriteres(String statut, String entreprise, String motCle) {

        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_NAME + " WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (statut != null && !statut.trim().isEmpty()) {
            sql.append(" AND statut = ?");
            params.add(statut.trim());
        }

        if (entreprise != null && !entreprise.trim().isEmpty()) {
            sql.append(" AND entreprise LIKE ?");
            params.add("%" + entreprise.trim() + "%");
        }

        if (motCle != null && !motCle.trim().isEmpty()) {
            sql.append(" AND (reference_contrat LIKE ? OR objet LIKE ? "
                    + "OR projet_id LIKE ? OR ministere LIKE ?)");
            String recherche = "%" + motCle.trim() + "%";
            for (int i = 0; i < 4; i++) params.add(recherche);
        }

        sql.append(" ORDER BY exercice_budgetaire DESC");

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                return lireContrats(conn, rs);
            }
        } catch (SQLException e) {
            System.err.println("Erreur RECHERCHE contrats : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private List<Contrat> lireContrats(Connection conn, ResultSet rs) throws SQLException {
        List<Contrat> liste = new ArrayList<>();
        while (rs.next()) {
            liste.add(mapResultSetToContrat(rs));
        }

        for (Contrat c : liste) {
            c.setTranches(lireTranches(conn, c.getReferenceContrat()));
            c.setTauxEcheances(lireTaux(conn, c.getReferenceContrat()));
        }
        return liste;
    }

     public List<ContratTranche> chargerTranches(String referenceContrat, Connection conn) {
        try {
            return lireTranches(conn, referenceContrat);
        } catch (SQLException e) {
            System.err.println("Erreur chargement tranches : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<ContratTranche> chargerTranches(String referenceContrat) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return lireTranches(conn, referenceContrat);
        } catch (SQLException e) {
            System.err.println("Erreur connexion tranches : " + e.getMessage());
            return new ArrayList<>();
        }
    }

private List<ContratTranche> lireTranches(
            Connection conn,
            String referenceContrat) throws SQLException {

        List<ContratTranche> tranches = new ArrayList<>();

        String sql =
                "SELECT numero_tranche, pourcentage, montant, montant_paye, " +
                "description, reference, validee, " +
                "date_echeance, date_decaissement " +
                "FROM tranches_contrat " +
                "WHERE reference_contrat = ? " +
                "ORDER BY numero_tranche ASC";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int numero = rs.getInt("numero_tranche");
                    double pourcentage = rs.getDouble("pourcentage");
                    String description = rs.getString("description");
                    String reference = rs.getString("reference");
                    boolean validee = rs.getBoolean("validee");

                    java.sql.Date dateEcheanceSQL = rs.getDate("date_echeance");
                    java.sql.Date dateDecaissementSQL = rs.getDate("date_decaissement");

                    LocalDate dateEcheance = dateEcheanceSQL != null
                            ? dateEcheanceSQL.toLocalDate()
                            : null;

                    LocalDate dateDecaissement = dateDecaissementSQL != null
                            ? dateDecaissementSQL.toLocalDate()
                            : null;

                    ContratTranche tranche = new ContratTranche(
                            numero,
                            pourcentage,
                            description,
                            reference,
                            validee,
                            dateEcheance
                    );

                    tranche.setMontant(rs.getLong("montant"));
                    tranche.setMontantPaye(rs.getLong("montant_paye"));
                    tranche.setDateDecaissement(dateDecaissement);

                    tranches.add(tranche);
                }
            }
        }

        return tranches;
    }


    private void deleteTranches(Connection conn, String referenceContrat) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM " + TABLE_TRANCHES + " WHERE reference_contrat = ?")) {
            ps.setString(1, referenceContrat);
            ps.executeUpdate();
        }
    }

 private void insertTranches(
            Connection conn,
            String referenceContrat,
            List<ContratTranche> tranches) throws SQLException {

        if (tranches == null || tranches.isEmpty()) {
            return;
        }

        String sql =
                "INSERT INTO tranches_contrat (" +
                "reference_contrat, numero_tranche, pourcentage, " +
                "montant, montant_paye, description, reference, " +
                "date_echeance, date_decaissement, validee" +
                ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            int nombreAjoute = 0;

            for (ContratTranche tranche : tranches) {

                if (tranche == null) {
                    continue;
                }

                ps.setString(1, referenceContrat);
                ps.setInt(2, tranche.getNumero());
                ps.setDouble(3, tranche.getPourcentage());
                ps.setLong(4, tranche.getMontant());
                ps.setLong(5, tranche.getMontantPaye());
                ps.setString(6, tranche.getDescription());
                ps.setString(7, tranche.getReference());

                if (tranche.getDateEcheance() != null) {
                    ps.setDate(8, java.sql.Date.valueOf(tranche.getDateEcheance()));
                } else {
                    ps.setNull(8, java.sql.Types.DATE);
                }

                if (tranche.getDateDecaissement() != null) {
                    ps.setDate(9, java.sql.Date.valueOf(tranche.getDateDecaissement()));
                } else {
                    ps.setNull(9, java.sql.Types.DATE);
                }

                ps.setBoolean(10, tranche.isValidee());

                ps.addBatch();
                nombreAjoute++;
            }

            if (nombreAjoute == 0) {
                return;
            }

            int[] resultats = ps.executeBatch();

            for (int resultat : resultats) {
                if (resultat == java.sql.Statement.EXECUTE_FAILED) {
                    throw new SQLException(
                            "Échec de l'enregistrement des tranches du contrat."
                    );
                }
            }
        }
    }

    public List<ContratTauxEcheance> chargerTaux(String referenceContrat, Connection conn) {
        try {
            return lireTaux(conn, referenceContrat);
        } catch (SQLException e) {
            System.err.println("Erreur chargement taux : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public List<ContratTauxEcheance> chargerTaux(String referenceContrat) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return lireTaux(conn, referenceContrat);
        } catch (SQLException e) {
            System.err.println("Erreur connexion taux : " + e.getMessage());
            return new ArrayList<>();
        }
    }

    private List<ContratTauxEcheance> lireTaux(Connection conn, String referenceContrat)
            throws SQLException {

        List<ContratTauxEcheance> list = new ArrayList<>();

        String sql = "SELECT code_taux, libelle, pourcentage, montant, "
                + "date_echeance, verifie, ordre "
                + "FROM " + TABLE_TAUX
                + " WHERE reference_contrat = ? ORDER BY ordre, code_taux";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ContratTauxEcheance(
                            rs.getString("code_taux"),
                            rs.getString("libelle"),
                            rs.getDouble("pourcentage"),
                            rs.getLong("montant"),
                            toLocalDate(rs.getDate("date_echeance")),
                            rs.getBoolean("verifie"),
                            rs.getInt("ordre")
                    ));
                }
            }
        }

        return list;
    }

    private void deleteTaux(Connection conn, String referenceContrat) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM " + TABLE_TAUX + " WHERE reference_contrat = ?")) {
            ps.setString(1, referenceContrat);
            ps.executeUpdate();
        }
    }

    private boolean insertTaux(Connection conn, String referenceContrat,
                               List<ContratTauxEcheance> tauxList) throws SQLException {

        if (tauxList == null || tauxList.isEmpty()) return true;

        String sql = "INSERT INTO " + TABLE_TAUX + " ("
                + "reference_contrat, code_taux, libelle, pourcentage, "
                + "montant, date_echeance, verifie, ordre"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            int position = 0;

            for (ContratTauxEcheance t : tauxList) {

                position++;
                if (t == null) continue;

                ps.setString(1, referenceContrat);
                ps.setString(2, t.getCode());
                ps.setString(3, t.getLibelle());
                ps.setDouble(4, t.getPourcentage());
                ps.setLong(5, t.getMontant());
                setDateOuNull(ps, 6, t.getDateEcheance());
                ps.setBoolean(7, t.isVerifie());
                ps.setInt(8, t.getOrdre() > 0 ? t.getOrdre() : position);

                ps.addBatch();
            }

            return batchReussi(ps.executeBatch());
        }
    }

    public List<Object[]> chargerSupports(String referenceContrat) {

        List<Object[]> list = new ArrayList<>();

        String sql = "SELECT verifie, nom_support "
                + "FROM supports_obligatoires WHERE reference_contrat = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Object[]{rs.getBoolean("verifie"), rs.getString("nom_support")});
                }
            }

        } catch (SQLException e) {
            System.err.println("Erreur chargement supports : " + e.getMessage());
        }

        return list;
    }

    public boolean enregistrerSupports(String referenceContrat, List<Object[]> supportsList) {

        String deleteSql = "DELETE FROM supports_obligatoires WHERE reference_contrat = ?";
        String insertSql = "INSERT INTO supports_obligatoires "
                + "(reference_contrat, nom_support, verifie) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {

            conn.setAutoCommit(false);

            try {
                try (PreparedStatement psDel = conn.prepareStatement(deleteSql)) {
                    psDel.setString(1, referenceContrat);
                    psDel.executeUpdate();
                }

                if (supportsList != null && !supportsList.isEmpty()) {
                    try (PreparedStatement psIns = conn.prepareStatement(insertSql)) {

                        for (Object[] row : supportsList) {
                            if (row == null || row.length < 2) continue;

                            psIns.setString(1, referenceContrat);
                            psIns.setString(2, (String) row[1]);
                            psIns.setBoolean(3, Boolean.TRUE.equals(row[0]));
                            psIns.addBatch();
                        }

                        psIns.executeBatch();
                    }
                }

                conn.commit();
                return true;

            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                System.err.println("Erreur supports : " + e.getMessage());
                return false;
            } finally {
                conn.setAutoCommit(true);
            }

        } catch (SQLException e) {
            System.err.println("Erreur connexion supports : " + e.getMessage());
            return false;
        }
    }

  private int bindContract(PreparedStatement ps, Contrat c, int debut) throws SQLException {

    int i = debut;

    ps.setString(i++, c.getEntreprise());
    ps.setString(i++, c.getObjet());
    ps.setInt(i++, c.getDureeMois());

    setDateOuNull(ps, i++, parseLocalDateOrNull(c.getDateEntreeEnVigueur()));
    setDateOuNull(ps, i++, parseLocalDateOrNull(c.getDateFinPrevue()));
    ps.setString(i++, c.getStatut());
    ps.setString(i++, c.getProjetId());

    ps.setLong(i++, c.getCoutTotal());
    ps.setLong(i++, c.getMontantBrut());
    ps.setLong(i++, c.getMontantNet());
    ps.setLong(i++, c.getMontantAcompte());

    ps.setLong(i++, c.getDecaissementAnterieur());
    ps.setLong(i++, c.getAutorisationExercice());
    ps.setDouble(i++, c.getEtatExecution());
    ps.setDouble(i++, c.getTranchePourcent());

    ps.setDouble(i++, c.getTauxAcompte());
    ps.setDouble(i++, c.getTauxGarantie());
    ps.setDouble(i++, c.getTauxBonneExecution());

    ps.setInt(i++, c.getNombreVersements());
    setDateOuNull(ps, i++, parseLocalDateOrNull(dateDecaissementGlobale(c)));

    ps.setString(i++, c.getExplications());
    ps.setBoolean(i++, c.isValide());
    ps.setString(i++, c.getExerciceBudgetaire());
    ps.setString(i++, c.getTypeContrat());
    ps.setString(i++, c.getMinistere());

    return i;
}

  private Contrat mapResultSetToContrat(ResultSet rs) throws SQLException {

    Contrat c = new Contrat();

    c.setReferenceContrat(rs.getString("reference_contrat"));
    c.setEntreprise(rs.getString("entreprise"));
    c.setObjet(rs.getString("objet"));
    c.setDureeMois(rs.getInt("duree_mois"));

    c.setDateEntreeEnVigueur(dateColonneToString(rs, "date_entree_vigueur"));
    c.setDateFinPrevue(dateColonneToString(rs, "date_fin_prevue"));
    c.setDateDecaissement(dateColonneToString(rs, "date_decaissement"));

    c.setStatut(rs.getString("statut"));
    c.setProjetId(rs.getString("projet_id"));

    c.setCoutTotal(rs.getLong("cout_total"));
    c.setMontantBrut(rs.getLong("montant_brut"));
    c.setMontantNet(rs.getLong("montant_net"));
    c.setMontantAcompte(rs.getLong("montant_acompte"));

    c.setDecaissementAnterieur(rs.getLong("decaissement_anterieur"));
    c.setAutorisationExercice(rs.getLong("autorisation_exercice"));

    c.setEtatExecution(rs.getDouble("etat_execution"));
    c.setTranchePourcent(rs.getDouble("tranche_pourcent"));

    c.setTauxAcompte(rs.getDouble("taux_acompte"));
    c.setTauxGarantie(rs.getDouble("taux_garantie"));
    c.setTauxBonneExecution(rs.getDouble("taux_bonne_execution"));

    c.setNombreVersements(rs.getInt("nombre_versements"));

    c.setExplications(rs.getString("explications"));
    c.setValide(rs.getBoolean("valide"));

    c.setExerciceBudgetaire(rs.getString("exercice_budgetaire"));
    c.setTypeContrat(rs.getString("type_contrat"));

    String ministere = rs.getString("ministere");
    c.setMinistere(ministere);
    c.setEntiteId(ministere);

    return c;
}
   private String dateDecaissementGlobale(Contrat c) {

    String existante = nullSiVide(c.getDateDecaissement());
    if (existante != null) return existante;

    LocalDate max = null;
    if (c.getTranches() != null) {
        for (ContratTranche t : c.getTranches()) {
            if (t == null) continue;
            LocalDate d = t.getDateDecaissement();
            if (d != null && (max == null || d.isAfter(max))) max = d;
        }
    }
    return max != null ? max.toString() : null;
}

private LocalDate parseLocalDateOrNull(String valeur) {
    String clean = nullSiVide(valeur);
    if (clean == null) return null;
    try {
        return LocalDate.parse(clean);
    } catch (Exception e) {
        return null;
    }
}

private String dateColonneToString(ResultSet rs, String colonne) throws SQLException {
    Object val = rs.getObject(colonne);
    if (val == null) return null;
    if (val instanceof Date d) return d.toLocalDate().toString();
    if (val instanceof LocalDate ld) return ld.toString();
    String str = val.toString().trim();
    return str.isEmpty() ? null : (str.length() >= 10 ? str.substring(0, 10) : str);
}

    private void setDateOuNull(PreparedStatement ps, int index, LocalDate date) throws SQLException {
        if (date != null) ps.setDate(index, Date.valueOf(date));
        else ps.setNull(index, Types.DATE);
    }

    private LocalDate toLocalDate(Date d) {
        return d != null ? d.toLocalDate() : null;
    }

    private String nullSiVide(String s) {
        return (s == null || s.trim().isEmpty()) ? null : s.trim();
    }


    private boolean batchReussi(int[] results) {
        for (int r : results) {
            if (r == Statement.EXECUTE_FAILED) return false;
        }
        return true;
    }
}