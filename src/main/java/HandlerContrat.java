import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class HandlerContrat extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER = Logger.getLogger(HandlerContrat.class.getName());
    private static final String MODULE = "contrat";
    private final transient HandlerContratApi api = new HandlerContratApi();
    private record Contexte(HttpSession session, User user, Acces acces) { }

    @Override
    public void init() throws ServletException {
        LOGGER.info("HandlerContrat initialisé");
    }

    private Contexte authentifier(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {
            LOGGER.warning("Tentative d'accès à HandlerContrat sans session active depuis "
                    + HandlerContratMethodes.pourLog(request.getRemoteAddr()));
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return null;
        }

        User user = session.getAttribute("currentUser") instanceof User u ? u : null;
        Acces acces = session.getAttribute("currentAcces") instanceof Acces a ? a : null;

        if (user == null || acces == null || !acces.isAccesConnexion() || !acces.hasRead(MODULE)) {
            LOGGER.warning("Accès refusé au module contrat pour utilisateur="
                    + (user != null ? HandlerContratMethodes.pourLog(user.getEmail()) : "inconnu")
                    + " depuis " + HandlerContratMethodes.pourLog(request.getRemoteAddr()));
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return null;
        }

        return new Contexte(session, user, acces);
    }

    private String identite(Contexte ctx) {
        return HandlerContratMethodes.pourLog(ctx.user().getEmail());
    }

   @Override
protected void doGet(HttpServletRequest request, HttpServletResponse response)
        throws ServletException, IOException {

    Contexte ctx = authentifier(request, response);
    if (ctx == null) {
        return;
    }

    String action = actionDe(request);
    String base = request.getContextPath();

    switch (action) {

        case "search" -> {
            StringBuilder url = new StringBuilder(base + "/ui-contrats?action=search");
            ajouterFiltre(url, "statut", HandlerContratMethodes.rechercheParam(request, "statut", 50));
            ajouterFiltre(url, "entreprise", HandlerContratMethodes.rechercheParam(request, "entreprise", 200));
            ajouterFiltre(url, "motCle", HandlerContratMethodes.rechercheParam(request, "motCle", 200));
            response.sendRedirect(url.toString());
        }

        case "json" -> repondreJson(request, response, ctx);

        case "add" -> {
            if (!ctx.acces().hasCreate(MODULE)) {
                LOGGER.warning("Accès GET add refusé (droit création manquant) par=" + identite(ctx));
                response.sendRedirect(HandlerContratMethodes.urlListe(request, "error", "Droit de création requis."));
                return;
            }
            response.sendRedirect(base + "/ui-form-contrat");
        }

        case "edit" -> {
            if (!ctx.acces().hasModify(MODULE)) {
                LOGGER.warning("Accès GET edit refusé (droit modification manquant) par=" + identite(ctx));
                response.sendRedirect(HandlerContratMethodes.urlListe(request, "error", "Droit de modification requis."));
                return;
            }
            String ref = HandlerContratMethodes.referenceDepuis(request, "reference");
            if (ref.isEmpty()) {
                LOGGER.warning("Accès GET edit refusé (référence invalide) par=" + identite(ctx));
                response.sendRedirect(HandlerContratMethodes.urlListe(request, "error", "Référence invalide."));
                return;
            }
            response.sendRedirect(base + "/ui-form-contrat?action=edit&reference="
                    + HandlerContratMethodes.encoder(ref));
        }

        case "delete" -> {
            LOGGER.warning("Tentative de suppression par GET bloquée par=" + identite(ctx));
            response.sendRedirect(HandlerContratMethodes.urlListe(
                    request, "error", "La suppression doit être confirmée depuis le formulaire."));
        }

        default -> response.sendRedirect(base + "/ui-contrats");
    }
}

private void repondreJson(HttpServletRequest request, HttpServletResponse response, Contexte ctx)
        throws IOException {

    String ref = HandlerContratMethodes.referenceDepuis(request, "reference");
    if (ref.isEmpty()) {
        response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Référence invalide.");
        return;
    }

    String json = api.contratEnJson(ref);
    if (json == null) {
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
        return;
    }

    response.setContentType("application/json;charset=UTF-8");
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("X-Content-Type-Options", "nosniff");
    response.getWriter().write(json);
}

    private void ajouterFiltre(StringBuilder url, String nom, String valeur) {
        if (!valeur.isEmpty()) {
            url.append('&').append(nom).append('=').append(HandlerContratMethodes.encoder(valeur));
        }
    }

   
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        Contexte ctx = authentifier(request, response);
        if (ctx == null) {
            return;
        }

        if (request.getParameterMap().size() > HandlerContratMethodes.MAX_PARAMETRES) {
            LOGGER.warning("Requête POST rejetée (trop de paramètres : " + request.getParameterMap().size()
                    + ") par=" + identite(ctx));
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Requête trop volumineuse.");
            return;
        }

        if (!HandlerContratMethodes.csrfValide(request, ctx.session())) {
            LOGGER.warning("Jeton CSRF invalide : utilisateur=" + identite(ctx)
                    + " ip=" + HandlerContratMethodes.pourLog(request.getRemoteAddr()));
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Jeton de sécurité invalide ou expiré.");
            return;
        }

        String action = actionDe(request);

        try {
            switch (action) {
                case "add" -> traiterAjout(request, response, ctx);
                case "update" -> traiterModification(request, response, ctx);
                case "delete" -> traiterSuppression(request, response, ctx);
                case "payertranche",
                     "payer_tranche" -> traiterPaiementTranche(request, response, ctx);
                default -> {
                    LOGGER.warning("Action POST non reconnue : action='" + HandlerContratMethodes.pourLog(action)
                            + "' par=" + identite(ctx));
                    response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Action non reconnue.");
                }
            }

        } catch (HandlerContratMethodes.DonneesInvalidesException e) {
            LOGGER.warning("Données invalides (action=" + action + ") par utilisateur=" + identite(ctx)
                    + " : " + e.getMessage());
            response.sendRedirect(HandlerContratMethodes.urlListe(request, "error", e.getMessage()));

        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Argument invalide (action=" + action + ") par utilisateur=" + identite(ctx)
                    + " : " + e.getMessage(), e);
            response.sendRedirect(HandlerContratMethodes.urlListe(request, "error", e.getMessage()));

        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur interne lors du traitement du contrat (action=" + action
                    + ") par utilisateur=" + identite(ctx), e);
            response.sendRedirect(HandlerContratMethodes.urlListe(request, "error", "Erreur interne."));
        }
    }

    private void traiterAjout(HttpServletRequest request, HttpServletResponse response, Contexte ctx)
            throws IOException {

        if (!ctx.acces().hasCreate(MODULE)) {
            LOGGER.warning("Tentative d'ajout POST refusée (droit création manquant) par=" + identite(ctx));
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Contrat contrat = HandlerContratMethodes.extraireContrat(request, null);
        List<Object[]> supports = HandlerContratMethodes.extraireSupports(request);

        redirigerResultat(request, response, ctx, "add", api.creer(contrat, supports, identite(ctx)));
    }

    private void traiterModification(HttpServletRequest request, HttpServletResponse response, Contexte ctx)
            throws IOException {

        if (!ctx.acces().hasModify(MODULE)) {
            LOGGER.warning("Tentative de modification POST refusée (droit modification manquant) par=" + identite(ctx));
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String refOriginale = HandlerContratMethodes.referenceDepuis(request, "referenceOriginal");
        if (refOriginale.isEmpty()) {
            throw new HandlerContratMethodes.DonneesInvalidesException("Référence originale du contrat manquante.");
        }

        // La référence du formulaire est ignorée : celle d'origine est imposée
        Contrat contrat = HandlerContratMethodes.extraireContrat(request, refOriginale);
        List<Object[]> supports = HandlerContratMethodes.extraireSupports(request);

        redirigerResultat(request, response, ctx, "update",
                api.modifier(refOriginale, contrat, supports, identite(ctx)));
    }

    private void traiterSuppression(HttpServletRequest request, HttpServletResponse response, Contexte ctx)
            throws IOException {

        if (!ctx.acces().hasDelete(MODULE)) {
            LOGGER.warning("Tentative de suppression POST refusée (droit suppression manquant) par=" + identite(ctx));
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String ref = HandlerContratMethodes.referenceDepuis(request, "reference");
        if (ref.isEmpty()) {
            throw new HandlerContratMethodes.DonneesInvalidesException("Référence du contrat manquante.");
        }

        redirigerResultat(request, response, ctx, "delete", api.supprimer(ref, identite(ctx)));
    }

   private void traiterPaiementTranche(HttpServletRequest request, HttpServletResponse response, Contexte ctx)
        throws IOException {

    if (!ctx.acces().hasModify(MODULE)) {
        LOGGER.warning("Tentative de paiement de tranche POST refusée (droit modification manquant) par=" + identite(ctx));
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
    }

    String ref = HandlerContratMethodes.referenceDepuis(request, "reference");
    if (ref.isEmpty()) {
        ref = HandlerContratMethodes.referenceDepuis(request, "referenceOriginal");
    }
    if (ref.isEmpty()) {
        throw new HandlerContratMethodes.DonneesInvalidesException("Référence du contrat manquante.");
    }

    String rawNum = request.getParameter("numeroTranche");
    String rawMontant = request.getParameter("montantVersement");
    if (rawNum == null || rawNum.isBlank() || rawMontant == null || rawMontant.isBlank()) {
        throw new HandlerContratMethodes.DonneesInvalidesException(
                "Numéro de tranche ou montant de versement manquant.");
    }

    int numeroTranche;
    long montantVersement;
    try {
        numeroTranche = Integer.parseInt(rawNum.trim());
        String nettoye = rawMontant
                .replace("\u00a0", "")
                .replace(" ", "")
                .replace(",", "")
                .trim();
        double valDecimale = Double.parseDouble(nettoye);
        if (!Double.isFinite(valDecimale)) {
            throw new NumberFormatException("Montant non fini");
        }
        montantVersement = Math.round(valDecimale);
    } catch (NumberFormatException e) {
        throw new HandlerContratMethodes.DonneesInvalidesException(
                "Numéro de tranche ou montant de versement invalide.");
    }

    if (numeroTranche <= 0 || montantVersement <= 0) {
        throw new HandlerContratMethodes.DonneesInvalidesException(
                "Le numéro de tranche et le montant du versement doivent être positifs.");
    }

    LocalDate dateVersement = null;
    String rawDate = request.getParameter("dateVersement");
    if (rawDate != null && !rawDate.isBlank()) {
        try {
            dateVersement = LocalDate.parse(rawDate.trim());
        } catch (java.time.format.DateTimeParseException e) {
            throw new HandlerContratMethodes.DonneesInvalidesException(
                    "Date de versement invalide (format attendu : AAAA-MM-JJ).");
        }
    }

    redirigerResultat(request, response, ctx, "payerTranche",
            api.payerTranche(ref, numeroTranche, montantVersement, dateVersement, identite(ctx)));
}
    private String actionDe(HttpServletRequest request) {
        String a = request.getParameter("action");
        return a == null ? "" : a.trim().toLowerCase(Locale.ROOT);
    }

    private void redirigerResultat(HttpServletRequest request, HttpServletResponse response,
                                   Contexte ctx, String action,
                                   HandlerContratApi.Resultat resultat) throws IOException {
        if (!resultat.succes()) {
            LOGGER.warning("Échec opération contrat (action=" + action + ") par=" + identite(ctx)
                    + " | motif=" + resultat.message());
        }

        String targetUrl = HandlerContratMethodes.urlListe(
                request, resultat.succes() ? "success" : "error", resultat.message());

        // S'assurer que le cache ne piège pas le navigateur sur l'état du bouton
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        response.sendRedirect(targetUrl);
    }
}
