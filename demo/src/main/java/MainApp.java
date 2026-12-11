import java.sql.Connection;
import java.sql.SQLException;
import org.eclipse.jetty.server.Server;

public class MainApp {

    static final int PORT_PRINCIPAL =
            parsePort(System.getenv().getOrDefault("PORT", "8080"), 8080);
    static final int NGROK_API_PORT = 4040;
    static final long NGROK_TIMEOUT_MS = 15_000L;
    static final long NGROK_POLL_INTERVAL_MS = 250L;

    public static void main(String[] args) {

        long t0 = System.currentTimeMillis();
        System.out.println("=== Démarrage de l'application ===");

        boolean estSurCleverCloud = estEnvironnementCleverCloud();
        System.out.println("☁️ Environnement Clever Cloud détecté : " + estSurCleverCloud);

        boolean primaryConnected = initialiserBaseDeDonnees();
        ApplicationUtils.detecterConfigurationReseau();

        boolean ngrokDemande = !estSurCleverCloud && estNgrokDemande();
        boolean internetOk = ngrokDemande && internetDisponible();

        boolean derriereProxy = estSurCleverCloud || (ngrokDemande && internetOk && NgrokManager.estDerriereProxy());
        System.out.println("🌐 Mode proxy détecté : " + derriereProxy);
        System.out.println("🌐 ngrok demandé      : " + ngrokDemande);
        System.out.println("🌐 Internet disponible: " + (ngrokDemande ? internetOk : "non testé"));

        Server server;
        try {
            server = JettyServerConfig.construireServeurJetty(derriereProxy);
            server.start();

            System.out.println(
                    "🚀 Serveur Jetty démarré sur 0.0.0.0:" + PORT_PRINCIPAL + " (port=" + PORT_PRINCIPAL + ")");
            System.out.println(
                    "🔒 Cookie session : Secure=" + derriereProxy
                            + ", SameSite=" + (derriereProxy ? "None" : "Lax"));

        } catch (Exception e) {
            System.err.println("❌ Erreur Jetty : " + e.getMessage());
            e.printStackTrace();
            return;
        }

        boolean ngrokLance = false;

        if (!estSurCleverCloud && primaryConnected && ngrokDemande && internetOk) {

            NgrokManager.preparerNgrok();

            Thread ngrokThread = new Thread(NgrokManager::demarrerNgrok, "ngrok-start");
            ngrokThread.setDaemon(true);
            ngrokThread.start();

            NgrokManager.enregistrerShutdownHook(server);

            Thread browserThread = new Thread(
                    NgrokManager::ouvrirNavigateurIntelligent,
                    "open-browser");
            browserThread.setDaemon(true);
            browserThread.start();

            ngrokLance = true;

        } else if (!estSurCleverCloud && primaryConnected && ngrokDemande && !internetOk) {
            System.out.println("⚠️ ngrok demandé mais Internet indisponible — mode local uniquement.");
        }

        // Ouverture du navigateur uniquement en exécution locale (jamais en environnement cloud/headless)
        if (!estSurCleverCloud && !ngrokLance && !estModeHeadless()) {
            System.out.println("🔗 Mode local uniquement — ouverture du navigateur.");
            Thread localBrowserThread = new Thread(
                    () -> {
                        try {
                            ApplicationUtils.ouvrirNavigateur(
                                    "http://localhost:" + PORT_PRINCIPAL + "/login");
                        } catch (Exception ex) {
                            System.err.println("⚠️ Ouverture navigateur ignorée : " + ex.getMessage());
                        }
                    },
                    "open-browser-local"
            );
            localBrowserThread.setDaemon(true);
            localBrowserThread.start();
        }

        System.out.println(
                "✅ Application DASIP démarrée en "
                        + (System.currentTimeMillis() - t0) + " ms");

        try {
            server.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("=== Application DASIP arrêtée ===");
    }

    private static int parsePort(String raw, int fallback) {
        try {
            int p = Integer.parseInt(raw.trim());
            return (p > 0 && p <= 65535) ? p : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static boolean estEnvironnementCleverCloud() {
        String appId = System.getenv("APP_ID");
        if (appId != null && !appId.isBlank()) {
            return true;
        }
        String mysqlHost = System.getenv("MYSQL_ADDON_HOST");
        return mysqlHost != null && !mysqlHost.isBlank();
    }

    private static boolean estModeHeadless() {
        String headlessProp = System.getProperty("java.awt.headless");
        if ("true".equalsIgnoreCase(headlessProp)) {
            return true;
        }
        String headlessEnv = System.getenv("HEADLESS");
        return headlessEnv != null && ("1".equals(headlessEnv.trim()) || "true".equalsIgnoreCase(headlessEnv.trim()));
    }

    private static boolean estNgrokDemande() {
        String v = System.getenv("NGROK");
        if (v != null) {
            String s = v.trim().toLowerCase();
            if (s.equals("1") || s.equals("true") || s.equals("yes") || s.equals("on")) {
                return true;
            }
            if (s.equals("0") || s.equals("false") || s.equals("no") || s.equals("off")) {
                return false;
            }
        }
        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && appUrl.toLowerCase().startsWith("https://")) {
            return true;
        }
        return false;
    }

    private static boolean internetDisponible() {
        try {
            java.net.InetAddress.getByName("connect.ngrok-agent.com");
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean initialiserBaseDeDonnees() {
        try {
            DatabaseConnection dbConnection = DatabaseConnection.getInstance();
            System.out.println("✅ DatabaseConnection initialisé");

            try (Connection conn = dbConnection.getConnection()) {
                System.out.println(
                        "✅ Connexion active : "
                                + conn.getMetaData().getURL());
            }

            System.out.println("🔄 Migrations...");
            MigrationManager.initialiserBaseDeDonnees(dbConnection.getDataSource());
            System.out.println("✅ Migrations terminées");

            System.out.println("🔄 Vérification du premier administrateur...");
            DatabaseInitializer.initialiser();
            System.out.println("✅ Vérification de l'administrateur terminée");

            return true;

        } catch (SQLException e) {
            System.err.println("❌ Erreur DB : " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            System.err.println("❌ Erreur initialisation : " + e.getMessage());
            e.printStackTrace();
        }
        return false;
    }
}