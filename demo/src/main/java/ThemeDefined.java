import java.util.Map;
import java.util.Objects;


public class ThemeDefined {

    private final ThemeConfig config;
    public ThemeDefined() {
        this.config = new ThemeConfig();
    }

    public ThemeDefined(ThemeConfig config) {
        this.config = (config != null) ? config : new ThemeConfig();
    }

    public ThemeDefined(String primaire, String accent, String danger) {
        this(primaire, accent, danger, ThemeConfig.Mode.LIGHT);
    }

    public ThemeDefined(String primaire, String accent, String danger, ThemeConfig.Mode mode) {
        this.config = new ThemeConfig(mode);
        setPrimaire(primaire);
        setAccent(accent);
        setDanger(danger);
    }


    public String getPrimaire()               { return config.get("primary"); }
    public void   setPrimaire(String value)   { config.set("primary", value); }

    public String getAccent()                 { return config.get("accent"); }
    public void   setAccent(String value)     { config.set("accent", value); }

    public String getDanger()                 { return config.get("error"); }
    public void   setDanger(String value)     { config.set("error", value); }


    public String get(String name)                    { return config.get(name); }
    public ThemeDefined set(String name, String v)    { config.set(name, v); return this; }

    public Map<String, String> getColors()            { return config.getColors(); }
    public String toCss()                             { return config.toCss(); }

    public boolean isOverridden(String name)          { return config.isOverridden(name); }
    public Map<String, String> getOverrides()         { return config.getOverrides(); }


    public ThemeConfig.Mode getMode()                 { return config.getMode(); }
    public void setMode(ThemeConfig.Mode mode)        { config.setMode(mode); }
    public ThemeConfig.Mode toggle()                  { return config.toggle(); }


    public ThemeConfig toThemeConfig() {
        return config;
    }


    public ThemeConfig copyThemeConfig() {
        ThemeConfig copy = new ThemeConfig(config.getMode());
        copy.setAll(config.getOverrides());
        return copy;
    }

    public static ThemeDefined fromThemeConfig(ThemeConfig c) {
        return new ThemeDefined(c);
    }

    public static ThemeDefined parDefaut() {
        return new ThemeDefined();
    }

    public static ThemeDefined depuisSaisie(String primaire, String accent, String danger) {
        return new ThemeDefined(primaire, accent, danger);
    }

    public static ThemeDefined depuisSaisie(String primaire, String accent, String danger,
                                            ThemeConfig.Mode mode) {
        return new ThemeDefined(primaire, accent, danger, mode);
    }

    public static ThemeDefined depuisMap(Map<String, String> values, ThemeConfig.Mode mode) {
        return new ThemeDefined(ThemeConfig.fromMap(values, mode));
    }

    public static String eclaircir(String hex, double ratio) {
        return ThemeConfig.eclaircir(hex, ratio);
    }

    public static String assombrir(String hex, double ratio) {
        return ThemeConfig.assombrir(hex, ratio);
    }

    public static String rgb(String hex) {
        return ThemeConfig.rgb(hex);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ThemeDefined)) return false;
        ThemeDefined that = (ThemeDefined) o;
        return Objects.equals(config.getMode(), that.config.getMode())
                && Objects.equals(config.getOverrides(), that.config.getOverrides());
    }

    @Override
    public int hashCode() {
        return Objects.hash(config.getMode(), config.getOverrides());
    }

}