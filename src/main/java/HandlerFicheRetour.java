
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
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

@WebServlet(
    name = "HandlerFicheRetour",
    urlPatterns = {
        "/admin/fiche-retour",
        "/admin/fiche-retour/*"
    }
)
public class HandlerFicheRetour extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOG =
            Logger.getLogger(HandlerFicheRetour.class.getName());

    private static final String MODULE = "ficheretour";

    private static final String SESS_USER        = "currentUser";
    private static final String SESS_ACCES       = "currentAcces";
    private static final String SESS_INSTITUTION = "institutionId";
    private static final String SESS_CSRF        = "csrfToken";
    private static final String SESS_THEME       = "themeConfig";

    private static final SecureRandom RNG = new SecureRandom();

    // ============================================================
    // THÈME
    // ============================================================

    private ThemeDefined resolveTheme(
            HttpServletRequest request,
            User user) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            Object value = session.getAttribute(SESS_THEME);

            if (value instanceof ThemeConfig cfg) {
                return ThemeDefined.fromThemeConfig(cfg);
            }
        }

        if (user != null
                && user.getEmail() != null
                && !user.getEmail().isBlank()) {

            try (Connection conn =
                    DatabaseConnection.getInstance()
                            .getDataSource()
                            .getConnection()) {

                ThemeConfig cfg =
                        new ThemeData(conn, user.getEmail()).charger();

                if (cfg != null) {
                    if (session != null) {
                        session.setAttribute(SESS_THEME, cfg);
                    }

                    return ThemeDefined.fromThemeConfig(cfg);
                }

            } catch (Exception e) {
                LOG.log(
                    Level.FINE,
                    "Thème indisponible : thème par défaut utilisé.",
                    e
                );
            }
        }

        return ThemeDefined.parDefaut();
    }

    // ============================================================
    // GET
    // ============================================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        AuthContext auth = requireAuth(request, response);

        if (auth == null) {
            return;
        }

        if (!auth.acces.isAccesConnexion()
                || !auth.acces.hasRead(MODULE)) {

            redirectAccesRefuse(request, response);
            return;
        }

        String pathInfo = request.getPathInfo();

        try {

            FichierRetourData dao =
                    new FichierRetourData(auth.institutionId);

            if (pathInfo == null
                    || pathInfo.isBlank()
                    || "/".equals(pathInfo)) {

                response.sendRedirect(
                    request.getContextPath()
                    + "/admin/fiche-retour/list"
                );
                return;
            }

            // Liste
            if ("/list".equals(pathInfo)) {
                handleList(request, response, dao, auth);
                return;
            }

            // Impression
            if (pathInfo.startsWith("/print/")) {
                handlePrint(response, dao, pathInfo);
                return;
            }

            // Alias impression
            if (pathInfo.startsWith("/view/")) {
                handlePrint(
                    response,
                    dao,
                    pathInfo.replace("/view/", "/print/")
                );
                return;
            }

            // Nouvelle fiche
            if ("/new".equals(pathInfo)) {

                if (!auth.acces.hasCreate(MODULE)) {
                    redirectListError(
                        request,
                        response,
                        "Droit de création requis pour créer une fiche."
                    );
                    return;
                }

                handleNew(request, response, auth);
                return;
            }

            // Modification
            if (pathInfo.startsWith("/edit/")) {

                if (!auth.acces.hasModify(MODULE)) {
                    redirectListError(
                        request,
                        response,
                        "Droit de modification requis pour éditer une fiche."
                    );
                    return;
                }

                handleEdit(request, response, dao, pathInfo, auth);
                return;
            }

            response.sendError(404, "Route non trouvée");

        } catch (SQLException e) {

            LOG.log(
                Level.SEVERE,
                "Erreur SQL GET [institution="
                    + auth.institutionId
                    + ", path=" + pathInfo + "]",
                e
            );

            response.sendError(500, "Erreur interne du serveur");
        }
    }

    // ============================================================
    // POST
    // ============================================================

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        AuthContext auth = requireAuth(request, response);

        if (auth == null) {
            return;
        }

        if (!auth.acces.isAccesConnexion()) {
            redirectAccesRefuse(request, response);
            return;
        }

        if (!validerCsrf(request)) {

            LOG.warning(
                "CSRF invalide — user="
                + auth.user.getEmail()
                + ", path=" + request.getPathInfo()
                + ", institution=" + auth.institutionId
            );

            response.sendError(
                403,
                "Jeton CSRF invalide ou manquant."
            );
            return;
        }

        String pathInfo = request.getPathInfo();

        try {

            FichierRetourData dao =
                    new FichierRetourData(auth.institutionId);

            // Enregistrement
            if ("/save".equals(pathInfo)) {

                if (!auth.acces.hasCreate(MODULE)) {
                    redirectListError(
                        request,
                        response,
                        "Droit de création requis."
                    );
                    return;
                }

                handleSave(request, response, dao);
                return;
            }

            // Mise à jour
            if ("/update".equals(pathInfo)) {

                if (!auth.acces.hasModify(MODULE)) {
                    redirectListError(
                        request,
                        response,
                        "Droit de modification requis."
                    );
                    return;
                }

                handleUpdate(request, response, dao);
                return;
            }

            // Suppression
            if (pathInfo != null && pathInfo.startsWith("/delete/")) {

                if (!auth.acces.hasDelete(MODULE)) {
                    redirectListError(
                        request,
                        response,
                        "Droit de suppression requis."
                    );
                    return;
                }

                String id =
                        pathInfo.substring("/delete/".length());

                // CORRECTION : les quatre arguments sont transmis.
                handleDelete(request, response, dao, id);
                return;
            }

            response.sendError(404, "Route POST non trouvée");

        } catch (IllegalArgumentException e) {
            LOG.warning("Enregistrement de la fiche de retour rejeté — " + e.getMessage());
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, e.getMessage());
        } catch (SQLException e) {

            LOG.log(
                Level.SEVERE,
                "Erreur SQL POST [institution="
                    + auth.institutionId
                    + ", path=" + pathInfo + "]",
                e
            );

            response.sendError(500, "Erreur interne du serveur");
        }
    }

    // ============================================================
    // CONTEXTE D'AUTHENTIFICATION
    // ============================================================

    private static final class AuthContext {

        final User user;
        final Acces acces;
        final String institutionId;

        AuthContext(User user, Acces acces, String institutionId) {
            this.user = user;
            this.acces = acces;
            this.institutionId = institutionId;
        }
    }

    private AuthContext requireAuth(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {
            redirectLogin(request, response, "Session expirée");
            return null;
        }

        User user =
                (User) session.getAttribute(SESS_USER);

        Acces acces =
                (Acces) session.getAttribute(SESS_ACCES);

        String institutionId =
                (String) session.getAttribute(SESS_INSTITUTION);

        if (user == null
                || acces == null
                || institutionId == null
                || institutionId.isBlank()) {

            redirectLogin(request, response, "Session expirée");
            return null;
        }

        return new AuthContext(user, acces, institutionId);
    }

    // ============================================================
    // CSRF
    // ============================================================

    private String getOrCreateCsrfToken(HttpSession session) {

        if (session == null) {
            return "";
        }

        Object existing = session.getAttribute(SESS_CSRF);

        if (existing instanceof String token
                && !token.isBlank()) {
            return token;
        }

        byte[] raw = new byte[32];
        RNG.nextBytes(raw);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(raw);

        session.setAttribute(SESS_CSRF, token);

        return token;
    }

    private boolean validerCsrf(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return false;
        }

        Object stored = session.getAttribute(SESS_CSRF);
        String received = request.getParameter("csrfToken");

        if (!(stored instanceof String expected)
                || expected.isBlank()
                || received == null
                || received.isBlank()) {
            return false;
        }

        return MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.UTF_8),
            received.getBytes(StandardCharsets.UTF_8)
        );
    }

    // ============================================================
    // LISTE
    // ============================================================

    private void handleList(
            HttpServletRequest request,
            HttpServletResponse response,
            FichierRetourData dao,
            AuthContext auth)
            throws SQLException, IOException {

        String success = request.getParameter("success");
        String error = request.getParameter("error");

        List<FichierRetour> fichiers = dao.findAll();

        String csrf =
                getOrCreateCsrfToken(request.getSession(false));

        ThemeDefined theme =
                resolveTheme(request, auth.user);

        // CORRECTION PRINCIPALE :
        // On transmet le droit réel de suppression à l'interface.
        boolean canDelete = auth.acces.hasDelete(MODULE);

        String html = UIFicheRetour.generateListe(
            fichiers,
            success,
            error,
            csrf,
            theme,
            canDelete
        );

        sendHtml(response, html);
    }

    // ============================================================
    // IMPRESSION
    // ============================================================

    private void handlePrint(
            HttpServletResponse response,
            FichierRetourData dao,
            String pathInfo)
            throws SQLException, IOException {

        String id = pathInfo.substring("/print/".length());

        int slashIdx = id.indexOf('/');

        if (slashIdx >= 0) {
            id = id.substring(0, slashIdx);
        }

        if (id.isBlank()) {
            response.sendError(
                400,
                "Identifiant de fiche manquant"
            );
            return;
        }

        FichierRetour fichier = dao.findById(id);

        if (fichier == null) {
            response.sendError(
                404,
                "Fiche de retour non trouvée"
            );
            return;
        }

        String html = UIFicheRetour.generateHTML(fichier);

        sendHtml(response, html);
    }

    // ============================================================
    // NOUVELLE FICHE
    // ============================================================

    private void handleNew(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthContext auth)
            throws SQLException, IOException {

        FicheRetourFormContext ctx =
                buildFormContext(null);

        ctx.setCsrfToken(
            getOrCreateCsrfToken(request.getSession(false))
        );

        ThemeDefined theme =
                resolveTheme(request, auth.user);

        String html =
                UIFicheRetour.generateFormulaire(ctx, theme);

        sendHtml(response, html);
    }

    // ============================================================
    // MODIFICATION
    // ============================================================

    private void handleEdit(
            HttpServletRequest request,
            HttpServletResponse response,
            FichierRetourData dao,
            String pathInfo,
            AuthContext auth)
            throws SQLException, IOException {

        String id = pathInfo.substring("/edit/".length());

        int slashIdx = id.indexOf('/');

        if (slashIdx >= 0) {
            id = id.substring(0, slashIdx);
        }

        if (id.isBlank()) {
            response.sendError(400, "Identifiant manquant");
            return;
        }

        FichierRetour fichier = dao.findById(id);

        if (fichier == null) {
            response.sendError(404, "Fiche introuvable");
            return;
        }

        FicheRetourFormContext ctx =
                buildFormContext(fichier);

        ctx.setCsrfToken(
            getOrCreateCsrfToken(request.getSession(false))
        );

        ThemeDefined theme =
                resolveTheme(request, auth.user);

        String html =
                UIFicheRetour.generateFormulaire(ctx, theme);

        sendHtml(response, html);
    }

    // ============================================================
    // ENREGISTREMENT
    // ============================================================

    private void handleSave(
            HttpServletRequest request,
            HttpServletResponse response,
            FichierRetourData dao)
            throws SQLException, IOException {

        FichierRetour fichier = lireFormulaire(request);

        String id = dao.enregistrer(fichier);

        if (id != null && !id.isBlank()) {

            response.sendRedirect(
                request.getContextPath()
                + "/admin/fiche-retour/list?success="
                + encoder("Fiche enregistrée avec succès.")
            );

        } else {

            response.sendRedirect(
                request.getContextPath()
                + "/admin/fiche-retour/new?error="
                + encoder("Erreur lors de l'enregistrement.")
            );
        }
    }

    // ============================================================
    // MISE À JOUR
    // ============================================================

    private void handleUpdate(
            HttpServletRequest request,
            HttpServletResponse response,
            FichierRetourData dao)
            throws SQLException, IOException {

        String id = request.getParameter("id");

        if (id == null || id.isBlank()) {
            redirectListError(
                request,
                response,
                "Identifiant manquant."
            );
            return;
        }

        FichierRetour fichier = lireFormulaire(request);

        fichier.setId(id);

        boolean ok = dao.update(fichier);

        if (ok) {

            response.sendRedirect(
                request.getContextPath()
                + "/admin/fiche-retour/list?success="
                + encoder("Fiche mise à jour.")
            );

        } else {

            redirectListError(
                request,
                response,
                "Erreur lors de la mise à jour."
            );
        }
    }

    // ============================================================
    // SUPPRESSION
    // ============================================================

    private void handleDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            FichierRetourData dao,
            String id)
            throws IOException {

        if (id == null || id.isBlank()) {
            redirectListError(
                request,
                response,
                "Identifiant manquant."
            );
            return;
        }

        int slash = id.indexOf('/');

        if (slash >= 0) {
            id = id.substring(0, slash);
        }

        try {

            if (dao.supprimer(id)) {

                response.sendRedirect(
                    request.getContextPath()
                    + "/admin/fiche-retour/list?success="
                    + encoder("Fiche supprimée.")
                );

            } else {

                redirectListError(
                    request,
                    response,
                    "Suppression impossible : fiche introuvable."
                );
            }

        } catch (SQLException e) {

            LOG.log(
                Level.SEVERE,
                "Erreur suppression fiche id=" + id,
                e
            );

            redirectListError(
                request,
                response,
                "Suppression impossible : erreur SQL."
            );
        }
    }

    // ============================================================
    // CONTEXTE DU FORMULAIRE
    // ============================================================

    private FicheRetourFormContext buildFormContext(
            FichierRetour fichier)
            throws SQLException {

        InvestissementData invData = new InvestissementData();

        List<String> exercices =
                invData.findDistinctExercices();

        List<FicheRetourFormContext.ProjetPipOption> projets =
                invData.findDistinctProjets();

        Map<String, String> ministeres =
                new LinkedHashMap<>();

        for (Map.Entry<String, String> e
                : Constantes.SIGLE_DEFINITIONS.entrySet()) {

            ministeres.put(e.getKey(), e.getValue());
        }

        return new FicheRetourFormContext(
            fichier,
            exercices,
            projets,
            ministeres
        );
    }

    // ============================================================
    // LECTURE DU FORMULAIRE
    // ============================================================

    private FichierRetour lireFormulaire(
            HttpServletRequest request) {

        FichierRetour f = new FichierRetour();

        String codeDemande = request.getParameter("codeDemande");
        String projetId = request.getParameter("projetId");
        f.setEntite(MinistereProjetValidation.determinerEntite(
                codeDemande, projetId, "code de demande"));
        f.setProjetId(projetId);
        f.setLibelleProjet(request.getParameter("libelleProjet"));
        f.setCodeVisa(request.getParameter("codeVisa"));
        f.setMotif(request.getParameter("motif"));
        f.setCodeDemande(codeDemande);
        f.setNifBeneficiaire(request.getParameter("nifBeneficiaire"));
        f.setNomBeneficiaire(request.getParameter("nomBeneficiaire"));
        f.setTypeDemande(request.getParameter("typeDemande"));
        f.setRemarques(request.getParameter("remarques"));
        f.setResponsableSectoriel(request.getParameter("responsableSectoriel"));
        f.setVuEtApprouvePar(request.getParameter("vuEtApprouvePar"));

        String exercice =
                request.getParameter("exerciceFiscal");

        if (exercice != null && !exercice.isBlank()) {
            f.setExerciceFiscal(exercice);
        }

        String montant =
                request.getParameter("montant");

        if (montant != null && !montant.isBlank()) {

            try {

                String cleaned = montant
                        .replace(" ", "")
                        .replace("\u00A0", "")
                        .replace(",", "")
                        .replace(".", "");

                f.setMontant(Long.parseLong(cleaned));

            } catch (NumberFormatException e) {

                f.setMontant(0L);
            }
        }

        List<MotifRetour> motifs = f.getMotifsRetour();

        if (motifs == null || motifs.isEmpty()) {

            motifs = new ArrayList<>();

            for (MotifsRetourDefinitions.MotifDef def
                    : MotifsRetourDefinitions.TOUS_LES_MOTIFS) {

                motifs.add(
                    new MotifRetour(def.code(), def.libelle())
                );
            }

            f.setMotifsRetour(motifs);
        }

        for (MotifRetour m : motifs) {

            m.setCoche(
                request.getParameter("motif_" + m.getCode()) != null
            );
        }

        return f;
    }

    // ============================================================
    // REDIRECTIONS
    // ============================================================

    private void redirectLogin(
            HttpServletRequest request,
            HttpServletResponse response,
            String message)
            throws IOException {

        response.sendRedirect(
            request.getContextPath()
            + "/login?error=" + encoder(message)
        );
    }

    private void redirectAccesRefuse(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        response.sendRedirect(
            request.getContextPath()
            + "/dashboard?error="
            + encoder("Accès refusé")
        );
    }

    private void redirectListError(
            HttpServletRequest request,
            HttpServletResponse response,
            String message)
            throws IOException {

        response.sendRedirect(
            request.getContextPath()
            + "/admin/fiche-retour/list?error="
            + encoder(message)
        );
    }

    private String encoder(String message) {

        return message == null
                ? ""
                : URLEncoder.encode(
                    message,
                    StandardCharsets.UTF_8
                );
    }

    // ============================================================
    // ENVOI HTML
    // ============================================================

    private void sendHtml(
            HttpServletResponse response,
            String html)
            throws IOException {

        response.setContentType("text/html; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");

        response.setHeader(
            "Cache-Control",
            "no-store, no-cache, must-revalidate, private"
        );

        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {
            out.print(html);
        }
    }
}
