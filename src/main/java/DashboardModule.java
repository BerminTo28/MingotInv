
public final class DashboardModule {

    private final String title;
    private final String icon;
    private final String description;
    private final String endpoint;
    private final String permissionModule;

    public DashboardModule(
            String title,
            String icon,
            String description,
            String endpoint,
            String permissionModule) {

        this.title = title;
        this.icon = icon;
        this.description = description;
        this.endpoint = endpoint;
        this.permissionModule = permissionModule;
    }

    public String getTitle() {
        return title;
    }

    public String getIcon() {
        return icon;
    }

    public String getDescription() {
        return description;
    }

    public String getEndpoint() {
        return endpoint;
    }

    public String getPermissionModule() {
        return permissionModule;
    }

    // ============================================================
    // GESTION DES PERMISSIONS
    // ============================================================

    public boolean isVisibleFor(Acces acces) {

        if (acces == null) {
            return false;
        }

        if (permissionModule == null || permissionModule.isBlank()) {
            return false;
        }

        return acces.hasRead(permissionModule);
    }

    // ============================================================
    // CONSTRUCTION DE L'URL
    // ============================================================

    String buildUrl(String contextPath) {

        String base = contextPath == null ? "" : contextPath.trim();
        String path = endpoint == null ? "" : endpoint.trim();

        if (path.isEmpty()) {
            return base.isEmpty() ? "/" : base;
        }

        if (!path.startsWith("/")) {
            path = "/" + path;
        }

        while (base.endsWith("/") && !base.isEmpty()) {
            base = base.substring(0, base.length() - 1);
        }

        return base + path;
    }

    // ============================================================
    // CARTE DU MODULE
    // ============================================================

    public String buildCard(String contextPath) {
        String url = buildUrl(contextPath);

        return """
                <a href="%s"
                   class="module-card"
                   data-module-id="%s"
                   data-lien="%s"
                   aria-label="%s">

                    <div class="module-card-header">
                        <div class="icon-circle">
                            <span class="module-icon">%s</span>
                        </div>
                    </div>

                    <div class="card-title">%s</div>

                    <div class="card-desc">%s</div>

                </a>
                """.formatted(
                escapeHtml(url),
                escapeHtml(endpoint),
                escapeHtml(url),
                escapeHtml(title),
                escapeHtml(icon),
                escapeHtml(title),
                escapeHtml(description)
        );
    }

    // ============================================================
    // ÉLÉMENT DU DOCK
    // ============================================================

    public String buildDockItem(String contextPath) {

        String url = buildUrl(contextPath);

        return """
                <a href="%s"
                   class="dock-item"
                   data-lien="%s"
                   title="%s"
                   aria-label="%s">

                    <span class="dock-icon">
                        %s
                    </span>

                    <span class="dock-label">
                        %s
                    </span>

                </a>
                """.formatted(
                escapeHtml(url),
                escapeHtml(url),
                escapeHtml(title),
                escapeHtml(title),
                escapeHtml(icon),
                escapeHtml(title)
        );
    }

    // ============================================================
    // SÉCURISATION HTML
    // ============================================================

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
