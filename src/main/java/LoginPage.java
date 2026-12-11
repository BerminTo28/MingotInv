import java.io.IOException;
import java.io.PrintWriter;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class LoginPage extends HttpServlet {

    private final UserService userService = new UserService();
    private final AccesManager accesManager = new AccesManager();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("currentUser") != null) {
            UrlUtils.redirect(response, request, "/dashboard");
            return;
        }

        String errorMessage   = request.getParameter("error");
        String successMessage = request.getParameter("success");

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");

        try (PrintWriter out = response.getWriter()) {
            LoginView.render(out, request.getContextPath(), errorMessage, successMessage);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        String email    = request.getParameter("email");
        String password = request.getParameter("password");

        if (email == null || email.isBlank() || password == null || password.isBlank()) {
            UrlUtils.redirectWithError(response, request, "/login",
                    "Email et mot de passe obligatoires");
            return;
        }

        User user = userService.login(email.trim(), password);
        if (user == null) {
            UrlUtils.redirectWithError(response, request, "/login",
                    "Identifiants invalides");
            return;
        }

        Acces acces = accesManager.obtenirAccesParId(user.getEmail());
        if (acces == null || !acces.isAccesConnexion()) {
            UrlUtils.redirectWithError(response, request, "/login",
                    "Compte non autorisé");
            return;
        }

        HttpSession session = request.getSession(true);
        session.setAttribute("currentUser", user);
        session.setAttribute("currentAcces", acces);
        session.setAttribute("userId", user.getEmail());

        String institutionId = getInstitutionId(request);
        session.setAttribute("institutionId", institutionId);
        session.setAttribute("institution_id", institutionId);

        UrlUtils.redirect(response, request, "/dashboard");
    }

    private String getInstitutionId(HttpServletRequest request) {
        String envInstitutionId = System.getenv("INSTITUTION_ID");
        if (envInstitutionId != null && !envInstitutionId.isBlank()) {
            return envInstitutionId;
        }
        String paramInstitutionId = request.getParameter("institutionId");
        if (paramInstitutionId != null && !paramInstitutionId.isBlank()) {
            return paramInstitutionId;
        }
        return "INST_098189F1";
    }
}