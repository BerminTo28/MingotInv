import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class UrlUtils {

    private UrlUtils() {}

    public static String baseUrl(HttpServletRequest request) {

        // 1) Protocole (priorité au proxy HTTPS Clever Cloud / reverse proxy)
        String proto = firstHeaderValue(request.getHeader("X-Forwarded-Proto"));
        if (proto == null || proto.isBlank()) {
            proto = request.getScheme();
        }
        proto = proto.toLowerCase();

        // 2) Hôte
        String host = firstHeaderValue(request.getHeader("X-Forwarded-Host"));
        if (host == null || host.isBlank()) {
            host = firstHeaderValue(request.getHeader("Host"));
        }
        if (host == null || host.isBlank()) {
            host = request.getServerName();
            int sp = request.getServerPort();
            if (sp > 0) host = host + ":" + sp;
        }

        String cleanHost = stripPort(host);
        boolean estLocal =
                "localhost".equalsIgnoreCase(cleanHost)
                || "127.0.0.1".equals(cleanHost)
                || "0.0.0.0".equals(cleanHost)
                || "[::1]".equals(cleanHost);

        boolean derriereProxy =
                "https".equals(proto)
                || request.getHeader("X-Forwarded-Proto") != null
                || request.getHeader("X-Forwarded-Host") != null
                || estDerriereProxySafe();

        // 3) Port : uniquement si pertinent (évite d'exposer le port interne Jetty derriere un proxy)
        String port = firstHeaderValue(request.getHeader("X-Forwarded-Port"));
        if (port == null || port.isBlank()) {
            port = extractPort(host);
        }

        String internalPort = System.getenv("PORT");
        if (derriereProxy && port != null && internalPort != null && port.trim().equals(internalPort.trim())) {
            port = null;
        }

        if ((port == null || port.isBlank()) && !derriereProxy && estLocal) {
            int sp = request.getServerPort();
            if (sp > 0) {
                port = String.valueOf(sp);
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append(proto).append("://").append(cleanHost);

        boolean portStandard =
                ("https".equals(proto) && (port == null || port.isBlank() || "443".equals(port))) ||
                ("http".equals(proto)  && (port == null || port.isBlank() || "80".equals(port)));

        if (!portStandard) {
            sb.append(':').append(port.trim());
        }

        return sb.toString();
    }

    public static void redirect(HttpServletResponse response,
                                HttpServletRequest request,
                                String path) throws IOException {
        String normalizedPath = (path != null && !path.startsWith("/")) ? "/" + path : (path != null ? path : "");
        String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
        String location = baseUrl(request) + contextPath + normalizedPath;
        System.out.println("[UrlUtils] REDIRECT -> " + location);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", location);
        response.setHeader("Cache-Control", "no-store");
        response.flushBuffer();
    }

    public static void redirectWithError(HttpServletResponse response,
                                         HttpServletRequest request,
                                         String path,
                                         String errorMessage) throws IOException {
        String encoded = URLEncoder.encode(errorMessage, StandardCharsets.UTF_8);
        String sep = path.contains("?") ? "&" : "?";
        redirect(response, request, path + sep + "error=" + encoded);
    }

    private static String firstHeaderValue(String v) {
        if (v == null) return null;
        int comma = v.indexOf(',');
        return (comma > 0 ? v.substring(0, comma) : v).trim();
    }

    private static String stripPort(String host) {
        if (host == null || host.isBlank()) return host;
        if (host.startsWith("[")) {
            int end = host.indexOf(']');
            return end > 0 ? host.substring(0, end + 1) : host;
        }
        int i = host.lastIndexOf(':');
        return i > 0 ? host.substring(0, i) : host;
    }

    private static String extractPort(String host) {
        if (host == null || host.isBlank()) return null;
        if (host.startsWith("[")) {
            int end = host.indexOf(']');
            if (end > 0 && end + 1 < host.length() && host.charAt(end + 1) == ':') {
                return host.substring(end + 2);
            }
            return null;
        }
        int i = host.lastIndexOf(':');
        return i > 0 ? host.substring(i + 1) : null;
    }

    private static boolean estDerriereProxySafe() {
        try {
            return NgrokManager.estDerriereProxy();
        } catch (Throwable t) {
            return false;
        }
    }
}