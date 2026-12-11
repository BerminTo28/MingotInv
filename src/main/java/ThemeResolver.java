import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.sun.net.httpserver.HttpExchange;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class ThemeResolver {

    private static final Logger LOGGER = Logger.getLogger(ThemeResolver.class.getName());

    public static final String SESSION_ATTR      = "theme";
    public static final String SESSION_USER_ATTR = "currentUser";
    /** Clé email conservée en session (pratique pour éviter un cast User). */
    public static final String SESSION_EMAIL_ATTR = "userEmail";

    private ThemeResolver() {}

    // ============================================================
    // API 1 — HttpExchange (custom AppSession)
    // ============================================================
    public static ThemeConfig resolve(HttpExchange exchange, String userEmail) {
        if (userEmail != null && !userEmail.isBlank()) {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                ThemeDefined td = ThemeCache.charger(conn, userEmail);
                ThemeConfig fromCache = td.toThemeConfig();
                refreshSession(exchange, fromCache);
                return fromCache;
            } catch (SQLException e) {
                LOGGER.log(Level.FINE, "Thème DB indisponible pour " + userEmail, e);
            }
        }
        ThemeConfig fromSession = readSession(exchange);
        return (fromSession != null) ? fromSession : new ThemeConfig();
    }

    private static void refreshSession(HttpExchange exchange, ThemeConfig theme) {
        try {
            String sid = extractSessionId(exchange.getRequestHeaders().getFirst("Cookie"));
            if (sid == null) return;
            AppSession session = SessionManager.getSession(sid);
            if (session != null) session.setAttribute(SESSION_ATTR, theme);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Impossible de rafraîchir la session (HttpExchange)", e);
        }
    }

    private static ThemeConfig readSession(HttpExchange exchange) {
        try {
            String sid = extractSessionId(exchange.getRequestHeaders().getFirst("Cookie"));
            if (sid == null) return null;
            AppSession session = SessionManager.getSession(sid);
            if (session == null) return null;
            Object t = session.getAttribute(SESSION_ATTR);
            return (t instanceof ThemeConfig tc) ? tc : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String extractSessionId(String cookieHeader) {
        if (cookieHeader == null) return null;
        for (String cookie : cookieHeader.split(";")) {
            String[] parts = cookie.trim().split("=", 2);
            if (parts.length == 2 && "SESSION_ID".equals(parts[0])) return parts[1];
        }
        return null;
    }

    // ============================================================
    // API 2 — HttpServletRequest
    // ============================================================
    public static ThemeConfig resolve(HttpServletRequest request, String userEmail) {
        HttpSession session = (request != null) ? request.getSession(false) : null;

        if (userEmail != null && !userEmail.isBlank()) {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                ThemeDefined td = ThemeCache.charger(conn, userEmail);
                ThemeConfig fromCache = td.toThemeConfig();
                if (session != null) session.setAttribute(SESSION_ATTR, fromCache);
                return fromCache;
            } catch (SQLException e) {
                LOGGER.log(Level.FINE, "Thème DB indisponible pour " + userEmail, e);
            }
        }

        if (session != null) {
            Object t = session.getAttribute(SESSION_ATTR);
            if (t instanceof ThemeConfig tc) return tc;
        }
        return new ThemeConfig();
    }

    /** Résout le thème de l'utilisateur connecté (extrait de currentUser). */
    public static ThemeConfig resolve(HttpServletRequest request) {
        return resolve(request, extraireEmailUtilisateur(request));
    }

    /** Extrait l'email de l'utilisateur courant depuis la session. */
    public static String extraireEmailUtilisateur(HttpServletRequest request) {
        if (request == null) return null;
        HttpSession session = request.getSession(false);
        if (session == null) return null;

        Object u = session.getAttribute(SESSION_USER_ATTR);
        if (u instanceof User usr) {
            String e = usr.getEmail();
            if (e != null && !e.isBlank()) return e;
        }
        Object s = session.getAttribute(SESSION_EMAIL_ATTR);
        if (s instanceof String str && !str.isBlank()) return str;
        return null;
    }

    public static void store(HttpServletRequest request, ThemeConfig theme) {
        if (request == null || theme == null) return;
        HttpSession session = request.getSession(false);
        if (session != null) session.setAttribute(SESSION_ATTR, theme);
    }

    public static void invalidate(HttpServletRequest request) {
        if (request == null) return;
        HttpSession session = request.getSession(false);
        if (session != null) session.removeAttribute(SESSION_ATTR);
    }
}