import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class UITechnicien extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(UITechnicien.class.getName());

    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final SecureRandom RNG = new SecureRandom();

    private static final String URL_HANDLER = "/admin/users";
    private static final String URL_LISTE   = "/ui-technicien";

    /** Valeur CSS de couleur acceptée (#hex, rgb(), hsl(), nom) : évite toute injection CSS. */
    private static final Pattern SAFE_CSS_COLOR = Pattern.compile("^[#a-zA-Z0-9(),.%\\s-]{1,64}$");

    private final UserService userService = new UserService();

    @Override
    public void init() throws ServletException {
        LOGGER.info("✅ UITechnicien initialisé");
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=" + encode("Session expirée"));
            return;
        }
        User currentUser = (User) session.getAttribute(SESS_USER);
        Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);

        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("techniciendossiers")) {
            response.sendRedirect(request.getContextPath() + "/login?error=" + encode("Accès refusé"));
            return;
        }

        String flashSuccess = Flash.consumeSuccess(session);
        String flashError   = Flash.consumeError(session);

        if (flashSuccess == null) flashSuccess = request.getParameter("success");
        if (flashError   == null) flashError   = request.getParameter("error");

        String search = request.getParameter("search");

        List<User> techniciens = userService.getAllUsers();
        if (techniciens == null) techniciens = new ArrayList<>();

        if (search != null && !search.trim().isEmpty()) {
            String s = search.trim().toLowerCase();
            List<User> filtered = new ArrayList<>();
            for (User u : techniciens) {
                if (u == null) continue;
                String nom    = safeStr(u.getNom()).toLowerCase();
                String prenom = safeStr(u.getPrenom()).toLowerCase();
                String email  = safeStr(u.getEmail()).toLowerCase();
                if (nom.contains(s) || prenom.contains(s) || email.contains(s)) {
                    filtered.add(u);
                }
            }
            techniciens = filtered;
        }

        String csrf = getOrCreateCsrfToken(session);

        ThemeDefined theme = resolveTheme(session, currentUser, currentAcces);
        LOGGER.fine("🎨 Thème résolu — primaire=" + theme.getPrimaire()
                + " | accent=" + theme.getAccent()
                + " | danger=" + theme.getDanger()
                + " | mode=" + theme.getMode());

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");

        try (PrintWriter out = response.getWriter()) {
            printPage(out, request, currentAcces, techniciens, search,
                      flashSuccess, flashError, csrf, theme);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        response.setHeader("Allow", "GET");
        response.setHeader("Cache-Control", "no-store");
        try (PrintWriter out = response.getWriter()) {
            out.write("{\"success\":false,"
                    + "\"error\":\"Méthode non autorisée. Utilisez /admin/users.\"}");
        }
    }

    // ============================================================
    //  Résolution du thème PAR UTILISATEUR (clé = email)
    // ============================================================
    private static ThemeDefined resolveTheme(HttpSession session, User user, Acces acces) {
        String userEmail = (user != null && user.getEmail() != null) ? user.getEmail().trim() : null;

        if (userEmail == null || userEmail.isBlank()) {
            return ThemeDefined.parDefaut();
        }

        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            return ThemeCache.charger(conn, userEmail);
        } catch (SQLException e) {
            LOGGER.log(Level.WARNING,
                    "🎨 Thème indisponible pour user=" + userEmail
                            + " → fallback par défaut", e);
            return ThemeDefined.parDefaut();
        }
    }

    // ============================================================
    //  RENDU HTML
    // ============================================================
    private void printPage(PrintWriter out, HttpServletRequest request, Acces currentAcces,
                           List<User> techniciens, String search,
                           String flashSuccess, String flashError, String csrfToken,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>Gestion des techniciens - DASIP</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");
        out.println("<div class=\"container\">");

        out.println("<div class=\"header-flex\">");
        out.println("<h1>👤 Gestion des techniciens</h1>");
        out.println("<a href=\"" + ctx + "/dashboard\" class=\"btn btn-primary\">Retour au Dashboard</a>");
        out.println("</div>");

        if (flashSuccess != null && !flashSuccess.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✓ "
                    + escapeHtml(flashSuccess) + "</div>");
        }
        if (flashError != null && !flashError.isBlank()) {
            out.println("<div class=\"alert alert-danger\" data-auto-hide=\"8000\">✗ "
                    + escapeHtml(flashError) + "</div>");
        }

        // ----- Barre de recherche SANS bouton, avec filtrage temps réel -----
        out.println("<div class=\"toolbar\">");
        out.println("<div class=\"search-box\">");
        out.println("<form class=\"search-form\" method=\"get\" action=\"" + ctx + URL_LISTE + "\""
                + " onsubmit=\"return false;\">");
        out.println("<input type=\"text\" id=\"searchInput\" name=\"search\" "
                + "placeholder=\"Rechercher par nom, prénom ou email...\" "
                + "autocomplete=\"off\" "
                + "value=\"" + escapeHtml(safeStr(search)) + "\">");
        out.println("<button type=\"button\" id=\"searchClear\" class=\"search-clear\" "
                + "title=\"Effacer\" aria-label=\"Effacer la recherche\""
                + (safeStr(search).isEmpty() ? " style=\"display:none;\"" : "")
                + ">✖</button>");
        out.println("</form>");
        out.println("</div>");
        if (currentAcces.hasCreate("techniciendossiers")) {
            out.println("<a href=\"" + ctx + "/formulaire-technicien?action=add\" "
                    + "class=\"btn btn-success\">+ Ajouter un technicien</a>");
        }
        out.println("</div>");

        out.println("<div class=\"table-container\">");
        out.println("<table id=\"techniciensTable\">");
        out.println("<thead><tr>");
        out.println("<th>ID</th><th>Nom</th><th>Prénom</th><th>Email</th>"
                + "<th>Poste</th><th>Secteur</th><th>Rôle</th><th>Actions</th>");
        out.println("</tr></thead>");
        out.println("<tbody id=\"techniciensBody\">");

        if (techniciens.isEmpty()) {
            out.println("<tr><td colspan=\"8\" class=\"empty-row\">Aucun technicien trouvé.</td></tr>");
        } else {
            for (User u : techniciens) {
                if (u == null) continue;
                String email = safeStr(u.getEmail());
                String emailEnc = URLEncoder.encode(email, StandardCharsets.UTF_8);

                String nom    = safeStr(u.getNom());
                String prenom = safeStr(u.getPrenom());
                String poste  = safeStr(u.getPoste());
                String secteur= safeStr(u.getSecteur());
                String role   = safeStr(u.getRole());

                out.println("<tr class=\"technicien-row\""
                        + " data-nom=\"" + escapeHtml(nom.toLowerCase()) + "\""
                        + " data-prenom=\"" + escapeHtml(prenom.toLowerCase()) + "\""
                        + " data-email=\"" + escapeHtml(email.toLowerCase()) + "\">");
                out.println("<td>" + u.getId() + "</td>");
                out.println("<td>" + escapeHtml(nom)     + "</td>");
                out.println("<td>" + escapeHtml(prenom)  + "</td>");
                out.println("<td>" + escapeHtml(email)   + "</td>");
                out.println("<td>" + escapeHtml(poste)   + "</td>");
                out.println("<td>" + escapeHtml(secteur) + "</td>");
                out.println("<td>" + escapeHtml(role)    + "</td>");
                out.println("<td class=\"actions\">");

                if (currentAcces.hasModify("techniciendossiers")) {
                    out.println("<a href=\"" + ctx + "/formulaire-technicien?action=edit&email="
                            + emailEnc + "\" class=\"btn btn-warning btn-sm\">✏️ Modifier</a>");
                }
                if (currentAcces.hasDelete("techniciendossiers")) {
                    out.println("<form method=\"post\" action=\"" + ctx + URL_HANDLER + "\" "
                            + "class=\"delete-form\" "
                            + "style=\"display:inline;\" "
                            + "onsubmit=\"return confirm('Supprimer définitivement ce technicien ?');\">");
                    out.println("<input type=\"hidden\" name=\"action\" value=\"delete\">");
                    out.println("<input type=\"hidden\" name=\"email\" value=\"" + escapeHtml(email) + "\">");
                    out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + escapeHtml(csrfToken) + "\">");
                    out.println("<input type=\"hidden\" name=\"submissionToken\" class=\"submissionToken\" value=\"\">");
                    out.println("<button type=\"submit\" class=\"btn btn-danger btn-sm\">🗑️ Supprimer</button>");
                    out.println("</form>");
                }
                out.println("</td>");
                out.println("</tr>");
            }
        }

        out.println("</tbody>");
        out.println("</table>");

        // Ligne affichée quand le filtre client ne trouve rien
        out.println("<div id=\"noResult\" class=\"empty-row\" style=\"display:none;\">"
                + "Aucun technicien ne correspond à votre recherche.</div>");

        out.println("</div>");

        out.println("</div>");

        out.println("<script>");
        out.println("(function(){");
        out.println("  'use strict';");
        out.println("  var CTX = " + jsonString(ctx) + ";");
        out.println("  var TOKEN_URL = CTX + " + jsonString(URL_HANDLER) + ";");

        // ---------- Recherche temps réel ----------
        out.println("  var input   = document.getElementById('searchInput');");
        out.println("  var clearBtn= document.getElementById('searchClear');");
        out.println("  var tbody   = document.getElementById('techniciensBody');");
        out.println("  var noResult= document.getElementById('noResult');");
        out.println("  var rows    = Array.prototype.slice.call(");
        out.println("    document.querySelectorAll('#techniciensBody .technicien-row'));");
        out.println("  var emptyInitial = document.querySelector('#techniciensBody .empty-row');");

        out.println("  function normaliser(s){");
        out.println("    if (s == null) return '';");
        out.println("    return String(s).toLowerCase()");
        out.println("      .normalize('NFD').replace(/[\\u0300-\\u036f]/g,'');");
        out.println("  }");

        out.println("  function filtrer(){");
        out.println("    var q = normaliser(input.value).trim();");
        out.println("    var visibles = 0;");
        out.println("    rows.forEach(function(tr){");
        out.println("      var cible = normaliser(");
        out.println("        (tr.getAttribute('data-nom')||'') + ' ' +");
        out.println("        (tr.getAttribute('data-prenom')||'') + ' ' +");
        out.println("        (tr.getAttribute('data-email')||'')");
        out.println("      );");
        out.println("      var ok = (q === '') || (cible.indexOf(q) !== -1);");
        out.println("      tr.style.display = ok ? '' : 'none';");
        out.println("      if (ok) visibles++;");
        out.println("    });");

        out.println("    if (emptyInitial) emptyInitial.style.display = (rows.length === 0) ? '' : 'none';");
        out.println("    if (noResult) {");
        out.println("      noResult.style.display = (rows.length > 0 && visibles === 0) ? '' : 'none';");
        out.println("    }");
        out.println("    if (clearBtn) {");
        out.println("      clearBtn.style.display = (input.value.length > 0) ? '' : 'none';");
        out.println("    }");
        out.println("  }");

        out.println("  if (input) {");
        out.println("    input.addEventListener('input', filtrer);");
        out.println("    input.addEventListener('search', filtrer);");
        out.println("    // Filtrage immédiat si la page est ouverte avec ?search=...");
        out.println("    if (input.value) filtrer();");
        out.println("  }");

        out.println("  if (clearBtn) {");
        out.println("    clearBtn.addEventListener('click', function(){");
        out.println("      input.value = '';");
        out.println("      filtrer();");
        out.println("      input.focus();");
        out.println("    });");
        out.println("  }");

        // ---------- Jeton de soumission pour suppression ----------
        out.println("  function fetchSubmissionToken(){");
        out.println("    return fetch(TOKEN_URL, {");
        out.println("      method: 'GET',");
        out.println("      credentials: 'same-origin',");
        out.println("      headers: { 'Accept': 'application/json' }");
        out.println("    })");
        out.println("    .then(function(r){");
        out.println("      if(!r.ok) throw new Error('HTTP ' + r.status);");
        out.println("      return r.json();");
        out.println("    })");
        out.println("    .then(function(d){ return d.submissionToken || ''; })");
        out.println("    .catch(function(){ return ''; });");
        out.println("  }");

        out.println("  document.querySelectorAll('form.delete-form').forEach(function(form){");
        out.println("    form.addEventListener('submit', function(e){");
        out.println("      var hidden = form.querySelector('.submissionToken');");
        out.println("      if (hidden && hidden.value) return;");
        out.println("      e.preventDefault();");
        out.println("      var btn = form.querySelector('button[type=submit]');");
        out.println("      if (btn) { btn.disabled = true; btn.textContent = 'Préparation…'; }");
        out.println("      fetchSubmissionToken().then(function(token){");
        out.println("        if (!token) {");
        out.println("          if (btn) { btn.disabled = false; btn.textContent = '🗑️ Supprimer'; }");
        out.println("          alert('Impossible d\\'obtenir le jeton de sécurité. Rechargez la page.');");
        out.println("          return;");
        out.println("        }");
        out.println("        hidden.value = token;");
        out.println("        form.submit();");
        out.println("      });");
        out.println("    });");
        out.println("  });");

        // ---------- Auto-hide des alertes ----------
        out.println("  document.querySelectorAll('[data-auto-hide]').forEach(function(el){");
        out.println("    var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;");
        out.println("    setTimeout(function(){");
        out.println("      el.style.transition = 'opacity 0.5s ease';");
        out.println("      el.style.opacity = '0';");
        out.println("      setTimeout(function(){ el.style.display = 'none'; }, 500);");
        out.println("    }, delay);");
        out.println("  });");
        out.println("})();");
        out.println("</script>");

        out.println("</body>");
        out.println("</html>");
    }

    // ============================================================
    //  STYLES — 100 % pilotés par le thème
    // ============================================================
    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println(theme.toCss());

        out.println(":root{");
        out.print(buildAliasVars(theme));
        out.println("}");

        out.println("*{box-sizing:border-box;margin:0;padding:0;font-family:'Inter','Segoe UI',sans-serif;}");
        out.println("body{background-color:var(--bg);color:var(--text);min-height:100vh;padding:15px;}");
        out.println(".container{width:100%;max-width:100%;margin:0;padding:0 10px;}");
        out.println("h1{font-size:clamp(20px,4vw,24px);font-weight:700;color:var(--c-primary-hover);}");
        out.println(".header-flex{display:flex;justify-content:space-between;align-items:center;margin-bottom:20px;flex-wrap:wrap;gap:12px;}");
        out.println(".toolbar{display:flex;justify-content:space-between;align-items:center;margin-bottom:20px;flex-wrap:wrap;gap:12px;}");
        out.println(".search-box{width:100%;max-width:450px;}");
        out.println(".search-form{display:flex;gap:8px;width:100%;position:relative;}");
        out.println(".search-box input{flex:1;padding:10px 40px 10px 14px;border:1px solid var(--border);border-radius:var(--radius);font-size:14px;background:var(--card);outline:none;color:var(--text);}");
        out.println(".search-box input::placeholder{color:var(--muted);}");
        out.println(".search-box input:focus{border-color:var(--c-primary);box-shadow:0 0 0 3px color-mix(in srgb, var(--c-primary) 20%, transparent);}");
        out.println(".search-clear{position:absolute;right:6px;top:50%;transform:translateY(-50%);width:30px;height:30px;border:none;border-radius:50%;background:transparent;color:var(--muted);cursor:pointer;font-size:14px;display:inline-flex;align-items:center;justify-content:center;}");
        out.println(".search-clear:hover{background:color-mix(in srgb, var(--c-primary) 15%, transparent);color:var(--c-primary);}");

        out.println(".btn{padding:10px 16px;border:none;border-radius:var(--radius);cursor:pointer;font-weight:600;text-decoration:none;display:inline-flex;align-items:center;justify-content:center;gap:6px;font-size:14px;transition:background .2s;white-space:nowrap;color:var(--color-text-on-primary);}");
        out.println(".btn-sm{padding:6px 12px;font-size:13px;}");
        out.println(".btn-primary{background-color:var(--c-primary);}");
        out.println(".btn-primary:hover{background-color:var(--c-primary-hover);}");
        out.println(".btn-success{background-color:var(--c-success);}");
        out.println(".btn-success:hover{background-color:var(--c-success-hover);}");
        out.println(".btn-danger{background-color:var(--c-error);}");
        out.println(".btn-danger:hover{background-color:var(--c-error-hover);}");
        out.println(".btn-danger:disabled{background-color:var(--c-error-soft);cursor:wait;}");
        out.println(".btn-warning{background-color:var(--c-accent-soft);color:var(--text);border:1px solid var(--c-accent);}");
        out.println(".btn-warning:hover{background-color:var(--c-accent);}");

        out.println(".table-container{background:var(--card);border-radius:12px;box-shadow:var(--shadow);border:1px solid var(--border);overflow:hidden;width:100%;}");
        out.println("table{width:100%;border-collapse:collapse;text-align:left;}");
        out.println("th{background-color:var(--c-primary);color:var(--color-text-on-primary);padding:14px 16px;font-weight:600;font-size:14px;}");
        out.println("td{padding:14px 16px;border-bottom:1px solid var(--border);font-size:14px;}");
        out.println("tr:last-child td{border-bottom:none;}");
        out.println("tbody tr:hover{background-color:var(--color-surface-hover);}");
        out.println(".empty-row{text-align:center;padding:30px;color:var(--muted);}");
        out.println(".actions{display:flex;gap:8px;align-items:center;}");

        out.println(".alert{padding:12px 16px;border-radius:var(--radius);margin-bottom:20px;font-size:14px;font-weight:500;transition:opacity 0.5s ease;border:1px solid;}");
        out.println(".alert-success{background-color:var(--color-alert-success-bg);color:var(--color-alert-success-text);border-color:var(--color-alert-success-border);}");
        out.println(".alert-danger{background-color:var(--color-alert-error-bg);color:var(--color-alert-error-text);border-color:var(--color-alert-error-border);}");

        out.println("@media (max-width:992px){");
        out.println("  body{padding:10px;}");
        out.println("  .toolbar{flex-direction:column;align-items:stretch;}");
        out.println("  .search-box{max-width:100%;}");
        out.println("  table,thead,tbody,th,td,tr{display:block;}");
        out.println("  thead tr{position:absolute;top:-9999px;left:-9999px;}");
        out.println("  tr{background:var(--card);border:1px solid var(--border);border-radius:10px;margin-bottom:12px;box-shadow:0 2px 5px var(--color-shadow);padding:10px;}");
        out.println("  td{border:none;border-bottom:1px solid var(--border);position:relative;padding:10px 12px 10px 45%;text-align:right;}");
        out.println("  td:last-child{border-bottom:none;display:flex;justify-content:flex-end;}");
        out.println("  td::before{position:absolute;left:12px;width:40%;padding-right:10px;white-space:nowrap;text-align:left;font-weight:600;color:var(--muted);}");
        out.println("  td:nth-of-type(1)::before{content:\"ID\";}");
        out.println("  td:nth-of-type(2)::before{content:\"Nom\";}");
        out.println("  td:nth-of-type(3)::before{content:\"Prénom\";}");
        out.println("  td:nth-of-type(4)::before{content:\"Email\";}");
        out.println("  td:nth-of-type(5)::before{content:\"Poste\";}");
        out.println("  td:nth-of-type(6)::before{content:\"Secteur\";}");
        out.println("  td:nth-of-type(7)::before{content:\"Rôle\";}");
        out.println("  td:nth-of-type(8)::before{content:\"Actions\";}");
        out.println("}");

        out.println("</style>");
    }

    private static String buildAliasVars(ThemeDefined t) {
        StringBuilder sb = new StringBuilder(1024);

        sb.append("  --bg: var(--color-background-alt);\n");
        sb.append("  --card: var(--color-surface);\n");
        sb.append("  --text: var(--color-text-primary);\n");
        sb.append("  --muted: var(--color-text-secondary);\n");
        sb.append("  --border: var(--color-border);\n");
        sb.append("  --shadow: 0 4px 15px var(--color-shadow);\n");
        sb.append("  --radius: 8px;\n");

        sb.append("  --c-primary: var(--color-primary);\n");
        sb.append("  --c-primary-hover: var(--color-primary-hover);\n");
        sb.append("  --c-accent: var(--color-accent);\n");
        sb.append("  --c-error: var(--color-error);\n");

        String success = getColor(t, "success");
        sb.append("  --c-success: ").append(success != null ? success : "var(--color-primary)").append(";\n");

        sb.append("  --c-success-hover: color-mix(in srgb, var(--c-success) 78%, var(--color-text-primary));\n");
        sb.append("  --c-error-hover: color-mix(in srgb, var(--c-error) 78%, var(--color-text-primary));\n");
        sb.append("  --c-error-soft: color-mix(in srgb, var(--c-error) 45%, var(--color-surface));\n");
        sb.append("  --c-accent-soft: color-mix(in srgb, var(--c-accent) 20%, var(--color-surface));\n");
        return sb.toString();
    }

    private static String getColor(ThemeDefined t, String key) {
        try {
            String v = t.get(key);
            if (v == null) return null;
            v = v.trim();
            return (!v.isEmpty() && SAFE_CSS_COLOR.matcher(v).matches()) ? v : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ============================================================
    //  HELPERS
    // ============================================================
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

    private String safeStr(String s) {
        return (s == null) ? "" : s;
    }

    private String escapeHtml(String s) {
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
}