import java.util.EnumSet;

import org.eclipse.jetty.http.HttpCookie;
import org.eclipse.jetty.server.ForwardedRequestCustomizer;
import org.eclipse.jetty.server.HttpConfiguration;
import org.eclipse.jetty.server.HttpConnectionFactory;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.server.handler.ContextHandler;
import org.eclipse.jetty.server.handler.HandlerList;
import org.eclipse.jetty.server.session.SessionHandler;
import org.eclipse.jetty.servlet.FilterHolder;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.MultipartConfigElement;

public final class JettyServerConfig {

    private JettyServerConfig() {
    }

    public static Server construireServeurJetty(boolean derriereProxy)
            throws Exception {
        Server server = new Server();
        HttpConfiguration httpConfig = new HttpConfiguration();
        httpConfig.setSendServerVersion(false);
        httpConfig.setSendXPoweredBy(false);
        if (derriereProxy) {

            ForwardedRequestCustomizer forwarded =
                    new ForwardedRequestCustomizer();

            forwarded.setForwardedProtoHeader("X-Forwarded-Proto");
            forwarded.setForwardedHostHeader("X-Forwarded-Host");
            forwarded.setForwardedPortHeader("X-Forwarded-Port");
            forwarded.setForwardedForHeader("X-Forwarded-For");

            httpConfig.addCustomizer(forwarded);
        }

        // =====================================================
        // 2. CONNECTEUR PRINCIPAL
        // =====================================================

        ServerConnector connector =
                new ServerConnector(
                        server,
                        new HttpConnectionFactory(httpConfig)
                );

        connector.setPort(MainApp.PORT_PRINCIPAL);
        connector.setHost("0.0.0.0");
        connector.setIdleTimeout(300_000L);

        server.addConnector(connector);

        // =====================================================
        // 3. CONTEXTE DES SERVLETS
        // =====================================================

        ServletContextHandler servletHandler =
                new ServletContextHandler(
                        ServletContextHandler.SESSIONS
                );

        servletHandler.setContextPath("/");

        configurerCookieSession(servletHandler, derriereProxy);

        servletHandler.addFilter(
                new FilterHolder(new Utf8Filter()),
                "/*",
                EnumSet.of(DispatcherType.REQUEST)
        );

        servletHandler.addFilter(
                new FilterHolder(new AdminAuthFilter()),
                "/admin/*",
                EnumSet.of(DispatcherType.REQUEST)
        );

        // =====================================================
        // 4. ENREGISTREMENT DES SERVLETS
        // =====================================================

        enregistrerServlets(servletHandler);

        // =====================================================
        // 5. RESSOURCES STATIQUES
        // =====================================================

        ContextHandler staticContext = new ContextHandler();

        staticContext.setContextPath("/resources");
        staticContext.setHandler(
                StaticFileHandler.getResourceHandler()
        );

        // =====================================================
        // 6. ASSEMBLAGE DES HANDLERS
        // =====================================================

        HandlerList handlers = new HandlerList();

        handlers.addHandler(staticContext);
        handlers.addHandler(servletHandler);

        server.setHandler(handlers);

        return server;
    }

    // =========================================================
    // CONFIGURATION DES COOKIES ET SESSIONS
    // =========================================================

    private static void configurerCookieSession(
            ServletContextHandler servletHandler,
            boolean derriereProxy) {

        SessionHandler sessionHandler =
                servletHandler.getSessionHandler();

        if (sessionHandler == null) {
            throw new IllegalStateException(
                    "Impossible de récupérer le SessionHandler."
            );
        }

        var cookieConfig =
                sessionHandler.getSessionCookieConfig();

        cookieConfig.setName("JSESSIONID");
        cookieConfig.setHttpOnly(true);
        cookieConfig.setPath("/");
        cookieConfig.setSecure(derriereProxy);

        sessionHandler.setSameSite(
                derriereProxy
                        ? HttpCookie.SameSite.NONE
                        : HttpCookie.SameSite.LAX
        );
    }

    // =========================================================
    // ENREGISTREMENT CENTRALISÉ DES SERVLETS
    // =========================================================

    private static void enregistrerServlets(
            ServletContextHandler h) {

        // -----------------------------------------------------
        // ACCUEIL ET AUTHENTIFICATION
        // -----------------------------------------------------

        h.addServlet(Index.class, "/");
        h.addServlet(LoginPage.class, "/login");
        h.addServlet(DialogueConnexion.class, "/connexion");
        h.addServlet(LogoutServlet.class, "/logout");
        h.addServlet(DashboardPrincipal.class, "/dashboard");

        ServletHolder dashboardHolder =
                new ServletHolder(new HandlerDashboard());

        h.addServlet(dashboardHolder, "/ui-dashboard");
        h.addServlet(dashboardHolder, "/admin/dashboard/api/*");

        h.addServlet(UITechnicien.class, "/ui-technicien");
        h.addServlet(UIFormulaireTechnicien.class, "/formulaire-technicien");
        h.addServlet(UserHandler.class, "/admin/users");

        h.addServlet(
                new ServletHolder(new UIAlinea()),
                "/ui-alinea"
        );

        // -----------------------------------------------------
        // INVESTISSEMENTS ET ACTIVITÉS
        // -----------------------------------------------------

        h.addServlet(UIInvestissements.class, "/ui-investissements");
        h.addServlet(UIActivites.class, "/ui-activites");

        h.addServlet(
                UIFormulaireActivites.class,
                "/ui-formulaire-activites"
        );

        h.addServlet(
                UIActivitesMontant.class,
                "/ui-activites-montants"
        );

        h.addServlet(
                UIFormulaireActivitesMontant.class,
                "/ui-formulaire-activites-montant"
        );

        h.addServlet(
                HandlerActivites.class,
                "/api/activites"
        );

        h.addServlet(
                HandlerActivitesMontant.class,
                "/api/activites/montants"
        );

        h.addServlet(
                UIFormulaireInvestissement.class,
                "/ui-form-investissement"
        );
        h.addServlet(UICoutAnnuelActivite.class, "/ui-cout-annuel-activite");
        h.addServlet(
                HandlerInvestissement.class,
                "/ajouter"
        );
        h.addServlet(UIFormulaireCoutAnnuelActivite.class, "/ui-form-cout-annuel-activite");
        h.addServlet(HandlerCoutAnnuelActivite.class, "/api/cout-annuel-activite");
        h.addServlet(ApiMontantAlloue.class, "/api-montant-alloue");
        h.addServlet(ApiProjetAlineas.class, "/api/projet-alineas");

        // -----------------------------------------------------
        // RÉAMÉNAGEMENTS
        // -----------------------------------------------------

        h.addServlet(UIReamenagement.class, "/ui-reamenagements");

        h.addServlet(
                UIFormulaireReamenagement.class,
                "/ui-form-reamenagement"
        );

        h.addServlet(
                HandlerReamenagement.class,
                "/handler-reamenagement"
        );

        h.addServlet(
                DashboardReamenagementServlet.class,
                "/dashboard-reamenagements"
        );

        h.addServlet(
                HandlerRapportsReamenagements.class,
                "/rapports-reamenagements"
        );

        h.addServlet(
                UIRapportsReamenagements.class,
                "/ui-rapports-reamenagements"
        );

        // -----------------------------------------------------
        // PROJETS
        // -----------------------------------------------------

        // Gestion des projets existants
        h.addServlet(
                UIProjet.class,
                "/ui-projet"
        );

        h.addServlet(
                HandlerProjet.class,
                "/handler-projet"
        );

        // Gestion des noms de projets
        h.addServlet(
                UINomProjet.class,
                "/ui-nom-projet"
        );

        h.addServlet(
                UIFormulaireNomProjet.class,
                "/ui-formulaire-nom-projet"
        );

        h.addServlet(
                HandlerNomProjet.class,
                "/handler-nom-projet"
        );
     

        // Fichier de configuration du favicon
        ServletHolder favicon = new ServletHolder(new FaviconServlet());
         h.addServlet(favicon, "/favicon.ico");
         h.addServlet(favicon, "/favicon-32.png");
         h.addServlet(favicon, "/apple-touch-icon.png");

        h.addServlet(
                ServletImpressionContrat.class,
                "/impression-contrat"
        );
        h.addServlet(
        ServletTelechargerContratPdf.class,
        "/telecharger-contrat-pdf"
);
h.addServlet(
                UIRapportActivites.class,
                "/ui-rapports-activites"
        );

        h.addServlet(
                UIFormulaireRapportActivites.class,
                "/ui-form-rapport-activites"
        );

        ServletHolder rapportActivitesHolder =
        new ServletHolder(new HandlerRapportActivites());

h.addServlet(rapportActivitesHolder, "/handler-rapport-activites");

rapportActivitesHolder.getRegistration().setMultipartConfig(
        new MultipartConfigElement(
                System.getProperty("java.io.tmpdir"),
                20L * 1024 * 1024,   // taille max d'un fichier
                25L * 1024 * 1024,   // taille max de la requête
                1024 * 1024          // seuil d'écriture sur disque
        )
);
h.addServlet(
        UIFormulairePrecisContrat.class,
        "/contrat-imprimer"
);
h.addServlet(
        ContratServlet.class,
        "/contrat-document"
);
h.addServlet(
        TelechargerDocumentActivite.class,
        "/telecharger-document-activite"
);

        h.addServlet(
                UIDashboardRapportActivites.class,
                "/ui-dashboard-rapport-activites"
        );
        h.addServlet(UIContrat.class, "/ui-contrats");
        h.addServlet(UIFormulaireContrat.class, "/ui-form-contrat");
        h.addServlet(HandlerContrat.class, "/handler-contrat");

        h.addServlet(
                UIContratDelivered.class,
                "/ui-contrats-delivered"
        );

        h.addServlet(UIBailleur.class, "/ui-bailleurs");
        h.addServlet(UIMinistere.class, "/ui-ministeres");
        h.addServlet(UIDepartement.class, "/ui-departements");

        h.addServlet(
                UIFormulaireBailleur.class,
                "/ui-formulaire-bailleur"
        );

        h.addServlet(
                HandlerBailleur.class,
                "/api/bailleurs"
        );

        h.addServlet(
                SupprimerBailleur.class,
                "/supprimer-bailleur"
        );

        // -----------------------------------------------------
        // MESSAGERIE
        // -----------------------------------------------------

        h.addServlet(UIMessagerie.class, "/ui-messagerie");
        h.addServlet(HandlerMessagerie.class, "/handler-messagerie");

        // -----------------------------------------------------
        // THÈMES
        // -----------------------------------------------------

        h.addServlet(
                HandlerThemeConfig.class,
                "/admin/parametres/theme"
        );

        // -----------------------------------------------------
        // AUTHENTIFICATION ET MOT DE PASSE
        // -----------------------------------------------------

        h.addServlet(
                ForgotPasswordServlet.class,
                "/forgot-password"
        );

        h.addServlet(
                ResetPasswordServlet.class,
                "/reset-password"
        );

        // -----------------------------------------------------
        // RAPPORTS ET ANALYSES
        // -----------------------------------------------------

        h.addServlet(HandlerRapports.class, "/handler-rapport");
        h.addServlet(ModuleAnalyses.class, "/ui-analyses");
        h.addServlet(UIRapports.class, "/ui-rapports");
// Rapport DASIP (consultation/filtrage, formulaire d'édition et handler)
        h.addServlet(HandlerRapportDasip.class, "/ui-rapport-dasip");
        h.addServlet(HandlerRapportDasip.class, "/ui-formulaire-rapport-dasip");
        h.addServlet(HandlerRapportDasip.class, "/handler-rapport-dasip");
        h.addServlet(HandlerRapportDasip.class, HandlerRapportDasip.PATH);
        // -----------------------------------------------------
        // TABLEAU DE DONNÉES
        // -----------------------------------------------------

        ServletHolder tableauHolder =
                new ServletHolder(new HandlerTableauDonnees());

        h.addServlet(tableauHolder, "/tableau-donnees");
        h.addServlet(tableauHolder, "/tableau-donnees/*");

        // -----------------------------------------------------
        // CARTOGRAPHIE
        // -----------------------------------------------------

        h.addServlet(
                new ServletHolder(new MapHaitiDirectServlet()),
                "/ui-map-haiti-direct"
        );

        h.addServlet(
                new ServletHolder(new GeoJsonServlet()),
                "/geojson/*"
        );

        // -----------------------------------------------------
        // GRAPHIQUES ET PRÉVISIONS
        // -----------------------------------------------------

        h.addServlet(
                new ServletHolder(new GraphiqueServlet()),
                "/graphique"
        );

        h.addServlet(
                new ServletHolder(new UIGraphiqueWeb()),
                "/ui-graphique-web"
        );

        h.addServlet(
                new ServletHolder(new UIPrevisionWeb()),
                "/ui-prevision-web"
        );

        h.addServlet(
                new ServletHolder(new UIPerformancesTechniciens()),
                "/ui-performances-techniciens"
        );

        h.addServlet(
                new ServletHolder(new UIAffaireTechnicienFormulaire()),
                "/ui-affaire-technicien-formulaire"
        );

// ✅ API REST du rapport (nouveau)
ServletHolder rapportApiHolder =
        new ServletHolder(new HandlerRapport());

h.addServlet(rapportApiHolder, "/api/rapport");
h.addServlet(rapportApiHolder, "/api/rapport/*");
        h.addServlet(
                new ServletHolder(new UIAffaireTechnicien()),
                "/ui-affaires-technicien"
        );



        h.addServlet(
                HandlerGuideConformite.class,
                "/admin/guide-conformite"
        );

        h.addServlet(
                HandlerGuideConformite.class,
                "/admin/guide-conformite/*"
        );

        h.addServlet(
                HandlerFicheRetour.class,
                "/admin/fiche-retour"
        );
        

        h.addServlet(
                HandlerFicheRetour.class,
                "/admin/fiche-retour/*"
        );

        // -----------------------------------------------------
        // RESSOURCES EXTERNES
        // -----------------------------------------------------

        h.addServlet(
                HandlerRessourcesExternes.class,
                "/handler-ressources-externes"
        );

        h.addServlet(
                HandlerRessourcesExternes.class,
                "/handler-ressources-externes/*"
        );

        // -----------------------------------------------------
        // CHARGEMENT DES FICHIERS
        // -----------------------------------------------------

        ServletHolder loadtzHolder =
                new ServletHolder(new HandlerLoadtz());

        h.addServlet(loadtzHolder, "/admin/loadtz");
        h.addServlet(loadtzHolder, "/admin/loadtz/*");

        loadtzHolder.getRegistration().setMultipartConfig(
                new MultipartConfigElement(
                        System.getProperty("java.io.tmpdir"),
                        50L * 1024 * 1024,
                        100L * 1024 * 1024,
                        1024 * 1024
                )
        );

        ServletHolder assignHolder =
                new ServletHolder(new HandlerAssignations());

        h.addServlet(assignHolder, "/admin/assignations");
        h.addServlet(assignHolder, "/admin/assignations/*");
    }
}