import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ThemeCache {

    private static final Logger LOGGER = Logger.getLogger(ThemeCache.class.getName());
    private static final long TTL_MS      = 60_000L; // succès
    private static final long FAIL_TTL_MS = 10_000L; // échec / schéma cassé

    private static final Map<String, CachedTheme> CACHE = new ConcurrentHashMap<>();

    private record CachedTheme(ThemeDefined theme, long expiresAt) {}

    private ThemeCache() {}

    public static void invalider(String userEmail) {
        if (userEmail != null) CACHE.remove(userEmail);
    }

    public static void vider() {
        CACHE.clear();
    }

    public static ThemeDefined charger(Connection conn, String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            return ThemeDefined.parDefaut();
        }

        long now = System.currentTimeMillis();
        CachedTheme cached = CACHE.get(userEmail);
        if (cached != null && cached.expiresAt() > now) {
            return cached.theme();
        }

        ThemeDefined theme;
        long ttl;
        try {
            ThemeConfig config = new ThemeData(conn, userEmail).charger();
            theme = ThemeDefined.fromThemeConfig(config);
            ttl = TTL_MS;
        } catch (SQLException e) {
            LOGGER.log(Level.FINE, "Thème indisponible pour user=" + userEmail, e);
            theme = ThemeDefined.parDefaut();
            ttl = FAIL_TTL_MS;
        }

        CACHE.put(userEmail, new CachedTheme(theme, now + ttl));
        return theme;
    }
}