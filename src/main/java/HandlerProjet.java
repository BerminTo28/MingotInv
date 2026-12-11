import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class HandlerProjet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerProjet.class.getName());

    private static final String MODULE     = "projets";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final String PAGE_LISTE = "/ui-investissements";
    private static final String PAGE_FORM  = "/ui-projet";
    private static final int MAX_LIGNES = 1000;

    private final ProjetManager projetManager = new ProjetManager();

    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ HandlerProjet initialisé (POST → redirect 303 vers "
                + PAGE_FORM + " ou " + PAGE_LISTE + ")");

        ThemeConfig defautLight = new ThemeConfig(ThemeConfig.Mode.LIGHT);
        LOGGER.info("🎨 Thème par défaut (LIGHT) — primary=" + defautLight.get("primary")
                + " | accent=" + defautLight.get("accent"));

        ThemeConfig defautDark = new ThemeConfig(ThemeConfig.Mode.DARK);
        LOGGER.info("🎨 Thème par défaut (DARK) — primary=" + defautDark.get("primary")
                + " | accent=" + defautDark.get("accent"));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        LOGGER.info("[HandlerProjet] doPost() START");

        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectToLogin(request, response, "Session expirée");
            return;
        }
        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()) {
            redirectToLogin(request, response, "Utilisateur non authentifié");
            return;
        }

        if (!currentAcces.hasRead(MODULE)) {
            redirectToForm(request, response, null, null, false,
                    "Accès refusé : module projets requis.");
            return;
        }

        boolean isModif  = currentAcces.hasModify(MODULE);
        boolean isCreate = currentAcces.hasCreate(MODULE);
        if (!isModif && !isCreate) {
            redirectToForm(request, response, null, null, false,
                    "Droit de modification ou de création requis.");
            return;
        }

        if (!validerCsrf(request)) {
            LOGGER.warning("[HandlerProjet] CSRF invalide — user="
                    + currentUser.getEmail());
            redirectToForm(request, response, null, null, false,
                    "Jeton CSRF invalide ou manquant. Rechargez la page.");
            return;
        }

        ThemeDefined theme = resolveTheme(session, currentUser, currentAcces);
        LOGGER.fine("[HandlerProjet] thème session — primaire=" + theme.getPrimaire()
                + " | accent=" + theme.getAccent()
                + " | mode=" + theme.getMode());

        String projetId = trim(request.getParameter("projetId"));
        String exercice = trim(request.getParameter("exerciceFiscal"));

        if (projetId == null || exercice == null) {
            redirectToForm(request, response, null, null, false,
                    "Paramètres obligatoires manquants.");
            return;
        }

        String[] alineas         = request.getParameterValues("alinea[]");
        String[] raisonsProjet   = request.getParameterValues("raisonProjet[]");
        String[] montantsEngageS = request.getParameterValues("montantEngage[]");
        String[] montantsAutoS   = request.getParameterValues("montantAutorise[]");
        String[] montantsDecaS   = request.getParameterValues("montantDecaisse[]");
        String[] montantsAlloueS = request.getParameterValues("montantAlloue[]");
        String[] activites       = request.getParameterValues("activite[]");
        String[] bailleurs       = request.getParameterValues("bailleurId[]");
        if (alineas == null || raisonsProjet == null || montantsAlloueS == null || montantsEngageS == null
                || montantsAutoS == null || montantsDecaS == null) {
            redirectToForm(request, response, projetId, exercice, false,
                    "Aucune ligne fournie.");
            return;
        }

        if (alineas.length != montantsEngageS.length
                || alineas.length != montantsAutoS.length
                || alineas.length != montantsDecaS.length
                || alineas.length != montantsAlloueS.length
                || alineas.length != raisonsProjet.length) {
            redirectToForm(request, response, projetId, exercice, false,
                    "Incohérence dans les lignes.");
            return;
        }

        if (alineas.length > MAX_LIGNES) {
            redirectToForm(request, response, projetId, exercice, false,
                    "Trop de lignes (maximum " + MAX_LIGNES + ").");
            return;
        }

        List<ProjetAlinea> lignes = new ArrayList<>();
        for (int i = 0; i < alineas.length; i++) {
            String alS = trim(alineas[i]);
            if (alS == null) continue;

            long alloue  = parseLong(safeAt(montantsAlloueS, i));
            long engage  = parseLong(safeAt(montantsEngageS, i));
            long auto    = parseLong(safeAt(montantsAutoS, i));
            long deca    = parseLong(safeAt(montantsDecaS, i));

            if (alloue < 0 || engage < 0 || auto < 0 || deca < 0) {
                redirectToForm(request, response, projetId, exercice, false,
                        "Les montants doivent être positifs (ligne " + (i + 1) + ").");
                return;
            }
            if (engage > alloue) {
                redirectToForm(request, response, projetId, exercice, false,
                        "Engagé > Alloué (ligne " + (i + 1) + ").");
                return;
            }
            if (auto > alloue) {
                redirectToForm(request, response, projetId, exercice, false,
                        "Autorisé > Alloué (ligne " + (i + 1) + ").");
                return;
            }
            if (deca > alloue) {
                redirectToForm(request, response, projetId, exercice, false,
                        "Décaissé > Alloué (ligne " + (i + 1) + ").");
                return;
            }
            if (auto > engage) {
                redirectToForm(request, response, projetId, exercice, false,
                        "Autorisé > Engagé (ligne " + (i + 1) + ").");
                return;
            }

           ProjetAlinea ligne = new ProjetAlinea();
            ligne.setProjetId(projetId);
            ligne.setExerciceFiscal(exercice);
            ligne.setAlinea(alS);
            ligne.setRaisonProjet(trim(safeAt(raisonsProjet, i)));
            ligne.setMontantAlloue(alloue);
            ligne.setMontantEngage(engage);
            ligne.setMontantAutorise(auto);
            ligne.setMontantDecaisse(deca);
            ligne.setActivite(safeAt(activites, i));
            ligne.setBailleurId(safeAt(bailleurs, i));

            lignes.add(ligne);
        }

        if (lignes.isEmpty()) {
            redirectToForm(request, response, projetId, exercice, false,
                    "Aucune ligne exploitable.");
            return;
        }

        Projet projet = new Projet(projetId, exercice);
        projet.setLignes(lignes);
        projet.setImportedBy(safe(currentUser.getEmail(), currentUser.getNom()));

        String erreur;
        try {
            erreur = projetManager.enregistrerMontants(projet, projet.getImportedBy());
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur enregistrerMontants", e);
            erreur = "Erreur interne lors de l'enregistrement.";
        }

        if (erreur == null) {
            // ✅ Redirection vers le formulaire pour voir les lignes mises à jour
            redirectToForm(request, response, projetId, exercice, true,
                    "Montants et raison du projet enregistrés avec succès.");
        } else {
            redirectToForm(request, response, projetId, exercice, false, erreur);
        }

        LOGGER.info("[HandlerProjet] doPost() END");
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


    private void redirectToForm(HttpServletRequest request, HttpServletResponse response,
                                String projetId, String exercice,
                                boolean success, String message) throws IOException {

        if (success) Flash.success(request, message);
        else         Flash.error(request, message);

        StringBuilder url = new StringBuilder(request.getContextPath()).append(PAGE_FORM);
        StringBuilder q = new StringBuilder();
        if (exercice != null) {
            q.append("exercice=").append(encode(exercice));
        }
        if (projetId != null) {
            if (q.length() > 0) q.append("&");
            q.append("projetId=").append(encode(projetId));
        }
        String entite = trim(request.getParameter("entite"));
        if (entite != null) {
            if (q.length() > 0) q.append("&");
            q.append("entite=").append(encode(entite));
        }
        String bailleur = trim(request.getParameter("bailleur"));
        if (bailleur != null) {
            if (q.length() > 0) q.append("&");
            q.append("bailleur=").append(encode(bailleur));
        }
        if (q.length() > 0) url.append("?").append(q);

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", url.toString());

        LOGGER.info("[HandlerProjet] redirect FORM → " + url);
        response.flushBuffer();
    }


    private void redirectToLogin(HttpServletRequest request, HttpServletResponse response,
                                 String message) throws IOException {
        String encoded = URLEncoder.encode(message, StandardCharsets.UTF_8);
        String url = request.getContextPath() + "/login?error=" + encoded;
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", url);
        response.setHeader("Cache-Control", "no-store");
        response.flushBuffer();
    }

    private static ThemeDefined resolveTheme(HttpSession session, User user, Acces acces) {
        String institutionId = extractInstitutionId(session, user, acces);
        if (institutionId == null || institutionId.isBlank()) {
            LOGGER.fine("🎨 Aucune institution en session → thème par défaut");
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            return ThemeCache.charger(conn, institutionId);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING,
                    "🎨 Thème indisponible pour institution=" + institutionId
                            + " → fallback par défaut", e);
            return ThemeDefined.parDefaut();
        }
    }

    private static String extractInstitutionId(HttpSession session, User user, Acces acces) {
        if (session != null) {
            Object v = session.getAttribute("institutionId");
            if (v == null) v = session.getAttribute("institution_id");
            if (v != null && !v.toString().isBlank()) return v.toString();
        }
        String[] candidates = { "getInstitutionId", "getInstitution", "getIdInstitution" };
        for (String m : candidates) {
            String v = tryInvoke(acces, m);
            if (v != null) return v;
        }
        for (String m : candidates) {
            String v = tryInvoke(user, m);
            if (v != null) return v;
        }
        return null;
    }

    private static String tryInvoke(Object target, String method) {
        if (target == null) return null;
        try {
            Object v = target.getClass().getMethod(method).invoke(target);
            if (v == null) return null;
            String s = v.toString();
            return s.isBlank() ? null : s;
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private String safeAt(String[] arr, int i) {
        if (arr == null || i < 0 || i >= arr.length) return null;
        return arr[i];
    }

    private long parseLong(String s) {
        if (s == null) return 0;
        try {
            String t = s.replace(",", "").replace(" ", "")
                        .replace("\u00A0", "").replace("\u202F", "").trim();
            if (t.isEmpty()) return 0;
            double val = Double.parseDouble(t);
            if (!Double.isFinite(val)) return 0;
            return Math.round(val);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}