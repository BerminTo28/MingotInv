import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.Base64;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class UserHandler extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(UserHandler.class.getName());

    private static final String MODULE        = "techniciendossiers";
    private static final String SESS_USER     = "currentUser";
    private static final String SESS_ACCES    = "currentAcces";
    private static final String SESS_CSRF     = "csrfToken";
    private static final String SESS_TOKEN    = "userHandlerToken";
    private static final String SESS_ATTEMPTS = "userHandlerAttempts";

    private static final String PAGE_RETOUR = "/ui-technicien";
    private static final String PAGE_LOGIN  = "/login";

    private static final int  HTTP_TOO_MANY_REQUESTS = 429;
    private static final int  MAX_ATTEMPTS           = 20;
    private static final long ATTEMPTS_RESET_MS      = 5 * 60_000L;

    private static final Set<String> ACTIONS = Set.of("add", "update", "delete");

    private static final int MAX_NOM_LEN     = 100;
    private static final int MAX_PRENOM_LEN  = 100;
    private static final int MAX_EMAIL_LEN   = 150;
    private static final int MAX_POSTE_LEN   = 150;
    private static final int MAX_SECTEUR_LEN = 100;
    private static final int MAX_ROLE_LEN    = 50;
    private static final int MAX_PASS_LEN    = 200;
    private static final int MIN_PASS_LEN    = 8;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    private static final Set<String> ROLES_AUTORISES =
            Set.of("ADMIN", "TECHNICIEN", "ANALYSTE", "CONSULTANT", "GESTIONNAIRE");

    private static final SecureRandom RNG = new SecureRandom();

    private final UserService userService = new UserService();
    private final AccesManager accesManager = new AccesManager();

    private record ActionResult(boolean success, int httpStatus, String message, String email) {
        static ActionResult ok(String msg, String email) {
            return new ActionResult(true, HttpServletResponse.SC_OK, msg, email);
        }
        static ActionResult ko(int status, String msg) {
            return new ActionResult(false, status, msg, null);
        }
    }

    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ UserHandler initialisé");

        ThemeConfig defautLight = new ThemeConfig(ThemeConfig.Mode.LIGHT);
        LOGGER.info("🎨 Thème par défaut (LIGHT) — primary=" + defautLight.get("primary")
                + " | accent=" + defautLight.get("accent")
                + " | error=" + defautLight.get("error")
                + " | success=" + defautLight.get("success"));

        ThemeConfig defautDark = new ThemeConfig(ThemeConfig.Mode.DARK);
        LOGGER.info("🎨 Thème par défaut (DARK) — primary=" + defautDark.get("primary")
                + " | accent=" + defautDark.get("accent")
                + " | error=" + defautDark.get("error")
                + " | success=" + defautDark.get("success"));

        // ✅ Message corrigé : résolution PAR UTILISATEUR (clé = email)
        LOGGER.info("🎨 Thème résolu par UTILISATEUR (clé = email) via ThemeCache (TTL 60s) "
                + "au moment du rendu HTML");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            sendJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Session expirée", request.getContextPath() + PAGE_LOGIN);
            return;
        }

        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead(MODULE)) {
            sendJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "Session invalide ou permissions insuffisantes",
                    request.getContextPath() + PAGE_LOGIN);
            return;
        }

        String csrf  = getOrCreateCsrfToken(session);
        String token = generateSubmissionToken(session);
        String redirect = request.getContextPath() + PAGE_RETOUR;

        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        try (PrintWriter out = response.getWriter()) {
            out.write("{\"csrfToken\":\"" + jsonEscape(csrf) + "\","
                    + "\"submissionToken\":\"" + jsonEscape(token) + "\","
                    + "\"redirect\":\"" + jsonEscape(redirect) + "\"}");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        boolean ajax = isAjax(request);
        LOGGER.info(() -> "[UserHandler] doPost() ajax=" + ajax);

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
        if (!currentAcces.hasRead(MODULE)) {
            repondreNonAutorise(request, response, ajax,
                    "Accès refusé : module techniciens requis");
            return;
        }

        if (!validerCsrf(request)) {
            LOGGER.warning(() -> "CSRF invalide — user=" + currentUser.getEmail());
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                            "Jeton CSRF invalide ou manquant."),
                    ajax, null);
            return;
        }

        if (!validerTokenSoumission(request, session)) {
            LOGGER.warning(() -> "Double soumission détectée — user="
                    + currentUser.getEmail());
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_CONFLICT,
                            "Formulaire déjà soumis. Rechargez la page pour recommencer."),
                    ajax, null);
            return;
        }

        if (estBloqueTemporairement(session)) {
            LOGGER.warning(() -> "Anti-bruteforce déclenché — user="
                    + currentUser.getEmail());
            repondre(request, response,
                    ActionResult.ko(HTTP_TOO_MANY_REQUESTS,
                            "Trop de tentatives. Réessayez dans quelques minutes."),
                    ajax, null);
            return;
        }

        String action = trimOrNull(request.getParameter("action"));
        if (action == null || !ACTIONS.contains(action)) {
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                            "Action invalide."),
                    ajax, null);
            return;
        }

        LOGGER.info(() -> "[UserHandler] action=" + action
                + " user=" + currentUser.getEmail());

        try {
            ActionResult result = switch (action) {
                case "add"    -> ajouterTechnicien(request, session, currentUser, currentAcces);
                case "update" -> modifierTechnicien(request, session, currentUser, currentAcces);
                case "delete" -> supprimerTechnicien(request, session, currentUser, currentAcces);
                default       -> ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                                     "Action inconnue : " + action);
            };
            repondre(request, response, result, ajax, result.email());
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Exception non prévue dans UserHandler", e);
            incrementerEchec(session);
            repondre(request, response,
                    ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                            "Erreur interne."),
                    ajax, null);
        }
    }

    private ActionResult ajouterTechnicien(HttpServletRequest request, HttpSession session,
                                           User currentUser, Acces currentAcces) {

        if (!currentAcces.hasCreate(MODULE)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit 'Création' requis pour gérer les techniciens.");
        }

        User newUser;
        try {
            newUser = extractUser(request);
        } catch (IllegalArgumentException e) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        }

        if (newUser.getMotDePasse() == null || newUser.getMotDePasse().isBlank()) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Mot de passe obligatoire à la création.");
        }
        if (newUser.getMotDePasse().length() < MIN_PASS_LEN) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Le mot de passe doit contenir au moins " + MIN_PASS_LEN + " caractères.");
        }

        if (userService.getUserByEmail(newUser.getEmail()) != null) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_CONFLICT,
                    "Un utilisateur avec cet email existe déjà.");
        }

        Acces acces;
        try {
            acces = buildAccesFromRequest(request, newUser.getEmail());
        } catch (IllegalArgumentException e) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        }

        if (!peutAccorder(currentAcces, acces)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez pas attribuer un droit que vous ne possédez pas.");
        }

        boolean userAdded;
        try {
            userAdded = userService.createUser(newUser);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur createUser", e);
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la création de l'utilisateur.");
        }
        if (!userAdded) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la création de l'utilisateur.");
        }

        boolean accesAdded;
        try {
            accesAdded = accesManager.ajouterAcces(acces);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur ajouterAcces", e);
            accesAdded = false;
        }

        if (!accesAdded) {
            LOGGER.warning(() -> "Rollback utilisateur (échec droits) : " + newUser.getEmail());
            try { userService.deleteUser(newUser.getEmail()); }
            catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, "Rollback échoué pour " + newUser.getEmail(), e);
            }
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la création des droits. Utilisateur non créé.");
        }

        resetAttempts(session);
        invaliderToken(session);
        LOGGER.info(() -> "Technicien ajouté : " + newUser.getEmail());
        return ActionResult.ok("Technicien ajouté avec succès.", newUser.getEmail());
    }

    private ActionResult modifierTechnicien(HttpServletRequest request, HttpSession session,
                                            User currentUser, Acces currentAcces) {

        if (!currentAcces.hasModify(MODULE)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit 'Modification' requis pour gérer les techniciens.");
        }

        String email = trimOrNull(request.getParameter("email"));
        if (email == null) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Email requis pour la modification.");
        }

        User existing = userService.getUserByEmail(email);
        if (existing == null) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_NOT_FOUND,
                    "Utilisateur non trouvé.");
        }

        if (!peutGerer(currentAcces, existing)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez pas modifier ce compte.");
        }

        try {
            appliquerModifications(request, existing);
        } catch (IllegalArgumentException e) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        }

        Acces existingAcces = accesManager.obtenirAccesParId(email);
        Acces accesUpdate;
        try {
            accesUpdate = buildAccesFromRequest(request, email, existingAcces);
        } catch (IllegalArgumentException e) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        }

        if (!peutAccorder(currentAcces, accesUpdate)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez pas attribuer un droit que vous ne possédez pas.");
        }

        boolean updated;
        try {
            updated = userService.updateUser(existing);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur updateUser", e);
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la mise à jour de l'utilisateur.");
        }
        if (!updated) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la mise à jour de l'utilisateur.");
        }

        try {
            accesManager.modifierAcces(email, accesUpdate);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur modifierAcces", e);
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la mise à jour des droits.");
        }

        resetAttempts(session);
        invaliderToken(session);
        LOGGER.info(() -> "Technicien modifié : " + email);
        return ActionResult.ok("Technicien modifié avec succès.", email);
    }

    private ActionResult supprimerTechnicien(HttpServletRequest request, HttpSession session,
                                             User currentUser, Acces currentAcces) {

        if (!currentAcces.hasDelete(MODULE)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Droit 'Suppression' requis pour gérer les techniciens.");
        }

        String email = trimOrNull(request.getParameter("email"));
        if (email == null) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_BAD_REQUEST,
                    "Email requis pour la suppression.");
        }

        if (currentUser.getEmail() != null
                && currentUser.getEmail().equalsIgnoreCase(email)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez pas supprimer votre propre compte.");
        }

        User existing = userService.getUserByEmail(email);
        if (existing == null) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_NOT_FOUND,
                    "Utilisateur non trouvé.");
        }

        if (!peutGerer(currentAcces, existing)) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne pouvez pas supprimer ce compte.");
        }

        try {
            accesManager.supprimerAcces(email);
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Suppression acces ignorée pour " + email, e);
        }

        boolean deleted;
        try {
            deleted = userService.deleteUser(email);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur deleteUser", e);
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la suppression de l'utilisateur.");
        }
        if (!deleted) {
            incrementerEchec(session);
            return ActionResult.ko(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la suppression de l'utilisateur.");
        }

        // ✅ NOUVEAU : purge du cache thème + ligne DB `themes`
        try {
            ThemeCache.invalider(email);
            try (Connection c = DatabaseConnection.getInstance().getConnection()) {
                new ThemeData(c, email).supprimer();
            }
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "Purge thème ignorée pour " + email, ex);
        }

        resetAttempts(session);
        invaliderToken(session);
        LOGGER.info(() -> "Technicien supprimé : " + email);
        return ActionResult.ok("Technicien supprimé avec succès.", email);
    }

    // ============================================================
    //  EXTRACTION / APPLICATION DES DONNÉES
    // ============================================================
    private User extractUser(HttpServletRequest request) {

        String nom    = sanitizeInput(request.getParameter("nom"),    MAX_NOM_LEN);
        String prenom = sanitizeInput(request.getParameter("prenom"), MAX_PRENOM_LEN);
        String email  = sanitizeInput(request.getParameter("email"),  MAX_EMAIL_LEN);

        if (nom == null)    throw new IllegalArgumentException("Le nom est obligatoire.");
        if (prenom == null) throw new IllegalArgumentException("Le prénom est obligatoire.");
        if (email == null)  throw new IllegalArgumentException("L'email est obligatoire.");
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("Format d'email invalide.");
        }

        String role = sanitizeInput(request.getParameter("role"), MAX_ROLE_LEN);
        if (role == null) role = "TECHNICIEN";
        if (!ROLES_AUTORISES.contains(role)) {
            throw new IllegalArgumentException("Rôle invalide.");
        }

        String pass = request.getParameter("motDePasse");
        if (pass != null && pass.length() > MAX_PASS_LEN) {
            throw new IllegalArgumentException("Mot de passe trop long.");
        }

        User u = new User();
        u.setNom(nom);
        u.setPrenom(prenom);
        u.setEmail(email);
        u.setPoste(safe(sanitizeInput(request.getParameter("poste"),   MAX_POSTE_LEN), ""));
        u.setSecteur(safe(sanitizeInput(request.getParameter("secteur"), MAX_SECTEUR_LEN), ""));
        u.setRole(role);
        u.setMotDePasse(pass == null ? "" : pass);
        return u;
    }

    private void appliquerModifications(HttpServletRequest request, User existing) {
        String nom = sanitizeInput(request.getParameter("nom"), MAX_NOM_LEN);
        if (nom != null) existing.setNom(nom);

        String prenom = sanitizeInput(request.getParameter("prenom"), MAX_PRENOM_LEN);
        if (prenom != null) existing.setPrenom(prenom);

        String poste = sanitizeInput(request.getParameter("poste"), MAX_POSTE_LEN);
        if (poste != null) existing.setPoste(poste);

        String secteur = sanitizeInput(request.getParameter("secteur"), MAX_SECTEUR_LEN);
        if (secteur != null) existing.setSecteur(secteur);

        String role = sanitizeInput(request.getParameter("role"), MAX_ROLE_LEN);
        if (role != null) {
            if (!ROLES_AUTORISES.contains(role)) {
                throw new IllegalArgumentException("Rôle invalide.");
            }
            existing.setRole(role);
        }

        String pass = request.getParameter("motDePasse");
        if (pass != null && !pass.isBlank()) {
            if (pass.length() < MIN_PASS_LEN) {
                throw new IllegalArgumentException(
                        "Le mot de passe doit contenir au moins " + MIN_PASS_LEN + " caractères.");
            }
            if (pass.length() > MAX_PASS_LEN) {
                throw new IllegalArgumentException("Mot de passe trop long.");
            }
            existing.setMotDePasse(pass);
        }
    }

    private Acces buildAccesFromRequest(HttpServletRequest request, String email) {
        return buildAccesFromRequest(request, email, null);
    }

  private Acces buildAccesFromRequest(HttpServletRequest request, String email, Acces existing)
        throws IllegalArgumentException {

    Acces a = (existing != null) ? existing : new Acces();
    a.setIdTechnicien(email);
    a.setAccesConnexion(getBooleanParam(request, "accesConnexion"));

    AccesModules m = a.getModules();

    m.setDashboardAccess(computeMask(request, "dashboard"));
    m.setProjetsAccess(computeMask(request, "projets"));
    m.setInvestissementsAccess(computeMask(request, "investissements"));
    m.setTechnicienDossiersAccess(computeMask(request, "techniciendossiers"));
    m.setReamenagementsAccess(computeMask(request, "reamenagements"));
    m.setRapportsAccess(computeMask(request, "rapports"));
    m.setAnalysesAccess(computeMask(request, "analyses"));
    m.setContratAccess(computeMask(request, "contrat"));
    m.setMapHaitiAccess(computeMask(request, "maphaiti"));
    m.setTableauDonneesAccess(computeMask(request, "tableaudonnees"));
    m.setModuleTCDAccess(computeMask(request, "moduletcd"));
    m.setModulePrevisionsAccess(computeMask(request, "previsions"));
    m.setModulePerformancesTechniciensAccess(computeMask(request, "performances"));
    m.setModuleGuideConformite(computeMask(request, "guideconformite"));
    m.setModuleFicheRetour(computeMask(request, "ficheretour"));
    m.setModuleLoadtz(computeMask(request, "loadtz"));
    m.setModuleRapportsReamenagements(computeMask(request, "rapportsreamenagements"));
    m.setModuleFinancementExterne(computeMask(request, "financementexterne"));
    m.setModuleAssignations(computeMask(request, "assignations"));
    m.setAccesModuleMessagerie(computeMask(request, "messagerie"));
    m.setModuleThemeAccess(computeMask(request, "theme"));
    m.setBailleursAccess(computeMask(request, "bailleurs"));
    m.setMinisteresAccess(computeMask(request, "ministeres"));
    m.setDepartementsAccess(computeMask(request, "departements"));
    m.setActivitesAccess(computeMask(request, "activites"));
    m.setNomProjetAccess(computeMask(request, "noms"));
    m.setCoutAnnuelActiviteAccess(computeMask(request, "coutannuelactivite"));
    m.setModuleRapportDasipAccess(computeMask(request, "rapportdasip"));   // ← ajouté
    m.setModuleRapportActivites(computeMask(request, "rapportactivites")); 
    m.setModuleDepartementAccess(computeMask(request, "departements"));   
    m.setModuleMinisteresAccess(computeMask(request, "ministeres"));// ← ajouté
    return a;
}

    private int computeMask(HttpServletRequest request, String prefix) {
        return computeMask(
                getBooleanParam(request, prefix + "Read"),
                getBooleanParam(request, prefix + "Create"),
                getBooleanParam(request, prefix + "Modify"),
                getBooleanParam(request, prefix + "Delete")
        );
    }

    private int computeMask(boolean read, boolean create, boolean modify, boolean delete) {
        int mask = 0;
        if (read)   mask |= Acces.PERM_READ;
        if (create) mask |= Acces.PERM_CREATE;
        if (modify) mask |= Acces.PERM_MODIFY;
        if (delete) mask |= Acces.PERM_DELETE;
        return mask;
    }

    private boolean getBooleanParam(HttpServletRequest request, String paramName) {
        String value = request.getParameter(paramName);
        if (value == null) return false;
        return value.equalsIgnoreCase("true")
            || value.equals("1")
            || value.equalsIgnoreCase("on");
    }

    private boolean peutGerer(Acces moderateur, User cible) {
        boolean cibleAdmin = "ADMIN".equalsIgnoreCase(safe(cible.getRole(), ""));
        boolean modAdmin   = moderateur.hasDelete(MODULE);
        return !cibleAdmin || modAdmin;
    }

    private boolean peutAccorder(Acces moderateur, Acces cible) {
        if (moderateur.hasDelete(MODULE)) return true;

        String[] modules = {
    "dashboard", "projets", "investissements", "techniciendossiers",
    "reamenagements", "rapports", "analyses", "contrat", "maphaiti",
    "tableaudonnees", "moduletcd", "previsions", "performances",
    "guideconformite", "ficheretour", "loadtz", "rapportsreamenagements",
    "financementexterne", "assignations", "messagerie", "theme",
    "bailleurs","ministeres","departements","activites","departements","ministeres"
};
        for (String prefix : modules) {
            if (cible.hasRead(prefix)   && !moderateur.hasRead(prefix))   return false;
            if (cible.hasCreate(prefix) && !moderateur.hasCreate(prefix)) return false;
            if (cible.hasModify(prefix) && !moderateur.hasModify(prefix)) return false;
            if (cible.hasDelete(prefix) && !moderateur.hasDelete(prefix)) return false;
        }
        return true;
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
        if (received.length() > 128) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    private String generateSubmissionToken(HttpSession session) {
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_TOKEN, token);
        return token;
    }

    private boolean validerTokenSoumission(HttpServletRequest request, HttpSession session) {
        Object stored = session.getAttribute(SESS_TOKEN);
        String received = request.getParameter("submissionToken");
        if (!(stored instanceof String expected) || expected.isBlank()) return false;
        if (received == null || received.isBlank()) return false;
        boolean ok = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
        if (ok) session.removeAttribute(SESS_TOKEN);
        return ok;
    }

    private void invaliderToken(HttpSession session) {
        if (session != null) session.removeAttribute(SESS_TOKEN);
    }

    private static final class Attempts {
        int count;
        long lastReset;

        Attempts() {
            this.lastReset = System.currentTimeMillis();
        }
    }

    private Attempts getAttempts(HttpSession session) {
        if (session == null) return new Attempts();
        Object obj = session.getAttribute(SESS_ATTEMPTS);
        if (obj instanceof Attempts a) return a;
        Attempts a = new Attempts();
        session.setAttribute(SESS_ATTEMPTS, a);
        return a;
    }

    private boolean estBloqueTemporairement(HttpSession session) {
        Attempts a = getAttempts(session);
        long now = System.currentTimeMillis();
        if (now - a.lastReset > ATTEMPTS_RESET_MS) {
            a.count = 0;
            a.lastReset = now;
        }
        return a.count >= MAX_ATTEMPTS;
    }

    private void incrementerEchec(HttpSession session) {
        if (session == null) return;
        Attempts a = getAttempts(session);
        a.count++;
        session.setAttribute(SESS_ATTEMPTS, a);
    }

    private void resetAttempts(HttpSession session) {
        if (session == null) return;
        session.setAttribute(SESS_ATTEMPTS, new Attempts());
    }

    private void repondre(HttpServletRequest req, HttpServletResponse resp,
                          ActionResult result, boolean ajax, String email) throws IOException {

        String redirect = req.getContextPath() + PAGE_RETOUR;

        if (ajax) {
            if (result.success()) sendJsonSuccess(resp, result.message(), email, redirect);
            else                  sendJsonError(resp, result.httpStatus(), result.message(), redirect);
        } else {
            if (result.success()) Flash.success(req, result.message());
            else                  Flash.error(req, result.message());
            resp.sendRedirect(redirect);
        }
    }

    private void repondreNonAutorise(HttpServletRequest req, HttpServletResponse resp,
                                     boolean ajax, String message) throws IOException {

        String accueil = req.getContextPath() + PAGE_LOGIN;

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
        return accept != null && accept.toLowerCase().contains("application/json");
    }

    private void sendJsonSuccess(HttpServletResponse response, String message,
                                 String email, String redirect) throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        try (PrintWriter out = response.getWriter()) {
            out.write("{\"success\":true,"
                    + "\"message\":\"" + jsonEscape(message) + "\","
                    + "\"email\":\"" + jsonEscape(email) + "\","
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
                    + "\"error\":\"" + jsonEscape(message) + "\","
                    + "\"redirect\":\"" + jsonEscape(redirect) + "\"}");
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

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String sanitizeInput(String s, int maxLen) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\t' || (c >= 32 && c != 127)) sb.append(c);
        }
        String clean = sb.toString().trim();
        if (clean.isEmpty()) return null;
        if (clean.length() > maxLen) clean = clean.substring(0, maxLen);
        return clean;
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    @SuppressWarnings("unused")
    private static String urlEncode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}