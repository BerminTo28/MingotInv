import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class UIGuideConformiteUtils {

    private UIGuideConformiteUtils() {
    }

    public static String statCard(String label, String value, String color, String icon) {
        String classe = switch (safe(color).toLowerCase(Locale.ROOT)) {
            case "green", "success" -> "stat-success";
            case "orange", "warning" -> "stat-warning";
            case "red", "danger" -> "stat-danger";
            default -> "stat-neutral";
        };

        return """
            <article class="gc-stat-card %s">
                <div class="gc-stat-icon"><i class="fa-solid %s"></i></div>
                <div class="gc-stat-content">
                    <span class="gc-stat-label">%s</span>
                    <strong class="gc-stat-value">%s</strong>
                </div>
            </article>
            """.formatted(
                classe,
                echapperAttribut(safe(icon)),
                echapper(label),
                echapper(value)
        );
    }

    public static String getBadgeEtape(int etape) {
        String classe = switch (etape) {
            case 40 -> "badge-warning";
            case 60 -> "badge-success";
            default -> "badge-neutral";
        };
        return "<span class=\"gc-badge " + classe + "\">Étape " + etape + "</span>";
    }

    public static String getBadgeConclusion(String conclusion) {
        String valeur = safe(conclusion).trim().toUpperCase(Locale.ROOT);

        return switch (valeur) {
            case "OUI" -> """
                <span class="gc-badge badge-success">
                    <i class="fa-solid fa-circle-check"></i> Conforme
                </span>
                """;
            case "NON" -> """
                <span class="gc-badge badge-danger">
                    <i class="fa-solid fa-circle-xmark"></i> Non conforme
                </span>
                """;
            case "RESERVES", "RÉSERVES" -> """
                <span class="gc-badge badge-warning">
                    <i class="fa-solid fa-triangle-exclamation"></i> Avec réserves
                </span>
                """;
            default -> """
                <span class="gc-badge badge-neutral">
                    <i class="fa-regular fa-clock"></i> En attente
                </span>
                """;
        };
    }

    public static String getLibelleConclusion(String conclusion) {
        String valeur = safe(conclusion).trim().toUpperCase(Locale.ROOT);
        return switch (valeur) {
            case "OUI" -> "Conforme";
            case "NON" -> "Non conforme";
            case "RESERVES", "RÉSERVES" -> "Avec réserves";
            default -> valeur.isEmpty() ? "En attente" : valeur;
        };
    }

    public static boolean estConforme(String conclusion) {
        return "OUI".equalsIgnoreCase(safe(conclusion).trim());
    }

    public static boolean estNonConforme(String conclusion) {
        return "NON".equalsIgnoreCase(safe(conclusion).trim());
    }

    public static boolean avecReserves(String conclusion) {
        String valeur = safe(conclusion).trim();
        return "RESERVES".equalsIgnoreCase(valeur) || "RÉSERVES".equalsIgnoreCase(valeur);
    }

    public static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String echapperAttribut(String s) {
        return echapper(s);
    }

    public static String echapperJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("</", "<\\/");
    }

    public static String encoderUrl(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String safe(String valeur) {
        return valeur == null ? "" : valeur;
    }
}