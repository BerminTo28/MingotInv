import java.util.Map;

public final class UIThemeConfig {

    private UIThemeConfig() {}

    private enum DisplayMode { LIGHT, DARK, CUSTOM }

    public static String render(String userEmail,
                                ThemeConfig theme,
                                ThemeConfig themeRef,
                                String messageType,
                                String message,
                                String formActionPath,
                                Map<String, String> palette,
                                ThemeDefined themeDefined) {

        if (theme    == null) theme    = new ThemeConfig();
        if (themeRef == null) themeRef = new ThemeConfig();
        if (formActionPath == null) formActionPath = "/admin/parametres/theme";
        if (palette  == null) palette  = ThemeConfig.palettePourListes();
        if (themeDefined == null) themeDefined = ThemeDefined.parDefaut();

        String primaire = safeStr(theme.get("primary"));
        String accent   = safeStr(theme.get("accent"));
        String danger   = safeStr(theme.get("error"));

        DisplayMode displayMode = detectDisplayMode(theme);
        boolean isSuccess = "success".equalsIgnoreCase(messageType) && message != null && !message.isBlank();

        StringBuilder sb = new StringBuilder(16384);

        // ==================== DOCUMENT HTML COMPLET RESPONSIVE ====================
        sb.append("<!DOCTYPE html><html lang='fr'><head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<title>Configuration du thème - DASIP</title>");
        sb.append("<style>").append(getStyles(themeDefined)).append("</style>");
        sb.append("</head><body>");

        // ==================== SHELL PRINCIPAL ====================
        sb.append("<div class='app-shell'>");

        // ---------- TOOLBAR / EN-TÊTE ----------
        sb.append("<header class='app-toolbar'>");
        sb.append("<div class='toolbar-title'>");
        sb.append("<h1>🎨 Configuration du thème</h1>");
        sb.append("<span class='user-tag'>(").append(escapeHtml(safeStr(userEmail))).append(")</span>");
        sb.append("</div>");
        String contextPath = formActionPath.endsWith("/admin/parametres/theme")
                ? formActionPath.substring(0,
                        formActionPath.length() - "/admin/parametres/theme".length())
                : "";
        sb.append("<div class='actions-inline'>");
        sb.append("<a href='").append(escapeHtml(contextPath + "/ui-ministeres"))
          .append("' class='btn-theme-link' title='Gérer les ministères'>🏛️ Ministères</a>");
        sb.append("<a href='").append(escapeHtml(contextPath + "/ui-departements"))
          .append("' class='btn-theme-link' title='Gérer les départements'>🗺️ Départements</a>");
        sb.append("<a href='/admin/parametres' class='btn-icon' title='Paramètres'>←</a>");
        sb.append("<a href='/dashboard' class='btn-icon' target='_top' title='Retour au dashboard'>🏠</a>");
        sb.append("<button type='button' class='btn-icon btn-close-tab' onclick='fermerOnglet()' title='Fermer cet onglet'>✕</button>");
        sb.append("</div>");
        sb.append("</header>");

        // ---------- CONTENU PRINCIPAL (PLEIN ÉCRAN) ----------
        sb.append("<main class='app-main'>");
        sb.append("<div class='content-container'>");

        // BANNIÈRE DE STATUT
        if (message != null && !message.isBlank()) {
            String cls   = isSuccess ? "status-banner success" : "status-banner error";
            String icon  = isSuccess ? "✅" : "⚠️";
            String titre = isSuccess ? "Thème enregistré avec succès" : "Échec de l'enregistrement";

            sb.append("<div class='").append(cls).append("' role='alert'>");
            sb.append("  <div class='status-icon'>").append(icon).append("</div>");
            sb.append("  <div class='status-content'>");
            sb.append("    <div class='status-title'>").append(titre).append("</div>");
            sb.append("    <div class='status-detail'>").append(escapeHtml(message)).append("</div>");
            sb.append("  </div>");
            if (isSuccess) {
                sb.append("  <button type='button' class='btn-banner-close' onclick='fermerOnglet()'>✕ Fermer l'onglet</button>");
            } else {
                sb.append("  <button type='button' class='status-close' onclick='this.parentElement.remove()' title='Fermer'>✕</button>");
            }
            sb.append("</div>");
        }

        // APERÇU EN DIRECT
        sb.append("<section class='form-section'>");
        sb.append("<h2 class='section-title'>👁️ Aperçu en direct</h2>");
        sb.append("<div class='preview-card' id='previewCard'>");
        sb.append("  <div class='preview-header'>");
        sb.append("    <span class='preview-brand'>DASIP</span>");
        sb.append("    <button type='button' class='preview-btn'>Action</button>");
        sb.append("  </div>");
        sb.append("  <div class='preview-body'>");
        sb.append("    <span class='preview-badge'>Primaire</span>");
        sb.append("    <span class='preview-badge accent'>Accent</span>");
        sb.append("    <span class='preview-badge danger'>Erreur</span>");
        sb.append("    <p class='preview-text'>Texte principal et démonstration des couleurs en temps réel.</p>");
        sb.append("  </div>");
        sb.append("</div>");
        sb.append("</section>");

        // FORMULAIRE DE CONFIGURATION
        sb.append("<form method='POST' action='").append(escapeHtml(formActionPath))
          .append("' class='theme-form' id='themeForm'>");

        // MODE D'AFFICHAGE
        sb.append("<section class='form-section'>");
        sb.append("<h2 class='section-title'>🌓 Mode d'affichage</h2>");
        sb.append("<div class='mode-grid'>");
        appendModeRadio(sb, "LIGHT",  "☀️ Clair",  "Mode lumineux standard", displayMode == DisplayMode.LIGHT);
        appendModeRadio(sb, "DARK",   "🌙 Sombre", "Mode sombre (Dark)", displayMode == DisplayMode.DARK);
        appendModeRadio(sb, "CUSTOM", "🎨 Personnalisé", "Choisissez vos propres couleurs", displayMode == DisplayMode.CUSTOM);
        sb.append("</div>");
        sb.append("</section>");

        // COULEURS PERSONNALISÉES
        sb.append("<section class='form-section'>");
        sb.append("<h2 class='section-title'>🎨 Couleurs personnalisées</h2>");
        sb.append("<p class='section-help'>Cliquez sur une couleur de la palette : le mode « Personnalisé » s'active automatiquement.</p>");

        sb.append("<div class='pickers-grid'>");
        appendColorPicker(sb, "primaire", "Primaire", "Boutons, en-têtes, icônes", primaire, palette);
        appendColorPicker(sb, "accent",   "Accent",   "Badges, points d'attention", accent, palette);
        appendColorPicker(sb, "danger",   "Danger",   "Erreurs, suppressions, alertes", danger, palette);
        sb.append("</div>");
        sb.append("</section>");

        // ACTIONS DU FORMULAIRE
        sb.append("<div class='form-actions'>");
        sb.append("<button type='button' class='btn-secondary' onclick='fermerOnglet()'>✕ Fermer</button>");
        sb.append("<button type='button' class='btn-secondary' id='resetBtn'>↺ Valeurs par défaut</button>");
        sb.append("<button type='submit' class='btn-primary' id='saveThemeBtn'>");
        sb.append("  <span class='btn-orbit' aria-hidden='true'></span>");
        sb.append("  <span class='btn-icon'>💾</span>");
        sb.append("  <span class='btn-label'>Enregistrer le thème</span>");
        sb.append("</button>");
        sb.append("</div>");

        sb.append("</form>");
        sb.append("</div>"); // content-container
        sb.append("</main>");
        sb.append("</div>"); // app-shell

        // ==================== SCRIPT ROBUSTE ====================
        sb.append("<script>").append(getScript()).append("</script>");
        sb.append("</body></html>");

        return sb.toString();
    }

    public static String renderError(String message, ThemeConfig theme, String formActionPath, ThemeDefined themeDefined) {
        if (theme == null) theme = new ThemeConfig();
        if (formActionPath == null) formActionPath = "/admin/parametres/theme";
        if (themeDefined == null) themeDefined = ThemeDefined.parDefaut();

        StringBuilder sb = new StringBuilder(2048);
        sb.append("<!DOCTYPE html><html lang='fr'><head><meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<style>").append(getStyles(themeDefined)).append("</style>");
        sb.append("</head><body>");
        sb.append("<div class='app-shell'><main class='app-main'><div class='content-container'>");
        sb.append("<div class='error-box'>");
        sb.append("<h1>⚠️ Erreur</h1>");
        sb.append("<p>").append(escapeHtml(message)).append("</p>");
        sb.append("<div class='error-actions'>");
        sb.append("<a href='").append(escapeHtml(formActionPath)).append("' class='btn-primary'>↺ Réessayer</a>");
        sb.append("<a href='/admin/parametres' class='btn-secondary'>← Paramètres</a>");
        sb.append("</div></div></div></main></div></body></html>");
        return sb.toString();
    }

    private static DisplayMode detectDisplayMode(ThemeConfig theme) {
        String p = theme.get("primary");
        String a = theme.get("accent");
        String e = theme.get("error");

        ThemeConfig light = new ThemeConfig(ThemeConfig.Mode.LIGHT);
        ThemeConfig dark  = new ThemeConfig(ThemeConfig.Mode.DARK);

        if (p.equalsIgnoreCase(light.get("primary"))
                && a.equalsIgnoreCase(light.get("accent"))
                && e.equalsIgnoreCase(light.get("error"))) {
            return DisplayMode.LIGHT;
        }
        if (p.equalsIgnoreCase(dark.get("primary"))
                && a.equalsIgnoreCase(dark.get("accent"))
                && e.equalsIgnoreCase(dark.get("error"))) {
            return DisplayMode.DARK;
        }
        return DisplayMode.CUSTOM;
    }

    private static void appendModeRadio(StringBuilder sb, String value, String label, String desc, boolean checked) {
        sb.append("<label class='mode-card").append(checked ? " mode-card-active" : "").append("'>");
        sb.append("<input type='radio' name='themeMode' value='").append(value).append("'").append(checked ? " checked" : "").append(">");
        sb.append("<span class='mode-label'>").append(label).append("</span>");
        sb.append("<span class='mode-desc'>").append(desc).append("</span>");
        sb.append("</label>");
    }

    private static void appendColorPicker(StringBuilder sb, String name, String label, String help, String current, Map<String, String> palette) {
        sb.append("<div class='color-group' data-group='").append(name).append("'>");
        sb.append("<div class='color-header'>");
        sb.append("<div class='color-header-left'>");
        sb.append("<span class='color-label'>").append(label).append("</span>");
        sb.append("<span class='color-help'>").append(help).append("</span>");
        sb.append("</div>");
        sb.append("<div class='color-current'>");
        sb.append("<span class='color-swatch-preview' id='preview-").append(name).append("' style='background:").append(escapeHtml(current)).append("'></span>");
        sb.append("<span class='color-hex' id='hex-").append(name).append("'>").append(escapeHtml(current)).append("</span>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("<input type='hidden' name='").append(name).append("' id='input-").append(name).append("' value='").append(escapeHtml(current)).append("'>");

        sb.append("<div class='color-palette' data-palette='").append(name).append("'>");
        for (Map.Entry<String, String> e : palette.entrySet()) {
            String paletteLabel = e.getKey();
            String hex          = e.getValue();
            boolean selected    = hex.equalsIgnoreCase(current);

            sb.append("<button type='button'")
              .append(" class='color-swatch").append(selected ? " selected" : "").append("'")
              .append(" data-color='").append(escapeHtml(hex)).append("'")
              .append(" data-group='").append(name).append("'")
              .append(" title='").append(escapeHtml(paletteLabel)).append("'")
              .append(" style='background:").append(escapeHtml(hex)).append("'")
              .append(" onclick='selectionnerCouleur(this)'>")
              .append("</button>");
        }
        sb.append("</div>");
        sb.append("</div>");
    }

   private static String getScript() {
        return """
            (function(){
                'use strict';
                if (window.__themeScriptLoaded) return;
                window.__themeScriptLoaded = true;

                var LIGHT_DEFAULTS = { primaire: '#0051ff', accent: '#ffaa00', danger: '#ff1744' };
                var DARK_DEFAULTS  = { primaire: '#3385ff', accent: '#ffbb33', danger: '#ff5252' };

                window.fermerOnglet = function() {
                    try {
                        window.close();
                    } catch (e) {}
                    
                    // Fallback propre si le navigateur bloque window.close()
                    setTimeout(function() {
                        if (!window.closed) {
                            window.location.href = '/dashboard';
                        }
                    }, 100);
                };

                function appliquerPaletteObj(obj) {
                    Object.keys(obj).forEach(function(k){
                        var hex = obj[k];
                        var input   = document.getElementById('input-'   + k);
                        var preview = document.getElementById('preview-' + k);
                        var hexLbl  = document.getElementById('hex-'     + k);
                        if (input)   input.value = hex;
                        if (preview) preview.style.background = hex;
                        if (hexLbl)  hexLbl.textContent = hex;
                        var group = document.querySelector('.color-group[data-group="' + k + '"]');
                        if (group) {
                            group.querySelectorAll('.color-swatch').forEach(function(b){
                                b.classList.toggle('selected', b.getAttribute('data-color').toUpperCase() === hex.toUpperCase());
                            });
                        }
                    });
                }

                function activerMode(val) {
                    document.querySelectorAll('input[name=themeMode]').forEach(function(r){
                        var match = (r.value === val);
                        r.checked = match;
                        var card = r.closest('.mode-card');
                        if (card) card.classList.toggle('mode-card-active', match);
                    });
                }

                window.selectionnerCouleur = function(btn){
                    try {
                        var group = btn.closest('.color-group');
                        if (!group) return;
                        var groupName = group.getAttribute('data-group');
                        var hex = btn.getAttribute('data-color');
                        var input   = document.getElementById('input-'   + groupName);
                        var preview = document.getElementById('preview-' + groupName);
                        var hexLbl  = document.getElementById('hex-'     + groupName);
                        if (input)   input.value = hex;
                        if (preview) preview.style.background = hex;
                        if (hexLbl)  hexLbl.textContent = hex;
                        group.querySelectorAll('.color-swatch').forEach(function(s){ s.classList.remove('selected'); });
                        btn.classList.add('selected');
                        activerMode('CUSTOM');
                        if (typeof window.updatePreview === 'function') window.updatePreview();
                    } catch(e) { console.error('selectionnerCouleur:', e); }
                };

                document.querySelectorAll('input[name=themeMode]').forEach(function(r){
                    r.addEventListener('change', function(){
                        if (!r.checked) return;
                        activerMode(r.value);
                        if (r.value === 'LIGHT') appliquerPaletteObj(LIGHT_DEFAULTS);
                        if (r.value === 'DARK')  appliquerPaletteObj(DARK_DEFAULTS);
                        if (typeof window.updatePreview === 'function') window.updatePreview();
                    });
                });

                var resetBtn = document.getElementById('resetBtn');
                if (resetBtn) {
                    resetBtn.addEventListener('click', function(){
                        appliquerPaletteObj(LIGHT_DEFAULTS);
                        activerMode('LIGHT');
                        if (typeof window.updatePreview === 'function') window.updatePreview();
                    });
                }

                var themeForm = document.getElementById('themeForm');
                var saveBtn   = document.getElementById('saveThemeBtn');
                if (themeForm && saveBtn) {
                    themeForm.addEventListener('submit', function(){
                        saveBtn.classList.add('is-saving');
                        saveBtn.disabled = true;
                        var lbl = saveBtn.querySelector('.btn-label');
                        if (lbl) lbl.textContent = 'Enregistrement en cours...';
                    });
                }

                window.updatePreview = function(){
                    var p = document.getElementById('input-primaire');
                    var a = document.getElementById('input-accent');
                    var d = document.getElementById('input-danger');
                    var card = document.getElementById('previewCard');
                    if (!card) return;
                    if (p) card.style.setProperty('--pv-primary', p.value);
                    if (a) card.style.setProperty('--pv-accent',  a.value);
                    if (d) card.style.setProperty('--pv-danger',  d.value);
                };

                if (typeof window.updatePreview === 'function') window.updatePreview();
            })();
        """;
    }

    private static String getStyles(ThemeDefined theme) {
        return """
            :root {
__CSS_VARS__
                --toolbar-h: 56px;
            }
            * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', 'Segoe UI', sans-serif; }
            html, body {
                width: 100%;
                min-height: 100vh;
                background: var(--bg);
                color: var(--text);
                overflow-x: hidden;
            }

            .app-shell {
                display: flex;
                flex-direction: column;
                min-height: 100vh;
                width: 100%;
            }
            .app-toolbar {
                display: flex;
                align-items: center;
                justify-content: space-between;
                padding: 10px clamp(12px, 2.5vw, 28px);
                background: var(--white);
                border-bottom: 2px solid var(--primaire);
                min-height: var(--toolbar-h);
                width: 100%;
                flex-shrink: 0;
                gap: 10px;
                box-shadow: 0 2px 8px color-mix(in srgb, var(--text) 5%, transparent);
            }
            .toolbar-title { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; min-width: 0; }
            .toolbar-title h1 { font-size: clamp(14px, 2vw, 17px); font-weight: 800; color: var(--primaire-fonce); }
            .user-tag { font-size: 12px; color: var(--muted); word-break: break-all; }

            .actions-inline { display: flex; gap: 8px; align-items: center; flex-shrink: 0; flex-wrap: wrap; }
            .btn-theme-link {
                display: inline-flex; align-items: center; justify-content: center; gap: 6px;
                min-height: 38px; padding: 0 12px; border: 1px solid var(--primaire);
                border-radius: 10px; background: var(--primaire); color: var(--white);
                font-size: 12px; font-weight: 700; text-decoration: none; white-space: nowrap;
            }
            .btn-theme-link:hover { background: var(--primaire-fonce); }
            .btn-icon {
                background: var(--bg);
                border: 1px solid var(--border);
                color: var(--text);
                width: 38px; height: 38px;
                border-radius: 10px;
                cursor: pointer;
                font-size: 16px;
                display: inline-flex; align-items: center; justify-content: center;
                transition: all .15s;
                text-decoration: none;
            }
            .btn-icon:hover {
                background: var(--primaire-leger);
                border-color: var(--primaire);
                color: var(--primaire-fonce);
            }
            .btn-close-tab:hover {
                background: #fee2e2;
                border-color: #ef4444;
                color: #b91c1c;
            }

            .app-main {
                flex: 1 1 auto;
                width: 100%;
                padding: clamp(12px, 2vw, 24px);
            }
            .content-container {
                width: 100%;
                max-width: 100%;
                margin: 0 auto;
            }

            /* STATUS BANNER */
            .status-banner {
                display: flex; align-items: center; gap: 14px; flex-wrap: wrap;
                padding: 14px 18px; border-radius: 12px; margin-bottom: 18px;
                border: 1px solid; border-left-width: 5px;
            }
            .status-banner.success {
                background: var(--tertiaire-leger); color: var(--tertiaire-fonce); border-color: var(--tertiaire);
            }
            .status-banner.error {
                background: var(--primaire-leger); color: var(--primaire-fonce); border-color: var(--primaire);
            }
            .status-icon { font-size: 20px; }
            .status-content { flex: 1; min-width: 200px; }
            .status-title { font-weight: 700; font-size: 13.5px; }
            .status-detail { font-size: 12px; opacity: 0.9; }
            .status-close { background: none; border: none; font-size: 14px; cursor: pointer; color: inherit; opacity: 0.7; }
            .status-close:hover { opacity: 1; }
            .btn-banner-close {
                background: var(--tertiaire);
                color: #fff;
                border: none;
                padding: 8px 16px;
                border-radius: 8px;
                font-weight: 700;
                font-size: 12px;
                cursor: pointer;
                white-space: nowrap;
                box-shadow: 0 2px 6px rgba(0,0,0,0.15);
            }
            .btn-banner-close:hover { opacity: 0.92; transform: translateY(-1px); }

            /* SECTIONS & FORM */
            .form-section {
                background: var(--white);
                border: 1px solid var(--border);
                border-radius: 14px;
                padding: clamp(14px, 2vw, 22px);
                margin-bottom: 18px;
                width: 100%;
                box-shadow: 0 2px 8px color-mix(in srgb, var(--text) 3%, transparent);
            }
            .section-title {
                font-size: 14px; font-weight: 800; color: var(--text); margin-bottom: 12px;
                display: flex; align-items: center; gap: 8px;
            }
            .section-help { font-size: 12px; color: var(--muted); margin-bottom: 16px; font-style: italic; }

            /* PREVIEW CARD */
            .preview-card {
                --pv-primary: var(--primaire);
                --pv-accent: var(--secondaire);
                --pv-danger: var(--primaire-fonce);
                border: 1px solid var(--border); border-radius: 12px; overflow: hidden; width: 100%;
            }
            .preview-header {
                background: linear-gradient(135deg, var(--pv-primary), var(--primaire-fonce));
                color: var(--white); padding: 14px 18px; display: flex; justify-content: space-between; align-items: center;
            }
            .preview-brand { font-weight: 800; font-size: 14px; }
            .preview-btn { background: var(--white); color: var(--pv-primary); border: none; padding: 6px 14px; border-radius: 6px; font-weight: 700; font-size: 11.5px; cursor: pointer; }
            .preview-body { padding: 18px; display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
            .preview-badge { padding: 4px 12px; border-radius: 20px; font-size: 11px; font-weight: 700; background: var(--pv-primary); color: var(--white); }
            .preview-badge.accent { background: var(--pv-accent); color: var(--text); }
            .preview-badge.danger { background: var(--pv-danger); color: var(--white); }
            .preview-text { flex: 1 1 100%; margin-top: 6px; font-size: 12.5px; color: var(--muted); }

            /* MODE GRID */
            .mode-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 12px; width: 100%; }
            .mode-card {
                position: relative; display: flex; flex-direction: column; gap: 4px; padding: 14px 16px;
                background: var(--bg); border: 2px solid var(--border); border-radius: 10px; cursor: pointer; transition: all .15s;
            }
            .mode-card:hover { border-color: var(--primaire); }
            .mode-card input[type=radio] { position: absolute; opacity: 0; pointer-events: none; }
            .mode-label { font-size: 13px; font-weight: 700; color: var(--text); }
            .mode-desc { font-size: 11.5px; color: var(--muted); }
            .mode-card-active {
                border-color: var(--primaire); background: var(--primaire-leger);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 15%, transparent);
            }

            /* COLOR PICKERS */
            .pickers-grid {
                display: grid;
                grid-template-columns: repeat(auto-fit, minmax(min(100%, 340px), 1fr));
                gap: 14px;
                width: 100%;
            }
            .color-group { background: var(--bg); border: 1px solid var(--border); border-radius: 10px; padding: 14px 16px; }
            .color-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px; flex-wrap: wrap; gap: 10px; }
            .color-header-left { display: flex; flex-direction: column; gap: 2px; }
            .color-label { font-size: 13px; font-weight: 800; color: var(--text); }
            .color-help { font-size: 11px; color: var(--muted); }
            .color-current { display: flex; align-items: center; gap: 8px; background: var(--white); padding: 4px 10px; border-radius: 8px; border: 1px solid var(--border); }
            .color-swatch-preview { width: 20px; height: 20px; border-radius: 4px; border: 1px solid var(--border); }
            .color-hex { font-family: monospace; font-size: 11.5px; font-weight: 700; }
            .color-palette { display: grid; grid-template-columns: repeat(auto-fill, minmax(30px, 1fr)); gap: 6px; }
            .color-swatch { width: 100%; aspect-ratio: 1; border: 2px solid var(--border); border-radius: 6px; cursor: pointer; transition: transform .1s; padding: 0; }
            .color-swatch:hover { transform: scale(1.12); border-color: var(--primaire); }
            .color-swatch.selected { border-color: var(--primaire); box-shadow: 0 0 0 2px var(--primaire); transform: scale(1.08); }

            /* ACTIONS */
            .form-actions { display: flex; gap: 10px; justify-content: flex-end; flex-wrap: wrap; padding-top: 10px; width: 100%; }
            .btn-primary, .btn-secondary {
                padding: 11px 20px; border: none; border-radius: 8px; font-size: 12.5px; font-weight: 700; cursor: pointer; font-family: inherit; transition: all .15s; display: inline-flex; align-items: center; justify-content: center; gap: 6px; text-decoration: none;
            }
            .btn-primary { background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce)); color: var(--white); box-shadow: 0 4px 12px color-mix(in srgb, var(--primaire) 25%, transparent); }
            .btn-primary:hover { transform: translateY(-1px); }
            .btn-secondary { background: var(--border); color: var(--text); }
            .btn-secondary:hover { background: var(--muted); color: var(--white); }

            /* ERROR BOX */
            .error-box { max-width: 520px; margin: 40px auto; background: var(--white); border: 1px solid var(--border); border-radius: 16px; padding: 30px; text-align: center; }
            .error-box h1 { color: var(--primaire); font-size: 20px; margin-bottom: 10px; }
            .error-box p { color: var(--text); font-size: 13px; margin-bottom: 20px; }
            .error-actions { display: flex; gap: 10px; justify-content: center; flex-wrap: wrap; }

            /* RESPONSIVE MOBILE & TABLETTE */
            @media (max-width: 640px) {
                .app-toolbar { flex-direction: column; align-items: stretch; height: auto; }
                .actions-inline { justify-content: flex-end; }
                .form-actions { flex-direction: column; }
                .form-actions .btn-primary,
                .form-actions .btn-secondary,
                .btn-banner-close { width: 100%; justify-content: center; }
            }
        """.replace("__CSS_VARS__", buildCssVars(theme));
    }

    private static String buildCssVars(ThemeDefined t) {
        String p  = getColor(t, "primary",     "#0051ff");
        String s  = getColor(t, "accent",      "#ffaa00");
        String te = getColor(t, "success",     "#00c853");
        String bg = getColor(t, "background",  "#f8fafc");
        String tx = getColor(t, "text-primary","#0f172a");
        String mu = getColor(t, "text-secondary","#475569");
        String bd = getColor(t, "border",      "#cbd5e1");
        String wh = getColor(t, "white",       "#ffffff");

        StringBuilder sb = new StringBuilder(512);
        sb.append("    --primaire: ").append(p).append(";\n");
        sb.append("    --primaire-fonce: ").append(ThemeConfig.assombrir(p, 0.25)).append(";\n");
        sb.append("    --primaire-leger: ").append(ThemeConfig.eclaircir(p, 0.85)).append(";\n");
        sb.append("    --secondaire: ").append(s).append(";\n");
        sb.append("    --tertiaire: ").append(te).append(";\n");
        sb.append("    --tertiaire-fonce: ").append(ThemeConfig.assombrir(te, 0.25)).append(";\n");
        sb.append("    --tertiaire-leger: ").append(ThemeConfig.eclaircir(te, 0.85)).append(";\n");
        sb.append("    --bg: ").append(bg).append(";\n");
        sb.append("    --text: ").append(tx).append(";\n");
        sb.append("    --muted: ").append(mu).append(";\n");
        sb.append("    --border: ").append(bd).append(";\n");
        sb.append("    --white: ").append(wh).append(";\n");
        return sb.toString();
    }

    private static String getColor(ThemeDefined t, String key, String fallback) {
        try {
            String v = t.get(key);
            return (v != null && !v.isBlank()) ? v : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private static String safeStr(String s) { return s == null ? "" : s; }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}