import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

public class PasswordResetService {

    private static final SecureRandom RNG = new SecureRandom();
    private static final int TOKEN_BYTES = 32;
    private static final int TOKEN_EXPIRATION_MINUTES = 30;

    private final PasswordResetData resetData = new PasswordResetData();
    private final UserService userService = new UserService();


    public String genererToken(String email) {
        if (email == null || email.isBlank()) return null;

        User user = userService.getUserByEmail(email.trim());
        if (user == null) return null;

        byte[] raw = new byte[TOKEN_BYTES];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        String tokenHash = sha256(token);

        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(TOKEN_EXPIRATION_MINUTES);
        if (!resetData.insert(email.trim(), tokenHash, expiresAt)) {
            return null;
        }
        return token;
    }


    public String validerToken(String token) {
        if (token == null || token.isBlank()) return null;
        return resetData.findEmailByTokenHash(sha256(token));
    }


    public boolean appliquerReinitialisation(String token, String nouveauMotDePasse) {
        if (token == null || token.isBlank()) return false;
        if (nouveauMotDePasse == null || nouveauMotDePasse.length() < 8) return false;

        String tokenHash = sha256(token);
        String email = resetData.findEmailByTokenHash(tokenHash);
        if (email == null) return false;

        User user = userService.getUserByEmail(email);
        if (user == null) return false;

        user.setMotDePasse(nouveauMotDePasse);
        if (!userService.updateUser(user)) return false;

        resetData.markUsed(tokenHash);
        return true;
    }

    private String sha256(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 non disponible", e);
        }
    }
}