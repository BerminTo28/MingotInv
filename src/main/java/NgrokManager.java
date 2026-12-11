import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.jetty.server.Server;

public final class NgrokManager {

    private static final AtomicBoolean shuttingDown = new AtomicBoolean(false);
    private static final long PROXY_CACHE_TTL_MS = 30_000L;
    private static volatile Boolean proxyCache = null;
    private static volatile long    proxyCacheAt = 0L;

    private NgrokManager() {}


    public static boolean estDerriereProxy() {
        long now = System.currentTimeMillis();
        Boolean cached = proxyCache;
        if (cached != null && (now - proxyCacheAt) < PROXY_CACHE_TTL_MS) {
            return cached;
        }
        boolean result = calculerEstDerriereProxy();
        proxyCache   = result;
        proxyCacheAt = now;
        return result;
    }

    private static boolean calculerEstDerriereProxy() {
        String ngrok = System.getenv("NGROK");
        if (ngrok != null && !ngrok.isBlank()) return true;

        String appUrl = System.getenv("APP_URL");
        if (appUrl != null && appUrl.toLowerCase().startsWith("https://")) return true;

        try {
            String json = NgrokHelper.fetchNgrokTunnelsJson(MainApp.NGROK_API_PORT);
            if (json != null && NgrokHelper.ngrokTourneSurPort(json, MainApp.PORT_PRINCIPAL)) {
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

 public static void invaliderCacheProxy() {
        proxyCache = null;
        proxyCacheAt = 0L;
    }


    public static void enregistrerShutdownHook(Server server) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (!shuttingDown.compareAndSet(false, true)) return;
            System.out.println("🛑 Arrêt...");
            try {
                NgrokHelper.tuerTousLesNgrok();
                System.out.println("✅ Ngrok arrêté");
            } catch (Exception ignored) {}
            try {
                if (server != null && server.isRunning()) {
                    server.stop();
                    System.out.println("✅ Jetty arrêté");
                }
            } catch (Exception ignored) {}
        }, "shutdown-hook"));
    }


    public static void preparerNgrok() {
        String json = NgrokHelper.fetchNgrokTunnelsJson(MainApp.NGROK_API_PORT);
        if (json == null) return;

        if (NgrokHelper.ngrokTourneSurPort(json, MainApp.PORT_PRINCIPAL)) {
            System.out.println("✅ Ngrok déjà actif sur le port " + MainApp.PORT_PRINCIPAL);
            invaliderCacheProxy();
            return;
        }

        System.out.println("⚠️ Ngrok sur mauvais port. Arrêt...");
        NgrokHelper.tuerTousLesNgrok();
        NgrokHelper.attendrePortLibre(MainApp.NGROK_API_PORT, 3000);
    }

    public static void demarrerNgrok() {
        System.out.println("🚀 Démarrage ngrok...");

        String json = NgrokHelper.fetchNgrokTunnelsJson(MainApp.NGROK_API_PORT);
        if (NgrokHelper.ngrokTourneSurPort(json, MainApp.PORT_PRINCIPAL)) {
            String url = NgrokHelper.getNgrokPublicUrl(MainApp.NGROK_API_PORT);
            if (url != null) NgrokHelper.afficherUrlPublique(url, MainApp.PORT_PRINCIPAL, MainApp.NGROK_API_PORT);
            invaliderCacheProxy();
            return;
        }

        String command = NgrokHelper.trouverNgrokExecutable();
        if (command == null) {
            System.out.println("📌 Ngrok non trouvé. Lancez : ngrok http " + MainApp.PORT_PRINCIPAL);
            return;
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(
                    command, "http", String.valueOf(MainApp.PORT_PRINCIPAL),
                    "--log=stdout");
            pb.redirectErrorStream(true);

            Process ngrokProcess = pb.start();
            NgrokHelper.setNgrokProcess(ngrokProcess);

            Thread logReader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(
                        new InputStreamReader(ngrokProcess.getInputStream()))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        System.out.println("[ngrok] " + line);
                    }
                } catch (IOException ignored) {}
            }, "ngrok-log-reader");
            logReader.setDaemon(true);
            logReader.start();

            String publicUrl = attendreNgrokRobuste(MainApp.NGROK_API_PORT, MainApp.PORT_PRINCIPAL, MainApp.NGROK_TIMEOUT_MS);
            if (publicUrl != null) {
                NgrokHelper.afficherUrlPublique(publicUrl, MainApp.PORT_PRINCIPAL, MainApp.NGROK_API_PORT);
                invaliderCacheProxy();
            } else {
                System.out.println("⚠️ Ngrok ne répond pas après " + (MainApp.NGROK_TIMEOUT_MS / 1000) + "s — mode local uniquement.");
            }

        } catch (IOException e) {
            System.err.println("❌ Erreur ngrok : " + e.getMessage());
        }
    }

    private static String attendreNgrokRobuste(int apiPort, int ciblePort, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            try {
                String json = NgrokHelper.fetchNgrokTunnelsJson(apiPort);
                if (json != null && NgrokHelper.ngrokTourneSurPort(json, ciblePort)) {
                    String url = NgrokHelper.getNgrokPublicUrl(apiPort);
                    if (url != null && !url.isBlank()) return url;
                }
            } catch (Exception ignored) {}
            try {
                Thread.sleep(MainApp.NGROK_POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }
        return null;
    }

    public static void ouvrirNavigateurIntelligent() {

        String localUrl = "http://localhost:" + MainApp.PORT_PRINCIPAL + "/";
        System.out.println("🌐 Ouverture locale immédiate : " + localUrl);
        try {
            ApplicationUtils.ouvrirNavigateur(localUrl);
        } catch (Exception e) {
            System.err.println("⚠️ Impossible d'ouvrir le navigateur : " + e.getMessage());
        }
        Thread t = new Thread(() -> {
            String url = attendreNgrokRobuste(
                    MainApp.NGROK_API_PORT, MainApp.PORT_PRINCIPAL,
                    MainApp.NGROK_TIMEOUT_MS);
            if (url != null && !url.isBlank()) {
                System.out.println("📢 URL publique ngrok disponible : " + url);
                invaliderCacheProxy();
            } else {
                System.out.println("ℹ️  Ngrok indisponible — mode local uniquement.");
            }
        }, "ngrok-url-display");
        t.setDaemon(true);
        t.start();
    }
}