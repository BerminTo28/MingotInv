import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import jakarta.servlet.http.Part;

public final class StockageDocuments {

    private static final Logger LOGGER =
            Logger.getLogger(StockageDocuments.class.getName());

    public static final long MAX_BYTES = 20L * 1024 * 1024; // 20 Mo

    public static final Set<String> EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "csv",
            "ppt", "pptx", "odt", "ods", "txt",
            "java", "zip", "png", "jpg", "jpeg");

    public static final String ACCEPT = "." + String.join(",.", EXTENSIONS);

    // Dossier configurable : -Ddasip.upload.dir=D:/dasip/uploads
    private static final Path DOSSIER = Paths.get(
            System.getProperty("dasip.upload.dir", "uploads/rapports-activites"))
            .toAbsolutePath().normalize();

    private static final Pattern STOCKE = Pattern.compile(
            "^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}__[A-Za-z0-9._-]{1,100}$");

    private StockageDocuments() {}

    /** Enregistre le fichier. Retourne le nom stocké, ou null si aucun fichier envoyé. */
    public static String sauvegarder(Part part) throws IOException {
        if (part == null || part.getSize() == 0) return null;

        String original = part.getSubmittedFileName();
        if (original == null || original.isBlank()) return null;

        if (part.getSize() > MAX_BYTES) {
            throw new IllegalArgumentException("Fichier trop volumineux (maximum 20 Mo).");
        }

        String nom = Paths.get(original.replace('\\', '/')).getFileName().toString();
        nom = nom.replaceAll("[^A-Za-z0-9._-]", "_");

        int point = nom.lastIndexOf('.');
        String ext = point >= 0 ? nom.substring(point + 1).toLowerCase(Locale.ROOT) : "";
        if (!EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("Type de fichier non autorisé : ." + ext);
        }
        if (nom.length() > 100) {
            nom = nom.substring(0, 100 - ext.length() - 1) + "." + ext;
        }

        String stocke = UUID.randomUUID() + "__" + nom;

        Files.createDirectories(DOSSIER);
        Path cible = DOSSIER.resolve(stocke).normalize();
        if (!cible.startsWith(DOSSIER)) {
            throw new IllegalArgumentException("Nom de fichier invalide.");
        }
        try (InputStream in = part.getInputStream()) {
            Files.copy(in, cible, StandardCopyOption.REPLACE_EXISTING);
        }
        return stocke;
    }

    public static void supprimer(String nomStocke) {
        Path p = resoudre(nomStocke);
        if (p == null) return;
        try {
            Files.deleteIfExists(p);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Suppression du fichier impossible : " + nomStocke, e);
        }
    }

    public static Path resoudre(String nomStocke) {
        if (!estFichierStocke(nomStocke)) return null;
        Path p = DOSSIER.resolve(nomStocke).normalize();
        return p.startsWith(DOSSIER) ? p : null;
    }

    public static boolean estFichierStocke(String valeur) {
        return valeur != null && STOCKE.matcher(valeur).matches();
    }

    public static String nomAffiche(String valeur) {
        if (valeur == null) return "";
        int i = valeur.indexOf("__");
        return estFichierStocke(valeur) && i > 0 ? valeur.substring(i + 2) : valeur;
    }

    public static String contentDisposition(String nomAffiche) {
        String enc = URLEncoder.encode(nomAffiche, StandardCharsets.UTF_8).replace("+", "%20");
        return "attachment; filename=\"" + nomAffiche.replace("\"", "") + "\"; filename*=UTF-8''" + enc;
    }
}