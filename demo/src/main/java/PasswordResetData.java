import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PasswordResetData {

    private static final Logger LOGGER = Logger.getLogger(PasswordResetData.class.getName());

    public boolean insert(String email, String tokenHash, LocalDateTime expiresAt) {
        String sql = "INSERT INTO password_reset_tokens (email, token_hash, expires_at) "
                   + "VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            ps.setString(2, tokenHash);
            ps.setTimestamp(3, Timestamp.valueOf(expiresAt));
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur insert reset token", e);
            return false;
        }
    }

    public String findEmailByTokenHash(String tokenHash) {
        String sql = "SELECT email FROM password_reset_tokens "
                   + "WHERE token_hash = ? AND used = FALSE AND expires_at > NOW() "
                   + "ORDER BY created_at DESC LIMIT 1";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tokenHash);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString("email");
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur findEmailByTokenHash", e);
        }
        return null;
    }

    public boolean markUsed(String tokenHash) {
        String sql = "UPDATE password_reset_tokens SET used = TRUE WHERE token_hash = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tokenHash);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur markUsed", e);
            return false;
        }
    }

    public int purgerExpires() {
        String sql = "DELETE FROM password_reset_tokens WHERE expires_at < NOW() OR used = TRUE";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            return ps.executeUpdate();
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING, "Erreur purge tokens", e);
            return 0;
        }
    }
}