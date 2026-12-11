import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.sun.net.httpserver.HttpExchange;

public final class SessionManager {

    private static final Logger LOGGER = Logger.getLogger(SessionManager.class.getName());
    private static final String COOKIE_NAME = "SESSION_ID";
    private static final long SESSION_TIMEOUT_MS = 30 * 60 * 1000L;
    private static final long SESSION_ABSOLUTE_TIMEOUT_MS = 8 * 60 * 60 * 1000L;
    private static final long CLEANUP_INTERVAL_MS = 5 * 60 * 1000L;
    private static final int TOKEN_BYTES = 32;
    private static final int MAX_SESSIONS = 10_000;
    private static final int MAX_SESSIONS_PER_IP = 10;

    private static final Map<String, AppSession> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<String, AtomicInteger> SESSIONS_PAR_IP = new ConcurrentHashMap<>();
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final ScheduledExecutorService CLEANUP_SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "SessionCleanup-Thread");
                t.setDaemon(true);
                return t;
            });

    static {
        CLEANUP_SCHEDULER.scheduleAtFixedRate(() -> {
            try {
                cleanupExpiredSessions();
            } catch (Throwable e) {
                LOGGER.log(Level.WARNING, "Erreur nettoyage sessions", e);
            }
        }, CLEANUP_INTERVAL_MS, CLEANUP_INTERVAL_MS, TimeUnit.MILLISECONDS);

        LOGGER.info("🧹 Planificateur de nettoyage des sessions démarré");
    }

    private SessionManager() {}

    // ============================================================
    // CRÉATION
    // ============================================================
    public static String createSession() {
        return createSession(null, null);
    }

    public static String createSession(String clientIp) {
        return createSession(clientIp, null);
    }

    public static String createSession(String clientIp, String userAgent) {
        if (SESSIONS.size() >= MAX_SESSIONS) {
            cleanupExpiredSessions();
            if (SESSIONS.size() >= MAX_SESSIONS) {
                LOGGER.severe(() -> "🚨 Limite globale de sessions atteinte : " + MAX_SESSIONS);
                throw new IllegalStateException("Trop de sessions actives. Réessayez plus tard.");
            }
        }

        if (clientIp != null && !clientIp.isBlank()) {
            AtomicInteger count = SESSIONS_PAR_IP.computeIfAbsent(clientIp, k -> new AtomicInteger(0));
            if (count.incrementAndGet() > MAX_SESSIONS_PER_IP) {
                count.decrementAndGet();
                LOGGER.warning(() -> "🚨 Trop de sessions pour IP " + clientIp);
                throw new IllegalStateException("Trop de sessions pour cette adresse IP.");
            }
        }

        String sessionId = genererTokenSecurise();
        AppSession session = new AppSession(sessionId);
        long now = System.currentTimeMillis();
        session.setCreationTime(now);
        session.setLastAccessTime(now);

        if (clientIp != null && !clientIp.isBlank()) {
            session.setIpAddress(clientIp);
        }
        if (userAgent != null && !userAgent.isBlank()) {
            session.setUserAgent(userAgent);
        }

        SESSIONS.put(sessionId, session);

        LOGGER.fine(() -> "✅ Session créée : " + masquer(sessionId)
                + " [ip=" + (clientIp != null ? clientIp : "-")
                + ", ua=" + (userAgent != null
                        ? userAgent.substring(0, Math.min(30, userAgent.length())) : "-")
                + "]");
        return sessionId;
    }

    // ============================================================
    // LECTURE
    // ============================================================
    public static AppSession getSession(String sessionId) {
        return getSession(sessionId, null, null);
    }

    public static AppSession getSession(String sessionId, String requestIp,
                                         String requestUserAgent) {
        if (sessionId == null || sessionId.isBlank()) return null;

        AppSession session = SESSIONS.get(sessionId);
        if (session == null) {
            LOGGER.fine(() -> "❌ Session inconnue : " + masquer(sessionId));
            return null;
        }

        if (session.isInvalidated()) {
            SESSIONS.remove(sessionId, session);
            return null;
        }

        long now = System.currentTimeMillis();
        if (now - session.getLastAccessTime() > SESSION_TIMEOUT_MS) {
            invalidateSession(sessionId);
            LOGGER.info(() -> "⏰ Session expirée (inactivité) : " + masquer(sessionId));
            return null;
        }
        if (now - session.getCreationTime() > SESSION_ABSOLUTE_TIMEOUT_MS) {
            invalidateSession(sessionId);
            LOGGER.info(() -> "⏰ Session expirée (durée max) : " + masquer(sessionId));
            return null;
        }

        if (!session.isSameClient(requestIp, requestUserAgent)) {
            LOGGER.warning(() -> "⚠️ Changement de contexte détecté pour "
                    + masquer(sessionId)
                    + " (IP stockée=" + session.getIpAddress()
                    + ", IP reçue=" + requestIp
                    + ", UA stocké=" + truncate(session.getUserAgent(), 30)
                    + ", UA reçu=" + truncate(requestUserAgent, 30)
                    + ") — session conservée");
        }

        session.touch();
        return session;
    }

    public static String extractSessionId(HttpExchange exchange) {
        if (exchange == null) return null;
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");
        return extractSessionIdFromCookie(cookieHeader);
    }

    public static String extractSessionIdFromCookie(String cookieHeader) {
        if (cookieHeader == null || cookieHeader.isBlank()) return null;

        for (String cookie : cookieHeader.split(";")) {
            String[] parts = cookie.trim().split("=", 2);
            if (parts.length == 2 && COOKIE_NAME.equals(parts[0])) {
                String sid = parts[1].trim();
                return sid.isEmpty() ? null : sid;
            }
        }
        return null;
    }

    public static AppSession getSessionFromCookie(HttpExchange exchange) {
        String sessionId = extractSessionId(exchange);
        if (sessionId == null) return null;

        String ip = extractClientIp(exchange);
        String ua = exchange.getRequestHeaders().getFirst("User-Agent");
        return getSession(sessionId, ip, ua);
    }

    // ============================================================
    // COOKIE
    // ============================================================
    public static String buildSecureCookie(String sessionId, boolean https) {
        StringBuilder sb = new StringBuilder();
        sb.append(COOKIE_NAME).append('=').append(sessionId);
        sb.append("; Path=/");
        sb.append("; Max-Age=").append(SESSION_TIMEOUT_MS / 1000);
        sb.append("; HttpOnly");
        sb.append("; SameSite=Lax");
        if (https) sb.append("; Secure");
        return sb.toString();
    }

    // ============================================================
    // INVALIDATION
    // ============================================================
    public static void invalidateSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return;

        AppSession removed = SESSIONS.remove(sessionId);
        if (removed != null) {
            String ip = removed.getIpAddress();
            if (ip != null) {
                AtomicInteger count = SESSIONS_PAR_IP.get(ip);
                if (count != null) count.decrementAndGet();
            }
            removed.invalidate();
            LOGGER.info(() -> "🗑️ Session invalidée : " + masquer(sessionId));
        }
    }

    public static void invalidateSession(HttpExchange exchange) {
        String sessionId = extractSessionId(exchange);
        if (sessionId != null) invalidateSession(sessionId);
    }

    public static int invalidateSessionsForUser(String userId) {
        if (userId == null || userId.isBlank()) return 0;
        int count = 0;
        for (Map.Entry<String, AppSession> entry : SESSIONS.entrySet()) {
            AppSession s = entry.getValue();
            if (userId.equals(s.getAttribute("userId"))) {
                if (SESSIONS.remove(entry.getKey(), s)) {
                    decrementerIp(s);
                    s.invalidate();
                    count++;
                }
            }
        }
        if (count > 0) {
            final int c = count;
            LOGGER.info(() -> "🗑️ " + c + " session(s) invalidée(s) pour user=" + userId);
        }
        return count;
    }

    public static int invalidateSessionsForInstitution(String institutionId) {
        if (institutionId == null || institutionId.isBlank()) return 0;
        int count = 0;
        for (Map.Entry<String, AppSession> entry : SESSIONS.entrySet()) {
            AppSession s = entry.getValue();
            if (institutionId.equals(s.getAttribute("institutionId"))) {
                if (SESSIONS.remove(entry.getKey(), s)) {
                    decrementerIp(s);
                    s.invalidate();
                    count++;
                }
            }
        }
        if (count > 0) {
            final int c = count;
            LOGGER.info(() -> "🗑️ " + c + " session(s) invalidée(s) pour institution="
                    + institutionId);
        }
        return count;
    }

    public static int invalidateAllSessions() {
        int count = SESSIONS.size();
        for (AppSession s : SESSIONS.values()) {
            s.invalidate();
        }
        SESSIONS.clear();
        SESSIONS_PAR_IP.clear();
        LOGGER.warning(() -> "🗑️ " + count + " session(s) invalidée(s) — TOUTES");
        return count;
    }

    // ============================================================
    // ROTATION
    // ============================================================
    public static String rotateSession(HttpExchange exchange) {
        String ancienId = extractSessionId(exchange);
        if (ancienId == null) return null;

        AppSession ancienne = SESSIONS.get(ancienId);
        if (ancienne == null || ancienne.isInvalidated()) return null;

        String nouveauId = genererTokenSecurise();
        AppSession nouvelle = new AppSession(nouveauId);
        nouvelle.setCreationTime(ancienne.getCreationTime());
        nouvelle.setLastAccessTime(System.currentTimeMillis());
        nouvelle.setIpAddress(ancienne.getIpAddress());
        nouvelle.setUserAgent(ancienne.getUserAgent());
        for (Map.Entry<String, Object> entry : ancienne.getAttributes().entrySet()) {
            nouvelle.setAttribute(entry.getKey(), entry.getValue());
        }
        SESSIONS.remove(ancienId, ancienne);
        ancienne.invalidate();
        SESSIONS.put(nouveauId, nouvelle);

        LOGGER.info(() -> "🔄 Session rotée : " + masquer(ancienId)
                + " → " + masquer(nouveauId));

        return nouveauId;
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================
    public static boolean isValid(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return false;
        AppSession s = SESSIONS.get(sessionId);
        if (s == null || s.isInvalidated()) return false;

        long now = System.currentTimeMillis();
        return now - s.getLastAccessTime() <= SESSION_TIMEOUT_MS
            && now - s.getCreationTime() <= SESSION_ABSOLUTE_TIMEOUT_MS;
    }

    public static int getActiveSessionCount() {
        return SESSIONS.size();
    }

    public static Map<String, Integer> getSessionsCountByIp() {
        Map<String, Integer> result = new LinkedHashMap<>();
        SESSIONS_PAR_IP.forEach((ip, count) -> {
            if (count.get() > 0) result.put(ip, count.get());
        });
        return result;
    }

    public static Map<String, Map<String, Object>> getAllSessionsSnapshot() {
        Map<String, Map<String, Object>> snapshot = new LinkedHashMap<>();
        SESSIONS.forEach((id, session) -> {
            Map<String, Object> attrs = new LinkedHashMap<>(session.getAttributes());
            snapshot.put(id, attrs);
        });
        return Collections.unmodifiableMap(snapshot);
    }

    private static void decrementerIp(AppSession s) {
        String ip = s.getIpAddress();
        if (ip != null) {
            AtomicInteger c = SESSIONS_PAR_IP.get(ip);
            if (c != null) c.decrementAndGet();
        }
    }

    private static void cleanupExpiredSessions() {
        long now = System.currentTimeMillis();
        int count = 0;

        for (Map.Entry<String, AppSession> entry : SESSIONS.entrySet()) {
            AppSession session = entry.getValue();

            boolean inactiviteExpiree = now - session.getLastAccessTime() > SESSION_TIMEOUT_MS;
            boolean dureeMaxExpiree   = now - session.getCreationTime() > SESSION_ABSOLUTE_TIMEOUT_MS;
            boolean invalide          = session.isInvalidated();

            if (inactiviteExpiree || dureeMaxExpiree || invalide) {
                if (SESSIONS.remove(entry.getKey(), session)) {
                    decrementerIp(session);
                    session.invalidate();
                    count++;
                }
            }
        }

        if (count > 0) {
            final int c = count;
            LOGGER.info(() -> "🧹 " + c + " session(s) expirée(s) nettoyée(s)");
        }
    }

    private static String genererTokenSecurise() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String masquer(String sessionId) {
        if (sessionId == null) return "null";
        if (sessionId.length() <= 8) return "***";
        return sessionId.substring(0, 6) + "...";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "null";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    public static String extractClientIp(HttpExchange exchange) {
        if (exchange == null) return null;

        String[] headers = {
            "X-Forwarded-For",
            "X-Real-IP",
            "CF-Connecting-IP",
            "True-Client-IP"
        };
        for (String h : headers) {
            String v = exchange.getRequestHeaders().getFirst(h);
            if (v != null && !v.isBlank()) {
                String first = v.split(",")[0].trim();
                if (!first.isEmpty()) return first;
            }
        }

        try {
            if (exchange.getRemoteAddress() != null
                    && exchange.getRemoteAddress().getAddress() != null) {
                return exchange.getRemoteAddress().getAddress().getHostAddress();
            }
        } catch (Exception ignored) {}

        return null;
    }
}