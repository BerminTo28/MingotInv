import java.io.PrintWriter;

public final class LoginView {

    private LoginView() {}

    public static void render(PrintWriter out, String contextPath,
                              String errorMessage, String successMessage) {

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, viewport-fit=cover\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<meta name=\"theme-color\" content=\"#002454\">");
        out.println("<title>DGB | Connexion au portail</title>");
        FaviconLinks.print(out, contextPath);
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=Newsreader:wght@500;600;700&display=swap\" rel=\"stylesheet\">");
        LoginStyles.print(out);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"page-shell\">");
        out.println("<main class=\"auth-layout\">");
        printWelcomePanel(out);
        printLoginCard(out, contextPath, errorMessage, successMessage);
        out.println("</main>");
        printFooter(out);
        out.println("</div>");

        printScript(out);

        out.println("</body>");
        out.println("</html>");
    }

    private static void printInstitutionHeading(PrintWriter out) {
        out.println("<header class=\"institution-heading\">");
        out.println("    <img src=\"https://budget.gouv.ht/themes/dgb/assets/images/logo-dgb.webp\" alt=\"\">");
        out.println("    <span class=\"brand-copy\">");
        out.println("      <span class=\"brand-country\">RÉPUBLIQUE D’HAÏTI</span>");
        out.println("      <span class=\"brand-ministry\">Ministère de l’Économie et des Finances</span>");
        out.println("      <span class=\"brand-direction\">Direction Générale du Budget</span>");
        out.println("      <span class=\"brand-direction\">Direction d’Analyse et de Suivi des Investissements Publics</span>");
        out.println("      <span class=\"brand-direction\">(DASIP)</span>");
        out.println("    </span>");
        out.println("</header>");
    }

    private static void printWelcomePanel(PrintWriter out) {
        out.println("<section class=\"welcome-panel\" aria-labelledby=\"welcome-title\">");
        out.println("  <div class=\"welcome-content\">");
        out.println("    <p class=\"eyebrow\"><span class=\"status-dot\" aria-hidden=\"true\"></span> DIRECTION GÉNÉRALE DU BUDGET</p>");
        out.println("    <h1 id=\"welcome-title\">Vers un suivi structuré<br><span>et efficace des Investissements Publics</span></h1>");
        out.println("    <p class=\"welcome-description\">Accédez à votre espace de suivi et d’analyse des investissements publics de la République d’Haïti.</p>");
        out.println("  </div>");
        out.println("  <div class=\"welcome-bottom\">");
        out.println("    <span class=\"welcome-rule\" aria-hidden=\"true\"></span>");
        out.println("    <p><strong>DASIP</strong><br>Direction d’Analyse et de Suivi des Investissements Publics</p>");
        out.println("  </div>");
        out.println("</section>");
    }

    private static void printLoginCard(PrintWriter out, String contextPath,
                                       String errorMessage, String successMessage) {
        out.println("<section class=\"login-panel\" aria-labelledby=\"login-title\">");
        printInstitutionHeading(out);
        out.println("  <div class=\"login-heading\">");
        out.println("    <p class=\"eyebrow login-eyebrow\">ESPACE SÉCURISÉ</p>");
        out.println("    <h2 id=\"login-title\">Bienvenue</h2>");
        out.println("    <p class=\"login-intro\">Connectez-vous à votre compte pour accéder au portail.</p>");
        out.println("  </div>");

        out.println("<form action=\"" + contextPath + "/login\" method=\"POST\" "
                + "autocomplete=\"off\" id=\"loginForm\" novalidate>");

        if (successMessage != null && !successMessage.isEmpty()) {
            out.println("<div class=\"success-message\" role=\"status\">"
                    + escapeHtml(successMessage) + "</div>");
        }

        if (errorMessage != null && !errorMessage.isEmpty()) {
            out.println("<div class=\"error-message\" role=\"alert\">"
                    + escapeHtml(errorMessage) + "</div>");
        }

        out.println("<div class=\"input-container\">");
        out.println("  <label class=\"input-label\" for=\"emailField\">Adresse courriel</label>");
        out.println("  <div class=\"input-wrapper\">");
        out.println("    <input type=\"email\" id=\"emailField\" name=\"email\" "
                + "class=\"input-field\" placeholder=\"Saisissez votre adresse courriel\" "
                + "required inputmode=\"email\" "
                + "autocomplete=\"off\" autocorrect=\"off\" autocapitalize=\"off\" spellcheck=\"false\">");
        out.println("  </div>");
        out.println("</div>");

        out.println("<div class=\"input-container\">");
        out.println("  <label class=\"input-label\" for=\"passwordField\">Mot de passe</label>");
        out.println("  <div class=\"input-wrapper password-wrapper\">");
        out.println("    <input type=\"password\" id=\"passwordField\" name=\"password\" "
                + "class=\"input-field\" placeholder=\"Saisissez votre mot de passe\" "
                + "required autocomplete=\"off\" autocorrect=\"off\" autocapitalize=\"off\" spellcheck=\"false\">");
        out.println("    <button type=\"button\" id=\"togglePasswordBtn\" "
                + "class=\"toggle-password-btn\" aria-label=\"Afficher ou masquer le mot de passe\">");
        out.println("      <svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z\"/><circle cx=\"12\" cy=\"12\" r=\"3\"/></svg>");
        out.println("    </button>");
        out.println("  </div>");
        out.println("</div>");

        out.println("<div class=\"btn-container\">");
        out.println("  <button type=\"submit\" class=\"login-button\" id=\"submitBtn\">");
        out.println("    <span>Se connecter</span><span class=\"button-arrow\" aria-hidden=\"true\">→</span>");
        out.println("  </button>");
        out.println("</div>");

        out.println("<div class=\"form-meta\">");
        out.println("  <a href=\"" + contextPath + "/forgot-password\" class=\"forgot-password-link\">Mot de passe oublié ?</a>");
        out.println("</div>");
        out.println("</form>");
        out.println("<p class=\"security-note\"><span aria-hidden=\"true\">●</span> Accès réservé aux utilisateurs autorisés.</p>");
        out.println("<a href=\"https://budget.gouv.ht\" class=\"login-button budget-link\" "
                + "target=\"_blank\" rel=\"noopener noreferrer\">");
        out.println("  <span>Visiter le site de la Direction Générale du Budget</span>");
        out.println("</a>");
        out.println("</section>");
    }

    private static void printFooter(PrintWriter out) {
        out.println("<footer class=\"site-footer\">");
        out.println("  <span>© Ministère de l’Économie et des Finances<br>Direction Générale du Budget</span>");
        out.println("</footer>");
    }

    private static void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("(function(){");
        out.println("  'use strict';");
        out.println("  var passwordField = document.getElementById('passwordField');");
        out.println("  var togglePasswordBtn = document.getElementById('togglePasswordBtn');");
        out.println("  if(togglePasswordBtn && passwordField){");
        out.println("    togglePasswordBtn.addEventListener('click', function(){");
        out.println("      passwordField.type = passwordField.type === 'password' ? 'text' : 'password';");
        out.println("      togglePasswordBtn.setAttribute('aria-pressed', passwordField.type === 'text' ? 'true' : 'false');");
        out.println("      passwordField.focus();");
        out.println("    });");
        out.println("  }");
        out.println("  var form = document.getElementById('loginForm');");
        out.println("  var submitBtn = document.getElementById('submitBtn');");
        out.println("  if(form){");
        out.println("    var sending = false;");
        out.println("    form.addEventListener('submit', function(e){");
        out.println("      var email = document.getElementById('emailField');");
        out.println("      var password = document.getElementById('passwordField');");
        out.println("      if(!email || !email.value.trim() || !password || !password.value){");
        out.println("        e.preventDefault();");
        out.println("        alert('Adresse courriel et mot de passe obligatoires.');");
        out.println("        return;");
        out.println("      }");
        out.println("      if(sending){ e.preventDefault(); return; }");
        out.println("      sending = true;");
        out.println("      if(submitBtn){ submitBtn.disabled = true; submitBtn.querySelector('span').textContent = 'Connexion…'; }");
        out.println("    });");
        out.println("  }");
        out.println("})();");
        out.println("</script>");
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}