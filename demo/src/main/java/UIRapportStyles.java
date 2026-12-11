public class UIRapportStyles {

    public static String generer(ThemeDefined theme) {

        if (theme == null) theme = ThemeDefined.parDefaut();

        String scheme = theme.getMode() == ThemeConfig.Mode.DARK ? "dark" : "light";

        return "<style>\n"
                + theme.toCss()                       // :root { --color-primary: ...; ... }
                + ":root { color-scheme: " + scheme + "; }\n"
                + CSS
                + "\n</style>\n";
    }

    private static final String CSS = """

*, *::before, *::after {
    margin: 0;
    padding: 0;
    box-sizing: border-box;
}

/* ====== Variables locales dérivées du thème ====== */
:root {
    --primaire:        var(--color-primary);
    --primaire-fonce:  color-mix(in srgb, var(--color-primary) 78%, black);
    --primaire-clair:  var(--color-primary-subtle);
    --sur-primaire:    var(--color-text-on-primary);
    --secondaire:      var(--color-accent);
    --danger:          var(--color-error);
    --danger-bg:       var(--color-error-subtle);
    --danger-texte:    var(--color-alert-error-text);
    --danger-bordure:  var(--color-alert-error-border);
    --bg:              var(--color-background-alt);
    --card:            var(--color-card-bg);
    --champ:           var(--color-input-bg);
    --surface-alt:     var(--color-surface-alt);
    --survol:          var(--color-surface-hover);
    --text:            var(--color-text-primary);
    --muted:           var(--color-text-secondary);
    --border:          var(--color-border);
    --focus-fond:      var(--color-accent-subtle);

    --glow-primaire:   color-mix(in srgb, var(--color-primary) 35%, transparent);
    --glow-focus:      color-mix(in srgb, var(--color-primary) 15%, transparent);
    --ombre:           var(--color-shadow);

    --radius: 14px;
    --shadow:
        0 4px 0 color-mix(in srgb, var(--ombre) 40%, transparent),
        0 8px 24px color-mix(in srgb, var(--ombre) 60%, transparent);
    --shadow-hover:
        0 6px 0 color-mix(in srgb, var(--ombre) 40%, transparent),
        0 12px 28px var(--ombre);
}

html, body {
    width: 100%;
    min-height: 100vh;
    min-height: 100dvh;
    margin: 0;
    padding: 0;
    font-family: 'Inter', -apple-system, BlinkMacSystemFont, sans-serif;
    background: var(--bg);
    color: var(--text);
    transition: background .25s ease, color .25s ease;
}

::selection {
    background: var(--color-selection-bg);
    color: var(--color-selection-text);
}

.page {
    width: 100%;
    min-height: 100vh;
    min-height: 100dvh;
    display: flex;
    flex-direction: column;
    padding: 12px;
    gap: 12px;
}

.top-bar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 12px;
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: var(--radius);
    box-shadow: var(--shadow);
    padding: 14px 18px;
}

.brand {
    display: flex;
    align-items: center;
    gap: 12px;
    font-weight: 800;
    font-size: 0.95rem;
    color: var(--text);
    letter-spacing: 0.5px;
}

.brand-icon {
    width: 40px;
    height: 40px;
    border-radius: 12px;
    background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce));
    color: var(--sur-primaire);
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 1.1rem;
    box-shadow:
        0 4px 0 color-mix(in srgb, var(--primaire-fonce) 60%, transparent),
        0 6px 16px var(--glow-primaire);
}

.actions {
    display: flex;
    gap: 10px;
    flex-wrap: wrap;
}

.btn-3d {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    padding: 11px 20px;
    border: none;
    border-radius: 10px;
    font-family: inherit;
    font-size: 13px;
    font-weight: 800;
    letter-spacing: 0.4px;
    text-transform: uppercase;
    cursor: pointer;
    transition: all .15s ease;
    white-space: nowrap;
    height: 42px;
}

.btn-primary {
    background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce));
    color: var(--sur-primaire);
    box-shadow:
        0 4px 0 color-mix(in srgb, var(--primaire-fonce) 70%, black),
        0 6px 14px var(--glow-primaire);
}
.btn-primary:hover {
    transform: translateY(-2px);
    box-shadow:
        0 6px 0 color-mix(in srgb, var(--primaire-fonce) 70%, black),
        0 10px 20px var(--glow-primaire);
}
.btn-primary:active {
    transform: translateY(1px);
    box-shadow: 0 2px 0 color-mix(in srgb, var(--primaire-fonce) 70%, black);
}

.btn-secondary {
    background: linear-gradient(180deg, var(--card), var(--surface-alt));
    color: var(--text);
    border: 2px solid var(--border);
    box-shadow: 0 4px 0 color-mix(in srgb, var(--ombre) 50%, transparent);
}
.btn-secondary:hover {
    transform: translateY(-2px);
    border-color: var(--muted);
}
.btn-secondary:active {
    transform: translateY(1px);
    box-shadow: 0 2px 0 color-mix(in srgb, var(--ombre) 50%, transparent);
}

.btn-icon {
    width: 36px;
    height: 36px;
    padding: 0;
    border: 1px solid var(--border);
    background: var(--champ);
    border-radius: 8px;
    color: var(--muted);
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    transition: all .15s ease;
    box-shadow: 0 2px 0 color-mix(in srgb, var(--ombre) 40%, transparent);
}
.btn-icon:hover {
    transform: translateY(-1px);
    color: var(--text);
    border-color: var(--muted);
}
.btn-icon.danger { color: var(--danger); }
.btn-icon.danger:hover { border-color: var(--danger); }

.rapport-body {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 16px;
    max-width: 1100px;
    width: 100%;
    margin: 0 auto;
}

.rapport-meta {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: var(--radius);
    box-shadow: var(--shadow);
    padding: 14px 18px;
}

.input-titre {
    width: 100%;
    padding: 12px 14px;
    border: 2px solid var(--border);
    border-radius: 10px;
    font-size: 1.1rem;
    font-weight: 700;
    font-family: inherit;
    background: var(--surface-alt);
    color: var(--text);
    outline: none;
    transition: all .18s ease;
}
.input-titre::placeholder { color: var(--color-input-placeholder); }
.input-titre:focus {
    border-color: var(--primaire);
    background: var(--champ);
    box-shadow: 0 0 0 4px var(--glow-focus);
}

.alert-error {
    display: none;
    background: var(--danger-bg);
    border: 1px solid var(--danger-bordure);
    color: var(--danger-texte);
    padding: 12px 16px;
    border-radius: 10px;
    font-size: 0.85rem;
    font-weight: 600;
}

.liste-paragraphes {
    display: flex;
    flex-direction: column;
    gap: 16px;
}

.paragraphe-card {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: var(--radius);
    box-shadow: var(--shadow);
    padding: 16px 18px;
    display: flex;
    flex-direction: column;
    gap: 12px;
    position: relative;
    transition: box-shadow .2s ease;
}
.paragraphe-card:hover { box-shadow: var(--shadow-hover); }

.paragraphe-header {
    display: flex;
    align-items: center;
    gap: 10px;
}

.paragraphe-index {
    font-size: 0.75rem;
    font-weight: 800;
    color: var(--primaire);
    background: var(--primaire-clair);
    padding: 4px 10px;
    border-radius: 6px;
    text-transform: uppercase;
    letter-spacing: 0.5px;
}

.input-titre-paragraphe {
    flex: 1;
    padding: 10px 12px;
    border: 2px solid var(--border);
    border-radius: 8px;
    font-size: 0.95rem;
    font-weight: 700;
    font-family: inherit;
    background: var(--surface-alt);
    color: var(--text);
    outline: none;
    transition: all .18s ease;
}
.input-titre-paragraphe:focus {
    border-color: var(--primaire);
    background: var(--champ);
    box-shadow: 0 0 0 3px var(--glow-focus);
}

.mots-zone {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    min-height: 44px;
    padding: 10px;
    border: 2px dashed var(--border);
    border-radius: 10px;
    background: var(--surface-alt);
    align-items: center;
}

.mot-chip {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 6px 10px;
    background: var(--champ);
    color: var(--text);
    border: 1px solid var(--border);
    border-radius: 8px;
    font-size: 0.85rem;
    box-shadow: 0 2px 0 color-mix(in srgb, var(--ombre) 40%, transparent);
    transition: all .15s ease;
}
.mot-chip:hover {
    transform: translateY(-1px);
    box-shadow:
        0 3px 0 color-mix(in srgb, var(--ombre) 50%, transparent),
        0 6px 12px color-mix(in srgb, var(--ombre) 50%, transparent);
}

.mot-chip.gras     { font-weight: 800; }
.mot-chip.italique { font-style: italic; }
.mot-chip.souligne { text-decoration: underline; }

.mot-texte {
    cursor: text;
    outline: none;
    min-width: 20px;
}
.mot-texte:focus {
    background: var(--focus-fond);
    border-radius: 4px;
    padding: 0 3px;
}

.mot-actions {
    display: inline-flex;
    gap: 2px;
}

.mot-btn {
    width: 22px;
    height: 22px;
    padding: 0;
    border: none;
    background: transparent;
    color: var(--muted);
    border-radius: 4px;
    cursor: pointer;
    font-size: 0.7rem;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    transition: all .15s ease;
}
.mot-btn:hover {
    background: var(--survol);
    color: var(--text);
}
.mot-btn.danger:hover {
    background: var(--danger-bg);
    color: var(--danger);
}

.mot-input {
    padding: 8px 10px;
    border: 2px solid var(--border);
    border-radius: 8px;
    font-size: 0.85rem;
    font-family: inherit;
    background: var(--champ);
    color: var(--text);
    outline: none;
    width: 160px;
    transition: all .18s ease;
}
.mot-input:focus {
    border-color: var(--primaire);
    box-shadow: 0 0 0 3px var(--glow-focus);
}

.btn-ajouter-mot {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    padding: 6px 12px;
    background: var(--champ);
    border: 1px dashed var(--border);
    border-radius: 8px;
    color: var(--muted);
    font-size: 0.8rem;
    font-weight: 700;
    cursor: pointer;
    transition: all .15s ease;
}
.btn-ajouter-mot:hover {
    border-color: var(--primaire);
    color: var(--primaire);
    background: var(--primaire-clair);
}

.message-vide {
    text-align: center;
    color: var(--muted);
    font-size: 0.9rem;
    padding: 40px 20px;
    font-style: italic;
}

/* Scrollbar */
* { scrollbar-color: var(--color-scrollbar-thumb) var(--color-scrollbar-track); }

@media (max-width: 768px) {
    .page { padding: 8px; }
    .top-bar { padding: 12px 14px; }
    .paragraphe-card { padding: 14px; }
    .mot-input { width: 100%; }
}
""";
}