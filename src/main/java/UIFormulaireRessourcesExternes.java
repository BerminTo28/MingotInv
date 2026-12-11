public class UIFormulaireRessourcesExternes {


    public static String generateFormulaire(RessourcesExternes r,
                                            String csrfToken,
                                            String contextPath,
                                            boolean canDelete) {
        return generateFormulaire(r, csrfToken, contextPath, canDelete,
                ThemeDefined.parDefaut());
    }


    public static String generateFormulaire(RessourcesExternes r,
                                            String csrfToken,
                                            String contextPath,
                                            boolean canDelete,
                                            ThemeDefined theme) {

        boolean edit = (r != null);
        RessourcesExternes ro = (r != null) ? r : new RessourcesExternes();

        if (contextPath == null) contextPath = "";
        if (theme == null) theme = ThemeDefined.parDefaut();

        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        StringBuilder sb = new StringBuilder(16384);

        // ==================== HEAD ====================
        sb.append("<!DOCTYPE html>\n");
        sb.append("<html lang='fr' data-theme='").append(mode.name().toLowerCase()).append("'>\n");
        sb.append("<head>\n");
        sb.append("<meta charset='UTF-8'>\n");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>\n");
        sb.append("<meta name='robots' content='noindex, nofollow'>\n");
        sb.append("<meta http-equiv='X-Content-Type-Options' content='nosniff'>\n");
        sb.append("<meta http-equiv='Referrer-Policy' content='no-referrer'>\n");
        sb.append("<title>")
          .append(edit ? "Modifier" : "Ajouter")
          .append(" une ressource externe - DASIP</title>\n");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>\n");
        sb.append("<link rel='stylesheet' href='https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css'>\n");
        sb.append("<style>\n").append(getStyles(theme)).append("</style>\n");
        sb.append("</head>\n<body>\n");

        sb.append("<div class='app-container'>\n");

        // ==================== HEADER ====================
        sb.append("<div class='filters-row' style='justify-content:space-between; align-items:center;'>\n");
        sb.append("<div class='header-title' style='display:flex; align-items:center; gap:10px; font-weight:800; font-size:15px; color:var(--primaire);'>\n");
        sb.append("<i class='fas fa-hand-holding-usd'></i>\n");
        sb.append("<span>Financement Externe — ").append(edit ? "Modifier la ressource" : "Nouvelle ressource").append("</span>\n");
        sb.append("</div>\n");
        sb.append("<div class='header-actions'>\n");
        sb.append("<a href='").append(esc(contextPath))
          .append("/ui-ressources-externes' class='btn btn-ghost'>\n");
        sb.append("<i class='fas fa-arrow-left'></i> Retour à la liste</a>\n");
        sb.append("</div>\n");
        sb.append("</div>\n");

        // ==================== FORMULAIRE ====================
        sb.append("<div class='section'>\n");
        sb.append("<div class='section-header'>\n");
        sb.append("<h2><i class='fas fa-")
          .append(edit ? "edit" : "plus-circle")
          .append("'></i> ")
          .append(edit ? "Modification de la ressource externe" : "Ajout d'une ressource externe")
          .append("</h2>\n");
        sb.append("</div>\n");
        sb.append("<div class='section-body'>\n");

        sb.append("<form method='post' action='")
          .append(esc(contextPath))
          .append("/handler-ressources-externes' id='ressourceForm' accept-charset='UTF-8'>\n");

        sb.append("<input type='hidden' name='action' value='")
          .append(edit ? "update" : "add").append("'>\n");

        sb.append("<input type='hidden' name='csrfToken' value='")
          .append(esc(NullSafe.str(csrfToken))).append("'>\n");

        // ==================== IDENTIFICATION ====================
        sb.append("<div class='form-section'>\n");
        sb.append("<div class='form-section-title'>Identification</div>\n");
        sb.append("<div class='form-grid'>\n");

        if (edit) {
            sb.append("<div class='form-group'>\n");
            sb.append("<label>Projet ID <span class='req'>*</span></label>\n");
            sb.append("<input type='text' name='projetId' value='")
              .append(esc(NullSafe.str(ro.getProjetId())))
              .append("' readonly class='input-readonly'>\n");
            sb.append("</div>\n");
        } else {
            sb.append("<div class='form-group'>\n");
            sb.append("<label>Projet ID <span class='req'>*</span></label>\n");
            sb.append("<input type='text' name='projetId' maxlength='50' required ")
              .append("placeholder='Ex: PIP-2025-0001'>\n");
            sb.append("</div>\n");
        }

        sb.append("<div class='form-group form-group-wide'>\n");
        sb.append("<label>Titre du projet</label>\n");
        sb.append("<input type='text' name='titreProjet' maxlength='500' ")
          .append("value='").append(esc(NullSafe.str(ro.getTitreProjet()))).append("' ")
          .append("placeholder='Titre complet du projet'>\n");
        sb.append("</div>\n");

        sb.append("</div>\n");
        sb.append("</div>\n");

        // ==================== MONTANTS ====================
        sb.append("<div class='form-section'>\n");
        sb.append("<div class='form-section-title'>Montants (HTG)</div>\n");
        sb.append("<div class='form-grid'>\n");

        sb.append(champMontant("Montant alloué", "montantAlloue", ro.getMontantAlloue()));
        sb.append(champMontant("Montant décaissé", "montantDecaisse", ro.getMontantDecaisse()));
        sb.append(champMontant("Montant engagé", "montantEngage", ro.getMontantEngage()));

        sb.append("</div>\n");
        sb.append("</div>\n");

        // ==================== BAILLEURS & ACTIVITÉS ====================
        sb.append("<div class='form-section'>\n");
        sb.append("<div class='form-section-title'>Bailleurs & activités</div>\n");
        sb.append("<div class='form-grid'>\n");

        sb.append("<div class='form-group form-group-wide'>\n");
        sb.append("<label>Bailleurs</label>\n");
        sb.append("<input type='text' name='bailleurs' ")
          .append("value='").append(esc(joinCsv(ro.getBailleur()))).append("' ")
          .append("placeholder='BID, Banque Mondiale, USAID' class='input-csv'>\n");
        sb.append("<span class='field-hint'>Séparés par des virgules. Ex : BID, Banque Mondiale</span>\n");
        sb.append("</div>\n");

        sb.append("<div class='form-group form-group-wide'>\n");
        sb.append("<label>Activités</label>\n");
        sb.append("<input type='text' name='activites' ")
          .append("value='").append(esc(joinCsv(ro.getActivites()))).append("' ")
          .append("placeholder='Terrassement, Fondations, Maçonnerie' class='input-csv'>\n");
        sb.append("<span class='field-hint'>Séparées par des virgules. Ex : Terrassement, Fondations</span>\n");
        sb.append("</div>\n");

        sb.append("</div>\n");
        sb.append("</div>\n");

        // ==================== ACTIONS ====================
        sb.append("<div class='form-actions'>\n");
        sb.append("<a href='").append(esc(contextPath))
          .append("/ui-ressources-externes' class='btn btn-ghost'>\n");
        sb.append("<i class='fas fa-times'></i> Annuler</a>\n");

        if (edit && canDelete) {
            sb.append("<button type='button' class='btn btn-danger' ")
              .append("onclick='supprimerRessource()'>\n");
            sb.append("<i class='fas fa-trash'></i> Supprimer</button>\n");
        }

        sb.append("<button type='submit' class='btn btn-primary'>\n");
        sb.append("<i class='fas fa-save'></i> ")
          .append(edit ? "Enregistrer les modifications" : "Ajouter la ressource")
          .append("</button>\n");
        sb.append("</div>\n");

        sb.append("</form>\n");
        sb.append("</div>\n");
        sb.append("</div>\n");

        sb.append("</div>\n"); // .app-container

        // ==================== SCRIPT ====================
        sb.append("<script>\n");
        sb.append("const CTX = '").append(escJs(contextPath)).append("';\n");
        sb.append("const CSRF_TOKEN = '").append(escJs(csrfToken)).append("';\n");
        sb.append("const PROJET_ID = '")
          .append(escJs(edit ? NullSafe.str(ro.getProjetId()) : ""))
          .append("';\n");
        sb.append("const IS_EDIT = ").append(edit).append(";\n");

        sb.append("""
            function supprimerRessource() {
                if (!IS_EDIT || !PROJET_ID) return;
                if (!confirm('Supprimer définitivement cette ressource externe ?')) return;

                const params = new URLSearchParams();
                params.append('action', 'delete');
                params.append('csrfToken', CSRF_TOKEN);
                params.append('projetId', PROJET_ID);

                fetch(CTX + '/handler-ressources-externes', {
                    method: 'POST',
                    credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params.toString()
                })
                .then(r => {
                    if (r.ok || r.redirected) {
                        window.location.href = CTX + '/ui-ressources-externes';
                    } else if (r.status === 403) {
                        alert('Session ou jeton CSRF invalide. Rechargez la page.');
                    } else {
                        alert('Erreur lors de la suppression.');
                    }
                })
                .catch(() => alert('Erreur réseau'));
            }

            const form = document.getElementById('ressourceForm');
            if (form) {
                let sent = false;
                form.addEventListener('submit', function (e) {
                    if (sent) { e.preventDefault(); return; }
                    sent = true;
                    const btn = form.querySelector("button[type='submit']");
                    if (btn) { btn.disabled = true; btn.style.opacity = '0.6'; }
                });
            }

            if (!IS_EDIT) {
                const first = document.querySelector("input[name='projetId']");
                if (first) first.focus();
            }

        """);
        sb.append("</script>\n");

        sb.append("</body>\n</html>");
        return sb.toString();
    }


    private static String champMontant(String label, String name, long value) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class='form-group'>\n");
        sb.append("<label>").append(esc(label)).append("</label>\n");
        sb.append("<input type='number' name='").append(esc(name)).append("' ");
        sb.append("value='").append(value).append("' min='0' step='1' inputmode='numeric' ");
        sb.append("class='input-montant' placeholder='0'>\n");
        sb.append("</div>\n");
        return sb.toString();
    }

    private static String joinCsv(java.util.List<String> list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (String s : list) {
            if (s == null || s.isBlank()) continue;
            if (!first) sb.append(", ");
            sb.append(s.trim());
            first = false;
        }
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String escJs(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '\'' -> out.append("\\'");
                case '"'  -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<'  -> out.append("\\u003C");
                case '>'  -> out.append("\\u003E");
                case '&'  -> out.append("\\u0026");
                case '\u2028' -> out.append("\\u2028");
                case '\u2029' -> out.append("\\u2029");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04X", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }


    private static String getStyles(ThemeDefined theme) {
        ThemeConfig cfg = theme.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        StringBuilder sb = new StringBuilder(4096);

        sb.append("*{box-sizing:border-box;margin:0;padding:0;}\n");
        sb.append(":root{\n");
        sb.append("  color-scheme:").append(dark ? "dark" : "light").append(";\n");

        sb.append("  --primaire:").append(primary).append(";\n");
        sb.append("  --primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";\n");
        sb.append("  --primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";\n");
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
        sb.append("  --text:").append(cfg.get("text-primary")).append(";\n");
        sb.append("  --muted:").append(cfg.get("text-secondary")).append(";\n");
        sb.append("  --border:").append(cfg.get("border")).append(";\n");

        sb.append("  --text-on-primary:").append(textOnP).append(";\n");
        sb.append("  --thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";\n");
        sb.append("  --thead-text:").append(textOnP).append(";\n");
        sb.append("  --shadow:").append(cfg.get("shadow")).append(";\n");
        sb.append("}\n");

        sb.append("""
            html, body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--bg-alt);
                color: var(--text);
                min-height: 100vh;
                font-size: 13px;
                -webkit-font-smoothing: antialiased;
            }

            .app-container {
                display: flex;
                flex-direction: column;
                min-height: 100vh;
                width: 100%;
                padding: clamp(10px, 2vw, 28px);
                gap: 12px;
            }

            /* ============ BOUTONS ============ */
            .header-actions {
                display: flex;
                gap: 6px;
                flex-wrap: wrap;
                align-items: center;
                grid-column: 3;
                justify-content: flex-end;
            }
            .header-title { grid-column: 2; justify-content: center; text-align: center; min-width: 0; }
            .btn {
                display: inline-flex;
                align-items: center;
                gap: 6px;
                padding: 8px 14px;
                border-radius: 9px;
                font-size: 12px;
                font-weight: 700;
                text-decoration: none;
                border: none;
                cursor: pointer;
                font-family: inherit;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
                white-space: nowrap;
            }
            .btn-primary {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
                box-shadow: 0 2px 0 var(--primaire-ombre), 0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);
            }
            .btn-primary:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primaire-ombre), 0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);
            }
            .btn-primary:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--primaire-ombre);
            }
            .btn-ghost {
                background: var(--card);
                color: var(--text);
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
            .btn-danger {
                background: linear-gradient(180deg, var(--error), var(--error-active));
                color: var(--text-on-primary);
                box-shadow: 0 2px 0 var(--error-active), 0 3px 8px color-mix(in srgb, var(--error) 25%, transparent);
            }
            .btn-danger:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--error-active), 0 6px 14px color-mix(in srgb, var(--error) 35%, transparent);
            }
            .btn-danger:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--error-active);
            }

            /* ============ CARTE FORMULAIRE ============ */
            .filters-row {
                display: grid;
                grid-template-columns: minmax(0, 1fr) auto minmax(0, 1fr);
                flex-wrap: wrap;
                align-items: center;
                gap: 8px 10px;
                background: var(--card);
                padding: 10px 14px;
                border-radius: 12px;
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 4px 10px var(--shadow);
            }

            .section {
                display: flex;
                flex-direction: column;
                background: var(--card);
                border-radius: 12px;
                overflow: hidden;
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 6px 16px var(--shadow);
            }
            .section-header {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
                padding: 10px 16px;
                display: flex;
                justify-content: center;
                align-items: center;
                flex-wrap: wrap;
                gap: 8px;
                text-align: center;
            }
            .section-header h2 {
                font-size: 14px;
                font-weight: 700;
                display: flex;
                align-items: center;
                gap: 8px;
            }
            .section-body {
                padding: clamp(14px, 2vw, 24px);
            }

            /* ============ SECTIONS DE FORMULAIRE ============ */
            .form-section {
                margin-bottom: 22px;
            }
            .form-section:last-of-type {
                margin-bottom: 0;
            }
            .form-section-title {
                font-size: 11px;
                font-weight: 800;
                color: var(--primaire);
                text-transform: uppercase;
                letter-spacing: 0.6px;
                padding-bottom: 6px;
                border-bottom: 2px solid var(--primaire);
                margin-bottom: 14px;
                text-align: center;
            }
            .form-grid {
                display: grid;
                grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
                gap: 14px;
            }
            .form-group {
                display: flex;
                flex-direction: column;
                gap: 4px;
            }
            .form-group-wide {
                grid-column: 1 / -1;
            }
            .form-group label {
                font-size: 10.5px;
                font-weight: 800;
                color: var(--muted);
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }
            .form-group .req {
                color: var(--error);
            }
            .form-group input {
                padding: 8px 11px;
                border: 1.5px solid var(--border);
                border-radius: 8px;
                font-size: 12.5px;
                font-family: inherit;
                background: var(--bg);
                color: var(--text);
                font-weight: 500;
                transition: all .15s ease;
                box-shadow: inset 0 1px 2px var(--shadow);
            }
            .form-group input:hover {
                border-color: var(--primaire);
                background: var(--card);
            }
            .form-group input:focus {
                outline: none;
                border-color: var(--primaire);
                background: var(--card);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);
            }
            .form-group input.input-readonly {
                background: var(--bg-alt);
                cursor: not-allowed;
                opacity: 0.8;
            }
            .form-group input.input-montant {
                text-align: right;
                font-variant-numeric: tabular-nums;
                font-weight: 700;
                color: var(--primaire);
            }
            .field-hint {
                font-size: 11px;
                color: var(--muted);
                font-style: italic;
            }

            .form-actions {
                display: flex;
                gap: 10px;
                justify-content: flex-end;
                flex-wrap: wrap;
                padding-top: 18px;
                border-top: 1px solid var(--border);
                margin-top: 16px;
            }

            /* ============ RESPONSIVE ============ */
            @media (max-width: 768px) {
                .app-container { padding: 10px; }
                .filters-row { grid-template-columns: minmax(0, 1fr); text-align: center; }
                .header-title, .header-actions { grid-column: 1; justify-content: center; }
                .header-actions { width: 100%; }
                .form-grid { grid-template-columns: 1fr; }
                .form-group-wide { grid-column: 1; }
                .form-actions { flex-direction: column; }
                .form-actions .btn { width: 100%; justify-content: center; }
            }
            """);

        return sb.toString();
    }
}