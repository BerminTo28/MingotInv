import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DashboardModuleGrouper {

    private record ModuleGroup(String name, String icon, List<String> moduleIds) {}

    private static final List<ModuleGroup> GROUPS = List.of(
            new ModuleGroup("Administration", "🛠️", List.of(
                    "/admin/parametres/theme",
                    "/ui-technicien",
                    "/admin/guide-conformite/list",
                    "/admin/fiche-retour/list"
            )),
            new ModuleGroup("Investissements", "💼", List.of(
                    "/ui-investissements",
                    "/ui-reamenagements",
                    "/ui-projet",
                    "/tableau-donnees"
            )),
            new ModuleGroup("Rapports", "📊", List.of(
                    "/ui-rapports-activites",
                    "/ui-rapports",
                    "/ui-rapports-reamenagements",
                    "/ui-rapport-dasip"
            )),
            new ModuleGroup("Analyse et cartographie", "🗺️", List.of(
                    DashboardModuleRegistry.UI_DASHBOARD_ENDPOINT,
                    "/ui-graphique-web",
                    "/ui-map-haiti-direct",
                    "/graphique"
            )),
            new ModuleGroup("Contrats et dossiers", "📁", List.of(
                    "/ui-contrats",
                    "/contrat-imprimer",
                    "/ui-affaires-technicien",
                    "/admin/loadtz"
            )),
            new ModuleGroup("Prévisions et ressources", "🔮", List.of(
                    "/ui-prevision-web",
                    "/ui-performances-techniciens",
                    "/handler-ressources-externes",
                    "/admin/assignations/mes-taches"
            ))
    );

    private DashboardModuleGrouper() {}

    public static String renderDashboard(
            List<DashboardModule> modules,
            String contextPath
    ) {
        Map<String, DashboardModule> availableModules = new LinkedHashMap<>();
        if (modules != null) {
            for (DashboardModule module : modules) {
                if (module != null) {
                    availableModules.put(module.getEndpoint(), module);
                }
            }
        }

        StringBuilder html = new StringBuilder();
        Set<String> groupedIds = new HashSet<>();
        int groupIndex = 0;

        for (ModuleGroup group : GROUPS) {
            List<DashboardModule> groupModules = group.moduleIds().stream()
                    .map(availableModules::get)
                    .filter(module -> module != null)
                    .toList();
            if (groupModules.isEmpty()) {
                continue;
            }

            String selectId = "moduleGroupSelect" + groupIndex++;
            html.append("""
                    <section class="module-group-section">
                        <div class="module-group-heading">
                            <span class="module-group-icon" aria-hidden="true">%s</span>
                            <div class="module-group-copy">
                                <h2 class="module-group-name">%s</h2>
                                <p class="module-group-summary">%d modules disponibles</p>
                            </div>
                        </div>
                        <label class="module-group-label" for="%s">Choisir un module</label>
                        <div class="module-group-select-wrap">
                            <select class="module-group-select" id="%s"
                                    aria-label="Choisir un module du groupe %s">
                                <option value="">Sélectionner un module…</option>
                    """.formatted(
                    escapeHtml(group.icon()),
                    escapeHtml(group.name()),
                    groupModules.size(),
                    selectId,
                    selectId,
                    escapeHtml(group.name())
            ));

            for (DashboardModule module : groupModules) {
                groupedIds.add(module.getEndpoint());
                html.append("""
                                <option value="%s">%s</option>
                        """.formatted(
                        escapeHtml(module.buildUrl(contextPath)),
                        escapeHtml(module.getTitle())
                ));
            }

            html.append("""
                            </select>
                            <span class="module-group-select-chevron" aria-hidden="true">⌄</span>
                        </div>
                    </section>
                    """);
        }

        List<DashboardModule> standaloneModules = availableModules.values().stream()
                .filter(module -> !groupedIds.contains(module.getEndpoint()))
                .toList();
        if (!standaloneModules.isEmpty()) {
            html.append("""
                    <section class="module-group-section module-group-standalone">
                        <div class="module-group-heading">
                            <span class="module-group-icon" aria-hidden="true">⚡</span>
                            <div class="module-group-copy">
                                <h2 class="module-group-name">Accès direct</h2>
                                <p class="module-group-summary">Module indépendant</p>
                            </div>
                        </div>
                        <div class="module-group-standalone-cards">
                    """);
            for (DashboardModule module : standaloneModules) {
                html.append(module.buildCard(contextPath));
            }
            html.append("""
                        </div>
                    </section>
                    """);
        }

        return html.toString();
    }

    public static String renderScript() {
        return """
                <script>
                    (function() {
                        'use strict';
                        document.querySelectorAll('.module-group-select').forEach(function(select) {
                            select.addEventListener('change', function() {
                                const moduleUrl = select.value;
                                if (!moduleUrl) return;
                                if (typeof window.dasipOpenDashboardModule !== 'function') {
                                    console.error('La navigation des modules est indisponible.');
                                    return;
                                }
                                select.value = '';
                                window.dasipOpenDashboardModule(moduleUrl);
                            });
                        });
                    })();
                </script>
                """;
    }

    private static String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
