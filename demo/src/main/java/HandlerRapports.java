import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/handler-rapport")
public class HandlerRapports extends HttpServlet {

    private static final Logger LOGGER = Logger.getLogger(HandlerRapports.class.getName());

    private static final String SENTINELLE_FILTRE = "_filtresPresent";
    private static final boolean DEBUG_FILTRE = true;
    private final InvestissementData investissementData = new InvestissementData();


    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        LOGGER.info("➡️ HandlerRapports.doGet()");
        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(buildRedirect(request, "/login", "error", "Session expirée"));
            return;
        }
        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");
        if (currentUser == null || currentAcces == null || !currentAcces.hasRead("rapports")) {
            response.sendRedirect(buildRedirect(request, "/login", "error", "Accès refusé"));
            return;
        }
        ThemeDefined themeDefined = chargerTheme(request);
        ThemeConfig  theme        = themeDefined.toThemeConfig();

        session.setAttribute(ThemeResolver.SESSION_ATTR, theme);
        session.setAttribute("themeDefined", themeDefined);

        LOGGER.info(() -> "HandlerRapports - thème résolu : mode=" + theme.getMode()
                + ", primaire=" + themeDefined.getPrimaire()
                + ", accent="   + themeDefined.getAccent()
                + ", danger="   + themeDefined.getDanger());

        // -------- Action --------
        final String action = request.getParameter("action");

        try {
            if (action == null || "process".equals(action)) {
                traiterRapport(request, response);
            } else {
                response.sendRedirect(buildRedirect(request, "/ui-rapports", "error", "Action inconnue"));
            }
        } catch (IOException | SQLException e) {
            LOGGER.log(Level.SEVERE, "Erreur HandlerRapports", e);
            response.sendRedirect(buildRedirect(request, "/ui-rapports", "error", "Erreur interne"));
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

    private void traiterRapport(HttpServletRequest request, HttpServletResponse response)
            throws IOException, SQLException {

        List<Investissement> filtered = recupererDonneesFiltrees(request);

        LOGGER.info(() -> "HandlerRapports - Après filtrage : "
                + filtered.size() + " enregistrement(s)");

        HttpSession session = request.getSession();
        session.setAttribute("donneesFiltrees", filtered);

        String queryString = request.getQueryString();
        StringBuilder redirect = new StringBuilder(request.getContextPath())
                .append("/ui-rapports");

        if (queryString != null && !queryString.isBlank()) {
            redirect.append("?").append(queryString);
            if (!queryString.contains(SENTINELLE_FILTRE + "=")) {
                redirect.append("&").append(SENTINELLE_FILTRE).append("=1");
            }
        } else {
            redirect.append("?").append(SENTINELLE_FILTRE).append("=1");
        }

        if (!redirect.toString().contains("action=")) {
            redirect.append("&action=generate");
        }

        response.sendRedirect(redirect.toString());
    }

    // ============================================================
    //  Filtrage (inchangé)
    // ============================================================
    private List<Investissement> recupererDonneesFiltrees(HttpServletRequest request) throws SQLException {

        String[] brutsAnnees       = request.getParameterValues("annees");
        String[] brutsChantiers    = request.getParameterValues("chantiers");
        String[] brutsPouvoirs     = request.getParameterValues("pouvoirs");
        String[] brutsSecteurs     = request.getParameterValues("secteurs");
        String[] brutsMinisteres   = request.getParameterValues("ministeres");
        String[] brutsChapitres    = request.getParameterValues("chapitres");
        String[] brutsProgrammes   = request.getParameterValues("programmes");
        String[] brutsDepartements = request.getParameterValues("departements");

        final String[] annees       = normaliser(brutsAnnees);
        final String[] chantiers    = normaliser(brutsChantiers);
        final String[] pouvoirs     = normaliser(brutsPouvoirs);
        final String[] secteurs     = normaliser(brutsSecteurs);
        final String[] ministeres   = normaliser(brutsMinisteres);
        final String[] chapitres    = normaliser(brutsChapitres);
        final String[] programmes   = normaliser(brutsProgrammes);
        final String[] departements = normaliser(brutsDepartements);

        final boolean formulaireSoumis = "1".equals(request.getParameter(SENTINELLE_FILTRE));

        LOGGER.info(() -> String.format(
                "HandlerRapports - formulaireSoumis=%s, annees=%s",
                formulaireSoumis,
                annees == null ? "NULL" : Arrays.toString(annees)));

        List<Investissement> allData = investissementData.findAll();
        if (allData == null) {
            return new ArrayList<>();
        }

        if (DEBUG_FILTRE && annees != null) {
            logDebugExercices(allData, annees);
        }

        return allData.stream()
                .filter(inv -> {
                    if (inv == null) return false;

                    boolean matchAnnee = matchCritereStrict(
                            annees, safe(inv.getExerciceFiscal()), formulaireSoumis);

                    boolean matchChantier    = matchCriterePermissif(chantiers,    safe(inv.getGrandChantier()));
                    boolean matchPouvoir     = matchCriterePermissif(pouvoirs,     safe(Constantes.getPouvoirLibelle(inv.getPouvoir())));
                    boolean matchSecteur     = matchCriterePermissif(secteurs,     safe(Constantes.getSecteurLibelle(inv.getSecteur())));
                    boolean matchMinistere   = matchCriterePermissif(ministeres,   safe(Constantes.getSigleFromCode(String.format("%04d", inv.getEntite()))));
                    boolean matchChapitre    = matchCriterePermissif(chapitres,    safe(Constantes.getChapitreCode(inv.getProjetId())));
                    boolean matchProgramme   = matchCriterePermissif(programmes,   safe(Constantes.getProgrammeCode(inv.getProjetId())));
                    boolean matchDepartement = matchCriterePermissif(departements, safe(Constantes.getDepartementLibelle(inv.getDepartement())));

                    return matchAnnee && matchChantier && matchPouvoir && matchSecteur
                            && matchMinistere && matchChapitre && matchProgramme && matchDepartement;
                })
                .collect(Collectors.toList());
    }

    // ============================================================
    //  Debug
    // ============================================================
    private void logDebugExercices(List<Investissement> allData, String[] selectedAnnees) {
        LOGGER.info(() -> "DEBUG - Filtre années actif : " + Arrays.toString(selectedAnnees));

        long distincts = allData.stream()
                .map(Investissement::getExerciceFiscal)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .count();
        LOGGER.info(() -> "DEBUG - Nombre d'exercices distincts en base : " + distincts);

        allData.stream()
                .map(Investissement::getExerciceFiscal)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .limit(20)
                .forEach(e -> {
                    String norm = normaliserValeur(e);
                    LOGGER.info(() -> "DEBUG - exercice en base : '" + e
                            + "' (normalisé='" + norm + "', longueur=" + e.length() + ")");
                });
    }

    // ============================================================
    //  Normalisation
    // ============================================================
    private String[] normaliser(String[] valeurs) {
        if (valeurs == null || valeurs.length == 0) return null;

        List<String> propres = new ArrayList<>();
        for (String v : valeurs) {
            if (v == null) continue;
            String t = v.trim();
            if (t.isEmpty()) continue;
            if (!propres.contains(t)) propres.add(t);
        }
        return propres.isEmpty() ? null : propres.toArray(new String[0]);
    }

    private String normaliserValeur(String s) {
        if (s == null) return "";
        return s.trim()
                .toUpperCase()
                .replaceAll("[\\s\\-/_.]", "");
    }

    // ============================================================
    //  Critères de matching
    // ============================================================
    private boolean matchCritereStrict(String[] selections, String valeur, boolean formulaireSoumis) {
        if (selections == null || selections.length == 0) {
            return !formulaireSoumis;
        }
        return matchValeur(selections, valeur);
    }

    private boolean matchCriterePermissif(String[] selections, String valeur) {
        if (selections == null || selections.length == 0) {
            return true;
        }
        return matchValeur(selections, valeur);
    }

    private boolean matchValeur(String[] selections, String valeur) {
        if (valeur == null || valeur.isEmpty()) return false;

        String valeurNorm = normaliserValeur(valeur);
        if (valeurNorm.isEmpty()) return false;

        for (String s : selections) {
            if (s == null) continue;
            if (normaliserValeur(s).equals(valeurNorm)) return true;
        }
        return false;
    }

    private String safe(String s) {
        return s == null ? "" : s.trim();
    }

    private String buildRedirect(HttpServletRequest request, String path, String key, String value) {
        StringBuilder sb = new StringBuilder(request.getContextPath()).append(path);
        sb.append("?").append(key).append("=")
          .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
        return sb.toString();
    }
}