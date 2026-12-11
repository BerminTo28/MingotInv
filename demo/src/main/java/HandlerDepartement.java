import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/ui-departements")
public class HandlerDepartement extends AbstractReferentielHandler {

    private static final Logger LOGGER = Logger.getLogger(HandlerDepartement.class.getName());
    private static final String MODULE = "departements";
    private static final String TITRE = "Gestion des départements";
    private final DepartementData data = new DepartementData();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = utilisateurConnecte(request, response);
        if (user == null || !autorise(request, response, MODULE, "read")) return;

        try {
            List<Departement> departements = data.listerTous();
            HttpSession session = request.getSession(false);
            String csrf = csrfToken(session);
            Acces acces = (Acces) session.getAttribute("currentAcces");
            ThemeDefined theme = ThemeDefined.fromThemeConfig(
                    ThemeResolver.resolve(request, user.getEmail()));

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                debutPage(out, TITRE, theme);
                afficherMessages(out, request);
                if (acces.hasCreate(MODULE)) afficherFormulaireCreation(out, csrf);
                out.println("<section class=\"panel\"><p class=\"muted\">"
                        + departements.size() + " département(s)</p><table><thead><tr>"
                        + "<th>Code</th><th>Nom</th><th>Région</th><th>Actions</th>"
                        + "</tr></thead><tbody>");
                for (Departement departement : departements) {
                    afficherLigne(out, departement, csrf, acces);
                }
                out.println("</tbody></table></section></main></body></html>");
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Impossible de charger les départements", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de charger les départements.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = utilisateurConnecte(request, response);
        if (user == null) return;

        HttpSession session = request.getSession(false);
        String action = valeur(request, "action");
        String permission = switch (action) {
            case "create" -> "create";
            case "save" -> "modify";
            case "delete" -> "delete";
            default -> "";
        };
        if (permission.isEmpty()) {
            rediriger(request, response, "error", "Action inconnue.");
            return;
        }
        if (!autorise(request, response, MODULE, permission)) return;
        if (!csrfValide(request, session)) {
            rediriger(request, response, "error", "Jeton de sécurité invalide.");
            return;
        }

        String code = valeur(request, "code");
        String messageKey = "success";
        String message;
        try {
            switch (action) {
                case "create" -> {
                    if ("00".equals(code)) {
                        throw new IllegalArgumentException("Le code 00 est réservé au Territoire National.");
                    }
                    if (existe(code)) throw new IllegalArgumentException("Ce code département existe déjà.");
                    data.ajouter(new Departement(code, valeur(request, "nom"),
                            valeur(request, "region")));
                    message = "Département ajouté.";
                }
                case "save" -> {
                    if ("00".equals(code)) {
                        throw new IllegalArgumentException("Le Territoire National ne peut pas être modifié.");
                    }
                    if (!data.modifier(new Departement(code, valeur(request, "nom"),
                            valeur(request, "region")))) {
                        throw new IllegalArgumentException("Département introuvable.");
                    }
                    message = "Département modifié.";
                }
                case "delete" -> {
                    if (!data.supprimer(code)) {
                        throw new IllegalArgumentException("Département introuvable.");
                    }
                    message = "Département supprimé.";
                }
                default -> throw new IllegalArgumentException("Action inconnue.");
            }
        } catch (IllegalArgumentException e) {
            messageKey = "error";
            message = e.getMessage();
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la gestion d'un département", e);
            messageKey = "error";
            message = "Une erreur est survenue lors de l'enregistrement.";
        }
        rediriger(request, response, messageKey, message);
    }

    private boolean existe(String code) throws SQLException {
        return data.listerTous().stream().anyMatch(d -> d.getCode().equals(code));
    }

    private void afficherFormulaireCreation(PrintWriter out, String csrf) {
        out.println("<section class=\"panel\"><h2>Ajouter un département</h2>"
                + "<form method=\"post\"><input type=\"hidden\" name=\"csrfToken\" value=\""
                + echapper(csrf) + "\"><input type=\"hidden\" name=\"action\" value=\"create\">"
                + "<label>Code (2 chiffres) <input name=\"code\" required maxlength=\"2\" "
                + "pattern=\"[0-9]{2}\"></label> "
                + "<label>Nom <input name=\"nom\" required maxlength=\"100\"></label> "
                + "<label>Région <input name=\"region\" maxlength=\"100\"></label> "
                + "<button type=\"submit\">Ajouter</button></form></section>");
    }

    private void afficherLigne(PrintWriter out, Departement departement,
                               String csrf, Acces acces) {
        String code = echapper(departement.getCode());
        boolean modifiable = acces.hasModify(MODULE) && !"00".equals(departement.getCode());
        out.println("<tr><td>" + code + "</td>");
        if (modifiable) {
            String formId = "edit-" + code;
            out.println("<td><form id=\"" + formId + "\" class=\"inline\" method=\"post\">"
                    + "<input type=\"hidden\" name=\"csrfToken\" value=\"" + echapper(csrf) + "\">"
                    + "<input type=\"hidden\" name=\"action\" value=\"save\">"
                    + "<input type=\"hidden\" name=\"code\" value=\"" + code + "\">"
                    + "<input name=\"nom\" required maxlength=\"100\" value=\""
                    + echapper(departement.getNom()) + "\"></form></td><td>"
                    + "<input form=\"" + formId + "\" name=\"region\" maxlength=\"100\" value=\""
                    + echapper(departement.getRegion()) + "\"></td><td>"
                    + "<button form=\"" + formId + "\" type=\"submit\">Enregistrer</button>");
        } else {
            out.println("<td>" + echapper(departement.getNom()) + "</td><td>"
                    + echapper(departement.getRegion()) + "</td><td>");
        }
        if (acces.hasDelete(MODULE) && !"00".equals(departement.getCode())) {
            out.println("<form class=\"inline\" method=\"post\" onsubmit=\"return confirm('Supprimer ce département ?')\">"
                    + "<input type=\"hidden\" name=\"csrfToken\" value=\"" + echapper(csrf) + "\">"
                    + "<input type=\"hidden\" name=\"action\" value=\"delete\">"
                    + "<input type=\"hidden\" name=\"code\" value=\"" + code + "\">"
                    + "<button class=\"danger\" type=\"submit\">Supprimer</button></form>");
        }
        out.println("</td></tr>");
    }
}