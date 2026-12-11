import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class HandlerReamenagement extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(HandlerReamenagement.class.getName());

    private static final String MODULE     = "reamenagements";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final String PAGE_FORM     = "/ui-form-reamenagement";
    private static final String PAGE_LISTE    = "/ui-reamenagements";
    private static final int MOTIF_MIN_LEN = 5;
    private static final int MOTIF_MAX_LEN = 500;

    private final ReamenagementData reamenagementData = new ReamenagementData();

    // ============================================================
    //  ✅ init() — diagnostic thème (pattern des autres handlers)
    // ============================================================
    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ HandlerReamenagement initialisé (POST → redirect 303 vers "
                + PAGE_LISTE + " ou " + PAGE_FORM + ")");
        ThemeConfig defautLight = new ThemeConfig(ThemeConfig.Mode.LIGHT);
        LOGGER.info("🎨 Thème par défaut (LIGHT) — primary=" + defautLight.get("primary")
                + " | accent=" + defautLight.get("accent")
                + " | success=" + defautLight.get("success")
                + " | error=" + defautLight.get("error"));

        ThemeConfig defautDark = new ThemeConfig(ThemeConfig.Mode.DARK);
        LOGGER.info("🎨 Thème par défaut (DARK) — primary=" + defautDark.get("primary")
                + " | accent=" + defautDark.get("accent")
                + " | success=" + defautDark.get("success")
                + " | error=" + defautDark.get("error"));

        LOGGER.info("🎨 Thème résolu dynamiquement par institution via ThemeCache (TTL 60s) "
                + "au moment du rendu HTML par UIReamenagements / UIFormulaireReamenagement");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        LOGGER.info(() -> "[HandlerReamenagement] doPost() START");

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
            redirectToListe(request, response, false,
                    "Accès refusé : module réaménagements requis.");
            return;
        }

        if (!validerCsrf(request)) {
            LOGGER.warning(() -> "[HandlerReamenagement] CSRF invalide — user="
                    + currentUser.getEmail());
            redirectToForm(request, response, false,
                    "Jeton CSRF invalide ou manquant. Rechargez la page.");
            return;
        }
        ThemeDefined theme = resolveTheme(session, currentUser, currentAcces);
        LOGGER.fine(() -> "[HandlerReamenagement] thème session — primaire=" + theme.getPrimaire()
                + " | accent=" + theme.getAccent()
                + " | danger=" + theme.getDanger()
                + " | mode=" + theme.getMode());

        String projetIdSource = trim(request.getParameter("projetIdSource"));
        String projetIdDest   = trim(request.getParameter("projetIdDestination"));
        String exercice       = trim(request.getParameter("exerciceFiscal"));
        String typeReam       = trim(request.getParameter("typeReamenagement"));
        String motif          = trim(request.getParameter("motif"));
        String montantTotalS  = trim(request.getParameter("montantTotal"));

        if (projetIdSource == null || exercice == null) {
            redirectToListe(request, response, false,
                    "Paramètres obligatoires manquants.");
            return;
        }

        if (motif == null || motif.isBlank()) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Le justificatif est obligatoire pour effectuer un réaménagement.");
            return;
        }
        if (motif.length() < MOTIF_MIN_LEN) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Le justificatif doit contenir au moins " + MOTIF_MIN_LEN + " caractères.");
            return;
        }
        if (motif.length() > MOTIF_MAX_LEN) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Le justificatif ne peut pas dépasser " + MOTIF_MAX_LEN + " caractères.");
            return;
        }

        boolean isModif = currentAcces.hasModify(MODULE);
        boolean isCreate = currentAcces.hasCreate(MODULE);
        if (!isModif && !isCreate) {
            redirectToListe(request, response, false,
                    "Droit de réaménagement requis (création ou modification).");
            return;
        }

        if (projetIdDest == null) {
            projetIdDest = projetIdSource;
        }
        if (typeReam == null) {
            typeReam = projetIdSource.equals(projetIdDest) ? "INTRA" : "INTER";
        }

        long montantTotal = parseLong(montantTotalS);

        String[] sensTab    = request.getParameterValues("sens[]");
        String[] projetIds  = request.getParameterValues("projetId[]");
        String[] alineaIds  = request.getParameterValues("alineaId[]");
        String[] mouvements = request.getParameterValues("montantMouvement[]");

        if (sensTab == null || projetIds == null || alineaIds == null || mouvements == null) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Aucune ligne fournie.");
            return;
        }
        if (sensTab.length != projetIds.length
                || sensTab.length != alineaIds.length
                || sensTab.length != mouvements.length) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Incohérence dans les lignes.");
            return;
        }

        Map<String, List<String>> alineasSourceParProjet = new LinkedHashMap<>();
        Map<String, List<String>> alineasDestParProjet   = new LinkedHashMap<>();
        Map<String, Long> montantSourceParAlinea          = new LinkedHashMap<>();
        Map<String, Long> montantDestParAlinea            = new LinkedHashMap<>();
        long sommeSource = 0;
        long sommeDest   = 0;
        for (int i = 0; i < sensTab.length; i++) {
            String sens  = trim(sensTab[i]);
            String pid   = trim(projetIds[i]);
            String alS   = trim(alineaIds[i]);
            long montant = parseLong(mouvements[i]);

            if (pid == null || alS == null || montant <= 0) continue;

            String cle = pid + "|" + alS;

            if ("SOURCE".equalsIgnoreCase(sens)) {
                alineasSourceParProjet
                        .computeIfAbsent(pid, k -> new ArrayList<>())
                        .add(alS);
                montantSourceParAlinea.put(cle, montant);
                sommeSource += montant;
            } else if ("DEST".equalsIgnoreCase(sens)) {
                alineasDestParProjet
                        .computeIfAbsent(pid, k -> new ArrayList<>())
                        .add(alS);
                montantDestParAlinea.put(cle, montant);
                sommeDest += montant;
            }
        }

        if (alineasSourceParProjet.isEmpty()) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Aucune désaffectation saisie.");
            return;
        }
        if (alineasDestParProjet.isEmpty()) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Aucune affectation saisie.");
            return;
        }
        if (sommeSource != sommeDest) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Déséquilibre : sources=" + sommeSource + " / destinations=" + sommeDest);
            return;
        }
        if (sommeSource <= 0) {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Montant total nul.");
            return;
        }
        if (montantTotal <= 0) {
            montantTotal = sommeSource;
        }
        boolean ok;
        try {
            ok = reamenagementData.executerMultiProjets(
                    projetIdSource,
                    projetIdDest,
                    exercice,
                    typeReam,
                    alineasSourceParProjet,
                    alineasDestParProjet,
                    montantSourceParAlinea,
                    montantDestParAlinea,
                    montantTotal,
                    motif,
                    safe(currentUser.getEmail(), currentUser.getNom()));
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur executerMultiProjets", e);
            ok = false;
        }

        if (ok) {
            redirectToListe(request, response, true,
                    "Réaménagement effectué avec succès.");
        } else {
            redirectToForm(request, response, false, exercice, projetIdSource,
                    "Échec du réaménagement. Vérifiez les alinéas et les montants.");
        }
        LOGGER.info(() -> "[HandlerReamenagement] doPost() END");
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

    private void redirectToListe(HttpServletRequest request, HttpServletResponse response,
                                 boolean success, String message) throws IOException {

        if (success) Flash.success(request, message);
        else         Flash.error(request, message);

        String url = request.getContextPath() + PAGE_LISTE;

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", url);

        LOGGER.info(() -> "[HandlerReamenagement] redirect LISTE → " + url);
        response.flushBuffer();
    }

    private void redirectToForm(HttpServletRequest request, HttpServletResponse response,
                                boolean success, String exercice, String projetIdSource,
                                String message) throws IOException {

        if (success) Flash.success(request, message);
        else         Flash.error(request, message);

        StringBuilder url = new StringBuilder(request.getContextPath())
                .append(PAGE_FORM);
        StringBuilder q = new StringBuilder();
        if (exercice != null && !exercice.isBlank()) {
            q.append("exercice=").append(encode(exercice));
        }
        if (projetIdSource != null && !projetIdSource.isBlank()) {
            if (q.length() > 0) q.append("&");
            q.append("projetIdSource=").append(encode(projetIdSource));
        }
        if (q.length() > 0) url.append("?").append(q);

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", url.toString());

        LOGGER.info(() -> "[HandlerReamenagement] redirect FORM → " + url);
        response.flushBuffer();
    }

    private void redirectToForm(HttpServletRequest request, HttpServletResponse response,
                                boolean success, String message) throws IOException {
        if (success) Flash.success(request, message);
        else         Flash.error(request, message);

        String url = request.getContextPath() + PAGE_FORM;
        response.setHeader("Cache-Control", "no-store");
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", url);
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

    // ============================================================
    //  ✅ Résolution dynamique du thème (pattern partagé)
    // ============================================================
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

    // ============================================================
    //  Helpers (inchangés)
    // ============================================================
    private String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private long parseLong(String s) {
        if (s == null) return 0;
        try {
            String t = s.replace(",", "")
                        .replace(" ", "")
                        .replace("\u00A0", "")
                        .replace("\u202F", "")
                        .trim();
            if (t.isEmpty()) return 0;
            if (t.contains(",") && t.contains(".")) {
                int lastComma = t.lastIndexOf(',');
                int lastDot = t.lastIndexOf('.');
                if (lastComma > lastDot) {
                    t = t.replace(".", "").replace(",", ".");
                } else {
                    t = t.replace(",", "");
                }
            } else if (t.contains(",")) {
                String[] parts = t.split(",");
                if (parts.length == 2 && parts[1].length() <= 2) {
                    t = parts[0] + "." + parts[1];
                } else {
                    t = t.replace(",", "");
                }
            }
            return (long) Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}