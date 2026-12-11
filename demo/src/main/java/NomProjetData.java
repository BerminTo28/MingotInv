import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class NomProjetData {

    private static final Logger LOGGER =
            Logger.getLogger(NomProjetData.class.getName());

    private Connection getConnection() throws SQLException {
        return DatabaseConnection.getInstance()
                .getDataSource()
                .getConnection();
    }

    private String resoudreMinistere(NomProjet projet) {
        String ministere = projet.getMinistere();
        if (ministere != null && !ministere.isBlank()) {
            String codeDepuisChamp = Constantes.resolveMinistereCode(ministere.trim());
            return codeDepuisChamp != null ? codeDepuisChamp : ministere.trim();
        }
        String codeDepuisId = Constantes.resolveMinistereCode(projet.getProjetId());
        if (codeDepuisId != null) {
            return codeDepuisId;
        }
        String id = projet.getProjetId();
        if (id != null && id.trim().length() >= 4) {
            return id.trim().substring(0, 4);
        }
        return "";
    }

    public boolean save(NomProjet projet) throws SQLException {

        Objects.requireNonNull(projet, "Le projet ne peut pas être null.");

        String ministereCode = resoudreMinistere(projet);
        projet.setMinistere(ministereCode);

        String sql = """
            INSERT INTO nom_projet (
                projet_id,
                nom_projet,
                cree_par,
                annee_fiscale,
                type_budget,
                ministere,
                objectif_general,
                objectif_specifique
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, projet.getProjetId());
            stmt.setString(2, projet.getNomProjet());
            stmt.setString(3, projet.getCreePar());
            stmt.setString(4, projet.getAnneeFiscale());
            stmt.setString(5, projet.getTypeBudget());
            stmt.setString(6, ministereCode);
            stmt.setString(7, projet.getObjectifGeneral());
            stmt.setString(8, projet.getObjectifSpecifique());

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors de l'enregistrement du projet : "
                            + projet.getProjetId(), e);
            throw e;
        }
    }

    public NomProjet findById(String projetId) throws SQLException {

        String sql = """
            SELECT
                projet_id,
                nom_projet,
                cree_par,
                annee_fiscale,
                type_budget,
                ministere,
                objectif_general,
                objectif_specifique
            FROM nom_projet
            WHERE projet_id = ?
            LIMIT 1
            """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, projetId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors de la recherche du projet : " + projetId, e);
            throw e;
        }

        return null;
    }

    public List<NomProjet> findAll() {
        List<NomProjet> projets = new ArrayList<>();

        String sql = """
            SELECT p.projet_id, p.nom_projet, p.cree_par, p.annee_fiscale, p.type_budget, p.ministere,
                   p.objectif_general, p.objectif_specifique,
                   COALESCE(SUM(DISTINCT a.montant), 0) AS cout_total,
                   COALESCE(SUM(DISTINCT i.ttAllocations), 0) AS allocation_totale
            FROM nom_projet p
            LEFT JOIN activites_projet a ON p.projet_id COLLATE utf8mb4_unicode_ci = a.projet_id COLLATE utf8mb4_unicode_ci
            LEFT JOIN investissements i ON p.projet_id COLLATE utf8mb4_unicode_ci = i.projetId COLLATE utf8mb4_unicode_ci
            GROUP BY p.projet_id, p.nom_projet, p.cree_par, p.annee_fiscale, p.type_budget, p.ministere,
                     p.objectif_general, p.objectif_specifique
        """;

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                NomProjet projet = mapResultSet(rs);
                projet.setCoutTotal(rs.getDouble("cout_total"));
                projet.setAllocationTotale(rs.getDouble("allocation_totale"));
                projets.add(projet);
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur SQL dans NomProjetData.findAll()", e);
        }

        return projets;
    }

    public boolean update(NomProjet projet) throws SQLException {

        Objects.requireNonNull(projet, "Le projet ne peut pas être null.");

        String ministereCode = resoudreMinistere(projet);
        projet.setMinistere(ministereCode);

        String sql = """
            UPDATE nom_projet SET
                nom_projet = ?,
                cree_par = ?,
                annee_fiscale = ?,
                type_budget = ?,
                ministere = ?,
                objectif_general = ?,
                objectif_specifique = ?
            WHERE projet_id = ?
            """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, projet.getNomProjet());
            stmt.setString(2, projet.getCreePar());
            stmt.setString(3, projet.getAnneeFiscale());
            stmt.setString(4, projet.getTypeBudget());
            stmt.setString(5, ministereCode);
            stmt.setString(6, projet.getObjectifGeneral());
            stmt.setString(7, projet.getObjectifSpecifique());
            stmt.setString(8, projet.getProjetId());

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors de la modification du projet : "
                            + projet.getProjetId(), e);
            throw e;
        }
    }

    public boolean delete(String projetId) throws SQLException {

        String sql = """
            DELETE FROM nom_projet
            WHERE projet_id = ?
            """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, projetId);

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors de la suppression du projet : " + projetId, e);
            throw e;
        }
    }

    private NomProjet mapResultSet(ResultSet rs) throws SQLException {

        NomProjet projet = new NomProjet();

        projet.setProjetId(rs.getString("projet_id"));
        projet.setNomProjet(rs.getString("nom_projet"));
        projet.setCreePar(rs.getString("cree_par"));
        projet.setAnneeFiscale(rs.getString("annee_fiscale"));
        projet.setTypeBudget(rs.getString("type_budget"));
        projet.setMinistere(rs.getString("ministere"));
        projet.setObjectifGeneral(rs.getString("objectif_general"));
        projet.setObjectifSpecifique(rs.getString("objectif_specifique"));
        return projet;
    }

    public List<String> listerProjetIds() {

        List<String> ids = new ArrayList<>();

        String sql = """
            SELECT projet_id
            FROM nom_projet
            WHERE projet_id IS NOT NULL AND TRIM(projet_id) <> ''
            ORDER BY projet_id ASC
            """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                String id = rs.getString("projet_id");
                if (id != null && !id.isBlank()) {
                    ids.add(id.trim());
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors du listing des identifiants de projets", e);
        }

        return ids;
    }

    public boolean exists(String projetId) throws SQLException {

        String sql = """
            SELECT 1
            FROM nom_projet
            WHERE projet_id = ?
            LIMIT 1
            """;

        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, projetId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lors de la vérification du projet : " + projetId, e);
            throw e;
        }
    }
}