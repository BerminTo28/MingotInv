import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class UIActivitesRenderer {

    private UIActivitesRenderer() { }

    public static class PageData {
        public String contextPath;
        public List<ActiviteMontant> activites;
        public String csrfToken;
        public String apiPath;
        public String formPath;
        public User currentUser;
        public ThemeDefined theme;
        public boolean canCreate;
        public boolean canModify;
        public boolean canDelete;
    }

    public static String render(PageData d) {
        if (d == null) {
            throw new IllegalArgumentException("Les données de la page Activités sont obligatoires.");
        }

        List<ActiviteMontant> activites = d.activites != null ? d.activites : Collections.emptyList();
        ThemeDefined theme = d.theme != null ? d.theme : ThemeDefined.parDefaut();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        String ctx = valeur(d.contextPath);

        Map<String, List<String>> projetsParMinistere = construireProjetsParMinistere(activites);

        StringBuilder sb = new StringBuilder(45_000);

        sb.append("<!DOCTYPE html>");
        sb.append("<html lang=\"fr\" data-theme=\"").append(mode.name().toLowerCase()).append("\">");

        renderHead(sb, theme);

        sb.append("<body>");
        sb.append("<div class=\"app-container activities-page\"")
          .append(" data-api=\"").append(escapeHtml(d.apiPath)).append("\"")
          .append(" data-form=\"").append(escapeHtml(d.formPath)).append("\">");

        sb.append("<input type=\"hidden\" id=\"csrf-token\" value=\"").append(escapeHtml(d.csrfToken)).append("\">");

        // 1. Barre supérieure de filtres (Style UIProjet)
        renderFilters(sb, ctx, projetsParMinistere);

        // 2. Section principale (Carte tableau plein écran)
        sb.append("<div class=\"section\">");
        sb.append("<div class=\"section-header\">");
        sb.append("<div class=\"section-title-group\">");
        sb.append("<h2>📋 Répertoire des activités</h2>");
        sb.append("<span class=\"projet-pill\" id=\"resultat-filtre\">Toutes les activités</span>");
        sb.append("</div>");
        sb.append("<div style=\"display:flex; align-items:center; gap:8px; flex-wrap:wrap;\">");
        sb.append("<span class=\"results-count\" id=\"nombre-visible\">").append(activites.size()).append(" activité(s)</span>");
        if (d.canCreate) {
            sb.append("<button type=\"button\" id=\"btn-ajouter\" class=\"btn btn-primary\"><span class=\"btn-icon\">＋</span> Nouvelle activité</button>");
        }
        sb.append("</div>");
        sb.append("</div>");

        // 3. Corps du tableau scrollable
        renderTable(sb, activites, d.canModify, d.canDelete);

        // 4. Footer du tableau
        sb.append("<div class=\"tableau-footer\">");
        sb.append("<div class=\"regles-info\"><span>💡 Cliquez sur une action pour modifier ou supprimer une activité du projet.</span></div>");
        sb.append("<div class=\"form-actions\">");
        sb.append("<button type=\"button\" id=\"btn-reinitialiser\" class=\"btn btn-ghost\">↺ Réinitialiser les filtres</button>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("</div>"); // .section

        // 5. Pied de page global (Style UIProjet)
        String nomComplet = "";
        if (d.currentUser != null) {
            nomComplet = (valeur(d.currentUser.getNom()) + " " + valeur(d.currentUser.getPrenom())).trim();
        }
        sb.append("<div class=\"page-footer\">");
        sb.append("<span>Connecté : <strong>").append(escapeHtml(nomComplet.isEmpty() ? "Utilisateur" : nomComplet)).append("</strong></span>");
        sb.append("<span>Total enregistré : <strong>").append(activites.size()).append(" activité(s)</strong></span>");
        sb.append("</div>");

        sb.append("</div>"); // .app-container

        // Notifications Toasts
        sb.append("<div id=\"toast-container\" class=\"toast-container\" aria-live=\"polite\"></div>");

        // Scripts
        sb.append("<script>").append(UIActivitesScripts.js()).append("</script>");
        sb.append("<script>").append(scriptActualisation()).append("</script>");

        sb.append("</body></html>");
        return sb.toString();
    }

    private static void renderHead(StringBuilder sb, ThemeDefined theme) {
        sb.append("""
            <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <meta name="robots" content="noindex, nofollow">
                <title>DASIP - Gestion des Activités</title>
                <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">
                <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.2/css/all.min.css">
                <style>
            """);

        sb.append(UIActivitesScripts.css(theme));

        sb.append("""
                </style>
            </head>
            """);
    }

    private static void renderFilters(StringBuilder sb, String ctx, Map<String, List<String>> projetsParMinistere) {
        sb.append("<section class=\"filters-section\">");
        sb.append("<div class=\"filters-row\" role=\"search\">");

        // Ministère
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"filtre-ministere\">Ministère</label>");
        sb.append("<select id=\"filtre-ministere\">");
        sb.append("<option value=\"\">Tous les ministères</option>");
        for (String code : projetsParMinistere.keySet()) {
            String sigle = Constantes.getSigleFromCode(code);
            String label = (sigle != null) ? (sigle + " (" + code + ")") : code;
            sb.append("<option value=\"").append(escapeHtml(code)).append("\">")
              .append(escapeHtml(label)).append("</option>");
        }
        sb.append("</select></div>");

        // Projet
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"filtre-projet\">Projet</label>");
        sb.append("<select id=\"filtre-projet\">");
        sb.append("<option value=\"\">Tous les projets</option>");
        sb.append("</select></div>");

        // Recherche
        sb.append("<div class=\"filter-field filter-field-wide\">");
        sb.append("<label for=\"recherche\">Recherche</label>");
        sb.append("<input type=\"search\" id=\"recherche\" placeholder=\"Activité, identifiant projet ou ministère…\" autocomplete=\"off\">");
        sb.append("</div>");

        // Navigation rapide à droite (Style UIProjet)
        sb.append("<div class=\"header-actions\">");
        sb.append("<a href=\"").append(escapeHtml(ctx)).append("/ui-nom-projet\" class=\"btn btn-ghost\">📁 Projets</a>");
        sb.append("<a href=\"").append(escapeHtml(ctx)).append("/ui-activites-montants\" class=\"btn btn-ghost\">💰 Montants</a>");
        sb.append("<a href=\"").append(escapeHtml(ctx)).append("/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        sb.append("</div>");

        sb.append("</div>");
        sb.append("</section>");
    }

    private static void renderTable(StringBuilder html, List<ActiviteMontant> activites, boolean canModify, boolean canDelete) {
        html.append("<div class=\"section-body\">");
        html.append("<table class=\"data-table\">");
        html.append("<thead><tr>");
        html.append("<th class=\"center\" style=\"width:65px;\">N°</th>");
        html.append("<th style=\"width:140px;\">Ministère</th>");
        html.append("<th style=\"width:170px;\">Identifiant projet</th>");
        html.append("<th>Description de l'activité</th>");
        if (canModify || canDelete) {
            html.append("<th class=\"right\" style=\"width:120px;\">Actions</th>");
        }
        html.append("</tr></thead>");
        html.append("<tbody id=\"tableau-activites\">");

        if (activites != null && !activites.isEmpty()) {
            int numero = 1;
            for (ActiviteMontant activite : activites) {
                String projetId  = valeur(activite.getProjetId());
                String nom       = valeur(activite.getNom());
                String ministere = codeMinistere(projetId);
                String sigle     = Constantes.getSigleFromCode(ministere);
                String minBadge  = (sigle != null) ? (sigle + " · " + ministere) : ministere;

                html.append("<tr class=\"activity-row\"")
                    .append(" data-ministere=\"").append(escapeHtml(ministere)).append("\"")
                    .append(" data-projet=\"").append(escapeHtml(projetId)).append("\"")
                    .append(" data-nom=\"").append(escapeHtml(nom)).append("\">");

                html.append("<td class=\"center\" style=\"font-weight:700; color:var(--muted);\">").append(numero++).append("</td>");
                html.append("<td><span class=\"badge badge-ministere\">").append(escapeHtml(minBadge)).append("</span></td>");
                html.append("<td><span class=\"code-cell\">").append(escapeHtml(projetId)).append("</span></td>");
                html.append("<td class=\"libelle-cell\" title=\"").append(escapeHtml(nom)).append("\">").append(escapeHtml(nom)).append("</td>");

                if (canModify || canDelete) {
                    html.append("<td class=\"right\">");
                    html.append("<div class=\"action-buttons\">");
                    if (canModify) {
                        html.append("<button type=\"button\" class=\"action-btn edit-btn\"")
                            .append(" data-id=\"").append(escapeHtml(String.valueOf(activite.getId()))).append("\"")
                            .append(" data-projet=\"").append(escapeHtml(projetId)).append("\"")
                            .append(" data-nom=\"").append(escapeHtml(nom)).append("\"")
                            .append(" title=\"Modifier\"><i class=\"fa-solid fa-pen\"></i></button>");
                    }
                    if (canDelete) {
                        html.append("<button type=\"button\" class=\"action-btn delete-btn\"")
                            .append(" data-id=\"").append(escapeHtml(String.valueOf(activite.getId()))).append("\"")
                            .append(" title=\"Supprimer\"><i class=\"fa-solid fa-trash\"></i></button>");
                    }
                    html.append("</div></td>");
                }
                html.append("</tr>");
            }
        }

        html.append("</tbody></table>");

        html.append("<div id=\"aucun-resultat\" class=\"empty-state\" style=\"display:none;\">");
        html.append("<div class=\"empty-icon\">📭</div>");
        html.append("<h2>Aucune activité trouvée</h2>");
        html.append("<p>Aucune activité ne correspond aux critères de filtrage ou de recherche actuels.</p>");
        html.append("</div>");

        html.append("</div>"); // .section-body
    }

    private static String scriptActualisation() {
        return """
            (() => {
                if (window.__activitesListenerInstalled) return;
                window.__activitesListenerInstalled = true;
                let actualisationEnCours = false;
                window.addEventListener('message', function(event) {
                    if (event.origin !== window.location.origin) return;
                    const data = event.data;
                    if (!data || data.type !== 'ACTIVITE_MODIFIEE') return;
                    if (actualisationEnCours) return;
                    actualisationEnCours = true;
                    window.location.reload();
                });
            })();
            """;
    }

    public static Map<String, List<String>> construireProjetsParMinistere(List<ActiviteMontant> activites) {
        Map<String, List<String>> resultat = new TreeMap<>();
        if (activites == null) return resultat;

        for (ActiviteMontant activite : activites) {
            if (activite == null) continue;
            String projetId = valeur(activite.getProjetId());
            if (projetId.length() < 4) continue;
            String ministere = codeMinistere(projetId);
            List<String> projets = resultat.computeIfAbsent(ministere, k -> new ArrayList<>());
            if (!projets.contains(projetId)) {
                projets.add(projetId);
            }
        }
        for (List<String> projets : resultat.values()) {
            projets.sort(String.CASE_INSENSITIVE_ORDER);
        }
        return resultat;
    }

    public static String codeMinistere(String projetId) {
        if (projetId == null || projetId.length() < 4) return "NON DÉFINI";
        String code = projetId.substring(0, 4);
        return code.matches("\\d{4}") ? code : "NON DÉFINI";
    }

    public static String valeur(String v) {
        return v == null ? "" : v.trim();
    }

    public static String escapeHtml(String value) {
        if (value == null) return "";
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }
}