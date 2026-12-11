import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class UIFormulaireTechnicien extends HttpServlet {

    private static final String URL_APRES_POST = "/ui-technicien";
    private static final String URL_HANDLER     = "/admin/users";
    private static final String MODULE = "techniciendossiers";
    private static final String SESS_CSRF       = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

private static final String[][] MODULES = {
    { "Dashboard",                        "dashboard"              },
    { "Projets",                          "projets"                },
    { "Investissements",                  "investissements"        },
    { "Technicien Dossiers",              "techniciendossiers"     },
    { "Réaménagements",                   "reamenagements"         },
    { "Rapports",                         "rapports"               },
    { "Analyses",                         "analyses"               },
    { "Contrat",                          "contrat"                },
    { "MapHaiti",                         "maphaiti"               },
    { "Tableau de données",               "tableaudonnees"         },
    { "Module TCD",                       "moduletcd"              },
    { "Prévisions",                       "previsions"             },
    { "Performances techniciens",         "performances"           },
    { "Guide de conformité",              "guideconformite"        },
    { "Fiche de retour",                  "ficheretour"            },
    { "Transferts de fichiers (Loadtz)",  "loadtz"                 },
    { "Rapports & Réaménagements",        "rapportsreamenagements" },
    { "Financement externe",              "financementexterne"     },
    { "Assignations de documents",        "assignations"           },
    { "Messagerie",                       "messagerie"             },
    { "Activités",                        "activites"              },
    { "Bailleurs",                        "bailleurs"              },
    { "Ministères",                       "ministeres"             },
    { "Départements",                     "departements"           },
    { "Nom Projets",                      "noms"                   },
    { "Coût annuel activité",             "coutannuelactivite"     },
    { "Rapport DASIP",                    "rapportdasip"           },
    {"Departements",                          "departements"           },
    {"Ministeres",                           "ministeres"             },
    { "Thème",                            "theme"                  }
};

    private static final String[] PERMS       = { "Read", "Create", "Modify", "Delete" };
    private static final String[] PERM_LABELS = { "Lecture", "Création", "Modification", "Suppression" };

    private final UserService userService = new UserService();
    private final AccesManager accesManager = new AccesManager();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            redirectToLogin(request, response, "Session expirée");
            return;
        }
        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");
        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead(MODULE)) {
            redirectToLogin(request, response, "Accès refusé : administration requise");
            return;
        }

        String action     = request.getParameter("action");
        String emailParam = request.getParameter("email");

        boolean isEdit = "edit".equals(action) && emailParam != null && !emailParam.isEmpty();

        if (isEdit && !currentAcces.hasModify(MODULE)) {
            redirectToList(request, response, "error", "Droit de modification requis.");
            return;
        }
        if (!isEdit && !currentAcces.hasCreate(MODULE)) {
            redirectToList(request, response, "error", "Droit de création requis.");
            return;
        }

        User technicien = null;
        Acces droits = null;

        if (isEdit) {
            technicien = userService.getUserByEmail(emailParam);
            if (technicien == null) {
                redirectToList(request, response, "error", "Technicien introuvable.");
                return;
            }
            if (!peutGerer(currentAcces, technicien)) {
                redirectToList(request, response, "error",
                        "Vous ne pouvez pas modifier ce compte.");
                return;
            }
            droits = accesManager.obtenirAccesParId(emailParam);
            if (droits == null) droits = new Acces();
        }

        User  safeTechnicien = (technicien != null) ? technicien : new User();
        Acces safeDroits     = (droits     != null) ? droits     : new Acces();

        String csrf = getOrCreateCsrfToken(session);

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");

        try (PrintWriter out = response.getWriter()) {
            renderPage(out, request, csrf, isEdit, safeTechnicien, safeDroits);
        }
    }

    private boolean peutGerer(Acces moderateur, User cible) {
        boolean cibleAdmin = "ADMIN".equalsIgnoreCase(safeStr(cible.getRole()));
        boolean modAdmin   = moderateur.hasDelete(MODULE);
        return !cibleAdmin || modAdmin;
    }

    private void redirectToList(HttpServletRequest request, HttpServletResponse response,
                                String flashKey, String message) throws IOException {

        if ("success".equals(flashKey)) Flash.success(request, message);
        else                            Flash.error(request, message);

        String scheme = firstNonBlank(
                request.getHeader("X-Forwarded-Proto"),
                request.getScheme());
        String host = firstNonBlank(
                request.getHeader("X-Forwarded-Host"),
                request.getHeader("Host"),
                request.getServerName());

        String target = scheme + "://" + host
                + request.getContextPath()
                + URL_APRES_POST;

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", target);
        response.flushBuffer();
    }

    private void redirectToLogin(HttpServletRequest request, HttpServletResponse response,
                                 String message) throws IOException {
        String encoded = URLEncoder.encode(message, StandardCharsets.UTF_8);
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + "/login?error=" + encoded);
        response.setHeader("Cache-Control", "no-store");
    }

    private String firstNonBlank(String... values) {
        if (values == null) return "";
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return "";
    }

    private void renderPage(PrintWriter out, HttpServletRequest request, String csrf,
                            boolean isEdit, User u, Acces droits) {

        String ctx = request.getContextPath();
        String title = isEdit ? "Modifier un technicien" : "Ajouter un technicien";
        String subtitle = isEdit
                ? "Modifiez les informations du technicien et ses droits d'accès."
                : "Remplissez les informations du nouveau technicien et cochez ses droits.";
        String submitLabel = isEdit ? "Mettre à jour" : "Ajouter";

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>" + escapeHtml(title) + " - DASIP</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");
        printStyles(out);
        out.println("</head><body>");
        out.println("<div class=\"container\">");
        out.println("<h1>" + escapeHtml(title) + "</h1>");
        out.println("<p class=\"subtitle\">" + escapeHtml(subtitle) + "</p>");

        out.println("<form method=\"post\" action=\"" + escapeHtml(ctx) + URL_HANDLER + "\" "
                + "id=\"techForm\" autocomplete=\"off\">");
        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + escapeHtml(csrf) + "\">");
        out.println("<input type=\"hidden\" name=\"submissionToken\" id=\"submissionToken\" value=\"\">");
        out.println("<input type=\"hidden\" name=\"action\" value=\"" + (isEdit ? "update" : "add") + "\">");
        if (isEdit) {
            out.println("<input type=\"hidden\" name=\"originalEmail\" value=\""
                    + escapeHtml(safeStr(u.getEmail())) + "\">");
            out.println("<input type=\"hidden\" name=\"email\" value=\""
                    + escapeHtml(safeStr(u.getEmail())) + "\">");
        }

        printUserFields(out, u, isEdit);
        printPermissionsSection(out, droits);
        printActions(out, ctx, submitLabel);

        out.println("</form></div>");
        printScript(out, ctx);
        out.println("</body></html>");
    }

    private void printUserFields(PrintWriter out, User u, boolean isEdit) {
        out.println("<h3>Informations du technicien</h3>");
        out.println("<div class=\"form-grid\">");
        field(out, "Nom *",    "nom",     "text",  u.getNom(),     true);
        field(out, "Prénom *", "prenom",  "text",  u.getPrenom(),  true);
        field(out, "Email *",  "email",   "email", u.getEmail(),   true, isEdit);
        field(out, "Poste",    "poste",   "text",  u.getPoste(),   false);
        field(out, "Secteur",  "secteur", "text",  u.getSecteur(), false);

        out.println("<div class=\"form-group\"><label>Statut</label><select name=\"role\">");
        String currentRole = safeStr(u.getRole());
        for (String r : new String[]{"ADMIN","TECHNICIEN","ANALYSTE","CONSULTANT","GESTIONNAIRE"}) {
            out.println("<option value=\"" + r + "\"" + (r.equals(currentRole) ? " selected" : "") + ">" + r + "</option>");
        }
        out.println("</select></div>");

        out.println("<div class=\"form-group\">");
        out.println("<label>Mot de passe" + (isEdit ? "" : " *") + "</label>");
        out.println("<input type=\"password\" name=\"motDePasse\" value=\"\" autocomplete=\"new-password\""
                + (isEdit ? "" : " required minlength=\"8\"")
                + " placeholder=\"" + (isEdit ? "Laisser vide pour conserver" : "8 caractères minimum") + "\">");
        if (isEdit) {
            out.println("<span class=\"field-hint\">Laissez vide pour conserver le mot de passe actuel.</span>");
        } else {
            out.println("<span class=\"field-hint\">8 caractères minimum.</span>");
        }
        out.println("</div>");
        out.println("</div>");
    }

    private void printPermissionsSection(PrintWriter out, Acces droits) {
        out.println("<h3>Permissions par module</h3>");

        out.println("<div class=\"select-all-bar\">");
        out.println("<label><input type=\"checkbox\" id=\"selectAll\"> Tout sélectionner / désélectionner</label>");
        out.println("<span class=\"select-all-hint\">Cochez une colonne ou une ligne pour tout activer d'un coup.</span>");
        out.println("</div>");

        out.println("<table class=\"permissions-table\">");
        out.println("<thead><tr>");
        out.println("<th>Module</th>");
        for (int i = 0; i < PERMS.length; i++) {
            out.println("<th><label><input type=\"checkbox\" class=\"col-toggle\" data-perm=\""
                    + PERMS[i] + "\"> " + PERM_LABELS[i] + "</label></th>");
        }
        out.println("<th>Tout</th>");
        out.println("</tr></thead><tbody>");

        for (String[] module : MODULES) {
            String label  = module[0];
            String prefix = module[1];
            boolean[] flags = {
                droits.hasRead(prefix),
                droits.hasCreate(prefix),
                droits.hasModify(prefix),
                droits.hasDelete(prefix)
            };
            out.println("<tr>");
            out.println("<td>" + escapeHtml(label) + "</td>");
            for (int i = 0; i < PERMS.length; i++) {
                out.println("<td><input type=\"checkbox\""
                        + " class=\"perm-checkbox perm-" + prefix + " perm-" + PERMS[i] + "\""
                        + " name=\"" + prefix + PERMS[i] + "\""
                        + (flags[i] ? " checked" : "") + "></td>");
            }
            out.println("<td><input type=\"checkbox\" class=\"row-toggle\" data-prefix=\""
                    + prefix + "\" title=\"Tout pour ce module\"></td>");
            out.println("</tr>");
        }
        out.println("</tbody></table>");

        out.println("<div class=\"permission-module\">");
        out.println("<h4>Connexion</h4>");
        out.println("<div class=\"form-group checkbox-group\">");
        out.println("<input type=\"checkbox\" id=\"accesConnexion\" name=\"accesConnexion\""
                + (droits.isAccesConnexion() ? " checked" : "") + ">");
        out.println("<label for=\"accesConnexion\">Autoriser la connexion</label>");
        out.println("</div></div>");
    }

    private void printActions(PrintWriter out, String ctx, String submitLabel) {
        out.println("<div class=\"form-actions\">");
        out.println("<a href=\"" + escapeHtml(ctx + URL_APRES_POST) + "\" class=\"btn btn-secondary\">Annuler</a>");
        out.println("<button type=\"submit\" class=\"btn btn-success\" id=\"submitBtn\">"
                + escapeHtml(submitLabel) + "</button>");
        out.println("</div>");
    }

    private void field(PrintWriter out, String label, String name, String type,
                       String value, boolean required) {
        field(out, label, name, type, value, required, false);
    }

    private void field(PrintWriter out, String label, String name, String type,
                       String value, boolean required, boolean readonly) {
        out.println("<div class=\"form-group\">");
        out.println("<label>" + escapeHtml(label) + "</label>");
        out.println("<input type=\"" + type + "\" name=\"" + name + "\" value=\""
                + escapeHtml(safeStr(value)) + "\""
                + (required ? " required" : "")
                + (readonly ? " readonly" : "")
                + ">");
        out.println("</div>");
    }

    private void printStyles(PrintWriter out) {
        out.println("<style>");
        out.println(":root{--blue-deep:#0a1637;--bg-gentle:#f5f8fd;--white:#fff;--text-dark:#212529;--text-muted:#6c757d;--border-color:#e2e8f0;}");
        out.println("*{box-sizing:border-box;margin:0;padding:0;font-family:'Inter','Segoe UI',sans-serif;}");
        out.println("html,body{width:100%;min-height:100%;}");
        out.println("body{background:var(--bg-gentle);color:var(--text-dark);min-height:100vh;min-height:100dvh;padding:20px;display:flex;justify-content:center;align-items:flex-start;}");
        out.println(".container{max-width:none;width:100%;min-height:calc(100vh - 40px);min-height:calc(100dvh - 40px);background:var(--white);border-radius:20px;padding:20px 24px;box-shadow:0 4px 20px rgba(0,0,0,0.05);border:1px solid var(--border-color);}");
        out.println("h1{font-size:24px;font-weight:700;color:var(--blue-deep);margin-bottom:5px;text-align:center;}");
        out.println("h3{margin-top:28px;margin-bottom:14px;font-size:16px;color:var(--blue-deep);}");
        out.println(".subtitle{color:var(--text-muted);margin-bottom:12px;font-size:14px;text-align:center;}");
        out.println(".form-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px 16px;}");
        out.println(".form-group{display:flex;flex-direction:column;}");
        out.println(".form-group label{font-weight:500;margin-bottom:5px;font-size:13px;}");
        out.println(".form-group input,.form-group select{padding:10px 12px;border:1px solid var(--border-color);border-radius:8px;font-size:14px;}");
        out.println(".form-group input:focus,.form-group select:focus{outline:none;border-color:var(--blue-deep);}");
        out.println(".form-group input[readonly]{background:#f1f5f9;cursor:not-allowed;}");
        out.println(".field-hint{font-size:12px;color:var(--text-muted);margin-top:4px;}");
        out.println(".select-all-bar{display:flex;justify-content:space-between;align-items:center;padding:12px 16px;background:var(--bg-gentle);border-radius:10px;margin-bottom:15px;border:1px solid var(--border-color);flex-wrap:wrap;gap:8px;}");
        out.println(".select-all-bar label{display:flex;align-items:center;gap:8px;font-weight:600;color:var(--blue-deep);cursor:pointer;}");
        out.println(".select-all-hint{font-size:12px;color:var(--text-muted);}");
        out.println(".permissions-table{width:100%;border-collapse:collapse;}");
        out.println(".permissions-table th,.permissions-table td{padding:10px;border-bottom:1px solid var(--border-color);text-align:center;font-size:13px;}");
        out.println(".permissions-table th{background:var(--bg-gentle);font-weight:600;color:var(--blue-deep);}");
        out.println(".permissions-table td:first-child,.permissions-table th:first-child{text-align:left;font-weight:500;}");
        out.println(".permissions-table input[type=checkbox]{cursor:pointer;width:16px;height:16px;}");
        out.println(".permissions-table th label{display:inline-flex;align-items:center;gap:6px;cursor:pointer;justify-content:center;}");
        out.println(".permission-module{margin-top:20px;border:1px solid var(--border-color);border-radius:10px;padding:15px;}");
        out.println(".permission-module h4{margin-bottom:10px;color:var(--blue-deep);}");
        out.println(".form-group.checkbox-group{flex-direction:row;align-items:center;gap:10px;}");
        out.println(".form-actions{margin-top:24px;padding-top:18px;border-top:1px solid var(--border-color);display:flex;justify-content:center;align-items:center;gap:12px;}");
        out.println(".btn{padding:10px 24px;border:none;border-radius:8px;font-weight:600;cursor:pointer;text-decoration:none;font-size:14px;transition:background .15s;}");
        out.println(".btn-success{background:#28a745;color:var(--white);}");
        out.println(".btn-success:hover{background:#218838;}");
        out.println(".btn-success:disabled{background:#94d3a2;cursor:wait;}");
        out.println(".btn-secondary{background:#e2e8f0;color:var(--text-dark);}");
        out.println(".btn-secondary:hover{background:#cbd5e1;}");
        out.println("@media (max-width:900px){body{padding:12px}.container{min-height:calc(100vh - 24px);min-height:calc(100dvh - 24px);padding:16px}.form-grid{grid-template-columns:repeat(2,minmax(0,1fr));}.permissions-table{display:block;overflow-x:auto;white-space:nowrap;}}");
        out.println("@media (max-width:640px){body{padding:8px}.container{min-height:calc(100vh - 16px);min-height:calc(100dvh - 16px);border-radius:14px;padding:14px 12px}.form-grid{grid-template-columns:1fr;gap:10px}.form-actions{flex-direction:column-reverse}.form-actions .btn{width:100%;text-align:center}.subtitle,h1{padding:0 4px}}");
        out.println("</style>");
    }

    private void printScript(PrintWriter out, String ctx) {
        out.println("<script>");
        out.println("document.addEventListener('DOMContentLoaded', function () {");

        out.println("  fetch('" + escapeHtml(ctx + URL_HANDLER) + "', {");
        out.println("    method: 'GET',");
        out.println("    credentials: 'same-origin',");
        out.println("    headers: { 'Accept': 'application/json' }");
        out.println("  })");
        out.println("  .then(function(r){ return r.json(); })");
        out.println("  .then(function(d){");
        out.println("    var el = document.getElementById('submissionToken');");
        out.println("    if(el && d.submissionToken) el.value = d.submissionToken;");
        out.println("  })");
        out.println("  .catch(function(){});");

        out.println("  var selectAll = document.getElementById('selectAll');");
        out.println("  var permChecks = document.querySelectorAll('.perm-checkbox');");
        out.println("  var rowToggles = document.querySelectorAll('.row-toggle');");
        out.println("  var colToggles = document.querySelectorAll('.col-toggle');");
        out.println("  var connexion  = document.getElementById('accesConnexion');");
        out.println("  if (selectAll) selectAll.addEventListener('change', function () {");
        out.println("    var c = this.checked;");
        out.println("    permChecks.forEach(function(cb){ cb.checked = c; });");
        out.println("    rowToggles.forEach(function(t){ t.checked = c; });");
        out.println("    colToggles.forEach(function(t){ t.checked = c; });");
        out.println("    if (connexion) connexion.checked = c;");
        out.println("  });");
        out.println("  rowToggles.forEach(function(t){ t.addEventListener('change', function () {");
        out.println("    var p = this.dataset.prefix;");
        out.println("    document.querySelectorAll('.perm-' + p).forEach(function(cb){ cb.checked = this.checked; }.bind(this));");
        out.println("  }); });");
        out.println("  colToggles.forEach(function(t){ t.addEventListener('change', function () {");
        out.println("    var p = this.dataset.perm;");
        out.println("    document.querySelectorAll('.perm-' + p + '.perm-checkbox').forEach(function(cb){ cb.checked = this.checked; }.bind(this));");
        out.println("  }); });");

        out.println("  var form = document.getElementById('techForm');");
        out.println("  if (form) {");
        out.println("    var sent = false;");
        out.println("    form.addEventListener('submit', function (e) {");
        out.println("      if (sent) { e.preventDefault(); return; }");
        out.println("      var tokenEl = document.getElementById('submissionToken');");
        out.println("      if (!tokenEl || !tokenEl.value) {");
        out.println("        e.preventDefault();");
        out.println("        alert('Sécurité : jeton de soumission manquant. Rechargez la page.');");
        out.println("        return;");
        out.println("      }");
        out.println("      sent = true;");
        out.println("      var b = document.getElementById('submitBtn');");
        out.println("      if (b) { b.disabled = true; b.textContent = 'Enregistrement…'; }");
        out.println("    });");
        out.println("  }");
        out.println("});");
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

    private String safeStr(String s)  { return (s == null) ? "" : s; }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}