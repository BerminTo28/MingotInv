import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.IOException;

public class ProxyHeadersFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest r = (HttpServletRequest) req;

        final String proto = firstNonBlank(
                r.getHeader("X-Forwarded-Proto"),
                r.getScheme()
        );
        final String rawHost = firstNonBlank(
                r.getHeader("X-Forwarded-Host"),
                r.getHeader("Host"),
                r.getServerName()
        );
        final String host = extraireHost(rawHost);
        final int port = extrairePort(
                rawHost,
                r.getHeader("X-Forwarded-Port"),
                proto,
                r.getServerPort()
        );

        boolean doitWrapper =
                !proto.equalsIgnoreCase(r.getScheme())
                || !host.equals(r.getServerName())
                || port != r.getServerPort();

        if (!doitWrapper) {
            chain.doFilter(req, res);
            return;
        }

        HttpServletRequest wrapped = new HttpServletRequestWrapper(r) {
            @Override public String  getScheme()     { return proto; }
            @Override public String  getServerName() { return host; }
            @Override public int     getServerPort() { return port; }
            @Override public boolean isSecure()      { return "https".equalsIgnoreCase(proto); }

            // Reconstruit getRequestURL avec les bonnes valeurs
            @Override public StringBuffer getRequestURL() {
                StringBuffer url = new StringBuffer();
                url.append(proto).append("://").append(host);
                boolean portStandard =
                        ("https".equalsIgnoreCase(proto) && port == 443) ||
                        ("http".equalsIgnoreCase(proto)  && port == 80);
                if (!portStandard) {
                    url.append(':').append(port);
                }
                url.append(getRequestURI());
                return url;
            }
        };

        chain.doFilter(wrapped, res);
    }

    // ==================== UTILITAIRES ====================

    private static String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isBlank()) return v;
        }
        return null;
    }


    private static String extraireHost(String s) {
        if (s == null || s.isBlank()) return "localhost";
        if (s.startsWith("[")) {
            int end = s.indexOf(']');
            if (end < 0) return s;                       // malformé → on rend tel quel
            return s.substring(1, end);                  // retire les crochets
        }
        int i = s.lastIndexOf(':');
        if (i < 0) return s;
        return s.substring(0, i);
    }

    private static int extrairePort(String rawHost, String portHdr,
                                    String proto, int portDefaut) {
        // 1) X-Forwarded-Port
        if (portHdr != null && !portHdr.isBlank()) {
            try {
                return Integer.parseInt(portHdr.trim());
            } catch (NumberFormatException ignored) {
                // on continue
            }
        }

        if (rawHost != null && !rawHost.startsWith("[")) {
            int i = rawHost.lastIndexOf(':');
            if (i > 0 && i < rawHost.length() - 1) {
                try {
                    return Integer.parseInt(rawHost.substring(i + 1));
                } catch (NumberFormatException ignored) {
                    // on continue
                }
            }
        }

        // 3) Déduit du proto
        if ("https".equalsIgnoreCase(proto)) return 443;
        if ("http".equalsIgnoreCase(proto))  return 80;

        // 4) Fallback
        return portDefaut;
    }
}