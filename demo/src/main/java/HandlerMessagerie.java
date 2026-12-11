import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class HandlerMessagerie extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerMessagerie.class.getName());

    private static final String MODULE     = "messagerie";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final String PAGE_RETOUR = "/ui-messagerie";

    private static final SecureRandom RNG = new SecureRandom();

    private final MessagerieData messagerieData = new MessagerieData();
    private final UserData userData = new UserData();

    private record ActionResult(boolean success, int httpStatus, String message, Long id) {
        static ActionResult ok(String msg, Long id) {
            return new ActionResult(true, HttpServletResponse.SC_OK, msg, id);
        }
        static ActionResult ko(int status, String msg) {
            return new ActionResult(false, status, msg, null);
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        boolean ajax = isAjax(request);

        HttpSession session = request.getSession(false);
        if (session == null) {
            sendJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Session expirée", request.getContextPath() + "/");
            return;
        }

        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()) {
            sendJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Session invalide", request.getContextPath() + "/");
            return;
        }
        if (!currentAcces.hasRead(MODULE)) {
            sendJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Accès refusé au module messagerie",
                    request.getContextPath() + "/");
            return;
        }

        String action = request.getParameter("action");

        if ("lire".equalsIgnoreCase(action)) {
            lireMessage(request, response, currentUser, currentAcces);
            return;
        }

        if ("csrf".equalsIgnoreCase(action) || action == null) {
            String csrf = getOrCreateCsrfToken(session);
            String redirect = request.getContextPath() + PAGE_RETOUR;

            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("Cache-Control", "no-store");
            try (PrintWriter out = response.getWriter()) {
                out.write("{\"csrfToken\":\"" + jsonEscape(csrf) + "\","
                        + "\"redirect\":\"" + jsonEscape(redirect) + "\"}");
            }
            return;
        }

        if (ajax) {
            sendJsonError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Action inconnue : " + action,
                    request.getContextPath() + PAGE_RETOUR);
        } else {
            response.sendRedirect(request.getContextPath() + PAGE_RETOUR);
        }
    }

    private void lireMessage(HttpServletRequest request, HttpServletResponse response,
                             User currentUser, Acces currentAcces) throws IOException {

        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        Long id = parseLongOrNull(request.getParameter("id"));
        if (id == null || id <= 0) {
            sendJsonError(response, HttpServletResponse.SC_BAD_REQUEST,
                    "Identifiant invalide", null);
            return;
        }

        Messagerie m = messagerieData.findById(id);
        if (m == null) {
            sendJsonError(response, HttpServletResponse.SC_NOT_FOUND,
                    "Message introuvable", null);
            return;
        }

        boolean estAuteur = currentUser.getEmail() != null
                && currentUser.getEmail().equalsIgnoreCase(m.getExpediteur());
        boolean estDestinataire = m.getDestinataires() != null
                && m.getDestinataires().stream()
                        .anyMatch(d -> d != null
                                && d.equalsIgnoreCase(currentUser.getEmail()));
        boolean estAdmin = currentAcces.hasDelete(MODULE);

        if (!estAuteur && !estDestinataire && !m.isPublic() && !estAdmin) {
            sendJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                    "Vous n'avez pas accès à ce message", null);
            return;
        }

        try (PrintWriter out = response.getWriter()) {
            out.write("{\"success\":true,");
            out.write("\"id\":" + m.getId() + ",");
            out.write("\"expediteur\":\"" + jsonEscape(m.getExpediteur()) + "\",");
            out.write("\"nom\":\"" + jsonEscape(m.getNom()) + "\",");
            out.write("\"prenom\":\"" + jsonEscape(m.getPrenom()) + "\",");
            out.write("\"email\":\"" + jsonEscape(m.getEmail()) + "\",");
            out.write("\"objet\":\"" + jsonEscape(m.getObjet()) + "\",");
            out.write("\"corps\":\"" + jsonEscape(m.getCorps()) + "\",");
            out.write("\"isPublic\":" + m.isPublic() + ",");
            out.write("\"isLu\":" + m.isLu());
            out.write("}");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        boolean ajax = isAjax(request);
        LOGGER.info(() -> "[HandlerMessagerie] doPost() ajax=" + ajax);

        HttpSession session = request.getSession(false);
        if (session == null) {
            repondreNonAutorise(request, response, ajax, "Session expirée");
            return;
        }

        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentUser == null || currentAcces == null) {
            repondreNonAutorise(request, response, ajax, "Utilisateur non authentifié");
            return;
        }
        if (!currentAcces.isAccesConnexion()) {
            repondreNonAutorise(request, response, ajax, "Connexion non autorisée");
            return;
        }

        if (!validerCsrf(request)) {
            LOGGER.warning(() -> "CSRF invalide — user=" + currentUser.getEmail());
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                            "Jeton CSRF invalide ou manquant."),
                    ajax);
            return;
        }

        String action = request.getParameter("action");
        if (action == null || action.isBlank()) {
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                            "Paramètre 'action' manquant."),
                    ajax);
            return;
        }

        LOGGER.info(() -> "[HandlerMessagerie] action=" + action
                + " user=" + currentUser.getEmail());

        try {
            ActionResult result = switch (action) {
                case "envoyer"      -> envoyerMessage(request, currentUser, currentAcces);
                case "modifier"     -> modifierMessage(request, currentUser, currentAcces);
                case "supprimer"    -> supprimerMessage(request, currentUser, currentAcces);
                case "marquerLu"    -> marquerLu(request, currentUser, currentAcces, true);
                case "marquerNonLu" -> marquerLu(request, currentUser, currentAcces, false);
                default             -> ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                                            "Action inconnue : " + action);
            };
            repondre(request, response, result, ajax);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Exception non prévue dans HandlerMessagerie", e);
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Erreur interne."),
                    ajax);
        }
    }

    private ActionResult envoyerMessage(HttpServletRequest request,
                                        User currentUser, Acces currentAcces) {

        if (!currentAcces.hasCreate(MODULE)) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit 'Création' requis pour envoyer un message.");
        }

        String objet = trimOrNull(request.getParameter("objet"));
        String corps = trimOrNull(request.getParameter("corps"));
        boolean isPublic = getBooleanParam(request, "isPublic");
        String[] destinatairesTab = request.getParameterValues("destinataires[]");

        if (objet == null) {
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "L'objet du message est obligatoire.");
        }
        if (corps == null) {
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Le corps du message est obligatoire.");
        }

        List<String> destinataires = new ArrayList<>();
        if (destinatairesTab != null) {
            for (String d : destinatairesTab) {
                String v = trimOrNull(d);
                if (v != null && !destinataires.contains(v)) destinataires.add(v);
            }
        }
        if (destinataires.isEmpty() && !isPublic) {
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Indiquez au moins un destinataire ou marquez le message comme public.");
        }

        for (String d : destinataires) {
            if (userData.findByEmail(d) == null) {
                return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                        "Destinataire introuvable : " + d);
            }
        }

        Messagerie m = new Messagerie();
        m.setExpediteur(currentUser.getEmail());
        m.setNom(currentUser.getNom());
        m.setPrenom(currentUser.getPrenom());
        m.setEmail(currentUser.getEmail());
        m.setObjet(objet);
        m.setCorps(corps);
        m.setPublic(isPublic);
        m.setDateEnvoi(LocalDate.now());
        m.setLu(false);
        m.setDestinataires(destinataires);

        boolean ok = messagerieData.insert(m);
        if (!ok) {
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de l'envoi du message.");
        }

        LOGGER.info(() -> "Message envoyé id=" + m.getId()
                + " par " + currentUser.getEmail());
        return ActionResult.ok("Message envoyé avec succès.", m.getId());
    }

    private ActionResult modifierMessage(HttpServletRequest request,
                                         User currentUser, Acces currentAcces) {

        if (!currentAcces.hasModify(MODULE)) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit 'Modification' requis pour modifier un message.");
        }

        Long id = parseLongOrNull(request.getParameter("id"));
        if (id == null || id <= 0) {
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Identifiant de message invalide.");
        }

        Messagerie existing = messagerieData.findById(id);
        if (existing == null) {
            return ActionResult.ko(HttpServletResponse.SC_NOT_FOUND,
                    "Message introuvable.");
        }

        boolean estAuteur = currentUser.getEmail() != null
                && currentUser.getEmail().equalsIgnoreCase(existing.getExpediteur());
        boolean estAdmin = currentAcces.hasDelete(MODULE);
        if (!estAuteur && !estAdmin) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez modifier que vos propres messages.");
        }

        String objet = request.getParameter("objet");
        if (objet != null && !objet.isBlank()) existing.setObjet(objet.trim());

        String corps = request.getParameter("corps");
        if (corps != null) existing.setCorps(corps);

        String publicParam = request.getParameter("isPublic");
        if (publicParam != null) existing.setPublic(getBooleanParam(request, "isPublic"));

        String[] destinatairesTab = request.getParameterValues("destinataires[]");
        if (destinatairesTab != null) {
            List<String> nouveaux = new ArrayList<>();
            for (String d : destinatairesTab) {
                String v = trimOrNull(d);
                if (v != null && !nouveaux.contains(v)) nouveaux.add(v);
            }
            existing.setDestinataires(nouveaux);
        }

        boolean ok = messagerieData.update(existing);
        if (!ok) {
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la mise à jour du message.");
        }

        LOGGER.info(() -> "Message modifié id=" + id);
        return ActionResult.ok("Message modifié avec succès.", id);
    }

    private ActionResult supprimerMessage(HttpServletRequest request,
                                          User currentUser, Acces currentAcces) {

        if (!currentAcces.hasDelete(MODULE)) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit 'Suppression' requis pour supprimer un message.");
        }

        Long id = parseLongOrNull(request.getParameter("id"));
        if (id == null || id <= 0) {
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Identifiant de message invalide.");
        }

        Messagerie existing = messagerieData.findById(id);
        if (existing == null) {
            return ActionResult.ko(HttpServletResponse.SC_NOT_FOUND,
                    "Message introuvable.");
        }

        boolean estAuteur = currentUser.getEmail() != null
                && currentUser.getEmail().equalsIgnoreCase(existing.getExpediteur());
        boolean estAdmin = currentAcces.hasDelete(MODULE);
        if (!estAuteur && !estAdmin) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez supprimer que vos propres messages.");
        }

        boolean ok = messagerieData.delete(id);
        if (!ok) {
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la suppression du message.");
        }

        LOGGER.info(() -> "Message supprimé id=" + id);
        return ActionResult.ok("Message supprimé avec succès.", id);
    }

    private ActionResult marquerLu(HttpServletRequest request,
                                   User currentUser, Acces currentAcces,
                                   boolean lu) {

        if (!currentAcces.hasModify(MODULE) && !currentAcces.hasRead(MODULE)) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit requis pour modifier l'état de lecture.");
        }

        Long id = parseLongOrNull(request.getParameter("id"));
        if (id == null || id <= 0) {
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Identifiant de message invalide.");
        }

        Messagerie existing = messagerieData.findById(id);
        if (existing == null) {
            return ActionResult.ko(HttpServletResponse.SC_NOT_FOUND,
                    "Message introuvable.");
        }

        boolean destinataire = existing.getDestinataires() != null
                && existing.getDestinataires().stream()
                        .anyMatch(d -> d != null
                                && d.equalsIgnoreCase(currentUser.getEmail()));
        if (!destinataire && !currentAcces.hasModify(MODULE)) {
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous n'êtes pas destinataire de ce message.");
        }

        boolean ok = messagerieData.marquerCommeLu(id, lu);
        if (!ok) {
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la mise à jour de l'état de lecture.");
        }

        String msg = lu ? "Message marqué comme lu." : "Message marqué comme non lu.";
        return ActionResult.ok(msg, id);
    }

    private void repondre(HttpServletRequest req, HttpServletResponse resp,
                          ActionResult result, boolean ajax) throws IOException {

        String redirect = req.getContextPath() + PAGE_RETOUR;

        if (ajax) {
            if (result.success()) {
                sendJsonSuccess(resp, result.message(), result.id(), redirect);
            } else {
                sendJsonError(resp, result.httpStatus(), result.message(), redirect);
            }
        } else {
            if (result.success()) {
                Flash.success(req, result.message());
            } else {
                Flash.error(req, result.message());
            }
            resp.sendRedirect(redirect);
        }
    }

    private void repondreNonAutorise(HttpServletRequest req, HttpServletResponse resp,
                                     boolean ajax, String message) throws IOException {

        String accueil = req.getContextPath() + "/";

        if (ajax) {
            sendJsonError(resp, HttpServletResponse.SC_UNAUTHORIZED, message, accueil);
        } else {
            Flash.error(req, message);
            resp.sendRedirect(accueil);
        }
    }

    private boolean isAjax(HttpServletRequest req) {
        String xrw = req.getHeader("X-Requested-With");
        if (xrw != null && xrw.equalsIgnoreCase("XMLHttpRequest")) return true;

        String accept = req.getHeader("Accept");
        if (accept != null && accept.toLowerCase().contains("application/json")) return true;

        return false;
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

    private void sendJsonSuccess(HttpServletResponse response, String message,
                                 Long id, String redirect) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        try (PrintWriter out = response.getWriter()) {
            out.write("{\"success\":true,"
                    + "\"message\":\"" + jsonEscape(message) + "\","
                    + "\"id\":" + (id != null ? id : "null") + ","
                    + "\"redirect\":\"" + jsonEscape(redirect) + "\"}");
        }
    }

    private void sendJsonError(HttpServletResponse response, int status,
                               String message, String redirect) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        try (PrintWriter out = response.getWriter()) {
            out.write("{\"success\":false,"
                    + "\"error\":\"" + jsonEscape(message) + "\"");
            if (redirect != null) {
                out.write(",\"redirect\":\"" + jsonEscape(redirect) + "\"");
            }
            out.write("}");
        }
    }

    private static String jsonEscape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    private boolean getBooleanParam(HttpServletRequest request, String paramName) {
        String value = request.getParameter(paramName);
        if (value == null) return false;
        return value.equalsIgnoreCase("true")
            || value.equals("1")
            || value.equalsIgnoreCase("on");
    }

    private Long parseLongOrNull(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Long.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    @SuppressWarnings("unused")
    private static String urlEncode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}