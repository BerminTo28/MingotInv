import java.util.LinkedHashMap;
import java.util.Map;

public class UIFormulaireConformiteRessources {

    public static String getStyles(ThemeDefined theme) {
        StringBuilder sb = new StringBuilder();
        sb.append(":root {\n");
        sb.append(buildCssVars(theme));
        sb.append("}\n");

        sb.append("""
            * { box-sizing: border-box; margin: 0; padding: 0; }
            html, body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--bg-alt);
                color: var(--text);
                min-height: 100vh;
                font-size: 12px;
            }

            .app-container {
                display: flex;
                flex-direction: column;
                height: 100vh;
                width: 100%;
                padding: 10px 16px 8px;
                gap: 8px;
            }

            .fiche-form-wrapper {
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
                min-height: 0;
            }

            /* ==================== BOUTONS 3D ==================== */
            .btn {
                display: inline-flex; align-items: center; gap: 6px;
                padding: 8px 14px; border-radius: 9px;
                font-size: 12px; font-weight: 700;
                text-decoration: none; border: none; cursor: pointer;
                font-family: inherit; white-space: nowrap;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .btn-primary {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
                box-shadow: 0 2px 0 var(--primaire-ombre),
                            0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);
            }
            .btn-primary:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primaire-ombre),
                            0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);
            }
            .btn-primary:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--primaire-ombre),
                            0 1px 3px color-mix(in srgb, var(--primaire) 25%, transparent);
            }
            .btn-ghost {
                background: var(--card); color: var(--text);
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 3px 8px var(--shadow);
            }
            .btn-ghost:hover {
                background: var(--primaire-leger);
                border-color: var(--primaire);
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primaire), 0 6px 12px var(--shadow);
            }
            .btn-ghost:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--border);
            }

            /* ==================== SECTION / TABLEAUX ==================== */
            .section {
                flex: 1 1 auto;
                display: flex; flex-direction: column;
                background: var(--card);
                border-radius: 12px;
                overflow: hidden;
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 6px 16px var(--shadow);
                min-height: 0;
            }
            .section-header {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
                padding: 8px 16px;
                display: flex; justify-content: space-between; align-items: center;
                flex-wrap: wrap; gap: 8px; flex-shrink: 0;
            }
            .section-title-group { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
            .section-header h2 {
                font-size: 13.5px; font-weight: 700;
                display: flex; align-items: center; gap: 8px;
            }
            .header-actions {
                display: flex; gap: 6px; flex-wrap: wrap;
                align-items: center; margin-left: auto;
            }
            .section-body { flex: 1 1 auto; overflow: auto; padding: 16px; min-height: 0; }

            .fiche-entete-dynamique {
                background: var(--bg-alt);
                border: 2px solid var(--primaire);
                border-radius: 8px;
                padding: 12px;
                margin-bottom: 16px;
                text-align: center;
            }
            .dyn-titre { font-size: 14px; font-weight: bold; color: var(--primaire); text-transform: uppercase; margin-bottom: 6px; letter-spacing: 0.5px; }
            .dyn-article { font-size: 13px; font-weight: bold; color: var(--error); margin-bottom: 3px; }
            .dyn-alinea { font-size: 12px; font-weight: 600; color: var(--text); }

            .form-section-title {
                background: var(--bg-alt);
                color: var(--text);
                text-align: center;
                font-weight: 800;
                padding: 6px;
                font-size: 11px;
                margin: 12px 0 8px 0;
                border: 1px solid var(--border);
                text-transform: uppercase;
                letter-spacing: .5px;
                border-radius: 6px;
            }

            .info-table {
                width: 100%;
                border-collapse: collapse;
                margin-bottom: 12px;
                table-layout: fixed;
            }
            .info-table td {
                border: 1px solid var(--border);
                padding: 7px 10px;
                font-size: 12px;
                vertical-align: middle;
                color: var(--text);
                background: var(--card);
            }
            .info-table .label {
                background: var(--bg-alt);
                font-weight: 700;
                width: 18%;
            }
            .info-table .value { width: 32%; }
            .info-table input[type='text'],
            .info-table input[type='number'],
            .info-table select {
                width: 100%;
                border: none;
                background: transparent;
                font-size: 12px;
                font-family: inherit;
                padding: 2px 4px;
                color: var(--text);
            }
            .info-table input:focus,
            .info-table select:focus {
                outline: none;
                background: var(--primaire-leger);
                box-shadow: 0 0 0 1px var(--primaire);
                border-radius: 4px;
            }
            .info-table input[readonly] { background: var(--bg-alt); color: var(--muted); }
            .field-warning {
                margin-top: 6px;
                padding: 7px 9px;
                border: 1px solid var(--error);
                border-radius: 5px;
                background: var(--error-subtle);
                color: var(--error-active);
                font-size: 11px;
                font-weight: 700;
            }

            .radio-row { display: flex; flex-wrap: wrap; gap: 16px; padding: 10px 12px; background: var(--bg-alt); border: 1px solid var(--border); border-radius: 6px; }
            .radio-row label { display: inline-flex; align-items: center; gap: 6px; cursor: pointer; font-size: 12px; font-weight: 500; }
            .radio-row input[type='radio'] { cursor: pointer; width: 15px; height: 15px; accent-color: var(--primaire); }

            .pieces-table { width: 100%; border-collapse: collapse; border: 1px solid var(--border); border-radius: 6px; overflow: hidden; background: var(--card); margin-bottom: 12px; }
            .pieces-table th { background: var(--thead-bg); color: var(--thead-text); padding: 8px; font-size: 11px; text-transform: uppercase; text-align: center; font-weight: 700; letter-spacing: 0.3px; }
            .pieces-table td { border: 1px solid var(--border); padding: 6px 10px; font-size: 12px; vertical-align: middle; color: var(--text); background: var(--card); }
            .pieces-table td.center { text-align: center; width: 50px; }
            .pieces-table input[type='checkbox'] { width: 15px; height: 15px; cursor: pointer; accent-color: var(--primaire); }
            .pieces-table .sous-section { background: var(--info-subtle); font-weight: bold; color: var(--info-active); font-style: italic; padding: 6px 12px; font-size: 12px; }

            .remarques-form {
                border: 1px solid var(--border);
                padding: 10px;
                margin-bottom: 12px;
                background: var(--bg-alt);
                border-radius: 8px;
            }
            .remarques-titre {
                font-weight: 700;
                margin-bottom: 6px;
                font-size: 11.5px;
                color: var(--text);
                text-transform: uppercase;
            }
            .remarques-input {
                width: 100%;
                min-height: 70px;
                border: 1px solid var(--border);
                padding: 8px;
                font-family: inherit;
                font-size: 12px;
                resize: vertical;
                background: var(--card);
                color: var(--text);
                border-radius: 6px;
            }
            .remarques-input:focus {
                outline: none;
                border-color: var(--primaire);
                box-shadow: 0 0 0 2px color-mix(in srgb, var(--primaire) 15%, transparent);
            }

            .form-actions {
                display: flex;
                gap: 10px;
                justify-content: center;
                margin-top: 16px;
                padding-top: 12px;
                border-top: 1px solid var(--border);
            }

            .page-footer {
                display: flex; justify-content: space-between; align-items: center;
                padding: 4px 4px 0; font-size: 12px; color: var(--muted);
                flex-wrap: wrap; gap: 8px; flex-shrink: 0;
            }

            @media (max-width: 768px) {
                .info-table td { font-size: 11px; padding: 4px; }
                .info-table .label { width: auto; }
                .pieces-table td { font-size: 11px; }
                .form-actions { flex-direction: column; }
                .btn { width: 100%; justify-content: center; }
            }
            """);

        return sb.toString();
    }

    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        StringBuilder sb = new StringBuilder(2048);

        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");

        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
        sb.append("  --primaire-clair:").append(ThemeConfig.eclaircir(primary, 0.50)).append(";\n");
        sb.append("  --primaire-leger:").append(dark
                ? ThemeConfig.assombrir(primary, 0.70)
                : ThemeConfig.eclaircir(primary, 0.88)).append(";\n");

        sb.append("  --secondaire:").append(accent).append(";\n");
        sb.append("  --secondaire-fonce:").append(dark
                ? ThemeConfig.eclaircir(accent, 0.25)
                : ThemeConfig.assombrir(accent, 0.25)).append(";\n");

        sb.append("  --success:").append(cfg.get("success")).append(";\n");
        sb.append("  --success-subtle:").append(cfg.get("success-subtle")).append(";\n");
        sb.append("  --success-active:").append(cfg.get("success-active")).append(";\n");
        sb.append("  --error:").append(cfg.get("error")).append(";\n");
        sb.append("  --error-subtle:").append(cfg.get("error-subtle")).append(";\n");
        sb.append("  --error-active:").append(cfg.get("error-active")).append(";\n");
        sb.append("  --warning:").append(cfg.get("warning")).append(";\n");
        sb.append("  --warning-subtle:").append(cfg.get("warning-subtle")).append(";\n");
        sb.append("  --warning-active:").append(cfg.get("warning-active")).append(";\n");
        sb.append("  --info:").append(cfg.get("info")).append(";\n");
        sb.append("  --info-subtle:").append(cfg.get("info-subtle")).append(";\n");
        sb.append("  --info-active:").append(cfg.get("info-active")).append(";\n");

        sb.append("  --bg:").append(cfg.get("background")).append(";\n");
        sb.append("  --bg-alt:").append(cfg.get("background-alt")).append(";\n");
        sb.append("  --card:").append(cfg.get("card-bg")).append(";\n");
        sb.append("  --white:").append(cfg.get("white")).append(";\n");
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");

        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("  --thead-text:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");

        return sb.toString();
    }

    public static String getScripts() {
        StringBuilder sb = new StringBuilder();
        sb.append("<script>");
        sb.append("const ARTICLES_MAP = {");
        Map<Integer, String> articles = Constantes.ARTICLES != null
                ? Constantes.ARTICLES : new LinkedHashMap<>();
        boolean firstArticle = true;
        for (Map.Entry<Integer, String> entry : articles.entrySet()) {
            if (entry == null) continue;
            Integer key = entry.getKey();
            String value = entry.getValue();
            if (key == null || value == null) continue;

            if (!firstArticle) sb.append(",");
            sb.append("\n    ").append(key).append(": '");
            sb.append(UIFormulaireConformite.echapperJs(value)).append("'");
            firstArticle = false;
        }
        sb.append("\n};\n");

        sb.append("const MINISTERES_CODES = {");
        boolean premierMinistere = true;
        for (Map.Entry<String, String> entry : Constantes.SIGLE_DEFINITIONS.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) continue;
            if (!premierMinistere) sb.append(",");
            sb.append("\n    '")
                    .append(UIFormulaireConformite.echapperJs(entry.getKey()))
                    .append("': '")
                    .append(UIFormulaireConformite.echapperJs(entry.getValue()))
                    .append("'");
            premierMinistere = false;
        }
        sb.append("\n};\n");

        sb.append("""
            function remplirLibelle() {
                const select = document.getElementById('projetId');
                if (!select) return;
                const option = select.options[select.selectedIndex];
                if (!option) return;
                const libelle = option.getAttribute('data-libelle');
                const input = document.getElementById('libelle');
                if (input) input.value = libelle || '';
            }

            function verifierMinistereRequisition() {
                const requisition = document.getElementById('numeroRequisition');
                const projet = document.getElementById('projetId');
                const entite = document.getElementById('entite');
                const entiteDisplay = document.getElementById('entiteDisplay');
                const warning = document.getElementById('ministereWarning');
                if (!requisition || !projet || !entite || !entiteDisplay || !warning) return true;

                const digitsRequisition = requisition.value.replace(/\\D/g, '');
                const digitsProjet = projet.value.replace(/\\D/g, '');
                const codeRequisition = digitsRequisition.slice(0, 4);
                const codeProjet = digitsProjet.slice(0, 4);
                let message = '';

                requisition.setCustomValidity('');
                projet.setCustomValidity('');
                if (digitsRequisition.length < 4) {
                    entite.value = '';
                    entiteDisplay.value = '';
                    if (requisition.value.trim()) {
                        message = 'Le numéro de réquisition doit contenir au moins 4 chiffres pour identifier le ministère.';
                        requisition.setCustomValidity(message);
                    }
                } else if (!Object.prototype.hasOwnProperty.call(MINISTERES_CODES, codeRequisition)) {
                    entite.value = '';
                    entiteDisplay.value = '';
                    message = 'Le code ministère ' + codeRequisition + ' de la réquisition est inconnu.';
                    requisition.setCustomValidity(message);
                } else {
                    entite.value = MINISTERES_CODES[codeRequisition];
                    entiteDisplay.value = MINISTERES_CODES[codeRequisition];
                    if (codeProjet.length === 4 && codeRequisition !== codeProjet) {
                        message = 'Le code ministère de la réquisition (' + codeRequisition
                            + ') ne correspond pas à celui du projet (' + codeProjet
                            + '). Les 4 premiers chiffres doivent être identiques.';
                        projet.setCustomValidity(message);
                    }
                }

                warning.textContent = message;
                warning.hidden = !message;
                return !message;
            }

            function mettreAJourEntete() {
                const articleInput = document.getElementById('articleInput');
                const alineaInput = document.getElementById('alineaInput');
                const nomAlineaInput = document.getElementById('nomAlineaInput');
                const nomArticleInput = document.getElementById('nomArticleInput');

                const articleTitre = document.getElementById('articleTitre');
                const alineaTitre = document.getElementById('alineaTitre');

                if (!articleInput || !alineaInput || !nomAlineaInput) return;

                const article = articleInput.value;
                const alinea = alineaInput.value;
                const nomAlinea = nomAlineaInput.value || '';

                const nomArticle = (article && ARTICLES_MAP[parseInt(article)])
                                   ? ARTICLES_MAP[parseInt(article)]
                                   : '';

                if (nomArticleInput) {
                    nomArticleInput.value = nomArticle;
                }

                if (articleTitre) {
                    if (article && parseInt(article) > 0) {
                        articleTitre.textContent = 'ARTICLE ' + article +
                            (nomArticle ? ' - ' + nomArticle : '');
                    } else {
                        articleTitre.textContent = 'ARTICLE - À saisir';
                    }
                }

                if (alineaTitre) {
                    if (alinea && parseInt(alinea) > 0) {
                        alineaTitre.textContent = 'ALINÉA ' + alinea +
                            (nomAlinea ? ' - ' + nomAlinea : '');
                    } else {
                        alineaTitre.textContent = 'ALINÉA - À saisir';
                    }
                }
            }

            document.addEventListener('DOMContentLoaded', function() {
                remplirLibelle();
                mettreAJourEntete();
                verifierMinistereRequisition();
            });

            document.getElementById('guideForm').addEventListener('submit', function(event) {
                if (!verifierMinistereRequisition()) {
                    event.preventDefault();
                    const champInvalide = this.querySelector(':invalid');
                    if (champInvalide) champInvalide.reportValidity();
                }
            });

            function supprimerGuide() {
                if (!confirm('Supprimer définitivement ce guide ?')) return;
                const form = document.getElementById('guideForm');
                if (!form) return;
                const actionInput = document.createElement('input');
                actionInput.type = 'hidden';
                actionInput.name = 'action';
                actionInput.value = 'delete';
                form.appendChild(actionInput);
                form.submit();
            }

            document.querySelectorAll("input[name^='fourni_']").forEach(cb => {
                cb.addEventListener('change', function() {
                    if (this.checked) {
                        const code = this.name.replace('fourni_', '');
                        const cBox = document.querySelector("input[name='conforme_" + code + "']");
                        if (cBox && !cBox.checked) cBox.checked = true;
                    }
                });
            });
        """);
        sb.append("</script>");
        return sb.toString();
    }
}