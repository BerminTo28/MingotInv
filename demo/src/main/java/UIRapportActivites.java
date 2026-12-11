import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-rapports-activites")
public class UIRapportActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIRapportActivites.class.getName());

    private static final String MODULE     = "rapports";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    /** Dashboard des rapports d'activités (cible des boutons « Dashboard »). */
    private static final String URL_DASHBOARD = "/ui-dashboard-rapport-activites";

    private static final SecureRandom RNG = new SecureRandom();

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UIRapportActivites.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                redirectTo(request, response,
                        "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser   = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);

            if (currentUser == null
                    || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                redirectTo(request, response,
                        "/?error=" + encode("Accès refusé"));
                return;
            }

            boolean canCreate = currentAcces.hasCreate(MODULE);
            boolean canModify = currentAcces.hasModify(MODULE);
            boolean canDelete = currentAcces.hasDelete(MODULE);

            // Paramètres déjà décodés par le conteneur.
            String success = request.getParameter("success");
            String error   = request.getParameter("error");

            String filtreTheme = trimOrNull(request.getParameter("theme"));
            String filtreType  = trimOrNull(request.getParameter("type"));
            String filtreOrg   = trimOrNull(request.getParameter("organisation"));
            String recherche   = trimOrNull(request.getParameter("q"));

            List<RapportActivites> rapports = chargerRapports();

            // Valeurs distinctes pour les filtres (sur l'ensemble des rapports).
            Set<String> themesDistincts = new LinkedHashSet<>();
            Set<String> typesDistincts  = new LinkedHashSet<>();
            Set<String> orgsDistinctes  = new LinkedHashSet<>();

            for (RapportActivites r : rapports) {
                if (r == null) continue;
                ajouterSiNonVide(themesDistincts, r.getThemeActivite());
                ajouterSiNonVide(typesDistincts, r.getTypeActivite());
                ajouterSiNonVide(orgsDistinctes, r.getNomOrganisation());
            }

            List<RapportActivites> filtres = filtrerRapports(
                    rapports, filtreTheme, filtreType, filtreOrg, recherche);

            List<TechnicienFormation> topFormations =
                    calculerTopFormations(filtres);

            String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = resolveTheme(currentUser);

            response.setContentType("text/html;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser,
                        canCreate, canModify, canDelete, csrf,
                        filtreTheme, filtreType, filtreOrg, recherche,
                        new ArrayList<>(themesDistincts),
                        new ArrayList<>(typesDistincts),
                        new ArrayList<>(orgsDistinctes),
                        filtres, rapports.size(), topFormations,
                        success, error, theme);
            }

            LOGGER.info("UIRapportActivites.doGet() END");

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "UIRapportActivites.doGet() ERREUR", e);
            afficherErreurHtml(response, e);
        }
    }


    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Allow", "GET");
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                "Méthode POST non autorisée.");
    }

    private List<RapportActivites> chargerRapports() throws SQLException {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            RapportActivitesData dao = new RapportActivitesData(conn);
            List<RapportActivites> rapports = dao.listerTous();
            return rapports != null ? rapports : new ArrayList<>();
        }
    }

    private void ajouterSiNonVide(Set<String> cible, String valeur) {
        if (valeur != null && !valeur.isBlank()) {
            cible.add(valeur.trim());
        }
    }

    private List<RapportActivites> filtrerRapports(
            List<RapportActivites> source,
            String theme, String type, String org, String recherche) {

        List<RapportActivites> resultat = new ArrayList<>();
        if (source == null) return resultat;

        String q = recherche != null ? recherche.toLowerCase(Locale.ROOT) : null;

        for (RapportActivites r : source) {
            if (r == null) continue;

            if (theme != null
                    && !theme.equalsIgnoreCase(safe(r.getThemeActivite(), "").trim())) {
                continue;
            }
            if (type != null
                    && !type.equalsIgnoreCase(safe(r.getTypeActivite(), "").trim())) {
                continue;
            }
            if (org != null
                    && !org.equalsIgnoreCase(safe(r.getNomOrganisation(), "").trim())) {
                continue;
            }
            if (q != null
                    && !texteRecherchable(r).toLowerCase(Locale.ROOT).contains(q)) {
                continue;
            }
            resultat.add(r);
        }
        return resultat;
    }

    private String texteRecherchable(RapportActivites r) {
        List<String> participants =
                r.getParticipants() != null ? r.getParticipants() : List.of();

        return safe(r.getThemeActivite(), "") + " "
                + safe(r.getDescription(), "") + " "
                + safe(r.getTypeActivite(), "") + " "
                + safe(r.getLieuExecution(), "") + " "
                + safe(r.getNomOrganisation(), "") + " "
                + String.join(" ", participants);
    }


    private record TechnicienFormation(String nom, int nbFormations) {
    }

    private List<TechnicienFormation> calculerTopFormations(
            List<RapportActivites> rapports) {

        if (rapports == null) return new ArrayList<>();

        Map<String, TechnicienFormation> compteurs = new LinkedHashMap<>();

        for (RapportActivites r : rapports) {
            if (r == null || r.getParticipants() == null) continue;

            String type  = safe(r.getTypeActivite(), "").toLowerCase(Locale.ROOT);
            String theme = safe(r.getThemeActivite(), "").toLowerCase(Locale.ROOT);

            if (!type.contains("formation") && !theme.contains("formation")) {
                continue;
            }

            // Un participant n'est compté qu'une fois par rapport.
            Set<String> uniques = new LinkedHashSet<>();
            for (String p : r.getParticipants()) {
                if (p != null && !p.isBlank()) {
                    uniques.add(p.trim());
                }
            }

            for (String nom : uniques) {
                String cle = nom.toLowerCase(Locale.ROOT);
                TechnicienFormation existant = compteurs.get(cle);
                compteurs.put(cle, existant == null
                        ? new TechnicienFormation(nom, 1)
                        : new TechnicienFormation(existant.nom(),
                                existant.nbFormations() + 1));
            }
        }

        List<TechnicienFormation> classement = new ArrayList<>(compteurs.values());
        classement.sort(
                Comparator.comparingInt(TechnicienFormation::nbFormations)
                        .reversed()
                        .thenComparing(TechnicienFormation::nom,
                                String.CASE_INSENSITIVE_ORDER));
        return classement;
    }


    private void printPage(
            PrintWriter out,
            HttpServletRequest request,
            User currentUser,
            boolean canCreate,
            boolean canModify,
            boolean canDelete,
            String csrf,
            String filtreTheme,
            String filtreType,
            String filtreOrg,
            String recherche,
            List<String> themes,
            List<String> types,
            List<String> organisations,
            List<RapportActivites> rapports,
            int totalGlobal,
            List<TechnicienFormation> topFormations,
            String success,
            String error,
            ThemeDefined theme) {

        String ctx = request.getContextPath() == null ? "" : request.getContextPath();

        ThemeConfig.Mode mode = theme.getMode() != null
                ? theme.getMode()
                : ThemeConfig.Mode.LIGHT;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\""
                + mode.name().toLowerCase(Locale.ROOT) + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP — Rapports d'Activités</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");
        out.println("<div class=\"app-container\" id=\"appContainer\">");

        // ---------- Messages ----------
        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ "
                    + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"5000\">❌ "
                    + esc(error) + "</div>");
        }

        // ---------- Filtres ----------
        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"filtresForm\" action=\""
                + esc(ctx) + "/ui-rapports-activites\" class=\"filters-row\">");

        out.println("<input type=\"hidden\" name=\"theme\" id=\"themeInput\" value=\""
                + esc(safe(filtreTheme, "")) + "\">");

        out.println("<div class=\"filter-field filter-field-search\">");
        out.println("<label for=\"searchInput\">Recherche rapide</label>");
        out.println("<input type=\"search\" id=\"searchInput\" name=\"q\" value=\""
                + esc(safe(recherche, "")) + "\" "
                + "placeholder=\"Thème, description, participant, lieu, organisation...\" "
                + "autocomplete=\"off\">");
        out.println("</div>");

        printSelect(out, "typeSelect", "type", "Type d'activité",
                "Tous les types", types, filtreType);
        printSelect(out, "orgSelect", "organisation", "Organisation",
                "Toutes", organisations, filtreOrg);

        out.println("<div class=\"filter-buttons\">");
        out.println("<button type=\"submit\" class=\"btn-3d btn-3d-light\">🔎 Filtrer</button>");
        out.println("<a href=\"" + esc(ctx) + "/ui-rapports-activites\" "
                + "class=\"btn-3d btn-3d-light\">↺ Réinitialiser</a>");
        out.println("<button type=\"button\" id=\"toggleTopFormationsBtn\" "
                + "class=\"btn-3d btn-3d-light\">🏅 Top Formations</button>");
        out.println("<button type=\"button\" id=\"toggleFullscreenBtn\" "
                + "class=\"btn-3d btn-3d-light\" title=\"Plein écran\">⛶ Plein écran</button>");
        out.println("</div>");

        out.println("<div class=\"header-actions\">");
        if (canCreate) {
            out.println("<a href=\"" + esc(ctx) + "/ui-form-rapport-activites\" "
                    + "class=\"btn-3d btn-3d-primary\">+ Nouveau Rapport</a>");
        }
        out.println("<a href=\"" + esc(ctx) + URL_DASHBOARD + "\" "
                + "class=\"btn-3d btn-3d-light\">📊 Dashboard</a>");
        out.println("</div>");

        out.println("</form>");

        // ---------- Pastilles de thèmes ----------
        out.println("<div class=\"theme-pills-bar\" role=\"group\" aria-label=\"Filtres par thème\">");

        boolean allActive = filtreTheme == null || filtreTheme.isBlank();
        out.println("<button type=\"button\" class=\"filter-pill-3d "
                + (allActive ? "active" : "")
                + "\" data-theme-val=\"\">Tous (" + totalGlobal + ")</button>");

        for (String th : themes) {
            boolean active = th.equalsIgnoreCase(safe(filtreTheme, ""));
            out.println("<button type=\"button\" class=\"filter-pill-3d "
                    + (active ? "active" : "")
                    + "\" data-theme-val=\"" + esc(th) + "\">"
                    + esc(th) + "</button>");
        }
        out.println("</div>");
        out.println("</section>");

        // ---------- Top formations ----------
        out.println("<aside class=\"formations-panel\" id=\"formationsPanel\" style=\"display:none;\">");
        out.println("<div class=\"formations-panel-header\">");
        out.println("<h3>🏅 Techniciens ayant participé au plus de formations</h3>");
        out.println("<a href=\"" + esc(ctx) + URL_DASHBOARD + "\" "
                + "class=\"btn-3d btn-3d-light\">Ouvrir le dashboard →</a>");
        out.println("</div>");

        if (topFormations == null || topFormations.isEmpty()) {
            out.println("<p class=\"muted-note\">Aucune participation à une formation enregistrée pour le moment.</p>");
        } else {
            out.println("<div class=\"formations-chips\">");
            int rank = 1;
            for (TechnicienFormation tf : topFormations) {
                out.println("<div class=\"formation-chip\">"
                        + "<span class=\"rank\">#" + rank++ + "</span>"
                        + "<span class=\"name\">" + esc(tf.nom()) + "</span>"
                        + "<span class=\"count\">" + tf.nbFormations() + " formation(s)</span>"
                        + "</div>");
            }
            out.println("</div>");
        }
        out.println("</aside>");

        // ---------- Tableau ----------
        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<div class=\"section-title-group\">");
        out.println("<h2>📋 Rapports d'Activités</h2>");
        if (filtreTheme != null && !filtreTheme.isBlank()) {
            out.println("<span class=\"context-pill\">Thème : " + esc(filtreTheme) + "</span>");
        }
        out.println("</div>");
        out.println("<span class=\"results-count\" id=\"resultsCount\">"
                + rapports.size() + " rapport(s)</span>");
        out.println("</div>");

        out.println("<div class=\"section-body\">");

        // Message « aucun résultat » (visible côté serveur ou via la recherche instantanée).
        out.println("<div class=\"empty-state\" id=\"emptyState\""
                + (rapports.isEmpty() ? "" : " style=\"display:none;\"") + ">");
        out.println("<div class=\"empty-icon\">🗂️</div>");
        out.println("<h2>Aucun rapport d'activité trouvé</h2>");
        out.println("<p>Modifiez vos critères de recherche ou de filtre, "
                + "ou créez un nouveau rapport d'activité.</p>");
        if (canCreate) {
            out.println("<p style=\"margin-top:14px;\"><a class=\"btn-3d btn-3d-primary\" href=\""
                    + esc(ctx) + "/ui-form-rapport-activites\">+ Créer un rapport</a></p>");
        }
        out.println("</div>");

        if (!rapports.isEmpty()) {
            printTable(out, ctx, rapports, csrf, canModify, canDelete);
        }

        out.println("</div>"); // section-body
        out.println("</div>"); // section

        // ---------- Pied de page ----------
        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), ""))
                + "</strong></span>");
        out.println("<span>Total enregistré : <strong>" + totalGlobal + "</strong></span>");
        out.println("</div>");

        out.println("</div>"); // app-container
        printScript(out);
        out.println("</body>");
        out.println("</html>");
    }

    private void printSelect(PrintWriter out, String id, String name,
                             String label, String placeholder,
                             List<String> valeurs, String selection) {

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"" + id + "\">" + esc(label) + "</label>");
        out.println("<select id=\"" + id + "\" name=\"" + name + "\" class=\"auto-submit\">");
        out.println("<option value=\"\">" + esc(placeholder) + "</option>");
        for (String v : valeurs) {
            out.println("<option value=\"" + esc(v) + "\""
                    + (v.equalsIgnoreCase(safe(selection, "")) ? " selected" : "")
                    + ">" + esc(v) + "</option>");
        }
        out.println("</select></div>");
    }

    private void printTable(PrintWriter out, String ctx,
                            List<RapportActivites> rapports, String csrf,
                            boolean canModify, boolean canDelete) {

        boolean actions = canModify || canDelete;

        out.println("<table class=\"data-table\" id=\"rapportsTable\">");
        out.println("<thead><tr>");
        out.println("<th>Thème</th><th>Type</th><th>Période</th><th>Lieu</th>"
                + "<th>Organisation</th><th>Participants</th><th>Document</th>");
        if (actions) {
            out.println("<th class=\"center\">Actions</th>");
        }
        out.println("</tr></thead>");
        out.println("<tbody>");

        for (RapportActivites r : rapports) {
            if (r == null) continue;

            String rapportId = String.valueOf(r.getId());
            List<String> parts =
                    r.getParticipants() != null ? r.getParticipants() : List.of();

            out.println("<tr data-searchable=\""
                    + esc(texteRecherchable(r).toLowerCase(Locale.ROOT)) + "\">");

            out.println("<td><strong>" + esc(safe(r.getThemeActivite(), "—")) + "</strong>"
                    + (r.getDescription() != null && !r.getDescription().isBlank()
                            ? "<div class=\"sub-desc\">" + esc(r.getDescription()) + "</div>"
                            : "")
                    + "</td>");

            out.println("<td><span class=\"badge\">"
                    + esc(safe(r.getTypeActivite(), "—")) + "</span></td>");

            out.println("<td class=\"nowrap\">"
                    + esc(formatPeriode(r.getDateDebut(), r.getDateFin())) + "</td>");

            out.println("<td>" + esc(safe(r.getLieuExecution(), "—")) + "</td>");
            out.println("<td>" + esc(safe(r.getNomOrganisation(), "—")) + "</td>");

            out.println("<td><span class=\"badge badge-soft\">" + parts.size() + "</span> "
                    + esc(parts.isEmpty() ? "—" : String.join(", ", parts)) + "</td>");

            out.println("<td>" + esc(safe(r.getDocumentActivite(), "—")) + "</td>");

            if (actions) {
                out.println("<td class=\"center actions-cell\">");

                if (canModify) {
                    out.println("<a class=\"btn-3d btn-3d-light btn-sm\" href=\""
                            + esc(ctx) + "/ui-form-rapport-activites?id="
                            + encode(rapportId) + "\" title=\"Modifier\">✏️</a>");
                }

                if (canDelete) {
                    out.println("<form method=\"post\" action=\"" + esc(ctx)
                            + "/handler-rapport-activites\" class=\"inline-form\" "
                            + "onsubmit=\"return confirm('Supprimer ce rapport ?');\">");
                    out.println("<input type=\"hidden\" name=\"csrfToken\" value=\""
                            + esc(csrf) + "\">");
                    out.println("<input type=\"hidden\" name=\"action\" value=\"delete\">");
                    out.println("<input type=\"hidden\" name=\"id\" value=\""
                            + esc(rapportId) + "\">");
                    out.println("<button type=\"submit\" class=\"btn-3d btn-3d-light btn-sm\" "
                            + "title=\"Supprimer\">🗑️</button>");
                    out.println("</form>");
                }
                out.println("</td>");
            }
            out.println("</tr>");
        }

        out.println("</tbody></table>");
    }

    private String formatPeriode(LocalDate debut, LocalDate fin) {
        if (debut == null && fin == null) return "—";
        if (fin == null)   return debut.toString();
        if (debut == null) return fin.toString();
        if (debut.equals(fin)) return debut.toString();
        return debut + " → " + fin;
    }


    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println(":root{" + buildCssVars(theme) + "}");
        out.println("""
*{box-sizing:border-box;margin:0;padding:0;}
html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);height:100%;width:100%;font-size:13px;}
.app-container{display:flex;flex-direction:column;min-height:100vh;height:100vh;width:100%;max-width:100%;padding:10px 16px 8px;gap:8px;}
.filters-section{display:flex;flex-direction:column;gap:8px;flex-shrink:0;}
.filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}
.filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 180px;min-width:140px;}
.filter-field-search{flex:1 1 260px;min-width:210px;}
.filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}
.filter-field input,.filter-field select{padding:7px 10px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;}
.filter-field input:focus,.filter-field select:focus,.filter-field input:hover,.filter-field select:hover{outline:none;border-color:var(--primaire);background:var(--card);}
.filter-buttons,.header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;}
.header-actions{margin-left:auto;}
.btn-3d{display:inline-flex;align-items:center;gap:6px;padding:7px 12px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;cursor:pointer;font-family:inherit;transition:transform .14s ease,box-shadow .14s ease,background .14s ease,border-color .14s ease;white-space:nowrap;}
.btn-3d-light{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 6px var(--shadow);}
.btn-3d-light:hover{background:var(--primaire-leger);border-color:var(--primaire);color:var(--primaire);transform:translateY(-1.5px);box-shadow:0 3.5px 0 var(--primaire),0 6px 12px var(--shadow);}
.btn-3d-light:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}
.btn-3d-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);border:none;box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb,var(--primaire) 25%,transparent);}
.btn-3d-primary:hover{transform:translateY(-1.5px);box-shadow:0 3.5px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb,var(--primaire) 35%,transparent);}
.btn-3d-primary:active{transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre);}
.btn-sm{padding:4px 8px;font-size:11.5px;}
.theme-pills-bar{display:flex;gap:6px;flex-wrap:wrap;align-items:center;}
.filter-pill-3d{background:var(--card);color:var(--text);border:1px solid var(--border);border-radius:999px;padding:5px 12px;font-size:11.5px;font-weight:700;cursor:pointer;font-family:inherit;box-shadow:0 2px 0 var(--border),0 2px 5px var(--shadow);transition:transform .14s ease,box-shadow .14s ease,background .14s ease,color .14s ease;}
.filter-pill-3d:hover{background:var(--primaire-leger);border-color:var(--primaire);color:var(--primaire);transform:translateY(-1.5px);box-shadow:0 3px 0 var(--primaire),0 5px 10px var(--shadow);}
.filter-pill-3d:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}
.filter-pill-3d.active{background:var(--primaire);color:var(--text-on-primary);border-color:var(--primaire-fonce);box-shadow:0 2px 0 var(--primaire-ombre);}
.formations-panel{background:var(--card);border:1px solid var(--border);border-radius:12px;padding:10px 14px;box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);flex-shrink:0;}
.formations-panel-header{display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:8px;}
.formations-panel-header h3{font-size:13px;font-weight:700;}
.formations-chips{display:flex;gap:8px;flex-wrap:wrap;}
.formation-chip{display:inline-flex;align-items:center;gap:6px;background:var(--bg-alt);border:1px solid var(--border);border-radius:999px;padding:4px 10px;font-size:12px;box-shadow:0 1px 0 var(--border);}
.formation-chip .rank{font-weight:800;color:var(--primaire);}
.formation-chip .count{background:var(--primaire-leger);color:var(--primaire);padding:1px 7px;border-radius:999px;font-weight:700;font-size:11px;}
.section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}
.section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-shrink:0;}
.section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}
.section-header h2{font-size:13.5px;font-weight:700;}
.context-pill,.results-count{background:color-mix(in srgb,var(--text-on-primary) 18%,transparent);padding:2px 10px;border-radius:999px;font-size:11px;font-weight:700;}
.section-body{flex:1 1 auto;overflow:auto;min-height:0;}
.data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}
.data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;}
.data-table thead th.center{text-align:center;}
.data-table td{padding:8px 14px;border-bottom:1px solid var(--border);vertical-align:top;background:var(--card);transition:background .14s ease;}
.data-table tbody tr:hover td{background:var(--primaire-leger);}
.sub-desc{color:var(--muted);font-size:11.5px;margin-top:2px;max-width:340px;}
.badge{display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:700;background:var(--primaire-leger);color:var(--primaire);}
.badge-soft{background:var(--bg-alt);color:var(--text);border:1px solid var(--border);}
.nowrap{white-space:nowrap;}
.center{text-align:center;}
.actions-cell{white-space:nowrap;}
.inline-form{display:inline;}
.alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;flex-shrink:0;}
.alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}
.alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}
.empty-state{text-align:center;padding:50px 20px;color:var(--muted);}
.empty-icon{font-size:44px;margin-bottom:12px;}
.muted-note{color:var(--muted);}
.page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-shrink:0;}
@media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}
@media(max-width:700px){.app-container{height:auto;min-height:100vh;padding:8px;}.section{min-height:55vh;}.page-footer{gap:8px;flex-wrap:wrap;}.filters-row{padding:10px;}.filter-field{flex:1 1 100%;}.filter-field-search{min-width:100%;}}
""");
        out.println("</style>");
    }

    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        return "color-scheme:" + (dark ? "dark" : "light") + ";"
                + "--primaire:" + primary + ";"
                + "--primaire-fonce:" + ThemeConfig.assombrir(primary, 0.25) + ";"
                + "--primaire-ombre:" + ThemeConfig.assombrir(primary, 0.40) + ";"
                + "--primaire-leger:"
                + (dark ? ThemeConfig.assombrir(primary, 0.70)
                        : ThemeConfig.eclaircir(primary, 0.88)) + ";"
                + "--secondaire:" + accent + ";"
                + "--success:" + cfg.get("success") + ";"
                + "--success-subtle:" + cfg.get("success-subtle") + ";"
                + "--success-active:" + cfg.get("success-active") + ";"
                + "--error:" + cfg.get("error") + ";"
                + "--error-subtle:" + cfg.get("error-subtle") + ";"
                + "--error-active:" + cfg.get("error-active") + ";"
                + "--bg:" + cfg.get("background") + ";"
                + "--bg-alt:" + cfg.get("background-alt") + ";"
                + "--card:" + cfg.get("card-bg") + ";"
                + "--text:" + cfg.get("text-primary") + ";"
                + "--muted:" + cfg.get("text-secondary") + ";"
                + "--border:" + cfg.get("border") + ";"
                + "--text-on-primary:" + textOnP + ";"
                + "--thead-bg:" + ThemeConfig.assombrir(primary, 0.30) + ";"
                + "--thead-text:" + textOnP + ";"
                + "--shadow:" + cfg.get("shadow") + ";";
    }

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance()
                .getDataSource().getConnection()) {

            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);

        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "Impossible de charger le thème utilisateur", e);
            return ThemeDefined.parDefaut();
        }
    }


    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("""
(function(){
'use strict';
document.addEventListener('DOMContentLoaded', function(){
  var form = document.getElementById('filtresForm');
  var themeInput = document.getElementById('themeInput');
  var searchInput = document.getElementById('searchInput');
  var countBadge = document.getElementById('resultsCount');
  var emptyState = document.getElementById('emptyState');

  // Retire success/error de l'URL pour qu'un rafraîchissement ne les réaffiche pas.
  try {
    var url = new URL(window.location.href);
    if (url.searchParams.has('success') || url.searchParams.has('error')) {
      url.searchParams.delete('success');
      url.searchParams.delete('error');
      window.history.replaceState(null, '', url.pathname + url.search + url.hash);
    }
  } catch(e) {}

  document.querySelectorAll('.auto-submit').forEach(function(el){
    el.addEventListener('change', function(){ if(form) form.submit(); });
  });

  document.querySelectorAll('.filter-pill-3d').forEach(function(btn){
    btn.addEventListener('click', function(){
      if(themeInput) themeInput.value = btn.getAttribute('data-theme-val') || '';
      if(form) form.submit();
    });
  });

  // Recherche instantanée sur les lignes déjà chargées.
  if(searchInput){
    searchInput.addEventListener('input', function(){
      var q = searchInput.value.trim().toLowerCase();
      var rows = document.querySelectorAll('#rapportsTable tbody tr');
      var visible = 0;
      rows.forEach(function(r){
        var hay = (r.getAttribute('data-searchable') || '').toLowerCase();
        var match = !q || hay.indexOf(q) > -1;
        r.style.display = match ? '' : 'none';
        if(match) visible++;
      });
      if(countBadge) countBadge.textContent = visible + ' rapport(s)';
      if(emptyState && rows.length > 0) emptyState.style.display = visible === 0 ? '' : 'none';
    });
  }

  // Panneau Top Formations (état mémorisé pendant la session du navigateur).
  var topBtn = document.getElementById('toggleTopFormationsBtn');
  var topPanel = document.getElementById('formationsPanel');
  if(topBtn && topPanel){
    try {
      if(sessionStorage.getItem('rapportsTopOpen') === '1') topPanel.style.display = 'block';
    } catch(e) {}
    topBtn.addEventListener('click', function(){
      var open = topPanel.style.display !== 'none';
      topPanel.style.display = open ? 'none' : 'block';
      try { sessionStorage.setItem('rapportsTopOpen', open ? '0' : '1'); } catch(e) {}
    });
  }

  // Plein écran.
  var fsBtn = document.getElementById('toggleFullscreenBtn');
  var container = document.getElementById('appContainer');
  if(fsBtn && container){
    fsBtn.addEventListener('click', function(){
      if(!document.fullscreenElement){
        var el = container.requestFullscreen ? container : document.documentElement;
        if(el.requestFullscreen){ el.requestFullscreen().catch(function(){}); }
      } else if(document.exitFullscreen){
        document.exitFullscreen().catch(function(){});
      }
    });
  }

  // Disparition automatique des messages.
  document.querySelectorAll('[data-auto-hide]').forEach(function(el){
    var delay = parseInt(el.getAttribute('data-auto-hide'), 10) || 5000;
    setTimeout(function(){ el.style.display = 'none'; }, delay);
  });
});
})();
""");
        out.println("</script>");
    }

    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";

        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) {
            return s;
        }

        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void afficherErreurHtml(HttpServletResponse response, Throwable t) {
        try {
            if (response.isCommitted()) return;

            response.reset();
            appliquerHeadersSecurite(response);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("text/html;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                out.println("<!DOCTYPE html>");
                out.println("<html lang=\"fr\"><head>");
                out.println("<meta charset=\"UTF-8\">");
                out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">");
                out.println("<title>Erreur - DASIP</title>");
                out.println("</head><body>");
                out.println("<h1>Une erreur est survenue</h1>");
                out.println("<p>Impossible de charger les rapports d'activités.</p>");
                out.println("</body></html>");
            }
        } catch (Exception ex) {
            LOGGER.log(Level.SEVERE, "Impossible d'afficher la page d'erreur", ex);
        }
    }

    private void redirectTo(HttpServletRequest request,
                            HttpServletResponse response,
                            String path) throws IOException {

        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;

        String ctx = request.getContextPath() == null ? "" : request.getContextPath();

        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(response.encodeRedirectURL(ctx + path));
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}