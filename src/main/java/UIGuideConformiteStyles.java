public final class UIGuideConformiteStyles {

    private UIGuideConformiteStyles() {
    }

    public static String getStyles() {
        return getStyles((ThemeConfig) null);
    }

    public static String getStyles(ThemeDefined theme) {
        return getStyles(theme != null ? theme.toThemeConfig() : null);
    }

    public static String getStyles(ThemeConfig theme) {
        boolean dark = theme != null && theme.getMode() == ThemeConfig.Mode.DARK;
        String colorScheme = dark ? "dark" : "light";

        String primary = color(theme, "primary", "#0056B3");
        String primaryHover = color(theme, "primary-hover", "#003d82");

        return """
            :root {
                --page-bg: %s;
                --surface: %s;
                --surface-hover: %s;

                --primary: %s;
                --primary-hover: %s;
                --primaire: %s;
                --primaire-fonce: %s;
                --primaire-leger: %s;
                --primaire-ombre: %s;

                --text: %s;
                --text-secondary: %s;
                --border: %s;

                --success: %s;
                --warning: %s;
                --danger: %s;

                --info-bg: %s;
                --info-text: %s;

                --success-bg: %s;
                --success-text: %s;

                --warning-bg: %s;
                --warning-text: %s;

                --danger-bg: %s;
                --danger-text: %s;

                --muted-bg: %s;
                --muted-text: %s;

                --shadow: 0 2px 5px rgba(15, 23, 42, .035), 0 8px 22px rgba(15, 23, 42, .045);
                --shadow-hover: 0 5px 12px rgba(15, 23, 42, .055), 0 16px 32px rgba(15, 23, 42, .085);
                
                color-scheme: %s;
            }

            *, *::before, *::after { box-sizing: border-box; }
            html, body { width: 100%%; min-height: 100vh; overflow-x: hidden; }
            html { scroll-behavior: smooth; }

            body {
                margin: 0;
                padding: 10px 16px 8px;
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                font-size: 13px;
                line-height: 1.5;
                color: var(--text);
                background: var(--page-bg);
            }

            .app-container {
                display: flex;
                flex-direction: column;
                height: 100vh;
                width: 100%%;
                gap: 8px;
            }

            button, select, input, a { font: inherit; }

            /* =====================================================
               BOUTONS 3D & PRINCIPAUX
            ===================================================== */

            .gc-primary-button, .btn-primary {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 8px;
                padding: 8px 16px;
                color: #ffffff;
                background: linear-gradient(180deg, var(--primary), var(--primary-hover));
                border: none;
                border-radius: 9px;
                text-decoration: none;
                font-size: 12px;
                font-weight: 700;
                cursor: pointer;
                white-space: nowrap;
                box-shadow: 0 2px 0 color-mix(in srgb, var(--primary-hover) 80%%, black),
                            0 3px 8px color-mix(in srgb, var(--primary) 25%%, transparent);
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }

            .gc-primary-button:hover, .btn-primary:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 color-mix(in srgb, var(--primary-hover) 80%%, black),
                            0 6px 14px color-mix(in srgb, var(--primary) 35%%, transparent);
            }

            .gc-primary-button:active, .btn-primary:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 color-mix(in srgb, var(--primary-hover) 80%%, black),
                            0 1px 3px color-mix(in srgb, var(--primary) 25%%, transparent);
            }

            /* =====================================================
               ALERTES
            ===================================================== */

            .gc-alert {
                display: flex;
                align-items: center;
                gap: 10px;
                width: 100%%;
                padding: 10px 14px;
                margin-bottom: 8px;
                border-radius: 9px;
                font-size: 12.5px;
                font-weight: 600;
                flex-shrink: 0;
            }

            .gc-alert-error {
                color: var(--danger-text);
                background: var(--danger-bg);
                border: 1px solid var(--danger);
            }

            .gc-alert-success {
                color: var(--success-text);
                background: var(--success-bg);
                border: 1px solid var(--success);
            }

            /* =====================================================
               PANNEAU DES FILTRES (3 colonnes)
            ===================================================== */

            .gc-filter-panel {
                background: var(--surface);
                border: 1px solid var(--border);
                border-radius: 12px;
                padding: 12px 16px;
                box-shadow: 0 2px 0 var(--border), 0 4px 10px rgba(15, 23, 42, .04);
                flex-shrink: 0;
            }

            .gc-filter-heading {
                display: flex;
                align-items: center;
                gap: 10px;
                margin-bottom: 12px;
            }

            .gc-filter-icon {
                display: flex;
                align-items: center;
                justify-content: center;
                width: 32px;
                height: 32px;
                border-radius: 8px;
                color: var(--primary);
                background: var(--info-bg);
            }

            .gc-filter-heading h2 {
                margin: 0;
                color: var(--text);
                font-size: 13px;
                font-weight: 800;
            }

            .gc-filter-heading p {
                margin: 2px 0 0;
                color: var(--text-secondary);
                font-size: 11px;
            }

            .gc-filter-form {
                display: grid;
                grid-template-columns: repeat(3, minmax(0, 1fr)) auto;
                align-items: flex-end;
                gap: 12px;
                width: 100%%;
            }

            .gc-field {
                display: flex;
                flex-direction: column;
                gap: 3px;
                min-width: 0;
            }

            .gc-field label {
                display: flex;
                align-items: center;
                gap: 6px;
                color: var(--text-secondary);
                font-size: 10px;
                font-weight: 800;
                text-transform: uppercase;
                letter-spacing: .5px;
            }

            .gc-select-wrapper {
                position: relative;
                display: flex;
                align-items: center;
                width: 100%%;
            }

            .gc-select-wrapper > i:first-child {
                position: absolute;
                left: 11px;
                z-index: 2;
                color: var(--primary);
                font-size: 13px;
                pointer-events: none;
                opacity: .7;
            }

            .gc-select {
                width: 100%%;
                padding: 7px 34px 7px 32px;
                appearance: none;
                -webkit-appearance: none;
                color: var(--text);
                background: var(--surface);
                border: 1.5px solid var(--border);
                border-radius: 8px;
                outline: none;
                cursor: pointer;
                font-size: 12.5px;
                font-weight: 500;
                box-shadow: inset 0 1px 2px rgba(15, 23, 42, .04);
                transition: all .15s ease;
            }

            .gc-select:hover {
                border-color: var(--primary);
            }

            .gc-select:focus {
                border-color: var(--primary);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primary) 14%%, transparent);
            }

            .gc-select-arrow {
                position: absolute;
                right: 11px;
                color: var(--text-secondary);
                font-size: 10px;
                pointer-events: none;
            }

            .gc-filter-actions {
                display: flex;
                align-items: center;
                gap: 8px;
            }

            .gc-filter-button, .gc-reset-button {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 6px;
                padding: 7px 14px;
                border-radius: 8px;
                font-size: 11.5px;
                font-weight: 800;
                cursor: pointer;
                text-decoration: none;
                white-space: nowrap;
                border: 1.5px solid var(--primary);
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
                text-transform: uppercase;
                letter-spacing: .4px;
            }

            .gc-filter-button {
                background: linear-gradient(180deg, var(--primary), var(--primary-hover));
                color: #ffffff;
                border-color: var(--primary-hover);
                box-shadow: 0 2px 0 var(--primary-hover), 0 3px 8px color-mix(in srgb, var(--primary) 20%%, transparent);
            }

            .gc-reset-button {
                background: var(--surface);
                color: var(--primary);
                box-shadow: 0 2px 0 var(--primary), 0 3px 8px color-mix(in srgb, var(--primary) 12%%, transparent);
            }

            .gc-filter-button:hover, .gc-reset-button:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primary), 0 6px 12px color-mix(in srgb, var(--primary) 20%%, transparent);
            }

            /* =====================================================
               SECTION & TABLEAU UNIFIÉS
            ===================================================== */

            .section, .gc-table-panel {
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
                background: var(--surface);
                border-radius: 12px;
                overflow: hidden;
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 6px 16px rgba(15, 23, 42, .05);
                min-height: 0;
            }

            .section-header, .gc-table-header {
                background: linear-gradient(180deg, var(--primary), var(--primary-hover));
                color: #ffffff;
                padding: 8px 16px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                flex-wrap: wrap;
                gap: 8px;
                flex-shrink: 0;
            }

            .section-title-group { display: flex; align-items: center; gap: 10px; }
            .section-header h2, .gc-table-header h2 {
                font-size: 13.5px;
                font-weight: 700;
                margin: 0;
            }
            .section-header p, .gc-table-header p { display: none; }

            .results-count, .gc-result-count {
                background: rgba(255, 255, 255, 0.2);
                padding: 2px 10px;
                border-radius: 50px;
                font-size: 11px;
                font-weight: 700;
                font-variant-numeric: tabular-nums;
            }

            .gc-table-scroll {
                flex: 1 1 auto;
                overflow: auto;
                min-height: 0;
            }

            .data-table, .gc-table {
                width: 100%%;
                border-collapse: separate;
                border-spacing: 0;
                font-size: 12.5px;
            }

            .data-table thead th, .gc-table th {
                position: sticky;
                top: 0;
                z-index: 5;
                background: color-mix(in srgb, var(--primary) 70%%, black);
                color: #ffffff;
                padding: 10px 14px;
                text-align: left;
                font-weight: 700;
                text-transform: uppercase;
                font-size: 10.5px;
                letter-spacing: .6px;
                white-space: nowrap;
                box-shadow: 0 2px 4px rgba(0,0,0,0.05);
            }

            .data-table td, .gc-table td {
                padding: 8px 14px;
                border-bottom: 1px solid var(--border);
                vertical-align: middle;
                background: var(--surface);
                transition: background .15s ease;
            }

            .data-table tbody tr, .gc-table tbody tr {
                transition: transform .15s ease, box-shadow .15s ease;
            }

            .data-table tbody tr:hover td, .gc-table tbody tr:hover td {
                background: color-mix(in srgb, var(--primary) 10%%, var(--surface));
            }

            .code-cell, .gc-reference {
                font-family: 'Courier New', monospace;
                font-size: 11.5px;
                font-weight: 700;
                background: var(--page-bg);
                padding: 2px 8px;
                border-radius: 6px;
                border: 1px solid var(--border);
            }

            .libelle-cell {
                max-width: 260px;
                overflow: hidden;
                text-overflow: ellipsis;
                white-space: nowrap;
            }

            /* =====================================================
               BADGES & ACTIONS
            ===================================================== */

            .gc-badge, .badge {
                padding: 3px 10px;
                border-radius: 20px;
                font-size: 11px;
                font-weight: 700;
                white-space: nowrap;
                display: inline-flex;
                align-items: center;
                gap: 5px;
            }

            .badge-success { background: var(--success-bg); color: var(--success-text); }
            .badge-warning { background: var(--warning-bg); color: var(--warning-text); }
            .badge-danger  { background: var(--danger-bg);  color: var(--danger-text); }
            .badge-neutral { background: var(--muted-bg);   color: var(--muted-text); }

            .btn-icon, .gc-icon-button {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                width: 30px;
                height: 30px;
                margin: 0 2px;
                border-radius: 8px;
                font-size: 13px;
                text-decoration: none;
                background: var(--surface);
                color: var(--text);
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border);
                cursor: pointer;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }

            .btn-icon:hover, .gc-icon-button:hover {
                transform: translateY(-1px);
                background: color-mix(in srgb, var(--primary) 12%%, var(--surface));
                border-color: var(--primary);
                box-shadow: 0 3px 0 var(--primary);
            }

            .center, .gc-actions-column { text-align: center; }

            /* =====================================================
               PIED DE PAGE & ÉTAT VIDE
            ===================================================== */

            .page-footer {
                display: flex;
                justify-content: space-between;
                align-items: center;
                padding: 4px 4px 0;
                font-size: 12px;
                color: var(--text-secondary);
                flex-shrink: 0;
            }

            .empty-state, .gc-empty-state {
                text-align: center;
                padding: 40px 20px;
                color: var(--text-secondary);
            }
            .empty-icon, .gc-empty-icon { font-size: 42px; margin-bottom: 12px; }
            .empty-state h2, .gc-empty-state h3 { font-size: 16px; color: var(--text); margin-bottom: 6px; }

            @media (max-width: 900px) {
                .gc-filter-form { grid-template-columns: 1fr; }
                .app-container { height: auto; min-height: 100vh; }
            }
            """
            .formatted(
                color(theme, "background", "#f5f7fb"),
                color(theme, "surface", "#ffffff"),
                color(theme, "surface-hover", "#f1f5f9"),
                primary,
                primaryHover,
                primary,
                color(theme, "primary-dark", "#003d82"),
                color(theme, "primary-light", "#e2e8f0"),
                color(theme, "primary-shadow", "#002b5c"),
                color(theme, "text-primary", "#172033"),
                color(theme, "text-secondary", "#64748b"),
                color(theme, "border", "#e2e8f0"),
                color(theme, "success", "#10b981"),
                color(theme, "warning", "#f59e0b"),
                color(theme, "danger", "#ef4444"),
                color(theme, "info-light", "#dbeafe"),
                color(theme, "info-text", "#1e40af"),
                color(theme, "success-light", "#d1fae5"),
                color(theme, "success-text", "#065f46"),
                color(theme, "warning-light", "#fef3c7"),
                color(theme, "warning-text", "#92400e"),
                color(theme, "danger-light", "#fee2e2"),
                color(theme, "danger-text", "#991b1b"),
                color(theme, "surface-muted", "#f1f5f9"),
                color(theme, "text-muted", "#64748b"),
                colorScheme
            );
    }

    private static String color(ThemeConfig theme, String key, String fallback) {
        if (theme == null) return fallback;
        try {
            String value = theme.get(key);
            return (value == null || value.isBlank()) ? fallback : value.trim();
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}