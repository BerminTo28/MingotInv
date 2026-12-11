import java.io.IOException;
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

@WebServlet("/ui-formulaire-activites")
public class UIFormulaireActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIFormulaireActivites.class.getName());

    private static final String SESSION_THEME_DEFINED = "themeDefined";
    private static final String SESSION_THEME_CONFIG = "themeConfig";
    private static final String SESSION_CSRF = "csrfToken";
    private static final String SESSION_USER = "currentUser";

    private static final String API_ACTIVITES = "/api/activites";

    private NomProjetData nomProjetData;

    @Override
    public void init() throws ServletException {
        super.init();
        nomProjetData = new NomProjetData();
        LOGGER.info("[UIFormulaireActivites] Initialisé (avec NomProjetData).");
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        String requestId = UUID.randomUUID().toString();
        response.setHeader("X-Request-ID", requestId);

        preparerReponse(response);

        LOGGER.info("[" + requestId + "] [UIFormulaireActivites] GET " + request.getRequestURI());

        // ---------- SESSION ----------
        HttpSession session = request.getSession(false);

        if (session == null) {
            LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] Session absente.");
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Session expirée. Veuillez vous reconnecter.");
            return;
        }

        Object utilisateur = session.getAttribute(SESSION_USER);
        String creePar = utilisateur == null ? "" : utilisateur.toString();

        String csrfToken = (String) session.getAttribute(SESSION_CSRF);

        if (csrfToken == null || csrfToken.isBlank()) {
            LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] CSRF absent.");
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Session de sécurité invalide.");
            return;
        }

        // ---------- PARAMÈTRES ----------
        String projetId = request.getParameter("projetId");
        String mode = request.getParameter("mode");
        String activiteId = request.getParameter("id");
        String nom = request.getParameter("nom");

        if (mode == null || mode.isBlank()) {
            mode = "ajouter";
        }
        mode = mode.trim().toLowerCase();

        if (!mode.equals("ajouter") && !mode.equals("modifier")) {
            LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] Mode invalide : " + mode);
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Mode de formulaire invalide.");
            return;
        }

        // ---------- THÈME ----------
        ThemeDefined theme = obtenirTheme(session);

        // ---------- SÉLECTION DE PROJET SI PROJET_ID ABSENT ----------
        if (projetId == null || projetId.isBlank()) {
            LOGGER.info("[" + requestId + "] [UIFormulaireActivites] Aucun projet spécifié. Affichage du sélecteur à filtres (Année, Ministère, Projet).");
            List<NomProjet> projets = nomProjetData.findAll();
        String html = renderSelectionPage(request.getContextPath(), projets, csrfToken, creePar, requestId, theme);
        response.getWriter().write(html);
        response.getWriter().flush();
        return;
        }

        projetId = projetId.trim();

        try {
            Constantes.validerProjetId(projetId);
        } catch (IllegalArgumentException e) {
            LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] projetId invalide (format) : " + projetId + " — " + e.getMessage());
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Identifiant de projet invalide : " + e.getMessage());
            return;
        }

        try {
            if (!nomProjetData.exists(projetId)) {
                LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] Projet inexistant : " + projetId);
                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Le projet " + projetId + " n'existe pas. Créez-le d'abord.");
                return;
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "[" + requestId + "] [UIFormulaireActivites] Erreur vérification projet : " + projetId, e);
            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de vérifier l'existence du projet.");
            return;
        }

        // ---------- VALIDATION ACTIVITÉ (mode modifier) ----------
        if ("modifier".equals(mode)) {

            if (activiteId == null || activiteId.isBlank()) {
                LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] activiteId manquant en mode modifier.");
                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Identifiant de l'activité obligatoire.");
                return;
            }

            try {
                long id = Long.parseLong(activiteId.trim());
                if (id <= 0) {
                    throw new NumberFormatException();
                }
                activiteId = String.valueOf(id);
            } catch (NumberFormatException e) {
                LOGGER.warning("[" + requestId + "] [UIFormulaireActivites] activiteId invalide : " + activiteId);
                response.sendError(
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Identifiant de l'activité invalide.");
                return;
            }

            if (nom == null) {
                nom = "";
            }
        } else {
            activiteId = "";
            nom = "";
        }

        // ---------- RENDU FORMULAIRE ACTIVITÉS ----------
        String html = renderPage(
                request.getContextPath(),
                projetId,
                mode,
                activiteId,
                nom,
                csrfToken,
                creePar,
                requestId,
                theme
        );

        response.getWriter().write(html);
        response.getWriter().flush();

        LOGGER.info("[" + requestId + "] [UIFormulaireActivites] Formulaire affiché"
                + " | Projet : " + projetId
                + " | Mode : " + mode
                + " | Utilisateur : " + creePar
                + " | Activité : " + (activiteId.isBlank() ? "-" : activiteId));
    }

    private void preparerReponse(HttpServletResponse response) {
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
    }

    private ThemeDefined obtenirTheme(HttpSession session) {
        Object valeurTheme = session.getAttribute(SESSION_THEME_DEFINED);
        if (valeurTheme instanceof ThemeDefined theme) {
            return theme;
        }
        Object valeurConfig = session.getAttribute(SESSION_THEME_CONFIG);
        if (valeurConfig instanceof ThemeConfig config) {
            return config.toThemeDefined();
        }
        return ThemeDefined.parDefaut();
    }

    private String renderSelectionPage(
            String contextPath,
            List<NomProjet> projets,
            String csrfToken,
            String creePar,
            String requestId,
            ThemeDefined theme) {

        StringBuilder jsonProjets = new StringBuilder("[");
        for (int i = 0; i < projets.size(); i++) {
            NomProjet p = projets.get(i);
            if (i > 0) jsonProjets.append(",");
            String codeMin = (p.getProjetId() != null && p.getProjetId().length() >= 4) ? p.getProjetId().substring(0, 4) : "";
            String libMin = Constantes.getLibelleFromCode(codeMin);
            if (libMin == null) libMin = codeMin;
            jsonProjets.append("{")
                .append("\"projetId\":\"").append(escapeJson(p.getProjetId())).append("\",")
                .append("\"nomProjet\":\"").append(escapeJson(p.getNomProjet())).append("\",")
                .append("\"anneeFiscale\":\"").append(escapeJson(p.getAnneeFiscale())).append("\",")
                .append("\"codeMinistere\":\"").append(escapeJson(codeMin)).append("\",")
                .append("\"libelleMinistere\":\"").append(escapeJson(libMin)).append("\"")
                .append("}");
        }
        jsonProjets.append("]");

        StringBuilder sb = new StringBuilder(16000);
        sb.append("<!DOCTYPE html><html lang='fr'><head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<title>Sélection du projet - DASIP</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>");
        sb.append("<style>");
        sb.append(theme == null ? ThemeDefined.parDefaut().toCss() : theme.toCss());
        sb.append(UIFormulaireActivitesStyles.css());
        sb.append("""
            .selection-card { max-width: 650px; margin: 40px auto; padding: 28px; background: var(--card); border: 1px solid var(--border); border-radius: var(--radius); box-shadow: 0 12px 35px var(--shadow); }
            .selection-card h2 { margin-top: 0; font-size: 20px; font-weight: 800; color: var(--text); }
            .selection-card p { color: var(--muted); font-size: 12px; margin-bottom: 20px; }
            .filter-row { display: flex; flex-direction: column; gap: 14px; margin-bottom: 20px; }
            .filter-group { display: flex; flex-direction: column; gap: 6px; }
            .filter-group label { font-size: 11px; font-weight: 800; text-transform: uppercase; color: var(--muted); letter-spacing: .5px; }
            .filter-group select { width: 100%; height: 42px; padding: 0 12px; border: 1px solid var(--border); border-radius: var(--radius-small); background: var(--bg); color: var(--text); font-size: 13px; outline: none; }
            .filter-group select:focus { border-color: var(--primary); box-shadow: 0 0 0 3px color-mix(in srgb, var(--primary) 12%, transparent); }
            .selection-actions { display: flex; justify-content: flex-end; gap: 10px; border-top: 1px solid var(--border); padding-top: 18px; }
        """);
        sb.append("</style></head><body>");
        sb.append("<main class='activity-form-page'>");
        sb.append("<div class='selection-card'>");
        sb.append("<h2>Sélectionnez un projet</h2>");
        sb.append("<p>Veuillez filtrer par année fiscale, ministère et projet depuis la table des projets pour gérer les activités.</p>");
        
        sb.append("<div class='filter-row'>");
        
        // 1. Année fiscale
        sb.append("<div class='filter-group'>");
        sb.append("<label for='sel-annee'>1. Année fiscale</label>");
        sb.append("<select id='sel-annee'><option value=''>-- Toutes les années --</option></select>");
        sb.append("</div>");

        // 2. Ministère
        sb.append("<div class='filter-group'>");
        sb.append("<label for='sel-ministere'>2. Ministère</label>");
        sb.append("<select id='sel-ministere' disabled><option value=''>-- Tous les ministères --</option></select>");
        sb.append("</div>");

        // 3. Projet
        sb.append("<div class='filter-group'>");
        sb.append("<label for='sel-projet'>3. Projet <span class='required'>*</span></label>");
        sb.append("<select id='sel-projet' disabled><option value=''>-- Sélectionnez un projet --</option></select>");
        sb.append("</div>");

        sb.append("</div>");

        sb.append("<div class='selection-actions'>");
        sb.append("<button type='button' id='btn-continuer' class='btn btn-primary' disabled>Continuer vers les activités</button>");
        sb.append("</div>");

        sb.append("</div></main>");

        sb.append("<script>");
        sb.append("const PROJETS = ").append(jsonProjets.toString()).append(";");
        sb.append("""
            document.addEventListener('DOMContentLoaded', () => {
                const selAnnee = document.getElementById('sel-annee');
                const selMinistere = document.getElementById('sel-ministere');
                const selProjet = document.getElementById('sel-projet');
                const btnContinuer = document.getElementById('btn-continuer');

                // Remplir les années uniques
                const annees = [...new Set(PROJETS.map(p => p.anneeFiscale).filter(Boolean))].sort();
                annees.forEach(a => {
                    const opt = document.createElement('option');
                    opt.value = a;
                    opt.textContent = a;
                    selAnnee.appendChild(opt);
                });

                selAnnee.addEventListener('change', () => {
                    const annee = selAnnee.value;
                    selMinistere.innerHTML = '<option value="">-- Tous les ministères --</option>';
                    selProjet.innerHTML = '<option value="">-- Sélectionnez un projet --</option>';
                    selMinistere.disabled = !annee;
                    selProjet.disabled = true;
                    btnContinuer.disabled = true;

                    if (!annee) return;

                    const ministeresFiltres = PROJETS.filter(p => p.anneeFiscale === annee);
                    const ministeresMap = new Map();
                    ministeresFiltres.forEach(p => {
                        if (p.codeMinistere) ministeresMap.set(p.codeMinistere, p.libelleMinistere);
                    });

                    [...ministeresMap.entries()].sort((a,b) => a[1].localeCompare(b[1])).forEach(([code, lib]) => {
                        const opt = document.createElement('option');
                        opt.value = code;
                        opt.textContent = lib;
                        selMinistere.appendChild(opt);
                    });
                });

                selMinistere.addEventListener('change', () => {
                    const annee = selAnnee.value;
                    const minCode = selMinistere.value;
                    selProjet.innerHTML = '<option value="">-- Sélectionnez un projet --</option>';
                    selProjet.disabled = !minCode;
                    btnContinuer.disabled = true;

                    if (!minCode) return;

                    const projetsFiltres = PROJETS.filter(p => p.anneeFiscale === annee && p.codeMinistere === minCode);
                    projetsFiltres.sort((a,b) => (a.projetId + ' ' + a.nomProjet).localeCompare(b.projetId + ' ' + b.nomProjet)).forEach(p => {
                        const opt = document.createElement('option');
                        opt.value = p.projetId;
                        opt.textContent = '[' + p.projetId + '] ' + (p.nomProjet || 'Sans nom');
                        selProjet.appendChild(opt);
                    });
                });

                selProjet.addEventListener('change', () => {
                    btnContinuer.disabled = !selProjet.value;
                });

                btnContinuer.addEventListener('click', () => {
                    const pid = selProjet.value;
                    if (pid) {
                        window.location.href = window.location.pathname + '?projetId=' + encodeURIComponent(pid);
                    }
                });
            });
        """);
        sb.append("</script></body></html>");
        return sb.toString();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", "");
    }

    private String renderPage(
            String contextPath,
            String projetId,
            String mode,
            String activiteId,
            String nom,
            String csrfToken,
            String creePar,
            String requestId,
            ThemeDefined theme) {

        StringBuilder sb = new StringBuilder(16000);

        sb.append("<!DOCTYPE html>");
        sb.append("<html lang='fr'>");
        sb.append("<head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<meta name='color-scheme' content='light dark'>");
        sb.append("<title>");
        sb.append("ajouter".equals(mode)
                ? "Créer les activités d'un projet"
                : "Modifier une activité");
        sb.append(" - DASIP</title>");

        sb.append("<link rel='preconnect' href='https://fonts.googleapis.com'>");
        sb.append("<link rel='preconnect' href='https://fonts.gstatic.com' crossorigin>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>");

        sb.append("<style>");
        sb.append(theme == null ? ThemeDefined.parDefaut().toCss() : theme.toCss());
        sb.append(UIFormulaireActivitesStyles.css());
        sb.append("</style>");
        sb.append("</head>");
        sb.append("<body>");

        sb.append("<main class='activity-form-page'");
        sb.append(" data-context='").append(escapeHtml(contextPath)).append("'");
        sb.append(" data-api='").append(escapeHtml(contextPath + API_ACTIVITES)).append("'");
        sb.append(" data-mode='").append(escapeHtml(mode)).append("'");
        sb.append(" data-projet-id='").append(escapeHtml(projetId)).append("'");
        sb.append(" data-request-id='").append(escapeHtml(requestId)).append("'");
        sb.append(">");

        UIFormulaireActivitesComposants.ajouterFormulaire(
                sb, projetId, mode, activiteId, nom, csrfToken, creePar);

        UIFormulaireActivitesComposants.ajouterNotifications(sb);

        sb.append("</main>");

        sb.append("<script>");
        sb.append(UIFormulaireActivitesScripts.js());
        sb.append("</script>");

        sb.append("</body>");
        sb.append("</html>");

        return sb.toString();
    }

    private static String escapeHtml(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}