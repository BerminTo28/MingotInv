import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class ReamenagementData {

    private static final Logger LOGGER = Logger.getLogger(ReamenagementData.class.getName());
    private final ActiviteData activiteData = new ActiviteData();
    private final DataSource dataSource;

    public ReamenagementData() {
        this.dataSource = DatabaseConnection.getInstance().getDataSource();
    }

    public ReamenagementData(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public boolean executer(String projetIdSource,
                            String projetIdDestination,
                            String exerciceFiscal,
                            String typeReamenagement,
                            int alineaSource,
                            List<Integer> alineasDestination,
                            Map<Integer, Long> montantsDestination,
                            String motif,
                            String importedBy) {

        if (projetIdSource == null || projetIdSource.isBlank()
                || projetIdDestination == null || projetIdDestination.isBlank()
                || exerciceFiscal == null || exerciceFiscal.isBlank()) {
            LOGGER.warning("executer() : paramètres obligatoires manquants");
            return false;
        }
        if (alineaSource <= 0) {
            LOGGER.warning("executer() : alinéa source invalide");
            return false;
        }
        if (alineasDestination == null || alineasDestination.isEmpty()
                || montantsDestination == null || montantsDestination.isEmpty()) {
            LOGGER.warning("executer() : aucune destination fournie");
            return false;
        }

        long montantTotal = 0;
        for (Map.Entry<Integer, Long> e : montantsDestination.entrySet()) {
            if (e.getKey() == null || e.getKey() <= 0
                    || e.getValue() == null || e.getValue() <= 0) {
                LOGGER.warning("executer() : destination invalide " + e);
                return false;
            }
            if (e.getKey() == alineaSource
                    && projetIdSource.equals(projetIdDestination)) {
                LOGGER.warning("executer() : alinéa source == destination " + alineaSource);
                return false;
            }
            montantTotal += e.getValue();
        }
        if (montantTotal <= 0) {
            LOGGER.warning("executer() : montant total nul ou négatif");
            return false;
        }

        boolean intra = "INTRA".equalsIgnoreCase(typeReamenagement)
                        || projetIdSource.equals(projetIdDestination);
        if (!intra) {
            String progSrc = Reamenagement.extraireProgramme(projetIdSource);
            String progDst = Reamenagement.extraireProgramme(projetIdDestination);
            if (progSrc == null || !progSrc.equals(progDst)) {
                LOGGER.warning("executer() : programmes différents ("
                        + progSrc + " vs " + progDst + ")");
                return false;
            }
        }

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            long dispoSource = verrouillerAlinéa(conn, projetIdSource, exerciceFiscal, alineaSource);
            if (dispoSource < 0) {
                LOGGER.warning("executer() : source introuvable (projet="
                        + projetIdSource + ", ex=" + exerciceFiscal
                        + ", alinéa=" + alineaSource + ")");
                conn.rollback();
                return false;
            }
            if (dispoSource < montantTotal) {
                LOGGER.warning("executer() : solde insuffisant dispo="
                        + dispoSource + " < demandé=" + montantTotal);
                conn.rollback();
                return false;
            }

            for (Integer dest : alineasDestination) {
                if (dest == null || dest <= 0) continue;
                if (!alineaExiste(conn, projetIdDestination, exerciceFiscal,
                        String.valueOf(dest))) {
                    LOGGER.warning("executer() : destination introuvable "
                            + projetIdDestination + "/" + dest);
                    conn.rollback();
                    return false;
                }
            }

            majAllocation(conn, projetIdSource, exerciceFiscal,
                    String.valueOf(alineaSource), -montantTotal);

            for (Map.Entry<Integer, Long> e : montantsDestination.entrySet()) {
                majAllocation(conn, projetIdDestination, exerciceFiscal,
                        String.valueOf(e.getKey()), e.getValue());
            }

            int reamId = insererEntete(conn,
                    projetIdSource, projetIdDestination,
                    exerciceFiscal, alineaSource, montantTotal,
                    motif, importedBy, intra ? "INTRA" : "INTER");

            if (reamId <= 0) {
                LOGGER.warning("executer() : échec insertion entête");
                conn.rollback();
                return false;
            }

            insererLigne(conn, reamId, "SOURCE", alineaSource, montantTotal);
            for (Map.Entry<Integer, Long> e : montantsDestination.entrySet()) {
                insererLigne(conn, reamId, "DEST", e.getKey(), e.getValue());
            }

            conn.commit();
            LOGGER.info("✅ Réaménagement " + (intra ? "INTRA" : "INTER")
                    + " réussi : " + montantTotal + " HTG"
                    + " — " + projetIdSource + "/" + alineaSource
                    + " → " + montantsDestination);
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur executer()", e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    public boolean executer(String projetIdSource,
                            String projetIdDestination,
                            String exerciceFiscal,
                            List<Integer> alineasSource,
                            List<Integer> alineasDestination,
                            long montantTotal,
                            String motif,
                            String importedBy) {

        if (projetIdSource == null || projetIdSource.isBlank()
                || projetIdDestination == null || projetIdDestination.isBlank()
                || exerciceFiscal == null || exerciceFiscal.isBlank()) {
            LOGGER.warning("executer() : paramètres obligatoires manquants");
            return false;
        }
        if (alineasSource == null || alineasSource.isEmpty()
                || alineasDestination == null || alineasDestination.isEmpty()) {
            LOGGER.warning("executer() : listes d'alinéas vides");
            return false;
        }
        if (montantTotal <= 0) {
            LOGGER.warning("executer() : montant total <= 0");
            return false;
        }

        for (Integer a : alineasSource) {
            if (alineasDestination.contains(a) && projetIdSource.equals(projetIdDestination)) {
                LOGGER.warning("executer() : alinéa présent en source ET destination : " + a);
                return false;
            }
        }

        boolean intra = projetIdSource.equals(projetIdDestination);

        if (!intra) {
            String progSrc = Reamenagement.extraireProgramme(projetIdSource);
            String progDst = Reamenagement.extraireProgramme(projetIdDestination);
            if (progSrc == null || !progSrc.equals(progDst)) {
                LOGGER.warning("executer() : programmes différents ("
                        + progSrc + " vs " + progDst + ")");
                return false;
            }
        }

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            long totalSource = 0;
            Map<Integer, Long> dispoParSource = new LinkedHashMap<>();

            for (Integer alinea : alineasSource) {
                if (alinea == null || alinea <= 0) continue;
                long dispo = verrouillerAlinéa(conn, projetIdSource, exerciceFiscal, alinea);
                if (dispo < 0) {
                    LOGGER.warning("executer() : source introuvable " + projetIdSource + "/" + alinea);
                    conn.rollback();
                    return false;
                }
                dispoParSource.put(alinea, dispo);
                totalSource += dispo;
            }

            if (totalSource < montantTotal) {
                LOGGER.warning("executer() : solde source insuffisant "
                        + totalSource + " < " + montantTotal);
                conn.rollback();
                return false;
            }

            for (Integer alinea : alineasDestination) {
                if (alinea == null || alinea <= 0) continue;
                if (!alineaExiste(conn, projetIdDestination, exerciceFiscal,
                        String.valueOf(alinea))) {
                    LOGGER.warning("executer() : destination introuvable "
                            + projetIdDestination + "/" + alinea);
                    conn.rollback();
                    return false;
                }
            }

            Map<Integer, Long> debitsParSource = new LinkedHashMap<>();
            long resteADebiter = montantTotal;

            List<Integer> sourcesValides = new ArrayList<>();
            for (Integer a : alineasSource) {
                if (a != null && a > 0 && dispoParSource.containsKey(a)) {
                    sourcesValides.add(a);
                }
            }

            for (int i = 0; i < sourcesValides.size(); i++) {
                int alinea = sourcesValides.get(i);
                long dispo = dispoParSource.get(alinea);

                long debit;
                if (i == sourcesValides.size() - 1) {
                    debit = resteADebiter;
                } else {
                    debit = (long) ((double) montantTotal * dispo / totalSource);
                    if (debit > dispo) debit = dispo;
                    if (debit > resteADebiter) debit = resteADebiter;
                }

                if (debit > 0) {
                    debitsParSource.put(alinea, debit);
                    resteADebiter -= debit;
                }
                if (resteADebiter <= 0) break;
            }

            if (resteADebiter > 0) {
                LOGGER.warning("executer() : impossible de répartir tout le montant");
                conn.rollback();
                return false;
            }

            Map<Integer, Long> creditsParDestination = new LinkedHashMap<>();
            List<Integer> destValides = new ArrayList<>();
            for (Integer a : alineasDestination) {
                if (a != null && a > 0) destValides.add(a);
            }

            long resteACrediter = montantTotal;
            int nbDest = destValides.size();
            for (int i = 0; i < nbDest; i++) {
                int alinea = destValides.get(i);
                long credit;
                if (i == nbDest - 1) {
                    credit = resteACrediter;
                } else {
                    credit = montantTotal / nbDest;
                }
                if (credit > 0) {
                    creditsParDestination.put(alinea, credit);
                    resteACrediter -= credit;
                }
            }

            for (Map.Entry<Integer, Long> e : debitsParSource.entrySet()) {
                majAllocation(conn, projetIdSource, exerciceFiscal,
                        String.valueOf(e.getKey()), -e.getValue());
            }
            for (Map.Entry<Integer, Long> e : creditsParDestination.entrySet()) {
                majAllocation(conn, projetIdDestination, exerciceFiscal,
                        String.valueOf(e.getKey()), e.getValue());
            }

            int alineaPrincipal = sourcesValides.get(0);
            int reamId = insererEntete(conn,
                    projetIdSource, projetIdDestination,
                    exerciceFiscal, alineaPrincipal, montantTotal,
                    motif, importedBy, intra ? "INTRA" : "INTER");

            if (reamId <= 0) {
                LOGGER.warning("executer() : échec insertion entête");
                conn.rollback();
                return false;
            }

            for (Map.Entry<Integer, Long> e : debitsParSource.entrySet()) {
                insererLigne(conn, reamId, "SOURCE", e.getKey(), e.getValue());
            }
            for (Map.Entry<Integer, Long> e : creditsParDestination.entrySet()) {
                insererLigne(conn, reamId, "DEST", e.getKey(), e.getValue());
            }

            conn.commit();
            LOGGER.info("✅ Réaménagement " + (intra ? "INTRA" : "INTER")
                    + " réussi : " + montantTotal + " HTG"
                    + " — sources=" + debitsParSource
                    + " → destinations=" + creditsParDestination);
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur executer()", e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    public boolean executerMultiProjets(String projetIdSource,
                                        String projetIdDestination,
                                        String exerciceFiscal,
                                        String typeReamenagement,
                                        Map<String, List<String>> alineasSourceParProjet,
                                        Map<String, List<String>> alineasDestParProjet,
                                        Map<String, Long> montantSourceParAlinea,
                                        Map<String, Long> montantDestParAlinea,
                                        long montantTotal,
                                        String motif,
                                        String importedBy) {

        if (projetIdSource == null || projetIdSource.isBlank()
                || exerciceFiscal == null || exerciceFiscal.isBlank()
                || alineasSourceParProjet == null || alineasSourceParProjet.isEmpty()
                || alineasDestParProjet == null || alineasDestParProjet.isEmpty()
                || montantTotal <= 0) {
            LOGGER.warning("executerMultiProjets : paramètres invalides");
            return false;
        }

        long sommeSources = 0;
        for (Map.Entry<String, List<String>> e : alineasSourceParProjet.entrySet()) {
            for (String alinea : e.getValue()) {
                sommeSources += montantSourceParAlinea.getOrDefault(e.getKey() + "|" + alinea, 0L);
            }
        }
        long sommeDest = 0;
        for (Map.Entry<String, List<String>> e : alineasDestParProjet.entrySet()) {
            for (String alinea : e.getValue()) {
                sommeDest += montantDestParAlinea.getOrDefault(e.getKey() + "|" + alinea, 0L);
            }
        }
        if (sommeSources != sommeDest || sommeSources != montantTotal) {
            LOGGER.warning("executerMultiProjets : déséquilibre sources="
                    + sommeSources + " destinations=" + sommeDest
                    + " attendu=" + montantTotal);
            return false;
        }

        boolean intra = projetIdSource.equals(projetIdDestination);
        if (!intra) {
            String progSrc = Reamenagement.extraireProgramme(projetIdSource);
            String progDst = Reamenagement.extraireProgramme(projetIdDestination);
            if (progSrc == null || !progSrc.equals(progDst)) {
                LOGGER.warning("executerMultiProjets : programmes différents ("
                        + progSrc + " vs " + progDst + ")");
                return false;
            }
        }

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);

            // --- Débiter les sources (table `projets` uniquement) ---
            for (Map.Entry<String, List<String>> e : alineasSourceParProjet.entrySet()) {
                String projetId = e.getKey();
                for (String alinea : e.getValue()) {
                    if (alinea == null || alinea.isBlank()) continue;

                    String cle = projetId + "|" + alinea;
                    long montantDebit = montantSourceParAlinea.getOrDefault(cle, 0L);
                    if (montantDebit <= 0) continue;

                    if (!existeDansProjets(conn, projetId, exerciceFiscal, alinea)) {
                        LOGGER.warning("Source introuvable : " + projetId + "/" + alinea);
                        conn.rollback();
                        return false;
                    }

                    long solde = lireMontantProjets(conn, projetId, exerciceFiscal, alinea);
                    if (solde < montantDebit) {
                        LOGGER.warning("Solde insuffisant source " + projetId + "/" + alinea
                                + " : dispo=" + solde + " < demandé=" + montantDebit);
                        conn.rollback();
                        return false;
                    }

                    majAllocation(conn, projetId, exerciceFiscal, alinea, -montantDebit);
                }
            }
            for (Map.Entry<String, List<String>> e : alineasDestParProjet.entrySet()) {
                String projetId = e.getKey();
                for (String alinea : e.getValue()) {
                    if (alinea == null || alinea.isBlank()) continue;

                    String cle = projetId + "|" + alinea;
                    long montantCredit = montantDestParAlinea.getOrDefault(cle, 0L);
                    if (montantCredit <= 0) continue;

                    if (existeDansProjets(conn, projetId, exerciceFiscal, alinea)) {
                        majAllocation(conn, projetId, exerciceFiscal, alinea, montantCredit);
                    } else {
                        // Création à la volée : libellé/bailleur seront complétés
                        // plus tard par la synchro depuis `investissements`.
                        insererDansProjets(conn, projetId, exerciceFiscal, alinea,
                                montantCredit, importedBy);
                    }
                }
            }

            // --- Entête ---
            String premiereSource = alineasSourceParProjet.values().iterator().next().get(0);
            Integer alineaPrincipalInt = tryParseInt(premiereSource);
            int alineaPourEntete = (alineaPrincipalInt != null) ? alineaPrincipalInt : 0;

            int reamId = insererEntete(conn,
                    projetIdSource, projetIdDestination,
                    exerciceFiscal, alineaPourEntete, montantTotal,
                    motif, importedBy, intra ? "INTRA" : "INTER");

            if (reamId <= 0) {
                LOGGER.warning("Échec insertion entête");
                conn.rollback();
                return false;
            }

            // --- Lignes d'historique ---
            for (Map.Entry<String, List<String>> e : alineasSourceParProjet.entrySet()) {
                for (String alinea : e.getValue()) {
                    long montant = montantSourceParAlinea.getOrDefault(
                            e.getKey() + "|" + alinea, 0L);
                    Integer aInt = tryParseInt(alinea);
                    if (aInt != null && montant > 0) {
                        insererLigne(conn, reamId, "SOURCE", aInt, montant);
                    } else if (aInt == null && montant > 0) {
                        LOGGER.warning("Historique SOURCE non enregistré (alinéa texte) : " + alinea);
                    }
                }
            }
            for (Map.Entry<String, List<String>> e : alineasDestParProjet.entrySet()) {
                for (String alinea : e.getValue()) {
                    long montant = montantDestParAlinea.getOrDefault(
                            e.getKey() + "|" + alinea, 0L);
                    Integer aInt = tryParseInt(alinea);
                    if (aInt != null && montant > 0) {
                        insererLigne(conn, reamId, "DEST", aInt, montant);
                    } else if (aInt == null && montant > 0) {
                        LOGGER.warning("Historique DEST non enregistré (alinéa texte) : " + alinea);
                    }
                }
            }

            conn.commit();
            LOGGER.info("✅ Réaménagement réussi : " + montantTotal + " HTG"
                    + " (" + (intra ? "INTRA" : "INTER") + ")");
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur executerMultiProjets", e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); }
            catch (SQLException ignored) {}
        }
    }

    public Reamenagement findById(int id) {
        String sql = "SELECT * FROM reamenagements WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Reamenagement r = mapEntete(rs);
                    r.setLignes(listerLignes(id));
                    return r;
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur findById reamId=" + id, e);
        }
        return null;
    }

    public List<Reamenagement> findAll() {
        List<Reamenagement> list = new ArrayList<>();
        String sql = "SELECT * FROM reamenagements ORDER BY dateCreation DESC";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Reamenagement r = mapEntete(rs);
                r.setLignes(listerLignes(r.getId()));
                list.add(r);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur findAll reamenagements", e);
        }
        return list;
    }

    public List<Reamenagement> listerParProjet(String projetId, String exerciceFiscal) {
        List<Reamenagement> list = new ArrayList<>();
        if (projetId == null || projetId.isBlank()) return list;

        StringBuilder sql = new StringBuilder(
                "SELECT * FROM reamenagements "
              + "WHERE (projetIdSource = ? OR projetIdDestination = ?)");

        if (exerciceFiscal != null && !exerciceFiscal.isBlank()) {
            sql.append(" AND exerciceFiscal = ?");
        }
        sql.append(" ORDER BY dateCreation DESC");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            ps.setString(1, projetId.trim());
            ps.setString(2, projetId.trim());
            if (exerciceFiscal != null && !exerciceFiscal.isBlank()) {
                ps.setString(3, exerciceFiscal.trim());
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Reamenagement r = mapEntete(rs);
                    r.setLignes(listerLignes(r.getId()));
                    list.add(r);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur listerParProjet", e);
        }
        return list;
    }

    public List<ReamenagementLigne> listerLignes(int reamenagementId) {
        List<ReamenagementLigne> lignes = new ArrayList<>();
        if (reamenagementId <= 0) return lignes;

        String sql = "SELECT id, reamenagementId, sens, alineaId, montant "
                   + "FROM reamenagement_lignes "
                   + "WHERE reamenagementId = ? "
                   + "ORDER BY sens, alineaId";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, reamenagementId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ReamenagementLigne ligne = new ReamenagementLigne();
                    ligne.setId(rs.getInt("id"));
                    ligne.setReamenagementId(rs.getInt("reamenagementId"));
                    ligne.setSens(rs.getString("sens"));
                    ligne.setAlineaId(rs.getInt("alineaId"));
                    ligne.setMontant(rs.getLong("montant"));
                    lignes.add(ligne);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur listerLignes reamId=" + reamenagementId, e);
        }
        return lignes;
    }

    public Map<String, Integer> compterParExercice() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT exerciceFiscal, COUNT(*) AS nb "
                   + "FROM reamenagements "
                   + "WHERE exerciceFiscal IS NOT NULL "
                   + "GROUP BY exerciceFiscal "
                   + "ORDER BY exerciceFiscal DESC";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("exerciceFiscal"), rs.getInt("nb"));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur compterParExercice", e);
        }
        return map;
    }

    public Map<String, Long> sommeParExercice() {
        Map<String, Long> map = new LinkedHashMap<>();
        String sql = "SELECT exerciceFiscal, "
                   + "COALESCE(SUM(montantTotalTransfert),0) AS total "
                   + "FROM reamenagements "
                   + "WHERE exerciceFiscal IS NOT NULL "
                   + "GROUP BY exerciceFiscal "
                   + "ORDER BY exerciceFiscal DESC";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("exerciceFiscal"), rs.getLong("total"));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur sommeParExercice", e);
        }
        return map;
    }

    public boolean supprimer(int id) {
        String sql = "DELETE FROM reamenagements WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            int affected = ps.executeUpdate();
            LOGGER.fine(() -> "supprimer reamId=" + id + " → " + affected + " ligne(s)");
            return affected > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur supprimer reamId=" + id, e);
            return false;
        }
    }

    private Reamenagement mapEntete(ResultSet rs) throws SQLException {
        Reamenagement r = new Reamenagement();
        r.setId(rs.getInt("id"));
        r.setProjetIdSource(rs.getString("projetIdSource"));
        r.setProjetIdDestination(rs.getString("projetIdDestination"));
        r.setExerciceFiscal(rs.getString("exerciceFiscal"));

        int alineaSrc = rs.getInt("alineaSource");
        if (!rs.wasNull()) {
            r.setAlineaSource(alineaSrc);
        }

        r.setMontantTotalTransfert(rs.getLong("montantTotalTransfert"));
        r.setMotif(rs.getString("motif"));
        r.setImportedBy(rs.getString("importedBy"));
        r.setDateCreation(rs.getTimestamp("dateCreation"));

        String type = rs.getString("typeReamenagement");
        r.setType("INTER".equalsIgnoreCase(type)
                ? Reamenagement.Type.INTER
                : Reamenagement.Type.INTRA);

        return r;
    }

    private int insererEntete(Connection conn,
                              String projetIdSource, String projetIdDestination,
                              String exerciceFiscal, int alineaSource,
                              long montantTotal, String motif,
                              String importedBy, String typeReam) throws SQLException {

        String sql = "INSERT INTO reamenagements "
                   + "(projetIdSource, projetIdDestination, exerciceFiscal, "
                   + " alineaSource, montantTotalTransfert, motif, "
                   + " importedBy, typeReamenagement, dateCreation) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, NOW())";

        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, projetIdSource);
            ps.setString(2, projetIdDestination);
            ps.setString(3, exerciceFiscal);
            ps.setInt(4, alineaSource);
            ps.setLong(5, montantTotal);
            ps.setString(6, motif);
            ps.setString(7, importedBy);
            ps.setString(8, typeReam);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void insererLigne(Connection conn, int reamId,
                              String sens, int alineaId, long montant) throws SQLException {
        String sql = "INSERT INTO reamenagement_lignes "
                   + "(reamenagementId, sens, alineaId, montant) "
                   + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reamId);
            ps.setString(2, sens);
            ps.setInt(3, alineaId);
            ps.setLong(4, montant);
            ps.executeUpdate();
        }
    }

    private long verrouillerAlinéa(Connection conn, String projetId,
                                   String exercice, int alinea) throws SQLException {
        String sql = "SELECT montantAlloue FROM projets "
                   + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ? "
                   + "FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            ps.setString(3, String.valueOf(alinea));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("montantAlloue") : -1L;
            }
        }
    }

    private boolean alineaExiste(Connection conn, String projetId,
                                 String exercice, String alinea) throws SQLException {
        String sql = "SELECT 1 FROM projets "
                   + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            ps.setString(3, alinea);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean existeDansProjets(Connection conn, String projetId,
                                      String exercice, String alinea) throws SQLException {
        return alineaExiste(conn, projetId, exercice, alinea);
    }

    private long lireMontantProjets(Connection conn, String projetId,
                                    String exercice, String alinea) throws SQLException {
        String sql = "SELECT montantAlloue FROM projets "
                   + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            ps.setString(3, alinea);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("montantAlloue") : 0L;
            }
        }
    }

    private void majAllocation(Connection conn, String projetId, String exercice,
                               String alinea, long delta) throws SQLException {
        String sql = "UPDATE projets SET montantAlloue = montantAlloue + ? "
                   + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, delta);
            ps.setString(2, projetId);
            ps.setString(3, exercice);
            ps.setString(4, alinea);
            ps.executeUpdate();
        }
    }


private void insererDansProjets(Connection conn,
                                String projetId, String exercice,
                                String alinea, long montantInitial,
                                String importedBy) throws SQLException {

    String libelle = null;

    Integer alineaInt = tryParseInt(alinea);
    if (alineaInt != null) {
        // 1) activité liée à CET alinéa précis
        libelle = activiteData.trouverNomActiviteParAlinea(projetId, alineaInt);
    }

    // 2) fallback : un libellé déjà connu pour ce projet dans `projets`
    if (libelle == null || libelle.isBlank()) {
        String sqlInfo = "SELECT MAX(activite) AS activite FROM projets "
                       + "WHERE projetId = ? AND exerciceFiscal = ? "
                       + "AND activite IS NOT NULL AND activite <> ''";
        try (PreparedStatement ps = conn.prepareStatement(sqlInfo)) {
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    libelle = rs.getString("activite");
                }
            }
        }
    }

    // 3) dernier recours
    if (libelle == null || libelle.isBlank()) {
        libelle = "Alinéa " + alinea;
    }

    String sqlInsert = "INSERT INTO projets "
                     + "(exerciceFiscal, projetId, activite, alinea, "
                     + " montantAlloue, montantEngage, montantAutorise, montantDecaisse, "
                     + " bailleurId, typeBailleur, importedBy) "
                     + "VALUES (?, ?, ?, ?, ?, 0, 0, 0, NULL, NULL, ?)";

    try (PreparedStatement ps = conn.prepareStatement(sqlInsert)) {
        ps.setString(1, exercice);
        ps.setString(2, projetId);
        ps.setString(3, libelle);
        ps.setString(4, alinea);
        ps.setLong(5, montantInitial);
        ps.setString(6, importedBy);
        ps.executeUpdate();
    }

    LOGGER.info("✅ Alinéa " + alinea + " inséré dans projets "
            + "(activité='" + libelle + "', montant=" + montantInitial + ") "
            + "pour " + projetId);
}
    private static Integer tryParseInt(String s) {
        if (s == null) return null;
        try { return Integer.valueOf(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }
}