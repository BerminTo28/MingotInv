
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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

@WebServlet("/api/activites/montants")
public class HandlerActivitesMontant extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(HandlerActivitesMontant.class.getName());

    private static final Gson GSON =
            new GsonBuilder().serializeNulls().create();

    private static final String TABLE_NAME = "activites_projet";

    @Override
    public void init() throws ServletException {
        super.init();

        try {
            // Vérification de la disponibilité de la connexion.
            try (Connection connection =
                         DatabaseConnection.getInstance().getConnection()) {

                if (connection == null || connection.isClosed()) {
                    throw new SQLException(
                            "Connexion à la base de données indisponible.");
                }
            }

            LOGGER.info(
                    "[ACTIVITES-MONTANTS] Handler initialisé.");

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[ACTIVITES-MONTANTS] Erreur d'initialisation.",
                    e);

            throw new ServletException(
                    "Impossible d'initialiser HandlerActivitesMontant.",
                    e);
        }
    }

    // ============================================================
    // POST : ENREGISTRER LES MONTANTS DE PLUSIEURS ACTIVITÉS
    // ============================================================

 @Override
protected void doPost(
        HttpServletRequest request,
        HttpServletResponse response)
        throws ServletException, IOException {

    preparerReponse(response);

    try {
        if (!verifierPermission(request, response)) {
            return;
        }

        verifierCsrf(request);

        RequeteMontants requete =
                GSON.fromJson(lireCorps(request), RequeteMontants.class);

        if (requete == null) {
            throw new IllegalArgumentException(
                    "Les données des montants sont obligatoires.");
        }

        String projetId = validerProjetId(requete.getProjetId());

        List<LigneMontant> montants =
                validerMontants(requete.getMontants());

        LOGGER.info(
                "[ACTIVITES-MONTANTS][POST] Début de l'enregistrement"
                + " | Projet : " + projetId
                + " | Nombre : " + montants.size());

        // Enregistrement transactionnel.
        enregistrerMontants(projetId, montants);

        // Préparation de la réponse.
        ReponseMontants resultat = new ReponseMontants();

        resultat.setSucces(true);
        resultat.setProjetId(projetId);
        resultat.setNombreMontants(montants.size());
        resultat.setMontants(montants);
        resultat.setMessage(
                montants.size() + " montant(s) enregistré(s) avec succès.");
        resultat.setRedirectUrl(
                request.getContextPath() + "/ui-activites");

        LOGGER.info(
                "[ACTIVITES-MONTANTS][POST] Enregistrement réussi"
                + " | Projet : " + projetId
                + " | Nombre : " + montants.size());

        envoyerJson(
                response,
                HttpServletResponse.SC_OK,
                resultat);

    } catch (JsonSyntaxException e) {

        envoyerErreur(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                "Format JSON invalide.");

    } catch (IllegalArgumentException e) {

        LOGGER.warning(
                "[ACTIVITES-MONTANTS][POST] Requête invalide : "
                + e.getMessage());

        envoyerErreur(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                e.getMessage());

    } catch (SecurityException e) {

        LOGGER.warning(
                "[ACTIVITES-MONTANTS][POST] Accès refusé : "
                + e.getMessage());

        envoyerErreur(
                response,
                HttpServletResponse.SC_FORBIDDEN,
                e.getMessage());

    } catch (ActiviteIntrouvableException e) {

        envoyerErreur(
                response,
                HttpServletResponse.SC_NOT_FOUND,
                e.getMessage());

    } catch (SQLException e) {

        LOGGER.log(
                Level.SEVERE,
                "[ACTIVITES-MONTANTS][POST] Erreur SQL.",
                e);

        envoyerErreur(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Impossible d'enregistrer les montants des activités.");

    } catch (Exception e) {

        LOGGER.log(
                Level.SEVERE,
                "[ACTIVITES-MONTANTS][POST] Erreur inattendue.",
                e);

        envoyerErreur(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Une erreur est survenue lors de l'enregistrement.");
    }
}
  @Override
protected void doPut(
        HttpServletRequest request,
        HttpServletResponse response)
        throws ServletException, IOException {

    preparerReponse(response);

    try {
        if (!verifierPermission(request, response)) {
            return;
        }

        verifierCsrf(request);

        RequeteMontant requete =
                GSON.fromJson(lireCorps(request), RequeteMontant.class);

        if (requete == null) {
            throw new IllegalArgumentException(
                    "Les données du montant sont obligatoires.");
        }

        if (requete.getId() <= 0) {
            throw new IllegalArgumentException(
                    "Identifiant de l'activité invalide.");
        }

        String projetId = validerProjetId(requete.getProjetId());

        validerMontant(requete.getMontant());

        LigneMontant ligne = new LigneMontant();
        ligne.setId(requete.getId());
        ligne.setMontant(requete.getMontant());

        // Modification transactionnelle.
        enregistrerMontants(projetId, List.of(ligne));

        ReponseMontants resultat = new ReponseMontants();

        resultat.setSucces(true);
        resultat.setProjetId(projetId);
        resultat.setNombreMontants(1);
        resultat.setMontants(List.of(ligne));
        resultat.setMessage(
                "Montant de l'activité modifié avec succès.");
        resultat.setRedirectUrl(
                request.getContextPath() + "/ui-activites");

        LOGGER.info(
                "[ACTIVITES-MONTANTS][PUT] Montant modifié"
                + " | Projet : " + projetId
                + " | Activité : " + requete.getId()
                + " | Montant : " + requete.getMontant());

        envoyerJson(
                response,
                HttpServletResponse.SC_OK,
                resultat);

    } catch (JsonSyntaxException e) {

        envoyerErreur(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                "Format JSON invalide.");

    } catch (IllegalArgumentException e) {

        envoyerErreur(
                response,
                HttpServletResponse.SC_BAD_REQUEST,
                e.getMessage());

    } catch (SecurityException e) {

        envoyerErreur(
                response,
                HttpServletResponse.SC_FORBIDDEN,
                e.getMessage());

    } catch (ActiviteIntrouvableException e) {

        envoyerErreur(
                response,
                HttpServletResponse.SC_NOT_FOUND,
                e.getMessage());

    } catch (SQLException e) {

        LOGGER.log(
                Level.SEVERE,
                "[ACTIVITES-MONTANTS][PUT] Erreur SQL.",
                e);

        envoyerErreur(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Impossible de modifier le montant.");

    } catch (Exception e) {

        LOGGER.log(
                Level.SEVERE,
                "[ACTIVITES-MONTANTS][PUT] Erreur inattendue.",
                e);

        envoyerErreur(
                response,
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "Erreur lors de la modification du montant.");
    }
}
    private void enregistrerMontants(
            String projetId,
            List<LigneMontant> montants) throws SQLException {

        String sqlVerification =
                "SELECT id FROM " + TABLE_NAME
                + " WHERE id = ? AND projet_id = ? FOR UPDATE";

        String sqlModification =
                "UPDATE " + TABLE_NAME
                + " SET montant = ? "
                + "WHERE id = ? AND projet_id = ?";

        try (Connection connection =
                     DatabaseConnection.getInstance().getConnection()) {

            boolean ancienAutoCommit = connection.getAutoCommit();

            try {

                connection.setAutoCommit(false);

                try (PreparedStatement verification =
                             connection.prepareStatement(sqlVerification);
                     PreparedStatement modification =
                             connection.prepareStatement(sqlModification)) {

                    for (LigneMontant ligne : montants) {

                        // Vérifier que l'activité appartient au projet.
                        verification.setLong(1, ligne.getId());
                        verification.setString(2, projetId);

                        boolean existe;

                        try (ResultSet rs = verification.executeQuery()) {
                            existe = rs.next();
                        }

                        if (!existe) {
                            throw new ActiviteIntrouvableException(
                                    "L'activité " + ligne.getId()
                                    + " n'existe pas dans le projet "
                                    + projetId + ".");
                        }

                        // Enregistrer le montant de l'activité.
                        modification.setLong(
                                1, ligne.getMontant());

                        modification.setLong(
                                2, ligne.getId());

                        modification.setString(
                                3, projetId);

                        int lignesModifiees =
                                modification.executeUpdate();

                        if (lignesModifiees == 0) {

                            /*
                             * Une valeur identique peut produire zéro
                             * ligne modifiée selon la configuration JDBC.
                             * L'existence a déjà été vérifiée.
                             */
                            LOGGER.info(
                                    "[ACTIVITES-MONTANTS] Montant inchangé"
                                    + " | Activité : " + ligne.getId());
                        }

                        LOGGER.info(
                                "[ACTIVITES-MONTANTS] Montant traité"
                                + " | Projet : " + projetId
                                + " | Activité : " + ligne.getId()
                                + " | Montant : " + ligne.getMontant());
                    }
                }

                connection.commit();

                LOGGER.info(
                        "[ACTIVITES-MONTANTS] Transaction validée"
                        + " | Projet : " + projetId
                        + " | Nombre : " + montants.size());

            } catch (SQLException | RuntimeException e) {

                try {
                    connection.rollback();

                    LOGGER.warning(
                            "[ACTIVITES-MONTANTS] Transaction annulée"
                            + " | Projet : " + projetId);

                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                throw e;

            } finally {

                try {
                    connection.setAutoCommit(ancienAutoCommit);

                } catch (SQLException e) {

                    LOGGER.log(
                            Level.WARNING,
                            "[ACTIVITES-MONTANTS] Impossible de restaurer "
                            + "autoCommit.",
                            e);
                }
            }
        }
    }

    // ============================================================
    // VALIDATION DE LA LISTE DES MONTANTS
    // ============================================================

    private List<LigneMontant> validerMontants(
            List<LigneMontant> montants) {

        if (montants == null || montants.isEmpty()) {
            throw new IllegalArgumentException(
                    "Au moins un montant doit être fourni.");
        }

        List<LigneMontant> resultat = new ArrayList<>();
        Set<Long> identifiants = new HashSet<>();

        for (LigneMontant ligne : montants) {

            if (ligne == null) {
                throw new IllegalArgumentException(
                        "Une ligne de montant est invalide.");
            }

            if (ligne.getId() <= 0) {
                throw new IllegalArgumentException(
                        "Identifiant d'activité invalide.");
            }

            validerMontant(ligne.getMontant());

            if (!identifiants.add(ligne.getId())) {
                throw new IllegalArgumentException(
                        "L'activité " + ligne.getId()
                        + " apparaît plusieurs fois dans la requête.");
            }

            LigneMontant nouvelleLigne = new LigneMontant();
            nouvelleLigne.setId(ligne.getId());
            nouvelleLigne.setMontant(ligne.getMontant());

            resultat.add(nouvelleLigne);
        }

        return resultat;
    }

    // ============================================================
    // VALIDATION D'UN MONTANT
    // ============================================================

    private void validerMontant(long montant) {

        if (montant < 0) {
            throw new IllegalArgumentException(
                    "Le montant ne peut pas être négatif.");
        }
    }

    // ============================================================
    // VALIDATION IDENTIFIANT PROJET
    // ============================================================

    private String validerProjetId(String projetId) {

        if (projetId == null || projetId.isBlank()) {
            throw new IllegalArgumentException(
                    "L'identifiant du projet est obligatoire.");
        }

        String id = projetId.trim();

        Constantes.validerProjetId(id);

        return id;
    }

    // ============================================================
    // VÉRIFICATION DES PERMISSIONS
    // ============================================================

    private boolean verifierPermission(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Session expirée. Veuillez vous reconnecter.");

            return false;
        }

        User user =
                (User) session.getAttribute("currentUser");

        Acces acces =
                (Acces) session.getAttribute("currentAcces");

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

        /*
         * L'attribution d'un montant est une opération de modification
         * sur le module Projets.
         */
        if (!acces.hasModify("projets")) {

            LOGGER.warning(
                    "[ACTIVITES-MONTANTS][SECURITE] Modification refusée"
                    + " | Utilisateur : " + user);

            envoyerErreur(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "Vous ne disposez pas des droits nécessaires "
                    + "pour gérer les montants des activités.");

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
                || !MessageDigest.isEqual(
                        attendu.getBytes(StandardCharsets.UTF_8),
                        recu.getBytes(StandardCharsets.UTF_8))) {

            throw new SecurityException(
                    "Jeton CSRF invalide ou absent.");
        }
    }

    // ============================================================
    // LECTURE DU CORPS JSON
    // ============================================================

    private String lireCorps(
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
    // PRÉPARATION DE LA RÉPONSE HTTP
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

        response.getWriter().write(
                GSON.toJson(donnees));

        response.getWriter().flush();
    }

    // ============================================================
    // ENVOI ERREURS
    // ============================================================

    private void envoyerErreur(
            HttpServletResponse response,
            int statut,
            String message) throws IOException {

        ReponseMontants resultat = new ReponseMontants();

        resultat.setSucces(false);
        resultat.setMessage(message);
        resultat.setMontants(new ArrayList<>());
        resultat.setNombreMontants(0);

        envoyerJson(response, statut, resultat);
    }

    // ============================================================
    // EXCEPTION : ACTIVITÉ INTROUVABLE
    // ============================================================

    private static class ActiviteIntrouvableException
            extends RuntimeException {

        private static final long serialVersionUID = 1L;

        public ActiviteIntrouvableException(String message) {
            super(message);
        }
    }

    // ============================================================
    // REQUÊTE : ENREGISTREMENT GROUPÉ
    // ============================================================

    public static class RequeteMontants {

        private String projetId;
        private List<LigneMontant> montants;

        public String getProjetId() {
            return projetId;
        }

        public void setProjetId(String projetId) {
            this.projetId = projetId;
        }

        public List<LigneMontant> getMontants() {
            return montants;
        }

        public void setMontants(List<LigneMontant> montants) {
            this.montants = montants;
        }
    }

    // ============================================================
    // REQUÊTE : MODIFICATION INDIVIDUELLE
    // ============================================================

    public static class RequeteMontant {

        private long id;
        private String projetId;
        private long montant;

        public long getId() {
            return id;
        }

        public void setId(long id) {
            this.id = id;
        }

        public String getProjetId() {
            return projetId;
        }

        public void setProjetId(String projetId) {
            this.projetId = projetId;
        }

        public long getMontant() {
            return montant;
        }

        public void setMontant(long montant) {
            this.montant = montant;
        }
    }

    // ============================================================
    // LIGNE DE MONTANT
    // ============================================================

    public static class LigneMontant {

        private long id;
        private long montant;

        public long getId() {
            return id;
        }

        public void setId(long id) {
            this.id = id;
        }

        public long getMontant() {
            return montant;
        }

        public void setMontant(long montant) {
            this.montant = montant;
        }
    }

   public static class ReponseMontants {

    private boolean succes;
    private String projetId;
    private int nombreMontants;
    private List<LigneMontant> montants;
    private String message;
    private String redirectUrl;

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

    public int getNombreMontants() {
        return nombreMontants;
    }

    public void setNombreMontants(int nombreMontants) {
        this.nombreMontants = nombreMontants;
    }

    public List<LigneMontant> getMontants() {
        return montants;
    }

    public void setMontants(List<LigneMontant> montants) {
        this.montants = montants;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getRedirectUrl() {
        return redirectUrl;
    }

    public void setRedirectUrl(String redirectUrl) {
        this.redirectUrl = redirectUrl;
    }
}
}
