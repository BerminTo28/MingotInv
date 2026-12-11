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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-reamenagements")
public class UIReamenagement extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIReamenagement.class.getName());

    private static final String MODULE     = "investissements";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_LEN_MESSAGE = 500;

    private final InvestissementData investissementData = new InvestissementData();

    private static final NumberFormat FORMAT_MONTANT = NumberFormat.getInstance(Locale.US);
    static {
        FORMAT_MONTANT.setMinimumFractionDigits(2);
        FORMAT_MONTANT.setMaximumFractionDigits(2);
        FORMAT_MONTANT.setGroupingUsed(true);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        LOGGER.info("UIReamenagement.doGet()");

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
            redirectTo(request, response, "/login?error=" + encode("Accès refusé"));
            return;
        }

        boolean canModify = currentAcces.hasModify(MODULE);

       // Messages flash (session) en priorité, puis paramètres d'URL
       String success = Flash.consumeSuccess(session);
       String error   = Flash.consumeError(session);
       if (success == null) success = decodeMessage(request.getParameter("success"));
       if (error == null)   error   = decodeMessage(request.getParameter("error"));

        String exercice = trimOrNull(request.getParameter("exercice"));
        String pouvoir  = trimOrNull(request.getParameter("pouvoir"));
        String secteur  = trimOrNull(request.getParameter("secteur"));
        String entite   = trimOrNull(request.getParameter("entite"));
        String projetId = trimOrNull(request.getParameter("projetId"));

        boolean filtrePret = (exercice != null);

        List<String> exercicesTemp = investissementData.findDistinctExercices();
        List<String> exercices = (exercicesTemp != null) ? exercicesTemp : new ArrayList<>();

        List<Integer> pouvoirs = (exercice != null)
                ? safeList(investissementData.findDistinctPouvoirs(exercice))
                : new ArrayList<Integer>();

        List<Integer> secteurs = (exercice != null)
                ? safeList(investissementData.findDistinctSecteurs(exercice))
                : new ArrayList<Integer>();

        List<String> entites = (exercice != null)
                ? safeList(investissementData.findDistinctEntites(exercice))
                : new ArrayList<String>();

        List<String> projetsDisponibles;
        if (filtrePret) {
            List<Investissement> lignes = investissementData.findAlineasByCriteres(
                    exercice, pouvoir, secteur, entite, null);
            Map<String, String> uniq = new LinkedHashMap<>();
            for (Investissement inv : lignes) {
                if (inv == null || inv.getProjetId() == null) continue;
                uniq.putIfAbsent(inv.getProjetId(), safe(inv.getLibelle(), "—"));
            }
            projetsDisponibles = new ArrayList<>(uniq.keySet());
        } else {
            projetsDisponibles = new ArrayList<>();
        }

        List<Investissement> alineas;
        boolean sourceProjets;
        if (filtrePret && projetId != null) {
            List<Investissement> depuisProjets = investissementData
                    .findAlineasDepuisProjetsFiltres(exercice, projetId);

            if (!depuisProjets.isEmpty()) {
                alineas = depuisProjets;
                sourceProjets = true;
            } else {
                alineas = investissementData.findAlineasByCriteres(
                        exercice, pouvoir, secteur, entite, projetId);
                sourceProjets = false;
            }
        } else {
            alineas = new ArrayList<>();
            sourceProjets = false;
        }

        String csrf = getOrCreateCsrfToken(session);

        // Résolution du thème unifiée avec UIInvestissements et UIProjet
        ThemeDefined theme = resolveTheme(currentUser);

        appliquerHeadersSecurite(response);
        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request, currentUser, canModify, csrf,
                    exercice, pouvoir, secteur, entite, projetId,
                    filtrePret, sourceProjets,
                    exercices, pouvoirs, secteurs, entites, projetsDisponibles,
                    alineas,
                    success, error,
                    theme);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser, boolean canModify, String csrf,
                           String exercice, String pouvoir, String secteur,
                           String entite, String projetId,
                           boolean filtrePret, boolean sourceProjets,
                           List<String> exercices,
                           List<Integer> pouvoirs,
                           List<Integer> secteurs,
                           List<String> entites,
                           List<String> projetsDisponibles,
                           List<Investissement> alineas,
                           String success, String error,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        int nbAlineas = alineas != null ? alineas.size() : 0;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Réaménagement budgétaire</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        out.println("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        // Alertes flash auto-masquées
        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ " + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"5000\">❌ " + esc(error) + "</div>");
        }

        // Section des filtres harmonisée
        printSectionFiltres(out, ctx,
                exercice, pouvoir, secteur, entite, projetId,
                exercices, pouvoirs, secteurs, entites, projetsDisponibles);

        // Section principale (tableau ou état vide)
        out.println("<div class=\"section\">");

        if (!filtrePret) {
            out.println("<div class=\"section-body\">");
            out.println("  <div class=\"empty-state\">");
            out.println("    <div class=\"empty-icon\"><i class=\"fas fa-filter\"></i></div>");
            out.println("    <h2>Sélectionnez un exercice fiscal</h2>");
            out.println("    <p>Le tableau se mettra à jour automatiquement dès la sélection de l'exercice.</p>");
            out.println("  </div>");
            out.println("</div>");
        } else if (projetId == null) {
            out.println("<div class=\"section-body\">");
            out.println("  <div class=\"empty-state\">");
            out.println("    <div class=\"empty-icon\"><i class=\"fas fa-hand-point-up\"></i></div>");
            out.println("    <h2>Sélectionnez un projet</h2>");
            out.println("    <p>Choisissez un projet dans la liste pour afficher et réaménager ses alinéas.</p>");
            out.println("  </div>");
            out.println("</div>");
        } else if (alineas.isEmpty()) {
            out.println("<div class=\"section-body\">");
            out.println("  <div class=\"empty-state\">");
            out.println("    <div class=\"empty-icon\"><i class=\"fas fa-inbox\"></i></div>");
            out.println("    <h2>Aucun alinéa trouvé</h2>");
            out.println("    <p>Aucun alinéa pour ce projet (ni dans <code>projets</code>, ni dans <code>investissements</code>).</p>");
            out.println("  </div>");
            out.println("</div>");
        } else {
            printSectionTableau(out, ctx, canModify, exercice, projetId, sourceProjets, alineas);
        }

        out.println("</div>"); // .section

        // Pied de page identique aux autres vues
        out.println("<div class=\"page-footer\">");
        out.println("  <span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("  <span>Total alinéas affichés : <strong>" + nbAlineas + "</strong></span>");
        out.println("</div>");

        out.println("</div>"); // .app-container

        printScript(out);
        out.println("</body>");
        out.println("</html>");
    }

    private void printSectionFiltres(PrintWriter out, String ctx,
                                     String exercice, String pouvoir, String secteur,
                                     String entite, String projetId,
                                     List<String> exercices,
                                     List<Integer> pouvoirs,
                                     List<Integer> secteurs,
                                     List<String> entites,
                                     List<String> projetsDisponibles) {

        out.println("<section class=\"filters-section\">");
        out.println("  <form method=\"get\" action=\"" + esc(ctx) + "/ui-reamenagements\" id=\"filtresForm\" class=\"filters-row\">");

        out.println("    <div class=\"filter-field\">");
        out.println("      <label for=\"fExercice\">Exercice fiscal</label>");
        out.println("      <select id=\"fExercice\" name=\"exercice\" class=\"auto-filter\" data-level=\"1\" required>");
        out.println("        <option value=\"\">— Sélectionner —</option>");
        for (String ex : exercices) {
            if (ex == null) continue;
            boolean sel = ex.equals(exercice);
            out.println("        <option value=\"" + esc(ex) + "\"" + (sel ? " selected" : "") + ">"
                    + esc(ex) + "</option>");
        }
        out.println("      </select>");
        out.println("    </div>");

        out.println("    <div class=\"filter-field\">");
        out.println("      <label for=\"fPouvoir\">Pouvoir</label>");
        out.println("      <select id=\"fPouvoir\" name=\"pouvoir\" class=\"auto-filter\" data-level=\"2\" "
                + (exercice == null ? "disabled" : "") + ">");
        out.println("        <option value=\"\">— Tous —</option>");
        for (Integer p : pouvoirs) {
            if (p == null) continue;
            String lib = Constantes.getPouvoirLibelle(p);
            boolean sel = String.valueOf(p).equals(pouvoir);
            out.println("        <option value=\"" + p + "\"" + (sel ? " selected" : "") + ">"
                    + p + " — " + esc(lib) + "</option>");
        }
        out.println("      </select>");
        out.println("    </div>");

        out.println("    <div class=\"filter-field\">");
        out.println("      <label for=\"fSecteur\">Secteur</label>");
        out.println("      <select id=\"fSecteur\" name=\"secteur\" class=\"auto-filter\" data-level=\"2\" "
                + (exercice == null ? "disabled" : "") + ">");
        out.println("        <option value=\"\">— Tous —</option>");
        for (Integer s : secteurs) {
            if (s == null) continue;
            String lib = Constantes.getSecteurLibelle(s);
            boolean sel = String.valueOf(s).equals(secteur);
            out.println("        <option value=\"" + s + "\"" + (sel ? " selected" : "") + ">"
                    + s + " — " + esc(lib) + "</option>");
        }
        out.println("      </select>");
        out.println("    </div>");

        out.println("    <div class=\"filter-field\">");
        out.println("      <label for=\"fEntite\">Entité / Ministère</label>");
        out.println("      <select id=\"fEntite\" name=\"entite\" class=\"auto-filter\" data-level=\"2\" "
                + (exercice == null ? "disabled" : "") + ">");
        out.println("        <option value=\"\">— Toutes —</option>");
        if (entites != null) {
            for (String code : entites) {
                if (code == null) continue;
                String sigle = Constantes.getSigleFromCode(code);
                String label = (sigle != null) ? (sigle + " (" + code + ")") : code;
                boolean sel = code.equals(entite);
                out.println("        <option value=\"" + esc(code) + "\"" + (sel ? " selected" : "") + ">"
                        + esc(label) + "</option>");
            }
        }
        out.println("      </select>");
        out.println("    </div>");

        out.println("    <div class=\"filter-field filter-field-wide\">");
        out.println("      <label for=\"fProjet\">Projet</label>");
        out.println("      <select id=\"fProjet\" name=\"projetId\" class=\"auto-filter\" data-level=\"3\" "
                + (exercice == null ? "disabled" : "") + ">");
        if (exercice == null) {
            out.println("        <option value=\"\">— Sélectionnez un exercice —</option>");
        } else if (projetsDisponibles == null || projetsDisponibles.isEmpty()) {
            out.println("        <option value=\"\">— Aucun projet —</option>");
        } else {
            out.println("        <option value=\"\">— Sélectionner —</option>");
            for (String pid : projetsDisponibles) {
                if (pid == null) continue;
                boolean sel = pid.equals(projetId);
                out.println("        <option value=\"" + esc(pid) + "\"" + (sel ? " selected" : "") + ">"
                        + esc(pid) + "</option>");
            }
        }
        out.println("      </select>");
        out.println("    </div>");

        out.println("    <div class=\"filter-buttons\">");
        out.println("      <a href=\"" + esc(ctx) + "/ui-reamenagements\" class=\"btn-filter btn-filter-secondary\">Réinitialiser</a>");
        out.println("    </div>");

        out.println("    <div class=\"header-actions\">");
        out.println("      <a href=\"" + esc(ctx) + "/ui-investissements\" class=\"btn btn-ghost\">📊 Investissements</a>");
        out.println("      <a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        out.println("    </div>");

        out.println("  </form>");
        out.println("  <div class=\"filters-loader\" id=\"filtresLoader\"></div>");
        out.println("</section>");
    }

    private void printSectionTableau(PrintWriter out, String ctx, boolean canModify,
                                     String exercice, String projetId,
                                     boolean sourceProjets,
                                     List<Investissement> alineas) {

        // En-tête de la section tableau avec le bandeau projet
        out.println("<div class=\"section-header\">");
        out.println("  <div class=\"section-title-group\">");
        out.println("    <h2><span class=\"code-cell\">" + esc(safe(projetId, "")) + "</span> Réaménagement budgétaire</h2>");
        out.println("    <span class=\"results-count\">Exercice " + esc(safe(exercice, "—")) + " · Source : " + (sourceProjets ? "projets" : "investissements") + "</span>");
        out.println("  </div>");
        if (canModify) {
            String urlForm = ctx + "/ui-form-reamenagement"
                    + "?exercice=" + encode(exercice)
                    + "&projetIdSource=" + encode(projetId);
            out.println("  <a href=\"" + esc(urlForm) + "\" class=\"btn btn-primary\">");
            out.println("    <i class=\"fas fa-random\"></i> Réaménager ce projet");
            out.println("  </a>");
        }
        out.println("</div>");

        out.println("<div class=\"section-body\">");
        out.println("  <table class=\"data-table\">");
        out.println("    <thead><tr>");
        out.println("      <th>Projet ID</th>");
        out.println("      <th>Libellé</th>");
        out.println("      <th class=\"center\">Alinéa</th>");
        out.println("      <th class=\"right\">Montant alloué</th>");
        out.println("      <th class=\"right\">Affectation</th>");
        out.println("      <th class=\"right\">Désaffectation</th>");
        if (canModify) {
            out.println("      <th class=\"center\">Actions</th>");
        }
        out.println("    </tr></thead>");
        out.println("    <tbody>");

        for (Investissement inv : alineas) {
            if (inv == null) continue;

            out.println("      <tr>");
            out.println("        <td><span class=\"code-cell\">" + esc(safe(inv.getProjetId(), "")) + "</span></td>");
            out.println("        <td class=\"libelle-cell\" title=\"" + esc(safe(inv.getLibelle(), "")) + "\">"
                    + esc(safe(inv.getLibelle(), "—")) + "</td>");
            out.println("        <td class=\"center\"><span class=\"badge badge-alinea\">" + inv.getAlineaId() + "</span></td>");
            out.println("        <td class=\"right\">" + FORMAT_MONTANT.format(inv.getTtAllocations()) + "</td>");
            out.println("        <td class=\"right muted\">—</td>");
            out.println("        <td class=\"right muted\">—</td>");

            if (canModify) {
                String url = ctx + "/ui-form-reamenagement"
                        + "?exercice=" + encode(exercice)
                        + "&projetIdSource=" + encode(safe(inv.getProjetId(), ""));
                out.println("        <td class=\"center\">");
                out.println("          <a href=\"" + esc(url) + "\" class=\"icon-btn\" title=\"Réaménager\">");
                out.println("            <i class=\"fas fa-random\"></i>");
                out.println("          </a>");
                out.println("        </td>");
            }

            out.println("      </tr>");
        }

        out.println("    </tbody>");
        out.println("  </table>");
        out.println("</div>");
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");

        out.println(".app-container{display:flex;flex-direction:column;height:100vh;width:100%;padding:10px 16px 8px;gap:8px;}");

        // Boutons harmonisés
        out.println(".header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto;}");
        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}");
        out.println(".btn-primary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre),0 1px 3px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        out.println(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}");
        out.println(".btn-ghost:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}");

        // Alertes
        out.println(".alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;display:flex;align-items:center;gap:10px;flex-shrink:0;}");
        out.println(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");

        // Filtres
        out.println(".filters-section{position:relative;flex-shrink:0;overflow:hidden;border-radius:12px;}");
        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 160px;min-width:120px;}");
        out.println(".filter-field-wide{flex:1 1 240px;min-width:180px;}");
        out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".filter-field select{padding:7px 9px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;cursor:pointer;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".filter-field select:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
        out.println(".filter-field select:hover:not(:disabled){border-color:var(--primaire);background:var(--card);}");
        out.println(".filter-field select:disabled{opacity:0.6;cursor:not-allowed;}");

        out.println(".filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}");
        out.println(".btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:8px 14px;border-radius:9px;font-family:inherit;font-size:11.5px;font-weight:800;letter-spacing:0.4px;cursor:pointer;border:none;text-decoration:none;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;text-transform:uppercase;}");
        out.println(".btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire),0 3px 8px color-mix(in srgb, var(--primaire) 12%, transparent);}");
        out.println(".btn-filter-secondary:hover{transform:translateY(-1px);background:var(--primaire-leger);box-shadow:0 3px 0 var(--primaire),0 6px 12px color-mix(in srgb, var(--primaire) 20%, transparent);}");
        out.println(".btn-filter-secondary:active{transform:translateY(1px);box-shadow:0 0 0 var(--primaire);}");

        out.println(".filters-loader{position:absolute;left:0;bottom:0;height:3px;width:0;background:linear-gradient(90deg,var(--primaire),var(--primaire-clair));transition:width .6s ease;z-index:10;}");
        out.println(".filters-section.loading .filters-loader{width:100%;}");
        out.println(".filters-section.loading select{opacity:.65;pointer-events:none;}");

        // Carte section principale
        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
        out.println(".section-header h2{font-size:13.5px;font-weight:700;display:flex;align-items:center;gap:8px;color:var(--text-on-primary);}");
        out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");

        out.println(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");

        // Table
        out.println(".data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}");
        out.println(".data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow);}");
        out.println(".data-table thead th.right{text-align:right;}");
        out.println(".data-table thead th.center{text-align:center;}");
        out.println(".data-table td{padding:9px 14px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease;}");
        out.println(".data-table tbody tr{position:relative;transition:transform .15s ease,box-shadow .15s ease;}");
        out.println(".data-table tbody tr:hover{transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow);z-index:2;}");
        out.println(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
        out.println(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
        out.println(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:600;}");
        out.println(".data-table .center{text-align:center;}");
        out.println(".libelle-cell{max-width:300px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;color:var(--muted);}");

        out.println(".code-cell{font-family:'Courier New',monospace;font-size:11.5px;background:var(--bg-alt);padding:2px 8px;border-radius:6px;color:var(--text);border:1px solid var(--border);font-weight:700;box-shadow:0 1px 0 var(--border);}");
        out.println(".badge{padding:3px 10px;border-radius:20px;font-size:11px;font-weight:700;white-space:nowrap;box-shadow:0 1px 0 var(--shadow);}");
        out.println(".badge-alinea{background:var(--info-subtle);color:var(--info-active);}");

        out.println(".icon-btn{display:inline-flex;align-items:center;justify-content:center;width:28px;height:28px;border-radius:8px;background:var(--bg);border:1px solid var(--border);cursor:pointer;margin:0 2px;font-size:12.5px;text-decoration:none;transition:all .15s ease;color:var(--info);box-shadow:0 2px 0 var(--border);}");
        out.println(".icon-btn:hover{background:var(--info-subtle);border-color:var(--info);transform:translateY(-1px);box-shadow:0 3px 0 var(--info);}");

        // Footer du tableau (totaux)
        out.println(".tableau-footer{flex-shrink:0;padding:10px 16px 12px;border-top:1px solid var(--border);background:var(--bg-alt);display:flex;flex-direction:column;gap:10px;}");
        out.println(".regles-info{display:flex;flex-wrap:wrap;gap:8px 12px;align-items:center;font-size:11.5px;color:var(--muted);}");
        out.println(".regles-info strong{color:var(--primaire);}");
        out.println(".regle-pill{background:var(--card);border:1px solid var(--border);padding:3px 10px;border-radius:50px;font-weight:600;color:var(--text);font-size:11px;box-shadow:0 1px 0 var(--border);}");

        out.println(".totaux-grid{display:grid;grid-template-columns:repeat(1,1fr);gap:10px;}");
        out.println(".total-card{background:var(--card);border:1px solid var(--border);border-radius:10px;padding:8px 14px;display:flex;flex-direction:column;gap:2px;box-shadow:0 2px 0 var(--border);}");
        out.println(".total-card span{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".total-card b{font-variant-numeric:tabular-nums;color:var(--primaire);font-size:14px;font-weight:800;}");

        // Empty state
        out.println(".empty-state{text-align:center;padding:50px 20px;color:var(--muted);}");
        out.println(".empty-icon{font-size:48px;margin-bottom:16px;color:var(--primaire);opacity:0.6;}");
        out.println(".empty-state h2{font-size:18px;color:var(--text);margin-bottom:8px;}");
        out.println(".empty-state p{font-size:14px;max-width:520px;margin:0 auto;line-height:1.5;}");
        out.println(".empty-state code{background:var(--primaire-leger);color:var(--primaire);padding:2px 6px;border-radius:5px;font-family:'Courier New',monospace;font-weight:700;font-size:12px;}");

        // Footer page
        out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".page-footer strong{color:var(--text);}");

        // Responsive
        out.println("@media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}");
        out.println("@media(max-width:900px){");
        out.println("  .app-container{height:auto;min-height:100vh;padding:10px;}");
        out.println("  .section{min-height:300px;}");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 45%;}");
        out.println("  .filter-buttons{flex:1 1 100%;justify-content:flex-end;}");
        out.println("  .data-table{font-size:11px;}");
        out.println("  .data-table td,.data-table thead th{padding:8px 10px;}");
        out.println("}");
        out.println("@media(max-width:600px){");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 100%;}");
        out.println("  .filter-buttons{flex-direction:column;}");
        out.println("  .btn-filter{width:100%;}");
        out.println("  .header-actions .btn{flex:1;justify-content:center;}");
        out.println("}");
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
        sb.append("  --secondaire-fonce:").append(dark
                ? ThemeConfig.eclaircir(accent, 0.25)
                : ThemeConfig.assombrir(accent, 0.25)).append(";\n");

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

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible pour user=" + user.getEmail()
                    + " → thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");

        out.println("document.addEventListener('DOMContentLoaded', function(){");
        // Auto-soumission des filtres en cascade
        out.println("  var filtersForm = document.getElementById('filtresForm');");
        out.println("  var filtersSection = document.querySelector('.filters-section');");
        out.println("  document.querySelectorAll('.auto-filter').forEach(function(sel){");
        out.println("    sel.addEventListener('change', function(){");
        out.println("      var level = parseInt(sel.getAttribute('data-level') || '0', 10);");
        out.println("      var all = filtersForm.querySelectorAll('select[data-level]');");
        out.println("      for(var i=0; i<all.length; i++){");
        out.println("        var other = all[i];");
        out.println("        var lv = parseInt(other.getAttribute('data-level'), 10);");
        out.println("        if(lv > level){ other.value = ''; }");
        out.println("      }");
        out.println("      if(filtersSection) filtersSection.classList.add('loading');");
        out.println("      if(filtersForm) filtersForm.submit();");
        out.println("    });");
        out.println("  });");

        // Masquage automatique des alertes flash
        out.println("  document.querySelectorAll('[data-auto-hide]').forEach(function(el){");
        out.println("    var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("    setTimeout(function(){");
        out.println("      el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';");
        out.println("      el.style.opacity = '0';");
        out.println("      el.style.transform = 'translateY(-8px)';");
        out.println("      setTimeout(function(){ el.style.display = 'none'; }, 500);");
        out.println("    }, delay);");
        out.println("  });");
        out.println("});");

        out.println("})();");
        out.println("</script>");
    }

    private <T> List<T> safeList(List<T> l) {
        return l != null ? l : new ArrayList<T>();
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
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("Referrer-Policy", "no-referrer");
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

    private String decodeMessage(String s) {
        if (s == null) return null;
        try {
            String decoded = URLDecoder.decode(s, StandardCharsets.UTF_8);
            if (decoded.length() > MAX_LEN_MESSAGE) decoded = decoded.substring(0, MAX_LEN_MESSAGE) + "…";
            return decoded;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}