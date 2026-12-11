import org.mindrot.jbcrypt.BCrypt;

public final class PasswordHasher {

    private PasswordHasher() {}

 private static final int BCRYPT_COST = 12;
    public static String hash(String plainPassword) {
        if (plainPassword == null || plainPassword.isBlank()) {
            throw new IllegalArgumentException("Mot de passe vide");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(BCRYPT_COST));
    }


    public static boolean verify(String plainPassword, String hashed) {
        if (plainPassword == null || plainPassword.isBlank()) return false;
        if (hashed == null || hashed.isBlank()) return false;
        // Un hash BCrypt valide commence toujours par $2a$, $2b$ ou $2y$
        if (!hashed.startsWith("$2")) return false;
        try {
            return BCrypt.checkpw(plainPassword, hashed);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public static boolean isHashed(String value) {
        return value != null && value.startsWith("$2") && value.length() >= 60;
    }
}