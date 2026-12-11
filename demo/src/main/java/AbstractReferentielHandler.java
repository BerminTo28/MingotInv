import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

abstract class AbstractReferentielHandler extends HttpServlet {

    private static final String SESS_USER = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF = "csrfToken";
    private static final SecureRandom RANDOM = new SecureRandom();

    protected final User utilisateurConnecte(HttpServletRequest request,
                                             HttpServletResponse response)
            throws IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        appliquerHeadersSecurite(response);

        HttpSession session = request.getSession(false);
        if (session == null) {
            redirigerAvecErreur(request, response, "Session expirée");
            return null;
        }
        Object utilisateur = session.getAttribute(SESS_USER);
        Object acces = session.getAttribute(SESS_ACCES);
        if (!(utilisateur instanceof User user)
                || !(acces instanceof Acces permissions)
                || !permissions.isAccesConnexion()) {
            redirigerAvecErreur(request, response, "Utilisateur non connecté");
            return null;
        }
        return user;
    }

    protected final boolean autorise(HttpServletRequest request,
                                     HttpServletResponse response,
                                     String module, String operation)
            throws IOException {
        HttpSession session = request.getSession(false);
        Object accesObject = session == null ? null : session.getAttribute(SESS_ACCES);
        if (!(accesObject instanceof Acces acces)) {
            redirigerAvecErreur(request, response, "Informations d'accès indisponibles");
            return false;
        }
        boolean autorise = switch (operation) {
            case "read" -> acces.hasRead(module);
            case "create" -> acces.hasCreate(module);
            case "modify" -> acces.hasModify(module);
            case "delete" -> acces.hasDelete(module);
            default -> false;
        };
        if (!autorise) {
            redirigerAvecErreur(request, response, "Permission refusée");
        }
        return autorise;
    }

    protected final String csrfToken(HttpSession session) {
        Object stored = session.getAttribute(SESS_CSRF);
        if (stored instanceof String token && !token.isBlank()) {
            return token;
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    protected final boolean csrfValide(HttpServletRequest request, HttpSession session) {
        Object stored = session.getAttribute(SESS_CSRF);
        String received = request.getParameter("csrfToken");
        return stored instanceof String token && received != null
                && java.security.MessageDigest.isEqual(
                        token.getBytes(StandardCharsets.UTF_8),
                        received.getBytes(StandardCharsets.UTF_8));
    }

    protected final void rediriger(HttpServletRequest request,
                                   HttpServletResponse response,
                                   String cle, String message) throws IOException {
        String location = request.getContextPath() + request.getServletPath()
                + "?" + cle + "=" + encoder(message);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", location);
    }

    protected final void redirigerAvecErreur(HttpServletRequest request,
                                             HttpServletResponse response,
                                             String message) throws IOException {
        response.sendRedirect(request.getContextPath() + "/?error=" + encoder(message));
    }

    protected final void debutPage(PrintWriter out, String titre, ThemeDefined theme) {
        out.println("<!doctype html><html lang=\"fr\"><head><meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">");
        out.println("<title>" + echapper(titre) + "</title><style>");
        out.println(theme.toCss());
        out.println("""
                *{box-sizing:border-box}body{margin:0;padding:16px;font:15px/1.5 system-ui,sans-serif;
                background:var(--color-background-alt);color:var(--color-text-primary)}
                main{width:100%;max-width:none;margin:auto}.panel{background:var(--color-card-bg);
                border:1px solid var(--color-card-border);border-radius:12px;padding:20px;margin:18px 0}
                h1{margin-top:0}.muted{color:var(--color-text-secondary)}table{width:100%;border-collapse:collapse}
                th,td{padding:10px;border-bottom:1px solid var(--color-table-border);text-align:left;vertical-align:middle}
                th{background:var(--color-table-header-bg)}input{max-width:100%;padding:8px;
                border:1px solid var(--color-input-border);border-radius:6px;background:var(--color-input-bg);
                color:var(--color-input-text)}button{padding:8px 12px;border:0;border-radius:6px;
                background:var(--color-primary);color:#fff;cursor:pointer}.danger{background:var(--color-error)}
                form.inline{display:inline-flex;gap:6px;align-items:center}.message{padding:12px;border-radius:8px;
                margin:12px 0}.success{background:var(--color-alert-success-bg);color:var(--color-alert-success-text)}
                .error{background:var(--color-alert-error-bg);color:var(--color-alert-error-text)}
                @media(max-width:700px){body{padding:8px}.panel{overflow-x:auto}table{min-width:650px}}
                """);
        out.println("</style></head><body><main>");
        out.println("<h1>" + echapper(titre) + "</h1>");
    }

    protected final void afficherMessages(PrintWriter out, HttpServletRequest request) {
        String success = request.getParameter("success");
        String error = request.getParameter("error");
        if (success != null && !success.isBlank()) {
            out.println("<div class=\"message success\">" + echapper(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"message error\">" + echapper(error) + "</div>");
        }
    }

    protected static String echapper(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    protected static String encoder(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    protected static String valeur(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.trim();
    }

    protected final void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Referrer-Policy", "same-origin");
    }
}
