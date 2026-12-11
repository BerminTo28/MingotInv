import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserService {

    private static final Logger LOGGER = Logger.getLogger(UserService.class.getName());

    private final UserData userData;

    public UserService() {
        this.userData = new UserData();
    }

    public User getUserByEmail(String email) {
        if (email == null || email.isBlank()) return null;
        return userData.findByEmail(email.trim());
    }


    public boolean createUser(User user) {
        if (user == null) return false;

        String pass = user.getMotDePasse();
        if (pass == null || pass.isBlank()) {
            LOGGER.warning("createUser : mot de passe vide pour " + user.getEmail());
            return false;
        }

        // Hache uniquement si ce n'est pas déjà un hash (idempotence)
        if (!PasswordHasher.isHashed(pass)) {
            user.setMotDePasse(PasswordHasher.hash(pass));
        }

        return userData.insert(user);
    }

    public boolean updateUser(User user) {
        if (user == null) return false;

        String pass = user.getMotDePasse();
        if (pass != null && !pass.isBlank() && !PasswordHasher.isHashed(pass)) {
            user.setMotDePasse(PasswordHasher.hash(pass));
        }

        return userData.update(user);
    }

    public List<User> getAllUsers() {
        return userData.findAll();
    }

    public boolean deleteUser(String email) {
        if (email == null || email.isBlank()) return false;
        return userData.delete(email.trim());
    }
    public User login(String email, String password) {
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            return null;
        }

        User user = userData.findByEmail(email.trim());
        if (user == null) return null;

        String stored = user.getMotDePasse();
        if (stored == null || stored.isBlank()) {
            return null;
        }

        if (PasswordHasher.isHashed(stored)) {
            if (!PasswordHasher.verify(password, stored)) {
                return null;
            }
            return user;
        }
        boolean ok = MessageDigest.isEqual(
                stored.getBytes(StandardCharsets.UTF_8),
                password.getBytes(StandardCharsets.UTF_8));

        if (!ok) return null;
        try {
            String hash = PasswordHasher.hash(password);
            user.setMotDePasse(hash);
            userData.updatePasswordOnly(user.getId(), hash);
            LOGGER.info("Migration mot de passe en clair → BCrypt pour " + email);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING,
                    "Migration mot de passe échouée pour " + email, e);
   }

        return user;
    }
}