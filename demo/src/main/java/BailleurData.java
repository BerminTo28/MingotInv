import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BailleurData {

    private static final Logger LOGGER = Logger.getLogger(BailleurData.class.getName());

    // Instance unique du gestionnaire (Singleton)
    private static final BailleurData INSTANCE = new BailleurData();

    private BailleurData() {
        LOGGER.info("[BAILLEURS] Gestionnaire initialisé.");
    }

    public static BailleurData getInstance() {
        return INSTANCE;
    }
/**
 * Enregistre ou met à jour plusieurs bailleurs avec leurs montants pour un projet et un exercice fiscal.
 */
public boolean enregistrerBailleursPourExercice(String projetId, String exerciceFiscal, List<BailleurMontant> bailleursMontants) {
    if (projetId == null || projetId.isBlank() || exerciceFiscal == null || exerciceFiscal.isBlank()) {
        return false;
    }

    String sql = """
        INSERT INTO exercice_bailleurs (projet_id, exercice_fiscal, bailleur_sigle, montant)
        VALUES (?, ?, ?, ?)
        ON DUPLICATE KEY UPDATE montant = VALUES(montant)
        """;

    try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
        conn.setAutoCommit(false); // Gestion de transaction

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (BailleurMontant bm : bailleursMontants) {
                if (bm.getSigleBailleur() == null || bm.getSigleBailleur().isBlank()) continue;

                ps.setString(1, projetId.trim());
                ps.setString(2, exerciceFiscal.trim());
                ps.setString(3, bm.getSigleBailleur().trim());
                ps.setLong(4, bm.getMontant());
                ps.addBatch();
            }

            ps.executeBatch();
            conn.commit();
            LOGGER.info("Bailleurs et montants enregistrés avec succès pour le projet " + projetId + " (" + exerciceFiscal + ").");
            return true;

        } catch (SQLException e) {
            conn.rollback();
            LOGGER.log(Level.SEVERE, "Erreur lors de l'enregistrement groupé des bailleurs, rollback effectué.", e);
            return false;
        } finally {
            conn.setAutoCommit(true);
        }

    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "Erreur de connexion lors de l'enregistrement des bailleurs par exercice", e);
        return false;
    }
}

public List<BailleurMontant> listerBailleursParProjetEtExercice(String projetId, String exerciceFiscal) {
    List<BailleurMontant> liste = new ArrayList<>();
    String sql = "SELECT bailleur_sigle, montant FROM exercice_bailleurs WHERE projet_id = ? AND exercice_fiscal = ?";

    try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {

        ps.setString(1, projetId);
        ps.setString(2, exerciceFiscal);

        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                liste.add(new BailleurMontant(
                    rs.getString("bailleur_sigle"),
                    rs.getLong("montant")
                ));
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "Erreur lors de la récupération des bailleurs par exercice", e);
    }

    return liste;
}


    public void creerTableSiNexistePas() {
        String sql = """
            CREATE TABLE IF NOT EXISTS bailleurs (
                sigle VARCHAR(20) NOT NULL PRIMARY KEY,
                nom VARCHAR(200) NOT NULL,
                is_local BOOLEAN NOT NULL DEFAULT FALSE,
                pays_origine VARCHAR(100) NOT NULL,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                KEY idx_bailleurs_nom (nom(100)),
                KEY idx_bailleurs_local (is_local)
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
            """;

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
            LOGGER.info("Table 'bailleurs' vérifiée/créée.");
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la création de la table bailleurs", e);
        }
    }

    public boolean ajouter(Bailleurs bailleur) {
        if (!estValide(bailleur)) {
            LOGGER.warning("Ajout impossible : informations invalides.");
            return false;
        }

        String sql = """
            INSERT INTO bailleurs (sigle, nom, is_local, pays_origine)
            VALUES (?, ?, ?, ?)
            """;

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, bailleur.getSigleBailleur().trim());
            ps.setString(2, bailleur.getNomBailleur());
            ps.setBoolean(3, bailleur.isLocal());
            ps.setString(4, bailleur.getPaysOrigine());

            ps.executeUpdate();
            LOGGER.info("Bailleur ajouté : " + bailleur.getNomBailleur());
            return true;

        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Ajout refusé ou erreur SQL (sigle probablement déjà existant) : " + e.getMessage());
            return false;
        }
    }

    public List<Bailleurs> rechercherParNomOuSigle(String recherche) {
        if (recherche == null || recherche.isBlank()) {
            return new ArrayList<>();
        }

        List<Bailleurs> liste = new ArrayList<>();
        String terme = "%" + recherche.trim().toLowerCase() + "%";
        String sql = """
            SELECT sigle, nom, is_local, pays_origine
            FROM bailleurs
            WHERE LOWER(nom) LIKE ? OR LOWER(sigle) LIKE ?
            """;

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, terme);
            ps.setString(2, terme);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(mapperBailleur(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la recherche par nom ou sigle", e);
        }

        return liste;
    }

    public boolean modifier(String ancienSigle, Bailleurs nouveauBailleur) {
        if (ancienSigle == null || ancienSigle.isBlank() || !estValide(nouveauBailleur)) {
            return false;
        }

        String sql = """
            UPDATE bailleurs
            SET sigle = ?, nom = ?, is_local = ?, pays_origine = ?
            WHERE sigle = ?
            """;

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, nouveauBailleur.getSigleBailleur().trim());
            ps.setString(2, nouveauBailleur.getNomBailleur());
            ps.setBoolean(3, nouveauBailleur.isLocal());
            ps.setString(4, nouveauBailleur.getPaysOrigine());
            ps.setString(5, ancienSigle.trim());

            int lignesModifiees = ps.executeUpdate();
            if (lignesModifiees > 0) {
                LOGGER.info("Bailleur modifié : " + nouveauBailleur.getNomBailleur());
                return true;
            } else {
                LOGGER.warning("Modification impossible : bailleur introuvable.");
                return false;
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la modification du bailleur", e);
            return false;
        }
    }

    public boolean supprimer(String sigle) {
        if (sigle == null || sigle.isBlank()) {
            return false;
        }

        String sql = "DELETE FROM bailleurs WHERE sigle = ?";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, sigle.trim());
            int lignesSupprimees = ps.executeUpdate();

            if (lignesSupprimees > 0) {
                LOGGER.info("Bailleur supprimé : " + sigle);
                return true;
            } else {
                LOGGER.warning("Suppression impossible : bailleur introuvable.");
                return false;
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la suppression du bailleur", e);
            return false;
        }
    }

    public Optional<Bailleurs> rechercherParSigle(String sigle) {
        if (sigle == null || sigle.isBlank()) {
            return Optional.empty();
        }

        String sql = "SELECT sigle, nom, is_local, pays_origine FROM bailleurs WHERE sigle = ?";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, sigle.trim());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapperBailleur(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la recherche par sigle", e);
        }

        return Optional.empty();
    }

    public List<Bailleurs> rechercherParNom(String nom) {
        if (nom == null || nom.isBlank()) {
            return new ArrayList<>();
        }

        List<Bailleurs> liste = new ArrayList<>();
        String sql = "SELECT sigle, nom, is_local, pays_origine FROM bailleurs WHERE LOWER(nom) LIKE ?";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, "%" + nom.trim().toLowerCase() + "%");

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(mapperBailleur(rs));
                }
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la recherche par nom", e);
        }

        return liste;
    }

    public List<Bailleurs> listerTous() {
        List<Bailleurs> liste = new ArrayList<>();
        String sql = "SELECT sigle, nom, is_local, pays_origine FROM bailleurs ORDER BY nom ASC";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                liste.add(mapperBailleur(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du listing de tous les bailleurs", e);
        }

        return liste;
    }

    public List<Bailleurs> listerLocaux() {
        List<Bailleurs> liste = new ArrayList<>();
        String sql = "SELECT sigle, nom, is_local, pays_origine FROM bailleurs WHERE is_local = TRUE";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                liste.add(mapperBailleur(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du listing des bailleurs locaux", e);
        }

        return liste;
    }

    public List<Bailleurs> listerExternes() {
        List<Bailleurs> liste = new ArrayList<>();
        String sql = "SELECT sigle, nom, is_local, pays_origine FROM bailleurs WHERE is_local = FALSE";

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                liste.add(mapperBailleur(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du listing des bailleurs externes", e);
        }

        return liste;
    }

    public int compter() {
        String sql = "SELECT COUNT(*) FROM bailleurs";
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du comptage des bailleurs", e);
        }
        return 0;
    }

    public int compterLocaux() {
        String sql = "SELECT COUNT(*) FROM bailleurs WHERE is_local = TRUE";
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du comptage des bailleurs locaux", e);
        }
        return 0;
    }

    public int compterExternes() {
        String sql = "SELECT COUNT(*) FROM bailleurs WHERE is_local = FALSE";
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du comptage des bailleurs externes", e);
        }
        return 0;
    }

    public void vider() {
        String sql = "DELETE FROM bailleurs";
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
            LOGGER.info("Table des bailleurs vidée.");
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors du vidage de la table bailleurs", e);
        }
    }

    private boolean estValide(Bailleurs bailleur) {
        return bailleur != null
                && bailleur.getNomBailleur() != null
                && !bailleur.getNomBailleur().isBlank()
                && bailleur.getSigleBailleur() != null
                && !bailleur.getSigleBailleur().isBlank()
                && bailleur.getPaysOrigine() != null
                && !bailleur.getPaysOrigine().isBlank();
    }

    private Bailleurs mapperBailleur(ResultSet rs) throws SQLException {
        Bailleurs b = new Bailleurs();
        b.setSigleBailleur(rs.getString("sigle"));
        b.setNomBailleur(rs.getString("nom"));
        b.setLocal(rs.getBoolean("is_local"));
        b.setPaysOrigine(rs.getString("pays_origine"));
        return b;
    }
}