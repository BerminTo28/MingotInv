import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Utilitaires partagés pour le dashboard des réaménagements :
 * échappement HTML/JSON, conversion JSON, résolution du thème, variables CSS,
 * formatage, logique d'agrégation, catalogue ministères, libellés alinéas/articles.
 */
public final class GraphiqueOthers {

    private static final Logger LOGGER = Logger.getLogger(GraphiqueOthers.class.getName());

    public static final String MES_MONTANT  = "Montant transféré";
    public static final String MES_NOMBRE   = "Nombre de transferts";
    public static final String TYPE_TOUS    = "Tous";
    public static final String NON_RATTACHE = "Non rattaché";

    public static final String[] PALETTE_KEYS = {
        "chart-1", "chart-2", "chart-3", "chart-4", "chart-5", "chart-6", "chart-7", "chart-8",
        "indigo", "teal", "pink", "lime", "purple", "orange", "cyan"
    };

    private GraphiqueOthers() {
    
    }

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                .replace("</", "<\\/");
    }

    public static String safe(String s, String def) { return (s == null || s.isBlank()) ? def : s; }

    public static String trimOrEmpty(String s) { return s == null ? "" : s.trim(); }

    public static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max - 1) + "…" : s;
    }


    public static String jsonStrings(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(escapeJson(list.get(i))).append("\"");
        }
        return sb.append("]").toString();
    }

    public static String jsonNumbers(List<Double> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(list.get(i));
        }
        return sb.append("]").toString();
    }

    public static String jsonObject(Map<String, String> rawValues) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : rawValues.entrySet()) {
            if (!first) sb.append(",");
            first = false;
            sb.append("\"").append(e.getKey()).append("\":").append(e.getValue());
        }
        return sb.append("}").toString();
    }

    public static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible, thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

    public static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        StringBuilder sb = new StringBuilder(2048);
        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");

        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-clair:").append(ThemeConfig.eclaircir(primary, 0.50)).append(";\n");
        sb.append("  --primaire-leger:").append(dark
                ? ThemeConfig.assombrir(primary, 0.70)
                : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");

        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --secondaire-fonce:").append(dark
                ? ThemeConfig.eclaircir(accent, 0.25)
                : ThemeConfig.assombrir(accent, 0.25)).append(";\n");

        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");
        sb.append("  --warning:").append(cfg.get("warning")).append(";\n");
        sb.append("  --warning-subtle:").append(cfg.get("warning-subtle")).append(";\n");
        sb.append("  --warning-active:").append(cfg.get("warning-active")).append(";\n");
        sb.append("  --info:").append(cfg.get("info")).append(";\n");
        sb.append("  --info-subtle:").append(cfg.get("info-subtle")).append(";\n");
        sb.append("  --info-active:").append(cfg.get("info-active")).append(";\n");

        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");

        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("  --thead-text:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");
        return sb.toString();
    }

    public static String typeOf(Reamenagement r) {
        return (r != null && r.getType() != null) ? r.getType().name() : "INTRA";
    }

    public static Integer entiteDe(Map<String, Integer> map, String projetId) {
        return projetId == null ? null : map.get(projetId.trim());
    }

    public static String code4(int entite) {
        return String.format("%04d", entite);
    }

    public static double poids(boolean count, long montant) {
        return count ? 1.0 : (double) montant;
    }

    public static int countType(List<Reamenagement> list, String type) {
        int n = 0;
        for (Reamenagement r : list) if (type.equals(typeOf(r))) n++;
        return n;
    }

    public static String libelleMin(Map<String, String> sigles, String code) {
        if (code == null || code.isEmpty()) return NON_RATTACHE;
        return sigles.getOrDefault(code, code);
    }

    public static String alineaLabel(int alinea) {
        String lib = null;
        try { lib = Constantes.getArticleLibelle(alinea / 100); } catch (RuntimeException ignored) { }
        String base = String.valueOf(alinea);
        return truncate((lib != null && !lib.isBlank()) ? base + " · " + lib : base, 38);
    }

    public static String articleLabel(int article) {
        String lib = null;
        try { lib = Constantes.getArticleLibelle(article); } catch (RuntimeException ignored) { }
        return truncate((lib != null && !lib.isBlank()) ? lib : "Article " + article, 32);
    }

    public static <K> List<K> topKeys(Map<K, Double> a, Map<K, Double> b, int n) {
        Map<K, Double> sum = new LinkedHashMap<>();
        a.forEach((k, v) -> sum.merge(k, v, Double::sum));
        b.forEach((k, v) -> sum.merge(k, v, Double::sum));
        List<K> keys = new ArrayList<>(sum.keySet());
        keys.sort((x, y) -> Double.compare(sum.get(y), sum.get(x)));
        return keys.size() > n ? new ArrayList<>(keys.subList(0, n)) : keys;
    }

    public static <K> List<Double> valuesFor(Map<K, Double> m, List<K> keys) {
        List<Double> out = new ArrayList<>();
        for (K k : keys) out.add(m.getOrDefault(k, 0.0));
        return out;
    }

    public static int hHeight(int n) {
        return Math.max(220, 80 + n * 46);
    }

    public static String fmtInt(long v) {
        return String.format(Locale.FRANCE, "%,d", v);
    }

    public static String fmtCompact(long v) {
        double a = Math.abs((double) v);
        if (a >= 1e9) return String.format(Locale.FRANCE, "%.2f Md", v / 1e9);
        if (a >= 1e6) return String.format(Locale.FRANCE, "%.2f M", v / 1e6);
        if (a >= 1e3) return String.format(Locale.FRANCE, "%.1f k", v / 1e3);
        return fmtInt(v);
    }

    public static String whitelist(String value, Collection<String> allowed, String def) {
        return (value != null && allowed.contains(value)) ? value : def;
    }

    public static Integer parseIntOrNull(String s) {
        if (s == null || s.isBlank()) return null;
        try { return Integer.valueOf(s.trim()); }
        catch (NumberFormatException e) { return null; }
    }
}