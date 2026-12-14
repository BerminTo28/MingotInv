
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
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

@WebServlet(
        name = "HandlerRapportDasip",
        urlPatterns = {
            "/dasip/rapport",
            "/ui-rapport-dasip",
            "/ui-formulaire-rapport-dasip",
            "/handler-rapport-dasip"
        }
)
public class HandlerRapportDasip extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerRapportDasip.class.getName());

    public static final String PATH = "/dasip/rapport";
    public static final String ROUTE_UI_RAPPORT = "/ui-rapport-dasip";
    public static final String ROUTE_UI_FORMULAIRE = "/ui-formulaire-rapport-dasip";
    public static final String ROUTE_HANDLER = "/handler-rapport-dasip";
    public static final String MODULE_NAME = "rapportdasip";

    private static final String PARAM_ACTION            = "action";
    private static final String PARAM_MODE              = "mode";
    private static final String PARAM_EXERCICE          = "exercice";
    private static final String PARAM_RAPPORT_ID        = "rapportId";
    private static final String PARAM_NOUVEAU           = "nouveau";
    private static final String PARAM_EXERCICE_FILTRE   = "exerciceFiltre";
    private static final String PARAM_UTILISATEUR      = "utilisateur";
    private static final String PARAM_PERIODE           = "periode";
    private static final String PARAM_SECTION_CODE      = "sectionCode";
    private static final String PARAM_SECTION_TITRE     = "sectionTitre";
    private static final String PARAM_SOUS_TITRE        = "sousTitre";
    private static final String PARAM_PARA_INDEX        = "paragrapheIndex";
    private static final String PARAM_PHRASE_INDEX      = "phraseIndex";
    private static final String PARAM_MOT_INDEX         = "motIndex";
    private static final String PARAM_MOT_VALEUR        = "motValeur";
    private static final String PARAM_ANCIEN_MOT        = "ancienMot";
    private static final String PARAM_NOUVEAU_MOT       = "nouveauMot";
    private static final String PARAM_CONTENU_TEXTE     = "contenuTexte";
    private static final String PARAM_SENSIBLE_CASSE    = "sensibleCasse";

    private static final String SESSION_MSG_KEY      = "rapportDasipFlashMessage";
    private static final String SESSION_MSG_TYPE_KEY = "rapportDasipFlashType";
    private static final String SESSION_RAPPORT_KEY  = "rapportDasipCourant";
    private static final int MYSQL_FK_VIOLATION      = 1452;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String userEmail = emailConnecte(request, response);
        if (userEmail == null) return;

        HttpSession session = request.getSession(false);
        LOGGER.info("📄 [GET] Chargement du rapport DASIP pour " + userEmail);

        String flashMsg = null;
        String flashType = null;
        if (session != null) {
            Object m = session.getAttribute(SESSION_MSG_KEY);
            Object t = session.getAttribute(SESSION_MSG_TYPE_KEY);
            if (m != null) {
                flashMsg = m.toString();
                flashType = (t != null) ? t.toString() : "success";
                session.removeAttribute(SESSION_MSG_KEY);
                session.removeAttribute(SESSION_MSG_TYPE_KEY);
            }
        }

        ThemeConfig themeCourant;
        ThemeDefined themeDefined;
        int masqueAcces;
        RapportDasip rapport;
        List<RapportDasipData.DocumentRapport> rapportsFiltres = List.of();

        String exercice = trimOrDefault(request.getParameter(PARAM_EXERCICE), "2025-2026");
        boolean formulaire = afficherFormulaire(request);
        boolean impression = afficherImpression(request);
        boolean nouveauRapport = formulaire
                && "true".equalsIgnoreCase(request.getParameter(PARAM_NOUVEAU));
        String exerciceFiltre = trim(request.getParameter(PARAM_EXERCICE_FILTRE));
        String utilisateurFiltre = trim(request.getParameter(PARAM_UTILISATEUR));
        String sectionFiltre = trim(request.getParameter(PARAM_SECTION_CODE));

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            themeDefined = ThemeCache.charger(conn, userEmail);
            if (themeDefined != null) {
                themeCourant = themeDefined.toThemeConfig();
            } else {
                themeCourant = new ThemeData(conn, userEmail).charger();
                themeDefined = ThemeDefined.fromThemeConfig(themeCourant);
            }
            if (session != null) {
                session.setAttribute("theme", themeCourant);
                session.setAttribute("themeDefined", themeDefined);
            }

            Acces acces;
            try (AccesData accesData = new AccesData(conn)) {
                acces = accesData.read(userEmail);
            }
            if (acces == null || !acces.isAccesConnexion() || acces.getModules() == null) {
                envoyerHtml(response,
                        UIFormulaireRapportDasip.renderError(
                                "Votre compte ne dispose pas d'un accès actif à l'application.",
                                themeCourant,
                                request.getContextPath() + ROUTE_UI_RAPPORT,
                                themeDefined),
                        HttpServletResponse.SC_FORBIDDEN, true);
                return;
            }

            masqueAcces = acces.getModules().getModuleRapportDasipAccess();
            if (!AccesPermissions.has(masqueAcces, "read")) {
                envoyerHtml(response,
                        UIFormulaireRapportDasip.renderError(
                                "Vous n'avez pas la permission de lecture sur le module Rapport DASIP.",
                                themeCourant,
                                request.getContextPath() + ROUTE_UI_RAPPORT,
                                themeDefined),
                        HttpServletResponse.SC_FORBIDDEN, true);
                return;
            }

            RapportDasipData dao = new RapportDasipData(conn);
            dao.initialiserTablesSiAbsentes();

            if (impression
                    && parseLongOrDefault(request.getParameter(PARAM_RAPPORT_ID), -1L) <= 0) {
                throw new IllegalArgumentException(
                        "Un identifiant de rapport valide est obligatoire pour l'impression.");
            }

            rapport = !formulaire && !impression
                    ? null
                    : nouveauRapport
                            ? new RapportDasip(trimOrDefault(
                                    request.getParameter(PARAM_EXERCICE), exerciceFiscalSuggere()))
                            : chargerRapportSessionOuBase(
                                    session, dao,
                                    parseLongOrDefault(request.getParameter(PARAM_RAPPORT_ID), -1L),
                                    trim(request.getParameter(PARAM_EXERCICE)));
            rapportsFiltres = dao.listerRapports(
                    exerciceFiltre, null, utilisateurFiltre);

            LOGGER.info("✅ [GET] Rapport DASIP chargé pour " + userEmail
                    + " (masque=" + masqueAcces + ")");

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ [GET] Erreur SQL chargement rapport DASIP", e);
            themeCourant = new ThemeConfig();
            themeDefined = ThemeDefined.parDefaut();
            masqueAcces = 0;
            rapport = nouveauRapport
                    ? new RapportDasip(exerciceFiscalSuggere()) : rapportParDefaut(exercice);
            if (impression) {
                envoyerHtml(response, UIRapportDasipImprimer.renderError(
                        "Impossible de charger le rapport demandé.", request.getContextPath() + ROUTE_UI_RAPPORT),
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR, true);
                return;
            }
            if (flashMsg == null) {
                flashType = "error";
                flashMsg = "Erreur base de données lors du chargement : " + e.getMessage();
            }
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Filtre de rapport DASIP invalide", e);
            themeCourant = new ThemeConfig();
            themeDefined = ThemeDefined.parDefaut();
            masqueAcces = 0;
            rapport = nouveauRapport
                    ? new RapportDasip(exerciceFiscalSuggere()) : rapportParDefaut(exercice);
            if (impression) {
                envoyerHtml(response, UIRapportDasipImprimer.renderError(
                        e.getMessage(), request.getContextPath() + ROUTE_UI_RAPPORT),
                        HttpServletResponse.SC_NOT_FOUND, true);
                return;
            }
            if (flashMsg == null) {
                flashType = "error";
                flashMsg = e.getMessage();
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ [GET] Erreur inattendue chargement rapport DASIP", e);
            themeCourant = new ThemeConfig();
            themeDefined = ThemeDefined.parDefaut();
            masqueAcces = 0;
            rapport = nouveauRapport
                    ? new RapportDasip(exerciceFiscalSuggere()) : rapportParDefaut(exercice);
            if (impression) {
                envoyerHtml(response, UIRapportDasipImprimer.renderError(
                        "Une erreur inattendue empêche le chargement du rapport.",
                        request.getContextPath() + ROUTE_UI_RAPPORT),
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR, true);
                return;
            }
            if (flashMsg == null) {
                flashType = "error";
                flashMsg = "Erreur inattendue lors du chargement du rapport.";
            }
        }

        String ctx = request.getContextPath();
        String baseUrl = ctx + ROUTE_UI_RAPPORT;
        String editionUrl = ctx + ROUTE_UI_FORMULAIRE;
        String postUrl = ctx + ROUTE_HANDLER;

        String html = impression
                ? UIRapportDasipImprimer.render(rapport, ctx, baseUrl)
                : formulaire
                ? UIFormulaireRapportDasip.render(
                        userEmail,
                        masqueAcces,
                        rapport,
                        sectionFiltre,
                        flashType,
                        flashMsg,
                        postUrl,
                        themeCourant,
                        themeDefined,
                        nouveauRapport)
                : UIRapportDasip.render(
                        userEmail,
                        masqueAcces,
                        flashType,
                        flashMsg,
                        baseUrl,
                        editionUrl,
                        postUrl,
                        ctx + "/api/rapport/export",
                        themeCourant,
                        themeDefined,
                        rapportsFiltres,
                        exerciceFiltre,
                        utilisateurFiltre);

        envoyerHtml(response, html, HttpServletResponse.SC_OK, true);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String userEmail = emailConnecte(request, response);
        if (userEmail == null) return;

        HttpSession session = request.getSession(false);
        String action = trimOrDefault(request.getParameter(PARAM_ACTION), "SAUVEGARDER_COMPLET");

        LOGGER.info("💾 [POST] Action=" + action + " sur Rapport DASIP par " + userEmail);

        String permissionRequise = switch (action.toUpperCase()) {
            case "AJOUTER_SECTION", "AJOUTER_PARAGRAPHE", "AJOUTER_MOT" -> "create";
            case "SUPPRIMER_SECTION", "SUPPRIMER_PARAGRAPHE", "SUPPRIMER_MOT",
                    "SUPPRIMER_RAPPORT" -> "delete";
            case "SAUVEGARDER_COMPLET" ->
                    "true".equalsIgnoreCase(request.getParameter(PARAM_NOUVEAU))
                            ? "create" : "modify";
            default -> "modify";
        };

        ThemeConfig themeCourant = new ThemeConfig();
        ThemeDefined themeDefined = ThemeDefined.parDefaut();
        int masqueAcces = 0;

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            themeDefined = ThemeCache.charger(conn, userEmail);
            if (themeDefined != null) {
                themeCourant = themeDefined.toThemeConfig();
            } else {
                themeCourant = new ThemeData(conn, userEmail).charger();
                themeDefined = ThemeDefined.fromThemeConfig(themeCourant);
            }

            Acces acces;
            try (AccesData accesData = new AccesData(conn)) {
                acces = accesData.read(userEmail);
            }
            if (acces == null || !acces.isAccesConnexion() || acces.getModules() == null) {
                renderError(request, response, session, userEmail, 0,
                        themeCourant, themeDefined,
                        "Session ou accès utilisateur invalide.");
                return;
            }

            masqueAcces = acces.getModules().getModuleRapportDasipAccess();
            if (!AccesPermissions.has(masqueAcces, permissionRequise)) {
                renderError(request, response, session, userEmail, masqueAcces,
                        themeCourant, themeDefined,
                        "Action refusée : permission « " + permissionRequise
                        + " » manquante pour le module Rapport DASIP.");
                return;
            }

            RapportDasipData dao = new RapportDasipData(conn);
            dao.initialiserTablesSiAbsentes();

            boolean nouveauRapport = "true".equalsIgnoreCase(
                    request.getParameter(PARAM_NOUVEAU));
            long rapportId = parseLongOrDefault(
                    request.getParameter(PARAM_RAPPORT_ID), -1L);
            String exerciceParametre = trim(request.getParameter(PARAM_EXERCICE));
            if (nouveauRapport && (exerciceParametre == null || exerciceParametre.isBlank())) {
                throw new IllegalArgumentException(
                        "L'exercice fiscal est obligatoire pour créer un rapport.");
            }
            String exercice = trimOrDefault(exerciceParametre, "2025-2026");
            RapportDasip rapport;
            if (nouveauRapport) {
                rapport = new RapportDasip(exercice);
            } else {
                rapport = chargerRapportSessionOuBase(
                        session, dao, rapportId, exerciceParametre);
                exercice = rapport.getExercice();
            }
            String periode = request.getParameter(PARAM_PERIODE);
            if (periode != null) rapport.setPeriode(trim(periode));

            String messageSucces = executerActionEdition(
                    request, rapport, dao, exercice, action.toUpperCase(), userEmail);

            long idRapportTraite = rapport.getId() == null ? -1L : rapport.getId();
            if (session != null && "SUPPRIMER_RAPPORT".equalsIgnoreCase(action)) {
                session.removeAttribute(cleSessionRapport(idRapportTraite));
            } else if (session != null) {
                session.setAttribute(cleSessionRapport(idRapportTraite), rapport);
            }
            ThemeResolver.invalidate(request);

            setSessionMessage(session, messageSucces, "success");
            LOGGER.info("🎉 [POST] SUCCÈS (" + action + ") pour " + userEmail);

            response.sendRedirect(request.getContextPath() + ROUTE_UI_RAPPORT);

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ [POST] Erreur SQL sur Rapport DASIP", e);
            String msg = (e.getErrorCode() == MYSQL_FK_VIOLATION)
                    ? "Référence introuvable en base pour le compte " + userEmail + "."
                    : "Erreur base de données : " + e.getMessage();
            renderError(request, response, session, userEmail, masqueAcces,
                    themeCourant, themeDefined, msg);

        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            LOGGER.warning("❌ [POST] Paramètre invalide : " + e.getMessage());
            renderError(request, response, session, userEmail, masqueAcces,
                    themeCourant, themeDefined, e.getMessage());

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "❌ [POST] Erreur inattendue sur Rapport DASIP", e);
            renderError(request, response, session, userEmail, masqueAcces,
                    themeCourant, themeDefined,
                    "Erreur inattendue : " + e.getMessage());
        }
    }

    private boolean afficherFormulaire(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        String mode = trim(request.getParameter(PARAM_MODE));
        return ROUTE_UI_FORMULAIRE.equals(servletPath)
                || "formulaire".equalsIgnoreCase(mode)
                || "edition".equalsIgnoreCase(mode);
    }

    private boolean afficherImpression(HttpServletRequest request) {
        return "imprimer".equalsIgnoreCase(trim(request.getParameter(PARAM_MODE)))
                || "print".equalsIgnoreCase(trim(request.getParameter(PARAM_MODE)));
    }

    private String executerActionEdition(
            HttpServletRequest request,
            RapportDasip rapport,
            RapportDasipData dao,
            String exercice,
            String action,
            String userEmail) throws SQLException {

        String sectionCode = trim(request.getParameter(PARAM_SECTION_CODE));
        int pIdx = parseIntOrDefault(request.getParameter(PARAM_PARA_INDEX), -1);
        int phIdx = parseIntOrDefault(request.getParameter(PARAM_PHRASE_INDEX), 0);
        int mIdx = parseIntOrDefault(request.getParameter(PARAM_MOT_INDEX), -1);
        boolean sensibleCasse = "true".equalsIgnoreCase(request.getParameter(PARAM_SENSIBLE_CASSE));

        switch (action) {
            case "SUPPRIMER_RAPPORT" -> {
                Long rapportId = rapport.getId();
                if (rapportId == null || !dao.supprimerRapportParId(rapportId)) {
                    throw new IllegalArgumentException(
                            "Le rapport sélectionné n'existe plus.");
                }
                return "Rapport #" + rapportId + " de l'exercice " + exercice + " supprimé.";
            }

            case "AJOUTER_SECTION" -> {
                String titre = trim(request.getParameter(PARAM_SECTION_TITRE));
                if (titre == null || titre.isEmpty()) {
                    throw new IllegalArgumentException("Le titre de la section est obligatoire.");
                }
                String code = "SEC_" + UUID.randomUUID().toString().replace("-", "");
                rapport.ajouterSection(code, titre);
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Section « " + titre + " » ajoutée au rapport.";
            }

            case "MODIFIER_SECTION" -> {
                SectionRapport section = sectionObligatoire(rapport, sectionCode);
                String titre = trim(request.getParameter(PARAM_SECTION_TITRE));
                if (titre == null || titre.isEmpty()) {
                    throw new IllegalArgumentException("Le titre de la section est obligatoire.");
                }
                section.setTitre(titre);
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Section « " + titre + " » mise à jour.";
            }

            case "SUPPRIMER_SECTION" -> {
                if (!rapport.supprimerSection(sectionCode)) {
                    throw new IllegalArgumentException("Section introuvable : " + sectionCode);
                }
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Section supprimée du rapport.";
            }

            case "AJOUTER_MOT" -> {
                SectionRapport sec = sectionObligatoire(rapport, sectionCode);
                ParagrapheEditable paragraphe = sec.paragraphe(pIdx);
                String mot = trim(request.getParameter(PARAM_MOT_VALEUR));
                if (mot == null || mot.isEmpty()) {
                    throw new IllegalArgumentException("Le mot à ajouter ne peut pas être vide.");
                }
                if (paragraphe.getPhrases().isEmpty()) {
                    paragraphe.ajouterPhrase(mot);
                    dao.sauvegarderRapportComplet(rapport, userEmail);
                    return "Mot ajouté avec succès dans le paragraphe.";
                }
                PhraseEditable phrase = paragraphe.phrase(phIdx);
                if (mIdx >= 0 && mIdx <= phrase.nombreMots()) {
                    phrase.ajouterMotA(mIdx, mot);
                } else {
                    phrase.ajouterMot(mot);
                }
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Mot ajouté avec succès dans la section " + sec.getCode() + ".";
            }

            case "MODIFIER_MOT" -> {
                SectionRapport sec = sectionObligatoire(rapport, sectionCode);
                PhraseEditable phrase = sec.paragraphe(pIdx).phrase(phIdx);
                String nouveauMot = trim(request.getParameter(PARAM_NOUVEAU_MOT));
                if (nouveauMot == null || nouveauMot.isEmpty()) {
                    throw new IllegalArgumentException("Le nouveau mot est obligatoire.");
                }
                String ancienMot = trim(request.getParameter(PARAM_ANCIEN_MOT));
                if (mIdx >= 0 && mIdx < phrase.nombreMots()) {
                    if (!phrase.modifierMot(mIdx, nouveauMot)) {
                        throw new IllegalArgumentException("Impossible de modifier le mot sélectionné.");
                    }
                } else {
                    if (ancienMot == null || ancienMot.isEmpty()) {
                        throw new IllegalArgumentException("Indiquez l'index ou l'ancien mot à modifier.");
                    }
                    if (phrase.remplacerMot(ancienMot, nouveauMot, sensibleCasse) == 0) {
                        throw new IllegalArgumentException("Le mot à modifier est introuvable.");
                    }
                }
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Mot modifié avec succès dans la section " + sec.getCode() + ".";
            }

            case "SUPPRIMER_MOT" -> {
                SectionRapport sec = sectionObligatoire(rapport, sectionCode);
                PhraseEditable phrase = sec.paragraphe(pIdx).phrase(phIdx);
                String motCible = trim(request.getParameter(PARAM_MOT_VALEUR));
                if (mIdx >= 0 && mIdx < phrase.nombreMots()) {
                    phrase.supprimerMotA(mIdx);
                } else if (motCible != null && !motCible.isEmpty()) {
                    if (!phrase.supprimerMot(motCible, sensibleCasse)) {
                        throw new IllegalArgumentException("Le mot à supprimer est introuvable.");
                    }
                } else {
                    throw new IllegalArgumentException("Indiquez l'index ou le mot à supprimer.");
                }
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Mot supprimé avec succès dans la section " + sec.getCode() + ".";
            }

            case "AJOUTER_PARAGRAPHE" -> {
                SectionRapport sec = sectionObligatoire(rapport, sectionCode);
                String sousTitre = trim(request.getParameter(PARAM_SOUS_TITRE));
                String texte = trim(request.getParameter(PARAM_CONTENU_TEXTE));
                if (texte == null || texte.isEmpty()) {
                    throw new IllegalArgumentException("Le texte du paragraphe est obligatoire.");
                }
                if (sousTitre != null && !sousTitre.isEmpty()) {
                    sec.ajouterParagraphe(sousTitre, texte);
                } else {
                    sec.ajouterParagraphe(texte);
                }
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Paragraphe ajouté dans la section " + sec.getCode() + ".";
            }

            case "MODIFIER_PARAGRAPHE" -> {
                SectionRapport sec = sectionObligatoire(rapport, sectionCode);
                String texte = trim(request.getParameter(PARAM_CONTENU_TEXTE));
                String sousTitre = trim(request.getParameter(PARAM_SOUS_TITRE));
                if (texte == null || texte.isEmpty()) {
                    throw new IllegalArgumentException("Le nouveau contenu du paragraphe est obligatoire.");
                }
                if (!sec.modifierParagraphe(pIdx, texte)) {
                    throw new IllegalArgumentException("Impossible de modifier le paragraphe à l'index " + pIdx);
                }
                if (sousTitre != null) {
                    sec.paragraphe(pIdx).setSousTitre(sousTitre.isEmpty() ? null : sousTitre);
                }
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Paragraphe #" + pIdx + " mis à jour dans " + sec.getCode() + ".";
            }

            case "SUPPRIMER_PARAGRAPHE" -> {
                SectionRapport sec = sectionObligatoire(rapport, sectionCode);
                sec.supprimerParagrapheA(pIdx);
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Paragraphe #" + pIdx + " supprimé de " + sec.getCode() + ".";
            }

            case "SAUVEGARDER_COMPLET" -> {
                dao.sauvegarderRapportComplet(rapport, userEmail);
                return "Rapport DASIP (" + exercice + ") enregistré intégralement en base.";
            }

            default -> throw new IllegalArgumentException("Action non prise en charge : " + action);
        }
    }

    private SectionRapport sectionObligatoire(RapportDasip rapport, String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Le code de section est obligatoire.");
        }
        SectionRapport sec = rapport.section(code.trim());
        if (sec == null) {
            throw new IllegalArgumentException("Section introuvable : " + code);
        }
        return sec;
    }

    private RapportDasip chargerRapportSessionOuBase(
            HttpSession session,
            RapportDasipData dao,
            long rapportId,
            String exercice) throws SQLException {
        if (rapportId > 0) {
            if (session != null) {
                Object obj = session.getAttribute(cleSessionRapport(rapportId));
                if (obj instanceof RapportDasip r) {
                    return r;
                }
            }
            RapportDasip rapport = dao.chargerParId(rapportId);
            if (rapport == null) {
                throw new IllegalArgumentException("Le rapport sélectionné est introuvable.");
            }
            if (exercice != null && !exercice.isBlank()
                    && !exercice.equals(rapport.getExercice())) {
                throw new IllegalArgumentException(
                        "L'exercice ne correspond pas au rapport sélectionné.");
            }
            if (session != null) {
                session.setAttribute(cleSessionRapport(rapportId), rapport);
            }
            return rapport;
        }

        String exerciceRecherche = exercice == null || exercice.isBlank()
                ? "2025-2026" : exercice;
        if (session != null) {
            Object brouillon = session.getAttribute(cleSessionBrouillon(exerciceRecherche));
            if (brouillon instanceof RapportDasip r) {
                return r;
            }
        }
        RapportDasip rapport = dao.chargerOuInitialiser(exerciceRecherche);
        if (session != null) {
            Long id = rapport.getId();
            session.setAttribute(id == null
                    ? cleSessionBrouillon(exerciceRecherche) : cleSessionRapport(id), rapport);
        }
        return rapport;
    }

    private String cleSessionRapport(long rapportId) {
        return SESSION_RAPPORT_KEY + ":" + rapportId;
    }

    private String cleSessionBrouillon(String exercice) {
        return SESSION_RAPPORT_KEY + ":brouillon:" + exercice;
    }

    private RapportDasip rapportParDefaut(String exercice) {
        return "2025-2026".equals(exercice)
                ? new RapportDasip() : new RapportDasip(exercice);
    }

    private String exerciceFiscalSuggere() {
        int annee = LocalDate.now().getYear();
        return annee + "-" + (annee + 1);
    }

    private String emailConnecte(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return null;
        }
        User currentUser = (User) session.getAttribute("currentUser");
        if (currentUser == null || currentUser.getEmail() == null || currentUser.getEmail().isBlank()) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return null;
        }
        return currentUser.getEmail().trim();
    }

    private void renderError(HttpServletRequest request,
                             HttpServletResponse response,
                             HttpSession session,
                             String userEmail,
                             int masqueAcces,
                             ThemeConfig themeCourant,
                             ThemeDefined themeDefined,
                             String message) throws IOException {

        String retourUrl = afficherFormulaire(request)
                ? request.getContextPath() + ROUTE_UI_FORMULAIRE
                : request.getContextPath() + ROUTE_UI_RAPPORT;

        String html = UIFormulaireRapportDasip.renderError(
                message,
                themeCourant,
                retourUrl,
                themeDefined);
        envoyerHtml(response, html, HttpServletResponse.SC_BAD_REQUEST, true);
    }

    private void envoyerHtml(HttpServletResponse response, String html,
                             int status, boolean noCache) throws IOException {
        response.setStatus(status);
        response.setContentType("text/html;charset=UTF-8");
        if (noCache) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
        }
        try (var out = response.getWriter()) {
            out.write(html);
        }
    }

    private static String trim(String s) {
        return s == null ? null : s.trim();
    }

    private static String trimOrDefault(String s, String def) {
        String t = trim(s);
        return (t == null || t.isEmpty()) ? def : t;
    }

    private static int parseIntOrDefault(String val, int def) {
        if (val == null || val.isBlank()) return def;
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Un index saisi n'est pas un entier valide.", e);
        }
    }

    private static long parseLongOrDefault(String val, long def) {
        if (val == null || val.isBlank()) return def;
        try {
            long parsed = Long.parseLong(val.trim());
            if (parsed <= 0) {
                throw new IllegalArgumentException("L'identifiant du rapport est invalide.");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("L'identifiant du rapport est invalide.", e);
        }
    }

    private void setSessionMessage(HttpSession session, String message, String type) {
        if (session == null) return;
        try {
            session.setAttribute(SESSION_MSG_KEY, message);
            session.setAttribute(SESSION_MSG_TYPE_KEY, type);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Impossible d'enregistrer le message en session", e);
        }
    }
}