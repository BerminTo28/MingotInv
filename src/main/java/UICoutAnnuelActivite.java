import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Base64;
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

@WebServlet("/ui-cout-annuel-activite")
public class UICoutAnnuelActivite extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UICoutAnnuelActivite.class.getName());

    private static final String MODULE     = "coutannuelactivite";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";
    private static final String SESS_THEME = "currentTheme";

    private static final String FORM_URL = "/ui-form-cout-annuel-activite";
    private static final String API_URL  = "/api/cout-annuel-activite";

    private static final SecureRandom RNG = new SecureRandom();

    private static final NumberFormat FORMAT_MONTANT = NumberFormat.getInstance(Locale.US);
    static {
        FORMAT_MONTANT.setMinimumFractionDigits(2);
        FORMAT_MONTANT.setMaximumFractionDigits(2);
        FORMAT_MONTANT.setGroupingUsed(true);
    }

    private final NomProjetData nomProjetData = new NomProjetData();
    private final ActiviteData activiteData = new ActiviteData();
    private final CoutAnnuelActiviteData coutData = new CoutAnnuelActiviteData();

    // ============================================================
    // GET
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UICoutAnnuelActivite.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                redirectTo(request, response, "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
            if (currentUser == null || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                redirectTo(request, response, "/?error=" + encode("Accès refusé"));
                return;
            }

            boolean canCreate = currentAcces.hasCreate(MODULE);
            boolean canModify = currentAcces.hasModify(MODULE);
            boolean canDelete = currentAcces.hasDelete(MODULE);

            String success = decodeMessage(request.getParameter("success"));
            String error   = decodeMessage(request.getParameter("error"));

            final String projetId = trimOrNull(request.getParameter("projetId"));
            final String activite = trimOrNull(request.getParameter("activite"));
            final String exercice = trimOrNull(request.getParameter("exercice"));

            // --- Projets (table nom_projet) ---
            List<NomProjet> projets = new ArrayList<>();
            Map<String, NomProjet> projetsMap = new LinkedHashMap<>();
            try {
                List<NomProjet> l = nomProjetData.findAll();
                if (l != null) {
                    projets = l;
                    for (NomProjet p : l) {
                        if (p != null && p.getProjetId() != null) {
                            projetsMap.put(p.getProjetId().trim(), p);
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Chargement des projets indisponible", e);
            }

            NomProjet projetSelectionne = projetId != null ? projetsMap.get(projetId) : null;

            // --- Exercices distincts (années fiscales des projets + exercices des coûts) ---
            Set<String> exercicesSet = new LinkedHashSet<>();
            try {
                for (NomProjet p : projets) {
                    if (p == null || p.getProjetId() == null) continue;
                    if (p.getAnneeFiscale() != null && !p.getAnneeFiscale().isBlank()) {
                        exercicesSet.add(p.getAnneeFiscale().trim());
                    }
                    List<CoutActiviteAnnuel> cs = coutData.listerParProjet(p.getProjetId());
                    if (cs != null) {
                        for (CoutActiviteAnnuel c : cs) {
                            if (c != null && c.getExerciceBudgetaire() != null
                                    && !c.getExerciceBudgetaire().isBlank()) {
                                exercicesSet.add(c.getExerciceBudgetaire().trim());
                            }
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Exercices distincts indisponibles", e);
            }
            List<String> exercices = new ArrayList<>(exercicesSet);
            exercices.sort((a, b) -> b.compareToIgnoreCase(a));

            // --- Activités proposées selon le projet sélectionné ---
            final List<ActiviteMontant> activitesDisponibles;
            if (projetId != null) {
                List<ActiviteMontant> l = new ArrayList<>();
                try {
                    List<ActiviteMontant> a = activiteData.listerParProjet(projetId);
                    if (a != null) l = a;
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Activités indisponibles pour " + projetId, e);
                }
                activitesDisponibles = l;
            } else {
                activitesDisponibles = new ArrayList<>();
            }

            // --- Lignes filtrées ---
            List<CoutActiviteAnnuel> lignes = new ArrayList<>();
            try {
                if (projetId != null) {
                    List<CoutActiviteAnnuel> base = (exercice != null)
                            ? coutData.listerParProjetEtExercice(projetId, exercice)
                            : coutData.listerParProjet(projetId);
                    if (base != null) {
                        for (CoutActiviteAnnuel c : base) {
                            if (c == null) continue;
                            if (activite != null
                                    && !activite.equalsIgnoreCase(safe(c.getActivite(), "").trim())) {
                                continue;
                            }
                            lignes.add(c);
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.log(Level.SEVERE, "Chargement des coûts annuels impossible", e);
                error = "Erreur lors du chargement des coûts annuels.";
            }

            // --- Plafond & cumul par activité (clés normalisées en minuscules pour correspondance fiable) ---
            Map<String, Long> plafonds = new LinkedHashMap<>();
            for (ActiviteMontant a : activitesDisponibles) {
                if (a != null && a.getNom() != null) {
                    plafonds.put(a.getNom().trim().toLowerCase(Locale.ROOT), a.getMontant());
                }
            }
            Map<String, Long> cumuls = new LinkedHashMap<>();
            if (projetId != null) {
                try {
                    Map<String, Long> m = coutData.calculerTotauxParActivite(projetId);
                    if (m != null) {
                        for (Map.Entry<String, Long> entry : m.entrySet()) {
                            if (entry.getKey() != null && entry.getValue() != null) {
                                cumuls.put(entry.getKey().trim().toLowerCase(Locale.ROOT), entry.getValue());
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Cumuls indisponibles", e);
                }
            }

            String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = resolveTheme(session, currentUser);

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, canCreate, canModify, canDelete,
                        csrf, projetId, projetSelectionne, activite, exercice,
                        projets, projetsMap, exercices, activitesDisponibles,
                        lignes, plafonds, cumuls,
                        success, error, theme);
            }

            LOGGER.info("UICoutAnnuelActivite.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UICoutAnnuelActivite.doGet() ERREUR", t);
            afficherErreurHtml(response, t);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

  private void printPage(PrintWriter out, HttpServletRequest request,
                       User currentUser, boolean canCreate, boolean canModify,
                       boolean canDelete, String csrf,
                       String projetId, NomProjet projetSelectionne,
                       String activite, String exercice,
                       List<NomProjet> projets, Map<String, NomProjet> projetsMap,
                       List<String> exercices,
                       List<ActiviteMontant> activitesDisponibles,
                       List<CoutActiviteAnnuel> lignes,
                       Map<String, Long> plafonds, Map<String, Long> cumuls,
                       String success, String error,
                       ThemeDefined theme) {

    String ctx = request.getContextPath();
    ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
    int nbLignes = lignes == null ? 0 : lignes.size();

    // Totaux calculés mais non affichés (exposés en data-attributes)
    long totalCout = 0L;
    for (CoutActiviteAnnuel c : lignes) {
        if (c != null) totalCout += c.getCoutAnnuelActivite();
    }
    long totalPlafond = 0L;
    if (activite != null) {
        totalPlafond = plafonds.getOrDefault(activite.trim().toLowerCase(Locale.ROOT), 0L);
    } else {
        for (Long v : plafonds.values()) {
            if (v != null) totalPlafond += v;
        }
    }

    String libelleProjetPill = projetId != null ? formaterLibelleProjet(projetId, projetSelectionne) : null;

    out.println("<!DOCTYPE html>");
    out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase(Locale.ROOT) + "\">");
    out.println("<head>");
    out.println("<meta charset=\"UTF-8\">");
    out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
    out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
    out.println("<title>DASIP - Coûts annuels par activité</title>");
    out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
    printStyles(out, theme);
    out.println("</head><body>");

    out.println("<div class=\"app-container\" id=\"app\""
            + " data-form=\"" + esc(ctx + FORM_URL) + "\""
            + " data-api=\"" + esc(ctx + API_URL) + "\""
            + " data-csrf=\"" + esc(csrf) + "\""
            + " data-total-cout=\"" + totalCout + "\""
            + " data-total-plafond=\"" + totalPlafond + "\">");

    // ---------- Barre du haut : titre + actions ----------
    out.println("<header class=\"topbar\">");
    out.println("<div class=\"topbar-title\">");
    out.println("<h1>💰 Coûts annuels par activité</h1>");
    out.println("<p>Suivi des coûts annuels par rapport au plafond de chaque activité</p>");
    out.println("</div>");
    out.println("<div class=\"topbar-actions\">");
    if (canCreate) {
        String href = ctx + FORM_URL + "?mode=ajouter";
        if (projetId != null) href += "&projetId=" + encode(projetId);
        if (activite != null) href += "&activite=" + encode(activite);
        if (exercice != null) href += "&exercice=" + encode(exercice);
        out.println("<a href=\"" + esc(href) + "\" class=\"btn btn-primary\">＋ Nouveau coût annuel</a>");
    }
    out.println("<a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
    out.println("</div>");
    out.println("</header>");

    // ---------- Messages flash ----------
    if (success != null && !success.isBlank()) {
        out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ " + esc(success) + "</div>");
    }
    if (error != null && !error.isBlank()) {
        out.println("<div class=\"alert alert-error\" data-auto-hide=\"6000\">❌ " + esc(error) + "</div>");
    }

    // ---------- Filtres ----------
    printSectionFiltres(out, ctx, projetId, activite, exercice,
            projets, exercices, activitesDisponibles);

    // ---------- Section tableau ----------
    out.println("<section class=\"section\">");
    out.println("<div class=\"section-header\">");
    out.println("<div class=\"section-title-group\">");
    out.println("<h2>Détail des coûts</h2>");
    if (libelleProjetPill != null) {
        out.println("<span class=\"projet-pill\">Projet : " + esc(libelleProjetPill) + "</span>");
    }
    if (activite != null) {
        out.println("<span class=\"projet-pill\">Activité : " + esc(activite) + "</span>");
    }
    if (exercice != null) {
        out.println("<span class=\"projet-pill\">Exercice : " + esc(exercice) + "</span>");
    }
    out.println("</div>");
    out.println("<span class=\"results-count\">" + nbLignes + " ligne(s)</span>");
    out.println("</div>");

    if (projetId == null) {
        out.println("<div class=\"section-body\">");
        out.println("<div class=\"empty-state\">");
        out.println("<div class=\"empty-icon\">👆</div>");
        out.println("<h2>Sélectionnez un projet</h2>");
        out.println("<p>Choisissez un projet dans la barre de filtres pour afficher ses coûts annuels par activité.</p>");
        out.println("</div>");
        out.println("</div>");
    } else if (lignes.isEmpty()) {
        out.println("<div class=\"section-body\">");
        out.println("<div class=\"empty-state\">");
        out.println("<div class=\"empty-icon\">📭</div>");
        out.println("<h2>Aucun coût annuel</h2>");
        out.println("<p>Aucune ligne de coût annuel pour ce projet"
                + (exercice != null ? " et cet exercice" : "")
                + (activite != null ? " et cette activité" : "") + ".</p>");
        out.println("</div>");
        out.println("</div>");
    } else {
        printSectionTableau(out, ctx, canModify, canDelete, lignes, projetsMap, plafonds, cumuls);
    }

    out.println("<div class=\"section-footer\">");
    out.println("<span class=\"regle-pill\">ℹ️ Σ coûts annuels par activité ≤ montant plafond</span>");
    out.println("</div>");

    out.println("</section>");

    // ---------- Pied de page ----------
    out.println("<footer class=\"page-footer\">");
    out.println("<span>Connecté : <strong>"
            + esc(safe(currentUser.getNom(), "")) + " "
            + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
    out.println("<span>Lignes affichées : <strong>" + nbLignes + "</strong></span>");
    out.println("</footer>");

    out.println("</div>"); // app-container

    out.println("<div id=\"toast-container\" class=\"toast-container\" aria-live=\"polite\"></div>");

    printScript(out);
    out.println("</body></html>");
}


private void printSectionFiltres(PrintWriter out, String ctx,
                                     String projetId, String activite, String exercice,
                                     List<NomProjet> projets, List<String> exercices,
                                     List<ActiviteMontant> activitesDisponibles) {

        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"filtersForm\" action=\"" + esc(ctx) + "/ui-cout-annuel-activite\" class=\"filters-row\">");

        // Projet
        out.println("<div class=\"filter-field filter-field-wide\">");
        out.println("<label for=\"projetId\">Projet</label>");
        out.println("<select id=\"projetId\" name=\"projetId\" class=\"auto-filter\" data-reset-activite=\"true\">");
        out.println("<option value=\"\">-- Sélectionner un projet --</option>");
        for (NomProjet p : projets) {
            if (p == null || p.getProjetId() == null) continue;
            boolean sel = p.getProjetId().equalsIgnoreCase(projetId);
            out.println("<option value=\"" + esc(p.getProjetId()) + "\""
                    + (sel ? " selected" : "") + ">"
                    + esc(formaterLibelleProjet(p.getProjetId(), p))
                    + "</option>");
        }
        out.println("</select></div>");

        // Activité (dépend du projet)
        out.println("<div class=\"filter-field filter-field-wide\">");
        out.println("<label for=\"activite\">Activité</label>");
        out.println("<select id=\"activite\" name=\"activite\" class=\"auto-filter\""
                + (projetId == null ? " disabled" : "") + ">");
        out.println("<option value=\"\">Toutes les activités</option>");
        if (projetId == null) {
            out.println("<option value=\"\" disabled>-- Sélectionnez un projet --</option>");
        } else {
            for (ActiviteMontant a : activitesDisponibles) {
                if (a == null || a.getNom() == null) continue;
                String nom = a.getNom().trim();
                boolean sel = nom.equalsIgnoreCase(activite);
                out.println("<option value=\"" + esc(nom) + "\""
                        + (sel ? " selected" : "") + ">"
                        + esc(nom) + " (" + FORMAT_MONTANT.format(a.getMontant()) + " HTG)</option>");
            }
        }
        out.println("</select></div>");

        // Exercice
        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"exercice\">Exercice budgétaire</label>");
        out.println("<select id=\"exercice\" name=\"exercice\" class=\"auto-filter\">");
        out.println("<option value=\"\">Tous les exercices</option>");
        for (String ex : exercices) {
            if (ex == null) continue;
            boolean sel = ex.equalsIgnoreCase(exercice);
            out.println("<option value=\"" + esc(ex) + "\""
                    + (sel ? " selected" : "") + ">" + esc(ex) + "</option>");
        }
        out.println("</select></div>");

        // Bouton Réinitialiser
        out.println("<div class=\"filter-buttons\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-cout-annuel-activite\" class=\"btn-filter btn-filter-secondary\">Réinitialiser</a>");
        out.println("</div>");

        out.println("</form>");
        out.println("</section>");
    }

    // ============================================================
    // TABLEAU
    // ============================================================
    private void printSectionTableau(PrintWriter out, String ctx,
                                     boolean canModify, boolean canDelete,
                                     List<CoutActiviteAnnuel> lignes,
                                     Map<String, NomProjet> projetsMap,
                                     Map<String, Long> plafonds,
                                     Map<String, Long> cumuls) {

        out.println("<div class=\"section-body\">");
        out.println("<table class=\"data-table\">");
        out.println("<thead><tr>");
        out.println("<th class=\"center col-id\">ID</th>");
        out.println("<th>Projet</th>");
        out.println("<th>Activité</th>");
        out.println("<th class=\"center\">Exercice</th>");
        out.println("<th class=\"right\">Coût annuel</th>");
        out.println("<th class=\"right\">Plafond activité</th>");
        out.println("<th class=\"right\">Cumul activité</th>");
        out.println("<th class=\"right\">Disponible</th>");
        out.println("<th class=\"center col-actions\">Actions</th>");
        out.println("</tr></thead>");
        out.println("<tbody>");

        for (CoutActiviteAnnuel c : lignes) {
            if (c == null) continue;

            String actKey = safe(c.getActivite(), "").trim().toLowerCase(Locale.ROOT);
            long cout = c.getCoutAnnuelActivite();
            long plafond = plafonds.getOrDefault(actKey, 0L);
            long cumul   = cumuls.getOrDefault(actKey, 0L);
            long dispo   = Math.max(0L, plafond - cumul);
            boolean depasse = plafond > 0 && cumul > plafond;

            NomProjet pInfo = c.getProjetId() != null ? projetsMap.get(c.getProjetId().trim()) : null;
            String libelleProjet = formaterLibelleProjet(c.getProjetId(), pInfo);

            out.println("<tr>");
            out.println("<td class=\"center col-id\">" + c.getId() + "</td>");
            out.println("<td class=\"libelle-cell\" title=\"" + esc(libelleProjet) + "\">"
                    + esc(libelleProjet) + "</td>");
            out.println("<td class=\"libelle-cell\" title=\"" + esc(safe(c.getActivite(), "")) + "\">"
                    + esc(safe(c.getActivite(), "—")) + "</td>");
            out.println("<td class=\"center\"><span class=\"code-cell\">"
                    + esc(safe(c.getExerciceBudgetaire(), "—")) + "</span></td>");
            out.println("<td class=\"right\">" + FORMAT_MONTANT.format(cout) + " HTG</td>");
            out.println("<td class=\"right\">" + FORMAT_MONTANT.format(plafond) + " HTG</td>");
            out.println("<td class=\"right" + (depasse ? " depasse" : "") + "\">"
                    + FORMAT_MONTANT.format(cumul) + " HTG</td>");
            out.println("<td class=\"right" + (dispo == 0 ? " epuise" : "") + "\">"
                    + FORMAT_MONTANT.format(dispo) + " HTG</td>");

            out.println("<td class=\"center col-actions\">");
            out.println("<div class=\"actions-wrap\">");
            if (canModify) {
                out.println("<a class=\"icon-btn\" href=\""
                        + esc(ctx + FORM_URL + "?mode=modifier&id=" + c.getId()) + "\""
                        + " title=\"Modifier\">✏️</a>");
            }
            if (canDelete) {
                out.println("<button type=\"button\" class=\"icon-btn danger\""
                        + " data-delete-id=\"" + c.getId() + "\""
                        + " title=\"Supprimer\">🗑️</button>");
            }
            out.println("</div>");
            out.println("</td>");
            out.println("</tr>");
        }

        out.println("</tbody></table>");
        out.println("</div>");
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {
    out.println("<style>");
    out.println("*{box-sizing:border-box;margin:0;padding:0;}");
    out.println(":root{");
    out.print(buildCssVars(theme));
    out.println("}");
    out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;-webkit-font-smoothing:antialiased;}");

    // Conteneur : la page grandit librement, plus de hauteur fixe
    out.println(".app-container{display:flex;flex-direction:column;width:100%;max-width:1600px;margin:0 auto;min-height:100vh;padding:16px 20px 20px;gap:14px;}");

    // Barre du haut
    out.println(".topbar{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;}");
    out.println(".topbar-title h1{font-size:20px;font-weight:800;color:var(--text);letter-spacing:-0.2px;}");
    out.println(".topbar-title p{font-size:12px;color:var(--muted);margin-top:2px;font-weight:500;}");
    out.println(".topbar-actions{display:flex;gap:10px;flex-wrap:wrap;}");

    // Boutons
    out.println(".btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;padding:9px 16px;border-radius:10px;font-size:12.5px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}");
    out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 4px 10px color-mix(in srgb, var(--primaire) 25%, transparent);}");
    out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 7px 16px color-mix(in srgb, var(--primaire) 35%, transparent);}");
    out.println(".btn-primary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre);}");
    out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
    out.println(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);}");
    out.println(".btn-ghost:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}");

    // Alertes
    out.println(".alert{padding:10px 16px;border-radius:10px;font-size:12.5px;font-weight:600;display:flex;align-items:center;gap:10px;}");
    out.println(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
    out.println(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");

    // Filtres
    out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:10px 12px;background:var(--card);padding:12px 16px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 12px var(--shadow);}");
    out.println(".filter-field{display:flex;flex-direction:column;gap:4px;flex:0 1 220px;min-width:160px;}");
    out.println(".filter-field-wide{flex:1 1 300px;min-width:230px;}");
    out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
    out.println(".filter-field select{padding:8px 10px;border:1.5px solid var(--border);border-radius:9px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;cursor:pointer;box-shadow:inset 0 1px 2px var(--shadow);}");
    out.println(".filter-field select:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
    out.println(".filter-field select:hover:not(:disabled){border-color:var(--primaire);background:var(--card);}");
    out.println(".filter-field select:disabled{opacity:0.6;cursor:not-allowed;}");
    out.println(".filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}");
    out.println(".btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:9px 14px;border-radius:9px;font-family:inherit;font-size:11.5px;font-weight:800;letter-spacing:0.4px;cursor:pointer;border:none;text-decoration:none;transition:transform .15s ease,background .15s ease;white-space:nowrap;text-transform:uppercase;}");
    out.println(".btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire);}");
    out.println(".btn-filter-secondary:hover{transform:translateY(-1px);background:var(--primaire-leger);}");

    // Section : hauteur libre, pas d'overflow caché (permet le sticky de l'en-tête)
    out.println(".section{display:flex;flex-direction:column;background:var(--card);border-radius:14px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 8px 22px var(--shadow);}");
    out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:11px 18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;border-radius:13px 13px 0 0;}");
    out.println(".section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
    out.println(".section-header h2{font-size:14px;font-weight:700;}");
    out.println(".projet-pill{background:color-mix(in srgb, var(--text-on-primary) 16%, transparent);border:1px solid color-mix(in srgb, var(--text-on-primary) 30%, transparent);padding:3px 11px;border-radius:50px;font-size:11.5px;font-weight:600;}");
    out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:3px 11px;border-radius:50px;font-size:11px;font-weight:700;}");
    out.println(".section-body{padding:0;}");

    // Tableau
    out.println(".data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}");
    out.println(".data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:11px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow);}");
    out.println(".data-table thead th.right{text-align:right;}");
    out.println(".data-table thead th.center{text-align:center;}");
    out.println(".data-table td{padding:10px 14px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease;}");
    out.println(".data-table tbody tr:nth-child(even) td{background:color-mix(in srgb, var(--bg-alt) 55%, var(--card));}");
    out.println(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
    out.println(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
    out.println(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:600;}");
    out.println(".data-table .center{text-align:center;}");
    out.println(".data-table .depasse{color:var(--error);font-weight:800;}");
    out.println(".data-table .epuise{color:var(--warning-active);font-weight:700;}");
    out.println(".libelle-cell{max-width:340px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}");
    out.println(".col-id{width:70px;color:var(--muted);font-weight:700;}");
    out.println(".col-actions{width:110px;}");
    out.println(".code-cell{font-family:'Courier New',monospace;font-size:11.5px;background:var(--bg-alt);padding:2px 8px;border-radius:6px;color:var(--text);border:1px solid var(--border);font-weight:700;box-shadow:0 1px 0 var(--border);}");

    // Actions
    out.println(".actions-wrap{display:inline-flex;gap:6px;}");
    out.println(".icon-btn{display:inline-flex;align-items:center;justify-content:center;width:30px;height:30px;border:1px solid var(--border);border-radius:8px;background:var(--card);color:var(--text);font-size:13px;cursor:pointer;text-decoration:none;transition:background .15s ease,border-color .15s ease,color .15s ease,transform .15s ease;}");
    out.println(".icon-btn:hover{border-color:var(--primaire);color:var(--primaire);background:var(--primaire-leger);transform:translateY(-1px);}");
    out.println(".icon-btn.danger:hover{border-color:var(--error);color:var(--error-active);background:var(--error-subtle);}");

    // Pied de section (règle seulement)
    out.println(".section-footer{padding:10px 18px;border-top:1px solid var(--border);background:var(--bg-alt);border-radius:0 0 13px 13px;}");
    out.println(".regle-pill{display:inline-block;background:var(--card);border:1px solid var(--border);padding:3px 11px;border-radius:50px;font-weight:600;color:var(--muted);font-size:11px;}");

    // État vide
    out.println(".empty-state{text-align:center;padding:60px 20px;color:var(--muted);}");
    out.println(".empty-icon{font-size:48px;margin-bottom:16px;}");
    out.println(".empty-state h2{font-size:18px;color:var(--text);margin-bottom:8px;}");
    out.println(".empty-state p{font-size:14px;max-width:520px;margin:0 auto;line-height:1.5;}");

    // Pied de page
    out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:2px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;}");
    out.println(".page-footer strong{color:var(--text);}");

    // Toasts
    out.println(".toast-container{position:fixed;top:18px;right:18px;z-index:3000;display:flex;flex-direction:column;gap:10px;pointer-events:none;}");
    out.println(".toast{max-width:380px;padding:11px 15px;border-radius:8px;border-left:4px solid var(--primaire);background:var(--card);color:var(--text);box-shadow:0 8px 24px var(--shadow);font-size:12.5px;font-weight:600;pointer-events:auto;animation:toast-in .22s ease forwards;}");
    out.println(".toast.success{border-left-color:var(--success);}");
    out.println(".toast.error{border-left-color:var(--error);}");
    out.println(".toast.leaving{animation:toast-out .22s ease forwards;}");
    out.println("@keyframes toast-in{from{opacity:0;transform:translateX(20px);}to{opacity:1;transform:translateX(0);}}");
    out.println("@keyframes toast-out{from{opacity:1;transform:translateX(0);}to{opacity:0;transform:translateX(20px);}}");

    // Responsive
    out.println("@media(max-width:1100px){.filter-field-wide{flex:1 1 100%;}}");
    out.println("@media(max-width:900px){");
    out.println("  .app-container{padding:12px;}");
    out.println("  .filter-field,.filter-field-wide{flex:1 1 45%;}");
    out.println("  .filter-buttons{flex:1 1 100%;justify-content:flex-end;}");
    out.println("  .section-body{overflow-x:auto;}");           // défilement horizontal sur petit écran
    out.println("  .data-table{font-size:11.5px;min-width:820px;}");
    out.println("  .data-table td,.data-table thead th{padding:8px 10px;}");
    out.println("}");
    out.println("@media(max-width:600px){");
    out.println("  .topbar-actions{width:100%;}");
    out.println("  .topbar-actions .btn{flex:1 1 100%;}");
    out.println("  .filter-field,.filter-field-wide{flex:1 1 100%;}");
    out.println("  .filter-buttons{flex-direction:column;}");
    out.println("  .btn-filter{width:100%;}");
    out.println("}");
    out.println("@media print{.topbar-actions,.filters-section,.col-actions,.toast-container{display:none !important;}}");
    out.println("</style>");
}


    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;
        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        StringBuilder sb = new StringBuilder(2048);
        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");
        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-clair:").append(ThemeConfig.eclaircir(primary, 0.50)).append(";\n");
        sb.append("  --primaire-leger:").append(dark
                ? ThemeConfig.assombrir(primary, 0.70)
                : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");
        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");
        sb.append("  --warning:").append(cfg.get("warning")).append(";\n");
        sb.append("  --warning-subtle:").append(cfg.get("warning-subtle")).append(";\n");
        sb.append("  --warning-active:").append(cfg.get("warning-active")).append(";\n");
        sb.append("  --info:").append(cfg.get("info")).append(";\n");
        sb.append("  --info-subtle:").append(cfg.get("info-subtle")).append(";\n");
        sb.append("  --info-active:").append(cfg.get("info-active")).append(";\n");
        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --white:").append(cfg.get("white")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");
        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("  --thead-text:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");
        return sb.toString();
    }

    private static ThemeDefined resolveTheme(HttpSession session, User user) {
        if (session != null) {
            Object cached = session.getAttribute(SESS_THEME);
            if (cached instanceof ThemeDefined td) return td;
        }
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            ThemeDefined theme = ThemeDefined.fromThemeConfig(cfg);
            if (session != null) session.setAttribute(SESS_THEME, theme);
            return theme;
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible pour user=" + user.getEmail(), e);
            return ThemeDefined.parDefaut();
        }
    }

    // ============================================================
    // JS
    // ============================================================
    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");

        out.println("var root = document.getElementById('app');");
        out.println("var API  = root.dataset.api;");
        out.println("var CSRF = root.dataset.csrf;");
        out.println("var toasts = document.getElementById('toast-container');");

        out.println("function toast(msg,type){type=type||'success';var t=document.createElement('div');t.className='toast '+type;t.textContent=msg;toasts.appendChild(t);setTimeout(function(){t.classList.add('leaving');setTimeout(function(){t.remove();},240);},3500);}");

        // Auto-soumission des filtres en cascade
        out.println("document.addEventListener('DOMContentLoaded', function(){");
        out.println("  var filtersForm = document.getElementById('filtersForm');");
        out.println("  document.querySelectorAll('.auto-filter').forEach(function(sel){");
        out.println("    sel.addEventListener('change', function(){");
        out.println("      if(sel.getAttribute('data-reset-activite') === 'true'){");
        out.println("        var a = document.getElementById('activite');");
        out.println("        if(a) a.value = '';");
        out.println("      }");
        out.println("      if(filtersForm) filtersForm.submit();");
        out.println("    });");
        out.println("  });");

        // Masquage automatique des alertes
        out.println("  document.querySelectorAll('[data-auto-hide]').forEach(function(el){");
        out.println("    var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("    setTimeout(function(){");
        out.println("      el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';");
        out.println("      el.style.opacity = '0';");
        out.println("      el.style.transform = 'translateY(-8px)';");
        out.println("      setTimeout(function(){ el.style.display = 'none'; }, 500);");
        out.println("    }, delay);");
        out.println("  });");

        // Suppression via l'API
        out.println("  document.querySelectorAll('[data-delete-id]').forEach(function(btn){");
        out.println("    btn.addEventListener('click', function(){");
        out.println("      var id = btn.getAttribute('data-delete-id');");
        out.println("      if(!confirm('Supprimer définitivement le coût annuel #' + id + ' ?')) return;");
        out.println("      btn.disabled = true;");
        out.println("      fetch(API + '?id=' + encodeURIComponent(id), {");
        out.println("        method:'DELETE', credentials:'same-origin', cache:'no-store',");
        out.println("        headers:{'Accept':'application/json','X-CSRF-Token':CSRF}");
        out.println("      }).then(function(r){return r.json().then(function(j){return {ok:r.ok,data:j};});})");
        out.println("        .then(function(res){");
        out.println("          if(!res.ok||!res.data.succes) throw new Error(res.data.message||'Suppression impossible');");
        out.println("          toast(res.data.message||'Supprimé','success');");
        out.println("          setTimeout(function(){ window.location.reload(); }, 600);");
        out.println("        })");
        out.println("        .catch(function(e){toast(e.message,'error');btn.disabled=false;});");
        out.println("    });");
        out.println("  });");
        out.println("});");

        out.println("})();");
        out.println("</script>");
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================
    private static String formaterLibelleProjet(String projetId, NomProjet p) {
        String id = projetId == null ? "—" : projetId.trim();
        if (p != null && p.getNomProjet() != null && !p.getNomProjet().isBlank()) {
            return id + " — " + p.getNomProjet().trim();
        }
        return id;
    }

    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) return s;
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
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");
                try (PrintWriter out = response.getWriter()) {
                    out.println("<h1>Erreur</h1><pre>" + esc(t.getMessage()) + "</pre>");
                }
            }
        } catch (Exception ignored) {}
    }

    private void redirectTo(HttpServletRequest request, HttpServletResponse response,
                            String path) throws IOException {
        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;
        String ctx = request.getContextPath() == null ? "" : request.getContextPath();
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", ctx + path);
        response.setHeader("Cache-Control", "no-store");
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
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String encode(String s) {
        return s == null ? "" : URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private String decodeMessage(String s) {
        if (s == null) return null;
        try { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
        catch (IllegalArgumentException e) { return null; }
    }
}