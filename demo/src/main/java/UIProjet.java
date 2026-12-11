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

@WebServlet("/ui-projet")
public class UIProjet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIProjet.class.getName());

    private static final String MODULE     = "projets";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";
    private static final int MAX_MSG_LEN   = 300;

    private static final SecureRandom RNG = new SecureRandom();

    private final ProjetManager projetManager = new ProjetManager();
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

        LOGGER.info("UIProjet.doGet() START");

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

            boolean canModify = currentAcces.hasModify(MODULE);

            String success = decodeMessage(request.getParameter("success"));
            String error   = decodeMessage(request.getParameter("error"));

            final String exercice = trimOrNull(request.getParameter("exercice"));
            final String entite   = trimOrNull(request.getParameter("entite"));
            final String bailleur = trimOrNull(request.getParameter("bailleur"));
            final String projetId = trimOrNull(request.getParameter("projetId"));

            final boolean filtrePret = (exercice != null);

            List<String> exercices = investissementData.findDistinctExercices();
            if (exercices == null) exercices = new ArrayList<>();

            final List<String> entites;
            if (exercice != null) {
                List<String> e = investissementData.findDistinctEntites(exercice);
                entites = (e != null) ? e : new ArrayList<>();
            } else {
                entites = new ArrayList<>();
            }

            List<String> bailleurs = (exercice != null)
                    ? projetManager.listerBailleurs(exercice, entite) : new ArrayList<>();
            if (bailleurs == null) bailleurs = new ArrayList<>();

            final List<Projet> projetsDisponibles;
            if (filtrePret) {
                projetsDisponibles = projetManager.listerProjets(exercice, entite, bailleur);
            } else {
                projetsDisponibles = new ArrayList<>();
            }

            final Projet projetSelectionne;
            if (filtrePret && projetId != null) {
                projetSelectionne = projetManager.chargerProjet(projetId, exercice);
                if (projetSelectionne != null) {
                    LOGGER.info("UIProjet — projet chargé : " + projetId
                            + " | lignes=" + (projetSelectionne.getLignes() != null
                                    ? projetSelectionne.getLignes().size() : 0));
                } else {
                    LOGGER.warning("UIProjet — projet introuvable : " + projetId);
                }
            } else {
                projetSelectionne = null;
            }

            final String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = resolveTheme(currentUser);

            response.setContentType("text/html;charset=UTF-8");
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
            response.setHeader("Pragma", "no-cache");
            response.setDateHeader("Expires", 0);

            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, canModify, csrf,
                        exercice, entite, bailleur, projetId, filtrePret,
                        exercices, entites, bailleurs, projetsDisponibles, projetSelectionne,
                        success, error,
                        theme);
            }

            LOGGER.info("UIProjet.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UIProjet.doGet() ERREUR", t);
            afficherErreurHtml(request, response, t);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser, boolean canModify, String csrf,
                           String exercice, String entite, String bailleur, String projetId,
                           boolean filtrePret,
                           List<String> exercices, List<String> entites, List<String> bailleurs,
                           List<Projet> projetsDisponibles,
                           Projet projetSelectionne,
                           String success, String error,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        int nbLignes = (projetSelectionne != null && projetSelectionne.getLignes() != null)
                ? projetSelectionne.getLignes().size() : 0;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Gestion des Projets</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\" role=\"status\">"
                    + "<span>✅</span><span>" + esc(success) + "</span></div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"7000\" role=\"alert\">"
                    + "<span>❌</span><span>" + esc(error) + "</span></div>");
        }

        printSectionFiltres(out, ctx, exercice, entite, bailleur, projetId,
                exercices, entites, bailleurs, projetsDisponibles);

        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<div class=\"section-title-group\">");
        out.println("<h2>📁 Projet — Saisie des montants par alinéa</h2>");
        if (projetSelectionne != null) {
            out.println("<span class=\"projet-pill\">"
                    + esc(projetSelectionne.getProjetId()) + " — "
                    + esc(safe(projetSelectionne.getLibelleProjet(), "—")) + "</span>");
        }
        out.println("</div>");
        out.println("<span class=\"results-count\">" + nbLignes + " alinéa(s)</span>");
        out.println("</div>");

        if (!filtrePret) {
            out.println("<div class=\"section-body\">");
            out.println("<div class=\"empty-state\">");
            out.println("<div class=\"empty-icon\">🔍</div>");
            out.println("<h2>Sélectionnez un exercice fiscal</h2>");
            out.println("<p>Choisissez un exercice fiscal dans la barre supérieure pour charger les entités et projets.</p>");
            out.println("</div>");
            out.println("</div>");
        } else if (projetId == null) {
            out.println("<div class=\"section-body\">");
            out.println("<div class=\"empty-state\">");
            out.println("<div class=\"empty-icon\">👆</div>");
            out.println("<h2>Sélectionnez un projet</h2>");
            out.println("<p>Choisissez un projet dans la liste déroulante pour afficher et saisir ses alinéas.</p>");
            out.println("</div>");
            out.println("</div>");
        } else if (projetSelectionne == null
                || projetSelectionne.getLignes() == null
                || projetSelectionne.getLignes().isEmpty()) {
            out.println("<div class=\"section-body\">");
            out.println("<div class=\"empty-state\">");
            out.println("<div class=\"empty-icon\">📭</div>");
            out.println("<h2>Aucun alinéa disponible</h2>");
            out.println("<p>Aucune ligne trouvée dans la table <code>projets</code> pour le projet <strong>"
                    + esc(projetId) + "</strong> et l'exercice <strong>"
                    + esc(exercice != null ? exercice : "—") + "</strong>.</p>");
            out.println("<p>Vérifiez que le projet a bien été réaménagé pour cet exercice, "
                    + "ou rechargez la page pour actualiser.</p>");
            out.println("<p style=\"margin-top:14px;\">");
            out.println("<a class=\"btn btn-ghost\" href=\"" + esc(ctx) + "/ui-projet?exercice="
                    + encode(exercice != null ? exercice : "")
                    + "&projetId=" + encode(projetId) + "\">🔄 Recharger</a>");
            out.println("</p>");
            out.println("</div>");
            out.println("</div>");
        } else {
            printSectionTableau(out, ctx, canModify, csrf, projetSelectionne, entite, bailleur);
        }

        out.println("</div>"); // .section

        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("<span>Total alinéas affichés : <strong>" + nbLignes + "</strong></span>");
        out.println("</div>");

        out.println("</div>"); // .app-container

        printScript(out, success, error);
        out.println("</body>");
        out.println("</html>");
    }

    private void printSectionFiltres(PrintWriter out, String ctx,
                                     String exercice, String entite, String bailleur, String projetId,
                                     List<String> exercices, List<String> entites,
                                     List<String> bailleurs,
                                     List<Projet> projetsDisponibles) {

        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"filtersForm\" action=\"" + esc(ctx) + "/ui-projet\" class=\"filters-row\">");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"exercice\">Exercice Fiscal *</label>");
        out.println("<select id=\"exercice\" name=\"exercice\" class=\"auto-filter\" data-reset-sub=\"true\" required>");
        out.println("<option value=\"\">-- Sélectionner --</option>");
        for (String ex : exercices) {
            if (ex == null) continue;
            out.println("<option value=\"" + esc(ex) + "\" "
                    + (ex.equals(exercice) ? "selected" : "") + ">"
                    + esc(ex) + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"entite\">Entité / Ministère</label>");
        out.println("<select id=\"entite\" name=\"entite\" class=\"auto-filter\" data-reset-projet=\"true\" "
                + (exercice == null ? "disabled" : "") + ">");
        out.println("<option value=\"\">Toutes</option>");
        for (String code : entites) {
            if (code == null) continue;
            String sigle = Constantes.getSigleFromCode(code);
            String label = (sigle != null) ? (sigle + " (" + code + ")") : code;
            out.println("<option value=\"" + esc(code) + "\" "
                    + (code.equals(entite) ? "selected" : "") + ">"
                    + esc(label) + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"bailleur\">Bailleur</label>");
        out.println("<select id=\"bailleur\" name=\"bailleur\" class=\"auto-filter\" data-reset-projet=\"true\" "
                + (exercice == null ? "disabled" : "") + ">");
        out.println("<option value=\"\">Tous</option>");
        for (String code : bailleurs) {
            if (code == null) continue;
            out.println("<option value=\"" + esc(code) + "\" "
                    + (code.equals(bailleur) ? "selected" : "") + ">"
                    + esc(code) + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"filter-field filter-field-wide\">");
        out.println("<label for=\"projetId\">Projet *</label>");
        out.println("<select id=\"projetId\" name=\"projetId\" class=\"auto-filter\" "
                + (exercice == null ? "disabled" : "") + ">");
        if (exercice == null) {
            out.println("<option value=\"\">-- Sélectionnez un exercice --</option>");
        } else if (projetsDisponibles == null || projetsDisponibles.isEmpty()) {
            out.println("<option value=\"\">-- Aucun projet --</option>");
        } else {
            out.println("<option value=\"\">-- Sélectionner un projet --</option>");
            for (Projet p : projetsDisponibles) {
                if (p == null) continue;
                String pid = p.getProjetId();
                boolean sel = pid != null && pid.equals(projetId);
                out.println("<option value=\"" + esc(pid) + "\"" + (sel ? " selected" : "") + ">"
                        + esc(pid) + " — " + esc(safe(p.getLibelleProjet(), "—")) + "</option>");
            }
        }
        out.println("</select></div>");

        out.println("<div class=\"filter-buttons\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-projet\" class=\"btn-filter btn-filter-secondary\">Réinitialiser</a>");
        out.println("</div>");

        out.println("<div class=\"header-actions\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-investissements\" class=\"btn btn-ghost\">📊 Investissements</a>");
        out.println("<a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        out.println("</div>");

        out.println("</form>");
        out.println("</section>");
    }

    private void printSectionTableau(PrintWriter out, String ctx, boolean canModify,
                                     String csrf, Projet projet, String entite, String bailleur) {

        out.println("<form method=\"post\" action=\"" + esc(ctx) + "/handler-projet\" "
                + "id=\"projetForm\" class=\"tableau-form\">");
        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + esc(csrf) + "\">");
        out.println("<input type=\"hidden\" name=\"projetId\" value=\"" + esc(projet.getProjetId()) + "\">");
        out.println("<input type=\"hidden\" name=\"exerciceFiscal\" value=\"" + esc(projet.getExerciceFiscal()) + "\">");
        out.println("<input type=\"hidden\" name=\"entite\" value=\"" + esc(safe(entite, "")) + "\">");
        out.println("<input type=\"hidden\" name=\"bailleur\" value=\"" + esc(safe(bailleur, "")) + "\">");

        out.println("<div class=\"section-body\">");
        out.println("<table class=\"data-table\">");
        out.println("<thead><tr>");
        out.println("<th class=\"center\">Alinéa</th>");
        out.println("<th>Activité</th>");
        out.println("<th>Raison du projet</th>");
        out.println("<th class=\"right\">Alloué (Gdes)</th>");
        out.println("<th class=\"right\">Engagé (Gdes)</th>");
        out.println("<th class=\"right\">Autorisé (Gdes)</th>");
        out.println("<th class=\"right\">Décaissé (Gdes)</th>");
        out.println("<th>Bailleur</th>");
        out.println("</tr></thead>");
        out.println("<tbody>");

        for (ProjetAlinea l : projet.getLignes()) {
            if (l == null) continue;

            out.println("<tr>");
            out.println("<td class=\"center\">"
                    + "<input type=\"hidden\" name=\"alinea[]\" value=\"" + esc(l.getAlinea()) + "\">"
                    + "<input type=\"hidden\" name=\"activite[]\" value=\"" + esc(safe(l.getActivite(), "")) + "\">"
                    + "<input type=\"hidden\" name=\"bailleurId[]\" value=\"" + esc(safe(l.getBailleurId(), "")) + "\">"
                    + "<input type=\"hidden\" name=\"montantAlloue[]\" value=\"" + l.getMontantAlloue() + "\">"
                    + "<span class=\"code-cell\">" + esc(l.getAlinea()) + "</span>"
                    + "</td>");

            out.println("<td class=\"libelle-cell\" title=\"" + esc(safe(l.getActivite(), "")) + "\">"
                    + esc(safe(l.getActivite(), "—")) + "</td>");

            out.println("<td class=\"raison-cell\">");
            out.println("<input type=\"text\" class=\"input-raison\" "
                    + "name=\"raisonProjet[]\" "
                    + "value=\"" + esc(safe(l.getRaisonProjet(), "")) + "\" "
                    + "maxlength=\"500\" "
                    + (!canModify ? "readonly " : "")
                    + "placeholder=\"Saisir une raison...\">");
            out.println("</td>");

            out.println("<td class=\"right\">"
                    + FORMAT_MONTANT.format(l.getMontantAlloue()) + "</td>");

            out.println("<td class=\"right input-cell\">");
            out.println("<input type=\"text\" class=\"input-montant\" "
                    + "name=\"montantEngage[]\" "
                    + "value=\"" + FORMAT_MONTANT.format(l.getMontantEngage()) + "\" "
                    + "data-alloue=\"" + l.getMontantAlloue() + "\" "
                    + (!canModify ? "readonly " : "")
                    + "onblur=\"formaterEtValider(this);\">");
            out.println("</td>");

            out.println("<td class=\"right input-cell\">");
            out.println("<input type=\"text\" class=\"input-montant\" "
                    + "name=\"montantAutorise[]\" "
                    + "value=\"" + FORMAT_MONTANT.format(l.getMontantAutorise()) + "\" "
                    + "data-alloue=\"" + l.getMontantAlloue() + "\" "
                    + (!canModify ? "readonly " : "")
                    + "onblur=\"formaterEtValider(this);\">");
            out.println("</td>");

            out.println("<td class=\"right input-cell\">");
            out.println("<input type=\"text\" class=\"input-montant\" "
                    + "name=\"montantDecaisse[]\" "
                    + "value=\"" + FORMAT_MONTANT.format(l.getMontantDecaisse()) + "\" "
                    + "data-alloue=\"" + l.getMontantAlloue() + "\" "
                    + (!canModify ? "readonly " : "")
                    + "onblur=\"formaterEtValider(this);\">");
            out.println("</td>");

            out.println("<td><span class=\"badge badge-bailleur\">"
                    + esc(safe(l.getBailleurId(), "—")) + "</span></td>");
            out.println("</tr>");
        }

        out.println("</tbody></table>");
        out.println("</div>");

        out.println("<div class=\"tableau-footer\">");
        out.println("<div class=\"form-actions\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-projet\" class=\"btn btn-ghost\">Annuler</a>");
        if (canModify) {
            out.println("<button type=\"submit\" class=\"btn btn-primary\" id=\"submitBtn\">"
                    + "<span class=\"btn-content\">"
                    + "<span class=\"btn-icon\" id=\"submitIcon\">💾</span>"
                    + "<span class=\"btn-label\" id=\"submitLabel\">Enregistrer</span>"
                    + "</span>"
                    + "</button>");
        }
        out.println("</div>");

        out.println("</div>");
        out.println("</form>");
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");

        out.println(".app-container{display:flex;flex-direction:column;height:100vh;width:100%;padding:10px 16px 8px;gap:8px;}");
        out.println(".header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto;}");
        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}");
        out.println(".btn-primary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre),0 1px 3px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:disabled{opacity:0.75;cursor:not-allowed;}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        out.println(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}");
        out.println(".btn-ghost:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}");

        out.println(".btn-content{display:inline-flex;align-items:center;gap:7px;}");
        out.println(".spinner{display:inline-block;width:14px;height:14px;border:2px solid currentColor;border-right-color:transparent;border-radius:50%;animation:spin .7s linear infinite;flex-shrink:0;}");
        out.println("@keyframes spin{to{transform:rotate(360deg);}}");

        out.println(".alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;display:flex;align-items:center;gap:10px;flex-shrink:0;}");
        out.println(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");

        out.println(".filters-section{flex-shrink:0;}");
        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 180px;min-width:130px;}");
        out.println(".filter-field-wide{flex:1 1 280px;min-width:200px;}");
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

        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
        out.println(".section-header h2{font-size:13.5px;font-weight:700;display:flex;align-items:center;gap:8px;}");
        out.println(".projet-pill{background:color-mix(in srgb, var(--text-on-primary) 16%, transparent);border:1px solid color-mix(in srgb, var(--text-on-primary) 30%, transparent);padding:2px 10px;border-radius:50px;font-size:11.5px;font-weight:600;}");
        out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");

        out.println(".tableau-form{flex:1 1 auto;display:flex;flex-direction:column;min-height:0;}");
        out.println(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");

        out.println(".data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}");
        out.println(".data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow);}");
        out.println(".data-table thead th.right{text-align:right;}");
        out.println(".data-table thead th.center{text-align:center;}");
        out.println(".data-table td{padding:8px 14px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease;}");
        out.println(".data-table tbody tr{position:relative;transition:transform .15s ease,box-shadow .15s ease;}");
        out.println(".data-table tbody tr:hover{transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow);z-index:2;}");
        out.println(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
        out.println(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
        out.println(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:600;}");
        out.println(".data-table .center{text-align:center;}");
        out.println(".libelle-cell{max-width:300px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}");

        out.println(".code-cell{font-family:'Courier New',monospace;font-size:11.5px;background:var(--bg-alt);padding:2px 8px;border-radius:6px;color:var(--text);border:1px solid var(--border);font-weight:700;box-shadow:0 1px 0 var(--border);}");
        out.println(".badge{padding:3px 10px;border-radius:20px;font-size:11px;font-weight:700;white-space:nowrap;box-shadow:0 1px 0 var(--shadow);}");
        out.println(".badge-bailleur{background:var(--info-subtle);color:var(--info-active);}");

        out.println(".input-cell{width:165px;}");
        out.println(".raison-cell{min-width:220px;}");
        out.println(".input-raison{width:100%;padding:6px 10px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:'Inter','Segoe UI',sans-serif;background:var(--bg);color:var(--text);transition:all .15s ease;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".input-raison:hover:not(:read-only){border-color:var(--primaire);background:var(--card);}");
        out.println(".input-raison:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 16%, transparent);}");
        out.println(".input-raison:read-only{opacity:0.75;cursor:not-allowed;}");
        out.println(".input-montant{width:100%;padding:6px 10px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;text-align:right;font-variant-numeric:tabular-nums;font-family:'Inter','Segoe UI',sans-serif;background:var(--bg);color:var(--text);font-weight:700;transition:all .15s ease;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".input-montant:hover:not(:read-only){border-color:var(--primaire);background:var(--card);}");
        out.println(".input-montant:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 16%, transparent);}");
        out.println(".input-montant:read-only{opacity:0.75;cursor:not-allowed;}");
        out.println(".input-montant.erreur{background:var(--error-subtle);border-color:var(--error);color:var(--error-active);}");

        out.println(".tableau-footer{flex-shrink:0;padding:10px 16px 12px;border-top:1px solid var(--border);background:var(--bg-alt);display:flex;flex-direction:column;gap:10px;}");
        out.println(".regles-info{display:flex;flex-wrap:wrap;gap:8px 12px;align-items:center;font-size:11.5px;color:var(--muted);}");
        out.println(".regles-info strong{color:var(--primaire);}");
        out.println(".regle-pill{background:var(--card);border:1px solid var(--border);padding:3px 10px;border-radius:50px;font-weight:600;color:var(--text);font-size:11px;box-shadow:0 1px 0 var(--border);}");

        out.println(".totaux-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;}");
        out.println(".total-card{background:var(--card);border:1px solid var(--border);border-radius:10px;padding:8px 14px;display:flex;flex-direction:column;gap:2px;box-shadow:0 2px 0 var(--border);}");
        out.println(".total-card span{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".total-card b{font-variant-numeric:tabular-nums;color:var(--primaire);font-size:14px;font-weight:800;}");

        out.println(".form-actions{display:flex;justify-content:center;gap:10px;flex-wrap:wrap;}");

        out.println(".empty-state{text-align:center;padding:50px 20px;color:var(--muted);}");
        out.println(".empty-icon{font-size:48px;margin-bottom:16px;}");
        out.println(".empty-state h2{font-size:18px;color:var(--text);margin-bottom:8px;}");
        out.println(".empty-state p{font-size:14px;max-width:520px;margin:0 auto;line-height:1.5;}");
        out.println(".empty-state code{background:var(--primaire-leger);color:var(--primaire);padding:2px 6px;border-radius:5px;font-family:'Courier New',monospace;font-weight:700;font-size:12px;}");

        out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".page-footer strong{color:var(--text);}");

        out.println("@media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}");
        out.println("@media(max-width:900px){");
        out.println("  .app-container{height:auto;min-height:100vh;padding:10px;}");
        out.println("  .section{min-height:300px;}");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 45%;}");
        out.println("  .filter-buttons{flex:1 1 100%;justify-content:flex-end;}");
        out.println("  .totaux-grid{grid-template-columns:repeat(2,1fr);}");
        out.println("  .data-table{font-size:11px;}");
        out.println("  .data-table td,.data-table thead th{padding:8px 10px;}");
        out.println("}");
        out.println("@media(max-width:600px){");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 100%;}");
        out.println("  .totaux-grid{grid-template-columns:1fr;}");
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

    private void printScript(PrintWriter out, String success, String error) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");
        out.println("var EPSILON = 0.005;");

        out.println("function escapeHtml(s){");
        out.println("  return String(s || '')");
        out.println("    .replace(/&/g, '&amp;')");
        out.println("    .replace(/</g, '&lt;')");
        out.println("    .replace(/>/g, '&gt;')");
        out.println("    .replace(/\"/g, '&quot;')");
        out.println("    .replace(/'/g, '&#39;');");
        out.println("}");

        out.println("function afficherMessageErreurForm(msg){");
        out.println("  var container = document.querySelector('.app-container');");
        out.println("  if(!container){ alert(msg); return; }");
        out.println("  var box = document.getElementById('formValidationAlert');");
        out.println("  if(!box){");
        out.println("    box = document.createElement('div');");
        out.println("    box.id = 'formValidationAlert';");
        out.println("    box.className = 'alert alert-error';");
        out.println("    box.setAttribute('role', 'alert');");
        out.println("    var filtres = document.querySelector('.filters-section');");
        out.println("    if(filtres){ container.insertBefore(box, filtres); }");
        out.println("    else { container.prepend(box); }");
        out.println("  }");
        out.println("  box.innerHTML = '<span>❌</span><span>' + escapeHtml(msg) + '</span>';");
        out.println("  box.style.display = 'flex';");
        out.println("  box.style.opacity = '1';");
        out.println("  box.style.transform = 'translateY(0)';");
        out.println("  box.scrollIntoView({ behavior: 'smooth', block: 'nearest' });");
        out.println("}");

        out.println("function masquerMessageErreurForm(){");
        out.println("  var box = document.getElementById('formValidationAlert');");
        out.println("  if(box){ box.style.display = 'none'; }");
        out.println("}");

        out.println("function setBoutonChargement(actif, texte){");
        out.println("  var btn = document.getElementById('submitBtn');");
        out.println("  var icon = document.getElementById('submitIcon');");
        out.println("  var label = document.getElementById('submitLabel');");
        out.println("  if(!btn) return;");
        out.println("  btn.disabled = !!actif;");
        out.println("  if(icon){");
        out.println("    icon.className = actif ? 'btn-icon spinner' : 'btn-icon';");
        out.println("    icon.textContent = actif ? '' : '💾';");
        out.println("  }");
        out.println("  if(label){");
        out.println("    label.textContent = texte || (actif ? 'Enregistrement en cours...' : 'Enregistrer');");
        out.println("  }");
        out.println("}");

        out.println("function setBoutonResultat(reussite){");
        out.println("  var btn = document.getElementById('submitBtn');");
        out.println("  var icon = document.getElementById('submitIcon');");
        out.println("  var label = document.getElementById('submitLabel');");
        out.println("  if(!btn) return;");
        out.println("  btn.disabled = false;");
        out.println("  if(icon){ icon.className = 'btn-icon'; icon.textContent = reussite ? '✅' : '❌'; }");
        out.println("  if(label){ label.textContent = reussite ? 'Enregistrement réussi' : 'Échec de l\\'enregistrement'; }");
        out.println("  setTimeout(function(){ setBoutonChargement(false, 'Enregistrer'); }, 3500);");
        out.println("}");

        out.println("window.parseNumber = function(s){");
        out.println("  if(s === null || s === undefined) return 0;");
        out.println("  var str = String(s).trim();");
        out.println("  if(str === '') return 0;");
        out.println("  str = str.replace(/[\\s\\u00A0\\u202F]/g, '');");
        out.println("  if(str.indexOf(',') > -1 && str.indexOf('.') > -1){");
        out.println("    var lc = str.lastIndexOf(',');");
        out.println("    var ld = str.lastIndexOf('.');");
        out.println("    if(lc > ld){ str = str.replace(/\\./g,'').replace(',','.'); }");
        out.println("    else { str = str.replace(/,/g,''); }");
        out.println("  } else if(str.indexOf(',') > -1){");
        out.println("    var parts = str.split(',');");
        out.println("    if(parts.length === 2 && parts[1].length <= 2){ str = parts[0] + '.' + parts[1]; }");
        out.println("    else { str = str.replace(/,/g,''); }");
        out.println("  }");
        out.println("  var n = parseFloat(str);");
        out.println("  return isNaN(n) ? 0 : n;");
        out.println("};");

        out.println("window.formaterEtValider = function(el){");
        out.println("  if(!el) return;");
        out.println("  var v = window.parseNumber(el.value);");
        out.println("  if(v < 0) v = 0;");
        out.println("  var alloue = parseFloat(el.getAttribute('data-alloue') || '0');");
        out.println("  if(v - alloue > EPSILON){");
        out.println("    el.classList.add('erreur');");
        out.println("    afficherMessageErreurForm('Le montant saisi (' + v + ') ne peut pas dépasser le montant alloué (' + alloue + ').');");
        out.println("    v = alloue;");
        out.println("  } else {");
        out.println("    el.classList.remove('erreur');");
        out.println("  }");
        out.println("  el.value = v.toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2});");
        out.println("};");

        out.println("window.addEventListener('pageshow', function(){");
        out.println("  setBoutonChargement(false, 'Enregistrer');");
        out.println("});");

        out.println("document.addEventListener('DOMContentLoaded', function(){");
        out.println("  setBoutonChargement(false, 'Enregistrer');");

        out.println("  var filtersForm = document.getElementById('filtersForm');");
        out.println("  document.querySelectorAll('.auto-filter').forEach(function(sel){");
        out.println("    sel.addEventListener('change', function(){");
        out.println("      if(sel.getAttribute('data-reset-sub') === 'true'){");
        out.println("        var e = document.getElementById('entite'); if(e) e.value = '';");
        out.println("        var b = document.getElementById('bailleur'); if(b) b.value = '';");
        out.println("        var p = document.getElementById('projetId'); if(p) p.value = '';");
        out.println("      } else if(sel.getAttribute('data-reset-projet') === 'true'){");
        out.println("        if(sel.id === 'entite'){ var b = document.getElementById('bailleur'); if(b) b.value = ''; }");
        out.println("        var p = document.getElementById('projetId'); if(p) p.value = '';");
        out.println("      }");
        out.println("      if(filtersForm) filtersForm.submit();");
        out.println("    });");
        out.println("  });");

        out.println("  document.querySelectorAll('[data-auto-hide]').forEach(function(el){");
        out.println("    var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("    setTimeout(function(){");
        out.println("      el.style.transition = 'opacity 0.5s ease, transform 0.5s ease';");
        out.println("      el.style.opacity = '0';");
        out.println("      el.style.transform = 'translateY(-8px)';");
        out.println("      setTimeout(function(){ el.style.display = 'none'; }, 500);");
        out.println("    }, delay);");
        out.println("  });");

        out.println("  var form = document.getElementById('projetForm');");
        out.println("  if(!form) return;");
        out.println("  form.addEventListener('submit', function(e){");
        out.println("    var btn = document.getElementById('submitBtn');");
        out.println("    if(btn && btn.disabled){ e.preventDefault(); return false; }");
        out.println("    masquerMessageErreurForm();");
        out.println("    setBoutonChargement(true, 'Enregistrement en cours...');");

        out.println("    var engages = document.querySelectorAll('input[name=\"montantEngage[]\"]');");
        out.println("    var autos = document.querySelectorAll('input[name=\"montantAutorise[]\"]');");
        out.println("    var decs = document.querySelectorAll('input[name=\"montantDecaisse[]\"]');");
        out.println("    for(var i = 0; i < engages.length; i++){");
        out.println("      var alloue = parseFloat(engages[i].getAttribute('data-alloue') || '0');");
        out.println("      var eng = window.parseNumber(engages[i].value);");
        out.println("      var aut = window.parseNumber(autos[i].value);");
        out.println("      var dec = window.parseNumber(decs[i].value);");
        out.println("      if(eng - alloue > EPSILON){ e.preventDefault(); setBoutonResultat(false); afficherMessageErreurForm('Ligne ' + (i+1) + ' : le montant engagé dépasse le montant alloué.'); return false; }");
        out.println("      if(aut - alloue > EPSILON){ e.preventDefault(); setBoutonResultat(false); afficherMessageErreurForm('Ligne ' + (i+1) + ' : le montant autorisé dépasse le montant alloué.'); return false; }");
        out.println("      if(dec - alloue > EPSILON){ e.preventDefault(); setBoutonResultat(false); afficherMessageErreurForm('Ligne ' + (i+1) + ' : le montant décaissé dépasse le montant alloué.'); return false; }");
        out.println("      if(aut - eng > EPSILON){ e.preventDefault(); setBoutonResultat(false); afficherMessageErreurForm('Ligne ' + (i+1) + ' : le montant autorisé dépasse le montant engagé.'); return false; }");
        out.println("      if(dec - aut > EPSILON){ e.preventDefault(); setBoutonResultat(false); afficherMessageErreurForm('Ligne ' + (i+1) + ' : le montant décaissé dépasse le montant autorisé.'); return false; }");
        out.println("    }");
        out.println("  });");
        if (success != null && !success.isBlank()) {
            out.println("  setBoutonResultat(true);");
        } else if (error != null && !error.isBlank()) {
            out.println("  setBoutonResultat(false);");
        }
        out.println("});");

        out.println("})();");
        out.println("</script>");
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

    private void afficherErreurHtml(HttpServletRequest request,
                                    HttpServletResponse response,
                                    Throwable t) {
        try {
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");
                try (PrintWriter out = response.getWriter()) {
                    out.println("<h1>Erreur</h1>");
                    out.println("<pre>" + esc(t.getMessage()) + "</pre>");
                }
            }
        } catch (Exception ignored) { }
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
            return decoded.length() > MAX_MSG_LEN
                    ? decoded.substring(0, MAX_MSG_LEN) + "..."
                    : decoded;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}