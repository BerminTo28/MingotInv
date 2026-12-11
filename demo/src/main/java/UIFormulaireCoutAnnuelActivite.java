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

@WebServlet("/ui-form-cout-annuel-activite")
public class UIFormulaireCoutAnnuelActivite extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER =
            Logger.getLogger(UIFormulaireCoutAnnuelActivite.class.getName());

    private static final String MODULE     = "coutannuelactivite";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";
    private static final String SESS_THEME = "currentTheme";

    private static final String API_URL  = "/api/cout-annuel-activite";
    private static final String UI_LIST  = "/ui-cout-annuel-activite";
    private static final String FORM_URL = "/ui-form-cout-annuel-activite";

    private static final int MAX_EXERCICE_LEN = 20;

    private static final SecureRandom RNG = new SecureRandom();

    private static final ThreadLocal<NumberFormat> FORMAT =
            ThreadLocal.withInitial(() -> {
                NumberFormat nf = NumberFormat.getInstance(Locale.US);
                nf.setMinimumFractionDigits(2);
                nf.setMaximumFractionDigits(2);
                nf.setGroupingUsed(true);
                return nf;
            });

    private final NomProjetData nomProjetData = new NomProjetData();
    private final ActiviteData activiteData = new ActiviteData();
    private final CoutAnnuelActiviteData coutData = new CoutAnnuelActiviteData();

    // ============================================================
    // GET
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                redirectTo(request, response, "/login?error=" + enc("Session expirée"));
                return;
            }
            User currentUser = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
            if (currentUser == null || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                redirectTo(request, response, "/?error=" + enc("Accès refusé"));
                return;
            }

            boolean canCreate = currentAcces.hasCreate(MODULE);
            boolean canModify = currentAcces.hasModify(MODULE);

            if (!canCreate && !canModify) {
                redirectTo(request, response,
                        UI_LIST + "?error=" + enc("Droit de création requis"));
                return;
            }

            String projetId = trimOrNull(request.getParameter("projetId"));
            String exercice = trimOrNull(request.getParameter("exercice"));

            // --- Projets complets ---
            List<NomProjet> projets = new ArrayList<>();
            Map<String, NomProjet> projetsMap = new LinkedHashMap<>();
            try {
                List<NomProjet> liste = nomProjetData.findAll();
                if (liste != null) {
                    projets = liste;
                    for (NomProjet p : liste) {
                        if (p != null && p.getProjetId() != null) {
                            projetsMap.put(p.getProjetId().trim(), p);
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Liste des projets indisponible", e);
            }

            NomProjet projetSelectionne = projetId != null ? projetsMap.get(projetId) : null;

            // Pré-remplissage de l'exercice depuis le projet
            if (exercice == null && projetSelectionne != null
                    && projetSelectionne.getAnneeFiscale() != null
                    && !projetSelectionne.getAnneeFiscale().isBlank()) {
                exercice = projetSelectionne.getAnneeFiscale().trim();
            }

            // --- Activités du projet (avec plafond montant) ---
            List<ActiviteMontant> activites = new ArrayList<>();
            if (projetId != null) {
                try {
                    List<ActiviteMontant> liste = activiteData.listerParProjet(projetId);
                    if (liste != null) activites = liste;
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Activités indisponibles pour " + projetId, e);
                }
            }

            // --- Cumuls par activité (clés normalisées) ---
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
                    LOGGER.log(Level.WARNING, "Cumuls indisponibles pour " + projetId, e);
                }
            }

            // --- Coûts existants pour l'exercice sélectionné (pré-remplissage) ---
            Map<String, Long> existantsParActivite = new LinkedHashMap<>();
            if (projetId != null && exercice != null) {
                try {
                    List<CoutActiviteAnnuel> liste =
                            coutData.listerParProjetEtExercice(projetId, exercice);
                    if (liste != null) {
                        for (CoutActiviteAnnuel c : liste) {
                            if (c != null && c.getActivite() != null) {
                                existantsParActivite.put(
                                        c.getActivite().trim().toLowerCase(Locale.ROOT),
                                        c.getCoutAnnuelActivite());
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Coûts existants indisponibles", e);
                }
            }

            // --- Exercices distincts ---
            Set<String> exercicesSet = new LinkedHashSet<>();
            for (NomProjet p : projets) {
                if (p != null && p.getAnneeFiscale() != null && !p.getAnneeFiscale().isBlank()) {
                    exercicesSet.add(p.getAnneeFiscale().trim());
                }
            }
            if (projetId != null) {
                try {
                    List<CoutActiviteAnnuel> existants = coutData.listerParProjet(projetId);
                    if (existants != null) {
                        for (CoutActiviteAnnuel c : existants) {
                            if (c != null && c.getExerciceBudgetaire() != null
                                    && !c.getExerciceBudgetaire().isBlank()) {
                                exercicesSet.add(c.getExerciceBudgetaire().trim());
                            }
                        }
                    }
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "Exercices indisponibles", e);
                }
            }
            List<String> exercices = new ArrayList<>(exercicesSet);
            exercices.sort((a, b) -> b.compareToIgnoreCase(a));

            String csrf = getOrCreateCsrf(session);
            ThemeDefined theme = resolveTheme(session, currentUser);
            String success = decode(request.getParameter("success"));
            String error   = decode(request.getParameter("error"));

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, currentAcces,
                        projetId, projetSelectionne, exercice,
                        projets, activites, cumuls, existantsParActivite, exercices,
                        csrf, success, error, theme);
            }

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UIFormulaireCoutAnnuelActivite ERREUR", t);
            afficherErreur(response, t);
        }
    }

    // ============================================================
    // RENDU
    // ============================================================
    private void printPage(PrintWriter out,
                           HttpServletRequest request,
                           User user,
                           Acces acces,
                           String projetId,
                           NomProjet projetSelectionne,
                           String exercice,
                           List<NomProjet> projets,
                           List<ActiviteMontant> activites,
                           Map<String, Long> cumuls,
                           Map<String, Long> existantsParActivite,
                           List<String> exercices,
                           String csrf,
                           String success,
                           String error,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        String titre = "Coûts annuels par activité";
        ThemeConfig.Mode mode = theme.getMode() != null
                ? theme.getMode() : ThemeConfig.Mode.LIGHT;

        NumberFormat nf = FORMAT.get();

        String backListUrl = ctx + UI_LIST;
        if (projetId != null) {
            backListUrl += "?projetId=" + enc(projetId);
            if (exercice != null) backListUrl += "&exercice=" + enc(exercice);
        }

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\""
                + mode.name().toLowerCase(Locale.ROOT) + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>" + esc(titre) + " — DASIP</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head><body>");

        out.println("<div class=\"app-container\" id=\"app\""
                + " data-api=\"" + esc(ctx + API_URL) + "\""
                + " data-form=\"" + esc(ctx + FORM_URL) + "\""
                + " data-csrf=\"" + esc(csrf) + "\""
                + " data-list=\"" + esc(ctx + UI_LIST) + "\">");

        // Flash
        if (success != null) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ "
                    + esc(success) + "</div>");
        }
        if (error != null) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"6000\">❌ "
                    + esc(error) + "</div>");
        }

        // Barre de filtres
        out.println("<section class=\"filters-section\">");
        out.println("<div class=\"filters-row\">");

        out.println("<div class=\"filter-field filter-field-wide\">");
        out.println("<label for=\"projetId\">Projet *</label>");
        out.println("<select id=\"projetId\" name=\"projetId\" required>");
        out.println("<option value=\"\">-- Sélectionner un projet --</option>");
        for (NomProjet p : projets) {
            if (p == null || p.getProjetId() == null) continue;
            boolean sel = p.getProjetId().equalsIgnoreCase(projetId);
            String libelle = p.getProjetId()
                    + (p.getNomProjet() != null && !p.getNomProjet().isBlank()
                            ? " — " + p.getNomProjet().trim() : "");
            out.println("<option value=\"" + esc(p.getProjetId()) + "\""
                    + (sel ? " selected" : "") + ">" + esc(libelle) + "</option>");
        }
        out.println("</select>");
        out.println("<small id=\"projetHint\">Choisissez un projet pour afficher toutes ses activités.</small>");
        out.println("</div>");

        out.println("<div class=\"header-actions\">");
        out.println("<a href=\"" + esc(backListUrl) + "\" class=\"btn btn-ghost\">← Liste</a>");
        out.println("<a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">⌂ Dashboard</a>");
        out.println("</div>");

        out.println("</div>");
        out.println("</section>");

        // Section principale
        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<div class=\"section-title-group\">");
        out.println("<h2>💰 " + esc(titre) + "</h2>");
        if (projetId != null) {
            String pillProjet = projetId
                    + (projetSelectionne != null && projetSelectionne.getNomProjet() != null
                            && !projetSelectionne.getNomProjet().isBlank()
                            ? " — " + projetSelectionne.getNomProjet().trim() : "");
            out.println("<span class=\"pill\">Projet : " + esc(pillProjet) + "</span>");
        }
        if (exercice != null) {
            out.println("<span class=\"pill\">Exercice : " + esc(exercice) + "</span>");
        }
        out.println("</div>");
        out.println("<span class=\"results-count\">"
                + activites.size() + " activité(s)</span>");
        out.println("</div>");

        out.println("<div class=\"section-body\">");
        out.println("<form id=\"formCout\" method=\"post\" action=\""
                + esc(ctx + API_URL) + "\" novalidate>");

        // Exercice (une seule fois pour toutes les activités)
        out.println("<div class=\"form-grid\">");
        out.println("<div class=\"form-group\">");
        out.println("<label for=\"exercice\">Exercice budgétaire *</label>");
        out.println("<input type=\"text\" id=\"exercice\" name=\"exercice\" "
                + "list=\"listeExercices\" maxlength=\"" + MAX_EXERCICE_LEN + "\" "
                + "value=\"" + esc(safe(exercice)) + "\" "
                + "placeholder=\"ex: 2025-2026\" required>");
        out.println("<datalist id=\"listeExercices\">");
        for (String ex : exercices) {
            if (ex != null) out.println("<option value=\"" + esc(ex) + "\">");
        }
        out.println("</datalist>");
        out.println("</div>");
        out.println("</div>");

        // Tableau des activités
        out.println("<div class=\"activites-table-wrap\">");
        out.println("<table class=\"activites-table\">");
        out.println("<thead><tr>");
        out.println("<th>Activité</th>");
        out.println("<th>Plafond (HTG)</th>");
        out.println("<th>Cumul autres (HTG)</th>");
        out.println("<th>Coût annuel (HTG)</th>");
        out.println("<th>Disponible (HTG)</th>");
        out.println("</tr></thead>");
        out.println("<tbody>");

        if (activites.isEmpty()) {
            out.println("<tr><td colspan=\"5\" class=\"empty-row\">"
                    + (projetId == null
                        ? "Sélectionnez un projet pour afficher ses activités."
                        : "Aucune activité enregistrée pour ce projet.")
                    + "</td></tr>");
        } else {
            for (ActiviteMontant a : activites) {
                if (a == null || a.getNom() == null) continue;
                String nom = a.getNom().trim();
                long plafondAct = a.getMontant();
                String cle = nom.toLowerCase(Locale.ROOT);

                Long cumulObj = cumuls.get(cle);
                long cumulTotal = cumulObj != null ? cumulObj : 0L;

                Long existantObj = existantsParActivite.get(cle);
                long montantCourant = existantObj != null ? existantObj : 0L;

                long cumulAutres = existantObj != null
                        ? Math.max(0L, cumulTotal - montantCourant)
                        : cumulTotal;
                long dispo = Math.max(0L, plafondAct - cumulAutres);

                out.println("<tr class=\"activite-row\""
                        + " data-activite=\"" + esc(nom) + "\""
                        + " data-plafond=\"" + plafondAct + "\""
                        + " data-cumul-autres=\"" + cumulAutres + "\">");
                out.println("<td class=\"cell-nom\">" + esc(nom) + "</td>");
                out.println("<td class=\"cell-num\">" + nf.format(plafondAct) + "</td>");
                out.println("<td class=\"cell-num\">" + nf.format(cumulAutres) + "</td>");
                out.println("<td class=\"cell-input\">");
                out.println("<input type=\"text\" class=\"montant-input\" "
                        + "inputmode=\"decimal\" autocomplete=\"off\" "
                        + "value=\"" + esc(montantCourant > 0
                                ? nf.format(montantCourant) : "") + "\" "
                        + "placeholder=\"0.00\">");
                out.println("</td>");
                out.println("<td class=\"cell-num cell-dispo\">"
                        + nf.format(dispo) + "</td>");
                out.println("</tr>");
            }
        }

        out.println("</tbody>");
        out.println("</table>");
        out.println("</div>");

        out.println("<div id=\"controle\" class=\"controle\" aria-live=\"polite\"></div>");

        out.println("</div>"); // section-body

        // Footer
        out.println("<div class=\"section-footer\">");
        out.println("<a href=\"" + esc(backListUrl) + "\" class=\"btn btn-ghost\">Annuler</a>");
        out.println("<button type=\"submit\" form=\"formCout\" id=\"btnSave\" class=\"btn btn-primary\">"
                + "💾 Enregistrer toutes les activités</button>");
        out.println("</div>");

        out.println("</div>"); // section
        out.println("</div>"); // app-container

        out.println("<div id=\"toast-container\" class=\"toast-container\" aria-live=\"polite\"></div>");

        printScript(out);
        out.println("</body></html>");
    }

    // ============================================================
    // CSS — 100 % basé sur ThemeConfig
    // ============================================================
    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;"
                + "background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");

        out.println(".app-container{display:flex;flex-direction:column;height:100vh;"
                + "width:100%;padding:10px 16px 8px;gap:8px;}");

        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;"
                + "border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;"
                + "border:none;cursor:pointer;font-family:inherit;"
                + "transition:transform .15s ease,box-shadow .15s ease,background .15s ease;"
                + "white-space:nowrap;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));"
                + "color:var(--text-on-primary);"
                + "box-shadow:0 2px 0 var(--primaire-ombre),"
                + "0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);"
                + "box-shadow:0 3px 0 var(--primaire-ombre),"
                + "0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}");
        out.println(".btn-primary:disabled{opacity:.6;cursor:not-allowed;}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);"
                + "border:1px solid var(--border);"
                + "box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        out.println(".btn-ghost:hover{background:var(--primaire-leger);"
                + "border-color:var(--primaire);transform:translateY(-1px);}");

        out.println(".alert{padding:8px 14px;border-radius:9px;font-size:12.5px;"
                + "font-weight:600;display:flex;align-items:center;gap:10px;flex-shrink:0;}");
        out.println(".alert-success{background:var(--success-subtle);"
                + "color:var(--success-active);border:1px solid var(--success);}");
        out.println(".alert-error{background:var(--error-subtle);"
                + "color:var(--error-active);border:1px solid var(--error);}");

        out.println(".filters-section{flex-shrink:0;}");
        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;"
                + "gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;"
                + "border:1px solid var(--border);"
                + "box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;"
                + "flex:0 1 220px;min-width:160px;}");
        out.println(".filter-field-wide{flex:1 1 320px;min-width:220px;}");
        out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);"
                + "text-transform:uppercase;letter-spacing:.5px;}");
        out.println(".filter-field select,.filter-field input{padding:7px 9px;"
                + "border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;"
                + "font-family:inherit;background:var(--bg);color:var(--text);"
                + "font-weight:500;transition:all .15s ease;cursor:pointer;"
                + "box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".filter-field select:focus,.filter-field input:focus{outline:none;"
                + "border-color:var(--primaire);background:var(--card);"
                + "box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
        out.println(".filter-field small{color:var(--muted);font-size:11px;}");

        out.println(".header-actions{display:flex;gap:6px;flex-wrap:wrap;"
                + "align-items:center;margin-left:auto;}");

        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;"
                + "background:var(--card);border-radius:12px;overflow:hidden;"
                + "border:1px solid var(--border);"
                + "box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));"
                + "color:var(--text-on-primary);padding:8px 16px;display:flex;"
                + "justify-content:space-between;align-items:center;flex-wrap:wrap;"
                + "gap:8px;flex-shrink:0;}");
        out.println(".section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
        out.println(".section-header h2{font-size:13.5px;font-weight:700;"
                + "display:flex;align-items:center;gap:8px;}");
        out.println(".pill{background:color-mix(in srgb, var(--text-on-primary) 16%, transparent);"
                + "border:1px solid color-mix(in srgb, var(--text-on-primary) 30%, transparent);"
                + "padding:2px 10px;border-radius:50px;font-size:11.5px;font-weight:600;}");
        out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);"
                + "padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");

        out.println(".section-body{flex:1 1 auto;padding:18px 22px;overflow:auto;min-height:0;}");

        out.println(".form-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));"
                + "gap:14px 20px;margin-bottom:16px;}");
        out.println(".form-group{display:flex;flex-direction:column;gap:6px;}");
        out.println(".form-group label{font-size:12px;font-weight:700;color:var(--muted);"
                + "text-transform:uppercase;letter-spacing:.4px;}");
        out.println(".form-group input{padding:10px 14px;border:1.5px solid var(--border);"
                + "border-radius:9px;font-size:14px;background:var(--bg);"
                + "color:var(--text);font-weight:600;font-variant-numeric:tabular-nums;"
                + "transition:all .15s ease;}");
        out.println(".form-group input:focus{outline:none;border-color:var(--primaire);"
                + "background:var(--card);"
                + "box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 16%, transparent);}");

        // Tableau d'activités
        out.println(".activites-table-wrap{overflow-x:auto;margin-top:12px;"
                + "border:1px solid var(--border);border-radius:10px;background:var(--card);}");
        out.println(".activites-table{width:100%;border-collapse:collapse;font-size:13px;}");
        out.println(".activites-table th{background:var(--bg-alt);color:var(--muted);"
                + "font-size:11px;text-transform:uppercase;letter-spacing:.4px;"
                + "padding:10px 12px;text-align:left;border-bottom:1px solid var(--border);"
                + "white-space:nowrap;}");
        out.println(".activites-table td{padding:8px 12px;border-bottom:1px solid var(--border);}");
        out.println(".activites-table tr:last-child td{border-bottom:none;}");
        out.println(".activites-table .cell-nom{font-weight:600;color:var(--text);}");
        out.println(".activites-table .cell-num{text-align:right;"
                + "font-variant-numeric:tabular-nums;color:var(--muted);}");
        out.println(".activites-table .cell-input{padding:4px 8px;}");
        out.println(".activites-table .montant-input{width:100%;padding:8px 10px;"
                + "border:1.5px solid var(--border);border-radius:8px;font-size:13px;"
                + "font-weight:600;font-variant-numeric:tabular-nums;background:var(--bg);"
                + "color:var(--text);text-align:right;transition:all .15s ease;}");
        out.println(".activites-table .montant-input:focus{outline:none;"
                + "border-color:var(--primaire);background:var(--card);"
                + "box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 16%, transparent);}");
        out.println(".activites-table .montant-input.invalide{border-color:var(--error);"
                + "background:var(--error-subtle);}");
        out.println(".activites-table .cell-dispo{font-weight:700;color:var(--success);}");
        out.println(".activites-table .empty-row{text-align:center;color:var(--muted);padding:24px;}");

        out.println(".controle{margin-top:8px;min-height:26px;font-size:12.5px;font-weight:600;}");
        out.println(".controle .msg-ok{display:block;padding:8px 12px;border-radius:8px;"
                + "background:var(--success-subtle);color:var(--success-active);"
                + "border-left:4px solid var(--success);}");
        out.println(".controle .msg-err{display:block;padding:8px 12px;border-radius:8px;"
                + "background:var(--error-subtle);color:var(--error-active);"
                + "border-left:4px solid var(--error);}");

        out.println(".section-footer{flex-shrink:0;padding:12px 22px;"
                + "border-top:1px solid var(--border);background:var(--bg-alt);"
                + "display:flex;justify-content:flex-end;gap:10px;flex-wrap:wrap;}");

        out.println(".toast-container{position:fixed;top:18px;right:18px;z-index:3000;"
                + "display:flex;flex-direction:column;gap:10px;pointer-events:none;}");
        out.println(".toast{max-width:380px;padding:11px 15px;border-radius:8px;"
                + "border-left:4px solid var(--primaire);background:var(--card);"
                + "color:var(--text);box-shadow:0 8px 24px var(--shadow);"
                + "font-size:12.5px;font-weight:600;pointer-events:auto;"
                + "animation:toast-in .22s ease forwards;}");
        out.println(".toast.success{border-left-color:var(--success);}");
        out.println(".toast.error{border-left-color:var(--error);}");
        out.println(".toast.leaving{animation:toast-out .22s ease forwards;}");
        out.println("@keyframes toast-in{from{opacity:0;transform:translateX(20px);}to{opacity:1;transform:translateX(0);}}");
        out.println("@keyframes toast-out{from{opacity:1;transform:translateX(0);}to{opacity:0;transform:translateX(20px);}}");

        out.println("@media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}");
        out.println("@media(max-width:900px){");
        out.println("  .app-container{height:auto;min-height:100vh;padding:10px;}");
        out.println("  .section{min-height:320px;}");
        out.println("  .form-grid{grid-template-columns:1fr;}");
        out.println("}");
        out.println("@media(max-width:600px){");
        out.println("  .filters-row{flex-direction:column;align-items:stretch;}");
        out.println("  .header-actions .btn{flex:1;justify-content:center;}");
        out.println("  .section-footer{flex-direction:column;}");
        out.println("  .section-footer .btn{width:100%;}");
        out.println("  .activites-table th:nth-child(3),");
        out.println("  .activites-table td:nth-child(3){display:none;}");
        out.println("}");
        out.println("</style>");
    }

    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String success = cfg.get("success");
        String error   = cfg.get("error");

        StringBuilder sb = new StringBuilder(1536);
        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");

        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-leger:").append(dark
                ? ThemeConfig.assombrir(primary, 0.70)
                : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");

        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --success:").append(success).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(error).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");

        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");
        sb.append("  --text-on-primary:").append(cfg.get("text-on-primary")).append(";\n");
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
        try (Connection conn = DatabaseConnection.getInstance()
                .getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            ThemeDefined theme = ThemeDefined.fromThemeConfig(cfg);
            if (session != null) session.setAttribute(SESS_THEME, theme);
            return theme;
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Thème indisponible pour " + user.getEmail(), e);
            return ThemeDefined.parDefaut();
        }
    }

    // ============================================================
    // JS — collecte des montants + envoi groupé
    // ============================================================
    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");
        out.println("var root = document.getElementById('app');");
        out.println("var API  = root.dataset.api;");
        out.println("var CSRF = root.dataset.csrf;");
        out.println("var LIST = root.dataset.list;");
        out.println("var FORM = root.dataset.form;");

        out.println("var elProjet   = document.getElementById('projetId');");
        out.println("var elExercice = document.getElementById('exercice');");
        out.println("var elControle = document.getElementById('controle');");
        out.println("var btnSave    = document.getElementById('btnSave');");
        out.println("var form       = document.getElementById('formCout');");
        out.println("var toasts     = document.getElementById('toast-container');");

        out.println("function fmt(n){return new Intl.NumberFormat('en-US',{minimumFractionDigits:2,maximumFractionDigits:2}).format(Number(n)||0);}");
        out.println("function parseMontant(s){if(s==null)return NaN;var c=String(s).replace(/,/g,'').replace(/\\s|HTG/gi,'').trim();if(c===''||c==='.'||c==='-')return NaN;var n=Number(c);return isFinite(n)?Math.round(n):NaN;}");
        out.println("function toast(msg,type){type=type||'success';var t=document.createElement('div');t.className='toast '+type;t.textContent=msg;toasts.appendChild(t);setTimeout(function(){t.classList.add('leaving');setTimeout(function(){t.remove();},240);},3500);}");

        out.println("function collecterLignes(){");
        out.println("  var lignes = [];");
        out.println("  document.querySelectorAll('.activite-row').forEach(function(tr){");
        out.println("    var act = tr.getAttribute('data-activite');");
        out.println("    var plafond = Number(tr.getAttribute('data-plafond')||0);");
        out.println("    var cumulAutres = Number(tr.getAttribute('data-cumul-autres')||0);");
        out.println("    var inp = tr.querySelector('.montant-input');");
        out.println("    var v = parseMontant(inp.value);");
        out.println("    if (!isFinite(v)) v = 0;");
        out.println("    lignes.push({activite:act, montant:v, plafond:plafond, cumulAutres:cumulAutres, input:inp, row:tr});");
        out.println("  });");
        out.println("  return lignes;");
        out.println("}");

        out.println("function verifierSaisie(){");
        out.println("  elControle.innerHTML='';");
        out.println("  var ok = true; var msg = '';");
        out.println("  if(!elProjet.value){ok=false;msg='Sélectionnez un projet.';}");
        out.println("  else if(!(elExercice.value||'').trim()){ok=false;msg='Saisissez un exercice budgétaire.';}");
        out.println("  if(!ok){");
        out.println("    var d=document.createElement('div');d.className='msg-err';d.textContent=msg;");
        out.println("    elControle.appendChild(d); btnSave.disabled=true; return false;");
        out.println("  }");
        out.println("  var lignes = collecterLignes();");
        out.println("  lignes.forEach(function(l){");
        out.println("    l.input.classList.remove('invalide');");
        out.println("    if (l.montant < 0) { ok=false; msg='Montant négatif pour '+l.activite+'.'; l.input.classList.add('invalide'); }");
        out.println("    else if (l.plafond > 0 && (l.cumulAutres + l.montant) > l.plafond) {");
        out.println("      ok=false;");
        out.println("      msg='Plafond dépassé pour '+l.activite+' : cumul '+fmt(l.cumulAutres)+' + saisi '+fmt(l.montant)+' > '+fmt(l.plafond)+' HTG.';");
        out.println("      l.input.classList.add('invalide');");
        out.println("    }");
        out.println("    var dispo = Math.max(0, l.plafond - l.cumulAutres - l.montant);");
        out.println("    var cellDispo = l.row.querySelector('.cell-dispo');");
        out.println("    if (cellDispo) cellDispo.textContent = fmt(dispo);");
        out.println("  });");
        out.println("  if(!ok){");
        out.println("    var d=document.createElement('div');d.className='msg-err';d.textContent=msg;");
        out.println("    elControle.appendChild(d); btnSave.disabled=true; return false;");
        out.println("  }");
        out.println("  var d2=document.createElement('div');d2.className='msg-ok';d2.textContent='✔ Saisie valide.';");
        out.println("  elControle.appendChild(d2); btnSave.disabled=false; return true;");
        out.println("}");

        // Rechargement au changement de projet
        out.println("elProjet.addEventListener('change', function(){");
        out.println("  var p = elProjet.value;");
        out.println("  var url = FORM + '?projetId=' + encodeURIComponent(p || '');");
        out.println("  if (elExercice.value) url += '&exercice=' + encodeURIComponent(elExercice.value.trim());");
        out.println("  window.location.href = url;");
        out.println("});");

        out.println("elExercice.addEventListener('input', verifierSaisie);");
        out.println("document.querySelectorAll('.montant-input').forEach(function(inp){");
        out.println("  inp.addEventListener('input', verifierSaisie);");
        out.println("  inp.addEventListener('blur', function(){");
        out.println("    var v=parseMontant(inp.value);");
        out.println("    if(isFinite(v)&&v>0) inp.value=fmt(v);");
        out.println("    verifierSaisie();");
        out.println("  });");
        out.println("});");

        // Auto-hide alertes
        out.println("document.querySelectorAll('[data-auto-hide]').forEach(function(el){");
        out.println("  var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("  setTimeout(function(){ el.style.transition='opacity .5s ease'; el.style.opacity='0';");
        out.println("    setTimeout(function(){ el.style.display='none'; },500); }, delay);");
        out.println("});");

        // Soumission groupée
        out.println("form.addEventListener('submit', function(e){");
        out.println("  e.preventDefault();");
        out.println("  if(!verifierSaisie()) return;");
        out.println("  var lignes = collecterLignes();");
        out.println("  var body = {");
        out.println("    exercice: elExercice.value.trim(),");
        out.println("    projetId: elProjet.value,");
        out.println("    lignes: lignes.map(function(l){ return {activite:l.activite, coutAnnuelActivite:l.montant}; })");
        out.println("  };");
        out.println("  btnSave.disabled=true;");
        out.println("  var label=btnSave.textContent;");
        out.println("  btnSave.textContent='⏳ Enregistrement…';");
        out.println("  fetch(API, {method:'POST', credentials:'same-origin', cache:'no-store',");
        out.println("    headers:{'Content-Type':'application/json','Accept':'application/json','X-CSRF-Token':CSRF},");
        out.println("    body: JSON.stringify(body)})");
        out.println("    .then(function(r){return r.json().then(function(j){return {ok:r.ok,data:j};});})");
        out.println("    .then(function(res){");
        out.println("      if(!res.ok || !res.data.succes) throw new Error(res.data.message||'Enregistrement impossible');");
        out.println("      toast(res.data.message||'Enregistré','success');");
        out.println("      var dest = LIST + '?projetId=' + encodeURIComponent(elProjet.value) + '&exercice=' + encodeURIComponent(elExercice.value.trim()) + '&success=' + encodeURIComponent(res.data.message||'Enregistré');");
        out.println("      setTimeout(function(){ window.location.href = dest; }, 700);");
        out.println("    })");
        out.println("    .catch(function(err){toast(err.message,'error');})");
        out.println("    .finally(function(){btnSave.textContent=label;btnSave.disabled=false;});");
        out.println("});");

        out.println("verifierSaisie();");
        out.println("})();");
        out.println("</script>");
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================
    private String getOrCreateCsrf(HttpSession session) {
        if (session == null) return "";
        Object v = session.getAttribute(SESS_CSRF);
        if (v instanceof String s && !s.isBlank()) return s;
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

    private void afficherErreur(HttpServletResponse response, Throwable t) {
        try {
            if (response.isCommitted()) return;
            response.reset();
            response.setStatus(500);
            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                out.println("<h1>Erreur</h1><pre>" + esc(t.getMessage()) + "</pre>");
            }
        } catch (Exception ignored) {}
    }

    private void redirectTo(HttpServletRequest req, HttpServletResponse resp, String path)
            throws IOException {
        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;
        String ctx = req.getContextPath() == null ? "" : req.getContextPath();
        resp.setStatus(302);
        resp.setHeader("Location", ctx + path);
        resp.setHeader("Cache-Control", "no-store");
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safe(String s) { return s == null ? "" : s; }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String enc(String s) {
        return s == null ? "" : URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private String decode(String s) {
        if (s == null) return null;
        try { return URLDecoder.decode(s, StandardCharsets.UTF_8); }
        catch (IllegalArgumentException e) { return null; }
    }
}