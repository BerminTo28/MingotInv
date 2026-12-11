
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class DashboardPrincipal extends HttpServlet {

    private static final Logger LOGGER =
            Logger.getLogger(DashboardPrincipal.class.getName());

    private static final String ATTR_CURRENT_USER = "currentUser";
    private static final String ATTR_THEME_DEFINED = "themeDefined";

    private static final String LOGIN_PATH = "/login";

    // ============================================================
    // GET
    // ============================================================

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        configurerReponse(response);

        HttpSession session = request.getSession(false);

        if (session == null) {
            redirectWithError(request, response, "Session expirée");
            return;
        }

        User currentUser =
                (User) session.getAttribute(ATTR_CURRENT_USER);

        if (currentUser == null) {
            redirectWithError(
                    request,
                    response,
                    "Utilisateur non identifié"
            );
            return;
        }

        // 1. Chargement des autorisations.
        Acces currentAcces =
                chargerAcces(currentUser, request, response);

        if (currentAcces == null) {
            return;
        }

        // 2. Vérification de l'accès à la connexion.
        if (!currentAcces.isAccesConnexion()) {

            redirectWithError(
                    request,
                    response,
                    "Accès refusé : vous n'avez pas les droits de connexion"
            );

            return;
        }

        // 3. Chargement du thème.
        ThemeDefined themeDefined =
                chargerTheme(session, request);

        ThemeConfig theme =
                themeDefined.toThemeConfig();

        session.setAttribute(
                ThemeResolver.SESSION_ATTR,
                theme
        );

        session.setAttribute(
                ATTR_THEME_DEFINED,
                themeDefined
        );

        // 4. Récupération des modules autorisés.
        List<DashboardModule> modulesVisibles =
                obtenirModulesVisibles(currentAcces);

        String contextPath = request.getContextPath();

        String logoutUrl =
                contextPath + "/logout";

        LOGGER.fine(() ->
                "[Dashboard] Modules visibles : "
                        + modulesVisibles.size()
        );

        // 5. Génération de la page.
        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {

            // En-tête.
            out.print(
                    DashboardViews.renderHead(theme)
            );

            out.print(
                    DashboardViews.renderHeader(
                            currentUser,
                            logoutUrl
                    )
            );

            // Contenu principal.
            rendreContenuPrincipal(
                    out,
                    modulesVisibles,
                    contextPath
            );

            // Dock inférieur.
            rendreDock(
                    out,
                    modulesVisibles,
                    contextPath
            );

            // Scripts.
            out.print(
                    DashboardModuleGrouper.renderScript()
            );

            out.print(
                    DashboardViews.SCRIPT
            );

        } catch (RuntimeException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[Dashboard] Erreur pendant le rendu HTML",
                    e
            );

            throw e;
        }
    }

    // ============================================================
    // CONFIGURATION DE LA RÉPONSE
    // ============================================================

    private void configurerReponse(
            HttpServletResponse response
    ) {

        response.setHeader(
                "Cache-Control",
                "no-store, no-cache, must-revalidate, max-age=0"
        );

        response.setHeader(
                "Pragma",
                "no-cache"
        );

        response.setHeader(
                "Expires",
                "0"
        );
    }

    // ============================================================
    // CHARGEMENT DES AUTORISATIONS
    // CORRECTION : LIBÉRATION DE LA CONNEXION HIKARICP
    // ============================================================

    private Acces chargerAcces(
            User currentUser,
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        Acces currentAcces;

        try (AccesData accesData = new AccesData()) {

            currentAcces =
                    accesData.read(currentUser.getEmail());

        } catch (RuntimeException e) {

            LOGGER.log(
                    Level.SEVERE,
                    "[Dashboard] Impossible de charger les autorisations",
                    e
            );

            redirectWithError(
                    request,
                    response,
                    "Erreur technique : base de données inaccessible"
            );

            return null;
        }

        // Aucun enregistrement d'autorisation.
        if (currentAcces == null) {

            currentAcces = new Acces();

            currentAcces.setIdTechnicien(
                    currentUser.getEmail()
            );

            currentAcces.setAccesConnexion(false);
        }

        return currentAcces;
    }

    // ============================================================
    // CHARGEMENT DU THÈME
    // ============================================================

    private ThemeDefined chargerTheme(
            HttpSession session,
            HttpServletRequest request
    ) {

        User user =
                (User) session.getAttribute(ATTR_CURRENT_USER);

        String userEmail =
                user != null ? user.getEmail() : null;

        if (userEmail != null && !userEmail.isBlank()) {

            try (Connection conn =
                         DatabaseConnection.getInstance().getConnection()) {

                return ThemeCache.charger(
                        conn,
                        userEmail
                );

            } catch (SQLException e) {

                LOGGER.log(
                        Level.FINE,
                        "[Dashboard] Cache du thème indisponible",
                        e
                );
            }
        }

        return ThemeDefined.fromThemeConfig(
                ThemeResolver.resolve(request)
        );
    }

    // ============================================================
    // MODULES VISIBLES
    // ============================================================

    private List<DashboardModule> obtenirModulesVisibles(
            Acces currentAcces
    ) {

        List<DashboardModule> modulesVisibles =
                new ArrayList<>();

        for (DashboardModule module :
                DashboardModuleRegistry.MODULES) {

            if (module != null
                    && module.isVisibleFor(currentAcces)) {

                modulesVisibles.add(module);
            }
        }

        return modulesVisibles;
    }

    // ============================================================
    // CONTENU PRINCIPAL
    // ============================================================

    private void rendreContenuPrincipal(
            PrintWriter out,
            List<DashboardModule> modulesVisibles,
            String contextPath
    ) {

        out.println("""
                <main class="main-container" id="mainContainer">

                    <div class="modules-grid-wrapper"
                         id="modulesGridWrapper">

                        <div class="modules-grid">
                """);

        if (modulesVisibles == null
                || modulesVisibles.isEmpty()) {

            out.println("""
                    <div class="empty-modules">
                        <div class="empty-icon">🔒</div>
                        <h3>Aucun module disponible</h3>
                        <p>
                            Vous ne disposez actuellement
                            d'aucune autorisation.
                        </p>
                    </div>
                    """);

        } else {

            out.print(
                    DashboardModuleGrouper.renderDashboard(
                            modulesVisibles,
                            contextPath
                    )
            );
        }

        out.println("""
                        </div>
                    </div>
                </main>
                """);
    }

    // ============================================================
    // DOCK INFÉRIEUR
    // ============================================================

    private void rendreDock(
            PrintWriter out,
            List<DashboardModule> modulesVisibles,
            String contextPath
    ) {

        out.println("""
                <div class="dock-wrapper" id="dockWrapper">

                    <button type="button"
                            class="dock-arrow left"
                            id="dockArrowLeft"
                            aria-label="Défiler vers la gauche"
                            disabled>
                        ❮
                    </button>

                    <nav class="bottom-dock" id="bottomDock">

                        <a href="%s"
                           class="dock-item active"
                           data-accueil="true">

                            <span class="dock-icon">🏠</span>
                            <span class="dock-label">Accueil</span>

                        </a>
                """.formatted(contextPath + "/dashboard"));

        if (modulesVisibles != null) {

            for (DashboardModule module : modulesVisibles) {

                if (module == null) {
                    continue;
                }

                out.print(
                        module.buildDockItem(contextPath)
                );
            }
        }

        out.println("""
                    </nav>

                    <button type="button"
                            class="dock-arrow right"
                            id="dockArrowRight"
                            aria-label="Défiler vers la droite">
                        ❯
                    </button>

                </div>
                """);
    }

    // ============================================================
    // REDIRECTION AVEC MESSAGE D'ERREUR
    // ============================================================

    private void redirectWithError(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {

        String encodedMessage =
                URLEncoder.encode(
                        message,
                        StandardCharsets.UTF_8
                );

        String location =
                request.getContextPath()
                        + LOGIN_PATH
                        + "?error="
                        + encodedMessage;

        LOGGER.fine(
                "[Dashboard] Redirection vers la page de connexion"
        );

        response.setHeader(
                "Cache-Control",
                "no-store"
        );

        response.setStatus(
                HttpServletResponse.SC_SEE_OTHER
        );

        response.setHeader(
                "Location",
                location
        );

        response.flushBuffer();
    }
}
