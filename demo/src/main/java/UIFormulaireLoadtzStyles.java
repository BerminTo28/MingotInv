
final class UIFormulaireLoadtzStyles {

    private UIFormulaireLoadtzStyles() {}

    static String getStyles(ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        StringBuilder css = new StringBuilder(16384);

        // --- Variables du thème admin (--color-*) ---
        css.append(theme.toCss());

        // --- Alias historiques + ombres calculées ---
        css.append(":root {\n");
        css.append("  --primary-rgb: ").append(primaryRgb).append(";\n");

        // Primaires (rouge)
        css.append("  --rouge:        var(--color-primary);\n");
        css.append("  --rouge-fonce:  var(--color-primary-hover);\n");
        css.append("  --rouge-clair:  var(--color-primary-subtle);\n");
        css.append("  --rouge-active: var(--color-primary-active);\n");

        // Bleu institutionnel
        css.append("  --bleu:        var(--color-institutional-blue);\n");
        css.append("  --bleu-leger:  var(--color-institutional-blue-pale);\n");
        css.append("  --bleu-clair:  var(--color-institutional-blue-soft);\n");
        css.append("  --bleu-deep:   var(--color-institutional-blue-deep);\n");

        // Sémantiques
        css.append("  --vert:          var(--color-success);\n");
        css.append("  --vert-clair:    var(--color-success-subtle);\n");
        css.append("  --orange:        var(--color-warning);\n");
        css.append("  --orange-clair:  var(--color-warning-subtle);\n");

        // Neutres
        css.append("  --gris-bg:      var(--color-background-alt);\n");
        css.append("  --gris-card:    var(--color-surface);\n");
        css.append("  --gris-border:  var(--color-border);\n");
        css.append("  --gris-divider: var(--color-divider);\n");
        css.append("  --gris-surface: var(--color-surface-alt);\n");
        css.append("  --gris-texte:   var(--color-text-secondary);\n");
        css.append("  --gris-fonce:   var(--color-text-primary);\n");
        css.append("  --gris-disabled:var(--color-text-disabled);\n");
        css.append("  --txt-on-dark:  var(--color-text-on-primary);\n");

        // Ombres dérivées du primaire
        css.append("  --shadow-btn-dark:  color-mix(in srgb, var(--rouge-active) 70%, black);\n");
        css.append("  --shadow-btn-glow:  rgba(").append(primaryRgb).append(", 0.35);\n");
        css.append("  --shadow-btn-glow-strong: rgba(").append(primaryRgb).append(", 0.45);\n");
        css.append("  --shadow-focus:     rgba(").append(primaryRgb).append(", 0.15);\n");
        css.append("  --shadow-focus-strong: rgba(").append(primaryRgb).append(", 0.25);\n");
        css.append("  --shadow-card:      0 6px 0 rgba(0,0,0,0.06), 0 12px 32px rgba(0,0,0,0.08);\n");
        css.append("  --shadow-card-soft: 0 3px 0 rgba(0,0,0,0.04), 0 6px 16px rgba(0,0,0,0.05);\n");
        css.append("  --danger-active:    var(--color-error-active);\n");
        css.append("  --danger-soft:      var(--color-error-subtle);\n");
        css.append("  --danger-dark:      color-mix(in srgb, var(--color-error-active) 70%, black);\n");
        css.append("  --danger-glow:      rgba(")
           .append(ThemeConfig.rgb(theme.get("error")))
           .append(", 0.35);\n");
        css.append("  --danger-glow-strong: rgba(")
           .append(ThemeConfig.rgb(theme.get("error")))
           .append(", 0.45);\n");
        css.append("}\n\n");

        // --- CSS principal ---
        css.append("""
            * { box-sizing: border-box; margin: 0; padding: 0; }
            html, body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--gris-bg);
                color: var(--gris-fonce);
                min-height: 100vh;
                font-size: 13px;
                -webkit-font-smoothing: antialiased;
            }
            .app-container {
                width: 100%;
                max-width: 100%;
                margin: 0 auto;
                padding: 24px 32px;
            }

            /* ============================================================
               HEADER 3D
               ============================================================ */
            .page-header {
                display: flex;
                flex-direction: column;
                align-items: center;
                justify-content: center;
                text-align: center;
                gap: 18px;
                margin-bottom: 28px;
                padding: 26px 32px;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border: 1px solid var(--gris-border);
                border-radius: 18px;
                box-shadow:
                    0 6px 0 rgba(0,0,0,0.08),
                    0 12px 32px rgba(0,0,0,0.1),
                    inset 0 1px 0 var(--gris-card);
                position: relative;
            }
            .page-header::before {
                content: '';
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 4px;
                background: linear-gradient(90deg, var(--rouge), var(--rouge-fonce));
                border-radius: 18px 18px 0 0;
            }
            .header-left {
                display: flex;
                flex-direction: column;
                align-items: center;
                text-align: center;
            }
            .page-header h1 {
                font-size: 24px;
                font-weight: 800;
                color: var(--rouge-fonce);
                letter-spacing: -0.3px;
                text-align: center;
            }
            .page-header .subtitle {
                font-size: 13px;
                color: var(--gris-texte);
                margin-top: 6px;
                text-align: center;
            }
            .header-actions {
                display: flex;
                gap: 10px;
                flex-wrap: wrap;
                justify-content: center;
            }

            /* ============================================================
               BOUTONS 3D
               ============================================================ */
            .btn-3d {
                display: inline-flex;
                align-items: center;
                gap: 8px;
                padding: 12px 24px;
                border-radius: 11px;
                font-family: inherit;
                font-size: 13px;
                font-weight: 800;
                letter-spacing: 0.4px;
                cursor: pointer;
                border: none;
                text-decoration: none;
                transition: all .15s cubic-bezier(0.4, 0, 0.2, 1);
                white-space: nowrap;
                user-select: none;
                text-transform: uppercase;
            }
            .btn-3d-primary {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                box-shadow:
                    0 4px 0 var(--shadow-btn-dark),
                    0 6px 14px var(--shadow-btn-glow),
                    inset 0 1px 0 rgba(255,255,255,0.2);
            }
            .btn-3d-primary:hover {
                transform: translateY(-3px);
                background: linear-gradient(135deg,
                    color-mix(in srgb, var(--rouge) 80%, white), var(--rouge));
                box-shadow:
                    0 7px 0 var(--shadow-btn-dark),
                    0 12px 24px var(--shadow-btn-glow-strong),
                    inset 0 1px 0 rgba(255,255,255,0.25);
            }
            .btn-3d-primary:active {
                transform: translateY(2px);
                box-shadow:
                    0 1px 0 var(--shadow-btn-dark),
                    0 2px 6px var(--shadow-btn-glow);
            }
            .btn-3d-ghost {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                border: 1.5px solid var(--gris-border);
                box-shadow:
                    0 4px 0 var(--gris-border),
                    0 6px 14px rgba(0,0,0,0.08),
                    inset 0 1px 0 var(--gris-card);
            }
            .btn-3d-ghost:hover {
                transform: translateY(-3px);
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                box-shadow:
                    0 7px 0 var(--gris-border),
                    0 12px 24px rgba(0,0,0,0.12),
                    inset 0 1px 0 var(--gris-card);
            }
            .btn-3d-ghost:active {
                transform: translateY(2px);
                box-shadow: 0 1px 0 var(--gris-border), 0 2px 6px rgba(0,0,0,0.08);
            }
            .btn-3d-danger {
                background: linear-gradient(135deg, var(--color-error), var(--danger-active));
                color: var(--txt-on-dark);
                box-shadow:
                    0 4px 0 var(--danger-dark),
                    0 6px 14px var(--danger-glow),
                    inset 0 1px 0 rgba(255,255,255,0.2);
            }
            .btn-3d-danger:hover {
                transform: translateY(-3px);
                box-shadow:
                    0 7px 0 var(--danger-dark),
                    0 12px 24px var(--danger-glow-strong),
                    inset 0 1px 0 rgba(255,255,255,0.25);
            }
            .btn-3d-danger:active {
                transform: translateY(2px);
                box-shadow: 0 1px 0 var(--danger-dark), 0 2px 6px var(--danger-glow);
            }
            .btn-mini {
                padding: 9px 16px;
                font-size: 12px;
                font-weight: 700;
                border-radius: 9px;
                border: 1.5px solid var(--gris-border);
                background: var(--gris-card);
                color: var(--gris-fonce);
                cursor: pointer;
                transition: all .15s ease;
                font-family: inherit;
            }
            .btn-mini:hover {
                background: var(--bleu-clair);
                border-color: var(--bleu);
                color: var(--bleu);
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--shadow-focus);
            }

            /* ============================================================
               FORM CARD
               ============================================================ */
            .form-card {
                width: 100%;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border-radius: 20px;
                border: 1px solid var(--gris-border);
                padding: 40px 48px;
                box-shadow:
                    0 6px 0 rgba(0,0,0,0.06),
                    0 12px 32px rgba(0,0,0,0.08),
                    inset 0 1px 0 var(--gris-card);
            }

            /* ============================================================
               FIELDSET 3D
               ============================================================ */
            fieldset.form-fieldset {
                border: 1px solid var(--gris-border);
                border-radius: 16px;
                padding: 28px 32px 30px 32px;
                margin-bottom: 28px;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                box-shadow:
                    0 3px 0 rgba(0,0,0,0.04),
                    0 6px 16px rgba(0,0,0,0.05),
                    inset 0 1px 0 var(--gris-card);
                position: relative;
                transition: box-shadow .25s ease;
            }
            fieldset.form-fieldset:hover {
                box-shadow:
                    0 5px 0 rgba(0,0,0,0.06),
                    0 10px 24px rgba(0,0,0,0.08),
                    inset 0 1px 0 var(--gris-card);
            }
            fieldset.form-fieldset legend {
                font-weight: 800;
                color: var(--rouge-fonce);
                padding: 0 18px;
                font-size: 13px;
                text-transform: uppercase;
                letter-spacing: 0.7px;
                display: flex;
                align-items: center;
                gap: 12px;
                margin: 0 auto;
                text-align: center;
            }
            .legend-icon {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                width: 28px;
                height: 28px;
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                border-radius: 50%;
                font-size: 13px;
                font-weight: 800;
                box-shadow:
                    0 3px 0 var(--shadow-btn-dark),
                    0 4px 8px var(--shadow-btn-glow);
            }

            /* ============================================================
               GRILLE FORMULAIRE
               ============================================================ */
            .form-grid {
                display: grid;
                grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
                gap: 24px;
            }
            .span-2 { grid-column: 1 / -1; }

            .form-group {
                display: flex;
                flex-direction: column;
                gap: 10px;
                transition: transform .18s ease;
            }
            .form-group:hover { transform: translateY(-1px); }
            .form-group label {
                font-size: 11.5px;
                font-weight: 800;
                color: var(--rouge-fonce);
                text-transform: uppercase;
                letter-spacing: 0.5px;
                text-align: center;
            }
            .form-group .req { color: var(--rouge); }

            .form-group input,
            .form-group select,
            .form-group textarea {
                padding: 14px 16px;
                border: 2px solid var(--gris-border);
                border-radius: 11px;
                font-size: 13.5px;
                font-family: inherit;
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                transition: all .18s ease;
                box-shadow:
                    0 3px 0 rgba(0,0,0,0.05),
                    inset 0 1px 2px rgba(0,0,0,0.03);
                font-weight: 500;
                text-align: center;
            }
            .form-group input:hover,
            .form-group select:hover,
            .form-group textarea:hover {
                border-color: var(--gris-texte);
                background: var(--gris-card);
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.07),
                    inset 0 1px 2px rgba(0,0,0,0.03);
                transform: translateY(-2px);
            }
            .form-group input:focus,
            .form-group select:focus,
            .form-group textarea:focus {
                outline: none;
                border-color: var(--rouge);
                background: var(--gris-card);
                box-shadow:
                    0 0 0 5px var(--shadow-focus),
                    0 4px 0 var(--shadow-focus-strong);
                transform: translateY(-2px);
            }

            .textarea-full {
                width: 100%;
                padding: 14px 16px;
                border: 2px solid var(--gris-border);
                border-radius: 11px;
                font-size: 13.5px;
                font-family: inherit;
                resize: vertical;
                min-height: 100px;
                color: var(--gris-fonce);
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                box-shadow:
                    0 3px 0 rgba(0,0,0,0.05),
                    inset 0 1px 2px rgba(0,0,0,0.03);
                transition: all .18s ease;
                text-align: center;
                line-height: 1.5;
            }
            .textarea-full:hover { border-color: var(--gris-texte); background: var(--gris-card); }
            .textarea-full:focus {
                outline: none;
                border-color: var(--rouge);
                box-shadow:
                    0 0 0 5px var(--shadow-focus),
                    0 4px 0 var(--shadow-focus-strong);
            }

            .auto-badge {
                background: var(--bleu-leger);
                color: var(--bleu);
                font-size: 9.5px;
                padding: 4px 10px;
                border-radius: 8px;
                text-transform: lowercase;
                margin-left: 8px;
                font-weight: 800;
                letter-spacing: 0.4px;
                display: inline-block;
            }

            /* ============================================================
               TABLEAU PIP
               ============================================================ */
            .pip-multi-wrapper {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border: 2px solid var(--gris-border);
                border-radius: 14px;
                padding: 16px;
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.05),
                    0 8px 20px rgba(0,0,0,0.06),
                    inset 0 1px 0 var(--gris-card);
                width: 100%;
                max-height: 460px;
                overflow: auto;
            }
            .pip-actions {
                display: flex;
                flex-wrap: wrap;
                gap: 10px;
                align-items: center;
                margin-bottom: 14px;
                padding-bottom: 14px;
                border-bottom: 2px dashed var(--gris-border);
            }
            .pip-count {
                margin-left: auto;
                font-size: 12px;
                font-weight: 800;
                color: var(--vert);
                background: var(--vert-clair);
                padding: 6px 14px;
                border-radius: 10px;
                box-shadow: 0 2px 0 var(--vert-clair);
                letter-spacing: 0.3px;
            }
            .pip-table {
                width: 100%;
                border-collapse: collapse;
                font-size: 13px;
                background: var(--gris-card);
                border-radius: 10px;
                overflow: hidden;
                box-shadow: 0 2px 0 rgba(0,0,0,0.04);
            }
            .pip-table thead {
                background: linear-gradient(135deg, var(--bleu-deep), var(--bleu));
                color: var(--txt-on-dark);
                position: sticky;
                top: 0;
                z-index: 2;
                box-shadow: 0 3px 0 rgba(0,0,0,0.15);
            }
            .pip-table th {
                padding: 12px 16px;
                text-align: left;
                font-weight: 700;
                font-size: 10.5px;
                text-transform: uppercase;
                letter-spacing: 0.6px;
                color: var(--txt-on-dark);
            }
            .pip-table td {
                padding: 10px 16px;
                border-bottom: 1px solid var(--gris-divider);
                vertical-align: middle;
            }
            .pip-table tbody tr { transition: all .15s ease; }
            .pip-table tbody tr:hover {
                background: linear-gradient(90deg, var(--rouge-clair), var(--gris-card));
                transform: translateX(2px);
            }
            .pip-table tr.pip-row-active {
                background: linear-gradient(90deg, var(--vert-clair), var(--gris-card));
                box-shadow: inset 3px 0 0 var(--vert);
            }
            .pip-table tr.pip-row-active td { font-weight: 600; }
            .pip-checkbox,
            #pipCheckAll {
                width: 18px;
                height: 18px;
                cursor: pointer;
                accent-color: var(--rouge);
            }
            .pip-table .code-cell {
                font-family: 'Courier New', monospace;
                font-size: 11.5px;
                background: linear-gradient(180deg, var(--gris-surface), var(--gris-border));
                padding: 4px 10px;
                border-radius: 6px;
                color: var(--gris-fonce);
                font-weight: 700;
            }
            .pip-empty,
            .pip-table .loading {
                padding: 24px;
                text-align: center;
                color: var(--gris-texte);
                font-style: italic;
                font-size: 12.5px;
            }

            /* ============================================================
               TABLEAU FIOP
               ============================================================ */
            .fiop-hint {
                font-size: 12.5px;
                color: var(--bleu);
                font-style: italic;
                margin-bottom: 14px;
                text-align: center;
                padding: 10px 16px;
                background: var(--bleu-clair);
                border-left: 4px solid var(--bleu);
                border-radius: 8px;
                font-weight: 600;
            }
            .fiop-table {
                width: 100%;
                border-collapse: collapse;
                font-size: 13px;
                background: var(--gris-card);
                border-radius: 12px;
                overflow: hidden;
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.05),
                    0 8px 20px rgba(0,0,0,0.06);
            }
            .fiop-table thead {
                background: linear-gradient(135deg, var(--bleu-deep), var(--bleu));
                color: var(--txt-on-dark);
                box-shadow: 0 3px 0 rgba(0,0,0,0.15);
            }
            .fiop-table th {
                padding: 14px 16px;
                text-align: left;
                font-weight: 700;
                font-size: 10.5px;
                text-transform: uppercase;
                letter-spacing: 0.6px;
                color: var(--txt-on-dark);
            }
            .fiop-table td {
                padding: 12px 16px;
                border-bottom: 1px solid var(--gris-divider);
                vertical-align: middle;
            }
            .fiop-table tbody tr { transition: all .15s ease; }
            .fiop-table tbody tr:hover {
                background: linear-gradient(90deg, var(--rouge-clair), var(--gris-card));
            }
            .fiop-table .code-cell {
                font-family: 'Courier New', monospace;
                font-size: 11.5px;
                background: linear-gradient(180deg, var(--gris-surface), var(--gris-border));
                padding: 4px 10px;
                border-radius: 6px;
                color: var(--gris-fonce);
                font-weight: 700;
            }
            .input-montant-fiop {
                width: 100%;
                padding: 10px 14px;
                border: 2px solid var(--gris-border);
                border-radius: 9px;
                font-size: 13px;
                font-family: 'Courier New', monospace;
                text-align: right;
                font-weight: 700;
                color: var(--rouge-fonce);
                background: var(--gris-surface);
                transition: all .18s ease;
                box-shadow: 0 2px 0 rgba(0,0,0,0.04);
            }
            .input-montant-fiop:hover {
                border-color: var(--gris-texte);
                transform: translateY(-1px);
            }
            .input-montant-fiop:focus {
                outline: none;
                border-color: var(--rouge);
                box-shadow:
                    0 0 0 4px var(--shadow-focus),
                    0 3px 0 var(--shadow-focus-strong);
                transform: translateY(-1px);
            }
            .loading,
            .empty {
                padding: 28px;
                text-align: center;
                color: var(--gris-texte);
                font-style: italic;
                font-size: 13px;
            }
            .alert-error {
                padding: 14px 18px;
                background: var(--rouge-clair);
                color: var(--danger-active);
                border-radius: 10px;
                text-align: center;
                font-weight: 700;
                border: 1px solid var(--danger-soft);
                box-shadow: 0 3px 0 var(--danger-soft);
            }

            /* ============================================================
               ZONE FICHIER
               ============================================================ */
            .file-drop-zone {
                border: 3px dashed var(--gris-border);
                border-radius: 16px;
                padding: 40px 32px;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                text-align: center;
                transition: all .25s ease;
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.05),
                    inset 0 2px 6px rgba(0,0,0,0.03);
                max-width: 720px;
                margin: 0 auto;
            }
            .file-drop-zone:hover {
                border-color: var(--rouge);
                background: linear-gradient(145deg, var(--rouge-clair), var(--gris-card));
                box-shadow:
                    0 8px 0 var(--shadow-focus-strong),
                    0 14px 32px var(--shadow-focus),
                    inset 0 2px 6px var(--shadow-focus);
                transform: translateY(-3px);
            }
            .file-input { display: none; }
            .file-label-drop {
                display: block;
                cursor: pointer;
                padding: 24px;
                text-align: center;
            }
            .file-icon {
                font-size: 56px;
                margin-bottom: 14px;
                filter: drop-shadow(0 6px 8px rgba(0,0,0,0.15));
                text-align: center;
            }
            .file-text {
                font-size: 16px;
                color: var(--rouge-fonce);
                font-weight: 800;
                margin-bottom: 8px;
                text-align: center;
            }
            .file-hint {
                font-size: 12.5px;
                color: var(--gris-texte);
                text-align: center;
            }
            .file-selected {
                display: none;
                margin-top: 16px;
                padding: 16px 20px;
                background: var(--vert-clair);
                color: var(--vert);
                border-radius: 10px;
                font-size: 13px;
                font-weight: 700;
                box-shadow: 0 3px 0 var(--vert-clair);
                text-align: center;
            }
            .file-extensions {
                margin-top: 14px;
                font-size: 11.5px;
                color: var(--bleu);
                line-height: 1.5;
                background: var(--bleu-clair);
                padding: 12px 16px;
                border-radius: 10px;
                border-left: 4px solid var(--bleu);
                text-align: center;
                font-weight: 500;
            }

            .file-info-edit {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                padding: 24px;
                border-radius: 14px;
                border: 1px solid var(--gris-border);
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.04),
                    inset 0 1px 0 var(--gris-card);
                text-align: center;
            }
            .file-row {
                display: flex;
                justify-content: space-between;
                padding: 14px 4px;
                border-bottom: 1px dashed var(--gris-border);
                font-size: 13.5px;
            }
            .file-row:last-of-type { border-bottom: none; }
            .file-label { font-weight: 800; color: var(--rouge-fonce); }
            .file-value { color: var(--gris-texte); font-weight: 500; }
            .file-info-edit .btn-3d-ghost { margin-top: 18px; }
            .hint {
                font-size: 12px;
                color: var(--bleu);
                font-style: italic;
                margin-top: 16px;
                padding: 12px 16px;
                background: var(--bleu-clair);
                border-left: 4px solid var(--bleu);
                border-radius: 8px;
                text-align: center;
                font-weight: 500;
            }

            /* ============================================================
               ACTIONS
               ============================================================ */
            .form-actions {
                display: flex;
                justify-content: center;
                gap: 16px;
                padding-top: 28px;
                border-top: 2px dashed var(--gris-border);
                margin-top: 12px;
                flex-wrap: wrap;
            }

            /* ============================================================
               RESPONSIVE
               ============================================================ */
            @media (max-width: 900px) {
                .app-container { padding: 20px 16px; }
                .form-card { padding: 24px 20px; }
                fieldset.form-fieldset { padding: 22px 18px; }
                .form-grid { grid-template-columns: 1fr; gap: 20px; }
                .span-2 { grid-column: 1; }
                .form-actions { flex-direction: column; }
                .form-actions .btn-3d { width: 100%; justify-content: center; }
                .pip-actions { flex-direction: column; align-items: stretch; }
                .pip-count { margin-left: 0; text-align: center; }
            }
            @media (max-width: 600px) {
                .app-container { padding: 14px 10px; }
                .page-header { padding: 20px 18px; }
                .page-header h1 { font-size: 19px; }
                .header-actions { width: 100%; }
                .header-actions .btn-3d { flex: 1; justify-content: center; }
                .form-card { padding: 18px 14px; }
                fieldset.form-fieldset { padding: 18px 16px; }
                .pip-table th,
                .pip-table td { padding: 8px 10px; font-size: 12px; }
                .fiop-table th,
                .fiop-table td { padding: 8px 10px; font-size: 12px; }
            }
            """);

        return css.toString();
    }
}