import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * ✅ Utilitaire ngrok partagé entre Home et MainApp.
 */
public class NgrokHelper {

    private static final Logger LOGGER = Logger.getLogger(NgrokHelper.class.getName());
    private static volatile Process ngrokProcess;

    public static Process getNgrokProcess() { return ngrokProcess; }
    public static void setNgrokProcess(Process p) { ngrokProcess = p; }

    // ==================== API NGROK ====================

    public static String fetchNgrokTunnelsJson(int apiPort) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL("http://localhost:" + apiPort + "/api/tunnels").openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(800);
            conn.setReadTimeout(800);
            if (conn.getResponseCode() != 200) return null;
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                return sb.toString();
            }
        } catch (IOException e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static boolean ngrokTourneSurPort(String json, int expectedPort) {
        if (json == null) return false;
        Pattern p = Pattern.compile("\"addr\"\\s*:\\s*\"http://(?:localhost|127\\.0\\.0\\.1):(\\d+)\"");
        Matcher m = p.matcher(json);
        while (m.find()) {
            try { if (Integer.parseInt(m.group(1)) == expectedPort) return true; }
            catch (NumberFormatException ignored) {}
        }
        return false;
    }

    public static String getNgrokPublicUrl(int apiPort) {
        String json = fetchNgrokTunnelsJson(apiPort);
        if (json == null) return null;
        Pattern p = Pattern.compile("\"public_url\"\\s*:\\s*\"(https?://[^\"]+)\"");
        Matcher m = p.matcher(json);
        String fallback = null;
        while (m.find()) {
            String url = m.group(1);
            if (url.startsWith("https://")) return url;
            fallback = url;
        }
        return fallback;
    }

    // ✅ NOUVELLE MÉTHODE — récupère juste le host (sans https:// et sans port)
    public static String getNgrokPublicHost(int apiPort) {
        String url = getNgrokPublicUrl(apiPort);
        if (url == null || url.isBlank()) return null;
        String host = url.replaceFirst("^https?://", "");
        int i = host.indexOf(':');
        return i < 0 ? host : host.substring(0, i);
    }

    // ==================== GESTION PROCESSUS ====================

    public static void tuerTousLesNgrok() {
        try {
            String os = System.getProperty("os.name").toLowerCase();
            if (os.contains("win")) {
                Process p = new ProcessBuilder("taskkill", "/F", "/IM", "ngrok.exe")
                        .redirectErrorStream(true).start();
                p.waitFor(3, TimeUnit.SECONDS);
            } else {
                Process p = new ProcessBuilder("pkill", "-f", "ngrok").start();
                p.waitFor(3, TimeUnit.SECONDS);
            }
        } catch (IOException | InterruptedException e) {
            LOGGER.fine(() -> "Aucun ngrok à tuer: " + e.getMessage());
        } finally {
            ngrokProcess = null;
        }
    }

    public static void attendrePortLibre(int port, long timeoutMs) {
        final CountDownLatch latch = new CountDownLatch(1);
        final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "port-wait");
            t.setDaemon(true);
            return t;
        });

        try {
            scheduler.scheduleAtFixedRate(() -> {
                if (isPortLibre(port)) latch.countDown();
            }, 0, 200, TimeUnit.MILLISECONDS);
            latch.await(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            scheduler.shutdownNow();
        }
    }

    public static boolean isPortLibre(int port) {
        try (ServerSocket s = new ServerSocket(port)) {
            s.setReuseAddress(true);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static String attendreNgrok(int apiPort, int expectedPort, long timeoutMs) {
        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<String> urlRef = new AtomicReference<>();
        final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ngrok-wait");
            t.setDaemon(true);
            return t;
        });

        try {
            scheduler.scheduleAtFixedRate(() -> {
                String j = fetchNgrokTunnelsJson(apiPort);
                if (ngrokTourneSurPort(j, expectedPort)) {
                    String url = getNgrokPublicUrl(apiPort);
                    if (url != null) {
                        urlRef.set(url);
                        latch.countDown();
                    }
                }
            }, 0, 500, TimeUnit.MILLISECONDS);

            boolean ok = latch.await(timeoutMs, TimeUnit.MILLISECONDS);
            return ok ? urlRef.get() : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            scheduler.shutdownNow();
        }
    }

    // ==================== RECHERCHE EXÉCUTABLE ====================

    public static String trouverNgrokExecutable() {
        String path = trouverNgrok();
        if (path != null) return path;

        try {
            Process p = new ProcessBuilder("ngrok", "--version").redirectErrorStream(true).start();
            if (p.waitFor(3, TimeUnit.SECONDS) && p.exitValue() == 0) return "ngrok";
        } catch (IOException | InterruptedException ignored) {}

        return null;
    }

    public static String trouverNgrok() {
        String userHome = System.getProperty("user.home");
        String userDir = System.getProperty("user.dir");

        List<String> searchPaths = new ArrayList<>();
        searchPaths.add(userHome + "\\OneDrive\\Users\\mingo\\Desktop\\inconshreveable-ngrok-09cd37a\\ngrok.exe");
        searchPaths.add(userHome + "\\OneDrive\\Desktop\\inconshreveable-ngrok-09cd37a\\ngrok.exe");
        searchPaths.add(userHome + "\\Desktop\\inconshreveable-ngrok-09cd37a\\ngrok.exe");
        searchPaths.add(userHome + "\\Desktop\\ngrok\\ngrok.exe");
        searchPaths.add(userHome + "\\ngrok\\ngrok.exe");
        searchPaths.add(userHome + "\\AppData\\Local\\ngrok\\ngrok.exe");
        searchPaths.add(userHome + "\\AppData\\Local\\Programs\\ngrok\\ngrok.exe");
        searchPaths.add(userHome + "\\Downloads\\ngrok\\ngrok.exe");
        searchPaths.add(userHome + "\\Downloads\\ngrok-v3-stable-windows-amd64\\ngrok.exe");
        searchPaths.add("C:\\ngrok\\ngrok.exe");
        searchPaths.add("C:\\Program Files\\ngrok\\ngrok.exe");
        searchPaths.add(userDir + "\\ngrok.exe");
        searchPaths.add(userDir + "\\ngrok\\ngrok.exe");
        searchPaths.add(userDir + "\\tools\\ngrok\\ngrok.exe");

        for (String path : searchPaths) {
            if (path == null || path.isBlank()) continue;
            try {
                Path p = Paths.get(path);
                if (Files.exists(p) && Files.isRegularFile(p) && Files.isReadable(p)) {
                    return p.toString();
                }
            } catch (Exception ignored) {}
        }

        for (Path base : new Path[] { Paths.get(userHome), Paths.get(userDir) }) {
            try (Stream<Path> paths = Files.find(base, 3,
                    (p, attrs) -> Files.isRegularFile(p)
                            && p.getFileName().toString().equalsIgnoreCase("ngrok.exe"))) {
                Optional<Path> result = paths.findFirst();
                if (result.isPresent()) {
                    String s = result.get().toString().toLowerCase();
                    if (s.contains("windowsapps")) continue;
                    return result.get().toString();
                }
            } catch (Exception ignored) {}
        }

        return null;
    }

    // ==================== AFFICHAGE ====================
    /** Surcharge pratique : port API ngrok par défaut = 4040. */
    public static String getNgrokPublicHost() {
        return getNgrokPublicHost(4040);
    }
    public static void afficherUrlPublique(String url, int port, int apiPort) {
        System.out.println();
        System.out.println("📢 ==================================================");
        System.out.println("📢  LIEN PUBLIC NGROK  : " + url);
        System.out.println("📢  SERVEUR LOCAL      : http://localhost:" + port);
        System.out.println("📢  INTERFACE NGROK    : http://localhost:" + apiPort);
        System.out.println("📢 ==================================================");
        System.out.println();
    }
}