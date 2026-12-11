public final class DashboardViews {

    private DashboardViews() {}

    private static final String CSS_TEMPLATE = """
            :root {
                --rouge:        var(--color-primary);
                --rouge-fonce:  var(--color-primary-hover);
                --rouge-clair:  var(--color-primary-subtle);
                --rouge-ombre:  ${ROUGE_OMBRE};

                --bleu:         var(--color-accent);
                --bleu-leger:   var(--color-accent-subtle);
                --bleu-clair:   color-mix(in srgb, var(--color-accent) 10%, var(--color-surface));

                --vert:         var(--color-success);
                --vert-clair:   var(--color-success-subtle);
                --orange:       var(--color-warning);
                --orange-clair: var(--color-warning-subtle);

                --bg:     var(--color-background-alt);
                --card:   var(--color-card-bg);
                --border: var(--color-border);
                --text:   var(--color-text-primary);
                --muted:  var(--color-text-secondary);
            }
            * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', 'Segoe UI', sans-serif; }

            html, body {
                width: 100%;
                height: 100vh;
                height: 100dvh;
                overflow: hidden;
                background: linear-gradient(135deg, var(--color-background-alt) 0%, var(--color-slate-200) 100%);
                color: var(--text);
                display: flex;
                flex-direction: column;
                margin: 0;
                padding: 0;
            }

            .header {
                flex-shrink: 0;
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--color-white);
                padding: 14px 28px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                gap: 16px;
                box-shadow:
                    0 4px 0 var(--rouge-ombre),
                    0 8px 20px rgba(var(--primary-rgb), 0.3);
                z-index: 20;
                max-height: 140px;
                overflow: hidden;
                transition:
                    max-height 0.35s cubic-bezier(0.4, 0, 0.2, 1),
                    padding    0.35s cubic-bezier(0.4, 0, 0.2, 1),
                    opacity    0.25s ease,
                    box-shadow 0.35s ease;
                position: relative;
            }
            .header::before {
                content: '';
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 3px;
                background: linear-gradient(90deg, var(--color-white) 0%, rgba(255,255,255,0.4) 50%, var(--color-white) 100%);
                opacity: 0.3;
            }
            .header-title {
                font-size: 16px;
                font-weight: 800;
                letter-spacing: 0.4px;
                line-height: 1.2;
                display: flex;
                align-items: center;
                gap: 12px;
            }
            .header-title .header-logo {
                width: 42px;
                height: 42px;
                border-radius: 10px;
                background: rgba(255,255,255,0.15);
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 22px;
                border: 1px solid rgba(255,255,255,0.25);
            }
            .header-title small {
                display: block;
                font-size: 10px;
                font-weight: 600;
                color: rgba(255,255,255,0.85);
                letter-spacing: 0.8px;
                margin-top: 3px;
            }
            .header-user {
                display: flex;
                align-items: center;
                gap: 14px;
                font-size: 12.5px;
                color: rgba(255,255,255,0.9);
                flex-wrap: wrap;
                justify-content: flex-end;
                font-weight: 500;
            }
            .header-user strong { color: var(--color-white); font-weight: 700; }

            .btn-logout {
                background: linear-gradient(180deg, var(--color-white), var(--color-slate-50));
                color: var(--rouge);
                border: 1px solid var(--color-white);
                border-radius: 10px;
                padding: 10px 22px;
                font-size: 12px;
                font-weight: 800;
                font-family: inherit;
                cursor: pointer;
                box-shadow:
                    0 3px 0 var(--rouge-ombre),
                    0 5px 12px rgba(0,0,0,0.25);
                transition: all 0.15s cubic-bezier(0.4, 0, 0.2, 1);
                display: inline-flex;
                align-items: center;
                gap: 8px;
                letter-spacing: 0.5px;
                text-transform: uppercase;
            }
            .btn-logout:hover {
                transform: translateY(-3px);
                box-shadow:
                    0 6px 0 var(--rouge-ombre),
                    0 10px 20px rgba(0,0,0,0.35);
                background: linear-gradient(180deg, var(--color-white), var(--rouge-clair));
            }
            .btn-logout:active {
                transform: translateY(2px);
                box-shadow: 0 1px 0 var(--rouge-ombre), 0 2px 6px rgba(0,0,0,0.3);
            }

            .main-container {
                flex: 1;
                width: 100%;
                display: flex;
                flex-direction: column;
                overflow: hidden;
                position: relative;
            }

            .modules-grid-wrapper {
                flex: 1;
                padding: 24px 20px;
                overflow-y: auto;
                transition: all 0.3s ease-in-out;
            }
            .modules-grid-wrapper::-webkit-scrollbar { width: 8px; }
            .modules-grid-wrapper::-webkit-scrollbar-thumb {
                background: linear-gradient(180deg, var(--rouge), var(--rouge-fonce));
                border-radius: 4px;
            }
            .modules-grid-wrapper::-webkit-scrollbar-track {
                background: var(--color-slate-100);
                border-radius: 4px;
            }

            .modules-grid {
                display: grid;
                grid-template-columns: repeat(2, minmax(0, 1fr));
                gap: 18px;
                padding-bottom: 20px;
                width: 100%;
                align-items: start;
            }
            .module-group-section {
                min-width: 0;
                align-self: start;
                padding: 18px;
                border: 1px solid var(--border);
                border-radius: 20px;
                color: var(--text);
                background: linear-gradient(145deg, var(--card), var(--color-slate-50));
                box-shadow: 0 8px 24px rgba(15, 23, 42, .07);
                transition: transform .2s ease, border-color .2s ease, box-shadow .2s ease;
            }
            .module-group-section:focus-within {
                border-color: var(--rouge);
                box-shadow: 0 12px 30px rgba(var(--primary-rgb), .12);
            }
            .module-group-heading {
                display: flex;
                align-items: center;
                gap: 12px;
                margin-bottom: 18px;
            }
            .module-group-icon {
                flex: 0 0 44px;
                width: 44px;
                height: 44px;
                display: grid;
                place-items: center;
                border-radius: 14px;
                color: var(--rouge-fonce);
                background: var(--rouge-clair);
                font-size: 22px;
            }
            .module-group-copy {
                min-width: 0;
                display: flex;
                flex-direction: column;
                gap: 3px;
            }
            .module-group-name {
                margin: 0;
                color: var(--rouge-fonce);
                font-size: 15px;
                font-weight: 800;
            }
            .module-group-summary {
                margin: 0;
                color: var(--muted);
                font-size: 12px;
            }
            .module-group-label {
                display: block;
                margin: 0 0 7px;
                color: var(--muted);
                font-size: 10px;
                font-weight: 800;
                letter-spacing: .7px;
                text-transform: uppercase;
            }
            .module-group-select-wrap { position: relative; }
            .module-group-select {
                width: 100%;
                min-height: 54px;
                appearance: none;
                padding: 12px 46px 12px 14px;
                border: 1px solid var(--border);
                border-radius: 12px;
                color: var(--text);
                background: var(--card);
                font: inherit;
                font-size: 13px;
                font-weight: 600;
                cursor: pointer;
                transition: border-color .2s ease, box-shadow .2s ease, background .2s ease;
            }
            .module-group-select:hover {
                border-color: var(--rouge);
                background: var(--color-white);
            }
            .module-group-select:focus-visible {
                outline: 3px solid rgba(var(--primary-rgb), .2);
                border-color: var(--rouge);
            }
            .module-group-select option {
                color: var(--text);
                background: var(--card);
            }
            .module-group-select-chevron {
                position: absolute;
                top: 50%;
                right: 15px;
                transform: translateY(-50%);
                color: var(--rouge-fonce);
                font-size: 20px;
                pointer-events: none;
            }
            .module-group-standalone-cards .module-card { min-height: 150px; }
            .module-group-section:hover {
                transform: translateY(-2px);
                box-shadow: 0 12px 28px rgba(15, 23, 42, .11);
            }

            .module-card {
                background: linear-gradient(145deg, var(--card), var(--color-slate-50));
                border-radius: 18px;
                padding: 22px 18px;
                display: flex;
                flex-direction: column;
                align-items: center;
                text-align: center;
                text-decoration: none;
                color: inherit;
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.05),
                    0 8px 20px rgba(0,0,0,0.06),
                    inset 0 1px 0 var(--color-white);
                border: 1px solid var(--border);
                transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
                cursor: pointer;
                width: 100%;
                position: relative;
                overflow: hidden;
            }
            .module-card::before {
                content: '';
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 4px;
                background: linear-gradient(90deg, var(--rouge), var(--rouge-fonce));
                opacity: 0;
                transition: opacity 0.25s ease;
            }
            .module-card:hover {
                transform: translateY(-6px);
                box-shadow:
                    0 8px 0 rgba(var(--primary-rgb), 0.15),
                    0 16px 32px rgba(var(--primary-rgb), 0.15),
                    inset 0 1px 0 var(--color-white);
                border-color: var(--rouge);
            }
            .module-card:hover::before { opacity: 1; }

            .card-title {
                font-size: 13px;
                font-weight: 800;
                color: var(--rouge-fonce);
                margin-bottom: 8px;
                letter-spacing: 0.4px;
                text-transform: uppercase;
            }
            .card-desc {
                font-size: 11px;
                font-style: italic;
                color: var(--muted);
                margin-bottom: 18px;
                min-height: 30px;
                line-height: 1.4;
            }

            .icon-circle {
                width: 60px;
                height: 60px;
                border-radius: 50%;
                background: linear-gradient(135deg,
                    color-mix(in srgb, var(--color-primary) 70%, var(--color-white)),
                    var(--rouge-fonce));
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 26px;
                box-shadow:
                    0 4px 0 var(--rouge-ombre),
                    0 6px 14px rgba(var(--primary-rgb), 0.35),
                    inset 0 1px 0 rgba(255,255,255,0.3);
                transition: transform 0.3s cubic-bezier(0.4, 0, 0.2, 1);
                color: var(--color-white);
                position: relative;
            }
            .module-card:hover .icon-circle {
                transform: scale(1.12) rotate(-5deg);
            }

            .dock-wrapper {
                flex-shrink: 0;
                display: flex;
                align-items: stretch;
                width: 100%;
                background: linear-gradient(180deg, var(--color-slate-800) 0%, var(--color-slate-900) 100%);
                border-top: 3px solid var(--rouge);
                box-shadow:
                    0 -6px 0 rgba(0,0,0,0.15),
                    0 -12px 30px rgba(0,0,0,0.3);
                position: relative;
                z-index: 10;
            }

            .dock-arrow {
                flex-shrink: 0;
                width: 48px;
                display: flex;
                align-items: center;
                justify-content: center;
                background: rgba(15, 23, 42, 0.95);
                color: var(--color-slate-200);
                border: none;
                cursor: pointer;
                font-size: 22px;
                font-weight: 700;
                font-family: inherit;
                transition: all 0.2s ease;
                z-index: 2;
                user-select: none;
                padding: 0;
                box-shadow: inset 0 2px 4px rgba(0,0,0,0.3);
            }
            .dock-arrow:hover:not(:disabled) {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--color-white);
                box-shadow:
                    inset 0 2px 4px rgba(0,0,0,0.3),
                    0 0 12px rgba(var(--primary-rgb), 0.5);
            }
            .dock-arrow:active:not(:disabled) { transform: scale(0.95); }
            .dock-arrow:disabled { opacity: 0.25; cursor: not-allowed; }
            .dock-arrow.left  { border-right: 1px solid rgba(255,255,255,0.08); }
            .dock-arrow.right { border-left:  1px solid rgba(255,255,255,0.08); }

            .bottom-dock {
                flex: 1;
                display: flex;
                align-items: center;
                height: 86px;
                padding: 8px 14px;
                overflow-x: auto;
                overflow-y: hidden;
                scroll-behavior: smooth;
                gap: 8px;
                scrollbar-width: thin;
                scrollbar-color: rgba(var(--primary-rgb), 0.6) rgba(255, 255, 255, 0.05);
            }
            .bottom-dock::-webkit-scrollbar { height: 6px; }
            .bottom-dock::-webkit-scrollbar-thumb {
                background: linear-gradient(90deg, var(--rouge), var(--rouge-fonce));
                border-radius: 3px;
            }
            .bottom-dock::-webkit-scrollbar-thumb:hover { background: var(--rouge-fonce); }
            .bottom-dock::-webkit-scrollbar-track {
                background: rgba(255, 255, 255, 0.05);
                border-radius: 3px;
            }

            .dock-item {
                display: flex;
                flex-direction: column;
                align-items: center;
                justify-content: center;
                color: var(--color-slate-200);
                text-decoration: none;
                font-size: 10.5px;
                font-weight: 700;
                min-width: 96px;
                height: 68px;
                padding: 8px 12px;
                margin: 0;
                transition: all 0.2s cubic-bezier(0.4, 0, 0.2, 1);
                border-radius: 14px;
                flex-shrink: 0;
                text-align: center;
                gap: 5px;
                letter-spacing: 0.4px;
                position: relative;
                background: linear-gradient(145deg, rgba(255,255,255,0.08), rgba(255,255,255,0.02));
                border: 1px solid rgba(255,255,255,0.1);
                box-shadow:
                    0 3px 0 rgba(0,0,0,0.3),
                    inset 0 1px 0 rgba(255,255,255,0.1);
            }
            .dock-item .dock-icon {
                font-size: 24px;
                line-height: 1;
                transition: transform 0.2s ease, filter 0.2s ease;
                filter: drop-shadow(0 2px 3px rgba(0, 0, 0, 0.4));
            }
            .dock-item .dock-label {
                white-space: nowrap;
                overflow: hidden;
                text-overflow: ellipsis;
                max-width: 92px;
                text-transform: uppercase;
                font-size: 9.5px;
            }

            .dock-item:hover {
                color: var(--color-white);
                background: linear-gradient(145deg, rgba(255,255,255,0.15), rgba(255,255,255,0.05));
                border-color: rgba(255,255,255,0.25);
                transform: translateY(-4px);
                box-shadow:
                    0 7px 0 rgba(0,0,0,0.35),
                    0 12px 20px rgba(0, 0, 0, 0.35),
                    inset 0 1px 0 rgba(255,255,255,0.15);
            }
            .dock-item:hover .dock-icon { transform: translateY(-4px) scale(1.15); }

            .dock-item.active {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--color-white);
                border-color: rgba(255, 255, 255, 0.4);
                box-shadow:
                    0 4px 0 var(--rouge-ombre),
                    0 8px 20px rgba(var(--primary-rgb), 0.5),
                    inset 0 1px 0 rgba(255, 255, 255, 0.25);
            }
            .dock-item.active .dock-icon {
                filter: drop-shadow(0 0 8px rgba(255, 255, 255, 0.6));
            }
            .dock-item.active::after {
                content: '';
                position: absolute;
                bottom: 6px;
                left: 50%;
                transform: translateX(-50%);
                width: 28px;
                height: 3px;
                border-radius: 2px;
                background: var(--color-white);
                opacity: 0.9;
                box-shadow: 0 0 8px rgba(255,255,255,0.8);
            }

            @media (max-width: 900px) {
                .header { padding: 12px 18px; }
                .header-title { font-size: 14px; }
                .header-title .header-logo { width: 36px; height: 36px; font-size: 18px; }
                .btn-logout { padding: 8px 16px; font-size: 11px; }
                .modules-grid { gap: 14px; }
                .module-group-section { padding: 16px; }
            }

            @media (max-width: 600px) {
                .header {
                    flex-direction: column;
                    align-items: stretch;
                    gap: 10px;
                    padding: 10px 14px;
                }
                .header-title { justify-content: center; font-size: 13px; }
                .header-user { justify-content: center; font-size: 11px; }

                .dock-arrow { width: 36px; font-size: 16px; }
                .bottom-dock { height: 72px; gap: 5px; padding: 6px 8px; }
                .modules-grid { grid-template-columns: 1fr; }
                .module-group-section { padding: 14px; }
                .module-group-select { min-height: 52px; font-size: 12px; }
                .module-group-standalone-cards .module-card { min-height: 140px; }
                .dock-item {
                    min-width: 76px;
                    height: 58px;
                    padding: 5px 8px;
                    font-size: 9px;
                    border-radius: 10px;
                }
                .dock-item .dock-icon { font-size: 18px; }
                .dock-item .dock-label { max-width: 72px; font-size: 8.5px; }
            }
            @media (prefers-reduced-motion: reduce) {
                .module-group-section, .module-group-select {
                    transition-duration: .01ms !important;
                }
            }
            """;

    public static String renderCSS(ThemeConfig theme) {
        ThemeConfig t = (theme != null) ? theme : new ThemeConfig();

        String primaire = t.get("primary");
        if (primaire == null) primaire = "#0051ff";

        String primaryRgb = ThemeConfig.rgb(primaire);
        String rougeOmbre = ThemeConfig.assombrir(primaire, 0.3);

        String rootExtras = ":root {\n"
                + "  --primary-rgb: " + primaryRgb + ";\n"
                + "}\n";

        String cssContent = t.toCss();
        if (cssContent == null) cssContent = "";

        return cssContent
             + rootExtras
             + CSS_TEMPLATE.replace("${ROUGE_OMBRE}", rougeOmbre);
    }

    public static String renderHead(ThemeConfig theme) {
        String css = renderCSS(theme);
        if (css == null) css = "";

        return """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <meta http-equiv="Cache-Control" content="no-store, no-cache, must-revalidate">
                    <meta http-equiv="Pragma" content="no-cache">
                    <meta http-equiv="Expires" content="0">
                    <title>DASIP - Dashboard Principal</title>
                    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">
                    <style>%s</style>
                </head>
                <body>
                """.formatted(css);
    }

    public static final String SCRIPT = """
            <script>
                (function() {
                    'use strict';

                    if (window.__dashInitialized) return;
                    window.__dashInitialized = true;

                    window.dasipOpenDashboardModule = function(lien) {
                        if (typeof lien === 'string' && lien.trim()) {
                            window.location.assign(lien);
                        }
                    };

                    (function initDockScroll() {
                        const dock    = document.getElementById('bottomDock');
                        const left    = document.getElementById('dockArrowLeft');
                        const right   = document.getElementById('dockArrowRight');
                        const wrapper = document.getElementById('dockWrapper');
                        if (!dock || !left || !right) return;

                        const PAS = 260;

                        function mettreAJourFleches() {
                            const max = dock.scrollWidth - dock.clientWidth;
                            const pos = Math.round(dock.scrollLeft);

                            left.disabled  = pos <= 1;
                            right.disabled = pos >= max - 1;

                            if (wrapper) {
                                wrapper.classList.toggle('a-plus-a-gauche', pos > 1);
                                wrapper.classList.toggle('a-plus-a-droite', pos < max - 1);
                            }
                        }

                        function defiler(direction) {
                            dock.scrollBy({ left: direction * PAS, behavior: 'smooth' });
                        }

                        left.addEventListener('click', function() { defiler(-1); });
                        right.addEventListener('click', function() { defiler(1); });

                        dock.addEventListener('scroll', mettreAJourFleches);
                        window.addEventListener('resize', mettreAJourFleches);

                        dock.addEventListener('wheel', function(e) {
                            if (e.deltaX !== 0) return;
                            if (!e.shiftKey) return;
                            e.preventDefault();
                            dock.scrollLeft += e.deltaY;
                        }, { passive: false });

                        dock.setAttribute('tabindex', '0');
                        dock.addEventListener('keydown', function(e) {
                            if (e.key === 'ArrowLeft')  { e.preventDefault(); defiler(-1); }
                            if (e.key === 'ArrowRight') { e.preventDefault(); defiler(1);  }
                        });

                        mettreAJourFleches();
                    })();
                })();
            </script>
            </body>
            </html>
            """;

    public static String renderHeader(User user, String logoutUrl) {
        return """
                <header class="header" id="appHeader">
                    <div class="header-title">
                        <div class="header-logo">🏛️</div>
                        <div>
                            DASIP - Dashboard Principal
                            <small>RÉPUBLIQUE D'HAÏTI</small>
                        </div>
                    </div>
                    <div class="header-user">
                        <div>👤 <strong>%s %s</strong> (%s)</div>
                        <form action="%s" method="POST"
                              style="margin:0;padding:0;display:inline;">
                            <button type="submit" class="btn-logout" title="Se déconnecter">
                                ⏻ DÉCONNEXION
                            </button>
                        </form>
                    </div>
                </header>
                """.formatted(
                escapeHtml(safeStr(user != null ? user.getNom() : "")),
                escapeHtml(safeStr(user != null ? user.getPrenom() : "")),
                escapeHtml(safeStr(user != null ? user.getRole() : "")),
                escapeHtml(logoutUrl != null ? logoutUrl : ""));
    }

    private static String safeStr(String value) {
        return value != null ? value : "";
    }

    private static String escapeHtml(String input) {
        if (input == null) return "";
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}