
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class ConversionDate {

    public static final DateTimeFormatter FORMAT_JJ_MM_YYYY =
            DateTimeFormatter.ofPattern("dd-MM-uuuu")
                             .withResolverStyle(ResolverStyle.STRICT);

    private ConversionDate() {

    }


    public static LocalDate parser(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            throw new IllegalArgumentException("La date ne peut pas être vide.");
        }
        String valeur = dateStr.trim();
        if (valeur.length() != 10) {
            throw new IllegalArgumentException(
                    "Format invalide ('" + valeur + "'). Attendu : jj-mm-yyyy."
            );
        }
        try {
            return LocalDate.parse(valeur, FORMAT_JJ_MM_YYYY);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Date invalide ou mal formatée ('" + valeur + "'). Attendu : jj-mm-yyyy.", e
            );
        }
    }

    public static String formater(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("La date ne peut pas être nulle.");
        }
        return date.format(FORMAT_JJ_MM_YYYY);
    }

    public static boolean estValide(String dateStr) {
        try {
            parser(dateStr);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }


    public static String depuisSqlDate(java.sql.Date sqlDate) {
        if (sqlDate == null) {
            return null;
        }
        return formater(sqlDate.toLocalDate());
    }


    public static java.sql.Date versSqlDate(String dateStr) {
        return java.sql.Date.valueOf(parser(dateStr));
    }
}