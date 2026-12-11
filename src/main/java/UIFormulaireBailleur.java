import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class UIFormulaireBailleur extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIFormulaireBailleur.class.getName());

    private static final String MODULE     = "bailleurs";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";

    private final BailleurData bailleurData = BailleurData.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UIFormulaireBailleur.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                response.sendRedirect(request.getContextPath()
                        + "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
            if (currentUser == null || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                response.sendRedirect(request.getContextPath()
                        + "/?error=" + encode("Accès refusé"));
                return;
            }

            String action = trimOrEmpty(request.getParameter("action"));
            boolean modeEdition = "edit".equalsIgnoreCase(action);
            String sigleParam  = trimOrEmpty(request.getParameter("sigle"));

            Bailleurs bailleur = new Bailleurs();

            if (modeEdition) {
                if (!currentAcces.hasModify(MODULE)) {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-bailleurs?error=" + encode("Accès refusé"));
                    return;
                }
                if (sigleParam.isEmpty()) {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-bailleurs?error=" + encode("Sigle manquant"));
                    return;
                }
                Optional<Bailleurs> opt = bailleurData.rechercherParSigle(sigleParam);
                if (opt.isEmpty()) {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-bailleurs?error=" + encode("Bailleur introuvable"));
                    return;
                }
                bailleur = opt.get();
            } else {
                if (!currentAcces.hasCreate(MODULE)) {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-bailleurs?error=" + encode("Accès refusé"));
                    return;
                }
            }

            ThemeDefined theme = resolveTheme(currentUser);

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, modeEdition, sigleParam, bailleur, theme);
            }

            LOGGER.info("UIFormulaireBailleur.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UIFormulaireBailleur.doGet() ERREUR", t);
            afficherErreurHtml(response, t);
        }
    }

     private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser,
                           boolean modeEdition, String sigleOrigine,
                           Bailleurs bailleur,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        String titre = modeEdition ? "Modifier un bailleur" : "Ajouter un bailleur";
        String actionUrl = esc(ctx) + "/api/bailleurs";
        String retourUrl = esc(ctx) + "/ui-bailleurs";

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP - " + esc(titre) + "</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        out.println("<div class=\"section form-section\">");
        out.println("<div class=\"section-header\">");
        out.println("<h2>💼 " + esc(titre) + "</h2>");
        out.println("<a href=\"" + retourUrl + "\" class=\"btn-back\">← Retour à la liste</a>");
        out.println("</div>");

        out.println("<div class=\"section-body form-body\">");

        out.println("<form id=\"bailleurForm\" class=\"bailleur-form\" novalidate>");

        // Nom
        out.println("<div class=\"form-group\">");
        out.println("<label for=\"nomBailleur\">Nom du bailleur <span class=\"required\">*</span></label>");
        out.println("<input type=\"text\" id=\"nomBailleur\" name=\"nomBailleur\" maxlength=\"200\" "
                + "value=\"" + esc(safe(bailleur.getNomBailleur(), "")) + "\" required>");
        out.println("</div>");

        // Sigle
        out.println("<div class=\"form-group\">");
        out.println("<label for=\"sigleBailleur\">Sigle <span class=\"required\">*</span></label>");
        out.println("<input type=\"text\" id=\"sigleBailleur\" name=\"sigleBailleur\" maxlength=\"20\" "
                + "value=\"" + esc(safe(bailleur.getSigleBailleur(), "")) + "\" required>");
        out.println("</div>");

        // Type (local/externe)
        out.println("<div class=\"form-group\">");
        out.println("<label>Type</label>");
        out.println("<div class=\"radio-row\">");
        out.println("<label class=\"radio-label\">"
                + "<input type=\"radio\" name=\"type\" value=\"LOCAL\" "
                + (bailleur.isLocal() ? "checked" : "") + "> Local</label>");
        out.println("<label class=\"radio-label\">"
                + "<input type=\"radio\" name=\"type\" value=\"EXTERNE\" "
                + (!bailleur.isLocal() ? "checked" : "") + "> Externe</label>");
        out.println("</div></div>");

        // Pays d'origine
        out.println("<div class=\"form-group\">");
        out.println("<label for=\"paysOrigine\">Pays d'origine <span class=\"required\">*</span></label>");
        out.println("<input type=\"text\" id=\"paysOrigine\" name=\"paysOrigine\" maxlength=\"100\" "
                + "value=\"" + esc(safe(bailleur.getPaysOrigine(), "")) + "\" required>");
        out.println("</div>");

        out.println("<div id=\"formError\" class=\"form-error\" style=\"display:none;\"></div>");

        out.println("<div class=\"form-actions\">");
        out.println("<a href=\"" + retourUrl + "\" class=\"btn btn-ghost\">Annuler</a>");
        out.println("<button type=\"submit\" class=\"btn btn-primary\" id=\"btnSubmit\">"
                + (modeEdition ? "💾 Enregistrer" : "➕ Créer") + "</button>");
        out.println("</div>");

        out.println("</form>");
        out.println("</div>"); // section-body
        out.println("</div>"); // section

        out.println("</div>"); // app-container

        out.println("<script>");
        out.println("(function(){");
        out.println("  var form = document.getElementById('bailleurForm');");
        out.println("  var errBox = document.getElementById('formError');");
        out.println("  var btn = document.getElementById('btnSubmit');");
        out.println("  var modeEdition = " + modeEdition + ";");
        out.println("  var ancienSigle = " + gsonString(sigleOrigine) + ";");
        out.println("  var retourUrl = " + gsonString(ctx + "/ui-bailleurs") + ";");
        out.println("  var apiUrl = " + gsonString(actionUrl) + ";");
        out.println("  var submitting = false;");
        out.println("  var defaultBtnLabel = modeEdition ? '💾 Enregistrer' : '➕ Créer';");

        out.println("  function resetSubmitState(){");
        out.println("    submitting = false;");
        out.println("    btn.disabled = false;");
        out.println("    btn.textContent = defaultBtnLabel;");
        out.println("  }");

        out.println("  function showError(msg){");
        out.println("    errBox.textContent = msg;");
        out.println("    errBox.style.display = 'block';");
        out.println("  }");

        // Retire le focus clavier de tous les champs (évite le clic "dehors")
        out.println("  function blurAll(){");
        out.println("    try {");
        out.println("      if (document.activeElement && document.activeElement.blur) {");
        out.println("        document.activeElement.blur();");
        out.println("      }");
        out.println("      form.querySelectorAll('input, select, textarea, button').forEach(function(el){");
        out.println("        el.blur();");
        out.println("      });");
        out.println("    } catch (e) {}");
        out.println("  }");

        // Ferme le formulaire : blur, désactivation, redirection
        out.println("  function fermerFormulaire(message){");
        out.println("    blurAll();");
        out.println("    form.querySelectorAll('input, select, textarea, button, a').forEach(function(el){");
        out.println("      el.setAttribute('disabled', 'disabled');");
        out.println("      el.setAttribute('tabindex', '-1');");
        out.println("    });");
        out.println("    window.location.replace(retourUrl + '?success=' + encodeURIComponent(message));");
        out.println("  }");

        // Retour arrière : réinitialiser l'état
        out.println("  window.addEventListener('pageshow', function(ev){");
        out.println("    if (ev.persisted) {");
        out.println("      resetSubmitState();");
        out.println("    }");
        out.println("  });");

        out.println("  form.addEventListener('submit', function(e){");
        out.println("    e.preventDefault();");
        out.println("    if (submitting) return;");
        out.println("    errBox.style.display = 'none';");

        out.println("    var nom = document.getElementById('nomBailleur').value.trim();");
        out.println("    var sigle = document.getElementById('sigleBailleur').value.trim();");
        out.println("    var pays = document.getElementById('paysOrigine').value.trim();");
        out.println("    var typeInput = form.querySelector('input[name=\"type\"]:checked');");
        out.println("    var type = typeInput ? typeInput.value : 'EXTERNE';");

        out.println("    if (!nom || !sigle || !pays) {");
        out.println("      showError('Tous les champs obligatoires doivent être remplis.');");
        out.println("      return;");
        out.println("    }");

        out.println("    submitting = true;");
        out.println("    btn.disabled = true;");
        out.println("    btn.textContent = '⏳ Enregistrement...';");

        // Retire immédiatement le focus clavier
        out.println("    blurAll();");

        out.println("    var payload = {");
        out.println("      nomBailleur: nom,");
        out.println("      sigleBailleur: sigle,");
        out.println("      local: (type === 'LOCAL'),");
        out.println("      typeBailleur: type,");
        out.println("      paysOrigine: pays");
        out.println("    };");

        out.println("    var url = apiUrl;");
        out.println("    var method = 'POST';");
        out.println("    if (modeEdition) {");
        out.println("      method = 'PUT';");
        out.println("      url += '?ancienSigle=' + encodeURIComponent(ancienSigle);");
        out.println("    }");

        out.println("    fetch(url, {");
        out.println("      method: method,");
        out.println("      headers: { 'Content-Type': 'application/json' },");
        out.println("      body: JSON.stringify(payload)");
        out.println("    })");
        out.println("    .then(function(r){ return r.json().then(function(j){ return {ok:r.ok, data:j}; }); })");
        out.println("    .then(function(res){");
        out.println("      if (res.ok && res.data && res.data.succes) {");
        out.println("        var msg = modeEdition ? 'Bailleur modifié avec succès.' : 'Bailleur créé avec succès.';");
        out.println("        fermerFormulaire(msg);");
        out.println("      } else {");
        out.println("        var msg = (res.data && res.data.message) ? res.data.message : 'Erreur lors de l\\'enregistrement.';");
        out.println("        showError(msg);");
        out.println("        resetSubmitState();");
        out.println("      }");
        out.println("    })");
        out.println("    .catch(function(err){");
        out.println("      showError('Erreur réseau : ' + err.message);");
        out.println("      resetSubmitState();");
        out.println("    });");
        out.println("  });");

        // Fermeture rapide au clavier
        out.println("  document.addEventListener('keydown', function(ev){");
        out.println("    if (ev.key === 'Escape' && !submitting) {");
        out.println("      window.location.href = retourUrl;");
        out.println("    }");
        out.println("  });");
        out.println("})();");
        out.println("</script>");

        out.println("</body>");
        out.println("</html>");
    }   

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");
        out.println(".app-container{display:flex;flex-direction:column;min-height:100vh;width:100%;padding:20px 16px;gap:8px;max-width:820px;margin:0 auto;}");
        out.println(".section{display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:10px 18px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;}");
        out.println(".section-header h2{font-size:15px;font-weight:700;}");
        out.println(".btn-back{color:var(--text-on-primary);text-decoration:none;font-size:12px;font-weight:600;opacity:.9;}");
        out.println(".btn-back:hover{opacity:1;text-decoration:underline;}");
        out.println(".section-body{padding:20px 18px;}");
        out.println(".bailleur-form{display:flex;flex-direction:column;gap:16px;}");
        out.println(".form-group{display:flex;flex-direction:column;gap:6px;}");
        out.println(".form-group label{font-size:12px;font-weight:700;color:var(--text);}");
        out.println(".required{color:var(--error);}");
        out.println(".form-group input[type=text]{padding:10px 12px;border:1.5px solid var(--border);border-radius:8px;font-size:13px;font-family:inherit;background:var(--bg);color:var(--text);transition:all .15s ease;}");
        out.println(".form-group input[type=text]:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
        out.println(".radio-row{display:flex;gap:16px;flex-wrap:wrap;}");
        out.println(".radio-label{display:inline-flex;align-items:center;gap:6px;font-size:12.5px;font-weight:600;cursor:pointer;padding:8px 12px;border:1.5px solid var(--border);border-radius:8px;background:var(--bg);transition:all .15s ease;}");
        out.println(".radio-label:hover{border-color:var(--primaire);background:var(--primaire-leger);}");
        out.println(".radio-label input[type=radio]{cursor:pointer;accent-color:var(--primaire);}");
        out.println(".form-actions{display:flex;justify-content:flex-end;gap:10px;padding-top:8px;border-top:1px solid var(--border);margin-top:8px;}");
        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:10px 18px;border-radius:9px;font-size:12.5px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre);}");
        out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);}");
        out.println(".btn-primary:disabled{opacity:.6;cursor:not-allowed;}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);}");
        out.println(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);}");
        out.println(".form-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);padding:10px 14px;border-radius:8px;font-size:12.5px;font-weight:600;}");
        out.println("@media(max-width:600px){.app-container{padding:12px;}.section-body{padding:16px 14px;}.form-actions{flex-direction:column-reverse;}.form-actions .btn{width:100%;justify-content:center;}}");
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
        sb.append("  --primaire-leger:").append(dark ? ThemeConfig.assombrir(primary, 0.70) : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");
        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");
        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");
        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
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
            LOGGER.log(Level.FINE, "Thème indisponible, thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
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
        } catch (Exception ignored) { }
    }

    private String trimOrEmpty(String s) { return s == null ? "" : s.trim(); }
    private String safe(String s, String def) { return (s == null || s.isBlank()) ? def : s; }
    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
    private String gsonString(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}