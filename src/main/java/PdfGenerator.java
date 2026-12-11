import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;

import jakarta.servlet.ServletContext;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.openhtmltopdf.util.XRLog;

public final class PdfGenerator {

    private PdfGenerator() {}

    public static void generer(String html, ByteArrayOutputStream out, String baseUrl)
            throws IOException {

        if (html == null || html.isBlank()) {
            throw new IllegalArgumentException("HTML vide");
        }

        XRLog.setLoggingEnabled(true);

        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useFastMode();

        if (baseUrl != null && !baseUrl.isBlank()) {
            System.out.println("[PdfGenerator] baseUrl = " + baseUrl);
        }

        builder.withHtmlContent(html, baseUrl);
        builder.toStream(out);
        builder.run();

        System.out.println("[PdfGenerator] ✅ PDF généré (" + out.size() + " octets)");
    }

    /**
     * ✅ Retourne une URL file:// absolue vers le dossier resources/ du classpath.
     *    NE retourne PLUS http://localhost:8080/resources/ (qui dépend du serveur).
     */
    public static String resoudreBaseUrl(ServletContext servletContext) {
        // 1) Chercher resources/ dans le classpath (fichier sur disque)
        try {
            URL url = servletContext.getResource("/resources/");
            if (url != null && "file".equals(url.getProtocol())) {
                String uri = url.toURI().toString();
                if (!uri.endsWith("/")) uri += "/";
                System.out.println("[PdfGenerator] baseUrl (file) = " + uri);
                return uri;
            }
        } catch (Exception e) {
            System.err.println("[PdfGenerator] classpath /resources/ KO : " + e.getMessage());
        }

        // 2) Fallback : target/classes/resources/
        try {
            Path p = Paths.get("target", "classes", "resources").toAbsolutePath();
            if (java.nio.file.Files.isDirectory(p)) {
                String uri = p.toUri().toString();
                if (!uri.endsWith("/")) uri += "/";
                System.out.println("[PdfGenerator] baseUrl (target) = " + uri);
                return uri;
            }
        } catch (Exception e) {
            System.err.println("[PdfGenerator] fallback target KO : " + e.getMessage());
        }

        System.err.println("[PdfGenerator] ❌ Aucune baseUrl file:// disponible");
        return null;
    }

    /**
     * ✅ Convertit une ressource du classpath en Data URI PNG.
     *    Utilisez ceci en priorité pour le logo : aucune dépendance au serveur.
     */
    public static String imageEnDataUri(String cheminClasspath) {
        if (cheminClasspath == null || cheminClasspath.isBlank()) return "";

        String chemin = cheminClasspath.startsWith("/")
                ? cheminClasspath
                : "/" + cheminClasspath;

        try (InputStream is = PdfGenerator.class.getResourceAsStream(chemin)) {
            if (is == null) {
                System.err.println("[PdfGenerator] Image introuvable : " + chemin);
                return "";
            }
            byte[] bytes = is.readAllBytes();
            // Vérifier le header PNG
            if (bytes.length < 8
                    || (bytes[0] & 0xFF) != 0x89 || bytes[1] != 'P'
                    || bytes[2] != 'N' || bytes[3] != 'G') {
                System.err.println("[PdfGenerator] ⚠️ Pas un PNG valide : " + chemin
                        + " (" + bytes.length + " octets)");
                return "";
            }
            String base64 = Base64.getEncoder().encodeToString(bytes);
            System.out.println("[PdfGenerator] Image Data URI : " + chemin
                    + " (" + bytes.length + " octets)");
            return "data:image/png;base64," + base64;
        } catch (IOException e) {
            System.err.println("[PdfGenerator] Erreur lecture image " + chemin
                    + " : " + e.getMessage());
            return "";
        }
    }
}