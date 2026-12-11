import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet(name = "DialogueConnexion", urlPatterns = {"/connexion", "/login"})
public class DialogueConnexion extends HttpServlet {

    private final UserService userService;
    private final AccesManager accesManager;

    public DialogueConnexion() {
        this.userService = new UserService();
        this.accesManager = new AccesManager();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        System.out.println("[DialogueConnexion] doGet() - redirection vers /");
        response.sendRedirect(request.getContextPath() + "/");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        System.out.println("=== [DialogueConnexion] doPost() appelée ===");

        String email = request.getParameter("email");
        String password = request.getParameter("password");
        System.out.println("[DialogueConnexion] Email reçu : " + email);
        System.out.println("[DialogueConnexion] Mot de passe reçu (non affiché)");

        // 1. Validation basique des champs obligatoires
        if (email == null || email.trim().isEmpty() || password == null || password.isEmpty()) {
            System.out.println("[DialogueConnexion] Champs vides → erreur");
            response.sendRedirect(request.getContextPath() + "/?error=Veuillez+saisir+vos+identifiants");
            return;
        }

        // 2. Authentification via UserService
        User user = userService.login(email.trim(), password);
        System.out.println("[DialogueConnexion] Utilisateur après login : " + (user != null ? user.getEmail() : "null"));

        if (user == null) {
            System.out.println("[DialogueConnexion] Échec authentification → email/mdp incorrect");
            response.sendRedirect(request.getContextPath() + "/?error=Email+ou+mot+de+passe+incorrect");
            return;
        }

        // 3. Récupération des droits en utilisant l'email
        String userEmail = user.getEmail();
        System.out.println("[DialogueConnexion] Recherche des droits pour l'email : " + userEmail);
        Acces acces = accesManager.obtenirAccesParId(userEmail);
        System.out.println("[DialogueConnexion] Objet Acces récupéré : " + (acces != null ? "non null" : "null"));

        if (acces != null) {
            System.out.println("[DialogueConnexion] accesConnexion = " + acces.isAccesConnexion());
            // Affichage des nouvelles permissions via les méthodes génériques (sans warning)
            System.out.println("[DialogueConnexion] ProjetsRead = " + acces.hasRead("projets"));
            System.out.println("[DialogueConnexion] InvestissementsRead = " + acces.hasRead("investissements"));
            System.out.println("[DialogueConnexion] TechnicienDossiersRead = " + acces.hasRead("techniciendossiers"));
            System.out.println("[DialogueConnexion] ContratRead = " + acces.hasRead("contrat"));
            // Autres permissions si nécessaires...
        }

        // Condition stricte : acces doit exister et accesConnexion doit être true
        if (acces == null || !acces.isAccesConnexion()) {
            System.out.println("[DialogueConnexion] Accès refusé (acces null ou accesConnexion false)");
            response.sendRedirect(request.getContextPath() + "/?error=Acces+refuse:+autorisation+requise");
            return;
        }

        // 4. Connexion réussie : création de session
        HttpSession session = request.getSession();
        session.setAttribute("currentUser", user);
        session.setAttribute("currentAcces", acces);
        System.out.println("[DialogueConnexion] Session créée, utilisateur authentifié : " + userEmail);

        // Redirection vers le tableau de bord
        System.out.println("[DialogueConnexion] Redirection vers /dashboard");
        response.sendRedirect(request.getContextPath() + "/dashboard");
    }
}