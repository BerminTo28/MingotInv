final class UIContratStyles {

    private UIContratStyles() {}

    static String styles(ThemeDefined t) {

        StringBuilder sb = new StringBuilder(8192);

        sb.append("*{box-sizing:border-box;margin:0;padding:0;}\n");
        sb.append(":root{\n")
          .append(buildCssVars(t))
          .append("}\n");

        sb.append("""
            [hidden] {
                display: none !important;
            }

            html, body {
                height: 100%;
            }

            body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--bg-alt);
                color: var(--text);
                font-size: 13px;
            }

            .page {
                display: flex;
                flex-direction: column;
                gap: 8px;
                height: 100vh;
                padding: 8px 12px;
            }

            /* ---------------------------------------------
               BOUTONS
               --------------------------------------------- */

            .btn {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 6px;
                padding: 8px 13px;
                border: none;
                border-radius: 8px;
                font-family: inherit;
                font-size: 12.5px;
                font-weight: 700;
                text-decoration: none;
                white-space: nowrap;
                cursor: pointer;
                transition: filter .15s ease, transform .15s ease, background .15s ease;
            }

            .btn:hover {
                filter: brightness(1.07);
                transform: translateY(-1px);
            }

            .btn:disabled {
                opacity: .45;
                cursor: default;
                transform: none;
                filter: none;
            }

            .btn-sm {
                padding: 6px 9px;
                font-size: 12px;
            }

            .btn-icon {
                width: 30px;
                height: 30px;
                padding: 0;
            }

            .btn-primary {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
            }

            .btn-success {
                background: var(--success);
                color: var(--text-on-primary);
            }

            .btn-danger {
                background: var(--error);
                color: var(--text-on-primary);
            }

            .btn-warning {
                background: var(--warning);
                color: #1b1b1b;
            }

            .btn-info {
                background: var(--info);
                color: var(--text-on-primary);
            }

            .btn-secondary {
                background: var(--card);
                color: var(--text);
                border: 1px solid var(--border);
            }

            /* ---------------------------------------------
               FILTRES (barre unique, très compacte)
               --------------------------------------------- */

            .filter-panel {
                flex: 0 0 auto;
                background: var(--card);
                border: 1px solid var(--border);
                border-radius: 10px;
                padding: 8px 10px;
                box-shadow: 0 2px 6px var(--shadow);
            }

            .filter-form {
                display: grid;
                grid-template-columns:
                    minmax(200px, 2.2fr)
                    minmax(120px, 1fr)
                    minmax(170px, 1.8fr)
                    minmax(130px, 1fr)
                    minmax(130px, 1.1fr)
                    auto;
                gap: 8px;
                align-items: center;
            }

            .field {
                width: 100%;
                min-width: 0;
                height: 34px;
                padding: 0 9px;
                border: 1px solid var(--border);
                border-radius: 8px;
                background: var(--white);
                color: var(--text);
                font-family: inherit;
                font-size: 12.5px;
                outline: none;
                transition: border-color .15s ease, box-shadow .15s ease, background .15s ease;
            }

            .field:focus {
                border-color: var(--primaire);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 18%, transparent);
            }

            .field.is-active {
                border-color: var(--primaire);
                background: var(--primaire-leger);
                font-weight: 600;
            }

            .search-box {
                position: relative;
                min-width: 0;
            }

            .search-icon {
                position: absolute;
                left: 10px;
                top: 50%;
                transform: translateY(-50%);
                font-size: 12px;
                pointer-events: none;
                opacity: .7;
            }

            .search-box .field {
                padding-left: 30px;
                padding-right: 72px;
            }

            .search-box .field::-webkit-search-cancel-button {
                display: none;
            }

            .search-count {
                position: absolute;
                right: 7px;
                top: 50%;
                transform: translateY(-50%);
                padding: 2px 9px;
                border-radius: 50px;
                background: var(--primaire-leger);
                color: var(--primaire-fonce);
                font-size: 11px;
                font-weight: 700;
                font-variant-numeric: tabular-nums;
                pointer-events: none;
            }

            .filter-actions {
                display: flex;
                align-items: center;
                gap: 6px;
            }

            .filter-actions .btn-icon {
                width: 34px;
                height: 34px;
            }

            .filter-actions .btn {
                height: 34px;
                padding-top: 0;
                padding-bottom: 0;
            }

            .results-toolbar {
                display: grid;
                grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
                align-items: center;
                gap: 12px;
            }

            .results-count {
                grid-column: 1;
                min-width: 0;
            }

            .results-actions {
                grid-column: 2;
                display: flex;
                align-items: center;
                justify-content: center;
                gap: 8px;
            }

            /* ---------------------------------------------
               TABLEAU (seule zone qui défile)
               --------------------------------------------- */

            .table-container {
                flex: 1 1 auto;
                min-height: 0;
                overflow: auto;
                background: var(--card);
                border: 1px solid var(--border);
                border-radius: 10px;
                box-shadow: 0 2px 6px var(--shadow);
            }

            table {
                width: 100%;
                min-width: 1050px;
                border-collapse: collapse;
                text-align: left;
            }

            thead th {
                position: sticky;
                top: 0;
                z-index: 2;
                background: var(--thead-bg);
                color: var(--thead-text);
                padding: 10px 12px;
                font-size: 11px;
                font-weight: 700;
                text-transform: uppercase;
                letter-spacing: .5px;
                white-space: nowrap;
            }

            td {
                padding: 9px 12px;
                border-bottom: 1px solid var(--border);
                font-size: 12.5px;
                vertical-align: middle;
            }

            tbody tr:last-child td {
                border-bottom: none;
            }

            tbody tr:hover {
                background: linear-gradient(90deg, var(--primaire-leger), var(--card));
            }

            tbody tr.en-cours {
                opacity: .45;
                pointer-events: none;
            }

            .cell-ref {
                font-weight: 700;
                white-space: nowrap;
            }

            .cell-trunc {
                max-width: 280px;
                overflow: hidden;
                text-overflow: ellipsis;
                white-space: nowrap;
            }

            .cell-montant {
                text-align: right;
                white-space: nowrap;
                font-weight: 700;
                font-variant-numeric: tabular-nums;
            }

            .actions {
                display: flex;
                align-items: center;
                gap: 5px;
                white-space: nowrap;
            }

            .actions form {
                display: inline;
                margin: 0;
            }

            .empty-state {
                padding: 34px !important;
                text-align: center;
                color: var(--muted);
            }

            /* ---------------------------------------------
               BADGES DE STATUT
               --------------------------------------------- */

            .badge {
                display: inline-block;
                padding: 3px 9px;
                border-radius: 12px;
                font-size: 11px;
                font-weight: 700;
                white-space: nowrap;
            }

            .badge-success {
                background: var(--success-subtle);
                color: var(--success-active);
            }

            .badge-warning {
                background: var(--warning-subtle);
                color: var(--warning-active);
            }

            .badge-danger {
                background: var(--error-subtle);
                color: var(--error-active);
            }

            .badge-secondary {
                background: var(--bg-alt);
                color: var(--muted);
            }

            /* ---------------------------------------------
               NOTIFICATIONS (n'occupent aucune place)
               --------------------------------------------- */

            .toasts {
                position: fixed;
                top: 12px;
                right: 12px;
                z-index: 50;
                display: flex;
                flex-direction: column;
                gap: 8px;
                max-width: min(380px, calc(100vw - 24px));
            }

            .toast {
                display: flex;
                align-items: flex-start;
                justify-content: space-between;
                gap: 10px;
                padding: 10px 14px;
                border: 1px solid;
                border-radius: 9px;
                font-size: 12.5px;
                font-weight: 600;
                box-shadow: 0 6px 18px var(--shadow);
            }

            .toast-success {
                background: var(--success-subtle);
                color: var(--success-active);
                border-color: var(--success);
            }

            .toast-error {
                background: var(--error-subtle);
                color: var(--error-active);
                border-color: var(--error);
            }

            .toast-close {
                background: none;
                border: none;
                color: inherit;
                font-size: 16px;
                line-height: 1;
                cursor: pointer;
            }

            /* ---------------------------------------------
               RESPONSIVE
               --------------------------------------------- */

            @media (max-width: 1150px) {
                .filter-form {
                    grid-template-columns: repeat(3, minmax(0, 1fr));
                }

                .search-box {
                    grid-column: span 2;
                }

                .filter-actions {
                    grid-column: 1 / -1;
                    justify-content: flex-end;
                }
            }

            @media (max-width: 700px) {
                .page {
                    height: auto;
                    min-height: 100vh;
                    padding: 8px;
                }

                .table-container {
                    flex: 0 0 auto;
                    overflow-x: auto;
                    overflow-y: visible;
                }

                thead th {
                    position: static;
                }

                .filter-form {
                    grid-template-columns: repeat(2, minmax(0, 1fr));
                }

                .search-box {
                    grid-column: span 2;
                }

                .filter-actions {
                    grid-column: 1 / -1;
                }

                .results-toolbar {
                    display: flex;
                    flex-direction: column;
                    align-items: center;
                }

                .results-count {
                    text-align: center;
                }

                .results-actions {
                    flex-wrap: wrap;
                }
            }

            @media (max-width: 420px) {
                .filter-form {
                    grid-template-columns: 1fr;
                }

                .search-box,
                .filter-actions {
                    grid-column: auto;
                }
            }
            """);

        return sb.toString();
    }

    // =========================================================
    // VARIABLES CSS DU THÈME
    // =========================================================

    private static String buildCssVars(ThemeDefined t) {

        String primary = t.get("primary");
        String accent = t.get("accent");
        String success = t.get("success");
        String error = t.get("error");
        String warning = t.get("warning");
        String info = t.get("info");

        String bg = t.get("background");
        String bgAlt = t.get("background-alt");
        String card = t.get("card-bg");

        String textP = t.get("text-primary");
        String textS = t.get("text-secondary");

        String border = t.get("border");
        String white = t.get("white");
        String shadow = t.get("shadow");
        String textOnP = t.get("text-on-primary");

        StringBuilder sb = new StringBuilder(2048);

        sb.append("--primaire:").append(primary).append(";\n");
        sb.append("--primaire-fonce:")
          .append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("--primaire-ombre:")
          .append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("--primaire-clair:")
          .append(ThemeConfig.eclaircir(primary, 0.50)).append(";\n");
        sb.append("--primaire-leger:")
          .append(ThemeConfig.eclaircir(primary, 0.85)).append(";\n");

        sb.append("--secondaire:").append(accent).append(";\n");
        sb.append("--secondaire-fonce:")
          .append(ThemeConfig.assombrir(accent, 0.25)).append(";\n");

        sb.append("--success:").append(success).append(";\n");
        sb.append("--success-subtle:").append(t.get("success-subtle")).append(";\n");
        sb.append("--success-active:").append(t.get("success-active")).append(";\n");

        sb.append("--error:").append(error).append(";\n");
        sb.append("--error-subtle:").append(t.get("error-subtle")).append(";\n");
        sb.append("--error-active:").append(t.get("error-active")).append(";\n");

        sb.append("--warning:").append(warning).append(";\n");
        sb.append("--warning-subtle:").append(t.get("warning-subtle")).append(";\n");
        sb.append("--warning-active:").append(t.get("warning-active")).append(";\n");

        sb.append("--info:").append(info).append(";\n");
        sb.append("--info-subtle:").append(t.get("info-subtle")).append(";\n");
        sb.append("--info-active:").append(t.get("info-active")).append(";\n");

        sb.append("--bg:").append(bg).append(";\n");
        sb.append("--bg-alt:").append(bgAlt).append(";\n");
        sb.append("--card:").append(card).append(";\n");
        sb.append("--white:").append(white).append(";\n");

        sb.append("--text:").append(textP).append(";\n");
        sb.append("--muted:").append(textS).append(";\n");
        sb.append("--border:").append(border).append(";\n");

        sb.append("--text-on-primary:").append(textOnP).append(";\n");
        sb.append("--thead-bg:")
          .append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("--thead-text:").append(textOnP).append(";\n");
        sb.append("--shadow:").append(shadow).append(";\n");

        return sb.toString();
    }
}