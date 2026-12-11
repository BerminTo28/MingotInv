import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Servlet unique pour le module "Financement Externe".
 *
 * Routes :
 *   GET  /handler-ressources-externes                    → page HTML (liste + filtres + formulaire + KPI + agrégats)
 *   GET  /handler-ressources-externes/new                → formulaire de création
 *   GET  /handler-ressources-externes/edit?projetId=X    → formulaire d'édition
 *   GET  /handler-ressources-externes/api/list           → JSON liste + totaux + agrégats
 *   GET  /handler-ressources-externes/api/filtres        → JSON bailleurs + activités
 *   POST /handler-ressources-externes                    → action=add|update|delete|sync
 *
 * Contrôle des droits : module "financementexterne".
 *   - hasRead    : accès à la page et aux API.
 *   - hasCreate  : formulaire d'ajout + action add.
 *   - hasModify  : formulaire d'édition + bouton sync + action update + action sync.
 *   - hasDelete  : bouton supprimer + action delete.
 *
 * CSRF : jeton généré côté GET, validé sur tous les POST.
 */
@WebServlet({
    "/handler-ressources-externes",
    "/handler-ressources-externes/charts",
    "/handler-ressources-externes/api/*"
})
public class HandlerRessourcesExternes extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(HandlerRessourcesExternes.class.getName());

    private static final String MODULE     = "financementexterne";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    private final RessourcesExternesManager manager = new RessourcesExternesManager();
    private final InvestissementData investissementData = new InvestissementData();

    // ============================================================
    //  GET
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        // -------- Session --------
        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectLogin(request, response, "Session expirée");
            return;
        }
        User currentUser = (User) session.getAttribute(SESS_USER);
        if (currentUser == null) {
            redirectLogin(request, response, "Utilisateur non identifié");
            return;
        }

        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentAcces == null || !currentAcces.isAccesConnexion()) {
            redirectLogin(request, response, "Accès refusé");
            return;
        }

        final boolean canCreate = currentAcces.hasCreate(MODULE);
        final boolean canModify = currentAcces.hasModify(MODULE);
        final boolean canDelete = currentAcces.hasDelete(MODULE);

        String ctx = request.getContextPath();
        String uri = request.getRequestURI();
        if (uri == null) uri = "";
        String relative = ctx.isEmpty() ? uri : uri.substring(ctx.length());
        boolean isApi = relative.startsWith("/handler-ressources-externes/api/");

        // -------- Contrôle READ --------
        if (!currentAcces.hasRead(MODULE)) {
            if (isApi) sendJsonError(response, "Accès refusé", HttpServletResponse.SC_FORBIDDEN);
            else       redirectLogin(request, response, "Accès refusé");
            return;
        }

        try {
            // ============================================================
            //  ROUTES API (Sécurisées avec gestion d'erreur explicite)
            // ============================================================
            if (isApi) {
                try {
                    if (relative.endsWith("/api/list")) {
                        sendApiList(response);
                        return;
                    }
                    if (relative.endsWith("/api/par-ministere")) {
                        sendApiParMinistere(response);
                        return;
                    }
                    if (relative.endsWith("/api/filtres")) {
                        sendApiFiltres(response);
                        return;
                    }
                    sendJsonError(response, "Route API inconnue", HttpServletResponse.SC_NOT_FOUND);
                } catch (Exception apiEx) {
                    LOGGER.log(Level.SEVERE, "❌ Erreur interne API route=" + relative, apiEx);
                    sendJsonError(response, "Erreur interne de traitement des données: " + apiEx.getMessage(), HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                }
                return;
            }

            String flashOk = Flash.consumeSuccess(session);
            String flashErr = Flash.consumeError(session);

            if (relative.endsWith("/handler-ressources-externes/charts")) {
                ThemeDefined theme = chargerTheme(request);
                String html = UIRessourcesExternesCharts.generatePage(
                        currentUser, ctx, flashOk, flashErr, theme);
                sendHtml(response, html);
                return;
            }

            if (relative.endsWith("/new")) {
                if (!canCreate) {
                    Flash.error(request, "Droit de création requis.");
                    response.sendRedirect(ctx + "/handler-ressources-externes");
                    return;
                }
                String csrf = getOrCreateCsrfToken(session);
                String html = UIFormulaireRessourcesExternes.generateFormulaire(
                        null, csrf, ctx, false);
                sendHtml(response, html);
                return;
            }
            if (relative.endsWith("/edit")) {
                if (!canModify) {
                    Flash.error(request, "Droit de modification requis.");
                    response.sendRedirect(ctx + "/handler-ressources-externes");
                    return;
                }
                String projetId = trimOrNull(request.getParameter("projetId"));
                if (projetId == null) {
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST,
                            "Projet ID manquant");
                    return;
                }
                RessourcesExternes r = manager.trouverParProjetId(projetId);
                if (r == null) {
                    Flash.error(request, "Ressource externe introuvable : " + projetId);
                    response.sendRedirect(ctx + "/handler-ressources-externes");
                    return;
                }
                String csrf = getOrCreateCsrfToken(session);
                String html = UIFormulaireRessourcesExternes.generateFormulaire(
                        r, csrf, ctx, canDelete);
                sendHtml(response, html);
                return;
            }


            String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = chargerTheme(request);

            String htmlPage = UIRessourcesExternes.generatePage(
                    currentUser, canCreate, canModify, canDelete,
                    csrf, ctx, flashOk, flashErr, theme);

            sendHtml(response, htmlPage);

        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur HandlerRessourcesExternes — user="
                    + currentUser.getEmail() + " uri=" + uri, e);
            if (isApi) {
                sendJsonError(response, "Erreur interne serveur",
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            } else {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur interne");
            }
        }
    }


    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        // -------- Session & droits de base --------
        HttpSession session = request.getSession(false);
        if (session == null) { redirectLogin(request, response, "Session expirée"); return; }
        User currentUser = (User) session.getAttribute(SESS_USER);
        if (currentUser == null) {
            redirectLogin(request, response, "Utilisateur non identifié");
            return;
        }

        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead(MODULE)) {
            Flash.error(request, "Accès refusé");
            response.sendRedirect(request.getContextPath() + "/dashboard");
            return;
        }

        // -------- Validation CSRF --------
        if (!validerCsrf(request)) {
            LOGGER.warning(() -> "CSRF invalide — user=" + currentUser.getEmail()
                    + " uri=" + request.getRequestURI());
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Jeton CSRF invalide ou manquant.");
            return;
        }

        String action = request.getParameter("action");
        if (action == null || action.isBlank()) {
            Flash.error(request, "Action manquante");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        switch (action) {
            case "add"    -> handleAdd(request, response, currentAcces);
            case "update" -> handleUpdate(request, response, currentAcces);
            case "delete" -> handleDelete(request, response, currentAcces);
            case "sync"   -> handleSync(request, response, currentAcces);
            default -> {
                Flash.error(request, "Action inconnue : " + action);
                response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            }
        }
    }


    private ThemeDefined chargerTheme(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String userEmail = null;
        if (session != null) {
            User user = (User) session.getAttribute(SESS_USER);
            if (user != null && user.getEmail() != null) {
                userEmail = user.getEmail().trim();
            }
            if (userEmail != null && !userEmail.isBlank()) {
                try (Connection conn =
                             DatabaseConnection.getInstance().getConnection()) {
                    ThemeDefined cached = ThemeCache.charger(
                            conn, userEmail);
                    if (cached != null) return cached;
                } catch (Exception e) {
                    LOGGER.log(Level.FINE,
                            "Thème utilisateur indisponible pour " + userEmail, e);
                }
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) return s;
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    private boolean validerCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;
        Object stored = session.getAttribute(SESS_CSRF);
        String received = request.getParameter("csrfToken");
        if (!(stored instanceof String expected) || expected.isBlank()) return false;
        if (received == null || received.isBlank()) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    // ============================================================
    //  HANDLERS POST
    // ============================================================
    private void handleAdd(HttpServletRequest request, HttpServletResponse response, Acces acces)
            throws IOException {

        if (!acces.hasCreate(MODULE)) {
            Flash.error(request, "Droit de création requis");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        if (!montantsValides(request)) {
            Flash.error(request, "Les montants doivent être des nombres entiers positifs.");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        RessourcesExternes r = extractRessource(request);
        if (r == null) {
            Flash.error(request, "Données invalides : projet ID obligatoire");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes/new");
            return;
        }

        if (!projetExisteDansInvestissements(r.getProjetId())) {
            Flash.error(request, "Le projet « " + r.getProjetId()
                    + " » n'existe pas dans la table des investissements.");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes/new");
            return;
        }

        if (!manager.enregistrer(r)) {
            Flash.error(request, "Impossible d'enregistrer la ressource externe (déjà existante ?)");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes/new");
        } else {
            Flash.success(request, "Ressource externe ajoutée avec succès pour " + r.getProjetId());
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
        }
    }

    private void handleUpdate(HttpServletRequest request, HttpServletResponse response, Acces acces)
            throws IOException {

        if (!acces.hasModify(MODULE)) {
            Flash.error(request, "Droit de modification requis");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        if (!montantsValides(request)) {
            Flash.error(request, "Les montants doivent être des nombres entiers positifs.");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        String projetId = trimOrNull(request.getParameter("projetId"));
        if (projetId == null) {
            Flash.error(request, "Projet ID manquant");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        RessourcesExternes r = extractRessource(request);
        if (r == null || !projetId.equals(r.getProjetId())) {
            Flash.error(request, "Données incohérentes");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        if (!manager.mettreAJour(r)) {
            Flash.error(request, "Impossible de mettre à jour la ressource externe");
            response.sendRedirect(request.getContextPath()
                    + "/handler-ressources-externes/edit?projetId="
                    + urlEncode(projetId));
        } else {
            Flash.success(request, "Ressource externe modifiée avec succès pour " + projetId);
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
        }
    }

    private void handleDelete(HttpServletRequest request, HttpServletResponse response, Acces acces)
            throws IOException {

        if (!acces.hasDelete(MODULE)) {
            Flash.error(request, "Droit de suppression requis");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        String projetId = trimOrNull(request.getParameter("projetId"));
        if (projetId == null) {
            Flash.error(request, "Projet ID manquant");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        if (!manager.supprimer(projetId)) {
            Flash.error(request, "Impossible de supprimer la ressource externe");
        } else {
            Flash.success(request, "Ressource externe supprimée : " + projetId);
        }
        response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
    }

    private void handleSync(HttpServletRequest request, HttpServletResponse response, Acces acces)
            throws IOException {

        if (!acces.hasModify(MODULE)) {
            Flash.error(request, "Droit de modification requis pour synchroniser");
            response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
            return;
        }

        int nb = manager.synchroniserDepuisProjets();

        Flash.success(request, "Synchronisation réussie : " + nb + " ressources traitées.");
        response.sendRedirect(request.getContextPath() + "/handler-ressources-externes");
    }

    // ============================================================
    //  VALIDATION : projetId dans investissements
    // ============================================================
    private boolean projetExisteDansInvestissements(String projetId) {
        if (projetId == null || projetId.isBlank()) return false;
        List<Investissement> tous = investissementData.findAll();
        if (tous == null) return false;
        for (Investissement inv : tous) {
            if (inv != null && projetId.equals(inv.getProjetId())) return true;
        }
        return false;
    }

    // ============================================================
    //  Extraction
    // ============================================================
    private RessourcesExternes extractRessource(HttpServletRequest request) {
        String projetId = trimOrNull(request.getParameter("projetId"));
        if (projetId == null) return null;

        RessourcesExternes r = new RessourcesExternes();
        r.setProjetId(projetId);
        r.setTitreProjet(trimOrNull(request.getParameter("titreProjet")));

        r.setMontantAlloue  (parseLong(request.getParameter("montantAlloue")));
        r.setMontantDecaisse(parseLong(request.getParameter("montantDecaisse")));
        r.setMontantEngage  (parseLong(request.getParameter("montantEngage")));

        // Bailleurs : CSV ou tableau multiple
        String bailleursRaw = request.getParameter("bailleurs");
        if (bailleursRaw != null) {
            for (String b : bailleursRaw.split(",")) r.addBailleur(b);
        }
        String[] bailleursArray = request.getParameterValues("bailleurs[]");
        if (bailleursArray != null) {
            for (String b : bailleursArray) r.addBailleur(b);
        }

        // Activités : idem
        String activitesRaw = request.getParameter("activites");
        if (activitesRaw != null) {
            for (String a : activitesRaw.split(",")) r.addActivite(a);
        }
        String[] activitesArray = request.getParameterValues("activites[]");
        if (activitesArray != null) {
            for (String a : activitesArray) r.addActivite(a);
        }

        return r;
    }

    private static boolean montantsValides(HttpServletRequest request) {
        try {
            return parseLong(request.getParameter("montantAlloue")) >= 0
                    && parseLong(request.getParameter("montantDecaisse")) >= 0
                    && parseLong(request.getParameter("montantEngage")) >= 0;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ============================================================
    //  API JSON
    // ============================================================
    private void sendApiList(HttpServletResponse response) throws IOException {
        List<RessourcesExternes> liste = manager.listerTousAvecContexte();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("ressources",  liste);
        data.put("totaux",      manager.calculerTotauxGeneraux(liste));
        sendJsonSuccess(response, data);
    }

    private void sendApiParMinistere(HttpServletResponse response) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("parMinistere", manager.agregerParMinistere());
        sendJsonSuccess(response, data);
    }

    private void sendApiFiltres(HttpServletResponse response) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("bailleurs", manager.listerBailleursUniques());
        data.put("activites", manager.listerActivitesUniques());
        sendJsonSuccess(response, data);
    }

    // ============================================================
    //  Helpers JSON & HTML
    // ============================================================
    private void sendJsonSuccess(HttpServletResponse resp, Map<String, Object> data)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("data", data);
        writeJson(resp, payload, HttpServletResponse.SC_OK);
    }

    private void sendJsonError(HttpServletResponse resp, String message, int status)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", message);
        writeJson(resp, payload, status);
    }

    private void writeJson(HttpServletResponse resp, Map<String, Object> payload, int status)
            throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        try (PrintWriter out = resp.getWriter()) {
            out.write(toJson(payload));
        }
    }

    private static String toJson(Object o) {
        if (o == null) return "null";
        if (o instanceof String s)  return quote(s);
        if (o instanceof Boolean b) return b.toString();
        if (o instanceof Number n)  return numberToJson(n);
        if (o instanceof Map<?, ?> m) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(quote(String.valueOf(e.getKey()))).append(':').append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }
        if (o instanceof Iterable<?> it) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object v : it) {
                if (!first) sb.append(',');
                first = false;
                sb.append(toJson(v));
            }
            return sb.append(']').toString();
        }
        if (o instanceof RessourcesExternes re) {
            return ressourceToJson(re);
        }
        return quote(String.valueOf(o));
    }

    private static String ressourceToJson(RessourcesExternes r) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"projetId\":")        .append(quote(r.getProjetId()))       .append(',');
        sb.append("\"titreProjet\":")     .append(quote(r.getTitreProjet()))    .append(',');
        sb.append("\"exerciceFiscal\":")  .append(quote(r.getExerciceFiscal())) .append(',');
        sb.append("\"entite\":")          .append(quote(r.getEntite()))         .append(',');
        sb.append("\"montantAlloue\":")   .append(r.getMontantAlloue())         .append(',');
        sb.append("\"montantDecaisse\":") .append(r.getMontantDecaisse())       .append(',');
        sb.append("\"montantEngage\":")   .append(r.getMontantEngage())         .append(',');
        sb.append("\"bailleur\":")        .append(listToJson(r.getBailleur()))  .append(',');
        sb.append("\"activites\":")       .append(listToJson(r.getActivites()));
        return sb.append('}').toString();
    }

    private static String listToJson(List<String> list) {
        if (list == null || list.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (String s : list) {
            if (!first) sb.append(',');
            first = false;
            sb.append(quote(s));
        }
        return sb.append(']').toString();
    }

    private static String numberToJson(Number n) {
        if (n == null) return "null";
        if (n instanceof Double || n instanceof Float) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) return "0";
            return String.valueOf(d);
        }
        return n.toString();
    }

    private static String quote(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    private void sendHtml(HttpServletResponse response, String html) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        try (PrintWriter out = response.getWriter()) {
            out.print(html);
        }
    }

    private void redirectLogin(HttpServletRequest req, HttpServletResponse resp, String message)
            throws IOException {
        String enc = URLEncoder.encode(message, StandardCharsets.UTF_8);
        resp.sendRedirect(req.getContextPath() + "/login?error=" + enc);
    }

    private static String urlEncode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static long parseLong(String s) {
        if (s == null || s.isBlank()) return 0L;
        try {
            String clean = s.trim()
                    .replace(",", "")
                    .replace(" ", "")
                    .replace("\u00A0", "");
            return new BigDecimal(clean).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Montant invalide", e);
        }
    }
}