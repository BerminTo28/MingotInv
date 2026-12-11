import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class UserData {

    private static final String TABLE_NAME = "utilisateurs";


    public boolean insert(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            System.err.println("[UserData] Tentative d'insertion d'un utilisateur invalide");
            return false;
        }

        String sql = "INSERT INTO " + TABLE_NAME + " (nom, prenom, email, poste, secteur, role, mot_de_passe) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, user.getNom());
            ps.setString(2, user.getPrenom());
            ps.setString(3, user.getEmail());
            ps.setString(4, user.getPoste());
            ps.setString(5, user.getSecteur());
            ps.setString(6, user.getRole());
            ps.setString(7, user.getMotDePasse());

            int rows = ps.executeUpdate();
            System.out.println("[UserData] Insertion utilisateur " + user.getEmail() + " : " + rows + " ligne(s) affectée(s)");
            return rows > 0;

        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors de l'insertion de " + user.getEmail());
            return false;
        }
    }

    public boolean isEmpty() {

    String sql = "SELECT 1 FROM " + TABLE_NAME + " LIMIT 1";

    try (Connection conn = DatabaseConnection.getInstance().getConnection();
         PreparedStatement ps = conn.prepareStatement(sql);
         ResultSet rs = ps.executeQuery()) {

        return !rs.next();

    } catch (SQLException e) {
        System.err.println(
                "[UserData] Impossible de vérifier si la table utilisateurs est vide : "
                        + e.getMessage());
        return false;
    }
}

    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            System.err.println("[UserData] findByEmail appelé avec email invalide");
            return null;
        }

        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe FROM " + TABLE_NAME + " WHERE email = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    User user = map(rs);
                    System.out.println("[UserData] Utilisateur trouvé : " + email);
                    return user;
                } else {
                    System.out.println("[UserData] Aucun utilisateur trouvé pour l'email : " + email);
                }
            }
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors de la recherche de " + email);
        }
        return null;
    }
    public User findById(int id) {
        if (id <= 0) return null;

        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe "
                   + "FROM " + TABLE_NAME + " WHERE id = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur findById(" + id + ")");
        }
        return null;
    }
public List<User> findAllPourSelection() {
    List<User> users = new ArrayList<>();
    String sql = "SELECT id, nom, prenom, email, poste, secteur, role "
               + "FROM " + TABLE_NAME + " ORDER BY nom, prenom";
    try (Connection conn = DatabaseConnection.getInstance().getConnection();
         Statement stmt = conn.createStatement();
         ResultSet rs = stmt.executeQuery(sql)) {
        while (rs.next()) {
            User u = new User();
            u.setId(rs.getInt("id"));
            u.setNom(rs.getString("nom"));
            u.setPrenom(rs.getString("prenom"));
            u.setEmail(rs.getString("email"));
            u.setPoste(rs.getString("poste"));
            u.setSecteur(rs.getString("secteur"));
            u.setRole(rs.getString("role"));
            users.add(u);
        }
    } catch (SQLException e) {
        System.err.println("[UserData] Erreur findAllPourSelection : " + e.getMessage());
    }
    return users;
}

    public List<User> findByEmails(List<String> emails) {
        List<User> users = new ArrayList<>();
        if (emails == null || emails.isEmpty()) return users;

        String placeholders = String.join(",",
                java.util.Collections.nCopies(emails.size(), "?"));
        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe "
                   + "FROM " + TABLE_NAME + " WHERE email IN (" + placeholders + ")";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int idx = 1;
            for (String email : emails) {
                ps.setString(idx++, email);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) users.add(map(rs));
            }
            System.out.println("[UserData] " + users.size() + " utilisateur(s) trouvé(s) sur "
                    + emails.size() + " demandé(s)");
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur findByEmails");
        }
        return users;
    }

    public List<User> search(String terme, int limite) {
        List<User> users = new ArrayList<>();
        if (terme == null || terme.isBlank()) return users;

        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe "
                   + "FROM " + TABLE_NAME + " "
                   + "WHERE LOWER(nom)    LIKE ? "
                   + "   OR LOWER(prenom) LIKE ? "
                   + "   OR LOWER(email)  LIKE ? "
                   + "ORDER BY nom, prenom "
                   + "LIMIT ?";

        String like = "%" + terme.trim().toLowerCase() + "%";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, like);
            ps.setString(2, like);
            ps.setString(3, like);
            ps.setInt(4, limite > 0 ? limite : 20);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) users.add(map(rs));
            }
            System.out.println("[UserData] search('" + terme + "') → "
                    + users.size() + " résultat(s)");
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur search('" + terme + "')");
        }
        return users;
    }

    public List<User> findByRole(String role) {
        List<User> users = new ArrayList<>();
        if (role == null || role.isBlank()) return users;

        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe "
                   + "FROM " + TABLE_NAME + " WHERE role = ? ORDER BY nom, prenom";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) users.add(map(rs));
            }
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur findByRole(" + role + ")");
        }
        return users;
    }

    public boolean update(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            System.err.println("[UserData] Tentative de mise à jour d'un utilisateur invalide");
            return false;
        }

        String sql = "UPDATE " + TABLE_NAME +
                     " SET nom=?, prenom=?, poste=?, secteur=?, role=?, mot_de_passe=? " +
                     "WHERE email=?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, user.getNom());
            ps.setString(2, user.getPrenom());
            ps.setString(3, user.getPoste());
            ps.setString(4, user.getSecteur());
            ps.setString(5, user.getRole());
            ps.setString(6, user.getMotDePasse());
            ps.setString(7, user.getEmail());

            int rows = ps.executeUpdate();
            System.out.println("[UserData] Mise à jour de " + user.getEmail() + " : " + rows + " ligne(s) affectée(s)");
            return rows > 0;

        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors de la mise à jour de " + user.getEmail());
            return false;
        }
    }


    public boolean delete(String email) {
        if (email == null || email.isBlank()) {
            System.err.println("[UserData] Tentative de suppression avec email invalide");
            return false;
        }

        String sql = "DELETE FROM " + TABLE_NAME + " WHERE email = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, email);
            int rows = ps.executeUpdate();
            System.out.println("[UserData] Suppression de " + email + " : " + rows + " ligne(s) affectée(s)");
            return rows > 0;

        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors de la suppression de " + email);
            return false;
        }
    }


    public int count() {
        String sql = "SELECT COUNT(*) FROM " + TABLE_NAME;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            if (rs.next()) {
                int total = rs.getInt(1);
                System.out.println("[UserData] Nombre total d'utilisateurs : " + total);
                return total;
            }
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors du comptage des utilisateurs");
        }
        return 0;
    }

public boolean updatePasswordOnly(int id, String hashedPassword) {
    if (id <= 0 || hashedPassword == null || hashedPassword.isBlank()) {
        return false;
    }

    String sql = "UPDATE " + TABLE_NAME + " SET mot_de_passe = ? WHERE id = ?";
    try (Connection conn = DatabaseConnection.getInstance().getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {

        ps.setString(1, hashedPassword);
        ps.setInt(2, id);

        int rows = ps.executeUpdate();
        System.out.println("[UserData] updatePasswordOnly id=" + id
                + " : " + rows + " ligne(s) affectée(s)");
        return rows > 0;

    } catch (SQLException e) {
        System.err.println("[UserData] Erreur updatePasswordOnly id=" + id
                + " : " + e.getMessage());
        return false;
    }
}
    public List<User> findAll() {
        List<User> users = new ArrayList<>();
        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe FROM " + TABLE_NAME;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) users.add(map(rs));
            System.out.println("[UserData] " + users.size() + " utilisateur(s) chargé(s)");
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors de la récupération de tous les utilisateurs");
        }
        return users;
    }


    public List<User> findAllOrdered() {
        List<User> users = new ArrayList<>();
        String sql = "SELECT id, nom, prenom, email, poste, secteur, role, mot_de_passe "
                   + "FROM " + TABLE_NAME + " ORDER BY nom, prenom";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) users.add(map(rs));
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur findAllOrdered");
        }
        return users;
    }


    public boolean exists(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        String sql = "SELECT 1 FROM " + TABLE_NAME + " WHERE email = ? LIMIT 1";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            System.err.println("[UserData] Erreur lors de la vérification de l'existence de " + email);
            return false;
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getInt("id"));
        user.setNom(rs.getString("nom"));
        user.setPrenom(rs.getString("prenom"));
        user.setEmail(rs.getString("email"));
        user.setPoste(rs.getString("poste"));
        user.setSecteur(rs.getString("secteur"));
        user.setRole(rs.getString("role"));
        user.setMotDePasse(rs.getString("mot_de_passe"));
        return user;
    }
}