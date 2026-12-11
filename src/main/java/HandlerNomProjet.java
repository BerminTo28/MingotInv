import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/handler-nom-projet")
public class HandlerNomProjet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(HandlerNomProjet.class.getName());

    private static final String MODULE = "projets";

    private static final String SESSION_USER = "currentUser";
    private static final String SESSION_ACCES = "currentAcces";
    private static final String SESSION_CSRF = "csrfToken";

    // Destination unique après une opération réussie.
    private static final String RETOUR_UI = "/ui-investissements";

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        long debut = System.currentTimeMillis();
        String requestId = initialiserTrace(request, response);

        configurerReponse(response);

        LOGGER.info(() -> "[" + requestId
                + "] GET HandlerNomProjet - URI="
                + request.getRequestURI());

        Acces acces = verifierSession(request, response, requestId);

        if (acces == null) {
            return;
        }

        if (!acces.hasRead(MODULE)) {
            LOGGER.warning("[" + requestId
                    + "] Lecture refusée : permission projets absente.");

            envoyerErreur(response, 403,
                    "Vous n'avez pas le droit de consulter les projets.",
                    requestId);
            return;
        }

        String projetId = parametre(request, "projet_id");

        try {

            NomProjetData data = new NomProjetData();

            if (!projetId.isBlank()) {

                LOGGER.info("[" + requestId
                        + "] Recherche du projet : " + projetId);

                NomProjet projet = data.findById(projetId);

                if (projet == null) {
                    LOGGER.warning("[" + requestId
                            + "] Projet introuvable : " + projetId);

                    envoyerErreur(response, 404,
                            "Projet introuvable.", requestId);
                    return;
                }

                envoyerProjet(response, projet);

                LOGGER.info("[" + requestId
                        + "] Projet chargé en "
                        + duree(debut) + " ms.");

                return;
            }

            LOGGER.info("[" + requestId
                    + "] Chargement de la liste des projets.");

            List<NomProjet> projets = data.findAll();

            StringBuilder json = new StringBuilder();

            json.append("{\"success\":true,\"data\":[");

            for (int i = 0; i < projets.size(); i++) {

                if (i > 0) {
                    json.append(",");
                }

                json.append(projetToJson(projets.get(i)));
            }

            json.append("],\"total\":")
                    .append(projets.size())
                    .append("}");

            envoyerJson(response, 200, json.toString());

            LOGGER.info("[" + requestId
                    + "] Liste chargée : "
                    + projets.size() + " projet(s), "
                    + duree(debut) + " ms.");

        } catch (SQLException e) {

            LOGGER.log(Level.SEVERE,
                    "[" + requestId
                            + "] Erreur SQL pendant le chargement.",
                    e);

            envoyerErreur(response, 500,
                    "Impossible de charger les projets.",
                    requestId);

        } catch (RuntimeException e) {

            LOGGER.log(Level.SEVERE,
                    "[" + requestId
                            + "] Erreur inattendue pendant le GET.",
                    e);

            envoyerErreur(response, 500,
                    "Une erreur inattendue est survenue.",
                    requestId);
        }
    }

    // ============================================================
    // POST : CREATE / UPDATE / DELETE
    // ============================================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        long debut = System.currentTimeMillis();
        String requestId = initialiserTrace(request, response);

        request.setCharacterEncoding("UTF-8");
        configurerReponse(response);

        LOGGER.info("[" + requestId
                + "] POST HandlerNomProjet - URI="
                + request.getRequestURI());

        Acces acces = verifierSession(request, response, requestId);

        if (acces == null) {
            return;
        }

        if (!verifierCSRF(request)) {

            LOGGER.warning("[" + requestId
                    + "] Requête refusée : jeton CSRF invalide.");

            envoyerErreur(response, 403,
                    "Jeton de sécurité invalide ou expiré.",
                    requestId);
            return;
        }

        String action = parametre(request, "action")
                .toLowerCase();

        if (action.isBlank()) {

            envoyerErreur(response, 400,
                    "Action non spécifiée.", requestId);
            return;
        }

        LOGGER.info("[" + requestId
                + "] Action demandée : " + action);

        try {

            switch (action) {

                case "add" -> {

                    if (!acces.hasCreate(MODULE)) {
                        LOGGER.warning("[" + requestId
                                + "] Création refusée.");

                        envoyerErreur(response, 403,
                                "Vous n'avez pas le droit de créer un projet.",
                                requestId);
                        return;
                    }

                    ajouterProjet(request, response, requestId);
                }

                case "update" -> {

                    if (!acces.hasModify(MODULE)) {
                        LOGGER.warning("[" + requestId
                                + "] Modification refusée.");

                        envoyerErreur(response, 403,
                                "Vous n'avez pas le droit de modifier un projet.",
                                requestId);
                        return;
                    }

                    modifierProjet(request, response, requestId);
                }

                case "delete" -> {

                    if (!acces.hasDelete(MODULE)) {
                        LOGGER.warning("[" + requestId
                                + "] Suppression refusée.");

                        envoyerErreur(response, 403,
                                "Vous n'avez pas le droit de supprimer un projet.",
                                requestId);
                        return;
                    }

                    supprimerProjet(request, response, requestId);
                }

                default -> {

                    LOGGER.warning("[" + requestId
                            + "] Action inconnue : " + action);

                    envoyerErreur(response, 400,
                            "Action inconnue : " + action,
                            requestId);
                    return;
                }
            }

            LOGGER.info("[" + requestId
                    + "] Traitement terminé en "
                    + duree(debut) + " ms.");

        } catch (SQLException e) {

            LOGGER.log(Level.SEVERE,
                    "[" + requestId
                            + "] Erreur SQL - Action : " + action,
                    e);

            envoyerErreur(response, 500,
                    "Une erreur SQL est survenue lors de l'opération.",
                    requestId);

        } catch (RuntimeException e) {

            LOGGER.log(Level.SEVERE,
                    "[" + requestId
                            + "] Erreur inattendue - Action : " + action,
                    e);

            envoyerErreur(response, 500,
                    "Une erreur inattendue est survenue.",
                    requestId);
        }
    }

    // ============================================================
    // CREATE
    // ============================================================

    private void ajouterProjet(
            HttpServletRequest request,
            HttpServletResponse response,
            String requestId)
            throws SQLException, IOException {

        String projetId = parametre(request, "projet_id");
        String nomProjet = parametre(request, "nom_projet");
        String anneeFiscale = parametre(request, "annee_fiscale");
        String typeBudget = parametre(request, "type_budget");
        String objectifGeneral = parametre(request, "objectif_general");
        String objectifSpecifique = parametre(request, "objectif_specifique");

        // cree_par provient UNIQUEMENT de la session — jamais du client.
        HttpSession session = request.getSession(false);
        Object utilisateur = session == null
                ? null
                : session.getAttribute(SESSION_USER);
        String creePar = utilisateur == null ? "" : utilisateur.toString();

        LOGGER.info("[" + requestId
                + "] Début création projet : " + projetId
                + " (par " + creePar + ")");

        if (projetId.isBlank()
                || nomProjet.isBlank()
                || anneeFiscale.isBlank()
                || typeBudget.isBlank()) {

            envoyerErreur(response, 400,
                    "Veuillez renseigner les champs obligatoires.",
                    requestId);
            return;
        }

        try {
            Constantes.validerProjetId(projetId);
        } catch (IllegalArgumentException e) {
            envoyerErreur(response, 400, e.getMessage(), requestId);
            return;
        }

        if (!typeBudgetValide(typeBudget)) {
            envoyerErreur(response, 400,
                    "Type de budget invalide.",
                    requestId);
            return;
        }

        NomProjetData data = new NomProjetData();

        if (data.exists(projetId)) {
            LOGGER.warning("[" + requestId
                    + "] Identifiant déjà existant : " + projetId);
            envoyerErreur(response, 409,
                    "Cet identifiant de projet existe déjà.",
                    requestId);
            return;
        }

        NomProjet projet = new NomProjet();
        projet.setProjetId(projetId);
        projet.setNomProjet(nomProjet);
        projet.setCreePar(creePar);
        projet.setAnneeFiscale(anneeFiscale);
        projet.setTypeBudget(typeBudget);
        projet.setObjectifGeneral(objectifGeneral);
        projet.setObjectifSpecifique(objectifSpecifique);

        boolean success = data.save(projet);

        if (success) {
            LOGGER.info("[" + requestId + "] Création réussie : " + projetId);
            envoyerSucces(response,
                    "Projet enregistré avec succès.",
                    projetId,
                    requestId);
        } else {
            LOGGER.severe("[" + requestId
                    + "] NomProjetData.save() a retourné false.");
            envoyerErreur(response, 500,
                    "L'enregistrement du projet a échoué.",
                    requestId);
        }
    }

    private boolean typeBudgetValide(String typeBudget) {
        return Constantes.BUDGET_INITIAL.equals(typeBudget)
                || Constantes.BUDGET_RECTIFICATIF.equals(typeBudget)
                || Constantes.BUDGET_RECONDUIT.equals(typeBudget)
                || Constantes.BUDGET_RECTIFICATIF2.equals(typeBudget);
    }

    // ============================================================
    // UPDATE
    // ============================================================

    private void modifierProjet(
            HttpServletRequest request,
            HttpServletResponse response,
            String requestId)
            throws SQLException, IOException {

        String projetId = parametre(request, "projet_id");
        String nomProjet = parametre(request, "nom_projet");
        String creePar = parametre(request, "cree_par");
        String anneeFiscale = parametre(request, "annee_fiscale");
        String typeBudget = parametre(request, "type_budget");
        String objectifGeneral = parametre(request, "objectif_general");
        String objectifSpecifique = parametre(request, "objectif_specifique");

        LOGGER.info("[" + requestId
                + "] Début modification projet : " + projetId);

        if (projetId.isBlank()
                || nomProjet.isBlank()
                || anneeFiscale.isBlank()
                || typeBudget.isBlank()) {

            envoyerErreur(response, 400,
                    "Données de modification incomplètes.",
                    requestId);
            return;
        }

        if (!typeBudgetValide(typeBudget)) {
            envoyerErreur(response, 400,
                    "Type de budget invalide.",
                    requestId);
            return;
        }

        NomProjetData data = new NomProjetData();

        NomProjet existant = data.findById(projetId);
        if (existant == null) {

            LOGGER.warning("[" + requestId
                    + "] Modification impossible : projet absent "
                    + projetId);

            envoyerErreur(response, 404,
                    "Le projet à modifier est introuvable.",
                    requestId);
            return;
        }

        if (creePar.isBlank()) {
            creePar = existant.getCreePar();
        }

        NomProjet projet = new NomProjet();
        projet.setProjetId(projetId);
        projet.setNomProjet(nomProjet);
        projet.setCreePar(creePar);
        projet.setAnneeFiscale(anneeFiscale);
        projet.setTypeBudget(typeBudget);
        projet.setObjectifGeneral(objectifGeneral);
        projet.setObjectifSpecifique(objectifSpecifique);

        LOGGER.info("[" + requestId
                + "] Appel NomProjetData.update().");

        boolean success = data.update(projet);

        if (success) {

            LOGGER.info("[" + requestId
                    + "] Modification réussie : " + projetId);

            envoyerSucces(response,
                    "Projet modifié avec succès.",
                    projetId,
                    requestId);

        } else {

            LOGGER.severe("[" + requestId
                    + "] NomProjetData.update() a retourné false.");

            envoyerErreur(response, 500,
                    "La modification du projet a échoué.",
                    requestId);
        }
    }

    // ============================================================
    // DELETE
    // ============================================================

    private void supprimerProjet(
            HttpServletRequest request,
            HttpServletResponse response,
            String requestId)
            throws SQLException, IOException {

        String projetId = parametre(request, "projet_id");

        LOGGER.info("[" + requestId
                + "] Début suppression projet : " + projetId);

        if (projetId.isBlank()) {

            envoyerErreur(response, 400,
                    "Identifiant du projet manquant.",
                    requestId);
            return;
        }

        NomProjetData data = new NomProjetData();

        boolean success = data.delete(projetId);

        if (success) {

            LOGGER.info("[" + requestId
                    + "] Suppression réussie : " + projetId);

            envoyerSucces(response,
                    "Projet supprimé avec succès.",
                    projetId,
                    requestId);

        } else {

            LOGGER.warning("[" + requestId
                    + "] Suppression impossible : " + projetId);

            envoyerErreur(response, 404,
                    "Projet introuvable ou déjà supprimé.",
                    requestId);
        }
    }

    // ============================================================
    // SESSION ET AUTORISATIONS
    // ============================================================

    private Acces verifierSession(
            HttpServletRequest request,
            HttpServletResponse response,
            String requestId)
            throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {

            LOGGER.warning("[" + requestId
                    + "] Session absente.");

            envoyerErreur(response, 401,
                    "Votre session a expiré. Veuillez vous reconnecter.",
                    requestId);

            return null;
        }

        Object currentUser = session.getAttribute(SESSION_USER);
        Object currentAcces = session.getAttribute(SESSION_ACCES);

        if (currentUser == null
                || !(currentAcces instanceof Acces acces)) {

            LOGGER.warning("[" + requestId
                    + "] Session incomplète : utilisateur ou accès absent.");

            envoyerErreur(response, 401,
                    "Session invalide. Veuillez vous reconnecter.",
                    requestId);

            return null;
        }

        if (!acces.isAccesConnexion()) {

            LOGGER.warning("[" + requestId
                    + "] Accès de connexion refusé.");

            envoyerErreur(response, 403,
                    "Accès refusé.",
                    requestId);

            return null;
        }

        return acces;
    }

    // ============================================================
    // CSRF
    // ============================================================

    private boolean verifierCSRF(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        Object valeurSession = session.getAttribute(SESSION_CSRF);

        String requestToken = request.getParameter("csrfToken");

        if (!(valeurSession instanceof String sessionToken)
                || requestToken == null
                || sessionToken.isBlank()
                || requestToken.isBlank()) {

            return false;
        }

        return MessageDigest.isEqual(
                sessionToken.getBytes(StandardCharsets.UTF_8),
                requestToken.getBytes(StandardCharsets.UTF_8)
        );
    }

    private String resoudreLibelleMinistere(NomProjet projet) {
        String brut = projet.getMinistere();
        String code = null;

        if (brut != null && !brut.isBlank()) {
            String trimmed = brut.trim();
            if (Constantes.SIGLE_DEFINITIONS.containsKey(trimmed)) {
                code = trimmed;
            } else {
                String resolu = Constantes.resolveMinistereCode(trimmed);
                if (resolu != null) {
                    code = resolu;
                } else {
                    return trimmed;
                }
            }
        }

        if (code == null) {
            code = Constantes.resolveMinistereCode(projet.getProjetId());
        }

        if (code != null) {
            String libelle = Constantes.getDefinitionFromCode(code);
            if (libelle != null && !libelle.isBlank()) {
                return libelle;
            }
            return code;
        }

        return "";
    }

    private String projetToJson(NomProjet projet) {
        return "{"
                + "\"projet_id\":\"" + jsonEscape(projet.getProjetId()) + "\","
                + "\"nom_projet\":\"" + jsonEscape(projet.getNomProjet()) + "\","
                + "\"ministere\":\"" + jsonEscape(resoudreLibelleMinistere(projet)) + "\","
                + "\"cree_par\":\"" + jsonEscape(projet.getCreePar()) + "\","
                + "\"annee_fiscale\":\"" + jsonEscape(projet.getAnneeFiscale()) + "\","
                + "\"type_budget\":\"" + jsonEscape(projet.getTypeBudget()) + "\","
                + "\"objectif_general\":\"" + jsonEscape(projet.getObjectifGeneral()) + "\","
                + "\"objectif_specifique\":\"" + jsonEscape(projet.getObjectifSpecifique()) + "\","
                + "\"cout_total\":" + projet.getCoutTotal() + ","
                + "\"allocation_totale\":" + projet.getAllocationTotale()
                + "}";
    }

    private void envoyerProjet(
            HttpServletResponse response,
            NomProjet projet) throws IOException {

        envoyerJson(response, 200,
                "{\"success\":true,\"data\":"
                        + projetToJson(projet) + "}");
    }

    private void envoyerSucces(
            HttpServletResponse response,
            String message,
            String projetId,
            String requestId) throws IOException {

        String json = "{"
                + "\"success\":true,"
                + "\"message\":\"" + jsonEscape(message) + "\","
                + "\"projet_id\":\"" + jsonEscape(projetId) + "\","
                + "\"redirect\":\"" + RETOUR_UI + "\","
                + "\"retour\":\"" + RETOUR_UI + "\","
                + "\"requestId\":\"" + jsonEscape(requestId) + "\""
                + "}";

        envoyerJson(response, 200, json);
    }

    private void envoyerErreur(
            HttpServletResponse response,
            int status,
            String message,
            String requestId) throws IOException {

        String json = "{"
                + "\"success\":false,"
                + "\"error\":\"" + jsonEscape(message) + "\","
                + "\"requestId\":\"" + jsonEscape(requestId) + "\""
                + "}";

        envoyerJson(response, status, json);
    }

    private void envoyerJson(
            HttpServletResponse response,
            int status,
            String json) throws IOException {

        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(json);
    }

    // ============================================================
    // TRAÇABILITÉ
    // ============================================================

    private String initialiserTrace(
            HttpServletRequest request,
            HttpServletResponse response) {

        String requestId = UUID.randomUUID().toString();

        request.setAttribute("requestId", requestId);

        response.setHeader("X-Request-ID", requestId);

        LOGGER.info("[" + requestId + "] "
                + request.getMethod()
                + " " + request.getRequestURI()
                + " - IP=" + request.getRemoteAddr());

        return requestId;
    }

    private long duree(long debut) {
        return System.currentTimeMillis() - debut;
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================

    private String parametre(
            HttpServletRequest request,
            String nom) {

        String valeur = request.getParameter(nom);

        return valeur == null ? "" : valeur.trim();
    }

    private String jsonEscape(String value) {

        if (value == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            switch (c) {

                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");

                default -> {

                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }

        return sb.toString();
    }

    private void configurerReponse(
            HttpServletResponse response) {

        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");

        response.setHeader(
                "Cache-Control",
                "no-store, no-cache, must-revalidate"
        );

        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");
    }
}
