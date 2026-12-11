
import java.awt.Desktop;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.UnknownHostException;

public final class ApplicationUtils {

    private static String hostPrincipal = "localhost";

    private ApplicationUtils() {}

    public static void detecterConfigurationReseau() {
        String envHost = System.getenv("APP_HOST");

        if (envHost != null && !envHost.isBlank()) {
            hostPrincipal = envHost;
            System.out.println("🌐 Hôte principal (env): " + envHost);
            return;
        }

        String envMode = System.getenv("APP_MODE");

        if ("dev".equalsIgnoreCase(envMode)) {
            hostPrincipal = "localhost";
            System.out.println("🌐 Mode dev : localhost");
            return;
        }

        try {
            InetAddress.getByName("scolarite-local.intra");
            hostPrincipal = "scolarite-local.intra";
            System.out.println("🌐 DNS : scolarite-local.intra");
            return;
        } catch (UnknownHostException ignored) {}

        try {
            InetAddress ip = InetAddress.getLocalHost();

            if (!ip.isLoopbackAddress()) {
                hostPrincipal = ip.getHostAddress();
                System.out.println("🌐 IP : " + hostPrincipal);
            }
        } catch (UnknownHostException ignored) {}
    }

    public static void ouvrirNavigateur(String url) {
        try {
            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new URI(url));
            } else {
                System.out.println("🔗 Ouvrez : " + url);
            }
        } catch (IOException | URISyntaxException e) {
            System.out.println("🔗 Ouvrez : " + url);
        }
    }

}
