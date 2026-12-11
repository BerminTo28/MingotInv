import java.util.List;
import java.util.Map;

public class UILoadtz {


    public static String generateListe(List<Loadtz> fichiers,
                                       String userEmail,
                                       String csrf,
                                       String contextPath,
                                       Map<String, String> filtres,
                                       ThemeDefined theme) {
        String html = UILoadtzHtml.generateListe(fichiers, userEmail, csrf, contextPath, filtres);
        return injectThemeCss(html, theme);
    }

    public static String generateDetailAvecAssignations(Loadtz l,
                                                         List<AssignationLoadtz> assignations,
                                                         List<User> destinataires,
                                                         String userEmail,
                                                         String csrf,
                                                         String contextPath,
                                                         boolean peutAssigner,
                                                         boolean peutVoirAssignations,
                                                         ThemeDefined theme) {
        String html = UILoadtzHtml.generateDetailAvecAssignations(
                l, assignations, destinataires, userEmail, csrf,
                contextPath, peutAssigner, peutVoirAssignations);
        return injectThemeCss(html, theme);
    }


  public static String injectThemeCss(String html, ThemeDefined theme) {
    if (html == null || theme == null) return html;
    int idx = html.lastIndexOf("</style>");
    if (idx < 0) return html;

    String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());
    String errorRgb   = ThemeConfig.rgb(theme.get("error"));
    String successRgb = ThemeConfig.rgb(theme.get("success"));

    String inject = "\n"
        + theme.toCss()
        + ":root {\n"
        + "  --primary-rgb: " + primaryRgb + ";\n"
        + "  --error-rgb:   " + errorRgb   + ";\n"
        + "  --success-rgb: " + successRgb + ";\n"

        // -------- Alias principaux --------
        + "  --rouge:        var(--color-primary);\n"
        + "  --rouge-fonce:  var(--color-primary-hover);\n"
        + "  --rouge-clair:  var(--color-primary-subtle);\n"
        + "  --rouge-active: var(--color-primary-active);\n"

        // -------- Bleu institutionnel --------
        + "  --bleu:         var(--color-institutional-blue);\n"
        + "  --bleu-leger:   var(--color-institutional-blue-pale);\n"
        + "  --bleu-clair:   var(--color-institutional-blue-soft);\n"
        + "  --bleu-deep:    var(--color-institutional-blue-deep);\n"

        // -------- Sémantiques --------
        + "  --vert:         var(--color-success);\n"
        + "  --vert-clair:   var(--color-success-subtle);\n"
        + "  --orange:       var(--color-warning);\n"
        + "  --orange-clair: var(--color-warning-subtle);\n"

        // -------- Neutres --------
        + "  --gris-bg:      var(--color-background-alt);\n"
        + "  --gris-card:    var(--color-surface);\n"
        + "  --gris-border:  var(--color-border);\n"
        + "  --gris-divider: var(--color-divider);\n"
        + "  --gris-surface: var(--color-surface-alt);\n"
        + "  --gris-texte:   var(--color-text-secondary);\n"
        + "  --gris-fonce:   var(--color-text-primary);\n"
        + "  --txt-on-dark:  var(--color-text-on-primary);\n"

        // -------- Ombres boutons 3D (calculées) --------
        + "  --shadow-btn-dark:        color-mix(in srgb, var(--rouge-active) 70%, black);\n"
        + "  --shadow-btn-glow:        rgba(" + primaryRgb + ", 0.35);\n"
        + "  --shadow-btn-glow-strong: rgba(" + primaryRgb + ", 0.45);\n"
        + "  --shadow-focus:           rgba(" + primaryRgb + ", 0.15);\n"
        + "  --shadow-focus-strong:    rgba(" + primaryRgb + ", 0.25);\n"
        + "  --shadow-card:            0 6px 0 rgba(0,0,0,0.06), 0 12px 32px rgba(0,0,0,0.08);\n"
        + "  --shadow-card-soft:       0 3px 0 rgba(0,0,0,0.04), 0 6px 16px rgba(0,0,0,0.05);\n"

        // -------- Danger (utilisé par .action-btn-delete) --------
        + "  --danger-active:      var(--color-error-active);\n"
        + "  --danger-soft:        var(--color-error-subtle);\n"
        + "  --danger-dark:        color-mix(in srgb, var(--color-error-active) 70%, black);\n"
        + "  --danger-glow:        rgba(" + errorRgb + ", 0.35);\n"
        + "  --danger-glow-strong: rgba(" + errorRgb + ", 0.45);\n"
        + "}\n";

    return html.substring(0, idx) + inject + html.substring(idx);
}
  


    public static String generateListe(List<Loadtz> fichiers,
                                       String userEmail,
                                       String csrfToken,
                                       String contextPath) {
        return UILoadtzHtml.generateListe(fichiers, userEmail, csrfToken, contextPath);
    }

    public static String generateListe(List<Loadtz> fichiers,
                                       String userEmail,
                                       String csrfToken,
                                       String contextPath,
                                       Map<String, String> filtresActuels) {
        return UILoadtzHtml.generateListe(fichiers, userEmail, csrfToken, contextPath, filtresActuels);
    }

    public static String generateDetail(Loadtz l, String contextPath) {
        return UILoadtzHtml.generateDetail(l, contextPath);
    }

    public static String generateDetailAvecAssignations(Loadtz l,
                                                        List<AssignationLoadtz> assignations,
                                                        List<User> destinataires,
                                                        String userEmail,
                                                        String csrfToken,
                                                        String contextPath,
                                                        boolean peutAssigner,
                                                        boolean peutVoir) {
        return UILoadtzHtml.generateDetailAvecAssignations(
                l, assignations, destinataires, userEmail, csrfToken,
                contextPath, peutAssigner, peutVoir);
    }

    // ============================================================
    //  Délégations utilitaires (visibilité d'origine préservée)
    // ============================================================
    static String esc(String s) {
        return UILoadtzHtml.esc(s);
    }

    static String getStyles() {
        return UILoadtzHtml.getStyles();
    }

    static String getListStyles() {
        return UILoadtzHtml.getListStyles();
    }

    static String getDetailStyles() {
        return UILoadtzHtml.getDetailStyles();
    }
}