import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FormatDateRapport {

    private static final Pattern MOTIF_EXERCICE = Pattern.compile("^(\\d{3}(\\d))-(\\d{3}(\\d))$");

    private FormatDateRapport() {
    }


    public static boolean estValide(String valeur) {
        if (valeur == null) return false;
        String v = valeur.trim();
        Matcher m = MOTIF_EXERCICE.matcher(v);
        if (!m.matches()) return false;

        int anneeDebut = Integer.parseInt(m.group(1));
        int x = Integer.parseInt(m.group(2));
        int anneeFin = Integer.parseInt(m.group(3));
        int y = Integer.parseInt(m.group(4));

        int yAttendu = (x + 1) % 10;
        return (anneeFin == anneeDebut + 1) && (y == yAttendu);
    }

    public static String normaliserOuErreur(String valeur) {
        if (!estValide(valeur)) {
            throw new IllegalArgumentException(
                    "Date/exercice invalide (« " + valeur + " »). Format attendu : xxxx-xxxy avec y = x + 1 (ex. : 2025-2026).");
        }
        return valeur.trim();
    }
}