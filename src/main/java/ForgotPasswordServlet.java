import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class ForgotPasswordServlet extends HttpServlet {

    private final PasswordResetService resetService = new PasswordResetService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        renderPage(request, response, null, null);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String email = request.getParameter("email");
        if (email == null || email.isBlank()) {
            renderPage(request, response, null, "Email obligatoire");
            return;
        }

        String token = resetService.genererToken(email.trim());

        // ⚠️ Message générique : ne révèle pas si l'email existe ou non.
        String message = "Si cette adresse existe, un lien de réinitialisation a été généré.";
        String resetLink = null;

        if (token != null) {
            resetLink = request.getScheme() + "://"
                    + request.getServerName()
                    + (request.getServerPort() != 80 && request.getServerPort() != 443
                        ? ":" + request.getServerPort() : "")
                    + request.getContextPath()
                    + "/reset-password?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        }

        renderPage(request, response, new Object[]{message, resetLink}, null);
    }

    private void renderPage(HttpServletRequest request, HttpServletResponse response,
                            Object[] successData, String error) throws IOException {

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        try (PrintWriter out = response.getWriter()) {
            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\">");
            out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
            out.println("<title>DASIP - Mot de passe oublié</title>");
            out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;600;800&display=swap\" rel=\"stylesheet\">");
            out.println("<style>");
            out.println("*{box-sizing:border-box;margin:0;padding:0;font-family:'Inter',sans-serif;}");
            out.println("body{min-height:100vh;display:flex;align-items:center;justify-content:center;background:linear-gradient(135deg,#f5f7fa 0%,#e2e8f0 100%);padding:16px;}");
            out.println(".card{background:#fff;border-radius:20px;padding:32px;max-width:460px;width:100%;box-shadow:0 16px 40px rgba(0,0,0,0.1);border:1px solid #e2e8f0;}");
            out.println("h1{font-size:20px;color:#b91c1c;margin-bottom:8px;text-align:center;}");
            out.println("p.sub{font-size:13px;color:#64748b;margin-bottom:20px;text-align:center;line-height:1.5;}");
            out.println("label{display:block;font-size:11px;font-weight:800;color:#b91c1c;text-transform:uppercase;letter-spacing:0.5px;margin-bottom:6px;text-align:center;}");
            out.println("input{width:100%;padding:12px;border:2px solid #e2e8f0;border-radius:10px;font-size:14px;text-align:center;margin-bottom:14px;}");
            out.println("input:focus{outline:none;border-color:#dc2626;box-shadow:0 0 0 4px rgba(220,38,38,0.15);}");
            out.println("button{width:100%;padding:14px;background:linear-gradient(135deg,#dc2626,#b91c1c);color:#fff;border:none;border-radius:10px;font-size:13px;font-weight:800;text-transform:uppercase;letter-spacing:0.5px;cursor:pointer;}");
            out.println("button:hover{transform:translateY(-2px);box-shadow:0 8px 16px rgba(220,38,38,0.35);}");
            out.println(".error{background:#fee2e2;color:#991b1b;padding:10px;border-radius:8px;font-size:12px;text-align:center;margin-bottom:14px;border:1px solid #fecaca;}");
            out.println(".success{background:#dcfce7;color:#166534;padding:14px;border-radius:8px;font-size:12.5px;margin-bottom:14px;border:1px solid #86efac;line-height:1.5;}");
            out.println(".link-box{background:#f8fafc;border:1px dashed #cbd5e1;padding:12px;border-radius:8px;margin-top:10px;word-break:break-all;font-family:'Courier New',monospace;font-size:11px;color:#1e40af;}");
            out.println(".back{display:block;text-align:center;margin-top:16px;font-size:12px;color:#64748b;text-decoration:none;}");
            out.println(".back:hover{color:#b91c1c;}");
            out.println("</style></head><body>");
            out.println("<div class=\"card\">");

            out.println("<h1>🔑 Mot de passe oublié</h1>");
            out.println("<p class=\"sub\">Saisissez votre email pour générer un lien de réinitialisation.</p>");

            if (error != null) {
                out.println("<div class=\"error\">" + escapeHtml(error) + "</div>");
            }

            if (successData != null) {
                String message = (String) successData[0];
                String resetLink = (String) successData[1];

                out.println("<div class=\"success\">✓ " + escapeHtml(message) + "</div>");

                if (resetLink != null) {
                    out.println("<p style=\"font-size:12px;color:#64748b;margin-bottom:6px;text-align:center;\">");
                    out.println("Lien de réinitialisation (valide 30 min) :</p>");
                    out.println("<div class=\"link-box\"><a href=\"" + escapeHtml(resetLink) + "\">"
                            + escapeHtml(resetLink) + "</a></div>");
                    out.println("<p style=\"font-size:11px;color:#94a3b8;margin-top:8px;text-align:center;\">");
                    out.println("⚠️ En production, ce lien doit être envoyé par email.</p>");
                }
            } else {
                out.println("<form method=\"post\" action=\"" + request.getContextPath() + "/forgot-password\">");
                out.println("  <label for=\"email\">Adresse email</label>");
                out.println("  <input type=\"email\" id=\"email\" name=\"email\" required autofocus "
                        + "placeholder=\"votre@email.ht\" autocomplete=\"email\">");
                out.println("  <button type=\"submit\">Générer le lien</button>");
                out.println("</form>");
            }

            out.println("<a href=\"" + request.getContextPath() + "/login\" class=\"back\">← Retour à la connexion</a>");
            out.println("</div></body></html>");
        }
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}