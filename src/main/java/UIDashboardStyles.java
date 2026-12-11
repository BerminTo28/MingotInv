public class UIDashboardStyles {

    private UIDashboardStyles() {
        // Classe utilitaire
    }

    public static String generer(ThemeDefined theme) {

        if (theme == null) {
            theme = ThemeDefined.parDefaut();
        }

        return """
<style>

/* ============================================================
   1. RESET ET VARIABLES GLOBALES
   ============================================================ */

*, *::before, *::after {
    margin: 0;
    padding: 0;
    box-sizing: border-box;
}

:root {
__CSS_VARS__

    --shadow:
        0 4px 0 color-mix(in srgb, var(--text) 5%, transparent),
        0 8px 24px color-mix(in srgb, var(--text) 6%, transparent);

    --radius: 16px;

    --safe-top: env(safe-area-inset-top, 0px);
    --safe-bottom: env(safe-area-inset-bottom, 0px);
}

/* ============================================================
   2. DOCUMENT
   ============================================================ */

html,
body {
    width: 100%;
    min-width: 320px;

    height: 100vh;
    height: 100dvh;

    min-height: 100vh;
    min-height: 100dvh;

    margin: 0;
    padding: 0;

    font-family: 'Plus Jakarta Sans',
                 -apple-system,
                 BlinkMacSystemFont,
                 sans-serif;

    background: var(--bg);
    color: var(--text);

    overflow: hidden;

    -webkit-text-size-adjust: 100%;
    overscroll-behavior: none;
}

button,
select {
    font-family: inherit;
}

/* ============================================================
   3. CONTENEUR PRINCIPAL
   ============================================================ */

.page {
    width: 100%;
    height: 100vh;
    height: 100dvh;

    display: flex;
    flex-direction: column;

    padding: 10px;
    padding-top: calc(10px + var(--safe-top));
    padding-bottom: calc(10px + var(--safe-bottom));

    gap: 10px;
}

/* ============================================================
   4. BARRE SUPÉRIEURE
   ============================================================ */

.top-bar {
    background: var(--card);
    border: 1px solid var(--border);
    border-radius: var(--radius);
    box-shadow: var(--shadow);

    padding: 14px 18px;

    display: flex;
    flex-direction: column;
    align-items: center;

    gap: 14px;

    flex-shrink: 0;
    text-align: center;
}

.top-row {
    display: flex;
    align-items: center;
    justify-content: center;

    gap: 16px;
    flex-wrap: wrap;

    width: 100%;
}

.brand {
    display: flex;
    align-items: center;
    justify-content: center;

    gap: 10px;

    font-weight: 800;
    font-size: 0.95rem;

    color: var(--primaire-fonce);
}

.brand-icon {
    width: 42px;
    height: 42px;

    border-radius: 12px;

    background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce));

    color: var(--white);

    display: flex;
    align-items: center;
    justify-content: center;

    font-size: 1.1rem;

    box-shadow:
        0 4px 0 var(--primaire-ombre),
        0 6px 16px color-mix(in srgb, var(--primaire) 35%, transparent);
}

/* ============================================================
   5. FILTRES — UNE SEULE LIGNE
   ============================================================ */

.filters {
    display: flex;
    align-items: end;
    justify-content: space-between;

    gap: 8px;
    flex-wrap: nowrap;

    width: 100%;

    padding-top: 12px;

    border-top: 2px dashed var(--border);

    overflow-x: auto;
    scrollbar-width: thin;
}

.filters::-webkit-scrollbar {
    height: 6px;
}

.filters::-webkit-scrollbar-thumb {
    background: var(--border);
    border-radius: 3px;
}

.filter-field {
    display: flex;
    flex-direction: column;

    gap: 6px;

    transition: transform .18s ease;

    flex: 1 1 0;
    min-width: 0;
}

.filter-field:hover {
    transform: translateY(-2px);
}

.filter-field label {
    font-size: 10px;
    font-weight: 800;

    color: var(--primaire-fonce);

    text-transform: uppercase;
    letter-spacing: 0.5px;

    text-align: left;
    padding-left: 2px;

    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
}

.filter-select {
    padding: 10px 10px;

    border: 2px solid var(--border);
    border-radius: 10px;

    font-size: 12px;
    font-family: inherit;
    font-weight: 500;

    background: linear-gradient(180deg, var(--card), var(--bg));

    color: var(--text);

    outline: none;
    cursor: pointer;

    transition: all .18s ease;

    box-shadow:
        0 2px 0 color-mix(in srgb, var(--text) 4%, transparent),
        inset 0 1px 2px color-mix(in srgb, var(--text) 3%, transparent);

    width: 100%;
    min-width: 0;
    height: 40px;

    text-overflow: ellipsis;
    white-space: nowrap;
    overflow: hidden;
}

.filter-select:hover {
    border-color: var(--muted);
    background: var(--card);
    transform: translateY(-1px);
}

.filter-select:focus {
    border-color: var(--primaire);
    background: var(--card);

    box-shadow:
        0 0 0 4px color-mix(in srgb, var(--primaire) 15%, transparent),
        0 3px 0 color-mix(in srgb, var(--primaire) 20%, transparent);

    transform: translateY(-1px);
}

/* ============================================================
   6. BOUTON RÉINITIALISER
   ============================================================ */

.btn-filter-3d {
    display: inline-flex;
    align-items: center;
    justify-content: center;

    gap: 6px;

    padding: 10px 16px;

    border-radius: 10px;
    border: none;

    font-family: inherit;
    font-size: 12px;
    font-weight: 800;

    letter-spacing: 0.3px;

    cursor: pointer;
    text-decoration: none;

    transition: all 0.15s ease;

    white-space: nowrap;
    height: 40px;

    text-transform: uppercase;

    flex: 0 0 auto;
}

.btn-filter-secondary {
    background: linear-gradient(180deg, var(--card), var(--bg));

    color: var(--secondaire);

    border: 2px solid var(--secondaire);

    box-shadow:
        0 4px 0 var(--secondaire),
        0 6px 14px color-mix(in srgb, var(--secondaire) 20%, transparent);
}

.btn-filter-secondary:hover {
    transform: translateY(-3px);

    background: linear-gradient(180deg, var(--secondaire-leger), var(--secondaire-clair));

    box-shadow:
        0 7px 0 var(--secondaire),
        0 12px 24px color-mix(in srgb, var(--secondaire) 30%, transparent);
}

.btn-filter-secondary:active {
    transform: translateY(2px);

    box-shadow:
        0 1px 0 var(--secondaire),
        0 2px 6px color-mix(in srgb, var(--secondaire) 20%, transparent);
}

/* ============================================================
   7. ESPACE PRINCIPAL DU DASHBOARD
   ============================================================ */

.dashboard {
    flex: 1;
    min-height: 0;

    overflow-y: auto;
    overflow-x: hidden;

    display: flex;
    flex-direction: column;

    gap: 12px;

    padding-right: 4px;

    scrollbar-width: thin;
    scrollbar-color: var(--border) transparent;
}

.dashboard::-webkit-scrollbar {
    width: 8px;
}

.dashboard::-webkit-scrollbar-thumb {
    background: var(--border);
    border-radius: 4px;
}

/* ============================================================
   8. ALERTES ET ERREURS
   ============================================================ */

.alert-error {
    display: none;

    background: var(--primaire-leger);
    border: 1px solid var(--primaire-clair);

    color: var(--primaire-fonce);

    padding: 12px 16px;

    border-radius: 10px;

    font-size: 0.85rem;
    font-weight: 600;

    margin-bottom: 8px;
}

/* ============================================================
   9. INDICATEURS KPI
   ============================================================ */

.kpi-row {
    display: grid;

    grid-template-columns: minmax(220px, 320px) 1fr;

    gap: 12px;

    flex-shrink: 0;
    align-items: stretch;
}

.kpi-exec {
    background: var(--card);

    border: 1px solid var(--border);
    border-radius: 14px;

    box-shadow: var(--shadow);

    padding: 18px 20px;

    position: relative;
    overflow: hidden;

    display: flex;
    flex-direction: column;

    justify-content: center;
    gap: 6px;
}

.kpi-exec::before {
    content: '';

    position: absolute;

    top: 0;
    left: 0;
    right: 0;

    height: 4px;

    background: linear-gradient(90deg, var(--primaire), var(--primaire-fonce));
}

.kpi-exec-label {
    font-size: 0.7rem;

    color: var(--muted);
    font-weight: 700;

    text-transform: uppercase;
    letter-spacing: 0.5px;

    display: flex;
    align-items: center;

    gap: 6px;
}

.kpi-exec-label i {
    color: var(--primaire);
}

.kpi-exec-value {
    font-size: clamp(2rem, 3.4vw, 2.8rem);

    font-weight: 800;
    line-height: 1.05;

    color: var(--primaire);

    font-variant-numeric: tabular-nums;

    transition: color 0.3s ease;
}

.kpi-exec-value small {
    font-size: 0.45em;

    color: var(--muted);
    font-weight: 700;

    margin-left: 4px;
}

.kpi-exec-bar {
    margin-top: 8px;

    height: 8px;
    border-radius: 4px;

    background: var(--border);

    overflow: hidden;
    position: relative;
}

.kpi-exec-bar-fill {
    height: 100%;

    border-radius: 4px;

    background: linear-gradient(90deg, var(--secondaire), var(--tertiaire));

    transition: width 0.5s ease, background 0.3s ease;
}

.kpi-exec-hint {
    font-size: 0.7rem;

    color: var(--muted);

    margin-top: 6px;
    font-weight: 500;
}

/* ============================================================
   10. TABLEAU DES TOTAUX CONSOLIDÉS
   ============================================================ */

.kpi-table-card {
    background: var(--card);

    border: 1px solid var(--border);
    border-radius: 14px;

    box-shadow: var(--shadow);

    padding: 14px 18px;

    overflow: hidden;

    display: flex;
    flex-direction: column;

    justify-content: center;
}

.kpi-table-title {
    font-size: 0.7rem;

    color: var(--primaire-fonce);
    font-weight: 800;

    text-transform: uppercase;
    letter-spacing: 0.5px;

    margin-bottom: 8px;

    display: flex;
    align-items: center;

    gap: 6px;
}

.kpi-table-title i {
    color: var(--primaire);
}

.kpi-table {
    width: 100%;

    border-collapse: collapse;

    font-size: 0.85rem;

    font-variant-numeric: tabular-nums;
}

.kpi-table tr {
    border-bottom: 1px dashed var(--border);
}

.kpi-table tr:last-child {
    border-bottom: none;
}

.kpi-table td {
    padding: 9px 4px;
    vertical-align: middle;
}

.kpi-table td.label {
    color: var(--muted);

    font-weight: 600;
    font-size: 0.78rem;

    text-align: left;
    width: 60%;
}

.kpi-table td.label i {
    display: inline-block;

    width: 16px;

    text-align: center;
    margin-right: 6px;

    opacity: 0.85;
}

.kpi-table td.value {
    text-align: right;

    font-weight: 800;
    color: var(--text);

    font-size: 0.9rem;
    white-space: nowrap;
}

.kpi-table td.value small {
    color: var(--muted);

    font-size: 0.72em;
    font-weight: 600;

    margin-left: 3px;
}

.kpi-table tr.row-alloc td.label i { color: var(--primaire); }
.kpi-table tr.row-cout  td.label i { color: var(--tertiaire); }
.kpi-table tr.row-moy   td.label i { color: var(--secondaire); }
.kpi-table tr.row-proj  td.label i { color: var(--primaire); }
.kpi-table tr.row-per   td.label i { color: var(--tertiaire); }

.kpi-table tr.row-alloc td:first-child { border-left: 3px solid var(--primaire);   padding-left: 10px; }
.kpi-table tr.row-cout  td:first-child { border-left: 3px solid var(--tertiaire);  padding-left: 10px; }
.kpi-table tr.row-moy   td:first-child { border-left: 3px solid var(--secondaire); padding-left: 10px; }
.kpi-table tr.row-proj  td:first-child { border-left: 3px solid var(--primaire);   padding-left: 10px; }
.kpi-table tr.row-per   td:first-child { border-left: 3px solid var(--tertiaire);  padding-left: 10px; }

/* ============================================================
   11. GRILLE DES GRAPHIQUES (12 colonnes)
   ============================================================ */

.charts-grid {
    display: grid;

    grid-template-columns: repeat(12, minmax(0, 1fr));

    gap: 12px;
}

.chart-card {
    --accent: var(--primaire);

    background: var(--card);

    border-radius: 14px;

    padding: 16px;

    border: 1px solid var(--border);
    box-shadow: var(--shadow);

    display: flex;
    flex-direction: column;

    gap: 12px;

    min-width: 0;
    min-height: 380px;

    grid-column: span 4;
}

.chart-card.span-4 { grid-column: span 4; }
.chart-card.span-8 { grid-column: span 8; }

.chart-card[data-accent="secondaire"] { --accent: var(--secondaire); }
.chart-card[data-accent="tertiaire"]  { --accent: var(--tertiaire); }

/* En-tête de carte : titre + sous-titre explicatif */

.chart-head {
    border-bottom: 3px solid var(--accent);

    padding-bottom: 8px;

    text-align: center;

    flex-shrink: 0;
}

.chart-head h3 {
    font-size: 0.9rem;
    font-weight: 700;

    color: var(--text);

    display: flex;
    align-items: center;
    justify-content: center;

    gap: 8px;

    margin: 0;
}

.chart-head h3 i {
    color: var(--accent);
    font-size: 0.9rem;
}

.chart-sub {
    display: block;

    margin-top: 3px;

    font-size: 0.68rem;
    font-weight: 500;

    color: var(--muted);
}

/* ============================================================
   12. ZONE DE DESSIN DES GRAPHIQUES
   ============================================================ */

.chart-body {
    position: relative;

    width: 100%;
    height: 300px;

    flex: 1 1 auto;

    min-height: 280px;
}

.chart-body canvas {
    display: block;

    width: 100% !important;
    height: 100% !important;

    max-width: 100%;
    max-height: 100%;
}

/* ============================================================
   13. ÉTATS VIDES
   ============================================================ */

.chart-empty {
    position: absolute;
    inset: 0;

    display: flex;
    flex-direction: column;

    align-items: center;
    justify-content: center;

    gap: 8px;

    color: var(--muted);

    font-size: 0.8rem;
    font-weight: 600;

    text-align: center;
}

.chart-empty[hidden] {
    display: none;
}

.chart-empty i {
    font-size: 1.8rem;
    color: var(--border);
}

.empty {
    display: flex;
    flex-direction: column;

    align-items: center;
    justify-content: center;

    min-height: 180px;

    color: var(--muted);

    font-size: 0.85rem;

    gap: 10px;

    text-align: center;
}

.empty i {
    font-size: 2rem;
    color: var(--border);
}

.empty-overlay {
    position: absolute;
    inset: 0;

    background: color-mix(in srgb, var(--card) 95%, transparent);

    border-radius: 12px;

    z-index: 5;
}

/* ============================================================
   14. ACCESSIBILITÉ ET INTERACTIONS
   ============================================================ */

button:focus-visible,
select:focus-visible {
    outline: 3px solid color-mix(in srgb, var(--primaire) 45%, transparent);
    outline-offset: 3px;
}

@media (prefers-reduced-motion: reduce) {
    *,
    *::before,
    *::after {
        scroll-behavior: auto !important;
        animation-duration: 0.01ms !important;
        animation-iteration-count: 1 !important;
        transition-duration: 0.01ms !important;
    }
}

/* ============================================================
   15. RESPONSIVE : TABLETTES
   ============================================================ */

@media (max-width: 1100px) {

    .filters {
        flex-wrap: wrap;
        justify-content: center;
    }

    .filter-field {
        flex: 1 1 140px;
    }

    .btn-filter-3d {
        flex: 1 1 auto;
    }

    /* 2 colonnes : les cartes larges prennent toute la ligne */
    .chart-card,
    .chart-card.span-4 {
        grid-column: span 6;
    }

    .chart-card.span-8,
    .chart-card.span-4.wide-tablet,
    .chart-card.span-8.wide-tablet {
        grid-column: span 12;
    }
}

/* ============================================================
   16. RESPONSIVE : PETITS ÉCRANS
   ============================================================ */

@media (max-width: 900px) {

    .kpi-row {
        grid-template-columns: 1fr;
    }

    .kpi-exec {
        padding: 14px 16px;
    }

    .kpi-exec-value {
        font-size: 2rem;
    }
}

/* ============================================================
   17. RESPONSIVE : MOBILES
   ============================================================ */

@media (max-width: 768px) {

    html,
    body {
        overflow: auto;
        height: auto;
    }

    .page {
        height: auto;
        min-height: 100dvh;

        padding: 6px;

        gap: 8px;
    }

    .filters {
        width: 100%;
        flex-wrap: wrap;
    }

    .filter-field {
        flex: 1 1 130px;
    }

    .filter-select {
        width: 100%;
        min-width: 0;
    }

    .btn-filter-3d {
        flex: 1 1 130px;
    }

    .dashboard {
        overflow: visible;
        padding-right: 0;
    }

    .chart-card,
    .chart-card.span-4,
    .chart-card.span-8,
    .chart-card.span-4.wide-tablet,
    .chart-card.span-8.wide-tablet {
        grid-column: span 12;

        min-height: 340px;
        padding: 12px;
    }

    .chart-body {
        height: 280px;
        min-height: 240px;
    }
}

/* ============================================================
   18. RESPONSIVE : TRÈS PETITS ÉCRANS
   ============================================================ */

@media (max-width: 400px) {

    .brand span {
        display: none;
    }

    .kpi-table td.label {
        font-size: 0.72rem;
    }

    .kpi-table td.value {
        font-size: 0.8rem;
    }

    .chart-head h3 {
        font-size: 0.8rem;
    }
}

/* ============================================================
   19. ÉTAT DE CHARGEMENT
   ============================================================ */

.btn-filter-3d.is-loading {
    pointer-events: none;
    opacity: 0.75;
    transform: none !important;
}

.btn-filter-3d.is-loading i {
    animation: spin 0.8s linear infinite;
}

@keyframes spin {
    from { transform: rotate(0deg); }
    to   { transform: rotate(360deg); }
}

.dashboard-loading .chart-body {
    position: relative;
}

.dashboard-loading .chart-body::after {
    content: '';
    position: absolute;
    inset: 0;
    background: color-mix(in srgb, var(--card) 55%, transparent);
    border-radius: 12px;
    pointer-events: none;
}

.dashboard-loading .top-bar {
    transition: box-shadow 0.15s ease;
    box-shadow:
        0 4px 0 color-mix(in srgb, var(--text) 5%, transparent),
        0 8px 24px color-mix(in srgb, var(--primaire) 18%, transparent);
}

.dashboard-loading .filter-field:hover,
.dashboard-loading .filter-select:hover {
    transform: none !important;
}

@media (prefers-reduced-motion: reduce) {
    .btn-filter-3d.is-loading i {
        animation: none;
    }
}

/* ============================================================
   20. LIBELLÉS LONGS (options des listes)
   ============================================================ */

#filtreProjet option,
#filtreExercice option,
#filtrePouvoir option,
#filtreSecteur option,
#filtreEntite option,
#filtreDepartement option,
#filtreBailleur option {
    font-size: 11px;
}

</style>
"""
        .replace("__CSS_VARS__", buildCssVars(theme));
    }

    private static String buildCssVars(ThemeDefined t) {

        String p = getColor(t, "primary", "#0051ff");
        String s = getColor(t, "accent", "#ffaa00");
        String te = getColor(t, "success", "#00c853");
        String bg = getColor(t, "background", "#ffffff");
        String cd = getColor(t, "card-bg", "#ffffff");
        String tx = getColor(t, "text-primary", "#0f172a");
        String mu = getColor(t, "text-secondary", "#475569");
        String bd = getColor(t, "border", "#cbd5e1");
        String wh = getColor(t, "white", "#ffffff");

        StringBuilder sb = new StringBuilder(1024);

        cssLine(sb, "--primaire", p);
        cssLine(sb, "--primaire-fonce", ThemeConfig.assombrir(p, 0.25));
        cssLine(sb, "--primaire-ombre", ThemeConfig.assombrir(p, 0.40));
        cssLine(sb, "--primaire-clair", ThemeConfig.eclaircir(p, 0.50));
        cssLine(sb, "--primaire-leger", ThemeConfig.eclaircir(p, 0.85));

        cssLine(sb, "--secondaire", s);
        cssLine(sb, "--secondaire-fonce", ThemeConfig.assombrir(s, 0.25));
        cssLine(sb, "--secondaire-clair", ThemeConfig.eclaircir(s, 0.40));
        cssLine(sb, "--secondaire-leger", ThemeConfig.eclaircir(s, 0.85));

        cssLine(sb, "--tertiaire", te);
        cssLine(sb, "--tertiaire-fonce", ThemeConfig.assombrir(te, 0.25));

        cssLine(sb, "--bg", bg);
        cssLine(sb, "--card", cd);
        cssLine(sb, "--text", tx);
        cssLine(sb, "--muted", mu);
        cssLine(sb, "--border", bd);
        cssLine(sb, "--white", wh);

        return sb.toString();
    }

    private static void cssLine(StringBuilder sb, String name, String value) {
        sb.append("    ")
          .append(name)
          .append(": ")
          .append(value)
          .append(";\n");
    }

    private static String getColor(ThemeDefined t, String key, String fallback) {
        try {
            String value = t.get(key);
            return (value != null && !value.isBlank()) ? value : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}