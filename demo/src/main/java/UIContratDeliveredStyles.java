
final class UIContratDeliveredStyles {

    private UIContratDeliveredStyles() {}

    static String styles(ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());
        String successRgb = ThemeConfig.rgb(theme.get("success"));
        String warningRgb = ThemeConfig.rgb(theme.get("warning"));
        String errorRgb   = ThemeConfig.rgb(theme.get("error"));
        String infoRgb    = ThemeConfig.rgb(theme.get("info"));
        String activeBg   = ThemeConfig.eclaircir(theme.getPrimaire(), 0.88);

        StringBuilder sb = new StringBuilder(18000);
        sb.append(theme.toCss()).append("\n");

        sb.append("""
            :root {
                --bg-app: var(--color-background-alt);
                --surface: var(--color-surface);
                --surface-alt: var(--color-surface-alt);
                --border: var(--color-border);
                --primary: var(--color-primary);
                --primary-hover: var(--color-primary-hover);
                --primary-active-bg: ACTIVE_BG;
                --text: var(--color-text-primary);
                --muted: var(--color-text-secondary);

                --shadow-sm: 0 2px 8px rgba(PRIMARY_RGB, 0.045);
                --shadow-md: 0 7px 22px rgba(PRIMARY_RGB, 0.075);
                --shadow-card: 0 3px 12px rgba(PRIMARY_RGB, 0.045);

                --glow: rgba(PRIMARY_RGB, 0.16);
                --tint-success: rgba(SUCCESS_RGB, 0.14);
                --tint-warning: rgba(WARNING_RGB, 0.16);
                --tint-error: rgba(ERROR_RGB, 0.14);
                --tint-info: rgba(INFO_RGB, 0.14);

                --radius-card: 14px;
                --chart-gap: 18px;
                --chart-min-height: 310px;
            }

            * {
                box-sizing: border-box;
                margin: 0;
                padding: 0;
                font-family: 'Inter', 'Segoe UI', system-ui, -apple-system, sans-serif;
            }

            html, body {
                width: 100%;
                min-height: 100vh;
                background: var(--bg-app);
                color: var(--text);
                overflow-x: hidden;
                -webkit-font-smoothing: antialiased;
            }

            /* =====================================================
               CONTENEUR PRINCIPAL
               ===================================================== */

            .fullscreen-dashboard {
                width: 100%;
                max-width: 1920px;
                min-height: 100vh;
                margin: 0 auto;
                padding: 20px 24px 34px;
                display: flex;
                flex-direction: column;
                gap: 20px;
            }

            /* =====================================================
               1. HEADER EXÉCUTIF
               ===================================================== */

            .dash-header {
                width: 100%;
                min-height: 76px;
                padding: 16px 24px;
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 16px;
                background: var(--surface);
                border: 1px solid var(--border);
                border-radius: var(--radius-card);
                box-shadow: var(--shadow-sm);
            }

            .eyebrow {
                display: block;
                margin-bottom: 5px;
                color: var(--primary);
                font-size: 11px;
                font-weight: 800;
                letter-spacing: 1px;
                text-transform: uppercase;
            }

            .dash-header h1 {
                color: var(--primary-hover);
                font-size: 21px;
                font-weight: 800;
                letter-spacing: -0.35px;
            }

            .header-right {
                display: flex;
                align-items: center;
                gap: 10px;
                flex-shrink: 0;
            }

            /* =====================================================
               2. BOUTONS
               ===================================================== */

            .btn {
                height: 37px;
                padding: 0 15px;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 7px;
                border: none;
                border-radius: 9px;
                font-size: 12.5px;
                font-weight: 650;
                text-decoration: none;
                cursor: pointer;
                white-space: nowrap;
                flex-shrink: 0;
                transition:
                    background 0.18s ease,
                    border-color 0.18s ease,
                    box-shadow 0.18s ease,
                    transform 0.18s ease;
            }

            .btn:disabled {
                opacity: 0.42;
                cursor: default;
            }

            .btn-primary {
                background: var(--primary);
                color: var(--color-text-on-primary);
            }

            .btn-primary:hover:not(:disabled) {
                background: var(--primary-hover);
                transform: translateY(-1px);
                box-shadow: var(--shadow-sm);
            }

            .btn-secondary {
                background: var(--surface-alt);
                color: var(--text);
                border: 1px solid var(--border);
            }

            .btn-secondary:hover:not(:disabled) {
                background: var(--color-surface-hover);
                border-color: var(--primary);
            }

            /* =====================================================
               3. BARRE DE FILTRES
               ===================================================== */

            .filter-bar {
                width: 100%;
                padding: 13px 18px;
                background: var(--surface);
                border: 1px solid var(--border);
                border-radius: var(--radius-card);
                box-shadow: var(--shadow-sm);
                overflow-x: auto;
                scrollbar-width: thin;
            }

            .filter-row {
                width: 100%;
                min-width: max-content;
                display: flex;
                flex-direction: row;
                flex-wrap: nowrap;
                align-items: flex-end;
                gap: 11px;
            }

            .f-field {
                min-width: 135px;
                flex: 1 1 0;
                display: flex;
                flex-direction: column;
                gap: 6px;
            }

            .f-field.f-search {
                min-width: 210px;
                flex: 1.6 1 0;
            }

            .f-field.f-entite {
                min-width: 195px;
                flex: 1.5 1 0;
            }

            .f-field label {
                color: var(--muted);
                font-size: 11px;
                font-weight: 750;
                letter-spacing: 0.4px;
                text-transform: uppercase;
                white-space: nowrap;
            }

            .f-field label small {
                font-weight: 600;
                opacity: 0.75;
            }

            .f-field input,
            .f-field select {
                width: 100%;
                height: 37px;
                padding: 0 11px;
                background: var(--surface);
                color: var(--text);
                border: 1px solid var(--border);
                border-radius: 8px;
                outline: none;
                font-size: 12.5px;
                transition:
                    border-color 0.16s ease,
                    box-shadow 0.16s ease,
                    background 0.16s ease;
            }

            .f-field input:focus,
            .f-field select:focus {
                border-color: var(--primary);
                box-shadow: 0 0 0 3px var(--glow);
            }

            .f-field input.is-active,
            .f-field select.is-active {
                background: var(--primary-active-bg);
                border-color: var(--primary);
                font-weight: 650;
            }

            .f-actions {
                display: flex;
                align-items: center;
                flex-wrap: nowrap;
                gap: 8px;
                flex: 0 0 auto;
            }

            /* =====================================================
               4. CARTES KPI
               ===================================================== */

            .kpi-strip {
                width: 100%;
                display: grid;
                grid-template-columns: repeat(5, minmax(0, 240px));
                justify-content: center;
                align-items: stretch;
                gap: 16px;
            }

            .kpi-box {
                min-width: 0;
                min-height: 126px;
                padding: 18px 20px;
                display: flex;
                flex-direction: column;
                justify-content: space-between;
                gap: 9px;
                background: var(--surface);
                border: 1px solid var(--border);
                border-top: 4px solid var(--primary);
                border-radius: var(--radius-card);
                box-shadow: var(--shadow-sm);
                text-align: left;
                transition:
                    transform 0.18s ease,
                    box-shadow 0.18s ease;
            }

            .kpi-box:hover {
                transform: translateY(-2px);
                box-shadow: var(--shadow-md);
            }

            .kpi-primary { border-top-color: var(--color-primary); }
            .kpi-info    { border-top-color: var(--color-info); }
            .kpi-success { border-top-color: var(--color-success); }
            .kpi-warning { border-top-color: var(--color-warning); }
            .kpi-danger  { border-top-color: var(--color-error); }

            .kpi-title {
                color: var(--muted);
                font-size: 11.5px;
                font-weight: 750;
                letter-spacing: 0.45px;
                text-transform: uppercase;
            }

            .kpi-val {
                color: var(--text);
                font-size: 22px;
                font-weight: 850;
                letter-spacing: -0.45px;
                font-variant-numeric: tabular-nums;
                overflow-wrap: anywhere;
            }

            .kpi-foot {
                padding-top: 7px;
                color: var(--muted);
                border-top: 1px dashed var(--border);
                font-size: 11.5px;
                font-weight: 500;
            }

            /* =====================================================
               5. ORGANISATION DES GRAPHIQUES
               
               Chaque rangée contient deux cartes.
               Les deux cartes d'une rangée ont la même hauteur.
               ===================================================== */

            .charts-row-2 {
                width: 100%;
                display: grid;
                grid-template-columns: repeat(2, minmax(0, 1fr));
                grid-auto-rows: 1fr;
                align-items: stretch;
                gap: var(--chart-gap);
            }

            .chart-card {
                width: 100%;
                min-width: 0;
                min-height: var(--chart-min-height);
                height: 100%;
                display: flex;
                flex-direction: column;
                overflow: hidden;
                background: var(--surface);
                border: 1px solid var(--border);
                border-radius: var(--radius-card);
                box-shadow: var(--shadow-card);
                transition:
                    box-shadow 0.18s ease,
                    transform 0.18s ease;
            }

            .chart-card:hover {
                box-shadow: var(--shadow-md);
            }

            .chart-head {
                min-height: 54px;
                padding: 13px 19px;
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 12px;
                background: var(--surface-alt);
                border-bottom: 1px solid var(--border);
                flex-shrink: 0;
            }

            .chart-head h2 {
                color: var(--primary-hover);
                font-size: 13.5px;
                font-weight: 750;
                line-height: 1.4;
            }

            .chart-head span {
                color: var(--muted);
                font-size: 11px;
                font-weight: 650;
                white-space: nowrap;
            }

            .inline-legend {
                display: flex;
                align-items: center;
                flex-wrap: wrap;
                gap: 12px;
                color: var(--muted);
                font-size: 11px;
                font-weight: 600;
            }

            .inline-legend span {
                display: inline-flex;
                align-items: center;
                gap: 6px;
            }

            .chart-body {
                min-width: 0;
                min-height: 0;
                padding: 19px;
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
                justify-content: center;
                overflow: hidden;
            }

            /* =====================================================
               6. GRAPHIQUES DONUTS
               ===================================================== */

            .donut-layout {
                width: 100%;
                min-height: 205px;
                display: flex;
                flex-direction: row;
                align-items: center;
                justify-content: space-around;
                gap: 20px;
            }

            .svg-donut-wrap {
                width: 150px;
                height: 150px;
                flex: 0 0 150px;
            }

            .donut-svg {
                width: 100%;
                height: 100%;
                display: block;
            }

            .donut-main-txt {
                fill: var(--text);
                font-size: 20px;
                font-weight: 850;
            }

            .donut-sub-txt {
                fill: var(--muted);
                font-size: 10px;
                font-weight: 650;
            }

            .donut-legend {
                min-width: 0;
                max-width: 280px;
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
                gap: 12px;
            }

            .leg-row {
                display: flex;
                align-items: center;
                gap: 8px;
                color: var(--muted);
                font-size: 12px;
                min-width: 0;
            }

            .leg-row strong {
                margin-left: auto;
                color: var(--text);
                font-weight: 750;
                font-variant-numeric: tabular-nums;
                white-space: nowrap;
            }

            .swatch {
                width: 11px;
                height: 11px;
                display: inline-block;
                border-radius: 3px;
                flex-shrink: 0;
            }

            .sw-primary { background: var(--color-primary); }
            .sw-success { background: var(--color-success); }
            .sw-warning { background: var(--color-warning); }
            .sw-danger  { background: var(--color-error); }
            .sw-info    { background: var(--color-info); }
            .sw-muted   { background: var(--color-border); }

            /* =====================================================
               7. SVG, HISTOGRAMMES ET COURBES
               ===================================================== */

            .responsive-svg {
                width: 100%;
                height: auto;
                max-height: 270px;
                display: block;
                overflow: visible;
            }

            .grid-line {
                stroke: var(--border);
                stroke-width: 1;
                stroke-dasharray: 3 3;
            }

            .axis-lbl {
                fill: var(--muted);
                font-size: 10px;
            }

            .axis-lbl-bold {
                fill: var(--text);
                font-size: 11px;
                font-weight: 750;
            }

            /* =====================================================
               8. BARRES HORIZONTALES
               ===================================================== */

            .hbar-list {
                max-height: 265px;
                padding-right: 5px;
                display: flex;
                flex-direction: column;
                gap: 14px;
                overflow-y: auto;
            }

            .hbar-item {
                display: flex;
                flex-direction: column;
                gap: 6px;
            }

            .hbar-meta {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 10px;
                font-size: 12px;
            }

            .hbar-meta strong {
                min-width: 0;
                overflow-wrap: anywhere;
            }

            .hbar-meta strong small {
                color: var(--muted);
                font-weight: 500;
            }

            .hbar-meta span {
                color: var(--primary-hover);
                font-weight: 750;
                font-variant-numeric: tabular-nums;
                white-space: nowrap;
            }

            .hbar-track {
                width: 100%;
                height: 9px;
                overflow: hidden;
                background: var(--surface-alt);
                border: 1px solid var(--border);
                border-radius: 99px;
            }

            .hbar-fill {
                height: 100%;
                border-radius: 99px;
                transition: width 0.3s ease;
            }

            .fill-primary { background: var(--color-primary); }
            .fill-success { background: var(--color-success); }
            .fill-warning { background: var(--color-warning); }
            .fill-info    { background: var(--color-info); }

            /* =====================================================
               9. RADAR DES ÉCHÉANCES
               ===================================================== */

            .radar-list {
                max-height: 265px;
                padding-right: 5px;
                display: flex;
                flex-direction: column;
                gap: 11px;
                overflow-y: auto;
            }

            .radar-item {
                padding: 10px 12px;
                display: flex;
                flex-direction: column;
                gap: 7px;
                background: var(--surface-alt);
                border: 1px solid var(--border);
                border-radius: 10px;
            }

            .radar-top,
            .radar-foot {
                display: flex;
                align-items: center;
                justify-content: space-between;
                gap: 9px;
                font-size: 11.5px;
            }

            .radar-top small {
                color: var(--muted);
                font-weight: 500;
            }

            .radar-tag {
                padding: 3px 8px;
                border-radius: 99px;
                font-size: 10px;
                font-weight: 750;
                white-space: nowrap;
            }

            .tone-danger {
                background: var(--tint-error);
                color: var(--color-alert-error-text);
            }

            .tone-warning {
                background: var(--tint-warning);
                color: var(--color-alert-warning-text);
            }

            .tone-info {
                background: var(--tint-info);
                color: var(--primary-hover);
            }

            .radar-track {
                position: relative;
                height: 8px;
                background: var(--surface);
                border: 1px solid var(--border);
                border-radius: 99px;
            }

            .radar-today {
                position: absolute;
                top: -3px;
                bottom: -3px;
                width: 2px;
                background: var(--text);
            }

            .radar-dot {
                position: absolute;
                top: 50%;
                width: 12px;
                height: 12px;
                transform: translate(-50%, -50%);
                border: 2px solid var(--surface);
                border-radius: 50%;
            }

            .radar-dot.tone-danger {
                background: var(--color-error);
            }

            .radar-dot.tone-warning {
                background: var(--color-warning);
            }

            .radar-dot.tone-info {
                background: var(--color-primary);
            }

            /* =====================================================
               10. ÉTATS VIDES ET MESSAGES
               ===================================================== */

            .chart-empty {
                min-height: 160px;
                padding: 36px 12px;
                display: flex;
                align-items: center;
                justify-content: center;
                color: var(--muted);
                font-size: 13px;
                text-align: center;
            }

            .chart-ok {
                min-height: 130px;
                padding: 30px 16px;
                display: flex;
                align-items: center;
                justify-content: center;
                background: var(--tint-success);
                color: var(--color-alert-success-text);
                border-radius: 10px;
                font-size: 13px;
                font-weight: 650;
                text-align: center;
            }

            /* =====================================================
               11. SCROLLBARS
               ===================================================== */

            .hbar-list,
            .radar-list,
            .filter-bar {
                scrollbar-width: thin;
                scrollbar-color: var(--color-border) transparent;
            }

            .hbar-list::-webkit-scrollbar,
            .radar-list::-webkit-scrollbar,
            .filter-bar::-webkit-scrollbar {
                width: 6px;
                height: 6px;
            }

            .hbar-list::-webkit-scrollbar-thumb,
            .radar-list::-webkit-scrollbar-thumb,
            .filter-bar::-webkit-scrollbar-thumb {
                background: var(--color-border);
                border-radius: 99px;
            }

            /* =====================================================
               12. RESPONSIVE
               ===================================================== */

            @media (min-width: 1500px) {
                .fullscreen-dashboard {
                    padding-left: 30px;
                    padding-right: 30px;
                    gap: 22px;
                }

                .charts-row-2 {
                    gap: 22px;
                }

                .chart-card {
                    min-height: 330px;
                }

                .chart-body {
                    padding: 22px;
                }
            }

            @media (max-width: 1200px) {
                .kpi-strip {
                    grid-template-columns: repeat(3, minmax(0, 240px));
                }

                .chart-card {
                    min-height: 300px;
                }
            }

            @media (max-width: 900px) {
                .charts-row-2 {
                    grid-template-columns: minmax(0, 1fr);
                    grid-auto-rows: auto;
                }

                .chart-card {
                    min-height: 290px;
                }

                .kpi-strip {
                    grid-template-columns: repeat(2, minmax(0, 240px));
                }

                .dash-header {
                    flex-wrap: wrap;
                }
            }

            @media (max-width: 560px) {
                .fullscreen-dashboard {
                    padding: 12px;
                    gap: 14px;
                }

                .dash-header {
                    padding: 15px;
                }

                .dash-header h1 {
                    font-size: 18px;
                }

                .kpi-strip {
                    grid-template-columns: minmax(0, 1fr);
                    gap: 12px;
                }

                .kpi-box {
                    min-height: 110px;
                }

                .chart-head {
                    padding: 12px 14px;
                }

                .chart-body {
                    padding: 14px;
                }

                .donut-layout {
                    flex-direction: column;
                    justify-content: center;
                }

                .donut-legend {
                    width: 100%;
                    max-width: 100%;
                }

                .inline-legend {
                    gap: 8px;
                }
            }
            """
            .replace("PRIMARY_RGB", primaryRgb)
            .replace("SUCCESS_RGB", successRgb)
            .replace("WARNING_RGB", warningRgb)
            .replace("ERROR_RGB", errorRgb)
            .replace("INFO_RGB", infoRgb)
            .replace("ACTIVE_BG", activeBg));

        return sb.toString();
    }
}
