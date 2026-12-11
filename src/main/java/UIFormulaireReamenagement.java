import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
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
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class UIFormulaireReamenagement extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIFormulaireReamenagement.class.getName());

    private static final String MODULE     = "investissements";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_LEN_MESSAGE = 500;
    private static final int MOTIF_MIN_LEN = 5;
    private static final int MOTIF_MAX_LEN = 500;
    private static final double EPSILON_MONTANT = 0.005;

    private final ProjetData projetData = new ProjetData();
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
        if (!currentAcces.hasModify(MODULE)) {
            redirectTo(request, response,
                    "/ui-reamenagements?error=" + encode("Droit de modification requis"));
            return;
        }

        String success = Flash.consumeSuccess(session);
        String error   = Flash.consumeError(session);
        if (success == null) success = decodeMessage(request.getParameter("success"));
        if (error == null)   error   = decodeMessage(request.getParameter("error"));
        String exercice       = trimOrNull(request.getParameter("exercice"));
        String projetIdSource = trimOrNull(request.getParameter("projetIdSource"));
        String projetIdDest   = trimOrNull(request.getParameter("projetIdDestination"));
        String typeReam       = trimOrNull(request.getParameter("typeReamenagement"));
        String motifParam     = trimOrNull(request.getParameter("motif"));

        if (exercice == null || projetIdSource == null) {
            redirectTo(request, response,
                    "/ui-reamenagements?error=" + encode("Sélectionnez un projet dans la liste"));
            return;
        }

        boolean isInter = "INTER".equalsIgnoreCase(typeReam)
                || (projetIdDest != null && !projetIdDest.equals(projetIdSource));

        List<ProjetAlinea> alineasSource = chargerAlineas(projetIdSource, exercice);
        String libelleProjetSource = chargerLibelleProjet(alineasSource);
        boolean sourceProjets = !alineasSource.isEmpty()
                && projetData.projetExisteDansProjets(projetIdSource, exercice);

        List<ProjetAlinea> alineasDestination = null;
        String libelleProjetDest = "";
        boolean destProjets = false;

        if (isInter && projetIdDest != null && !projetIdDest.equals(projetIdSource)) {
            alineasDestination = chargerAlineas(projetIdDest, exercice);
            libelleProjetDest = chargerLibelleProjet(alineasDestination);
            destProjets = !alineasDestination.isEmpty()
                    && projetData.projetExisteDansProjets(projetIdDest, exercice);
        }

        Map<String, String> projetsMap = construireProjetsMap(exercice);

        String csrf = getOrCreateCsrfToken(session);

        ThemeDefined theme = resolveTheme(session, currentUser, currentAcces);
        LOGGER.fine("🎨 Thème résolu — primaire=" + theme.getPrimaire()
                + " | accent=" + theme.getAccent()
                + " | danger=" + theme.getDanger()
                + " | mode=" + theme.getMode());

        appliquerHeadersSecurite(response);
        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request, currentUser, csrf,
                    exercice, projetIdSource, projetIdDest,
                    (isInter ? "INTER" : "INTRA"),
                    libelleProjetSource, libelleProjetDest,
                    sourceProjets, destProjets,
                    motifParam,
                    alineasSource,
                    (isInter ? alineasDestination : null),
                    projetsMap,
                    success, error,
                    theme);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        StringBuilder url = new StringBuilder(request.getContextPath())
                .append("/ui-form-reamenagement");
        StringBuilder query = new StringBuilder();
        appendParam(query, "exercice",             trimOrNull(request.getParameter("exerciceFiscal")));
        appendParam(query, "projetIdSource",       trimOrNull(request.getParameter("projetIdSource")));
        appendParam(query, "projetIdDestination",  trimOrNull(request.getParameter("projetIdDestination")));
        appendParam(query, "typeReamenagement",    trimOrNull(request.getParameter("typeReamenagement")));
        String qs = query.toString();
        if (qs.endsWith("&")) qs = qs.substring(0, qs.length() - 1);
        if (!qs.isEmpty()) url.append("?").append(qs);
        redirectTo(request, response, url.toString());
    }

    private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser, String csrf,
                           String exercice, String projetIdSource, String projetIdDest,
                           String typeReam,
                           String libelleProjetSource, String libelleProjetDest,
                           boolean sourceProjets, boolean destProjets,
                           String motifParam,
                           List<ProjetAlinea> alineasSource,
                           List<ProjetAlinea> alineasDestination,
                           Map<String, String> projetsMap,
                           String success, String error,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        boolean isInter = "INTER".equalsIgnoreCase(typeReam);

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - Réaménagement</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        out.println("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        out.println("<header class=\"page-header\">");
        out.println("<div class=\"header-left\">");
        out.println("<h1>Réaménagement budgétaire "
                + (isInter ? "<span class=\"tag tag-inter\">INTER</span>"
                           : "<span class=\"tag tag-intra\">INTRA</span>")
                + "</h1>");
        out.println("<p class=\"subtitle\">Transfert entre alinéas — saisie des mouvements</p>");
        out.println("</div>");
        out.println("<div class=\"header-actions\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-reamenagements\" class=\"btn-3d btn-3d-ghost\">← Retour</a>");
        out.println("</div>");
        out.println("</header>");

        if (success != null && !success.isEmpty()) {
            out.println("<div class=\"alert alert-success\">"
                    + "<span class=\"alert-icon\">✓</span>"
                    + "<span>" + esc(success) + "</span></div>");
        }
        if (error != null && !error.isEmpty()) {
            out.println("<div class=\"alert alert-error\">"
                    + "<span class=\"alert-icon\">✕</span>"
                    + "<span>" + esc(error) + "</span></div>");
        }

        out.println("<div class=\"projet-header\">");
        out.println("  <div class=\"projet-header-line\">");
        out.println("    <span class=\"lbl\">Projet source</span>");
        out.println("    <span class=\"val\">" + esc(projetIdSource)
                + " — " + esc(safe(libelleProjetSource, "—")) + "</span>");
        out.println("    <span class=\"source-badge "
                + (sourceProjets ? "source-projets" : "source-investissements")
                + "\">" + (sourceProjets ? "projets" : "investissements") + "</span>");
        out.println("  </div>");
        if (isInter && projetIdDest != null) {
            out.println("  <div class=\"projet-header-line\">");
            out.println("    <span class=\"lbl\">Projet destination</span>");
            out.println("    <span class=\"val\">" + esc(projetIdDest)
                    + " — " + esc(safe(libelleProjetDest, "—")) + "</span>");
            out.println("    <span class=\"source-badge "
                    + (destProjets ? "source-projets" : "source-investissements")
                    + "\">" + (destProjets ? "projets" : "investissements") + "</span>");
            out.println("  </div>");
        }
        out.println("  <div class=\"projet-header-line\">");
        out.println("    <span class=\"lbl\">Exercice</span>");
        out.println("    <span class=\"val\">" + esc(exercice) + "</span>");
        out.println("  </div>");
        out.println("</div>");

        out.println("<form method=\"post\" action=\"" + esc(ctx) + "/handler-reamenagement\" "
                + "id=\"reamForm\" accept-charset=\"UTF-8\" novalidate>");

        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + esc(csrf) + "\">");
        out.println("<input type=\"hidden\" name=\"projetIdSource\" value=\"" + esc(projetIdSource) + "\">");
        out.println("<input type=\"hidden\" name=\"projetIdDestination\" value=\"" + esc(projetIdDest) + "\">");
        out.println("<input type=\"hidden\" name=\"exerciceFiscal\" value=\"" + esc(exercice) + "\">");
        out.println("<input type=\"hidden\" name=\"typeReamenagement\" value=\"" + esc(typeReam) + "\">");

        out.println("<div class=\"entete\">");
        out.println("<div class=\"entete-left\">");
        out.println("  <div class=\"entete-row\">");
        out.println("    <label>Montant total</label>");
        out.println("    <input type=\"text\" id=\"montantTotal\" name=\"montantTotal\" value=\"0.00\" readonly>");
        out.println("  </div>");
        out.println("  <div class=\"entete-row entete-row-motif\">");
        out.println("    <label for=\"motif\">Justificatif <span class=\"required-star\">*</span></label>");
        out.println("    <input type=\"text\" id=\"motif\" name=\"motif\" required "
                + "minlength=\"" + MOTIF_MIN_LEN + "\" maxlength=\"" + MOTIF_MAX_LEN + "\" "
                + "value=\"" + esc(safe(motifParam, "")) + "\" "
                + "placeholder=\"Expliquez la raison du réaménagement (obligatoire)\">");
        out.println("  </div>");
        out.println("  <div class=\"entete-row entete-row-help\">");
        out.println("    <small class=\"field-help\">Obligatoire — minimum "
                + MOTIF_MIN_LEN + " caractères.</small>");
        out.println("  </div>");
        out.println("</div>");

        out.println("<div class=\"entete-right\">");
        out.println("  <div class=\"entete-row\">");
        out.println("    <label>Total désaffecté</label>");
        out.println("    <input type=\"text\" id=\"totalDesaffect\" readonly value=\"0.00\">");
        out.println("  </div>");
        out.println("  <div class=\"entete-row\">");
        out.println("    <label>Total affecté</label>");
        out.println("    <input type=\"text\" id=\"totalAffect\" readonly value=\"0.00\">");
        out.println("  </div>");
        out.println("  <div class=\"entete-row entete-row-btn\">");
        out.println("    <button type=\"submit\" id=\"submitBtn\" class=\"btn-valider-3d\">");
        out.println("      <i class=\"fas fa-check\"></i> Valider");
        out.println("    </button>");
        out.println("  </div>");
        out.println("</div>");
        out.println("</div>");

        out.println("<div class=\"toolbar\">");
        out.println("  <div class=\"toolbar-group\">");
        out.println("    <button type=\"button\" class=\"btn-3d btn-3d-warning\" onclick=\"ajouterLigne('SOURCE');\">");
        out.println("      <i class=\"fas fa-minus\"></i> Ajouter une source");
        out.println("    </button>");
        out.println("    <button type=\"button\" class=\"btn-3d btn-3d-info\" onclick=\"ajouterLigne('DEST');\">");
        out.println("      <i class=\"fas fa-plus\"></i> Ajouter une destination");
        out.println("    </button>");
        out.println("  </div>");
        out.println("  <div class=\"toolbar-group toolbar-info\">");
        out.println("    <span id=\"equilibreBadge\" class=\"badge badge-neutral\">Saisie en cours</span>");
        out.println("  </div>");
        out.println("</div>");

        out.println("<div class=\"table-wrap\">");
        out.println("<table class=\"grille\" id=\"grilleReam\">");
        out.println("<thead><tr>");
        out.println("<th class=\"c-sens\">Sens</th>");
        out.println("<th class=\"c-projet\">Projet</th>");
        out.println("<th class=\"c-libelle\">Libellé projet</th>");
        out.println("<th class=\"c-bailleur\">Bailleur</th>");
        out.println("<th class=\"c-alinea\">Alinéa</th>");
        out.println("<th class=\"c-montant\">Disponibilité</th>");
        out.println("<th class=\"c-montant\">Montant mouvement</th>");
        out.println("<th class=\"c-actions\"></th>");
        out.println("</tr></thead>");
        out.println("<tbody id=\"tbodyReam\">");

        int rowIdx = 0;
        if (alineasSource != null) {
            for (ProjetAlinea a : alineasSource) {
                if (a == null) continue;
                printLigne(out, rowIdx++, "SOURCE",
                        projetIdSource, libelleProjetSource,
                        a.getBailleurId(), a.getAlinea(), a.getMontantAlloue());
            }
        }

        if (isInter && alineasDestination != null) {
            for (ProjetAlinea a : alineasDestination) {
                if (a == null) continue;
                printLigne(out, rowIdx++, "DEST",
                        projetIdDest, libelleProjetDest,
                        a.getBailleurId(), a.getAlinea(), a.getMontantAlloue());
            }
        }

        out.println("</tbody></table>");
        out.println("</div>");

        out.println("<div class=\"actions\">");
        out.println("  <a href=\"" + esc(ctx) + "/ui-reamenagements\" class=\"btn-3d btn-3d-ghost\">");
        out.println("    <i class=\"fas fa-times\"></i> Annuler");
        out.println("  </a>");
        out.println("</div>");

        out.println("</form>");
        out.println("</div>");

        out.println("<script>");
        out.println("  window.__EXERCICE__ = " + jsonString(exercice) + ";");
        out.println("  window.__PROJET_SOURCE__ = " + jsonString(projetIdSource) + ";");
        out.println("  window.__PROJET_DEST__ = " + jsonString(projetIdDest) + ";");
        out.println("  window.__CTX__ = " + jsonString(ctx) + ";");
        out.println("  window.__PROJETS_MAP__ = " + mapToJson(projetsMap) + ";");
        out.println("  window.__TYPE_REAM__ = " + jsonString(typeReam) + ";");
        out.println("  window.__MOTIF_MIN_LEN__ = " + MOTIF_MIN_LEN + ";");
        out.println("  window.__MOTIF_MAX_LEN__ = " + MOTIF_MAX_LEN + ";");
        out.println("</script>");

        printScript(out);
        out.println("</body>");
        out.println("</html>");
    }

    private void printLigne(PrintWriter out, int idx,
                            String sens, String projetId, String libelleProjet,
                            String bailleur, String alinea, long dispo) {

        String cls = (idx % 2 == 0) ? "even" : "odd";
        boolean isSource = "SOURCE".equalsIgnoreCase(sens);

        out.println("<tr class=\"ligne-ream " + cls + " ligne-" + sens.toLowerCase() + "\">");

        out.println("<td class=\"c-sens\">");
        out.println("  <select class=\"input-sens\" name=\"sens[]\" onchange=\"majSens(this);\">");
        out.println("    <option value=\"SOURCE\"" + (isSource ? " selected" : "") + ">SOURCE</option>");
        out.println("    <option value=\"DEST\""   + (!isSource ? " selected" : "") + ">DEST</option>");
        out.println("  </select>");
        out.println("</td>");

        out.println("<td class=\"c-projet\">");
        out.println("  <input type=\"text\" class=\"input-projet\" "
                + "name=\"projetId[]\" value=\"" + esc(safe(projetId, "")) + "\" "
                + "onchange=\"chargerLibelleProjet(this);\">");
        out.println("</td>");

        out.println("<td class=\"c-libelle\">");
        out.println("  <input type=\"text\" class=\"input-libelle\" "
                + "value=\"" + esc(safe(libelleProjet, "")) + "\" readonly>");
        out.println("</td>");

        out.println("<td class=\"c-bailleur\">");
        out.println("  <input type=\"text\" class=\"input-bailleur\" "
                + "value=\"" + esc(safe(bailleur, "")) + "\" readonly>");
        out.println("</td>");

        out.println("<td class=\"c-alinea\">");
        out.println("  <input type=\"text\" class=\"input-alinea\" "
                + "name=\"alineaId[]\" value=\"" + esc(safe(alinea, "")) + "\" "
                + "onchange=\"chargerDispo(this);\">");
        out.println("</td>");

        out.println("<td class=\"c-montant\">");
        out.println("  <input type=\"text\" class=\"input-dispo\" "
                + "value=\"" + (dispo > 0 ? FORMAT_MONTANT.format(dispo) : "0.00") + "\" readonly>");
        out.println("</td>");

        out.println("<td class=\"c-montant\">");
        out.println("  <input type=\"text\" class=\"input-mouvement\" "
                + "name=\"montantMouvement[]\" value=\"0.00\" "
                + "onblur=\"formaterMontant(this);recalculer();\">");
        out.println("</td>");

        out.println("<td class=\"c-actions\">");
        out.println("  <button type=\"button\" class=\"btn-supprimer-3d\" "
                + "onclick=\"supprimerLigne(this);\" title=\"Supprimer la ligne\">✕</button>");
        out.println("</td>");

        out.println("</tr>");
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;-webkit-font-smoothing:antialiased;}");
        out.println(".app-container{width:100%;max-width:100%;margin:0;padding:20px 24px;}");

        out.println(".page-header{display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:16px;margin-bottom:20px;padding-bottom:16px;border-bottom:1px solid var(--border);}");
        out.println(".page-header h1{font-size:22px;font-weight:800;color:var(--primaire-fonce);display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
        out.println(".page-header .subtitle{font-size:12px;color:var(--muted);margin-top:3px;}");
        out.println(".header-actions{display:flex;gap:10px;flex-wrap:wrap;}");
        out.println(".tag{font-size:11px;padding:3px 10px;border-radius:10px;font-weight:700;}");
        out.println(".tag-intra{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".tag-inter{background:var(--info-subtle);color:var(--info-active);border:1px solid var(--info);}");

        out.println(".alert{padding:12px 18px;border-radius:10px;font-size:13.5px;font-weight:600;display:flex;align-items:center;gap:10px;margin-bottom:12px;}");
        out.println(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");
        out.println(".alert-icon{font-size:15px;font-weight:700;}");

        out.println(".projet-header{background:var(--card);border:1px solid var(--border);border-radius:16px;padding:18px 24px;display:flex;flex-direction:column;gap:8px;box-shadow:0 4px 0 color-mix(in srgb, var(--text) 5%, transparent),0 8px 20px var(--shadow);margin-bottom:20px;}");
        out.println(".projet-header-line{display:flex;align-items:center;gap:12px;font-size:13.5px;flex-wrap:wrap;}");
        out.println(".projet-header-line .lbl{font-weight:800;color:var(--primaire-fonce);min-width:160px;text-transform:uppercase;letter-spacing:0.4px;font-size:11.5px;}");
        out.println(".projet-header-line .val{color:var(--text);font-weight:700;font-family:'Courier New',monospace;}");
        out.println(".source-badge{font-size:11px;font-weight:700;padding:3px 10px;border-radius:10px;}");
        out.println(".source-projets{background:var(--info-subtle);color:var(--info-active);border:1px solid var(--info);}");
        out.println(".source-investissements{background:var(--warning-subtle);color:var(--warning-active);border:1px solid var(--warning);}");

        out.println(".entete{display:flex;justify-content:space-between;gap:20px;padding:20px 24px;background:var(--card);border:1px solid var(--border);border-radius:16px;box-shadow:0 4px 0 color-mix(in srgb, var(--text) 5%, transparent),0 8px 20px var(--shadow);flex-wrap:wrap;margin-bottom:20px;}");
        out.println(".entete-left,.entete-right{display:flex;flex-direction:column;gap:12px;}");
        out.println(".entete-left{flex:1;max-width:520px;}");
        out.println(".entete-right{min-width:340px;}");
        out.println(".entete-row{display:flex;align-items:center;gap:12px;}");
        out.println(".entete-row label{font-size:11.5px;font-weight:800;color:var(--primaire-fonce);min-width:150px;text-transform:uppercase;letter-spacing:0.4px;}");
        out.println(".entete-row input{flex:1;padding:10px 14px;border:2px solid var(--border);border-radius:10px;font-size:13px;background:var(--card);color:var(--text);font-family:inherit;transition:all .18s ease;box-shadow:0 2px 0 var(--border),inset 0 1px 2px color-mix(in srgb, var(--text) 3%, transparent);}");
        out.println(".entete-row input[readonly]{background:var(--primaire-leger);color:var(--primaire);font-family:'Courier New',monospace;text-align:right;font-weight:700;border-color:var(--primaire-clair);}");
        out.println(".entete-row input:focus{outline:none;border-color:var(--primaire);box-shadow:0 0 0 4px color-mix(in srgb, var(--primaire) 15%, transparent),0 3px 0 color-mix(in srgb, var(--primaire) 20%, transparent);}");
        out.println(".entete-row input.erreur{border-color:var(--error);background:var(--error-subtle);box-shadow:0 0 0 4px color-mix(in srgb, var(--error) 15%, transparent);}");
        out.println(".entete-row input.valide{border-color:var(--success);background:var(--success-subtle);}");
        out.println(".entete-row-btn{justify-content:flex-end;}");
        out.println(".entete-row-motif{align-items:flex-start;}");
        out.println(".entete-row-motif input{font-weight:600;}");
        out.println(".entete-row-help{margin-top:-6px;}");
        out.println(".field-help{font-size:11px;color:var(--muted);margin-left:162px;display:block;}");
        out.println(".required-star{color:var(--error);font-weight:800;}");

        out.println(".toolbar{display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:16px;flex-wrap:wrap;}");
        out.println(".toolbar-group{display:flex;gap:10px;flex-wrap:wrap;align-items:center;}");
        out.println(".toolbar-info{color:var(--muted);font-size:12px;font-weight:600;}");
        out.println(".badge{font-size:11.5px;font-weight:700;padding:6px 14px;border-radius:50px;}");
        out.println(".badge-neutral{background:var(--bg-alt);color:var(--muted);}");
        out.println(".badge-ok{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        out.println(".badge-err{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");

        out.println(".btn-3d{display:inline-flex;align-items:center;gap:8px;padding:11px 20px;border-radius:10px;font-family:inherit;font-size:13px;font-weight:700;cursor:pointer;border:none;text-decoration:none;transition:all .15s ease;white-space:nowrap;}");
        out.println(".btn-3d-ghost{background:var(--bg);color:var(--text);border:1px solid var(--border);box-shadow:0 3px 0 var(--border),0 4px 12px var(--shadow);}");
        out.println(".btn-3d-ghost:hover{background:var(--card);transform:translateY(-2px);box-shadow:0 5px 0 var(--muted),0 8px 18px var(--shadow);border-color:var(--muted);}");
        out.println(".btn-3d-info{background:linear-gradient(135deg,var(--info),var(--info-active));color:var(--text-on-primary);box-shadow:0 3px 0 " + ThemeConfig.assombrir(theme.get("info-active"), 0.35) + ",0 4px 12px color-mix(in srgb, var(--info) 30%, transparent);}");
        out.println(".btn-3d-info:hover{transform:translateY(-2px);background:linear-gradient(135deg," + ThemeConfig.eclaircir(theme.get("info"), 0.15) + ",var(--info));box-shadow:0 5px 0 " + ThemeConfig.assombrir(theme.get("info-active"), 0.35) + ",0 8px 20px color-mix(in srgb, var(--info) 40%, transparent);}");
        out.println(".btn-3d-warning{background:linear-gradient(135deg,var(--warning),var(--warning-active));color:var(--text-on-primary);box-shadow:0 3px 0 " + ThemeConfig.assombrir(theme.get("warning-active"), 0.35) + ",0 4px 12px color-mix(in srgb, var(--warning) 30%, transparent);}");
        out.println(".btn-3d-warning:hover{transform:translateY(-2px);background:linear-gradient(135deg," + ThemeConfig.eclaircir(theme.get("warning"), 0.15) + ",var(--warning));box-shadow:0 5px 0 " + ThemeConfig.assombrir(theme.get("warning-active"), 0.35) + ",0 8px 20px color-mix(in srgb, var(--warning) 40%, transparent);}");

        out.println(".btn-valider-3d{background:linear-gradient(135deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);border:none;padding:12px 32px;font-size:13px;font-weight:800;border-radius:10px;cursor:pointer;font-family:inherit;display:inline-flex;align-items:center;gap:8px;box-shadow:0 4px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);transition:all .15s ease;letter-spacing:0.4px;text-transform:uppercase;}");
        out.println(".btn-valider-3d:hover{transform:translateY(-3px);background:linear-gradient(135deg," + ThemeConfig.eclaircir(theme.get("primary"), 0.15) + ",var(--primaire));box-shadow:0 7px 0 var(--primaire-ombre),0 12px 24px color-mix(in srgb, var(--primaire) 45%, transparent);}");
        out.println(".btn-valider-3d:disabled{opacity:0.6;cursor:wait;transform:none;}");

        out.println(".table-wrap{width:100%;overflow-x:auto;background:var(--card);border:1px solid var(--border);border-radius:16px;box-shadow:0 4px 0 color-mix(in srgb, var(--text) 5%, transparent),0 8px 24px var(--shadow);margin-bottom:20px;}");
        out.println(".grille{width:100%;border-collapse:collapse;font-size:12.5px;background:var(--card);}");
        out.println(".grille thead th{background:linear-gradient(135deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);font-weight:700;font-size:11px;text-transform:uppercase;letter-spacing:0.5px;padding:14px 10px;text-align:left;white-space:nowrap;}");
        out.println(".grille thead th.c-montant{text-align:right;}");
        out.println(".grille tbody td{padding:6px 8px;border-bottom:1px solid var(--bg-alt);vertical-align:middle;}");
        out.println(".grille tbody tr.even{background:var(--card);}");
        out.println(".grille tbody tr.odd{background:var(--bg);}");
        out.println(".grille tbody tr:hover{background:var(--primaire-leger);box-shadow:inset 4px 0 0 var(--primaire);}");
        out.println(".grille tbody tr.ligne-source{box-shadow:inset 4px 0 0 var(--warning);}");
        out.println(".grille tbody tr.ligne-dest{box-shadow:inset 4px 0 0 var(--info);}");

        out.println(".c-sens{width:110px;}");
        out.println(".c-projet{width:130px;}");
        out.println(".c-libelle{min-width:220px;}");
        out.println(".c-bailleur{width:120px;}");
        out.println(".c-alinea{width:90px;}");
        out.println(".c-montant{width:150px;text-align:right;}");
        out.println(".c-actions{width:50px;text-align:center;}");

        out.println(".grille input,.grille select{width:100%;padding:8px 10px;border:2px solid var(--border);border-radius:8px;font-size:12.5px;background:var(--card);color:var(--text);font-family:inherit;transition:all .15s ease;box-shadow:0 1px 0 var(--border),inset 0 1px 2px color-mix(in srgb, var(--text) 2%, transparent);}");
        out.println(".grille input:hover,.grille select:hover{border-color:var(--muted);background:var(--card);transform:translateY(-1px);}");
        out.println(".grille input:focus,.grille select:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 15%, transparent),0 2px 0 color-mix(in srgb, var(--primaire) 20%, transparent);}");
        out.println(".grille input.input-alinea,.grille input.input-dispo,.grille input.input-mouvement{text-align:right;font-family:'Courier New',monospace;font-weight:600;}");
        out.println(".grille input.input-mouvement{background:var(--warning-subtle);color:var(--primaire-fonce);font-weight:700;}");
        out.println(".grille input[readonly]{background:var(--disabled-bg);color:var(--disabled-text);cursor:not-allowed;}");
        out.println(".grille input.input-dispo{background:var(--info-subtle);color:var(--info-active);}");
        out.println(".grille select.input-sens{font-weight:800;text-transform:uppercase;letter-spacing:0.4px;font-size:11px;text-align:center;}");

        out.println(".btn-supprimer-3d{background:linear-gradient(135deg,var(--error),var(--error-active));color:var(--text-on-primary);border:none;border-radius:8px;padding:7px 12px;font-size:12px;cursor:pointer;font-weight:800;box-shadow:0 2px 0 " + ThemeConfig.assombrir(theme.get("error-active"), 0.35) + ",0 3px 6px color-mix(in srgb, var(--error) 30%, transparent);transition:all .15s ease;}");
        out.println(".btn-supprimer-3d:hover{transform:translateY(-2px);background:linear-gradient(135deg," + ThemeConfig.eclaircir(theme.get("error"), 0.10) + ",var(--error));box-shadow:0 4px 0 " + ThemeConfig.assombrir(theme.get("error-active"), 0.35) + ",0 6px 12px color-mix(in srgb, var(--error) 40%, transparent);}");

        out.println(".actions{display:flex;justify-content:center;gap:12px;padding:20px 0;flex-wrap:wrap;}");

        out.println("@media(max-width:900px){");
        out.println("  .app-container{padding:16px 14px;}");
        out.println("  .entete{flex-direction:column;}");
        out.println("  .entete-row label{min-width:120px;font-size:11px;}");
        out.println("  .field-help{margin-left:132px;}");
        out.println("  .projet-header-line .lbl{min-width:120px;}");
        out.println("  .grille{font-size:11px;}");
        out.println("  .grille thead th{padding:10px 6px;font-size:10px;}");
        out.println("  .grille tbody td{padding:4px 4px;}");
        out.println("}");
        out.println("@media(max-width:600px){");
        out.println("  .field-help{margin-left:0;}");
        out.println("  .actions{flex-direction:column;}");
        out.println("  .actions .btn-3d{width:100%;justify-content:center;}");
        out.println("  .btn-valider-3d{width:100%;justify-content:center;}");
        out.println("}");
        out.println("</style>");
    }

    private static String buildCssVars(ThemeDefined t) {
        String primary        = t.get("primary");
        String accent         = t.get("accent");
        String success        = t.get("success");
        String error          = t.get("error");
        String warning        = t.get("warning");
        String info           = t.get("info");
        String bg             = t.get("background");
        String bgAlt          = t.get("background-alt");
        String card           = t.get("card-bg");
        String textP          = t.get("text-primary");
        String textS          = t.get("text-secondary");
        String border         = t.get("border");
        String white          = t.get("white");
        String shadow         = t.get("shadow");
        String textOnP        = t.get("text-on-primary");
        String successSubtle  = t.get("success-subtle");
        String successActive  = t.get("success-active");
        String errorSubtle    = t.get("error-subtle");
        String errorActive    = t.get("error-active");
        String warningSubtle  = t.get("warning-subtle");
        String warningActive  = t.get("warning-active");
        String infoSubtle     = t.get("info-subtle");
        String infoActive     = t.get("info-active");
        String disabledBg     = t.get("disabled-bg");
        String disabledText   = t.get("disabled-text");

        StringBuilder sb = new StringBuilder(2048);

        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-clair:").append(ThemeConfig.eclaircir(primary, 0.50)).append(";\n");
        sb.append("  --primaire-leger:").append(ThemeConfig.eclaircir(primary, 0.85)).append(";\n");

        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --secondaire-fonce:").append(ThemeConfig.assombrir(accent, 0.25)).append(";\n");

        sb.append("  --success:").append(success).append(";\n");
        sb.append("  --success-subtle:").append(successSubtle).append(";\n");
        sb.append("  --success-active:").append(successActive).append(";\n");
        sb.append("  --error:").append(error).append(";\n");
        sb.append("  --error-subtle:").append(errorSubtle).append(";\n");
        sb.append("  --error-active:").append(errorActive).append(";\n");
        sb.append("  --warning:").append(warning).append(";\n");
        sb.append("  --warning-subtle:").append(warningSubtle).append(";\n");
        sb.append("  --warning-active:").append(warningActive).append(";\n");
        sb.append("  --info:").append(info).append(";\n");
        sb.append("  --info-subtle:").append(infoSubtle).append(";\n");
        sb.append("  --info-active:").append(infoActive).append(";\n");

        sb.append("  --bg:").append(bg).append(";\n");
        sb.append("  --bg-alt:").append(bgAlt).append(";\n");
        sb.append("  --card:").append(card).append(";\n");
        sb.append("  --white:").append(white).append(";\n");
        sb.append("  --text:").append(textP).append(";\n");
        sb.append("  --muted:").append(textS).append(";\n");
        sb.append("  --border:").append(border).append(";\n");

        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(shadow).append(";\n");
        sb.append("  --disabled-bg:").append(disabledBg).append(";\n");
        sb.append("  --disabled-text:").append(disabledText).append(";\n");

        return sb.toString();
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

    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");

        out.println("var CTX = window.__CTX__ || '';");
        out.println("var EXERCICE = window.__EXERCICE__ || '';");
        out.println("var PROJETS_MAP = window.__PROJETS_MAP__ || {};");
        out.println("var MOTIF_MIN_LEN = window.__MOTIF_MIN_LEN__ || 5;");
        out.println("var MOTIF_MAX_LEN = window.__MOTIF_MAX_LEN__ || 500;");
        out.println("var EPS = " + EPSILON_MONTANT + ";");

        out.println("function escAttr(s){");
        out.println("  return String(s == null ? '' : s)");
        out.println("    .replace(/&/g, '&amp;')");
        out.println("    .replace(/\"/g, '&quot;')");
        out.println("    .replace(/'/g, '&#39;')");
        out.println("    .replace(/</g, '&lt;')");
        out.println("    .replace(/>/g, '&gt;');");
        out.println("}");

        out.println("window.parseNumber = function(s){");
        out.println("  if(s === null || s === undefined) return 0;");
        out.println("  var str = String(s).trim();");
        out.println("  if(str === '') return 0;");
        out.println("  str = str.replace(/[\\s\\u00A0\\u202F]/g, '');");
        out.println("  if(str.indexOf(',') > -1 && str.indexOf('.') > -1){");
        out.println("    var lastComma = str.lastIndexOf(',');");
        out.println("    var lastDot = str.lastIndexOf('.');");
        out.println("    if(lastComma > lastDot) str = str.replace(/\\./g, '').replace(',', '.');");
        out.println("    else str = str.replace(/,/g, '');");
        out.println("  } else if(str.indexOf(',') > -1){");
        out.println("    var parts = str.split(',');");
        out.println("    if(parts.length === 2 && parts[1].length <= 2) str = parts[0] + '.' + parts[1];");
        out.println("    else str = str.replace(/,/g, '');");
        out.println("  }");
        out.println("  var n = parseFloat(str);");
        out.println("  return isNaN(n) ? 0 : n;");
        out.println("};");

        out.println("window.formaterMontant = function(el){");
        out.println("  if(!el) return;");
        out.println("  var n = window.parseNumber(el.value);");
        out.println("  if(n < 0) n = 0;");
        out.println("  el.value = n.toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2});");
        out.println("};");

        out.println("window.chargerLibelleProjet = function(el){");
        out.println("  var tr = el.closest('tr');");
        out.println("  if(!tr) return;");
        out.println("  var projetId = el.value.trim();");
        out.println("  var libEl = tr.querySelector('.input-libelle');");
        out.println("  var bailleurEl = tr.querySelector('.input-bailleur');");
        out.println("  if(!projetId){");
        out.println("    if(libEl) libEl.value = '';");
        out.println("    if(bailleurEl) bailleurEl.value = '';");
        out.println("    return;");
        out.println("  }");
        out.println("  if(PROJETS_MAP[projetId]){");
        out.println("    if(libEl) libEl.value = PROJETS_MAP[projetId];");
        out.println("  } else {");
        out.println("    if(libEl) libEl.value = '';");
        out.println("  }");
        out.println("  if(!EXERCICE) return;");
        out.println("  var url = CTX + '/api-montant-alloue?projetId=' + encodeURIComponent(projetId)");
        out.println("          + '&exercice=' + encodeURIComponent(EXERCICE);");
        out.println("  fetch(url, {credentials:'same-origin'})");
        out.println("    .then(function(r){ return r.json(); })");
        out.println("    .then(function(data){");
        out.println("      if(data.ok){");
        out.println("        if(libEl && data.libelle) libEl.value = data.libelle;");
        out.println("        if(bailleurEl && data.bailleur) bailleurEl.value = data.bailleur;");
        out.println("      }");
        out.println("    })");
        out.println("    .catch(function(){});");
        out.println("};");

        out.println("window.chargerDispo = function(el){");
        out.println("  var tr = el.closest('tr');");
        out.println("  if(!tr) return;");
        out.println("  var projetId = tr.querySelector('.input-projet').value.trim();");
        out.println("  var alineaId = tr.querySelector('.input-alinea').value.trim();");
        out.println("  var dispoEl = tr.querySelector('.input-dispo');");
        out.println("  if(!projetId || !alineaId || !EXERCICE){");
        out.println("    if(dispoEl) dispoEl.value = '0.00';");
        out.println("    return;");
        out.println("  }");
        out.println("  var url = CTX + '/api-montant-alloue?projetId=' + encodeURIComponent(projetId)");
        out.println("          + '&alineaId=' + encodeURIComponent(alineaId)");
        out.println("          + '&exercice=' + encodeURIComponent(EXERCICE);");
        out.println("  fetch(url, {credentials:'same-origin'})");
        out.println("    .then(function(r){ return r.json(); })");
        out.println("    .then(function(data){");
        out.println("      if(data.ok){");
        out.println("        if(dispoEl) dispoEl.value = Number(data.montant)");
        out.println("            .toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2});");
        out.println("        if(data.libelle && tr.querySelector('.input-libelle'))");
        out.println("            tr.querySelector('.input-libelle').value = data.libelle;");
        out.println("        if(data.bailleur && tr.querySelector('.input-bailleur'))");
        out.println("            tr.querySelector('.input-bailleur').value = data.bailleur;");
        out.println("      } else {");
        out.println("        if(dispoEl) dispoEl.value = '0.00';");
        out.println("      }");
        out.println("    })");
        out.println("    .catch(function(){ if(dispoEl) dispoEl.value = '0.00'; });");
        out.println("};");

        out.println("window.majSens = function(sel){");
        out.println("  var tr = sel.closest('tr');");
        out.println("  if(!tr) return;");
        out.println("  tr.classList.remove('ligne-source','ligne-dest');");
        out.println("  tr.classList.add('ligne-' + sel.value.toLowerCase());");
        out.println("  window.recalculer();");
        out.println("};");

        out.println("window.recalculer = function(){");
        out.println("  var sa = 0, sd = 0;");
        out.println("  document.querySelectorAll('#tbodyReam tr').forEach(function(tr){");
        out.println("    var sensEl = tr.querySelector('.input-sens');");
        out.println("    var mvtEl  = tr.querySelector('.input-mouvement');");
        out.println("    if(!sensEl || !mvtEl) return;");
        out.println("    var mvt = window.parseNumber(mvtEl.value);");
        out.println("    if(sensEl.value === 'SOURCE') sd += mvt;");
        out.println("    else sa += mvt;");
        out.println("  });");
        out.println("  var fmt = function(n){");
        out.println("    return n.toLocaleString('en-US',{minimumFractionDigits:2,maximumFractionDigits:2});");
        out.println("  };");
        out.println("  var mt = document.getElementById('montantTotal');");
        out.println("  if(mt) mt.value = fmt(sd);");
        out.println("  var td = document.getElementById('totalDesaffect');");
        out.println("  var ta = document.getElementById('totalAffect');");
        out.println("  if(td) td.value = fmt(sd);");
        out.println("  if(ta) ta.value = fmt(sa);");
        out.println("  var badge = document.getElementById('equilibreBadge');");
        out.println("  if(badge){");
        out.println("    badge.classList.remove('badge-ok','badge-err','badge-neutral');");
        out.println("    if(sd === 0 && sa === 0) {");
        out.println("      badge.classList.add('badge-neutral');");
        out.println("      badge.textContent = 'Saisie en cours';");
        out.println("    } else if(Math.abs(sa - sd) <= EPS) {");
        out.println("      badge.classList.add('badge-ok');");
        out.println("      badge.textContent = 'Équilibré : ' + fmt(sa);");
        out.println("    } else {");
        out.println("      badge.classList.add('badge-err');");
        out.println("      badge.textContent = 'Déséquilibre : ' + fmt(sa) + ' / ' + fmt(sd);");
        out.println("    }");
        out.println("  }");
        out.println("};");

        out.println("window.ajouterLigne = function(sens){");
        out.println("  sens = (sens === 'SOURCE' || sens === 'DEST') ? sens : 'SOURCE';");
        out.println("  var tbody = document.getElementById('tbodyReam');");
        out.println("  if(!tbody) return;");
        out.println("  var idx = tbody.children.length;");
        out.println("  var cls = (idx % 2 === 0) ? 'even' : 'odd';");
        out.println("  var isSource = (sens === 'SOURCE');");
        out.println("  var projetId = isSource ? (window.__PROJET_SOURCE__ || '') : (window.__PROJET_DEST__ || '');");
        out.println("  var libelle = PROJETS_MAP[projetId] || '';");
        out.println("  var projetSafe = escAttr(projetId);");
        out.println("  var libelleSafe = escAttr(libelle);");
        out.println("  var trClass = 'ligne-ream ' + cls + ' ligne-' + sens.toLowerCase();");
        out.println("  var html = ''");
        out.println("    + '<tr class=\"' + trClass + '\">'");
        out.println("    + '<td class=\"c-sens\"><select class=\"input-sens\" name=\"sens[]\" onchange=\"majSens(this);\">'");
        out.println("    + '<option value=\"SOURCE\"' + (isSource ? ' selected' : '') + '>SOURCE</option>'");
        out.println("    + '<option value=\"DEST\"'   + (!isSource ? ' selected' : '') + '>DEST</option>'");
        out.println("    + '</select></td>'");
        out.println("    + '<td class=\"c-projet\"><input type=\"text\" class=\"input-projet\" name=\"projetId[]\" value=\"' + projetSafe + '\" onchange=\"chargerLibelleProjet(this);\"></td>'");
        out.println("    + '<td class=\"c-libelle\"><input type=\"text\" class=\"input-libelle\" value=\"' + libelleSafe + '\" readonly></td>'");
        out.println("    + '<td class=\"c-bailleur\"><input type=\"text\" class=\"input-bailleur\" value=\"\" readonly></td>'");
        out.println("    + '<td class=\"c-alinea\"><input type=\"text\" class=\"input-alinea\" name=\"alineaId[]\" value=\"\" onchange=\"chargerDispo(this);\"></td>'");
        out.println("    + '<td class=\"c-montant\"><input type=\"text\" class=\"input-dispo\" value=\"0.00\" readonly></td>'");
        out.println("    + '<td class=\"c-montant\"><input type=\"text\" class=\"input-mouvement\" name=\"montantMouvement[]\" value=\"0.00\" onblur=\"formaterMontant(this);recalculer();\"></td>'");
        out.println("    + '<td class=\"c-actions\"><button type=\"button\" class=\"btn-supprimer-3d\" onclick=\"supprimerLigne(this);\" title=\"Supprimer la ligne\">✕</button></td>'");
        out.println("    + '</tr>';");
        out.println("  tbody.insertAdjacentHTML('beforeend', html);");
        out.println("  window.recalculer();");
        out.println("};");

        out.println("window.supprimerLigne = function(btn){");
        out.println("  var tr = btn.closest('tr');");
        out.println("  if(tr) tr.remove();");
        out.println("  window.recalculer();");
        out.println("};");

        out.println("document.addEventListener('DOMContentLoaded', function(){");

        out.println("  var motifEl = document.getElementById('motif');");
        out.println("  if(motifEl){");
        out.println("    motifEl.addEventListener('input', function(){");
        out.println("      var v = this.value.trim();");
        out.println("      this.classList.remove('erreur','valide');");
        out.println("      if(v.length === 0){ return; }");
        out.println("      if(v.length < MOTIF_MIN_LEN){ this.classList.add('erreur'); return; }");
        out.println("      if(v.length > MOTIF_MAX_LEN){ this.classList.add('erreur'); return; }");
        out.println("      this.classList.add('valide');");
        out.println("    });");
        out.println("  }");

        out.println("  window.recalculer();");

        out.println("  var form = document.getElementById('reamForm');");
        out.println("  if(!form) return;");

        out.println("  form.addEventListener('submit', function(e){");

        out.println("    var motifEl = document.getElementById('motif');");
        out.println("    var motifVal = motifEl ? motifEl.value.trim() : '';");
        out.println("    if(motifVal.length === 0){");
        out.println("      e.preventDefault();");
        out.println("      if(motifEl){ motifEl.classList.add('erreur'); motifEl.focus(); }");
        out.println("      alert('Le justificatif est obligatoire.');");
        out.println("      return false;");
        out.println("    }");
        out.println("    if(motifVal.length < MOTIF_MIN_LEN){");
        out.println("      e.preventDefault();");
        out.println("      if(motifEl){ motifEl.classList.add('erreur'); motifEl.focus(); }");
        out.println("      alert('Le justificatif doit contenir au moins ' + MOTIF_MIN_LEN + ' caractères.');");
        out.println("      return false;");
        out.println("    }");
        out.println("    if(motifVal.length > MOTIF_MAX_LEN){");
        out.println("      e.preventDefault();");
        out.println("      if(motifEl){ motifEl.classList.add('erreur'); motifEl.focus(); }");
        out.println("      alert('Le justificatif ne peut pas dépasser ' + MOTIF_MAX_LEN + ' caractères.');");
        out.println("      return false;");
        out.println("    }");

        out.println("    var sa = 0, sd = 0;");
        out.println("    var lignes = [];");
        out.println("    var erreurLigne = null;");
        out.println("    document.querySelectorAll('#tbodyReam tr').forEach(function(tr, idx){");
        out.println("      if(erreurLigne) return;");
        out.println("      var sensEl = tr.querySelector('.input-sens');");
        out.println("      var projEl = tr.querySelector('.input-projet');");
        out.println("      var alEl   = tr.querySelector('.input-alinea');");
        out.println("      var mvtEl  = tr.querySelector('.input-mouvement');");
        out.println("      var dispEl = tr.querySelector('.input-dispo');");
        out.println("      if(!sensEl || !projEl || !alEl || !mvtEl) return;");
        out.println("      var mvt = window.parseNumber(mvtEl.value);");
        out.println("      if(mvt <= 0) return;");
        out.println("      var sens = sensEl.value;");
        out.println("      var projet = projEl.value.trim();");
        out.println("      var alinea = alEl.value.trim();");
        out.println("      var dispo = dispEl ? window.parseNumber(dispEl.value) : 0;");
        out.println("      if(!projet || !alinea){");
        out.println("        erreurLigne = 'Renseignez le projet et l’alinéa sur la ligne ' + (idx + 1) + '.';");
        out.println("        return;");
        out.println("      }");
        out.println("      if(sens === 'SOURCE' && mvt > dispo + EPS){");
        out.println("        erreurLigne = 'Montant désaffecté supérieur à la disponibilité sur la ligne ' + (idx + 1) + '.';");
        out.println("        return;");
        out.println("      }");
        out.println("      if(sens === 'SOURCE') sd += mvt; else sa += mvt;");
        out.println("      lignes.push({sens:sens, projet:projet, alinea:alinea, montant:mvt});");
        out.println("    });");
        out.println("    if(erreurLigne){ e.preventDefault(); alert(erreurLigne); return false; }");
        out.println("    if(lignes.length === 0){ e.preventDefault(); alert('Saisissez au moins une ligne avec un montant.'); return false; }");
        out.println("    if(sd <= 0){ e.preventDefault(); alert('Saisissez au moins une désaffectation.'); return false; }");
        out.println("    if(sa <= 0){ e.preventDefault(); alert('Saisissez au moins une affectation.'); return false; }");
        out.println("    if(Math.abs(sa - sd) > EPS){");
        out.println("      e.preventDefault();");
        out.println("      alert('Déséquilibre : affectations=' + sa.toFixed(2) + ' / désaffectations=' + sd.toFixed(2));");
        out.println("      return false;");
        out.println("    }");
        out.println("    var btn = document.getElementById('submitBtn');");
        out.println("    if(btn){ btn.disabled = true; btn.innerHTML = '<i class=\"fas fa-spinner fa-spin\"></i> Traitement...'; }");
        out.println("  });");
        out.println("});");

        out.println("})();");
        out.println("</script>");
    }

    private List<ProjetAlinea> chargerAlineas(String projetId, String exercice) {

        Map<String, ProjetAlinea> fusion = new LinkedHashMap<>();

        List<Investissement> invs = investissementData.findAlineasParProjet(projetId, exercice);
        if (invs != null) {
            for (Investissement inv : invs) {
                if (inv == null) continue;
                String cle = normaliserAlinea(String.valueOf(inv.getAlineaId()));
                if (cle == null || "0".equals(cle)) continue;

                ProjetAlinea a = new ProjetAlinea();
                a.setId(inv.getId());
                a.setProjetId(inv.getProjetId());
                a.setExerciceFiscal(inv.getExerciceFiscal());
                a.setAlinea(cle);
                a.setActivite(inv.getLibelle());
                a.setMontantAlloue(inv.getTtAllocations());
                a.setMontantEngage(0);
                a.setMontantAutorise(0);
                a.setMontantDecaisse(0);

                String bailleurSigle = null;
                if (inv.getBailleursMontants() != null && !inv.getBailleursMontants().isEmpty()) {
                    bailleurSigle = inv.getBailleursMontants().get(0).getSigleBailleur();
                }
                a.setBailleurId(bailleurSigle);
                a.setTypeBailleur(null);

                fusion.putIfAbsent(cle, a);
            }
        }

        List<ProjetAlinea> perso = projetData.listerAlineas(projetId, exercice);
        if (perso != null) {
            for (ProjetAlinea p : perso) {
                if (p == null) continue;
                String cle = normaliserAlinea(p.getAlinea());
                if (cle == null) continue;

                ProjetAlinea base = fusion.get(cle);
                if (base != null) {
                    if (p.getBailleurId() == null || p.getBailleurId().isBlank()) {
                        p.setBailleurId(base.getBailleurId());
                    }
                    if (p.getActivite() == null || p.getActivite().isBlank()) {
                        p.setActivite(base.getActivite());
                    }
                    if (p.getRaisonProjet() == null || p.getRaisonProjet().isBlank()) {
                        p.setRaisonProjet(base.getRaisonProjet());
                    }
                }
                p.setAlinea(cle);
                fusion.put(cle, p);
            }
        }

        List<ProjetAlinea> resultat = new ArrayList<>();
        for (ProjetAlinea a : fusion.values()) {
            if (a != null && a.getMontantAlloue() > 0) {
                resultat.add(a);
            }
        }
        resultat.sort((a, b) -> comparerAlineas(a.getAlinea(), b.getAlinea()));
        return resultat;
    }

    private static String normaliserAlinea(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.isEmpty()) return null;
        try {
            return String.valueOf(Integer.parseInt(t));
        } catch (NumberFormatException e) {
            return t;
        }
    }

    private static int comparerAlineas(String x, String y) {
        String a = (x == null) ? "" : x;
        String b = (y == null) ? "" : y;
        try {
            return Integer.compare(Integer.parseInt(a), Integer.parseInt(b));
        } catch (NumberFormatException e) {
            return a.compareTo(b);
        }
    }

    private String chargerLibelleProjet(List<ProjetAlinea> alineas) {
        if (alineas != null && !alineas.isEmpty()) {
            ProjetAlinea a = alineas.get(0);
            if (a != null && a.getActivite() != null && !a.getActivite().isBlank()) {
                return a.getActivite();
            }
        }
        return "";
    }

    private Map<String, String> construireProjetsMap(String exercice) {
        Map<String, String> map = new LinkedHashMap<>();

        try {
            List<Investissement> tous = investissementData.findAlineasByCriteres(
                    exercice, null, null, null, null);
            for (Investissement inv : tous) {
                if (inv == null || inv.getProjetId() == null) continue;
                map.putIfAbsent(inv.getProjetId(), safe(inv.getLibelle(), ""));
            }
        } catch (Exception ignored) {}

        try {
            List<Investissement> projetsPerso = investissementData.findAlineasDepuisProjets(exercice);
            for (Investissement inv : projetsPerso) {
                if (inv == null || inv.getProjetId() == null) continue;
                if (inv.getLibelle() != null && !inv.getLibelle().isBlank()) {
                    map.put(inv.getProjetId(), inv.getLibelle());
                }
            }
        } catch (Exception ignored) {}

        return map;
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
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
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

    private void appendParam(StringBuilder sb, String key, String value) {
        if (value != null && !value.isBlank()) {
            sb.append(key).append("=")
              .append(URLEncoder.encode(value, StandardCharsets.UTF_8))
              .append("&");
        }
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

    private String jsonString(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private String mapToJson(Map<String, String> map) {
        if (map == null || map.isEmpty()) return "{}";
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append(jsonString(e.getKey())).append(":")
              .append(jsonString(e.getValue()));
        }
        sb.append("}");
        return sb.toString();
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