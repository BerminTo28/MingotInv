import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HandlerMinistere extends AbstractReferentielHandler {

    private static final Logger LOGGER = Logger.getLogger(HandlerMinistere.class.getName());
    private static final String MODULE = "ministeres";
    private static final String TITRE = "Gestion des ministères";
    private final MinistereToCode data = new MinistereToCode();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User user = utilisateurConnecte(request, response);
        if (user == null || !autorise(request, response, MODULE, "read")) return;

        try {
            List<Ministere> ministeres = data.listerTous();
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
                        + ministeres.size() + " ministère(s)</p><table><thead><tr>"
                        + "<th>Code</th><th>Sigle</th><th>Nom</th><th>Actions</th>"
                        + "</tr></thead><tbody>");
                for (Ministere ministere : ministeres) {
                    afficherLigne(out, ministere, csrf, acces);
                }
                out.println("</tbody></table></section></main></body></html>");
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Impossible de charger les ministères", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de charger les ministères.");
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
                    if (existe(code)) {
                        throw new IllegalArgumentException("Ce code ministère existe déjà.");
                    }
                    data.ajouter(new Ministere(code, valeur(request, "nom"),
                            valeur(request, "sigle")));
                    message = "Ministère ajouté.";
                }
                case "save" -> {
                    if (!data.modifier(new Ministere(code, valeur(request, "nom"),
                            valeur(request, "sigle")))) {
                        throw new IllegalArgumentException("Ministère introuvable.");
                    }
                    message = "Ministère modifié.";
                }
                case "delete" -> {
                    if (!data.supprimer(code)) {
                        throw new IllegalArgumentException("Ministère introuvable.");
                    }
                    message = "Ministère supprimé.";
                }
                default -> throw new IllegalArgumentException("Action inconnue.");
            }
        } catch (IllegalArgumentException e) {
            messageKey = "error";
            message = e.getMessage();
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur lors de la gestion d'un ministère", e);
            messageKey = "error";
            message = "Une erreur est survenue lors de l'enregistrement.";
        }
        rediriger(request, response, messageKey, message);
    }

    private boolean existe(String code) throws SQLException {
        return data.listerTous().stream().anyMatch(ministere -> ministere.getCode().equals(code));
    }

    private void afficherFormulaireCreation(PrintWriter out, String csrf) {
        out.println("<section class=\"panel\"><h2>Ajouter un ministère</h2>"
                + "<form method=\"post\"><input type=\"hidden\" name=\"csrfToken\" value=\""
                + echapper(csrf) + "\"><input type=\"hidden\" name=\"action\" value=\"create\">"
                + "<label>Code (4 chiffres) <input name=\"code\" required maxlength=\"4\" "
                + "pattern=\"[0-9]{4}\"></label> "
                + "<label>Sigle <input name=\"sigle\" required maxlength=\"50\"></label> "
                + "<label>Nom <input name=\"nom\" required maxlength=\"255\"></label> "
                + "<button type=\"submit\">Ajouter</button></form></section>");
    }

    private void afficherLigne(PrintWriter out, Ministere ministere,
                               String csrf, Acces acces) {
        String code = echapper(ministere.getCode());
        out.println("<tr><td>" + code + "</td>");
        if (acces.hasModify(MODULE)) {
            String formId = "edit-" + code;
            out.println("<td><form id=\"" + formId + "\" class=\"inline\" method=\"post\">"
                    + "<input type=\"hidden\" name=\"csrfToken\" value=\"" + echapper(csrf) + "\">"
                    + "<input type=\"hidden\" name=\"action\" value=\"save\">"
                    + "<input type=\"hidden\" name=\"code\" value=\"" + code + "\">"
                    + "<input name=\"sigle\" required maxlength=\"50\" value=\""
                    + echapper(ministere.getSigle()) + "\"></form></td><td>"
                    + "<input form=\"" + formId + "\" name=\"nom\" required maxlength=\"255\" value=\""
                    + echapper(ministere.getNom()) + "\"></td><td>"
                    + "<button form=\"" + formId + "\" type=\"submit\">Enregistrer</button>");
        } else {
            out.println("<td>" + echapper(ministere.getSigle()) + "</td><td>"
                    + echapper(ministere.getNom()) + "</td><td>");
        }
        if (acces.hasDelete(MODULE)) {
            out.println("<form class=\"inline\" method=\"post\" onsubmit=\"return confirm('Supprimer ce ministère ?')\">"
                    + "<input type=\"hidden\" name=\"csrfToken\" value=\"" + echapper(csrf) + "\">"
                    + "<input type=\"hidden\" name=\"action\" value=\"delete\">"
                    + "<input type=\"hidden\" name=\"code\" value=\"" + code + "\">"
                    + "<button class=\"danger\" type=\"submit\">Supprimer</button></form>");
        }
        out.println("</td></tr>");
    }
}
