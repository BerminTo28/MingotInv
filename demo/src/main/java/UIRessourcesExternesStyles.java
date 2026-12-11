public final class UIRessourcesExternesStyles {

    private UIRessourcesExternesStyles() {
    }

    public static String generate(ThemeDefined theme) {
        ThemeConfig cfg = theme == null
                ? ThemeDefined.parDefaut().toThemeConfig()
                : theme.toThemeConfig();
        String primary = cfg.get("primary");
        String accent = cfg.get("accent");
        String text = cfg.get("text-primary");

        return """
:root{
 --primary:%s;
 --accent:%s;
 --text:%s;
 --muted:%s;
 --bg:%s;
 --card:%s;
 --border:%s;
 --success:%s;
 --error:%s;
 --shadow:%s;
 --text-on-primary:%s;
}
*{box-sizing:border-box}
body{margin:0;font-family:Inter,Segoe UI,sans-serif;background:var(--bg);color:var(--text);font-size:13px}
.page-shell{width:100%%;height:100vh;margin:0;padding:8px 12px;display:flex;flex-direction:column;gap:8px;overflow:hidden}
.filters,.table-card{background:var(--card);border:1px solid var(--border);border-radius:10px}
h2,p{margin-top:0}
.resource-tabs{display:flex;justify-content:center;align-items:center;flex-wrap:wrap;gap:4px;flex-shrink:0}
.btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;border:1px solid var(--border);background:var(--card);color:var(--text);border-radius:8px;padding:6px 11px;font:700 11.5px Inter,sans-serif;text-decoration:none;cursor:pointer;white-space:nowrap;transition:transform .15s ease,box-shadow .15s ease,background .15s ease}
.btn-primary{background:linear-gradient(180deg,var(--primary),color-mix(in srgb,var(--primary) 75%%,black));color:var(--text-on-primary);border-color:var(--primary);box-shadow:0 2px 0 color-mix(in srgb,var(--primary) 65%%,black)}
.btn-ghost{box-shadow:0 1px 2px var(--shadow)}
.btn-ghost:hover,.btn-primary:hover{transform:translateY(-1px)}
.filters{display:grid;grid-template-columns:repeat(3,minmax(140px,200px)) auto;justify-content:center;gap:8px;padding:8px 10px;flex-shrink:0;box-shadow:0 1px 4px var(--shadow)}
.filters label{display:grid;min-width:0;gap:3px;font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:.3px}
.filters select{width:100%%;height:32px;border:1px solid var(--border);border-radius:7px;background:var(--bg);color:var(--text);padding:0 8px;font:500 12px Inter,sans-serif}
.reset{align-self:end;height:32px;padding:6px 12px}.table-card{display:flex;flex:1 1 auto;flex-direction:column;min-height:0;overflow:hidden;box-shadow:0 1px 4px var(--shadow)}
.table-header{display:flex;justify-content:center;align-items:center;flex-wrap:wrap;gap:6px;padding:7px 10px;border-bottom:1px solid var(--border);text-align:center;flex-shrink:0}
.table-header h2{margin:0;font-size:13px}#resultCount{color:var(--muted);font-size:11px}
.table-scroll{flex:1 1 auto;min-height:0;overflow:auto}table{width:100%%;border-collapse:collapse;min-width:950px;font-size:12px}
th,td{padding:7px 9px;border-bottom:1px solid var(--border);text-align:left}
th{position:sticky;top:0;z-index:1;background:var(--primary);color:var(--text-on-primary);font-size:10px;text-align:center;text-transform:uppercase;letter-spacing:.25px}
tbody tr:hover td{background:color-mix(in srgb,var(--accent) 6%%,var(--card))}
tfoot td{background:var(--bg);font-weight:700}
td.right{text-align:right}.amount{font-variant-numeric:tabular-nums;font-weight:700}
.badges{display:flex;gap:4px;flex-wrap:wrap}.badge{border-radius:999px;padding:3px 6px;font-size:10px;background:color-mix(in srgb,var(--accent) 12%%,var(--card))}
.actions{white-space:nowrap}.icon-btn{border:1px solid var(--border);border-radius:6px;padding:4px 6px;background:var(--card);cursor:pointer;text-decoration:none}
.alert{border-radius:8px;padding:7px 10px;border:1px solid;flex-shrink:0}.alert-success{color:var(--success);background:color-mix(in srgb,var(--success) 10%%,var(--card))}
.alert-error{color:var(--error);background:color-mix(in srgb,var(--error) 10%%,var(--card))}
.loading,.empty{text-align:center;padding:20px;color:var(--muted)}
@media(max-width:900px){.page-shell{height:auto;min-height:100vh;overflow:visible;padding:8px}.filters{grid-template-columns:repeat(2,minmax(0,1fr))}.filter-project,.reset{grid-column:1/-1}.reset{justify-self:center;width:min(100%%,220px)}.table-card{min-height:360px}.table-scroll{max-height:70vh}}
@media(max-width:600px){.page-shell{padding:6px;gap:6px}.resource-tabs .btn{flex:1 1 125px;max-width:180px;white-space:normal}.filters{grid-template-columns:minmax(0,1fr);gap:7px;padding:8px}.filter-project,.reset{grid-column:auto}.reset{width:100%%}.table-card{min-height:320px}.table-scroll{max-height:65vh}th,td{padding:6px 7px}}
""".formatted(primary, accent, text, cfg.get("text-secondary"),
                cfg.get("background"), cfg.get("card-bg"), cfg.get("border"),
                cfg.get("success"), cfg.get("error"), cfg.get("shadow"),
                cfg.get("text-on-primary"));
    }
}
