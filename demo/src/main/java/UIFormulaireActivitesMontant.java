
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-formulaire-activites-montant")
public class UIFormulaireActivitesMontant extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIFormulaireActivitesMontant.class.getName());

    private static final String TABLE_NAME = "activites_projet";

    private static final String API_ACTIVITES = "/api/activites";

    private static final String UI_LISTE = "/ui-activites-montants";

    private NomProjetData nomProjetData;

    private static final NumberFormat FORMAT_COMPTABLE =
            NumberFormat.getInstance(Locale.US);

    static {
        FORMAT_COMPTABLE.setMinimumFractionDigits(2);
        FORMAT_COMPTABLE.setMaximumFractionDigits(2);
        FORMAT_COMPTABLE.setGroupingUsed(true);
    }

    @Override
    public void init() throws ServletException {
        super.init();
        nomProjetData = new NomProjetData();
    }

    private static String formaterMontant(long montant) {
        return FORMAT_COMPTABLE.format(montant);
    }

    // ============================================================
    // GET
    // ============================================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html;charset=UTF-8");

        response.setHeader(
                "Cache-Control",
                "no-store, no-cache, must-revalidate"
        );

        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");

        HttpSession session = request.getSession(false);

        if (session == null ||
                session.getAttribute("currentUser") == null) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );

            return;
        }

        String csrf = (String) session.getAttribute("csrfToken");

        if (csrf == null || csrf.isBlank()) {

            byte[] raw = new byte[32];

            new java.security.SecureRandom().nextBytes(raw);

            csrf = java.util.Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(raw);

            session.setAttribute("csrfToken", csrf);
        }

        String mode = req(
                request.getParameter("mode"),
                "ajouter"
        );

        String idParam = req(
                request.getParameter("id"),
                ""
        );

        String projetId = req(
                request.getParameter("projetId"),
                ""
        );

        String nom = "";

        long montant = 0;

        // ========================================================
        // CHARGEMENT EN MODE MODIFICATION
        // ========================================================

        if ("modifier".equals(mode)) {

            if (idParam.isBlank()) {

                response.sendRedirect(
                        request.getContextPath() + UI_LISTE
                );

                return;
            }

            try {

                long id = Long.parseLong(idParam);

                try (
                    Connection c =
                            DatabaseConnection.getInstance().getConnection();

                    PreparedStatement ps = c.prepareStatement(
                            "SELECT projet_id, nom_activite, montant " +
                            "FROM " + TABLE_NAME + " WHERE id = ?"
                    )
                ) {

                    ps.setLong(1, id);

                    try (ResultSet rs = ps.executeQuery()) {

                        if (rs.next()) {

                            projetId = rs.getString("projet_id");

                            nom = rs.getString("nom_activite");

                            montant = rs.getLong("montant");

                        } else {

                            response.sendRedirect(
                                    request.getContextPath() +
                                    UI_LISTE +
                                    "?error=" +
                                    encode("Activité introuvable")
                            );

                            return;
                        }
                    }
                }

            } catch (NumberFormatException e) {

                response.sendRedirect(
                        request.getContextPath() + UI_LISTE
                );

                return;

            } catch (SQLException e) {

                LOGGER.log(
                        Level.SEVERE,
                        "Chargement activité échoué",
                        e
                );

                response.sendRedirect(
                        request.getContextPath() +
                        UI_LISTE +
                        "?error=" +
                        encode("Erreur de chargement")
                );

                return;
            }
        }

        // ========================================================
        // SELECTION DU PROJET
        // ========================================================

        if (projetId.isBlank() &&
                !"modifier".equals(mode)) {

            List<NomProjet> projets = nomProjetData.findAll();

            response.getWriter().write(
                    renderSelectionPage(
                            request.getContextPath(),
                            projets,
                            csrf
                    )
            );

            response.getWriter().flush();

            return;
        }

        // ========================================================
        // AFFICHAGE DU FORMULAIRE
        // ========================================================

        response.getWriter().write(
                render(
                        request.getContextPath(),
                        csrf,
                        mode,
                        idParam,
                        projetId,
                        nom,
                        montant
                )
        );

        response.getWriter().flush();
    }

    // ============================================================
    // PAGE DE SELECTION DU PROJET
    // ============================================================

    private String renderSelectionPage(
            String ctx,
            List<NomProjet> projets,
            String csrf) {

        StringBuilder jsonProjets = new StringBuilder("[");

        for (int i = 0; i < projets.size(); i++) {

            NomProjet p = projets.get(i);

            if (i > 0) {
                jsonProjets.append(",");
            }

            String codeMin =
                    p.getProjetId() != null &&
                    p.getProjetId().length() >= 4
                            ? p.getProjetId().substring(0, 4)
                            : "";

            String libMin =
                    Constantes.getLibelleFromCode(codeMin);

            if (libMin == null) {
                libMin = codeMin;
            }

            jsonProjets.append("{")

                    .append("\"projetId\":\"")
                    .append(escJson(p.getProjetId()))
                    .append("\",")

                    .append("\"nomProjet\":\"")
                    .append(escJson(p.getNomProjet()))
                    .append("\",")

                    .append("\"anneeFiscale\":\"")
                    .append(escJson(p.getAnneeFiscale()))
                    .append("\",")

                    .append("\"codeMinistere\":\"")
                    .append(escJson(codeMin))
                    .append("\",")

                    .append("\"libelleMinistere\":\"")
                    .append(escJson(libMin))
                    .append("\"")

                    .append("}");
        }

        jsonProjets.append("]");

        StringBuilder sb = new StringBuilder(12000);

        sb.append("<!DOCTYPE html><html lang=\"fr\"><head>");

        sb.append("<meta charset=\"UTF-8\">");

        sb.append(
                "<meta name=\"viewport\" " +
                "content=\"width=device-width, initial-scale=1.0\">"
        );

        sb.append("<title>Sélection du projet - DASIP</title>");

        sb.append(
                "<link href=\"https://fonts.googleapis.com/css2?" +
                "family=Inter:wght@400;500;600;700;800&display=swap\" " +
                "rel=\"stylesheet\">"
        );

        sb.append("<style>");

        sb.append(ThemeDefined.parDefaut().toCss());

        sb.append(css());

        sb.append("""
            .selection-card {
                width: min(650px, 100%);
                margin: 40px auto;
                padding: 28px;
                background: var(--color-card-bg);
                border: 1px solid var(--color-border);
                border-radius: 14px;
                box-shadow: 0 12px 35px var(--color-shadow);
            }

            .selection-card h1 {
                font-size: 20px;
                font-weight: 800;
                margin-bottom: 8px;
            }

            .selection-card p {
                color: var(--color-text-secondary);
                font-size: 12px;
                margin-bottom: 20px;
            }

            .filter-row {
                display: flex;
                flex-direction: column;
                gap: 14px;
                margin-bottom: 20px;
            }

            .filter-group {
                display: flex;
                flex-direction: column;
                gap: 6px;
            }

            .filter-group label {
                font-size: 11px;
                font-weight: 800;
                text-transform: uppercase;
                color: var(--color-text-secondary);
                letter-spacing: .5px;
            }

            .filter-group select {
                width: 100%;
                height: 42px;
                padding: 0 12px;
                border: 1.5px solid var(--color-border);
                border-radius: 9px;
                background: var(--color-background);
                color: var(--color-text-primary);
                font-size: 13px;
                outline: none;
            }

            .filter-group select:focus {
                border-color: var(--color-primary);
                box-shadow: 0 0 0 3px
                    color-mix(in srgb, var(--color-primary) 18%, transparent);
            }
        """);

        sb.append("</style></head><body>");

        sb.append("<main class=\"form-page\">");

        sb.append("<div class=\"selection-card\">");

        sb.append("<h1>Sélectionnez un projet</h1>");

        sb.append(
                "<p>Veuillez filtrer par année fiscale, ministère " +
                "et projet pour créer une activité.</p>"
        );

        sb.append("<div class=\"filter-row\">");

        sb.append("<div class=\"filter-group\">");

        sb.append("<label for=\"sel-annee\">1. Année fiscale</label>");

        sb.append(
                "<select id=\"sel-annee\">" +
                "<option value=\"\">-- Toutes les années --</option>" +
                "</select>"
        );

        sb.append("</div>");

        sb.append("<div class=\"filter-group\">");

        sb.append("<label for=\"sel-ministere\">2. Ministère</label>");

        sb.append(
                "<select id=\"sel-ministere\" disabled>" +
                "<option value=\"\">-- Tous les ministères --</option>" +
                "</select>"
        );

        sb.append("</div>");

        sb.append("<div class=\"filter-group\">");

        sb.append("<label for=\"sel-projet\">3. Projet <span class=\"req\">*</span></label>");

        sb.append(
                "<select id=\"sel-projet\" disabled>" +
                "<option value=\"\">-- Sélectionnez un projet --</option>" +
                "</select>"
        );

        sb.append("</div>");

        sb.append("</div>");

        sb.append("<div class=\"actions\">");

        sb.append("<a class=\"btn btn-ghost\" href=\"")
          .append(esc(ctx + UI_LISTE))
          .append("\">Retour</a>");

        sb.append(
                "<button type=\"button\" id=\"btn-continuer\" " +
                "class=\"btn btn-primary\" disabled>Continuer</button>"
        );

        sb.append("</div>");

        sb.append("</div>");

        sb.append("</main>");

        sb.append("<script>");

        sb.append("const PROJETS = ")
          .append(jsonProjets)
          .append(";");

        sb.append("const CONTEXT_PATH = ")
          .append(toJsString(ctx))
          .append(";");

        sb.append("const UI_LISTE = ")
          .append(toJsString(ctx + UI_LISTE))
          .append(";");

        sb.append("""
            document.addEventListener('DOMContentLoaded', () => {

                const selAnnee = document.getElementById('sel-annee');
                const selMinistere = document.getElementById('sel-ministere');
                const selProjet = document.getElementById('sel-projet');
                const btnContinuer = document.getElementById('btn-continuer');

                const annees = [
                    ...new Set(
                        PROJETS.map(p => p.anneeFiscale).filter(Boolean)
                    )
                ].sort();

                annees.forEach(a => {

                    const opt = document.createElement('option');

                    opt.value = a;
                    opt.textContent = a;

                    selAnnee.appendChild(opt);
                });

                selAnnee.addEventListener('change', () => {

                    const annee = selAnnee.value;

                    selMinistere.innerHTML =
                        '<option value="">-- Tous les ministères --</option>';

                    selProjet.innerHTML =
                        '<option value="">-- Sélectionnez un projet --</option>';

                    selMinistere.disabled = !annee;
                    selProjet.disabled = true;
                    btnContinuer.disabled = true;

                    if (!annee) return;

                    const ministeresMap = new Map();

                    PROJETS
                        .filter(p => p.anneeFiscale === annee)
                        .forEach(p => {

                            if (p.codeMinistere) {

                                ministeresMap.set(
                                    p.codeMinistere,
                                    p.libelleMinistere
                                );
                            }
                        });

                    [...ministeresMap.entries()]
                        .sort((a, b) => a[1].localeCompare(b[1]))
                        .forEach(([code, lib]) => {

                            const opt = document.createElement('option');

                            opt.value = code;
                            opt.textContent = lib;

                            selMinistere.appendChild(opt);
                        });
                });

                selMinistere.addEventListener('change', () => {

                    const annee = selAnnee.value;
                    const minCode = selMinistere.value;

                    selProjet.innerHTML =
                        '<option value="">-- Sélectionnez un projet --</option>';

                    selProjet.disabled = !minCode;
                    btnContinuer.disabled = true;

                    if (!minCode) return;

                    PROJETS
                        .filter(p =>
                            p.anneeFiscale === annee &&
                            p.codeMinistere === minCode
                        )
                        .sort((a, b) =>
                            (a.projetId + ' ' + a.nomProjet)
                                .localeCompare(b.projetId + ' ' + b.nomProjet)
                        )
                        .forEach(p => {

                            const opt = document.createElement('option');

                            opt.value = p.projetId;

                            opt.textContent =
                                '[' + p.projetId + '] ' +
                                (p.nomProjet || 'Sans nom');

                            selProjet.appendChild(opt);
                        });
                });

                selProjet.addEventListener('change', () => {

                    btnContinuer.disabled = !selProjet.value;
                });

                btnContinuer.addEventListener('click', () => {

                    const pid = selProjet.value;

                    if (!pid) return;

                    const url =
                        window.location.pathname +
                        '?projetId=' +
                        encodeURIComponent(pid);

                    window.location.href = url;
                });

            });
        """);

        sb.append("</script></body></html>");

        return sb.toString();
    }

    // ============================================================
    // FORMULAIRE AJOUT / MODIFICATION
    // ============================================================

    private String render(
            String ctx,
            String csrf,
            String mode,
            String id,
            String projetId,
            String nom,
            long montant) {

        StringBuilder sb = new StringBuilder(12000);

        boolean edition = "modifier".equals(mode);

        String titre = edition
                ? "Modifier l’activité"
                : "Nouvelle activité";

        sb.append("<!DOCTYPE html><html lang=\"fr\"><head>");

        sb.append("<meta charset=\"UTF-8\">");

        sb.append(
                "<meta name=\"viewport\" " +
                "content=\"width=device-width, initial-scale=1.0\">"
        );

        sb.append(
                "<meta name=\"color-scheme\" content=\"light dark\">"
        );

        sb.append("<title>")
          .append(titre)
          .append(" - DASIP</title>");

        sb.append(
                "<link href=\"https://fonts.googleapis.com/css2?" +
                "family=Inter:wght@400;500;600;700;800&display=swap\" " +
                "rel=\"stylesheet\">"
        );

        sb.append("<style>");

        sb.append(ThemeDefined.parDefaut().toCss());

        sb.append(css());

        sb.append("</style></head><body>");

        sb.append("<main class=\"form-page\" id=\"app\"");

        sb.append(" data-api=\"")
          .append(esc(ctx + API_ACTIVITES))
          .append("\"");

        sb.append(" data-retour=\"")
          .append(esc(ctx + UI_LISTE))
          .append("\"");

        sb.append(" data-csrf=\"")
          .append(esc(csrf))
          .append("\"");

        sb.append(" data-mode=\"")
          .append(edition ? "modifier" : "ajouter")
          .append("\"");

        sb.append(" data-id=\"")
          .append(esc(id))
          .append("\"");

        sb.append(" data-context-path=\"")
          .append(esc(ctx))
          .append("\">");

        sb.append("<h1>")
          .append(titre)
          .append("</h1>");

        sb.append("<form id=\"form\" class=\"card\" novalidate>");

        // Projet

        sb.append("<div class=\"field\">");

        sb.append(
                "<label for=\"projetId\">" +
                "Projet <span class=\"req\">*</span></label>"
        );

        sb.append(
                "<input id=\"projetId\" name=\"projetId\" " +
                "type=\"text\" required maxlength=\"50\""
        );

        sb.append(" value=\"")
          .append(esc(projetId))
          .append("\"");

        sb.append(" placeholder=\"Identifiant du projet\"");

        if (edition) {
            sb.append(" readonly");
        }

        sb.append(">");

        if (!edition) {

            sb.append(
                    "<small class=\"hint\">" +
                    "<a href=\""
            );

            sb.append(esc(ctx + "/ui-formulaire-activites-montant"));

            sb.append("\">🔄 Changer de projet</a></small>");
        }

        sb.append("</div>");

        // Nom activité

        sb.append("<div class=\"field\">");

        sb.append(
                "<label for=\"nom\">" +
                "Nom de l’activité <span class=\"req\">*</span></label>"
        );

        sb.append(
                "<input id=\"nom\" name=\"nom\" type=\"text\" " +
                "required maxlength=\"255\""
        );

        sb.append(" value=\"")
          .append(esc(nom))
          .append("\"");

        sb.append(" placeholder=\"Description de l’activité\">");

        sb.append("</div>");

        // Montant

        sb.append("<div class=\"field\">");

        sb.append(
                "<label for=\"montant\">" +
                "Montant (HTG) <span class=\"req\">*</span></label>"
        );

        sb.append(
                "<input id=\"montant\" name=\"montant\" " +
                "type=\"text\" required inputmode=\"decimal\" " +
                "autocomplete=\"off\""
        );

        sb.append(" value=\"")
          .append(esc(formaterMontant(montant)))
          .append("\"");

        sb.append(" placeholder=\"0.00\">");

        sb.append(
                "<small class=\"hint\">" +
                "Format : 1,250,000.00 HTG</small>"
        );

        sb.append("</div>");

        sb.append(
                "<div id=\"err\" class=\"error\" " +
                "style=\"display:none;\"></div>"
        );

        // Actions

        sb.append("<div class=\"actions\">");

        sb.append("<a class=\"btn btn-ghost\" href=\"")
          .append(esc(ctx + UI_LISTE))
          .append("\">Annuler</a>");

        sb.append(
                "<button type=\"submit\" class=\"btn btn-primary\" " +
                "id=\"submit\">"
        );

        sb.append(
                edition
                        ? "💾 Enregistrer"
                        : "➕ Créer l’activité"
        );

        sb.append("</button>");

        sb.append("</div>");

        sb.append("</form>");

        sb.append("<div id=\"toast-container\" class=\"toast-container\"></div>");

        sb.append("</main>");

        sb.append("<script>")
          .append(script())
          .append("</script>");

        sb.append("</body></html>");

        return sb.toString();
    }

    // ============================================================
    // CSS
    // ============================================================

    private String css() {

        return """

            * {
                box-sizing: border-box;
            }

            html,
            body {
                margin: 0;
                width: 100%;
                min-height: 100%;
                font-family: Inter, 'Segoe UI', Arial, sans-serif;
                background: var(--color-background);
                color: var(--color-text-primary);
                min-height: 100vh;
                min-height: 100dvh;
            }

            .form-page {
                width: 100%;
                min-height: 100vh;
                min-height: 100dvh;
                margin: 0;
                padding: 20px;
                display: flex;
                flex-direction: column;
                gap: 18px;
            }

            h1 {
                font-size: 22px;
                font-weight: 800;
                margin: 0;
            }

            .card {
                width: 100%;
                background: var(--color-card-bg);
                border: 1px solid var(--color-border);
                border-radius: 14px;
                padding: 22px;
                box-shadow: 0 4px 18px var(--color-shadow);
                display: grid;
                grid-template-columns: repeat(3, minmax(0, 1fr));
                gap: 18px;
            }

            .field {
                display: flex;
                flex-direction: column;
                gap: 5px;
                min-width: 0;
            }

            .field label {
                font-size: 11px;
                font-weight: 800;
                letter-spacing: .6px;
                text-transform: uppercase;
                color: var(--color-text-secondary);
            }

            .req {
                color: var(--color-error);
            }

            .hint {
                font-size: 11px;
                color: var(--color-text-secondary);
                font-style: italic;
            }

            .field input {
                width: 100%;
                height: 42px;
                padding: 0 12px;
                border: 1.5px solid var(--color-border);
                border-radius: 9px;
                background: var(--color-background);
                color: var(--color-text-primary);
                font-size: 13px;
                outline: none;
                font-variant-numeric: tabular-nums;
                transition: border-color .15s ease,
                            box-shadow .15s ease;
            }

            .field input:focus {
                border-color: var(--color-primary);
                background: var(--color-card-bg);
                box-shadow: 0 0 0 3px
                    color-mix(in srgb, var(--color-primary) 18%, transparent);
            }

            .field input[readonly] {
                opacity: .7;
                cursor: not-allowed;
            }

            .actions {
                display: flex;
                justify-content: flex-end;
                gap: 10px;
                padding-top: 12px;
                border-top: 1px solid var(--color-border);
                grid-column: 1 / -1;
            }

            .error {
                grid-column: 1 / -1;
            }

            .btn {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 6px;
                height: 42px;
                padding: 0 18px;
                border: none;
                border-radius: 9px;
                font-size: 12.5px;
                font-weight: 700;
                text-decoration: none;
                cursor: pointer;
                white-space: nowrap;
                transition: transform .15s ease,
                            box-shadow .15s ease,
                            background .15s ease;
            }

            .btn:active:not(:disabled) {
                transform: translateY(1px);
            }

            .btn-primary {
                background: var(--color-primary);
                color: var(--color-white, #fff);
                box-shadow: 0 3px 10px
                    color-mix(in srgb, var(--color-primary) 30%, transparent);
            }

            .btn-primary:hover:not(:disabled) {
                transform: translateY(-1px);
            }

            .btn-primary:disabled {
                opacity: .55;
                cursor: not-allowed;
            }

            .btn-ghost {
                background: var(--color-card-bg);
                color: var(--color-text-primary);
                border: 1px solid var(--color-border);
            }

            .btn-ghost:hover {
                background: color-mix(
                    in srgb,
                    var(--color-primary) 8%,
                    var(--color-card-bg)
                );
                border-color: var(--color-primary);
                color: var(--color-primary);
            }

            .error {
                padding: 10px 14px;
                border-radius: 8px;
                background: color-mix(
                    in srgb,
                    var(--color-error) 12%,
                    transparent
                );
                color: var(--color-error);
                border: 1px solid var(--color-error);
                font-size: 12px;
                font-weight: 600;
            }

            .toast-container {
                position: fixed;
                top: 18px;
                right: 18px;
                z-index: 3000;
                display: flex;
                flex-direction: column;
                gap: 10px;
            }

            .toast {
                padding: 12px 16px;
                border-radius: 10px;
                border-left: 4px solid var(--color-primary);
                background: var(--color-card-bg);
                color: var(--color-text-primary);
                box-shadow: 0 10px 30px var(--color-shadow);
                font-size: 12px;
                font-weight: 600;
            }

            .toast.error {
                border-left-color: var(--color-error);
            }

            @media (max-width: 900px) {

                .card {
                    grid-template-columns: repeat(2, minmax(0, 1fr));
                }
            }

            @media (max-width: 600px) {

                .form-page {
                    padding: 12px;
                }

                .card {
                    grid-template-columns: minmax(0, 1fr);
                    padding: 14px;
                }

                .actions {
                    flex-direction: column-reverse;
                }

                .actions .btn {
                    width: 100%;
                }
            }

            """;
    }

    // ============================================================
    // JAVASCRIPT
    // ============================================================

    private String script() {

        return """

            (() => {

                'use strict';

                const root = document.getElementById('app');

                const API = root.dataset.api;

                const RETOUR = root.dataset.retour;

                const CSRF = root.dataset.csrf;

                const MODE = root.dataset.mode;

                const ID = root.dataset.id;

                const CONTEXT_PATH = root.dataset.contextPath;

                const form = document.getElementById('form');

                const err = document.getElementById('err');

                const btn = document.getElementById('submit');

                const inputMontant =
                    document.getElementById('montant');

                const inputProjet =
                    document.getElementById('projetId');

                const inputNom =
                    document.getElementById('nom');

                // =================================================
                // FORMATAGE
                // =================================================

                const fmtInput = n => {

                    return new Intl.NumberFormat('en-US', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2
                    }).format(Number(n) || 0);
                };

                const parseMontant = str => {

                    if (str == null) return NaN;

                    const cleaned = String(str)
                        .replace(/,/g, '')
                        .replace(/\\s|HTG/gi, '')
                        .trim();

                    if (
                        cleaned === '' ||
                        cleaned === '.' ||
                        cleaned === '-'
                    ) {
                        return NaN;
                    }

                    const n = Number(cleaned);

                    return Number.isFinite(n) ? n : NaN;
                };

                // =================================================
                // ERREURS
                // =================================================

                function afficherErreur(message) {

                    err.textContent = message;

                    err.style.display = 'block';

                    err.scrollIntoView({
                        behavior: 'smooth',
                        block: 'nearest'
                    });
                }

                function masquerErreur() {

                    err.textContent = '';

                    err.style.display = 'none';
                }

                // =================================================
                // MONTANT
                // =================================================

                inputMontant.addEventListener('blur', () => {

                    const n = parseMontant(inputMontant.value);

                    if (
                        Number.isFinite(n) &&
                        n >= 0
                    ) {

                        inputMontant.value = fmtInput(n);
                    }
                });

                // =================================================
                // RETOUR VERS LA PAGE PRINCIPALE
                // =================================================

                function retournerApresEnregistrement(projetId) {

                    // Le formulaire a été ouvert depuis la liste.
                    if (
                        window.opener &&
                        !window.opener.closed
                    ) {

                        try {

                            window.opener.postMessage(
                                {
                                    type: 'ACTIVITE_MODIFIEE',
                                    projetId: projetId
                                },
                                window.location.origin
                            );

                            // La fenêtre principale actualisera
                            // automatiquement ses données.
                            window.close();

                            return;

                        } catch (e) {

                            console.error(
                                'Transmission au parent impossible :',
                                e
                            );
                        }
                    }

                    // Ouverture directe du formulaire :
                    // retour normal vers la liste.
                    window.location.replace(RETOUR);
                }

                // =================================================
                // ENREGISTREMENT
                // =================================================

                form.addEventListener('submit', async e => {

                    e.preventDefault();

                    masquerErreur();

                    const projetId =
                        inputProjet.value.trim();

                    const nom =
                        inputNom.value.trim();

                    const montant =
                        parseMontant(inputMontant.value);

                    // Validation
                    if (!projetId) {

                        afficherErreur(
                            'Veuillez sélectionner un projet.'
                        );

                        inputProjet.focus();

                        return;
                    }

                    if (!nom) {

                        afficherErreur(
                            'Veuillez saisir le nom de l’activité.'
                        );

                        inputNom.focus();

                        return;
                    }

                    if (
                        !Number.isFinite(montant) ||
                        montant < 0
                    ) {

                        afficherErreur(
                            'Veuillez saisir un montant valide et positif.'
                        );

                        inputMontant.focus();

                        return;
                    }

                    btn.disabled = true;

                    const label = btn.textContent;

                    btn.textContent = '⏳ Enregistrement…';

                    try {

                        const isEdit = MODE === 'modifier';

                        const url = isEdit
                            ? API + '?id=' + encodeURIComponent(ID)
                            : API;

                        const method = isEdit ? 'PUT' : 'POST';

                        const montantEntier = Math.round(montant);

                        const body = isEdit

                            ? JSON.stringify({
                                id: Number(ID),
                                projetId: projetId,
                                nom: nom,
                                montant: montantEntier
                            })

                            : JSON.stringify({
                                projetId: projetId,
                                nom: nom,
                                montant: montantEntier
                            });

                        const r = await fetch(url, {

                            method: method,

                            credentials: 'same-origin',

                            cache: 'no-store',

                            headers: {

                                'Content-Type': 'application/json',

                                'Accept': 'application/json',

                                'X-CSRF-Token': CSRF
                            },

                            body: body
                        });

                        const data = await r.json();

                        if (!r.ok || !data.succes) {

                            throw new Error(
                                data.message ||
                                'Enregistrement impossible.'
                            );
                        }

                        // IMPORTANT :
                        // On ne retourne vers la liste qu'après
                        // confirmation effective du serveur.

                        retournerApresEnregistrement(projetId);

                    } catch (ex) {

                        afficherErreur(
                            ex.message ||
                            'Une erreur est survenue pendant l’enregistrement.'
                        );

                        btn.disabled = false;

                        btn.textContent = label;
                    }
                });

            })();

            """;
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================

    private static String req(String v, String d) {

        return (v == null || v.isBlank())
                ? d
                : v.trim();
    }

    private static String esc(String s) {

        if (s == null) {
            return "";
        }

        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String escJson(String s) {

        if (s == null) {
            return "";
        }

        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", "");
    }

    private static String toJsString(String s) {

        if (s == null) {
            return "\"\"";
        }

        String value = s
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\u003c")
                .replace(">", "\\u003e")
                .replace("&", "\\u0026");

        return "\"" + value + "\"";
    }

    private static String encode(String s) {

        return java.net.URLEncoder.encode(
                s,
                java.nio.charset.StandardCharsets.UTF_8
        );
    }
}
