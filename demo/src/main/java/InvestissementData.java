import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class InvestissementData extends InvestissementDataOther {

    private static final Logger LOGGER =
            Logger.getLogger(InvestissementData.class.getName());

    private static final String SQL_INSERT =
            "INSERT INTO " + TABLE + " ("
          + "exerciceFiscal, departement, projetId, libelle, grandChantier, "
          + "chapitre, section, programme, pouvoir, secteur, entite, "
          + "ttAllocations, alineaId, dureeProjet, bailleur, activite, importedBy, coutAnnuel, projetNomYear"
          + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SQL_DELETE =
            "DELETE FROM " + TABLE + " WHERE id = ?";

    private static final String SQL_ALLOC_PROJET =
            "SELECT ttAllocations FROM " + TABLE
          + " WHERE projetId = ? FOR UPDATE";

    private static final String SQL_ALLOC_PROJET_HORS_GROUPE =
            "SELECT ttAllocations FROM " + TABLE
          + " WHERE projetId = ? "
          + "AND NOT (projetId = ? AND exerciceFiscal = ?) FOR UPDATE";

    private final ActiviteData activiteData = new ActiviteData();

    private record LigneSolde(int id, long solde) {}

    public InvestissementData() {
        super();
    }

    public InvestissementData(DataSource dataSource) {
        super(dataSource);
    }

    public boolean insert(Investissement inv) {
        return insert(inv, null);
    }

    public boolean insert(Investissement inv, String raisonProjet) {
        if (inv == null) {
            LOGGER.warning("insert() : investissement null");
            return false;
        }
        try {
            validerChampsObligatoires(inv);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("insert() refusé : " + e.getMessage());
            return false;
        }
        return enregistrerLignes(inv, false, raisonProjet);
    }

    public boolean update(Investissement inv) {
        return update(inv, null);
    }

    public boolean update(Investissement inv, String raisonProjet) {
        if (inv == null || inv.getId() <= 0) {
            LOGGER.warning("update() : investissement ou ID invalide");
            return false;
        }
        try {
            validerChampsObligatoires(inv);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("update() refusé : " + e.getMessage());
            return false;
        }
        return enregistrerLignes(inv, true, raisonProjet);
    }

    private boolean enregistrerLignes(Investissement inv, boolean modification, String raisonProjet) {
        try (Connection conn = dataSource.getConnection()) {

            boolean ancienAutoCommit = conn.getAutoCommit();
            boolean transactionOuverte = false;

            try {
                conn.setAutoCommit(false);
                transactionOuverte = true;

                String ancienProjet = null;
                String ancienExercice = null;

                if (modification) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "SELECT projetId, exerciceFiscal FROM " + TABLE
                          + " WHERE id = ? FOR UPDATE")) {
                        ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
                        ps.setInt(1, inv.getId());
                        try (ResultSet rs = ps.executeQuery()) {
                            if (!rs.next()) {
                                LOGGER.warning("update() : ligne introuvable ID=" + inv.getId());
                                return false;
                            }
                            ancienProjet = rs.getString(1);
                            ancienExercice = rs.getString(2);
                        }
                    }
                }

                if (!plafondProjetRespecte(conn, inv, ancienProjet, ancienExercice)) {
                    return false;
                }

                if (modification) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "DELETE FROM " + TABLE
                          + " WHERE projetId = ? AND exerciceFiscal = ?")) {
                        ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
                        ps.setString(1, ancienProjet);
                        ps.setString(2, ancienExercice);
                        ps.executeUpdate();
                    }

                    if (!safeEquals(ancienProjet, inv.getProjetId())
                            || !safeEquals(ancienExercice, inv.getExerciceFiscal())) {
                        new ProjetData(dataSource).supprimerProjetsPourProjet(
                                conn, ancienProjet, ancienExercice);
                    }
                }

                int premierId = insererLignes(conn, inv, raisonProjet);
                if (premierId <= 0) {
                    return false;
                }
                inv.setId(premierId);

                conn.commit();
                transactionOuverte = false;

                LOGGER.fine("Investissement enregistré : "
                        + inv.getBailleursMontants().size()
                        + " ligne(s), premier ID=" + premierId);
                return true;

            } finally {
                if (transactionOuverte) {
                    rollbackSilencieux(conn);
                }
                restaurerAutoCommit(conn, ancienAutoCommit);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur enregistrement Investissement "
                    + "(projet=" + inv.getProjetId() + ")", e);
            return false;
        }
    }



    private int insererLignes(Connection conn, Investissement inv, String raisonProjet)
            throws SQLException {

        int premierId = -1;
        ProjetData projetData = new ProjetData(dataSource);

        try (PreparedStatement ps = conn.prepareStatement(
                SQL_INSERT, Statement.RETURN_GENERATED_KEYS)) {

            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);

            for (BailleurMontant bm : inv.getBailleursMontants()) {
                if (bm == null || estVide(bm.getSigleBailleur())
                        || estVide(bm.getActivite())
                        || bm.getAlineaNum() <= 0 || bm.getMontant() <= 0) {
                    throw new SQLException("Ligne bailleur invalide.");
                }

                lierChampsLigne(ps, inv, bm);

                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Insertion refusée pour le bailleur "
                            + bm.getSigleBailleur());
                }

                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next() && premierId < 0) {
                        premierId = rs.getInt(1);
                    }
                }

                String typeBailleur = trouverTypeBailleur(conn, bm.getSigleBailleur());

                boolean ok = projetData.upsertProjetDepuisInvestissement(
                        conn,
                        inv.getExerciceFiscal(),
                        inv.getProjetId(),
                        bm.getActivite(),
                        String.valueOf(bm.getAlineaNum()),
                        bm.getMontant(),
                        bm.getSigleBailleur(),
                        typeBailleur,
                        raisonProjet,
                        inv.getImportedBy()
                );

                if (!ok) {
                    throw new SQLException(
                            "Synchronisation `projets` refusée pour l'alinéa "
                            + bm.getAlineaNum());
                }
            }
        }
        return premierId;
    }

    private String trouverTypeBailleur(Connection conn, String sigle) throws SQLException {
        if (estVide(sigle)) return null;
        String sql = "SELECT is_local FROM bailleurs WHERE sigle = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, sigle.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBoolean("is_local") ? "LOCAL" : "EXTERNE";
                }
            }
        }
        return null;
    }

    private static boolean safeEquals(String a, String b) {
        if (a == null) return b == null;
        return a.trim().equalsIgnoreCase(b == null ? null : b.trim());
    }

    private static void lierChampsLigne(PreparedStatement ps,
                                        Investissement inv,
                                        BailleurMontant bm) throws SQLException {

        String nomYear = !estVide(inv.getProjetNomYear())
                ? inv.getProjetNomYear()
                : inv.construireProjetNomYear();

        ps.setString(1, nettoyer(inv.getExerciceFiscal()));
        ps.setString(2, nettoyer(inv.getDepartement()));
        ps.setString(3, nettoyer(inv.getProjetId()));
        ps.setString(4, nettoyer(inv.getLibelle()));
        ps.setString(5, nettoyer(inv.getGrandChantier()));
        ps.setInt(6, inv.getChapitre());
        ps.setInt(7, inv.getSection());
        ps.setInt(8, inv.getProgramme());
        ps.setInt(9, inv.getPouvoir());
        ps.setInt(10, inv.getSecteur());
        ps.setInt(11, inv.getEntite());
        ps.setLong(12, bm.getMontant());
        ps.setInt(13, bm.getAlineaNum());
        ps.setString(14, nettoyer(inv.getDureeProjet()));
        ps.setString(15, nettoyer(bm.getSigleBailleur()));
        ps.setString(16, nettoyer(bm.getActivite()));
        ps.setString(17, nettoyer(inv.getImportedBy()));
        ps.setLong(18, inv.getCoutAnnuel());
        ps.setString(19, nettoyer(nomYear));
    }

    private boolean plafondProjetRespecte(
            Connection conn,
            Investissement inv,
            String projetExclu,
            String exerciceExclu) throws SQLException {

        String projetId = nettoyer(inv.getProjetId());

        long coutTotal;
        try {
            coutTotal = activiteData.calculerMontantTotal(projetId);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("Plafond refusé : projetId invalide ("
                    + e.getMessage() + ")");
            return false;
        }

        if (coutTotal <= 0) {
            LOGGER.warning("Plafond refusé : aucun coût d'activité "
                    + "enregistré pour le projet " + projetId);
            return false;
        }

        long aAjouter = 0L;
        try {
            for (BailleurMontant bm : inv.getBailleursMontants()) {
                aAjouter = Math.addExact(aAjouter, bm.getMontant());
            }
        } catch (ArithmeticException e) {
            LOGGER.warning("Plafond refusé : dépassement numérique (lignes)");
            return false;
        }

        long existant = sommeAllocationsVerrouillee(
                conn, projetId, projetExclu, exerciceExclu);

        long nouvelleSomme;
        try {
            nouvelleSomme = Math.addExact(existant, aAjouter);
        } catch (ArithmeticException e) {
            LOGGER.warning("Plafond refusé : dépassement numérique, projet="
                    + projetId);
            return false;
        }

        if (nouvelleSomme > coutTotal) {
            LOGGER.warning("Plafond dépassé : projet=" + projetId
                    + ", allocations=" + nouvelleSomme
                    + ", coût des activités=" + coutTotal);
            return false;
        }
        return true;
    }

    public boolean supprimer(int id) {
        if (id <= 0) {
            LOGGER.warning("supprimer() : ID invalide");
            return false;
        }

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SQL_DELETE)) {

            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
            ps.setInt(1, id);

            return ps.executeUpdate() == 1;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur suppression investissement ID=" + id, e);
            return false;
        }
    }

    private long sommeAllocationsVerrouillee(
            Connection conn,
            String projetId,
            String projetExclu,
            String exerciceExclu) throws SQLException {

        boolean avecExclusion =
                projetExclu != null && exerciceExclu != null;

        String sql = avecExclusion
                ? SQL_ALLOC_PROJET_HORS_GROUPE
                : SQL_ALLOC_PROJET;

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
            ps.setString(1, projetId);

            if (avecExclusion) {
                ps.setString(2, projetExclu);
                ps.setString(3, exerciceExclu);
            }

            long somme = 0L;

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    somme = Math.addExact(somme, rs.getLong(1));
                }
            } catch (ArithmeticException e) {
                throw new SQLException(
                        "Somme des allocations hors limites : " + projetId, e);
            }

            return somme;
        }
    }

    public boolean transfererIntraAllocations(
            String projetId,
            String exerciceFiscal,
            int alineaSource,
            Map<Integer, Long> destinations) {

        if (estVide(projetId)
                || estVide(exerciceFiscal)
                || alineaSource <= 0
                || destinations == null
                || destinations.isEmpty()) {

            LOGGER.warning("Transfert refusé : paramètres incomplets");
            return false;
        }

        final Map<Integer, Long> aTransferer;
        final long montantTotal;

        try {
            aTransferer = nettoyerDestinations(alineaSource, destinations);

            montantTotal = aTransferer.values()
                    .stream()
                    .mapToLong(Long::longValue)
                    .reduce(0L, Math::addExact);

        } catch (IllegalArgumentException | ArithmeticException e) {
            LOGGER.warning("Transfert refusé : " + e.getMessage());
            return false;
        }

        String projet = projetId.trim();
        String exercice = exerciceFiscal.trim();

        try (Connection conn = dataSource.getConnection()) {

            boolean ancienAutoCommit;
            try {
                ancienAutoCommit = conn.getAutoCommit();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE,
                        "Impossible de lire AutoCommit (transfert)", e);
                return false;
            }

            if (!ancienAutoCommit) {
                LOGGER.severe("Transfert refusé : transaction externe détectée");
                return false;
            }

            boolean transactionOuverte = false;

            try {
                conn.setAutoCommit(false);
                transactionOuverte = true;

                boolean succes = executerTransfert(
                        conn, projet, exercice,
                        alineaSource, aTransferer, montantTotal);

                if (!succes) {
                    conn.rollback();
                    transactionOuverte = false;
                    return false;
                }

                conn.commit();
                transactionOuverte = false;

                LOGGER.info("Transfert réussi : "
                        + montantTotal + " HTG, source=" + alineaSource
                        + ", destinations=" + aTransferer);

                return true;

            } catch (SQLException | RuntimeException e) {

                if (transactionOuverte) {
                    rollbackSilencieux(conn);
                    transactionOuverte = false;
                }

                LOGGER.log(Level.SEVERE,
                        "Erreur pendant le transfert", e);

                return false;

            } finally {
                if (transactionOuverte) {
                    rollbackSilencieux(conn);
                }
                restaurerAutoCommit(conn, ancienAutoCommit);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Connexion impossible pendant le transfert", e);
            return false;
        }
    }

    private boolean executerTransfert(
            Connection conn,
            String projetId,
            String exercice,
            int alineaSource,
            Map<Integer, Long> destinations,
            long montantTotal) throws SQLException {

        TreeSet<Integer> alineas = new TreeSet<>();
        alineas.add(alineaSource);
        alineas.addAll(destinations.keySet());

        Map<Integer, List<LigneSolde>> lignesParAlinea = new LinkedHashMap<>();
        Map<Integer, Long> soldes = new LinkedHashMap<>();

        for (Integer alinea : alineas) {
            List<LigneSolde> lignes = verrouillerEtLireLignes(conn, projetId, exercice, alinea);
            long solde = 0L;
            for (LigneSolde ls : lignes) {
                try {
                    solde = Math.addExact(solde, ls.solde());
                } catch (ArithmeticException e) {
                    throw new SQLException("Dépassement numérique pour l'alinéa " + alinea, e);
                }
            }
            lignesParAlinea.put(alinea, lignes);
            soldes.put(alinea, solde);
        }

        long soldeSource = soldes.get(alineaSource);
        if (soldeSource < montantTotal) {
            LOGGER.warning("Solde insuffisant : disponible="
                    + soldeSource + ", demandé=" + montantTotal);
            return false;
        }

        for (Map.Entry<Integer, Long> destination : destinations.entrySet()) {
            long solde = soldes.get(destination.getKey());
            long montant = destination.getValue();
            if (solde > Long.MAX_VALUE - montant) {
                LOGGER.warning("Dépassement numérique : alinéa " + destination.getKey());
                return false;
            }
        }

        long restantADebiter = montantTotal;
        String sqlDebitLigne =
                "UPDATE " + TABLE
                + " SET ttAllocations = ttAllocations - ? "
                + "WHERE id = ? AND ttAllocations >= ?";

        try (PreparedStatement ps = conn.prepareStatement(sqlDebitLigne)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
            for (LigneSolde ls : lignesParAlinea.get(alineaSource)) {
                if (restantADebiter <= 0) break;
                long debit = Math.min(ls.solde(), restantADebiter);
                if (debit <= 0) continue;
                ps.setLong(1, debit);
                ps.setInt(2, ls.id());
                ps.setLong(3, debit);
                if (ps.executeUpdate() != 1) {
                    LOGGER.warning("Débit refusé sur ligne ID=" + ls.id());
                    return false;
                }
                restantADebiter -= debit;
            }
        }

        if (restantADebiter > 0) {
            LOGGER.warning("Débit incomplet sur l'alinéa source " + alineaSource);
            return false;
        }

        String sqlCreditLigne =
                "UPDATE " + TABLE
                + " SET ttAllocations = ttAllocations + ? "
                + "WHERE id = ? AND ttAllocations <= ?";

        try (PreparedStatement ps = conn.prepareStatement(sqlCreditLigne)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
            for (Map.Entry<Integer, Long> destination : destinations.entrySet()) {
                int alinea = destination.getKey();
                long montant = destination.getValue();
                List<LigneSolde> lignesDest = lignesParAlinea.get(alinea);
                if (lignesDest == null || lignesDest.isEmpty()) {
                    LOGGER.warning("Aucune ligne destination pour l'alinéa " + alinea);
                    return false;
                }
                LigneSolde cible = lignesDest.get(0);
                if (cible.solde() > Long.MAX_VALUE - montant) {
                    LOGGER.warning("Dépassement numérique ligne ID=" + cible.id());
                    return false;
                }
                ps.setLong(1, montant);
                ps.setInt(2, cible.id());
                ps.setLong(3, Long.MAX_VALUE - montant);
                if (ps.executeUpdate() != 1) {
                    LOGGER.warning("Crédit refusé : alinéa " + alinea);
                    return false;
                }
            }
        }

        return true;
    }

    private List<LigneSolde> verrouillerEtLireLignes(
            Connection conn,
            String projetId,
            String exercice,
            int alinea) throws SQLException {

        String sql =
                "SELECT id, ttAllocations FROM " + TABLE
                + " WHERE projetId = ? "
                + "AND exerciceFiscal = ? "
                + "AND alineaId = ? "
                + "ORDER BY id FOR UPDATE";

        List<LigneSolde> lignes = new ArrayList<>();

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            ps.setInt(3, alinea);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    long montant = rs.getLong("ttAllocations");
                    if (rs.wasNull() || montant < 0) {
                        throw new SQLException("Allocation invalide pour l'alinéa " + alinea);
                    }
                    lignes.add(new LigneSolde(id, montant));
                }
            }
        }

        if (lignes.isEmpty()) {
            throw new SQLException("Alinéa introuvable : " + alinea);
        }

        return lignes;
    }

    private static Map<Integer, Long> nettoyerDestinations(
            int alineaSource,
            Map<Integer, Long> brut) {
        Map<Integer, Long> propre = new LinkedHashMap<>();
        for (Map.Entry<Integer, Long> e : brut.entrySet()) {
            Integer alinea = e.getKey();
            Long montant = e.getValue();
            if (alinea == null || montant == null) {
                throw new IllegalArgumentException(
                        "Destination ou montant manquant");
            }

            if (alinea <= 0 || alinea.equals(alineaSource)) {
                throw new IllegalArgumentException(
                        "Alinéa invalide : " + alinea);
            }

            if (montant < 0) {
                throw new IllegalArgumentException(
                        "Montant négatif : " + alinea);
            }

            if (montant > 0) {
                propre.put(alinea, montant);
            }
        }

        if (propre.isEmpty()) {
            throw new IllegalArgumentException(
                    "Aucun montant à transférer");
        }

        return propre;
    }

    public Map<String, Long> calculerAllocationsTotalesParProjet() {
        Map<String, Long> resultats = new LinkedHashMap<>();

        String sql = """
            SELECT projetId,
                   COALESCE(SUM(ttAllocations), 0) AS allocation_totale
            FROM """ + TABLE + """
            WHERE projetId IS NOT NULL
              AND TRIM(projetId) <> ''
            GROUP BY projetId
            ORDER BY projetId ASC
            """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    resultats.put(
                            rs.getString("projetId"),
                            rs.getLong("allocation_totale")
                    );
                }
            }

            LOGGER.info(
                    "[INVESTISSEMENTS] Allocations totales calculées pour "
                    + resultats.size() + " projets.");

        } catch (SQLException e) {
            LOGGER.log(
                    Level.SEVERE,
                    "[INVESTISSEMENTS] Erreur de calcul des allocations par projet.",
                    e);
        }

        return resultats;
    }

    private static void validerChampsObligatoires(Investissement inv) {
        if (estVide(inv.getExerciceFiscal())) {
            throw new IllegalArgumentException("exerciceFiscal obligatoire");
        }
        if (estVide(inv.getProjetId())) {
            throw new IllegalArgumentException("projetId obligatoire");
        }
        if (estVide(inv.getLibelle())) {
            throw new IllegalArgumentException("libelle obligatoire");
        }
        if (inv.getBailleursMontants() == null
                || inv.getBailleursMontants().isEmpty()) {
            throw new IllegalArgumentException(
                    "Au moins un bailleur avec son montant est obligatoire");
        }
        for (BailleurMontant bm : inv.getBailleursMontants()) {
            if (bm == null || estVide(bm.getSigleBailleur())) {
                throw new IllegalArgumentException("Bailleur obligatoire sur chaque ligne");
            }
            if (estVide(bm.getActivite())) {
                throw new IllegalArgumentException("Activité obligatoire sur chaque ligne");
            }
            if (bm.getAlineaNum() <= 0) {
                throw new IllegalArgumentException("Alinéa obligatoire sur chaque ligne (> 0)");
            }
            if (bm.getMontant() <= 0) {
                throw new IllegalArgumentException("Montant > 0 obligatoire sur chaque ligne");
            }
        }
        if (inv.getTtAllocations() < 0) {
            throw new IllegalArgumentException(
                    "ttAllocations ne peut pas être négatif");
        }
    }

    private static void rollbackSilencieux(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur rollback", e);
        }
    }

    private static void restaurerAutoCommit(
            Connection conn,
            boolean valeur) {
        try {
            conn.setAutoCommit(valeur);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING,
                    "Impossible de restaurer AutoCommit", e);
        }
    }
}