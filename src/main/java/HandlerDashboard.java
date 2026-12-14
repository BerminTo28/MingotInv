import java.io.IOException;
import java.io.PrintWriter;
import java.lang.reflect.Array;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@WebServlet(
    name = "HandlerDashboard",
    urlPatterns = {
        "/ui-dashboard",
        "/admin/dashboard/api/*"
    }
)
public class HandlerDashboard extends HttpServlet {

    private static final Logger LOGGER =
            Logger.getLogger(HandlerDashboard.class.getName());

    private static final String ATTR_USER  = "currentUser";
    private static final String ATTR_ACCES = "currentAcces";


    @Override
    public void init() throws ServletException {
        LOGGER.info("HandlerDashboard initialisé.");
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        String pathInfo = request.getPathInfo();
        boolean apiRequest = estRequeteApi(request);

        HttpSession session = request.getSession(false);
        if (session == null) {
            traiterErreurAcces(response, apiRequest, "Session expirée",
                    HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        User currentUser = (User) session.getAttribute(ATTR_USER);

        if (currentUser == null
                || currentUser.getEmail() == null
                || currentUser.getEmail().isBlank()) {

            traiterErreurAcces(response, apiRequest, "Utilisateur non identifié",
                    HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        // 3. Autorisations
        Acces currentAcces;

        try {
            currentAcces = chargerAcces(session, currentUser);

        } catch (RuntimeException e) {

            LOGGER.log(Level.SEVERE,
                    "Impossible de charger les autorisations.", e);

            traiterErreurAcces(response, apiRequest,
                    "Erreur technique : base de données inaccessible",
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }

        // 4. Permissions
        if (currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("dashboard")) {

            traiterErreurAcces(response, apiRequest, "Accès refusé",
                    HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String email = currentUser.getEmail();

        try {

            // ---------------- ROUTE : FILTRES ----------------
            if (pathInfo != null && pathInfo.endsWith("/filtres")) {

                Map<String, Object> filtres;

                try (Connection conn = obtenirConnexion()) {
                    filtres = new HandlerDashboardData(conn).getFiltres();
                }

                sendSuccess(response, filtres);
                return;
            }

            // ---------------- ROUTE : THÈME ----------------
            // Relu directement en base (sans cache) : l'interface obtient
            // toujours le thème qui vient d'être enregistré.
            if (pathInfo != null && pathInfo.endsWith("/theme")) {

                ThemeDefined theme;

                try (Connection conn = obtenirConnexion()) {
                    theme = resolveTheme(conn, email, true);
                }

                sendSuccess(response, themePayload(theme));
                return;
            }

            // ---------------- ROUTE : DONNÉES ----------------
            if (pathInfo != null && pathInfo.endsWith("/dashboard")) {

                Map<String, String> filtres = extractFilters(request);

                Map<String, Object> dashboard = new LinkedHashMap<>();

                // Une seule connexion pour le thème et toutes les requêtes.
                try (Connection conn = obtenirConnexion()) {

                    ThemeDefined theme = resolveTheme(conn, email, false);

                    dashboard.put("theme", themePayload(theme));
                    dashboard.putAll(
                            new HandlerDashboardData(conn).construireDashboard(filtres));
                }

                sendSuccess(response, dashboard);
                return;
            }

            // ---------------- PAGE HTML ----------------
            rendrePage(response, request, resolveTheme(email));

        } catch (SQLException e) {

            LOGGER.log(Level.SEVERE, "Erreur SQL dans HandlerDashboard.", e);

            if (apiRequest) {
                sendJsonError(response,
                        "Une erreur est survenue lors de la consultation des données.",
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            } else {
                response.sendError(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur base de données");
            }

        } catch (RuntimeException e) {

            LOGGER.log(Level.SEVERE, "Erreur interne dans HandlerDashboard.", e);

            if (apiRequest) {
                sendJsonError(response, "Une erreur interne est survenue.",
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            } else {
                response.sendError(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur interne");
            }
        }
    }


    private static Connection obtenirConnexion() throws SQLException {
        return DatabaseConnection
                .getInstance()
                .getDataSource()
                .getConnection();
    }

    private static boolean estRequeteApi(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        return servletPath != null && servletPath.contains("/api");
    }

    private static Acces chargerAcces(HttpSession session, User currentUser) {

        Acces acces = (Acces) session.getAttribute(ATTR_ACCES);

        if (acces != null) {
            return acces;
        }

        try (AccesData accesData = new AccesData()) {
            acces = accesData.read(currentUser.getEmail());
        }

        if (acces != null) {
            session.setAttribute(ATTR_ACCES, acces);
        }

        return acces;
    }

    private static ThemeDefined resolveTheme(String userEmail) {

        if (userEmail == null || userEmail.isBlank()) {
            return ThemeDefined.parDefaut();
        }

        try (Connection conn = obtenirConnexion()) {
            return resolveTheme(conn, userEmail, false);

        } catch (SQLException e) {
            LOGGER.log(Level.FINE,
                    "Impossible de charger le thème personnalisé.", e);
            return ThemeDefined.parDefaut();
        }
    }


    private static ThemeDefined resolveTheme(
            Connection conn,
            String userEmail,
            boolean fresh
    ) {

        if (userEmail == null || userEmail.isBlank()) {
            return ThemeDefined.parDefaut();
        }

        try {
            if (fresh) {
                return ThemeDefined.fromThemeConfig(
                        new ThemeData(conn, userEmail).charger());
            }
            return ThemeCache.charger(conn, userEmail);

        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "Thème indisponible pour '" + userEmail
                            + "' : thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }


    private static Map<String, Object> themePayload(ThemeDefined theme) {

        Map<String, Object> data = new LinkedHashMap<>();

        data.put("mode",
                theme.getMode() != null ? theme.getMode().name() : "LIGHT");

        data.put("version", Integer.toHexString(theme.hashCode()));
        data.put("primaire", theme.getPrimaire());
        data.put("accent",   theme.getAccent());
        data.put("danger",   theme.getDanger());
        data.put("colors",    theme.getColors());
        data.put("overrides", theme.getOverrides());
        data.put("css",       theme.toCss());

        return data;
    }


    private static Map<String, String> extractFilters(HttpServletRequest request) {

        Map<String, String> filtres = new HashMap<>();

        for (String key : HandlerDashboardData.FILTER_KEYS) {

            String value = request.getParameter(key);

            if (value != null && !value.isBlank()) {
                filtres.put(key, value.trim());
            }
        }

        return filtres;
    }

    private static void rendrePage(
            HttpServletResponse response,
            HttpServletRequest request,
            ThemeDefined theme
    ) throws IOException {

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");

        String html = UIDashboard.rendrePage(request.getContextPath(), theme);

        try (PrintWriter out = response.getWriter()) {
            out.write(html);
        }
    }

    private static void traiterErreurAcces(
            HttpServletResponse response,
            boolean apiRequest,
            String message,
            int status
    ) throws IOException {

        if (apiRequest) {

            sendJsonError(
                    response,
                    message,
                    status
            );

        } else {

            response.sendRedirect(
                    response.encodeRedirectURL(
                            "login?error="
                                    + java.net.URLEncoder.encode(
                                            message,
                                            java.nio.charset.StandardCharsets.UTF_8
                                    )
                    )
            );
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setHeader("Allow", "GET");

        sendJsonError(
                response,
                "Méthode non autorisée",
                HttpServletResponse.SC_METHOD_NOT_ALLOWED
        );
    }

    private static void sendSuccess(
            HttpServletResponse response,
            Map<String, Object> data
    ) throws IOException {

        Map<String, Object> payload =
                new LinkedHashMap<>();

        payload.put("success", true);
        payload.put("data", data);

        writeJson(
                response,
                payload,
                HttpServletResponse.SC_OK
        );
    }


    private static void sendJsonError(
            HttpServletResponse response,
            String message,
            int status
    ) throws IOException {

        Map<String, Object> payload =
                new LinkedHashMap<>();

        payload.put("success", false);
        payload.put("error", message);

        writeJson(
                response,
                payload,
                status
        );
    }

    private static void writeJson(
            HttpServletResponse response,
            Map<String, Object> data,
            int status
    ) throws IOException {

        String json = toJson(data);

        response.setStatus(status);

        response.setContentType(
                "application/json;charset=UTF-8"
        );

        response.setHeader(
                "Cache-Control",
                "no-store"
        );

        try (PrintWriter out = response.getWriter()) {
            out.write(json);
        }
    }


    private static String toJson(Object value) {

        if (value == null) {
            return "null";
        }

        if (value instanceof String s) {
            return quote(s);
        }

        if (value instanceof Boolean b) {
            return b.toString();
        }

        if (value instanceof Number n) {
            return numberToJson(n);
        }

        if (value instanceof Map<?, ?> map) {

            StringBuilder json = new StringBuilder("{");

            boolean first = true;

            for (Map.Entry<?, ?> entry : map.entrySet()) {

                if (!first) {
                    json.append(',');
                }

                first = false;

                json.append(
                        quote(String.valueOf(entry.getKey()))
                );

                json.append(':');

                json.append(
                        toJson(entry.getValue())
                );
            }

            return json.append('}').toString();
        }

        if (value instanceof Iterable<?> iterable) {

            StringBuilder json = new StringBuilder("[");

            boolean first = true;

            for (Object element : iterable) {

                if (!first) {
                    json.append(',');
                }

                first = false;

                json.append(toJson(element));
            }

            return json.append(']').toString();
        }

        if (value.getClass().isArray()) {

            StringBuilder json = new StringBuilder("[");

            int length = Array.getLength(value);

            for (int i = 0; i < length; i++) {

                if (i > 0) {
                    json.append(',');
                }

                json.append(
                        toJson(Array.get(value, i))
                );
            }

            return json.append(']').toString();
        }

        return quote(String.valueOf(value));
    }

    private static String numberToJson(Number number) {

        if (number instanceof Double
                || number instanceof Float) {

            double value = number.doubleValue();

            if (!Double.isFinite(value)) {
                return "0";
            }
        }

        return number.toString();
    }

    private static String quote(String value) {

        if (value == null) {
            return "null";
        }

        StringBuilder json =
                new StringBuilder(value.length() + 2);

        json.append('"');

        final char[] hex = "0123456789abcdef".toCharArray();

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            switch (c) {

                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");

                default -> {

                    if (c < 0x20) {

                        json.append("\\u");

                        json.append(hex[(c >> 12) & 0xF]);
                        json.append(hex[(c >> 8) & 0xF]);
                        json.append(hex[(c >> 4) & 0xF]);
                        json.append(hex[c & 0xF]);

                    } else {
                        json.append(c);
                    }
                }
            }
        }

        return json.append('"').toString();
    }
}