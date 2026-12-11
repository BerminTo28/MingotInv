import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-rapports")
public class UIRapports extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(UIRapports.class.getName());

    private static final String[] TYPES_RAPPORT = {
        "tous", "evolution", "article", "departement", "bailleur",
        "ministere", "secteur", "pouvoir", "chapitre", "programme",
        "nomenclature", "kpi"
    };
    private static final String SENTINELLE_FILTRE = "_filtresPresent";
    private static final boolean DEBUG_FILTRE = true;

    private final InvestissementData investissementData = new InvestissementData();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }
        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");
        if (currentUser == null || currentAcces == null || !currentAcces.hasRead("rapports")) {
            response.sendRedirect(request.getContextPath() + "/dashboard?error=Acces+refuse");
            return;
        }

        ThemeDefined themeDefined = chargerTheme(request);
        ThemeConfig  theme        = themeDefined.toThemeConfig();
        session.setAttribute(ThemeResolver.SESSION_ATTR, theme);
        session.setAttribute("themeDefined", themeDefined);

        LOGGER.info(() -> "UIRapports - thème résolu : mode=" + theme.getMode()
                + ", primaire=" + themeDefined.getPrimaire()
                + ", accent="   + themeDefined.getAccent()
                + ", danger="   + themeDefined.getDanger());

        try {
            final String action = request.getParameter("action");
            final String typeRapport = resolveTypeRapport(request.getParameter("typeRapport"));

            final String[] selectedAnnees       = RapportsFiltre.normaliser(request.getParameterValues("annees"));
            final String[] selectedBailleurs    = RapportsFiltre.normaliser(request.getParameterValues("bailleurs"));
            final String[] selectedPouvoirs     = RapportsFiltre.normaliser(request.getParameterValues("pouvoirs"));
            final String[] selectedSecteurs     = RapportsFiltre.normaliser(request.getParameterValues("secteurs"));
            final String[] selectedMinisteres   = RapportsFiltre.normaliser(request.getParameterValues("ministeres"));
            final String[] selectedChapitres    = RapportsFiltre.normaliser(request.getParameterValues("chapitres"));
            final String[] selectedProgrammes   = RapportsFiltre.normaliser(request.getParameterValues("programmes"));
            final String[] selectedDepartements = RapportsFiltre.normaliser(request.getParameterValues("departements"));

            final boolean formulaireSoumis = "1".equals(request.getParameter(SENTINELLE_FILTRE));

            final List<Investissement> allData = investissementData.findAllAlineas();
            List<Investissement> filteredData = null;

            if ("generate".equals(action)) {
                if (DEBUG_FILTRE && selectedAnnees != null) {
                    RapportsFiltre.logDebugExercices(allData, selectedAnnees);
                }
                filteredData = RapportsFiltre.filtrer(
                        allData,
                        selectedAnnees, selectedBailleurs, selectedPouvoirs, selectedSecteurs,
                        selectedMinisteres, selectedChapitres, selectedProgrammes, selectedDepartements,
                        formulaireSoumis);
                final List<Investissement> fd = filteredData;
                LOGGER.info(() -> "UIRapports - Après filtrage : "
                        + fd.size() + " / " + allData.size() + " enregistrement(s)");
            }

            RapportsVue.Contexte ctx = new RapportsVue.Contexte(
                    request, themeDefined, allData, filteredData, action, typeRapport,
                    selectedAnnees, selectedBailleurs, selectedPouvoirs, selectedSecteurs,
                    selectedMinisteres, selectedChapitres, selectedProgrammes, selectedDepartements);

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                RapportsVue.rendre(out, ctx);
            }

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erreur chargement UIRapports", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur interne lors du chargement des filtres.");
            } else {
                LOGGER.warning("Impossible d'envoyer l'erreur car la réponse est déjà committée.");
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

  private ThemeDefined chargerTheme(HttpServletRequest request) {
    HttpSession session = request.getSession(false);
    String userEmail = null;
    if (session != null) {
        User u = (User) session.getAttribute("currentUser");
        if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
            userEmail = u.getEmail();
        }
    }

    if (userEmail != null) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return ThemeCache.charger(conn, userEmail);   // ← clé = email
        } catch (SQLException e) {
            // fallback ci-dessous
        }
    }
    return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
}

    private String resolveTypeRapport(String brut) {
        if (brut == null || !Arrays.asList(TYPES_RAPPORT).contains(brut)) return "article";
        return brut;
    }
}