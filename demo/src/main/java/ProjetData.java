import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.sql.DataSource;


public class ProjetData {

    private static final Logger LOGGER = Logger.getLogger(ProjetData.class.getName());
    private final DataSource dataSource;

    public ProjetData() {
        this.dataSource = DatabaseConnection.getInstance().getDataSource();
    }

    public ProjetData(DataSource dataSource) {
        this.dataSource = dataSource;
    }

   
public List<Projet> listerProjets(String exercice, String entite) {
    return listerProjets(exercice, entite, null);
}

public List<Projet> listerProjets(String exercice, String entite, String bailleur) {
    List<Projet> list = new ArrayList<>();

    if (exercice == null || exercice.isBlank()) {
        return list;
    }

    StringBuilder sql = new StringBuilder("""
        SELECT p.projetId,
               p.exerciceFiscal,
               MAX(p.activite) AS libelle,
               MAX(p.bailleurId) AS bailleur,
               MAX(p.typeBailleur) AS typeBailleur
        FROM projets p
        WHERE p.exerciceFiscal = ?
        """);

    if (entite != null && !entite.isBlank()) {
        sql.append("""
             AND p.projetId COLLATE utf8mb4_0900_ai_ci IN (
                 SELECT DISTINCT i.projetId COLLATE utf8mb4_0900_ai_ci
                 FROM investissements i
                 WHERE i.exerciceFiscal = ?
                   AND i.entite = ?
             )
            """);
    }

    if (bailleur != null && !bailleur.isBlank()) {
        sql.append("""
             AND EXISTS (
                 SELECT 1
                 FROM projets pb
                 WHERE pb.projetId = p.projetId
                   AND pb.exerciceFiscal = p.exerciceFiscal
                   AND pb.bailleurId = ?
             )
            """);
    }

    sql.append("""
        GROUP BY p.projetId, p.exerciceFiscal
        ORDER BY p.projetId
        """);

    Integer entiteId = null;

    if (entite != null && !entite.isBlank()) {
        entiteId = tryParseInt(entite);

        if (entiteId == null) {
            return list;
        }
    }

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql.toString())) {

        int idx = 1;
        ps.setString(idx++, exercice.trim());

        if (entiteId != null) {
            ps.setString(idx++, exercice.trim());
            ps.setInt(idx++, entiteId);
        }
        if (bailleur != null && !bailleur.isBlank()) {
            ps.setString(idx, bailleur.trim());
        }

        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Projet p = new Projet();

                p.setProjetId(rs.getString("projetId"));
                p.setExerciceFiscal(rs.getString("exerciceFiscal"));
                p.setLibelleProjet(rs.getString("libelle"));
                p.setBailleurId(rs.getString("bailleur"));
                p.setTypeBailleur(rs.getString("typeBailleur"));

                list.add(p);
            }
        }

    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur listerProjets", e);
    }

    return list;
}

public List<String> listerBailleurs(String exercice, String entite) {
    List<String> list = new ArrayList<>();
    if (exercice == null || exercice.isBlank()) {
        return list;
    }

    StringBuilder sql = new StringBuilder("""
        SELECT DISTINCT p.bailleurId
        FROM projets p
        WHERE p.exerciceFiscal = ?
          AND p.bailleurId IS NOT NULL
          AND TRIM(p.bailleurId) <> ''
        """);
    if (entite != null && !entite.isBlank()) {
        sql.append("""
             AND p.projetId COLLATE utf8mb4_0900_ai_ci IN (
                 SELECT DISTINCT i.projetId COLLATE utf8mb4_0900_ai_ci
                 FROM investissements i
                 WHERE i.exerciceFiscal = ?
                   AND i.entite = ?
             )
            """);
    }
    sql.append(" ORDER BY p.bailleurId");

    Integer entiteId = null;
    if (entite != null && !entite.isBlank()) {
        entiteId = tryParseInt(entite);
        if (entiteId == null) {
            return list;
        }
    }

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql.toString())) {
        int idx = 1;
        ps.setString(idx++, exercice.trim());
        if (entiteId != null) {
            ps.setString(idx++, exercice.trim());
            ps.setInt(idx, entiteId);
        }
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(rs.getString("bailleurId"));
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur listerBailleurs", e);
    }
    return list;
}

public List<ProjetAlinea> listerAlineasPourReamenagement(String projetId, String exercice) {
    List<ProjetAlinea> list = new ArrayList<>();
    if (projetId == null || exercice == null) return list;

    // 1) projets
    String sqlP = """
        SELECT id, projetId, exerciceFiscal, alinea, raisonProjet, activite,
               montantAlloue, montantEngage, montantAutorise, montantDecaisse,
               bailleurId, typeBailleur
        FROM projets
        WHERE projetId = ? AND exerciceFiscal = ?
        ORDER BY alinea
        """;
    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sqlP)) {
        ps.setString(1, projetId);
        ps.setString(2, exercice);
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapAlinea(rs));
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "Erreur listerAlineasPourReamenagement(projets)", e);
    }
    if (!list.isEmpty()) return list;

    // 2) fallback investissements
    String sqlI = """
        SELECT id, projetId, exerciceFiscal, CAST(alineaId AS CHAR) AS alinea,
               NULL AS raisonProjet, libelle AS activite, ttAllocations AS montantAlloue,
               0 AS montantEngage, 0 AS montantAutorise, 0 AS montantDecaisse,
               bailleur AS bailleurId, NULL AS typeBailleur
        FROM investissements
        WHERE projetId = ? AND exerciceFiscal = ? AND alineaId > 0
        ORDER BY alineaId
        """;
    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sqlI)) {
        ps.setString(1, projetId);
        ps.setString(2, exercice);
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(mapAlinea(rs));
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "Erreur listerAlineasPourReamenagement(investissements)", e);
    }
    return list;
}

public boolean transfererAllocationInterProjets(
        String exercice,
        String projetIdSource, String alineaSource,
        String projetIdDest,   String alineaDest,
        long montant) {

    if (exercice == null || exercice.isBlank()
            || projetIdSource == null || projetIdSource.isBlank()
            || projetIdDest   == null || projetIdDest.isBlank()
            || alineaSource   == null || alineaSource.isBlank()
            || alineaDest     == null || alineaDest.isBlank()
            || montant <= 0) {
        return false;
    }

    String exClean     = exercice.trim();
    String srcProj     = projetIdSource.trim();
    String srcAlinea   = alineaSource.trim();
    String dstProj     = projetIdDest.trim();
    String dstAlinea   = alineaDest.trim();

    try (Connection conn = dataSource.getConnection()) {
        boolean autoCommitInitial = conn.getAutoCommit();
        try {
            conn.setAutoCommit(false);

            long dispoSource;
            String sqlVerifSource =
                    "SELECT montantAlloue FROM projets "
                  + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ? FOR UPDATE";
            try (PreparedStatement ps = conn.prepareStatement(sqlVerifSource)) {
                ps.setString(1, srcProj);
                ps.setString(2, exClean);
                ps.setString(3, srcAlinea);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        LOGGER.warning("transfererAllocationInterProjets : source introuvable "
                                + srcProj + "/" + srcAlinea);
                        conn.rollback();
                        return false;
                    }
                    dispoSource = rs.getLong("montantAlloue");
                }
            }

            if (dispoSource < montant) {
                LOGGER.warning("transfererAllocationInterProjets : solde insuffisant "
                        + "dispo=" + dispoSource + " < demandé=" + montant);
                conn.rollback();
                return false;
            }

            String sqlVerifDest =
                    "SELECT 1 FROM projets "
                  + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ? FOR UPDATE";
            try (PreparedStatement ps = conn.prepareStatement(sqlVerifDest)) {
                ps.setString(1, dstProj);
                ps.setString(2, exClean);
                ps.setString(3, dstAlinea);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        LOGGER.warning("transfererAllocationInterProjets : destination introuvable "
                                + dstProj + "/" + dstAlinea);
                        conn.rollback();
                        return false;
                    }
                }
            }

            String sqlSource =
                    "UPDATE projets SET montantAlloue = montantAlloue - ? "
                  + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";
            try (PreparedStatement ps = conn.prepareStatement(sqlSource)) {
                ps.setLong(1, montant);
                ps.setString(2, srcProj);
                ps.setString(3, exClean);
                ps.setString(4, srcAlinea);
                if (ps.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
            }

            String sqlDest =
                    "UPDATE projets SET montantAlloue = montantAlloue + ? "
                  + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";
            try (PreparedStatement ps = conn.prepareStatement(sqlDest)) {
                ps.setLong(1, montant);
                ps.setString(2, dstProj);
                ps.setString(3, exClean);
                ps.setString(4, dstAlinea);
                if (ps.executeUpdate() != 1) {
                    conn.rollback();
                    return false;
                }
            }

            conn.commit();
            LOGGER.info("✅ Réaménagement inter-projets : " + montant
                    + " de " + srcProj + "/" + srcAlinea
                    + " vers "   + dstProj + "/" + dstAlinea);
            return true;

        } catch (SQLException | RuntimeException e) {
            try {
                conn.rollback();
            } catch (SQLException rollbackEx) {
                e.addSuppressed(rollbackEx);
            }
            LOGGER.log(Level.SEVERE, "❌ Erreur transfererAllocationInterProjets", e);
            return false;
        } finally {
            try {
                conn.setAutoCommit(autoCommitInitial);
            } catch (SQLException ignored) {
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur connexion transfererAllocationInterProjets", e);
        return false;
    }
}

 public List<ProjetAlinea> listerAlineas(String projetId, String exercice) {
    List<ProjetAlinea> list = new ArrayList<>();
    if (projetId == null || projetId.isBlank()
            || exercice == null || exercice.isBlank()) {
        return list;
    }

    String sql = """
        SELECT id, projetId, exerciceFiscal, alinea, raisonProjet, activite,
               montantAlloue, montantEngage, montantAutorise, montantDecaisse,
               bailleurId, typeBailleur
        FROM projets
        WHERE projetId = ? AND exerciceFiscal = ?
        ORDER BY alinea
        """;

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, projetId.trim());
        ps.setString(2, exercice.trim());
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapAlinea(rs));
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur listerAlineas", e);
    }
    return list;
}

    public boolean projetExisteDansProjets(String projetId, String exercice) {
        if (projetId == null || projetId.isBlank()
                || exercice == null || exercice.isBlank()) return false;
        String sql = "SELECT 1 FROM projets "
                   + "WHERE projetId = ? AND exerciceFiscal = ? LIMIT 1";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, projetId.trim());
            ps.setString(2, exercice.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur projetExisteDansProjets", e);
            return false;
        }
    }

    public boolean majMontants(ProjetAlinea ligne) {
        if (ligne == null) return false;

        String sql = "UPDATE projets SET "
                   + "montantEngage = ?, montantAutorise = ?, montantDecaisse = ?, raisonProjet = ? "
                   + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, ligne.getMontantEngage());
            ps.setLong(2, ligne.getMontantAutorise());
            ps.setLong(3, ligne.getMontantDecaisse());
            ps.setString(4, ligne.getRaisonProjet());
            ps.setString(5, ligne.getProjetId());
            ps.setString(6, ligne.getExerciceFiscal());
            ps.setString(7, ligne.getAlinea());
            int n = ps.executeUpdate();
            return n > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur majMontants", e);
            return false;
        }
    }

    public boolean majMontantsBatch(List<ProjetAlinea> lignes) {
        if (lignes == null || lignes.isEmpty()) return false;

        String sql = "UPDATE projets SET "
                   + "montantEngage = ?, montantAutorise = ?, montantDecaisse = ?, raisonProjet = ? "
                   + "WHERE projetId = ? AND exerciceFiscal = ? AND alinea = ?";

        Connection conn = null;
        try {
            conn = dataSource.getConnection();
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                for (ProjetAlinea l : lignes) {
                    ps.setLong(1, l.getMontantEngage());
                    ps.setLong(2, l.getMontantAutorise());
                    ps.setLong(3, l.getMontantDecaisse());
                    ps.setString(4, l.getRaisonProjet());
                    ps.setString(5, l.getProjetId());
                    ps.setString(6, l.getExerciceFiscal());
                    ps.setString(7, l.getAlinea());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            conn.commit();
            return true;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur majMontantsBatch", e);
            if (conn != null) try { conn.rollback(); } catch (SQLException ignored) {}
            return false;
        } finally {
            if (conn != null) try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
        }
    }


public boolean upsertProjetDepuisInvestissement(
        Connection conn,
        String exerciceFiscal,
        String projetId,
        String activite,
        String alinea,
        long montantAlloue,
        String bailleurId,
        String typeBailleur,
        String raisonProjet,
        String importedBy) throws SQLException {

    if (conn == null
            || exerciceFiscal == null || exerciceFiscal.isBlank()
            || projetId == null || projetId.isBlank()
            || alinea == null || alinea.isBlank()) {
        return false;
    }
    String sql = """
        INSERT INTO projets
            (exerciceFiscal, projetId, activite, alinea,
             montantAlloue, montantEngage, montantAutorise, montantDecaisse,
             bailleurId, typeBailleur,raisonProjet, importedBy)
        VALUES (?, ?, ?, ?, ?, 0, 0, 0, ?, ?, ?, ?)
        ON DUPLICATE KEY UPDATE
            activite      = VALUES(activite),
            bailleurId    = VALUES(bailleurId),
            typeBailleur  = VALUES(typeBailleur),
            raisonProjet  = VALUES(raisonProjet),
            importedBy    = VALUES(importedBy),
            montantAlloue = VALUES(montantAlloue)
        """;

    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, exerciceFiscal.trim());
        ps.setString(2, projetId.trim());
        ps.setString(3, activite);
        ps.setString(4, alinea.trim());
        ps.setLong(5, montantAlloue);
        ps.setString(6, bailleurId);
        ps.setString(7, typeBailleur);
        ps.setString(8,raisonProjet);
        ps.setString(9, importedBy);
        return ps.executeUpdate() > 0;
    }
}


public int supprimerProjetsPourProjet(
        Connection conn,
        String projetId,
        String exerciceFiscal) throws SQLException {

    if (conn == null
            || projetId == null || projetId.isBlank()
            || exerciceFiscal == null || exerciceFiscal.isBlank()) {
        return 0;
    }

    String sql = "DELETE FROM projets WHERE projetId = ? AND exerciceFiscal = ?";
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, projetId.trim());
        ps.setString(2, exerciceFiscal.trim());
        return ps.executeUpdate();
    }
}
 public boolean inserer(ProjetAlinea ligne, String importedBy) {
    if (ligne == null) return false;

    String sql = "INSERT INTO projets "
               + "(exerciceFiscal, projetId, alinea, raisonProjet, activite, "
               + " montantAlloue, montantEngage, montantAutorise, montantDecaisse, "
               + " bailleurId, typeBailleur, importedBy) "
               + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setString(1, ligne.getExerciceFiscal());
        ps.setString(2, ligne.getProjetId());
        ps.setString(3, ligne.getAlinea());
        ps.setString(4, ligne.getRaisonProjet());
        ps.setString(5, ligne.getActivite());
        ps.setLong(6, ligne.getMontantAlloue());
        ps.setLong(7, ligne.getMontantEngage());
        ps.setLong(8, ligne.getMontantAutorise());
        ps.setLong(9, ligne.getMontantDecaisse());
        ps.setString(10, ligne.getBailleurId());
        ps.setString(11, ligne.getTypeBailleur());
        ps.setString(12, importedBy);
        return ps.executeUpdate() > 0;
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur inserer", e);
        return false;
    }
}

  private ProjetAlinea mapAlinea(ResultSet rs) throws SQLException {
    ProjetAlinea ligne = new ProjetAlinea();
    ligne.setId(rs.getInt("id"));
    ligne.setProjetId(rs.getString("projetId"));
    ligne.setExerciceFiscal(rs.getString("exerciceFiscal"));
    ligne.setAlinea(rs.getString("alinea"));
    ligne.setRaisonProjet(rs.getString("raisonProjet"));
    ligne.setActivite(rs.getString("activite"));
    ligne.setMontantAlloue(rs.getLong("montantAlloue"));
    ligne.setMontantEngage(rs.getLong("montantEngage"));
    ligne.setMontantAutorise(rs.getLong("montantAutorise"));
    ligne.setMontantDecaisse(rs.getLong("montantDecaisse"));
    ligne.setBailleurId(rs.getString("bailleurId"));
    ligne.setTypeBailleur(rs.getString("typeBailleur"));
    return ligne;
}

    private static Integer tryParseInt(String s) {
        if (s == null) return null;
        try { return Integer.valueOf(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }
}