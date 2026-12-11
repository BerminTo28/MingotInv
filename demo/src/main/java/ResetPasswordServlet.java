import java.io.IOException;
import java.io.PrintWriter;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class ResetPasswordServlet extends HttpServlet {

    private final PasswordResetService resetService = new PasswordResetService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String token = request.getParameter("token");
        if (token == null || token.isBlank()) {
            redirect(request, response, "/forgot-password?error=" + encode("Lien invalide"));
            return;
        }

        String email = resetService.validerToken(token);
        if (email == null) {
            redirect(request, response, "/forgot-password?error="
                    + encode("Lien invalide ou expiré. Refaites une demande."));
            return;
        }

        renderPage(request, response, token, email, null);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String token    = request.getParameter("token");
        String password = request.getParameter("password");
        String confirm  = request.getParameter("confirm");

        if (token == null || token.isBlank()) {
            redirect(request, response, "/forgot-password?error=" + encode("Lien invalide"));
            return;
        }

        if (password == null || password.length() < 8) {
            renderPage(request, response, token, null,
                    "Le mot de passe doit contenir au moins 8 caractères.");
            return;
        }

        if (!password.equals(confirm)) {
            renderPage(request, response, token, null,
                    "Les deux mots de passe ne correspondent pas.");
            return;
        }

        boolean ok = resetService.appliquerReinitialisation(token, password);
        if (!ok) {
            redirect(request, response, "/forgot-password?error="
                    + encode("Impossible de réinitialiser. Lien expiré ?"));
            return;
        }

        redirect(request, response, "/login?success="
                + encode("Mot de passe réinitialisé. Vous pouvez vous connecter."));
    }

    private void renderPage(HttpServletRequest request, HttpServletResponse response,
                            String token, String email, String error) throws IOException {

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        try (PrintWriter out = response.getWriter()) {
            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\">");
            out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
            out.println("<title>DASIP - Nouveau mot de passe</title>");
            out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;600;800&display=swap\" rel=\"stylesheet\">");
            out.println("<style>");
            out.println("*{box-sizing:border-box;margin:0;padding:0;font-family:'Inter',sans-serif;}");
            out.println("body{min-height:100vh;display:flex;align-items:center;justify-content:center;background:linear-gradient(135deg,#f5f7fa 0%,#e2e8f0 100%);padding:16px;}");
            out.println(".card{background:#fff;border-radius:20px;padding:32px;max-width:460px;width:100%;box-shadow:0 16px 40px rgba(0,0,0,0.1);border:1px solid #e2e8f0;}");
            out.println("h1{font-size:20px;color:#b91c1c;margin-bottom:8px;text-align:center;}");
            out.println("p.sub{font-size:13px;color:#64748b;margin-bottom:20px;text-align:center;}");
            out.println(".email-badge{display:block;background:#eff6ff;color:#1e40af;padding:8px 14px;border-radius:8px;font-size:12px;text-align:center;margin-bottom:18px;font-weight:600;}");
            out.println("label{display:block;font-size:11px;font-weight:800;color:#b91c1c;text-transform:uppercase;letter-spacing:0.5px;margin-bottom:6px;text-align:center;}");
            out.println("input{width:100%;padding:12px;border:2px solid #e2e8f0;border-radius:10px;font-size:14px;text-align:center;margin-bottom:14px;}");
            out.println("input:focus{outline:none;border-color:#dc2626;box-shadow:0 0 0 4px rgba(220,38,38,0.15);}");
            out.println("button{width:100%;padding:14px;background:linear-gradient(135deg,#dc2626,#b91c1c);color:#fff;border:none;border-radius:10px;font-size:13px;font-weight:800;text-transform:uppercase;cursor:pointer;}");
            out.println("button:hover{transform:translateY(-2px);box-shadow:0 8px 16px rgba(220,38,38,0.35);}");
            out.println(".error{background:#fee2e2;color:#991b1b;padding:10px;border-radius:8px;font-size:12px;text-align:center;margin-bottom:14px;border:1px solid #fecaca;}");
            out.println(".hint{font-size:11px;color:#94a3b8;margin-bottom:14px;text-align:center;}");
            out.println("</style></head><body>");
            out.println("<div class=\"card\">");

            out.println("<h1>🔐 Nouveau mot de passe</h1>");
            out.println("<p class=\"sub\">Choisissez un nouveau mot de passe sécurisé.</p>");

            if (email != null) {
                out.println("<span class=\"email-badge\">" + escapeHtml(email) + "</span>");
            }

            if (error != null) {
                out.println("<div class=\"error\">" + escapeHtml(error) + "</div>");
            }

            out.println("<form method=\"post\" action=\"" + request.getContextPath() + "/reset-password\">");
            out.println("  <input type=\"hidden\" name=\"token\" value=\"" + escapeHtml(token) + "\">");
            out.println("  <label for=\"password\">Nouveau mot de passe</label>");
            out.println("  <input type=\"password\" id=\"password\" name=\"password\" required minlength=\"8\" "
                    + "placeholder=\"8 caractères minimum\" autocomplete=\"new-password\" autofocus>");
            out.println("  <label for=\"confirm\">Confirmer</label>");
            out.println("  <input type=\"password\" id=\"confirm\" name=\"confirm\" required minlength=\"8\" "
                    + "placeholder=\"Répétez le mot de passe\" autocomplete=\"new-password\">");
            out.println("  <p class=\"hint\">Minimum 8 caractères. Le mot de passe sera haché.</p>");
            out.println("  <button type=\"submit\">Réinitialiser le mot de passe</button>");
            out.println("</form>");
            out.println("</div></body></html>");
        }
    }

    private void redirect(HttpServletRequest req, HttpServletResponse res, String path)
            throws IOException {
        res.setStatus(HttpServletResponse.SC_SEE_OTHER);
        res.setHeader("Location", req.getContextPath() + path);
        res.setHeader("Cache-Control", "no-store");
    }

    private String encode(String s) {
        return s == null ? "" : java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}