import java.io.BufferedReader;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/api/activites")
public class HandlerActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(HandlerActivites.class.getName());

    private static final Gson GSON =
            new GsonBuilder().serializeNulls().create();

    private ActiviteData activiteData;

    /**
     * ✅ Source de vérité pour l'existence d'un projet.
     *    Utilisée pour valider le projetId AVANT toute opération.
     */
    private NomProjetData nomProjetData;

    @Override
    public void init() throws ServletException {
        super.init();

        try {
nomProjetData = new NomProjetData();
activiteData = new ActiviteData();

            LOGGER.info(
                    "[ACTIVITES] HandlerActivites initialisé"
                    + " (avec NomProjetData partagé).");

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES] Erreur d'initialisation.",
                    e);

            throw new ServletException(
                    "Impossible d'initialiser HandlerActivites.", e);
        }
    }

    // ============================================================
    // GET
    // ============================================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        preparerReponse(response);

        try {

            if (!verifierAcces(request, response, "READ")) {
                return;
            }

            String projetId = request.getParameter("projetId");

            List<ActiviteMontant> activites;

            if (projetId == null || projetId.isBlank()) {

                LOGGER.info(
                        "[ACTIVITES][GET] Chargement de toutes les activités.");

                activites = activiteData.listerTout();
                projetId = null;

            } else {

                // ✅ Validation stricte : format + existence réelle du projet.
                projetId = validerProjetId(projetId);

                LOGGER.info(
                        "[ACTIVITES][GET] Chargement par projet : "
                        + projetId);

                activites = activiteData.listerParProjet(projetId);
            }

            if (activites == null) {
                activites = new ArrayList<>();
            }

            ReponseActivites resultat = new ReponseActivites();

            resultat.setSucces(true);
            resultat.setProjetId(projetId);
            resultat.setActivites(activites);
            resultat.setNombreActivites(activites.size());
            resultat.setMessage(
                    "Chargement réussi : "
                    + activites.size()
                    + " activité(s).");

            LOGGER.info(
                    "[ACTIVITES][GET] Chargement terminé"
                    + " | Projet : "
                    + (projetId == null ? "TOUS" : projetId)
                    + " | Nombre : " + activites.size());

            envoyerJson(response, HttpServletResponse.SC_OK, resultat);

        } catch (IllegalArgumentException e) {

            LOGGER.warning(
                    "[ACTIVITES][GET] Paramètres invalides : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage());

        } catch (IllegalStateException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][GET] Vérification impossible.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de vérifier l'existence du projet.");

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][GET] Erreur de chargement.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors du chargement des activités.");
        }
    }

    // ============================================================
    // POST : CRÉATION GROUPÉE (montants inclus)
    // ============================================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        preparerReponse(response);

        try {

            if (!verifierAcces(request, response, "CREATE")) {
                return;
            }

            verifierCsrf(request);

            RequeteActivites requete = lireCorps(request);

            if (requete == null) {
                throw new IllegalArgumentException(
                        "Les données des activités sont obligatoires.");
            }

            // ✅ Validation stricte AVANT toute insertion :
            //    format + existence réelle du projet.
            String projetId = validerProjetId(requete.getProjetId());

            List<ActiviteMontant> activites =
                    preparerActivites(requete.getActivites());

            LOGGER.info(
                    "[ACTIVITES][POST] Début de l'enregistrement"
                    + " | Projet : " + projetId
                    + " | Nombre : " + activites.size());

            boolean succes =
                    activiteData.ajouterToutes(projetId, activites);

            if (!succes) {

                LOGGER.severe(
                        "[ACTIVITES][POST] Échec de l'enregistrement"
                        + " | Projet : " + projetId);

                envoyerErreur(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Impossible d'enregistrer les activités.");

                return;
            }

            List<ActiviteMontant> enregistrees =
                    activiteData.listerParProjet(projetId);

            if (enregistrees == null) {
                enregistrees = new ArrayList<>();
            }

            ReponseActivites resultat = new ReponseActivites();

            resultat.setSucces(true);
            resultat.setProjetId(projetId);
            resultat.setActivites(enregistrees);
            resultat.setNombreActivites(enregistrees.size());
            resultat.setMessage(
                    enregistrees.size()
                    + " activité(s) enregistrée(s) avec succès.");

            LOGGER.info(
                    "[ACTIVITES][POST] Enregistrement réussi"
                    + " | Projet : " + projetId
                    + " | Nombre : " + enregistrees.size());

            envoyerJson(
                    response,
                    HttpServletResponse.SC_CREATED,
                    resultat);

        } catch (JsonSyntaxException e) {

            LOGGER.warning(
                    "[ACTIVITES][POST] JSON invalide : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Format JSON invalide.");

        } catch (IllegalArgumentException e) {

            LOGGER.warning(
                    "[ACTIVITES][POST] Requête invalide : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage());

        } catch (IllegalStateException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][POST] Vérification impossible.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de vérifier l'existence du projet.");

        } catch (SecurityException e) {

            LOGGER.warning(
                    "[ACTIVITES][POST] Sécurité : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    e.getMessage());

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][POST] Erreur d'enregistrement.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Une erreur est survenue lors de l'enregistrement.");
        }
    }

    // ============================================================
    // PUT : MODIFICATION (nom, montant optionnel)
    // ============================================================

    @Override
    protected void doPut(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        preparerReponse(response);

        try {

            if (!verifierAcces(request, response, "UPDATE")) {
                return;
            }

            verifierCsrf(request);

            RequeteModification requete =
                    GSON.fromJson(
                            lireCorpsTexte(request),
                            RequeteModification.class);

            if (requete == null || requete.getId() <= 0) {
                throw new IllegalArgumentException(
                        "Identifiant de l'activité invalide.");
            }

            if (requete.getNom() == null
                    || requete.getNom().isBlank()) {

                throw new IllegalArgumentException(
                        "Le nom de l'activité est obligatoire.");
            }

            Long nouveauMontant = requete.getMontant();

            if (nouveauMontant != null && nouveauMontant < 0) {
                throw new IllegalArgumentException(
                        "Le montant ne peut pas être négatif.");
            }

            LOGGER.info(
                    "[ACTIVITES][PUT] Reçu"
                    + " | ID : " + requete.getId()
                    + " | Nom : " + requete.getNom()
                    + " | Montant : "
                    + (nouveauMontant == null
                            ? "(absent, inchangé)"
                            : nouveauMontant));

            // ✅ rechercherParId() retourne null si l'activité n'existe pas
            //    OU si son projet_id ne correspond à aucun projet en base
            //    (grâce à ActiviteData.rechercherParId).
            ActiviteMontant activite =
                    activiteData.rechercherParId(requete.getId());

            if (activite == null) {

                LOGGER.warning(
                        "[ACTIVITES][PUT] Activité introuvable ou orpheline"
                        + " | ID : " + requete.getId());

                envoyerErreur(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Activité introuvable.");

                return;
            }

            activite.setNom(requete.getNom().trim());

            if (nouveauMontant != null) {
                activite.setMontant(nouveauMontant);
            }

            boolean modifie = activiteData.modifier(activite);

            if (!modifie) {

                envoyerErreur(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Impossible de modifier l'activité.");

                return;
            }

            ReponseActivites resultat = new ReponseActivites();

            resultat.setSucces(true);
            resultat.setProjetId(activite.getProjetId());
            resultat.setActivites(List.of(activite));
            resultat.setNombreActivites(1);
            resultat.setMessage(
                    "Activité modifiée avec succès.");

            LOGGER.info(
                    "[ACTIVITES][PUT] Activité modifiée"
                    + " | ID : " + activite.getId()
                    + " | Projet : " + activite.getProjetId()
                    + " | Montant : " + activite.getMontant());

            envoyerJson(response, HttpServletResponse.SC_OK, resultat);

        } catch (JsonSyntaxException e) {

            LOGGER.warning(
                    "[ACTIVITES][PUT] JSON invalide : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Format JSON invalide.");

        } catch (IllegalArgumentException e) {

            LOGGER.warning(
                    "[ACTIVITES][PUT] Requête invalide : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage());

        } catch (IllegalStateException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][PUT] Vérification impossible.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de vérifier l'existence du projet.");

        } catch (SecurityException e) {

            LOGGER.warning(
                    "[ACTIVITES][PUT] Sécurité : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    e.getMessage());

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][PUT] Erreur de modification.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la modification de l'activité.");
        }
    }

    // ============================================================
    // DELETE
    // ============================================================

    @Override
    protected void doDelete(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        preparerReponse(response);

        try {

            if (!verifierAcces(request, response, "DELETE")) {
                return;
            }

            verifierCsrf(request);

            String valeur = request.getParameter("id");

            if (valeur == null || valeur.isBlank()) {
                throw new IllegalArgumentException(
                        "L'identifiant de l'activité est obligatoire.");
            }

            long id;

            try {
                id = Long.parseLong(valeur.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Identifiant de l'activité invalide.");
            }

            if (id <= 0) {
                throw new IllegalArgumentException(
                        "Identifiant de l'activité invalide.");
            }

            // ✅ rechercherParId() retourne null si l'activité est orpheline.
            ActiviteMontant activite =
                    activiteData.rechercherParId(id);

            if (activite == null) {

                LOGGER.warning(
                        "[ACTIVITES][DELETE] Activité introuvable ou orpheline"
                        + " | ID : " + id);

                envoyerErreur(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Activité introuvable.");

                return;
            }

            boolean supprime = activiteData.supprimer(id);

            if (!supprime) {

                envoyerErreur(
                        response,
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Impossible de supprimer l'activité.");

                return;
            }

            ReponseActivites resultat = new ReponseActivites();

            resultat.setSucces(true);
            resultat.setProjetId(activite.getProjetId());
            resultat.setActivites(new ArrayList<>());
            resultat.setNombreActivites(0);
            resultat.setMessage(
                    "Activité supprimée avec succès.");

            LOGGER.info(
                    "[ACTIVITES][DELETE] Suppression réussie"
                    + " | ID : " + id
                    + " | Projet : " + activite.getProjetId());

            envoyerJson(response, HttpServletResponse.SC_OK, resultat);

        } catch (IllegalArgumentException e) {

            LOGGER.warning(
                    "[ACTIVITES][DELETE] Requête invalide : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage());

        } catch (IllegalStateException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][DELETE] Vérification impossible.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de vérifier l'existence du projet.");

        } catch (SecurityException e) {

            LOGGER.warning(
                    "[ACTIVITES][DELETE] Sécurité : "
                    + e.getMessage());

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    e.getMessage());

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES][DELETE] Erreur de suppression.",
                    e);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Erreur lors de la suppression de l'activité.");
        }
    }

    // ============================================================
    // PRÉPARATION DES ACTIVITÉS (montant conservé)
    // ============================================================

    private List<ActiviteMontant> preparerActivites(
            List<ActiviteMontant> activites) {

        if (activites == null || activites.isEmpty()) {
            throw new IllegalArgumentException(
                    "Le projet doit comporter au moins une activité.");
        }

        List<ActiviteMontant> resultat = new ArrayList<>();

        for (ActiviteMontant activite : activites) {

            if (activite == null
                    || activite.getNom() == null
                    || activite.getNom().isBlank()) {

                throw new IllegalArgumentException(
                        "Chaque activité doit avoir un nom.");
            }

            if (activite.getMontant() < 0) {
                throw new IllegalArgumentException(
                        "Le montant d'une activité ne peut pas être négatif.");
            }

            ActiviteMontant nouvelleActivite =
                    new ActiviteMontant();

            nouvelleActivite.setNom(activite.getNom().trim());
            nouvelleActivite.setMontant(activite.getMontant());

            resultat.add(nouvelleActivite);
        }

        return resultat;
    }

    // ============================================================
    // VALIDATION IDENTIFIANT PROJET (format + existence)
    // ============================================================

    /**
     * ✅ Valide le format (Constantes.validerProjetId)
     *    ET l'existence réelle du projet dans `nom_projet`.
     *
     * @throws IllegalArgumentException si le format est invalide
     *         ou si le projet n'existe pas en base.
     * @throws IllegalStateException si la vérification SQL échoue.
     */
    private String validerProjetId(String projetId) {

        if (projetId == null || projetId.isBlank()) {
            throw new IllegalArgumentException(
                    "L'identifiant du projet est obligatoire.");
        }

        String id = projetId.trim();

        // 1) Format strict (11 chiffres, positions 1/2/5, code ministère).
        Constantes.validerProjetId(id);

        // 2) Le projet doit exister réellement en base.
        try {
            if (!nomProjetData.exists(id)) {
                LOGGER.warning(
                        "[ACTIVITES][VALIDATION] Projet inexistant : " + id);
                throw new IllegalArgumentException(
                        "Le projet " + id
                        + " n'existe pas. Créez-le d'abord avant d'ajouter des activités.");
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[ACTIVITES][VALIDATION] Vérification impossible : " + id, e);
            throw new IllegalStateException(
                    "Vérification du projet impossible pour " + id, e);
        }

        return id;
    }

    // ============================================================
    // VÉRIFICATION DES PERMISSIONS
    // ============================================================

    private boolean verifierAcces(
            HttpServletRequest request,
            HttpServletResponse response,
            String action) throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Session expirée. Veuillez vous reconnecter.");

            return false;
        }

        User user = (User) session.getAttribute("currentUser");
        Acces acces = (Acces) session.getAttribute("currentAcces");

        if (user == null || acces == null) {

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Utilisateur non authentifié.");

            return false;
        }

        if (!acces.isAccesConnexion()) {

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Accès à l'application refusé.");

            return false;
        }

        boolean autorise;

        switch (action) {

            case "READ":
                autorise = acces.hasRead("projets");
                break;

            case "CREATE":
                autorise = acces.hasCreate("projets");
                break;

            case "UPDATE":
                autorise = acces.hasModify("projets");
                break;

            case "DELETE":
                autorise = acces.hasDelete("projets");
                break;

            default:
                autorise = false;
        }

        if (!autorise) {

            LOGGER.warning(
                    "[ACTIVITES][SECURITE] Permission refusée"
                    + " | Utilisateur : " + user
                    + " | Action : " + action);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne disposez pas des autorisations nécessaires.");

            return false;
        }

        return true;
    }

    // ============================================================
    // VÉRIFICATION CSRF
    // ============================================================

    private void verifierCsrf(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        String attendu =
                session == null
                ? null
                : (String) session.getAttribute("csrfToken");

        String recu = request.getHeader("X-CSRF-Token");

        if (attendu == null
                || recu == null
                || !java.security.MessageDigest.isEqual(
                        attendu.getBytes(
                                java.nio.charset.StandardCharsets.UTF_8),
                        recu.getBytes(
                                java.nio.charset.StandardCharsets.UTF_8))) {

            throw new SecurityException(
                    "Jeton de sécurité CSRF invalide ou absent.");
        }
    }

    // ============================================================
    // LECTURE JSON
    // ============================================================

    private RequeteActivites lireCorps(
            HttpServletRequest request) throws IOException {

        return GSON.fromJson(
                lireCorpsTexte(request),
                RequeteActivites.class);
    }

    private String lireCorpsTexte(
            HttpServletRequest request) throws IOException {

        StringBuilder contenu = new StringBuilder();

        try (BufferedReader reader = request.getReader()) {

            String ligne;

            while ((ligne = reader.readLine()) != null) {
                contenu.append(ligne);
            }
        }

        if (contenu.length() == 0) {
            throw new IllegalArgumentException(
                    "Le corps de la requête est vide.");
        }

        return contenu.toString();
    }

    // ============================================================
    // PRÉPARATION HTTP
    // ============================================================

    private void preparerReponse(
            HttpServletResponse response) {

        response.setCharacterEncoding("UTF-8");
        response.setContentType(
                "application/json;charset=UTF-8");

        response.setHeader(
                "Cache-Control",
                "no-store, no-cache, must-revalidate");

        response.setHeader("Pragma", "no-cache");

        response.setHeader(
                "X-Content-Type-Options",
                "nosniff");
    }

    // ============================================================
    // ENVOI JSON
    // ============================================================

    private void envoyerJson(
            HttpServletResponse response,
            int statut,
            Object donnees) throws IOException {

        response.setStatus(statut);
        response.getWriter().write(GSON.toJson(donnees));
        response.getWriter().flush();
    }

    // ============================================================
    // ENVOI ERREURS
    // ============================================================

    private void envoyerErreur(
            HttpServletResponse response,
            int statut,
            String message) throws IOException {

        ReponseActivites resultat = new ReponseActivites();

        resultat.setSucces(false);
        resultat.setMessage(message);
        resultat.setActivites(new ArrayList<>());
        resultat.setNombreActivites(0);

        envoyerJson(response, statut, resultat);
    }

    // ============================================================
    // REQUÊTE : CRÉATION
    // ============================================================

    public static class RequeteActivites {

        private String projetId;
        private List<ActiviteMontant> activites;

        public String getProjetId() {
            return projetId;
        }

        public void setProjetId(String projetId) {
            this.projetId = projetId;
        }

        public List<ActiviteMontant> getActivites() {
            return activites;
        }

        public void setActivites(List<ActiviteMontant> activites) {
            this.activites = activites;
        }
    }

    // ============================================================
    // REQUÊTE : MODIFICATION (nom + montant optionnel)
    // ============================================================

    public static class RequeteModification {

        private long id;
        private String nom;

        // null = montant absent de la requête → conservé tel quel
        private Long montant;

        public long getId() {
            return id;
        }

        public void setId(long id) {
            this.id = id;
        }

        public String getNom() {
            return nom;
        }

        public void setNom(String nom) {
            this.nom = nom;
        }

        public Long getMontant() {
            return montant;
        }

        public void setMontant(Long montant) {
            this.montant = montant;
        }
    }

    // ============================================================
    // RÉPONSE
    // ============================================================

    public static class ReponseActivites {

        private boolean succes;
        private String projetId;
        private List<ActiviteMontant> activites;
        private int nombreActivites;
        private String message;

        public boolean isSucces() {
            return succes;
        }

        public void setSucces(boolean succes) {
            this.succes = succes;
        }

        public String getProjetId() {
            return projetId;
        }

        public void setProjetId(String projetId) {
            this.projetId = projetId;
        }

        public List<ActiviteMontant> getActivites() {
            return activites;
        }

        public void setActivites(List<ActiviteMontant> activites) {
            this.activites = activites;
        }

        public int getNombreActivites() {
            return nombreActivites;
        }

        public void setNombreActivites(int nombreActivites) {
            this.nombreActivites = nombreActivites;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}