public final class UIInvestissementsStyles {

    private UIInvestissementsStyles() { }

    public static String css(ThemeDefined theme) {
        StringBuilder sb = new StringBuilder(12_000);

        sb.append("*{box-sizing:border-box;margin:0;padding:0;}");
        sb.append(":root{").append(buildCssVars(theme)).append("}");
        sb.append("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;")
          .append("background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");

        sb.append(".app-container{display:flex;flex-direction:column;height:100vh;")
          .append("width:100%;padding:10px 16px 8px;gap:8px;}");

        // Boutons
        sb.append(".header-actions{display:flex;gap:6px;flex-wrap:wrap;")
          .append("align-items:center;margin-left:auto;}");
        sb.append(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;")
          .append("border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;")
          .append("border:none;cursor:pointer;font-family:inherit;white-space:nowrap;")
          .append("transition:transform .15s ease,box-shadow .15s ease,background .15s ease;}");
        sb.append(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));")
          .append("color:var(--text-on-primary);")
          .append("box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        sb.append(".btn-primary:hover{transform:translateY(-1px);}");
        sb.append(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);")
          .append("box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        sb.append(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);}");

        // Alertes
        sb.append(".alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;")
          .append("display:flex;align-items:center;gap:10px;flex-shrink:0;}");
        sb.append(".alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}");
        sb.append(".alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}");

        // Filtres
        sb.append(".filters-section{flex-shrink:0;}");
        sb.append(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;")
          .append("background:var(--card);padding:9px 14px;border-radius:12px;")
          .append("border:1px solid var(--border);")
          .append("box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        sb.append(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 150px;min-width:110px;}");
        sb.append(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);")
          .append("text-transform:uppercase;letter-spacing:0.5px;}");
        sb.append(".filter-field select{padding:7px 9px;border:1.5px solid var(--border);")
          .append("border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);")
          .append("color:var(--text);font-weight:500;transition:all .15s ease;cursor:pointer;")
          .append("box-shadow:inset 0 1px 2px var(--shadow);}");
        sb.append(".filter-field select:focus{outline:none;border-color:var(--primaire);")
          .append("background:var(--card);")
          .append("box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");

        sb.append(".filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}");
        sb.append(".btn-filter{display:inline-flex;align-items:center;justify-content:center;")
          .append("padding:8px 14px;border-radius:9px;font-family:inherit;font-size:11.5px;")
          .append("font-weight:800;letter-spacing:0.4px;cursor:pointer;border:none;")
          .append("text-decoration:none;white-space:nowrap;text-transform:uppercase;")
          .append("transition:transform .15s ease,box-shadow .15s ease,background .15s ease;}");
        sb.append(".btn-filter-secondary{background:var(--card);color:var(--primaire);")
          .append("border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire);}");
        sb.append(".btn-filter-secondary:hover{transform:translateY(-1px);background:var(--primaire-leger);}");

        // Section
        sb.append(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);")
          .append("border-radius:12px;overflow:hidden;border:1px solid var(--border);")
          .append("box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        sb.append(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));")
          .append("color:var(--text-on-primary);padding:8px 16px;")
          .append("display:flex;justify-content:space-between;align-items:center;")
          .append("flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        sb.append(".section-header h2{font-size:13.5px;font-weight:700;")
          .append("display:flex;align-items:center;gap:8px;}");
        sb.append(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);")
          .append("padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");
        sb.append(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");

        // Tableau
        sb.append(".data-table{width:100%;min-width:1455px;table-layout:fixed;")
          .append("border-collapse:separate;border-spacing:0;font-size:12.5px;}");
        sb.append(".data-table thead th{position:sticky;top:0;z-index:5;")
          .append("background:var(--thead-bg);color:var(--thead-text);padding:10px 8px;")
          .append("text-align:left;font-weight:700;text-transform:uppercase;font-size:10px;")
          .append("letter-spacing:0.3px;overflow:hidden;overflow-wrap:break-word;")
          .append("vertical-align:middle;box-shadow:0 2px 4px var(--shadow);}");
        sb.append(".data-table td{padding:9px 8px;border-bottom:1px solid var(--border);")
          .append("vertical-align:middle;background:var(--card);overflow:hidden;")
          .append("text-overflow:ellipsis;white-space:nowrap;transition:background .15s ease;}");
        sb.append(".data-table tbody tr:hover{transform:translateY(-1px);")
          .append("box-shadow:0 3px 8px var(--shadow);z-index:2;position:relative;}");
        sb.append(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
        sb.append(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
        sb.append(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:600;}");
        sb.append(".data-table .center{text-align:center;}");
        sb.append(".data-table .actions{white-space:nowrap;overflow:visible;}");
        sb.append(".libelle-cell{overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}");

        sb.append(".code-cell{font-family:'Courier New',monospace;font-size:11.5px;")
          .append("background:var(--bg-alt);padding:2px 8px;border-radius:6px;")
          .append("color:var(--text);border:1px solid var(--border);font-weight:600;}");

        // Bailleurs / montants
        sb.append(".bailleurs-cell{white-space:normal;}");
        sb.append(".bailleur-line{display:flex;justify-content:space-between;gap:10px;")
          .append("padding:1px 4px;font-variant-numeric:tabular-nums;}");
        sb.append(".bailleur-sigle{font-weight:700;}");
        sb.append(".bailleur-montant{font-weight:600;color:var(--muted);}");
        sb.append(".bailleur-selected{background:var(--primaire-leger);border-radius:4px;}");
        sb.append(".bailleur-selected .bailleur-montant{color:var(--text);}");

        // Badges
        sb.append(".badge{padding:3px 10px;border-radius:20px;font-size:11px;")
          .append("font-weight:700;white-space:nowrap;}");
        sb.append(".badge-pouvoir{background:var(--info-subtle);color:var(--info-active);}");
        sb.append(".badge-secteur{background:var(--warning-subtle);color:var(--warning-active);}");
        sb.append(".badge-entite{background:color-mix(in srgb, var(--secondaire) 20%, var(--card));")
          .append("color:var(--secondaire-fonce);}");

        // Icon buttons
        sb.append(".icon-btn{display:inline-flex;align-items:center;justify-content:center;")
          .append("width:28px;height:28px;border-radius:8px;background:var(--bg);")
          .append("border:1px solid var(--border);cursor:pointer;margin:0 2px;font-size:13px;")
          .append("text-decoration:none;color:var(--text);font-family:inherit;")
          .append("transition:transform .15s ease,box-shadow .15s ease,background .15s ease;}")
          .append(" ");
        sb.append(".icon-btn:hover{background:var(--primaire-leger);border-color:var(--primaire);}");
        sb.append(".icon-danger{color:var(--error);}");
        sb.append(".icon-danger:hover{background:var(--error-subtle);border-color:var(--error);}");

        // Empty / footer
        sb.append(".empty-state{text-align:center;padding:50px 20px;color:var(--muted);}");
        sb.append(".empty-icon{font-size:48px;margin-bottom:16px;}");
        sb.append(".empty-state h2{font-size:18px;color:var(--text);margin-bottom:8px;}");
        sb.append(".page-footer{display:flex;justify-content:space-between;align-items:center;")
          .append("padding:4px 4px 0;font-size:12px;color:var(--muted);")
          .append("flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        sb.append(".page-footer strong{color:var(--text);}");

        // Responsive
        sb.append("@media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}");
        sb.append("@media(max-width:900px){");
        sb.append(".app-container{height:auto;min-height:100vh;padding:10px;}");
        sb.append(".section{min-height:300px;}");
        sb.append(".filter-field{flex:1 1 45%;}");
        sb.append(".filter-buttons{flex:1 1 100%;justify-content:flex-end;}");
        sb.append(".data-table{font-size:11px;}");
        sb.append("}");
        sb.append("@media(max-width:600px){");
        sb.append(".filter-field{flex:1 1 100%;}");
        sb.append(".filter-buttons{flex-direction:column;}");
        sb.append(".btn-filter{width:100%;}");
        sb.append(".header-actions .btn{flex:1;justify-content:center;}");
        sb.append("}");

        return sb.toString();
    }

    // ------------------------------------------------------------
    // Variables CSS dérivées de ThemeConfig
    // ------------------------------------------------------------
    private static String buildCssVars(ThemeDefined t) {
        if (t == null) t = ThemeDefined.parDefaut();
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        StringBuilder sb = new StringBuilder(2048);
        sb.append("color-scheme:").append(dark ? "dark" : "light").append(";");
        sb.append("--primaire:").append(primary).append(";");
        sb.append("--primaire-fonce:").append(ThemeConfig.assombrir(primary, 0.25)).append(";");
        sb.append("--primaire-ombre:").append(ThemeConfig.assombrir(primary, 0.40)).append(";");
        sb.append("--primaire-leger:")
          .append(dark ? ThemeConfig.assombrir(primary, 0.70) : ThemeConfig.eclaircir(primary, 0.88))
          .append(";");
        sb.append("--secondaire:").append(accent).append(";");
        sb.append("--secondaire-fonce:")
          .append(dark ? ThemeConfig.eclaircir(accent, 0.25) : ThemeConfig.assombrir(accent, 0.25))
          .append(";");
        sb.append("--success:").append(cfg.get("success")).append(";");
        sb.append("--success-subtle:").append(cfg.get("success-subtle")).append(";");
        sb.append("--success-active:").append(cfg.get("success-active")).append(";");
        sb.append("--error:").append(cfg.get("error")).append(";");
        sb.append("--error-subtle:").append(cfg.get("error-subtle")).append(";");
        sb.append("--error-active:").append(cfg.get("error-active")).append(";");
        sb.append("--warning:").append(cfg.get("warning")).append(";");
        sb.append("--warning-subtle:").append(cfg.get("warning-subtle")).append(";");
        sb.append("--warning-active:").append(cfg.get("warning-active")).append(";");
        sb.append("--info:").append(cfg.get("info")).append(";");
        sb.append("--info-subtle:").append(cfg.get("info-subtle")).append(";");
        sb.append("--info-active:").append(cfg.get("info-active")).append(";");
        sb.append("--bg:").append(cfg.get("background")).append(";");
        sb.append("--bg-alt:").append(cfg.get("background-alt")).append(";");
        sb.append("--card:").append(cfg.get("card-bg")).append(";");
        sb.append("--text:").append(cfg.get("text-primary")).append(";");
        sb.append("--muted:").append(cfg.get("text-secondary")).append(";");
        sb.append("--border:").append(cfg.get("border")).append(";");
        sb.append("--text-on-primary:").append(textOnP).append(";");
        sb.append("--thead-bg:").append(ThemeConfig.assombrir(primary, 0.30)).append(";");
        sb.append("--thead-text:").append(textOnP).append(";");
        sb.append("--shadow:").append(cfg.get("shadow")).append(";");
        return sb.toString();
    }
}