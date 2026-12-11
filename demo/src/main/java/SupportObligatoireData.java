
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SupportObligatoireData {

    private static final Logger LOGGER =
            Logger.getLogger(SupportObligatoireData.class.getName());

    private static final String TABLE_NAME = "supports_obligatoires";


    public boolean insert(
            String referenceContrat,
            String nomSupport,
            boolean verifie) {

        if (!parametresValides(referenceContrat, nomSupport)) {
            return false;
        }

        String sql = "INSERT INTO " + TABLE_NAME
                + " (reference_contrat, nom_support, verifie)"
                + " VALUES (?, ?, ?)";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat.trim());
            ps.setString(2, nomSupport.trim());
            ps.setBoolean(3, verifie);

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur insertion support : contrat="
                    + referenceContrat + ", support=" + nomSupport, e);
            return false;
        }
    }

    // ============================================================
    // MODIFICATION
    // ============================================================

    public boolean update(
            String referenceContrat,
            String nomSupport,
            boolean verifie) {

        if (!parametresValides(referenceContrat, nomSupport)) {
            return false;
        }

        String sql = "UPDATE " + TABLE_NAME
                + " SET verifie = ?"
                + " WHERE reference_contrat = ?"
                + " AND nom_support = ?";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setBoolean(1, verifie);
            ps.setString(2, referenceContrat.trim());
            ps.setString(3, nomSupport.trim());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur modification support : contrat="
                    + referenceContrat + ", support=" + nomSupport, e);
            return false;
        }
    }

    // ============================================================
    // INSERTION OU MISE À JOUR
    // ============================================================

    public boolean upsert(
            String referenceContrat,
            String nomSupport,
            boolean verifie) {

        if (!parametresValides(referenceContrat, nomSupport)) {
            return false;
        }

        String sql = "INSERT INTO " + TABLE_NAME
                + " (reference_contrat, nom_support, verifie)"
                + " VALUES (?, ?, ?)"
                + " ON DUPLICATE KEY UPDATE verifie = ?";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat.trim());
            ps.setString(2, nomSupport.trim());
            ps.setBoolean(3, verifie);
            ps.setBoolean(4, verifie);

            // Une requête exécutée sans exception est considérée réussie.
            // MySQL peut retourner 0 si la valeur existante est identique.
            ps.executeUpdate();

            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur UPSERT support : contrat="
                    + referenceContrat + ", support=" + nomSupport, e);
            return false;
        }
    }

    // ============================================================
    // SUPPRESSION D'UN SUPPORT
    // ============================================================

    public boolean delete(
            String referenceContrat,
            String nomSupport) {

        if (!parametresValides(referenceContrat, nomSupport)) {
            return false;
        }

        String sql = "DELETE FROM " + TABLE_NAME
                + " WHERE reference_contrat = ?"
                + " AND nom_support = ?";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat.trim());
            ps.setString(2, nomSupport.trim());

            return ps.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur suppression support : contrat="
                    + referenceContrat + ", support=" + nomSupport, e);
            return false;
        }
    }

    // ============================================================
    // SUPPRESSION DE TOUS LES SUPPORTS D'UN CONTRAT
    // ============================================================

    public boolean deleteAllForContrat(String referenceContrat) {

        if (referenceContrat == null
                || referenceContrat.trim().isEmpty()) {
            return false;
        }

        String sql = "DELETE FROM " + TABLE_NAME
                + " WHERE reference_contrat = ?";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat.trim());

            // Zéro ligne supprimée n'est pas une erreur.
            ps.executeUpdate();

            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur suppression des supports du contrat : "
                    + referenceContrat, e);
            return false;
        }
    }


    public List<SupportObligatoire> findByContrat(
            String referenceContrat) {

        List<SupportObligatoire> list = new ArrayList<>();

        if (referenceContrat == null
                || referenceContrat.trim().isEmpty()) {
            return list;
        }

        String sql = "SELECT nom_support, verifie"
                + " FROM " + TABLE_NAME
                + " WHERE reference_contrat = ?"
                + " ORDER BY nom_support";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat.trim());

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    SupportObligatoire support =
                            new SupportObligatoire();

                    support.setNomSupport(
                            rs.getString("nom_support"));

                    support.setVerifie(
                            rs.getBoolean("verifie"));

                    list.add(support);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur recherche des supports du contrat : "
                    + referenceContrat, e);
        }

        return list;
    }


    public List<String> findAllSupportNamesForContrat(
            String referenceContrat) {

        List<String> names = new ArrayList<>();

        if (referenceContrat == null
                || referenceContrat.trim().isEmpty()) {
            return names;
        }

        String sql = "SELECT nom_support"
                + " FROM " + TABLE_NAME
                + " WHERE reference_contrat = ?"
                + " ORDER BY nom_support";

        try (Connection conn =
                     DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, referenceContrat.trim());

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    names.add(rs.getString("nom_support"));
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lecture des noms de supports du contrat : "
                    + referenceContrat, e);
        }

        return names;
    }


    private boolean parametresValides(
            String referenceContrat,
            String nomSupport) {

        return referenceContrat != null
                && !referenceContrat.trim().isEmpty()
                && nomSupport != null
                && !nomSupport.trim().isEmpty();
    }


    public static class SupportObligatoire {

        private String nomSupport;
        private boolean verifie;

        public String getNomSupport() {
            return nomSupport;
        }

        public void setNomSupport(String nomSupport) {
            this.nomSupport = nomSupport;
        }

        public boolean isVerifie() {
            return verifie;
        }

        public void setVerifie(boolean verifie) {
            this.verifie = verifie;
        }
    }
}
