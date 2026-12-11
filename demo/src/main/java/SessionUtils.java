import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;
import com.sun.net.httpserver.HttpExchange;

public final class SessionUtils {

    private static final Pattern SESSION_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{20,64}$");
    private static final Set<String> ROLES_VALIDES = Set.of("ETUDIANT", "PROFESSEUR", "ADMIN");

    private SessionUtils() {}

    public static String getUserId(HttpExchange exchange) {
        return getStringAttribute(exchange, "userId");
    }

    public static String getInstitutionId(HttpExchange exchange) {
        return getStringAttribute(exchange, "institutionId");
    }

    public static String getRole(HttpExchange exchange) {
        return getStringAttribute(exchange, "role");
    }

    public static String getEmail(HttpExchange exchange) {
        return getStringAttribute(exchange, "email");
    }

    public static String getClasse(HttpExchange exchange) {
        return getStringAttribute(exchange, "classe");
    }

    public static String getDisplayName(HttpExchange exchange) {
        return getStringAttribute(exchange, "displayName");
    }

    public static String getCodeCours(HttpExchange exchange) {
        return getStringAttribute(exchange, "codeCours");
    }

    public static boolean getBoolAttribute(HttpExchange exchange, String name) {
        AppSession session = getSession(exchange);                    // ✅ AppSession
        if (session == null) return false;
        Object v = session.getAttribute(name);
        return Boolean.TRUE.equals(v);
    }

    public static AppSession getSession(HttpExchange exchange) {      // ✅ AppSession
        if (exchange == null) return null;

        try {
            String sessionId = SessionManager.extractSessionId(exchange);
            if (sessionId == null || !isValidSessionIdFormat(sessionId)) {
                return null;
            }

            String clientIp   = SessionManager.extractClientIp(exchange);
            String userAgent  = exchange.getRequestHeaders().getFirst("User-Agent");

            return SessionManager.getSession(sessionId, clientIp, userAgent);  // ✅ SessionManager
        } catch (Exception e) {
            return null;
        }
    }

    public static String getSessionIdFromExchange(HttpExchange exchange) {
        if (exchange == null) return null;

        try {
            String sessionId = SessionManager.extractSessionId(exchange);
            if (sessionId == null || !isValidSessionIdFormat(sessionId)) {
                return null;
            }
            return sessionId;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isAuthenticated(HttpExchange exchange) {
        AppSession session = getSession(exchange);                    // ✅ AppSession
        if (session == null) return false;

        String userId        = (String) session.getAttribute("userId");
        String institutionId = (String) session.getAttribute("institutionId");
        String role          = (String) session.getAttribute("role");

        return userId != null && !userId.isBlank()
            && institutionId != null && !institutionId.isBlank()
            && role != null && ROLES_VALIDES.contains(role);
    }

    public static boolean hasRole(HttpExchange exchange, String roleAttendu) {
        if (!isAuthenticated(exchange)) return false;
        if (roleAttendu == null || roleAttendu.isBlank()) return false;
        String role = getRole(exchange);
        return roleAttendu.equalsIgnoreCase(role);
    }

    public static boolean isEtudiant(HttpExchange exchange) {
        return hasRole(exchange, "ETUDIANT");
    }

    public static boolean isProfesseur(HttpExchange exchange) {
        return hasRole(exchange, "PROFESSEUR");
    }

    public static boolean isAdmin(HttpExchange exchange) {
        return hasRole(exchange, "ADMIN");
    }

    public static boolean requireAuthentication(HttpExchange exchange) throws IOException {
        if (isAuthenticated(exchange)) return false;

        exchange.getResponseHeaders().set("Location", "/connexion");
        exchange.sendResponseHeaders(302, -1);
        return true;
    }

    public static boolean requireRole(HttpExchange exchange, String roleAttendu)
            throws IOException {
        if (hasRole(exchange, roleAttendu)) return false;

        String redirect;
        if (!isAuthenticated(exchange)) {
            redirect = "/connexion";
        } else {
            String role = getRole(exchange);
            redirect = "/dashboard/" + (role != null ? role.toLowerCase() : "connexion");
        }

        exchange.getResponseHeaders().set("Location", redirect);
        exchange.sendResponseHeaders(302, -1);
        return true;
    }

    private static String getStringAttribute(HttpExchange exchange, String name) {
        AppSession session = getSession(exchange);                    // ✅ AppSession
        if (session == null) return null;
        Object v = session.getAttribute(name);
        if (v == null) return null;
        String s = v.toString();
        return s.isBlank() ? null : s;
    }

    private static boolean isValidSessionIdFormat(String sessionId) {
        return sessionId != null && SESSION_ID_PATTERN.matcher(sessionId).matches();
    }
}