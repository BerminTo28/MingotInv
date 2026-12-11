import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class MinistereToCode {

    private static final List<Ministere> VALEURS_INITIALES = List.of(
            new Ministere("1111","MPCE","MPCE - Ministère De La Planification Et De La Coopération Externe"),
            new Ministere("1112", "MEF", "MEF - Ministère De L'Économie Et Des Finances"),
            new Ministere("1113", "MARNDR", "MARNDR - Ministère De L'Agriculture"),
            new Ministere("1114", "MTPTC", "MTPTC - Ministère Des Travaux Publiques"),
            new Ministere("1115", "MCI", "MCI - Ministère Du Commerce Et De L'Industrie"),
            new Ministere("1116", "MDE", "MDE - Ministère De L'Environnement"),
            new Ministere("1117", "MT", "MT - Ministère Du Tourisme"),
            new Ministere("1211", "MJSP", "MJSP - Ministère De La Justice"),
            new Ministere("1212", "MHAVE", "MHAVE - Ministère Des Haïtiens Vivant À L'Étranger"),
            new Ministere("1213", "MAE", "MAE - Ministère Des Affaires Étrangères"),
            new Ministere("1215", "LP", "LP - La Primature"),
            new Ministere("1216", "MICT", "MICT - Ministère De L'Intérieur"),
            new Ministere("1217", "MD", "MD - Ministère De La Défense"),
            new Ministere("1311", "MENFP", "MENFP - Ministère De L'Éducation Nationale"),
            new Ministere("1312", "MAST", "MAST - Ministère Des Affaires Sociales"),
            new Ministere("1313", "MSPP", "MSPP - Ministère De La Santé Publique"),
            new Ministere("1314", "MCFDF", "MCFDF - Ministère À La Condition Féminine"),
            new Ministere("1315", "MJSAC", "MJSAC - Ministère Des Sports"),
            new Ministere("1411", "MC", "MC - Ministère Des Cultes"),
            new Ministere("1412", "MCUL", "MCUL - Ministère De La Culture"),
            new Ministere("1413", "MCCOM", "MCCOM - Ministère À La Communication"),
            new Ministere("2211", "LS", "LS - Le Sénat"),
            new Ministere("2212", "LD", "LD - La Chambre Des Députés"),
            new Ministere("3211", "CSPJ", "CSPJ - Conseil Supérieur Du Pouvoir Judiciaire"),
            new Ministere("4111", "CSC/CA", "CSC/CA - Cour Supérieure Des Comptes"),
            new Ministere("4211", "CE",  "CE - Conseil Électoral"),
            new Ministere("4311", "RUEH", "RUEH - Rectorat De L'Université D'État"),
            new Ministere("4411", "ACH", "ACH - Académie Créole Haïtien")
    );

   public void creerTableEtInitialiser(Connection conn) throws SQLException {
    String sql = """
            CREATE TABLE IF NOT EXISTS ministeres (
                code CHAR(4) NOT NULL PRIMARY KEY,
                sigle VARCHAR(50) NULL,
                nom VARCHAR(255) NOT NULL
            ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
            """;
    try (Statement stmt = conn.createStatement()) {
        stmt.execute(sql);
    }

    try (Statement stmt = conn.createStatement();
         ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM ministeres")) {
        if (rs.next() && rs.getLong(1) == 0) {
            insererValeursInitiales(conn);
        }
    }
}

private void insererValeursInitiales(Connection conn) throws SQLException {
    String sql = "INSERT INTO ministeres (code, sigle, nom) VALUES (?, ?, ?)";
    try (PreparedStatement ps = conn.prepareStatement(sql)) {
        for (Ministere ministere : VALEURS_INITIALES) {
            ps.setString(1, ministere.getCode());
            ps.setString(2, ministere.getSigle());
            ps.setString(3, ministere.getNom());
            ps.addBatch();
        }
        ps.executeBatch();
    }
}

public List<Ministere> listerTous(Connection conn) throws SQLException {
    List<Ministere> ministeres = new ArrayList<>();
    String sql = "SELECT code, sigle, nom FROM ministeres ORDER BY code";
    try (Statement stmt = conn.createStatement();
         ResultSet rs = stmt.executeQuery(sql)) {
        while (rs.next()) {
            ministeres.add(new Ministere(
                    rs.getString("code"),
                    rs.getString("sigle"),
                    rs.getString("nom")
            ));
        }
    }
    return ministeres;
}

    public List<Ministere> listerTous() throws SQLException {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return listerTous(conn);
        }
    }

   public void enregistrer(Ministere ministere) throws SQLException {
        valider(ministere);
        String sql = """
                INSERT INTO ministeres (code, sigle, nom) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    sigle = VALUES(sigle),
                    nom = VALUES(nom)
                """;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ministere.getCode().trim());
            ps.setString(2, normaliserSigle(ministere.getSigle()));
            ps.setString(3, ministere.getNom().trim());
            ps.executeUpdate();
        }
        Constantes.rechargerReferentiels();
    }

    public void ajouter(Ministere ministere) throws SQLException {
        valider(ministere);
        String sql = "INSERT INTO ministeres (code, sigle, nom) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ministere.getCode().trim());
            ps.setString(2, normaliserSigle(ministere.getSigle()));
            ps.setString(3, ministere.getNom().trim());
            ps.executeUpdate();
        }
        Constantes.rechargerReferentiels();
    }

    public boolean modifier(Ministere ministere) throws SQLException {
        valider(ministere);
        String sql = "UPDATE ministeres SET sigle = ?, nom = ? WHERE code = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, normaliserSigle(ministere.getSigle()));
            ps.setString(2, ministere.getNom().trim());
            ps.setString(3, ministere.getCode().trim());
            if (ps.executeUpdate() == 0) return false;
        }
        Constantes.rechargerReferentiels();
        return true;
    }

    private static String normaliserSigle(String sigle) {
        if (sigle == null || sigle.isBlank()) {
            return null;
        }
        return sigle.trim();
    }

    private static void valider(Ministere ministere) {
        if (ministere == null || ministere.getCode() == null
                || !ministere.getCode().trim().matches("\\d{4}")) {
            throw new IllegalArgumentException("Le code ministère doit contenir 4 chiffres.");
        }
        String sigle = normaliserSigle(ministere.getSigle());
        if (sigle != null && sigle.length() > 50) {
            throw new IllegalArgumentException("Le sigle du ministère ne peut dépasser 50 caractères.");
        }
        if (ministere.getNom() == null || ministere.getNom().isBlank()) {
            throw new IllegalArgumentException("Le nom du ministère est obligatoire.");
        }
        if (ministere.getNom().trim().length() > 255) {
            throw new IllegalArgumentException("Le nom du ministère ne peut dépasser 255 caractères.");
        }
    }

    public boolean supprimer(String code) throws SQLException {
        if (code == null || !code.trim().matches("\\d{4}")) {
            throw new IllegalArgumentException("Le code ministère doit contenir 4 chiffres.");
        }
        int lignes;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM ministeres WHERE code = ?")) {
            ps.setString(1, code.trim());
            lignes = ps.executeUpdate();
        }
        if (lignes > 0) Constantes.rechargerReferentiels();
        return lignes > 0;
    }

  
}
