import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class HandlerInvestissement extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final int MAX_LIGNES = 100;
    private static final Logger LOGGER =
            Logger.getLogger(HandlerInvestissement.class.getName());

    private static final String MODULE        = "investissements";
    private static final String SESS_USER     = "currentUser";
    private static final String SESS_ACCES    = "currentAcces";
    private static final String SESS_CSRF     = "csrfToken";
    private static final String SESS_ATTEMPTS = "handlerInvestissementAttempts";

    private static final int  MAX_ATTEMPTS      = 20;
    private static final long ATTEMPTS_RESET_MS = 5 * 60_000L;

    private static final String PAGE_LISTE = "/ui-investissements";
    private static final String PAGE_LOGIN = "/login";

    private static final Set<String> ACTIONS =
            Set.of("add", "update", "delete");

    private static final int  MAX_EXERCICE_LEN        = 20;
    private static final int  MAX_DEPARTEMENT_LEN     = 100;
    private static final int  MAX_PROJET_ID_LEN       = 20;
    private static final int  MAX_LIBELLE_LEN         = 500;
    private static final int  MAX_PROJET_NOM_YEAR_LEN = 500;
    private static final int  MAX_GRAND_CHANTIER_LEN  = 255;
    private static final int  MAX_DUREE_LEN           = 100;
    private static final int  MAX_BAILLEUR_LEN        = 255;
    private static final int  MAX_ACTIVITE_LEN        = 500;
    private static final long MAX_MONTANT             = 999_999_999_999_999L;

    private static final Pattern PROJET_ID_PATTERN =
            Pattern.compile("^[0-9A-Za-z\\-_]{1,20}$");

    private final InvestissementService projetService =
            new InvestissementService();

    private final ActiviteData activiteData = new ActiviteData();

    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ HandlerInvestissement initialisé");
    }

    @Override
    protected void doOptions(HttpServletRequest request,
                             HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_NO_CONTENT);
    }

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {
        appliquerHeadersSecurite(response);
        String destination = request.getContextPath()
                + "/ui-form-investissement";
        LOGGER.info("Redirection vers le formulaire : " + destination);
        response.sendRedirect(response.encodeRedirectURL(destination));
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("doPost() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");

            appliquerHeadersSecurite(response);

            AuthContext auth = requireAuth(request, response);
            if (auth == null) return;

            if (!validerCsrf(request)) {
                LOGGER.warning("CSRF invalide");
                incrementerEchec(request.getSession(false));
                redirectFail(request, response,
                        "Jeton CSRF invalide ou manquant");
                return;
            }

            HttpSession session = request.getSession(false);
            if (estBloqueTemporairement(session)) {
                redirectFail(request, response,
                        "Trop de tentatives. Réessayez dans 5 minutes.");
                return;
            }

            if (!auth.acces.isAccesConnexion()
                    || !auth.acces.hasRead(MODULE)) {
                redirectFail(request, response, "Accès refusé");
                return;
            }

            String action = safeParam(
                    request.getParameter("action"), 16);

            if (action == null || !ACTIONS.contains(action)) {
                redirectFail(request, response, "Action invalide");
                return;
            }

            LOGGER.info("Action = " + action);

            switch (action) {
                case "add"    -> handleAdd(request, response, auth);
                case "update" -> handleUpdate(request, response, auth);
                case "delete" -> handleDelete(request, response, auth);
                default       -> redirectFail(request, response, "Action invalide");
            }

            LOGGER.info("doPost() END");

        } catch (IllegalArgumentException e) {
            LOGGER.warning("Données rejetées : " + e.getMessage());
            redirectFail(request, response, safeMessage(e.getMessage()));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur inattendue dans HandlerInvestissement", e);
            redirectFail(request, response,
                    "Une erreur technique est survenue. Réessayez.");
        }
    }

    private void handleAdd(HttpServletRequest request,
                           HttpServletResponse response,
                           AuthContext auth) throws IOException {

        LOGGER.info("handleAdd() | user=" + auth.userEmail());

        if (!auth.acces.hasCreate(MODULE)) {
            LOGGER.warning("handleAdd() | user=" + auth.userEmail()
                    + " | Droit de création refusé");
            redirectFail(request, response, "Droit de création requis");
            return;
        }

        Investissement nouveau;
        try {
            nouveau = extractProjetAndValidate(request, -1, auth.userEmail());
            LOGGER.info("handleAdd() | user=" + auth.userEmail()
                    + " | projetId=" + nouveau.getProjetId()
                    + " | exercice=" + nouveau.getExerciceFiscal()
                    + " | bailleurs="
                    + (nouveau.getBailleursMontants() == null
                        ? 0 : nouveau.getBailleursMontants().size())
                    + " | ttAllocations=" + nouveau.getTtAllocations()
                    + " | coutAnnuel=" + nouveau.getCoutAnnuel()
                    + " | validation OK");

        } catch (IllegalArgumentException e) {
            LOGGER.warning("handleAdd() | user=" + auth.userEmail()
                    + " | VALIDATION REFUSÉE : " + e.getMessage());
            incrementerEchec(request.getSession(false));
            redirectFail(request, response, e.getMessage());
            return;

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "handleAdd() | user="
                    + auth.userEmail()
                    + " | Erreur dans extractProjetAndValidate", t);
            incrementerEchec(request.getSession(false));
            redirectFail(request, response, "Données invalides");
            return;
        }

        executerAction(request, response,
                () -> projetService.enregistrer(nouveau),
                "Projet ajouté avec succès",
                "Échec de l'insertion");
    }

    private void handleUpdate(HttpServletRequest request,
                              HttpServletResponse response,
                              AuthContext auth) throws IOException {

        int id = parseIdSafe(request.getParameter("id"));
        LOGGER.info("handleUpdate() | user=" + auth.userEmail()
                + " | id=" + id);

        if (!auth.acces.hasModify(MODULE)) {
            LOGGER.warning("handleUpdate() | user=" + auth.userEmail()
                    + " | id=" + id + " | Droit de modification refusé");
            redirectFail(request, response, "Droit de modification requis");
            return;
        }

        if (id <= 0) {
            LOGGER.warning("handleUpdate() | user=" + auth.userEmail()
                    + " | ID invalide : " + request.getParameter("id"));
            redirectFail(request, response, "ID invalide");
            return;
        }

        Investissement projetModifie;
        try {
            projetModifie = extractProjetAndValidate(
                    request, id, auth.userEmail());
            projetModifie.setId(id);

            LOGGER.info("handleUpdate() | user=" + auth.userEmail()
                    + " | id=" + id
                    + " | projetId=" + projetModifie.getProjetId()
                    + " | exercice=" + projetModifie.getExerciceFiscal()
                    + " | bailleurs="
                    + (projetModifie.getBailleursMontants() == null
                        ? 0 : projetModifie.getBailleursMontants().size())
                    + " | ttAllocations=" + projetModifie.getTtAllocations()
                    + " | coutAnnuel=" + projetModifie.getCoutAnnuel()
                    + " | validation OK");

        } catch (IllegalArgumentException e) {
            LOGGER.warning("handleUpdate() | user=" + auth.userEmail()
                    + " | id=" + id
                    + " | VALIDATION REFUSÉE : " + e.getMessage());
            incrementerEchec(request.getSession(false));
            redirectFail(request, response, e.getMessage());
            return;

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "handleUpdate() | user="
                    + auth.userEmail() + " | id=" + id
                    + " | Erreur dans extractProjetAndValidate", t);
            incrementerEchec(request.getSession(false));
            redirectFail(request, response, "Données invalides");
            return;
        }

        executerAction(request, response,
                () -> projetService.enregistrer(projetModifie),
                "Projet modifié avec succès",
                "Échec de la mise à jour");
    }

    private void handleDelete(HttpServletRequest request,
                              HttpServletResponse response,
                              AuthContext auth) throws IOException {

        int id = parseIdSafe(request.getParameter("id"));
        LOGGER.info("handleDelete() | user=" + auth.userEmail()
                + " | id=" + id);

        if (!auth.acces.hasDelete(MODULE)) {
            LOGGER.warning("handleDelete() | user=" + auth.userEmail()
                    + " | id=" + id + " | Droit de suppression refusé");
            redirectFail(request, response, "Droit de suppression requis");
            return;
        }

        if (id <= 0) {
            LOGGER.warning("handleDelete() | user=" + auth.userEmail()
                    + " | ID invalide : " + request.getParameter("id"));
            redirectFail(request, response, "ID invalide");
            return;
        }

        executerAction(request, response,
                () -> projetService.supprimer(id),
                "Projet supprimé avec succès",
                "Échec de la suppression");
    }

    @FunctionalInterface
    private interface ActionMetier {
        boolean executer() throws Exception;
    }

    private void executerAction(HttpServletRequest request,
                                HttpServletResponse response,
                                ActionMetier action,
                                String messageSucces,
                                String messageEchec) throws IOException {

        HttpSession session = request.getSession(false);
        String actionParam  = request.getParameter("action");
        String idParam      = request.getParameter("id");
        String projetIdParam = request.getParameter("projetId");
        String userEmail    = null;

        if (session != null) {
            Object u = session.getAttribute(SESS_USER);
            if (u instanceof User usr) userEmail = usr.getEmail();
        }

        LOGGER.info(String.format(
                Locale.ROOT,
                "ACTION=%s | id=%s | projetId=%s | user=%s | début",
                actionParam, idParam, projetIdParam, userEmail));

        boolean success;
        try {
            success = action.executer();

        } catch (IllegalArgumentException e) {
            LOGGER.warning(String.format(
                    Locale.ROOT,
                    "ACTION=%s | id=%s | projetId=%s | user=%s | "
                    + "VALIDATION REFUSÉE : %s",
                    actionParam, idParam, projetIdParam, userEmail,
                    e.getMessage()));

            incrementerEchec(session);
            redirectFail(request, response, safeMessage(e.getMessage()));
            return;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, String.format(
                    Locale.ROOT,
                    "ACTION=%s | id=%s | projetId=%s | user=%s | "
                    + "ERREUR SQL",
                    actionParam, idParam, projetIdParam, userEmail), e);

            incrementerEchec(session);
            redirectFail(request, response,
                    "Erreur base de données lors du traitement.");
            return;

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, String.format(
                    Locale.ROOT,
                    "ACTION=%s | id=%s | projetId=%s | user=%s | "
                    + "ERREUR MÉTIER",
                    actionParam, idParam, projetIdParam, userEmail), t);

            incrementerEchec(session);
            redirectFail(request, response,
                    messageEchec + " : " + safeMessage(t.getMessage()));
            return;
        }

        if (success) {
            resetAttempts(session);
            LOGGER.info(String.format(
                    Locale.ROOT,
                    "ACTION=%s | id=%s | projetId=%s | user=%s | SUCCÈS",
                    actionParam, idParam, projetIdParam, userEmail));
            redirectSuccess(request, response, messageSucces);

        } else {
            incrementerEchec(session);
            LOGGER.warning(String.format(
                    Locale.ROOT,
                    "ACTION=%s | id=%s | projetId=%s | user=%s | "
                    + "ÉCHEC (service a retourné false)",
                    actionParam, idParam, projetIdParam, userEmail));
            redirectFail(request, response, messageEchec);
        }
    }

    private Investissement extractProjetAndValidate(HttpServletRequest request,
                                                int currentId,
                                                String userEmail) {

        Investissement p = new Investissement();

        // 1. Exercice Fiscal
        String exercice = sanitizeInput(
                request.getParameter("exerciceFiscal"), MAX_EXERCICE_LEN);
        if (exercice == null) {
            throw logEtLance("exerciceFiscal manquant", currentId, userEmail);
        }
        p.setExerciceFiscal(exercice);

        // 2. Projet ID
        String projetId = sanitizeInput(
                request.getParameter("projetId"), MAX_PROJET_ID_LEN);
        if (projetId == null) {
            throw logEtLance("projetId manquant", currentId, userEmail);
        }
        if (!PROJET_ID_PATTERN.matcher(projetId).matches()) {
            throw logEtLance("projetId invalide : " + projetId,
                    currentId, userEmail);
        }
        p.setProjetId(projetId);

        // 3. Bailleurs
        List<BailleurMontant> bailleurs =
                extraireBailleursMontants(request);
        if (bailleurs.isEmpty()) {
            throw logEtLance("aucun bailleur fourni", currentId, userEmail);
        }
        p.setBailleursMontants(bailleurs);

        // 4. Alinéa principal
        if (p.getBailleursMontants() == null
                || p.getBailleursMontants().isEmpty()) {
            throw logEtLance(
                    "Aucune ligne de financement disponible.",
                    currentId,
                    userEmail);
        }

        int alinea = p.getBailleursMontants()
                .get(0)
                .getAlineaNum();

        if (alinea < 100 || alinea > 999) {
            throw logEtLance(
                    "L'alinéa de la première ligne doit être compris entre 100 et 999.",
                    currentId,
                    userEmail);
        }

        p.setAlineaId(alinea);

        // 5. Grand Chantier
        String gc = sanitizeInput(
                request.getParameter("grandChantier"), MAX_GRAND_CHANTIER_LEN);
        if (gc != null && !Constantes.CHANTIERS.containsValue(gc)) {
            throw logEtLance("grandChantier invalide : " + gc,
                    currentId, userEmail);
        }
        p.setGrandChantier(gc == null ? "" : gc);

        // 6. Département
        String departement = sanitizeInput(
                request.getParameter("departement"), MAX_DEPARTEMENT_LEN);
        if (departement == null) {
            throw logEtLance("departement manquant", currentId, userEmail);
        }
        if (Constantes.DEPARTEMENTS != null
                && !Constantes.DEPARTEMENTS.isEmpty()
                && !Constantes.DEPARTEMENTS.containsKey(departement)) {
            throw logEtLance("departement invalide : " + departement,
                    currentId, userEmail);
        }
        p.setDepartement(departement);

        // 7. Champs dérivés
        recalculerChampsDerives(p);

        // 8. Libellé
        String libelle = sanitizeInput(
                request.getParameter("libelle"), MAX_LIBELLE_LEN);
        if (libelle == null) {
            throw logEtLance("libelle manquant", currentId, userEmail);
        }
        p.setLibelle(libelle);

        // 8b. Projet Nom Year (saisi par l'utilisateur)
        String projetNomYear = sanitizeInput(
                request.getParameter("projetNomYear"), MAX_PROJET_NOM_YEAR_LEN);
        if (projetNomYear == null) {
            throw logEtLance("projetNomYear manquant", currentId, userEmail);
        }
        p.setProjetNomYear(projetNomYear);

        // 9. Durée
        String duree = sanitizeInput(
                request.getParameter("dureeProjet"), MAX_DUREE_LEN);
        p.setDureeProjet(duree == null ? "" : duree);

        // 10. Total Allocations
        long alloc = parseMontantStrict(request.getParameter("ttAllocations"));
        p.setTtAllocations(alloc);

        long sommeBailleurs = bailleurs.stream()
                .mapToLong(BailleurMontant::getMontant)
                .sum();
        if (sommeBailleurs != alloc) {
            throw logEtLance(String.format(Locale.ROOT,
                    "somme bailleurs (%d) != ttAllocations (%d)",
                    sommeBailleurs, alloc), currentId, userEmail);
        }

        // 11. Coût Annuel
        long coutAnnuel = parseMontantStrict(
                request.getParameter("coutAnnuel"));
        p.setCoutAnnuel(coutAnnuel);

        // 12. Auteur
        p.setImportedBy(userEmail == null ? "" : userEmail);

        // 13. Validations contre activités
        validerContreActivites(p, currentId);

        return p;
    }

    private IllegalArgumentException logEtLance(String raison,
                                                int currentId,
                                                String userEmail) {
        String msg = String.format(Locale.ROOT,
                "VALIDATION | id=%d | user=%s | raison=%s",
                currentId, userEmail, raison);
        LOGGER.warning(msg);
        return new IllegalArgumentException(raison);
    }

    private List<BailleurMontant> extraireBailleursMontants(
            HttpServletRequest request) {

        List<BailleurMontant> resultat = new ArrayList<>();
        Set<String> dejaVus = new HashSet<>();

        for (int i = 0; i < MAX_LIGNES; i++) {
            if (request.getParameter("bailleur_" + i) == null) break;

            int n = i + 1;
            String sigle = sanitizeInput(
                    request.getParameter("bailleur_" + i), MAX_BAILLEUR_LEN);
            String activite = sanitizeInput(
                    request.getParameter("activite_" + i), MAX_ACTIVITE_LEN);
            String alineaParam =
                    request.getParameter("alineaNum_" + i);

            if (alineaParam == null || alineaParam.isBlank()) {
                throw new IllegalArgumentException(
                        "Ligne " + n + " : l'alinéa est obligatoire.");
            }

            int alinea;

            try {
                alinea = Integer.parseInt(alineaParam.trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Ligne " + n + " : l'alinéa doit être un nombre entier.");
            }

            long montant = parseMontantStrict(
                    request.getParameter("montant_" + i));

            if (sigle == null) {
                LOGGER.warning("Ligne " + n + " : bailleur manquant");
                throw new IllegalArgumentException(
                        "Ligne " + n + " : le bailleur est obligatoire.");
            }
            if (activite == null) {
                LOGGER.warning("Ligne " + n + " : activité manquante");
                throw new IllegalArgumentException(
                        "Ligne " + n + " : l'activité est obligatoire.");
            }
            if (alinea < 100 || alinea > 999) {
                LOGGER.warning("Ligne " + n + " : alinéa hors plage ("
                        + alinea + ")");
                throw new IllegalArgumentException(
                        "Ligne " + n
                        + " : l'alinéa doit être compris entre 100 et 999.");
            }
            if (montant <= 0) {
                LOGGER.warning("Ligne " + n + " : montant <= 0 ("
                        + montant + ")");
                throw new IllegalArgumentException(
                        "Ligne " + n + " : le montant doit être > 0.");
            }

            String cle = alinea + "|"
                    + activite.toLowerCase(Locale.ROOT) + "|"
                    + sigle.toLowerCase(Locale.ROOT);
            if (!dejaVus.add(cle)) {
                LOGGER.warning("Ligne " + n
                        + " : doublon alinéa/activité/bailleur (" + cle + ")");
                throw new IllegalArgumentException(
                        "Ligne " + n
                        + " : combinaison alinéa/activité/bailleur en double.");
            }

            BailleurMontant bm = new BailleurMontant(sigle, montant);
            bm.setAlineaNum(alinea);
            bm.setActivite(activite);
            resultat.add(bm);
        }

        if (request.getParameter("bailleur_" + MAX_LIGNES) != null) {
            LOGGER.warning("Trop de lignes : > " + MAX_LIGNES);
            throw new IllegalArgumentException(
                    "Trop de lignes (maximum " + MAX_LIGNES + ").");
        }
        LOGGER.info("extraireBailleursMontants() : " + resultat.size()
                + " ligne(s) valide(s)");
        return resultat;
    }

    private void validerContreActivites(Investissement p, int currentId) {

        final String projetId = p.getProjetId();
        final long alloc = p.getTtAllocations();

        Constantes.validerProjetId(projetId);

        if (alloc < 0 || alloc > MAX_MONTANT) {
            throw logEtLance("montant d'allocation invalide : " + alloc,
                    currentId, p.getImportedBy());
        }

        List<ActiviteMontant> activitesProjet =
                activiteData.listerParProjet(projetId);

        if (activitesProjet == null || activitesProjet.isEmpty()) {
            throw logEtLance("aucune activité enregistrée pour projetId="
                    + projetId, currentId, p.getImportedBy());
        }

        Map<String, ActiviteMontant> parNom = new LinkedHashMap<>();
        for (ActiviteMontant a : activitesProjet) {
            if (a != null && a.getNom() != null && !a.getNom().isBlank()) {
                parNom.putIfAbsent(
                        a.getNom().trim().toLowerCase(Locale.ROOT), a);
            }
        }

        Map<String, Long> demande = new LinkedHashMap<>();
        for (BailleurMontant bm : p.getBailleursMontants()) {
            String cle = bm.getActivite().trim().toLowerCase(Locale.ROOT);
            ActiviteMontant act = parNom.get(cle);
            if (act == null) {
                throw logEtLance("activité '" + bm.getActivite()
                        + "' inconnue pour projetId=" + projetId,
                        currentId, p.getImportedBy());
            }
            bm.setActivite(act.getNom().trim());
            demande.merge(cle, bm.getMontant(), Long::sum);
        }
        p.setActivite(p.getBailleursMontants().get(0).getActivite());

        long coutTotalProjet = activiteData.calculerMontantTotal(projetId);
        long existantProjet =
                projetService.calculerSommeAllocationsParProjet(
                        projetId, currentId);

        long nouvelleSommeProjet;
        try {
            nouvelleSommeProjet = Math.addExact(existantProjet, alloc);
        } catch (ArithmeticException e) {
            throw logEtLance("dépassement numérique allocations projet",
                    currentId, p.getImportedBy());
        }

        LOGGER.info(String.format(Locale.ROOT,
                "validerContreActivites() | projetId=%s | id=%d | "
                + "coutTotalProjet=%d | existant=%d | nouvelle=%d",
                projetId, currentId, coutTotalProjet,
                existantProjet, nouvelleSommeProjet));

        if (coutTotalProjet > 0 && nouvelleSommeProjet > coutTotalProjet) {
            throw logEtLance(String.format(Locale.ROOT,
                    "allocations projet (%d) > coût total (%d)",
                    nouvelleSommeProjet, coutTotalProjet),
                    currentId, p.getImportedBy());
        }

        for (Map.Entry<String, Long> e : demande.entrySet()) {
            ActiviteMontant act = parNom.get(e.getKey());
            String nom = act.getNom().trim();

            long existant = projetService
                    .calculerSommeAllocationsParProjetEtActivite(
                            projetId, nom, currentId);

            long nouvelle;
            try {
                nouvelle = Math.addExact(existant, e.getValue());
            } catch (ArithmeticException ex) {
                throw logEtLance(
                        "dépassement numérique activité '" + nom + "'",
                        currentId, p.getImportedBy());
            }

            if (act.getMontant() > 0 && nouvelle > act.getMontant()) {
                throw logEtLance(String.format(Locale.ROOT,
                        "activité '%s' : allocations (%d) > prévu (%d)",
                        nom, nouvelle, act.getMontant()),
                        currentId, p.getImportedBy());
            }
        }
    }

    private record AuthContext(String userEmail, Acces acces) {}

    private AuthContext requireAuth(HttpServletRequest request,
                                    HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            safeRedirect(request, response,
                    PAGE_LOGIN + "?error=" + encode("Session expirée"));
            return null;
        }

        User user = (User) session.getAttribute(SESS_USER);
        if (user == null || user.getEmail() == null
                || user.getEmail().isBlank()) {
            safeRedirect(request, response,
                    PAGE_LOGIN + "?error=" + encode("Session expirée"));
            return null;
        }

        Acces acces = (Acces) session.getAttribute(SESS_ACCES);
        if (acces == null) {
            try (AccesData accesData = new AccesData()) {
                acces = accesData.read(user.getEmail());
                if (acces != null) {
                    session.setAttribute(SESS_ACCES, acces);
                }
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE,
                        "Erreur chargement permissions", e);
            }
        }
        if (acces == null) {
            safeRedirect(request, response,
                    PAGE_LOGIN + "?error=" + encode("Permissions introuvables"));
            return null;
        }
        return new AuthContext(user.getEmail(), acces);
    }

    private boolean validerCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;

        Object stored = session.getAttribute(SESS_CSRF);
        if (!(stored instanceof String expected) || expected.isBlank()) {
            return false;
        }

        String received = request.getParameter("csrfToken");
        if (received == null || received.isBlank()) return false;
        if (received.length() > 128) return false;

        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                received.getBytes(StandardCharsets.UTF_8));
    }

    private static final class Attempts {
        int count;
        long lastReset;
    }

    private Attempts getAttempts(HttpSession session) {
        if (session == null) return new Attempts();
        synchronized (session) {
            Object obj = session.getAttribute(SESS_ATTEMPTS);
            if (obj instanceof Attempts a) return a;
            Attempts a = new Attempts();
            a.lastReset = System.currentTimeMillis();
            session.setAttribute(SESS_ATTEMPTS, a);
            return a;
        }
    }

    private boolean estBloqueTemporairement(HttpSession session) {
        if (session == null) return false;
        synchronized (session) {
            Attempts a = getAttempts(session);
            long now = System.currentTimeMillis();
            if (now - a.lastReset > ATTEMPTS_RESET_MS) {
                a.count = 0;
                a.lastReset = now;
                session.setAttribute(SESS_ATTEMPTS, a);
            }
            return a.count >= MAX_ATTEMPTS;
        }
    }

    private void incrementerEchec(HttpSession session) {
        if (session == null) return;
        synchronized (session) {
            Attempts a = getAttempts(session);
            a.count++;
            session.setAttribute(SESS_ATTEMPTS, a);
        }
    }

    private void resetAttempts(HttpSession session) {
        if (session == null) return;
        synchronized (session) {
            Attempts a = new Attempts();
            a.lastReset = System.currentTimeMillis();
            session.setAttribute(SESS_ATTEMPTS, a);
        }
    }

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-XSS-Protection", "0");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");
        response.setHeader("Permissions-Policy",
                "geolocation=(), microphone=(), camera=()");
        response.setHeader("Cache-Control",
                "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void redirectSuccess(HttpServletRequest request,
                                 HttpServletResponse response,
                                 String message) throws IOException {
        safeRedirect(request, response,
                PAGE_LISTE + "?success=" + encode(message));
    }

    private void redirectFail(HttpServletRequest request,
                              HttpServletResponse response,
                              String message) throws IOException {
        safeRedirect(request, response,
                PAGE_LISTE + "?error=" + encode(message));
    }

    private void safeRedirect(HttpServletRequest request,
                              HttpServletResponse response,
                              String path) throws IOException {
        try {
            if (response.isCommitted()) {
                LOGGER.warning("Redirection impossible : réponse déjà envoyée.");
                return;
            }

            if (path == null || path.isBlank()) path = PAGE_LISTE;
            if (!path.startsWith("/")) path = "/" + path;

            String contextPath = request.getContextPath();
            if (contextPath == null) contextPath = "";

            String destination = contextPath + path;
            destination = response.encodeRedirectURL(destination);

            response.setStatus(HttpServletResponse.SC_SEE_OTHER);
            response.setHeader("Location", destination);
            response.setHeader("Cache-Control",
                    "no-store, no-cache, must-revalidate, private");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);
            response.flushBuffer();

            LOGGER.info("Redirection 303 → " + destination);

        } catch (IOException | IllegalStateException e) {
            LOGGER.log(Level.SEVERE, "Erreur dans safeRedirect", e);
            if (!response.isCommitted()) {
                response.sendError(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur de redirection.");
            }
        }
    }

    private void recalculerChampsDerives(Investissement p) {
        String projetId = p.getProjetId();

        p.setPouvoir(0);
        p.setSecteur(0);
        p.setEntite(0);
        p.setChapitre(0);
        p.setSection(0);
        p.setProgramme(0);

        if (projetId == null || projetId.isEmpty()) return;

        if (projetId.length() >= 1) {
            p.setPouvoir(parseIntSafe(projetId.substring(0, 1)));
        }
        if (projetId.length() >= 2) {
            p.setSecteur(parseIntSafe(projetId.substring(1, 2)));
        }
        if (projetId.length() >= 4) {
            p.setEntite(parseIntSafe(projetId.substring(0, 4)));
        }

        String chapCode = Constantes.getChapitreCode(projetId);
        String secCode  = Constantes.getSectionCode(projetId);
        String progCode = Constantes.getProgrammeCode(projetId);

        p.setChapitre(parseIntSafe(
                (chapCode != null && !chapCode.isBlank())
                        ? chapCode
                        : (projetId.length() >= 5
                                ? projetId.substring(0, 5) : "")));
        p.setSection(parseIntSafe(
                (secCode != null && !secCode.isBlank())
                        ? secCode
                        : (projetId.length() >= 7
                                ? projetId.substring(0, 7) : "")));
        p.setProgramme(parseIntSafe(
                (progCode != null && !progCode.isBlank())
                        ? progCode
                        : (projetId.length() >= 9
                                ? projetId.substring(0, 9) : "")));
    }

    private String sanitizeInput(String s, int maxLen) {
        if (s == null) return null;

        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\t' || (c >= 32 && c != 127)) {
                sb.append(c);
            }
        }

        String clean = sb.toString().trim();
        if (clean.isEmpty()) return null;

        if (clean.length() > maxLen) {
            throw new IllegalArgumentException(
                    "La longueur maximale autorisée est de "
                    + maxLen + " caractères.");
        }
        return clean;
    }

    private String safeParam(String s, int maxLen) {
        return sanitizeInput(s, maxLen);
    }

    private int parseIntSafe(String val) {
        if (val == null || val.isBlank()) return 0;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int parseIdSafe(String val) {
        if (val == null || val.isBlank()) return -1;
        try {
            int id = Integer.parseInt(val.trim());
            return (id > 0 && id < Integer.MAX_VALUE) ? id : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private long parseMontantStrict(String val) {
        if (val == null || val.isBlank()) {
            LOGGER.fine("parseMontantStrict : valeur vide → 0");
            return 0L;
        }

        String clean = val.replace(",", "")
                          .replace(" ", "")
                          .trim();
        if (clean.contains(".")) {
            clean = clean.substring(0, clean.indexOf('.'));
        }
        if (clean.isEmpty()) return 0L;

        try {
            long v = Long.parseLong(clean);
            if (v < 0 || v > MAX_MONTANT) {
                throw new IllegalArgumentException(
                        "Montant invalide (doit être compris "
                        + "entre 0 et " + MAX_MONTANT + ").");
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Montant invalide : format numérique attendu.");
        }
    }

    private String safeMessage(String msg) {
        if (msg == null || msg.isBlank()) {
            return "Erreur inconnue";
        }
        if (msg.length() > 150) {
            msg = msg.substring(0, 150) + "...";
        }
        String lower = msg.toLowerCase(Locale.ROOT);
        if (lower.contains("sqlexception")
                || lower.contains("jdbc")
                || lower.contains("nullpointerexception")
                || lower.contains("classnotfound")
                || lower.contains("stacktrace")
                || lower.contains("at java.")
                || lower.contains("at com.")
                || lower.contains("caused by:")) {
            return "Erreur technique lors du traitement des données.";
        }
        return msg;
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
