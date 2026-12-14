import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class DepartementData {

    private static final List<Departement> VALEURS_INITIALES = List.of(
            new Departement("01", "Ouest", "Haïti"),
            new Departement("02", "Sud-Est", "Haïti"),
            new Departement("03", "Nord", "Haïti"),
            new Departement("04", "Nord-Est", "Haïti"),
            new Departement("05", "Artibonite", "Haïti"),
            new Departement("06", "Centre", "Haïti"),
            new Departement("07", "Sud", "Haïti"),
            new Departement("08", "Grande-Anse", "Haïti"),
            new Departement("09", "Nord-Ouest", "Haïti"),
            new Departement("10", "Nippes", "Haïti"),
            new Departement("00", "Territoire National", "Haïti")
    );

    public void creerTableEtInitialiser(Connection conn) throws SQLException {
        String sql = """
                CREATE TABLE IF NOT EXISTS departements (
                    code CHAR(2) NOT NULL PRIMARY KEY,
                    nom VARCHAR(100) NOT NULL,
                    region VARCHAR(100) NULL
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """;
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM departements")) {
            if (rs.next() && rs.getLong(1) == 0) {
                insererValeursInitiales(conn);
            }
        }
    }

    private void insererValeursInitiales(Connection conn) throws SQLException {
        String sql = "INSERT INTO departements (code, nom, region) VALUES (?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Departement departement : VALEURS_INITIALES) {
                ps.setString(1, departement.getCode());
                ps.setString(2, departement.getNom());
                ps.setString(3, departement.getRegion());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public List<Departement> listerTous(Connection conn) throws SQLException {
        List<Departement> departements = new ArrayList<>();
        String sql = "SELECT code, nom, region FROM departements ORDER BY code";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                departements.add(new Departement(
                        rs.getString("code"),
                        rs.getString("nom"),
                        rs.getString("region")));
            }
        }
        return departements;
    }

    public List<Departement> listerDepuisInvestissements(Connection conn) throws SQLException {
        List<Departement> departements = new ArrayList<>();
        String sql = """
                SELECT DISTINCT
                    TRIM(departement) AS code
                FROM investissements
                WHERE departement IS NOT NULL
                    AND TRIM(departement) <> ''
                ORDER BY code
                """;
        List<Departement> referentiels = listerTous(conn);

        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String code = rs.getString("code");
                String codeReferentiel = code.matches("\\d")
                        ? "0" + code
                        : code;
                Departement referentiel = referentiels.stream()
                        .filter(d -> d.getCode().equals(codeReferentiel))
                        .findFirst()
                        .orElse(null);
                departements.add(new Departement(
                        code,
                        referentiel == null ? code : referentiel.getNom(),
                        referentiel == null ? null : referentiel.getRegion()));
            }
        }
        return departements;
    }

    public List<Departement> listerTous() throws SQLException {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return listerTous(conn);
        }
    }

    public void enregistrer(Departement departement) throws SQLException {
        valider(departement);
        String sql = """
                INSERT INTO departements (code, nom, region) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE nom = VALUES(nom), region = VALUES(region)
                """;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, departement.getCode().trim());
            ps.setString(2, departement.getNom().trim());
            ps.setString(3, departement.getRegion());
            ps.executeUpdate();
        }
        Constantes.rechargerReferentiels();
    }

    public void ajouter(Departement departement) throws SQLException {
        valider(departement);
        if ("00".equals(departement.getCode().trim())) {
            throw new IllegalArgumentException("Le code 00 est réservé au Territoire National.");
        }
        String sql = "INSERT INTO departements (code, nom, region) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, departement.getCode().trim());
            ps.setString(2, departement.getNom().trim());
            ps.setString(3, departement.getRegion());
            ps.executeUpdate();
        }
        Constantes.rechargerReferentiels();
    }

    public boolean modifier(Departement departement) throws SQLException {
        valider(departement);
        if ("00".equals(departement.getCode().trim())) {
            throw new IllegalArgumentException("Le Territoire National ne peut pas être modifié.");
        }
        String sql = "UPDATE departements SET nom = ?, region = ? WHERE code = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, departement.getNom().trim());
            ps.setString(2, departement.getRegion());
            ps.setString(3, departement.getCode().trim());
            if (ps.executeUpdate() == 0) return false;
        }
        Constantes.rechargerReferentiels();
        return true;
    }

    public boolean supprimer(String code) throws SQLException {
        if (code == null || !code.trim().matches("\\d{2}")) {
            throw new IllegalArgumentException("Le code département doit contenir 2 chiffres.");
        }
        if ("00".equals(code.trim())) {
            throw new IllegalArgumentException("Le Territoire National est un code réservé.");
        }
        int lignes;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM departements WHERE code = ?")) {
            ps.setString(1, code.trim());
            lignes = ps.executeUpdate();
        }
        if (lignes > 0) Constantes.rechargerReferentiels();
        return lignes > 0;
    }

    private static void valider(Departement departement) {
        if (departement == null || departement.getCode() == null
                || !departement.getCode().trim().matches("\\d{2}")) {
            throw new IllegalArgumentException("Le code département doit contenir 2 chiffres.");
        }
        if (departement.getNom() == null || departement.getNom().isBlank()) {
            throw new IllegalArgumentException("Le nom du département est obligatoire.");
        }
        if (departement.getNom().trim().length() > 100) {
            throw new IllegalArgumentException("Le nom du département ne peut dépasser 100 caractères.");
        }
        if (departement.getRegion() != null && departement.getRegion().length() > 100) {
            throw new IllegalArgumentException("La région ne peut dépasser 100 caractères.");
        }
    }
}
