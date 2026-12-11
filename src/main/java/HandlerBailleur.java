import java.io.BufferedReader;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api/bailleurs")
public class HandlerBailleur extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(HandlerBailleur.class.getName());

    private static final Gson GSON = new Gson();

    private static final BailleurData bailleurData = BailleurData.getInstance();

    @Override
    public void init() throws ServletException {
        super.init();
        LOGGER.info("HandlerBailleur initialisé sur /api/bailleurs");
    }


    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        preparerReponse(response);

        try {
            String recherche = request.getParameter("q");
            String type = request.getParameter("type");

            List<Bailleurs> resultat;

            if (recherche != null && !recherche.isBlank()) {
                resultat = bailleurData.rechercherParNom(recherche);
            } else if ("LOCAL".equalsIgnoreCase(type)) {
                resultat = bailleurData.listerLocaux();
            } else if ("EXTERNE".equalsIgnoreCase(type)) {
                resultat = bailleurData.listerExternes();
            } else {
                resultat = bailleurData.listerTous();
            }

            ReponseBailleur reponse = new ReponseBailleur();

            reponse.setSucces(true);
            reponse.setMessage("Liste des bailleurs récupérée.");
            reponse.setNombre(resultat.size());
            reponse.setNombreLocaux(bailleurData.compterLocaux());
            reponse.setNombreExternes(bailleurData.compterExternes());
            reponse.setBailleurs(resultat);

            LOGGER.info("GET /api/bailleurs : "
                    + resultat.size() + " bailleur(s) retourné(s).");

            envoyerJson(response, HttpServletResponse.SC_OK, reponse);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur pendant la récupération des bailleurs.", e);

            envoyerErreur(response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de récupérer les bailleurs.");
        }
    }


   @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        preparerReponse(response);

        try {
            Bailleurs bailleur = lireBailleur(request);

            if (bailleur == null) {
                envoyerErreur(response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Les données du bailleur sont absentes ou invalides.");
                return;
            }

            if (bailleur.getSigleBailleur() == null || bailleur.getSigleBailleur().isBlank()) {
                envoyerErreur(response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Le sigle du bailleur est obligatoire.");
                return;
            }

            bailleur.setSigleBailleur(bailleur.getSigleBailleur().trim());

            boolean ajoute = bailleurData.ajouter(bailleur);

            if (!ajoute) {
                envoyerErreur(response,
                        HttpServletResponse.SC_CONFLICT,
                        "Ajout impossible. Vérifiez les informations ou le sigle du bailleur.");
                return;
            }

            ReponseBailleur reponse = new ReponseBailleur();
            reponse.setSucces(true);
            reponse.setMessage("Bailleur enregistré avec succès.");
            reponse.setBailleur(bailleur);

            LOGGER.info("POST /api/bailleurs : bailleur enregistré : "
                    + bailleur.getSigleBailleur());

            envoyerJson(response, HttpServletResponse.SC_CREATED, reponse);

        } catch (JsonSyntaxException e) {
            LOGGER.log(Level.WARNING,
                    "Format JSON invalide lors de l'ajout.", e);

            envoyerErreur(response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Le format des données JSON est invalide.");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur pendant l'enregistrement du bailleur.", e);

            envoyerErreur(response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Une erreur est survenue pendant l'enregistrement.");
        }
    }
@Override
    protected void doPut(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        preparerReponse(response);

        try {
            String ancienSigle = request.getParameter("ancienSigle");

            if (ancienSigle == null || ancienSigle.isBlank()) {
                envoyerErreur(response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Le sigle actuel du bailleur est obligatoire.");
                return;
            }

            Bailleurs nouveauBailleur = lireBailleur(request);

            if (nouveauBailleur == null) {
                envoyerErreur(response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Les nouvelles données du bailleur sont invalides.");
                return;
            }

            boolean modifie = bailleurData.modifier(
                    ancienSigle,
                    nouveauBailleur
            );

            if (!modifie) {
                envoyerErreur(response,
                        HttpServletResponse.SC_CONFLICT,
                        "Modification impossible. Vérifiez le sigle et les informations.");
                return;
            }

            LOGGER.info("PUT /api/bailleurs : bailleur modifié. Ancien sigle : "
                    + ancienSigle + ", nouveau sigle : "
                    + nouveauBailleur.getSigleBailleur());

            ReponseBailleur reponse = new ReponseBailleur();

            reponse.setSucces(true);
            reponse.setMessage("Bailleur modifié avec succès.");
            reponse.setBailleur(nouveauBailleur);

            envoyerJson(response, HttpServletResponse.SC_OK, reponse);

        } catch (JsonSyntaxException e) {
            LOGGER.log(Level.WARNING,
                    "Format JSON invalide pendant la modification.", e);

            envoyerErreur(response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Le format des données JSON est invalide.");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur pendant la modification du bailleur.", e);

            envoyerErreur(response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Une erreur est survenue pendant la modification.");
        }
    }


    @Override
    protected void doDelete(
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {

        preparerReponse(response);

        try {
            String sigle = request.getParameter("sigle");

            if (sigle == null || sigle.isBlank()) {
                envoyerErreur(response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Le sigle du bailleur est obligatoire.");
                return;
            }

            boolean supprime = bailleurData.supprimer(sigle);

            if (!supprime) {
                envoyerErreur(response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Bailleur introuvable.");
                return;
            }

            LOGGER.info("DELETE /api/bailleurs : bailleur supprimé : "
                    + sigle);

            ReponseBailleur reponse = new ReponseBailleur();

            reponse.setSucces(true);
            reponse.setMessage("Bailleur supprimé avec succès.");

            envoyerJson(response, HttpServletResponse.SC_OK, reponse);

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur pendant la suppression du bailleur.", e);
            envoyerErreur(response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Une erreur est survenue pendant la suppression.");
        }
    }

    private Bailleurs lireBailleur(HttpServletRequest request)
            throws IOException {

        StringBuilder contenu = new StringBuilder();

        try (BufferedReader reader = request.getReader()) {
            String ligne;

            while ((ligne = reader.readLine()) != null) {
                contenu.append(ligne);
            }
        }

        if (contenu.length() == 0) {
            return null;
        }

        return GSON.fromJson(contenu.toString(), Bailleurs.class);
    }

    private void preparerReponse(HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");

        response.setHeader("Cache-Control",
                "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");
    }

    private void envoyerJson(
            HttpServletResponse response,
            int statut,
            Object objet) throws IOException {

        response.setStatus(statut);
        response.getWriter().write(GSON.toJson(objet));
    }

    private void envoyerErreur(
            HttpServletResponse response,
            int statut,
            String message) throws IOException {

        Map<String, Object> reponse = new LinkedHashMap<>();

        reponse.put("succes", false);
        reponse.put("message", message);

        envoyerJson(response, statut, reponse);
    }


  
}