import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.eclipse.jetty.server.handler.ResourceHandler;
import org.eclipse.jetty.util.resource.Resource;

public class StaticFileHandler {

    public static ResourceHandler getResourceHandler() {
        ResourceHandler resourceHandler = new ResourceHandler();
        resourceHandler.setDirectoriesListed(false);

        System.out.println("[StaticFileHandler] ───── Configuration ─────");

        String userDir = System.getProperty("user.dir");
        System.out.println("[StaticFileHandler] user.dir = " + userDir);

        // ✅ Chemins absolus basés sur user.dir
        Path[] candidats = {
                Paths.get(userDir, "target", "classes"),
                Paths.get(userDir, "src", "main", "resources"),
                Paths.get(userDir, "src", "main", "webapp", "resources"),
                Paths.get(userDir, "src", "main", "webapp")
        };

        for (Path dossier : candidats) {
            if (Files.isDirectory(dossier)) {
                try {
                    resourceHandler.setBaseResource(
                            Resource.newResource(dossier.toAbsolutePath().toString()));
                    System.out.println("[StaticFileHandler] ✅ Base resource = "
                            + dossier.toAbsolutePath());
                    listerFichiers(dossier);
                    System.out.println("[StaticFileHandler] ───── OK ─────\n");
                    return resourceHandler;
                } catch (IOException e) {
                    System.err.println("[StaticFileHandler] ⚠️ Impossible d'utiliser '"
                            + dossier + "' : " + e.getMessage());
                }
            } else {
                System.out.println("[StaticFileHandler] ⏭️ Ignoré (inexistant) : " + dossier);
            }
        }

        // Fallback classpath
        try {
            URL url = StaticFileHandler.class.getClassLoader().getResource("");
            if (url != null) {
                resourceHandler.setBaseResource(Resource.newResource(url.toURI()));
                System.out.println("[StaticFileHandler] ✅ Base resource (classpath) = "
                        + url.toURI());
                return resourceHandler;
            }
        } catch (IOException | URISyntaxException e) {
            System.err.println("[StaticFileHandler] ❌ classpath KO : " + e.getMessage());
        }

        System.err.println("[StaticFileHandler] ❌❌❌ AUCUN DOSSIER TROUVÉ !");
        return resourceHandler;
    }

    private static void listerFichiers(Path dossier) {
        try (var stream = Files.list(dossier)) {
            System.out.println("[StaticFileHandler] Fichiers détectés dans ce dossier :");
            stream.limit(10).forEach(f -> {
                String nom = f.getFileName().toString();
                System.out.println("   - " + nom + (Files.isDirectory(f) ? "/" : ""));
            });
        } catch (IOException e) {
            // silencieux
        }
    }
}