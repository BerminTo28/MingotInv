import java.util.AbstractMap;
import java.util.List;

public final class UIRessourcesExternes {

    private UIRessourcesExternes() {
    }

    public static String generatePage(User currentUser,
                                      boolean canCreate,
                                      boolean canModify,
                                      boolean canDelete,
                                      String csrfToken,
                                      String contextPath,
                                      String flashOk,
                                      String flashErr) {
        return generatePage(currentUser, canCreate, canModify, canDelete,
                csrfToken, contextPath, flashOk, flashErr,
                ThemeDefined.parDefaut());
    }

    public static String generatePage(User currentUser,
                                      boolean canCreate,
                                      boolean canModify,
                                      boolean canDelete,
                                      String csrfToken,
                                      String contextPath,
                                      String flashOk,
                                      String flashErr,
                                      ThemeDefined theme) {
        if (contextPath == null) contextPath = "";
        if (theme == null) theme = ThemeDefined.parDefaut();

        InvestissementData data = new InvestissementData();
        List<String> exercices = data.findDistinctExercices();
        List<String> entites = data.findDistinctEntites();
        List<AbstractMap.SimpleEntry<String, String>> projets =
                data.findDistinctProjetsSimples();

        StringBuilder html = new StringBuilder(12000);
        html.append("<!DOCTYPE html><html lang='fr' data-theme='")
            .append(theme.getMode() == ThemeConfig.Mode.DARK ? "dark" : "light")
            .append("'><head><meta charset='UTF-8'>")
            .append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>")
            .append("<title>DASIP - Financement Externe</title>")
            .append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>")
            .append("<style>").append(UIRessourcesExternesStyles.generate(theme)).append("</style>")
            .append("</head><body>");

        html.append("<main class='page-shell'>");
        if (!safe(flashOk).isBlank()) {
            html.append("<div class='alert alert-success data-auto-hide'>")
                .append(esc(flashOk)).append("</div>");
        }
        if (!safe(flashErr).isBlank()) {
            html.append("<div class='alert alert-error data-auto-hide'>")
                .append(esc(flashErr)).append("</div>");
        }

        html.append("<nav class='resource-tabs' aria-label='Navigation des ressources externes'>")
            .append("<a class='btn btn-primary' href='").append(esc(contextPath))
            .append("/handler-ressources-externes' aria-current='page'>📋 Tableau</a>")
            .append("<a class='btn btn-ghost' href='").append(esc(contextPath))
            .append("/handler-ressources-externes/charts'>📊 Graphiques</a>");
        if (canCreate) {
            html.append("<a class='btn btn-ghost' href='").append(esc(contextPath))
                .append("/handler-ressources-externes/new'>➕ Nouvelle ressource</a>");
        }
        html.append("<button type='button' class='btn btn-ghost' id='refreshButton'>🔄 Actualiser</button>")
            .append("<a class='btn btn-ghost' href='").append(esc(contextPath))
            .append("/dashboard'>← Dashboard</a></nav>");

        html.append("<section class='filters' aria-label='Filtres'>")
            .append("<label>Exercice<select id='filterExercice'><option value=''>Tous</option>");
        if (exercices != null) {
            for (String exercice : exercices) {
                if (exercice != null && !exercice.isBlank()) {
                    html.append("<option value='").append(esc(exercice)).append("'>")
                        .append(esc(exercice)).append("</option>");
                }
            }
        }
        html.append("</select></label>")
            .append("<label>Entité<select id='filterEntite'><option value=''>Toutes</option>");
        if (entites != null) {
            for (String entite : entites) {
                if (entite == null || entite.isBlank()) continue;
                String sigle = Constantes.getSigleFromCode(entite);
                String label = sigle == null ? entite : sigle + " (" + entite + ")";
                html.append("<option value='").append(esc(entite)).append("'>")
                    .append(esc(label)).append("</option>");
            }
        }
        html.append("</select></label>")
            .append("<label class='filter-project'>Projet<select id='filterProjet'><option value=''>Tous les projets</option>");
        if (projets != null) {
            for (AbstractMap.SimpleEntry<String, String> projet : projets) {
                if (projet == null || projet.getKey() == null) continue;
                html.append("<option value='").append(esc(projet.getKey())).append("'>")
                    .append(esc(projet.getKey())).append(" — ").append(esc(safe(projet.getValue())))
                    .append("</option>");
            }
        }
        html.append("</select></label>")
            .append("<button type='button' class='btn reset' id='resetFilters'>Réinitialiser</button>")
            .append("</section>");

        html.append("<section class='table-card'>")
            .append("<header class='table-header'><h2>Tableau des ressources</h2>")
            .append("<span id='resultCount'>0 résultat(s)</span></header>")
            .append("<div id='tableContainer' class='table-scroll'>")
            .append("<div class='loading'>Chargement des ressources...</div></div>")
            .append("</section>");

        html.append("</main>");

        html.append("<script>")
            .append("const CTX=").append(quoteJs(contextPath)).append(";")
            .append("const CSRF_TOKEN=").append(quoteJs(csrfToken)).append(";")
            .append("const CAN_MODIFY=").append(canModify).append(";")
            .append("const CAN_DELETE=").append(canDelete).append(";")
            .append(UIRessourcesExternesScripts.generate())
            .append("</script>");
        html.append("</body></html>");
        return html.toString();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String quoteJs(String value) {
        if (value == null) return "''";
        String escaped = value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("<", "\\u003C")
                .replace(">", "\\u003E")
                .replace("&", "\\u0026");
        return "'" + escaped + "'";
    }
}
