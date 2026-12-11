public final class UIRessourcesExternesCharts {

    private UIRessourcesExternesCharts() {
    }

    public static String generatePage(User currentUser,
                                      String contextPath,
                                      String flashOk,
                                      String flashErr,
                                      ThemeDefined theme) {
        if (theme == null) theme = ThemeDefined.parDefaut();
        ThemeConfig cfg = theme.toThemeConfig();
        if (contextPath == null) contextPath = "";
        ThemeConfig.Mode mode = cfg.getMode();
        String html = """
<!DOCTYPE html>
<html lang="fr" data-theme="__MODE__">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>DASIP - Graphiques des ressources externes</title>
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">
<script src="https://cdn.jsdelivr.net/npm/chart.js@4.4.7/dist/chart.umd.min.js"></script>
<style>
:root{color-scheme:__COLOR_SCHEME__}
*{box-sizing:border-box}body{margin:0;font-family:Inter,Segoe UI,sans-serif;background:__BG__;color:__TEXT__}
.shell{width:100%%;min-height:100vh;margin:0 auto;padding:clamp(10px,2vw,28px);display:grid;gap:14px}
.top,.card{background:__CARD__;border:1px solid __BORDER__;border-radius:14px}
.top{padding:18px 20px;display:grid;grid-template-columns:minmax(0,1fr) auto minmax(0,1fr);align-items:center;gap:12px}.top>div:first-child{grid-column:2;text-align:center}.top h1{margin:4px 0 0;font-size:clamp(1.2rem,3vw,1.55rem)}
.eyebrow{margin:0;color:__ACCENT__;font-size:.75rem;font-weight:800;text-transform:uppercase}.actions{grid-column:3;display:flex;justify-content:flex-end;flex-wrap:wrap;gap:8px}
.btn{border:1px solid __BORDER__;border-radius:9px;background:__CARD__;color:__TEXT__;padding:9px 12px;text-decoration:none;font-weight:700}
.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:12px}.kpi{padding:16px;min-width:0}.kpi span{display:block;color:__MUTED__;font-size:.78rem;font-weight:800;text-transform:uppercase}.kpi strong{display:block;margin-top:5px;font-size:1.35rem;overflow-wrap:anywhere}
.grid{display:grid;grid-template-columns:minmax(0,1.4fr) minmax(0,.6fr);gap:14px}.card{padding:16px;min-width:0}.card h2{margin:0 0 12px;font-size:1rem;text-align:center}
.chart-box{height:clamp(300px,45vh,430px)}.chart-box-small{height:clamp(300px,45vh,430px)}.loading,.empty{text-align:center;padding:48px;color:__MUTED__}
.table-wrap{overflow:auto}table{width:100%%;border-collapse:collapse}th,td{padding:10px;border-bottom:1px solid __BORDER__;text-align:left}th{background:__PRIMARY__;color:__TEXT_ON_PRIMARY__;border-color:__PRIMARY__;text-align:center}td.right{text-align:right}
footer{display:flex;justify-content:space-between;color:__MUTED__;font-size:.82rem}.alert{padding:10px;border-radius:9px}
@media(max-width:900px){.grid{grid-template-columns:1fr}}
@media(max-width:600px){.shell{padding:10px}.top{display:flex;flex-direction:column;align-items:stretch;text-align:center}.actions{width:100%%;justify-content:center}.cards{grid-template-columns:1fr}.chart-box,.chart-box-small{height:320px}.card{padding:12px}footer{flex-direction:column;gap:6px;text-align:center}}
</style>
</head>
<body>
<main class="shell">
<section class="top">
<div><p class="eyebrow">Analyse financière</p><h1>Ressources externes par ministère</h1></div>
<div class="actions"><a class="btn" href="%s/handler-ressources-externes">← Tableau des ressources</a></div>
</section>
<section class="cards" id="kpis"></section>
<section class="grid">
<article class="card"><h2>Montants alloués par ministère</h2><div class="chart-box"><canvas id="barChart"></canvas></div></article>
<article class="card"><h2>Répartition allouée</h2><div class="chart-box-small"><canvas id="pieChart"></canvas></div></article>
</section>
<section class="card"><h2>Détail par ministère</h2><div id="tableContainer" class="table-wrap"><div class="loading">Chargement des données...</div></div></section>
<footer><span>Connecté : <strong>%s %s</strong></span><span>Financement Externe</span></footer>
</main>
<script>
const CTX=%s;
const COLORS=[__PALETTE__];
function num(v){const n=Number(v);return Number.isFinite(n)?n:0}
function money(v){return num(v).toLocaleString("fr-FR",{maximumFractionDigits:0})+" HTG"}
function safe(v){return v==null?"":String(v).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]))}
fetch(CTX+"/handler-ressources-externes/api/par-ministere",{credentials:"same-origin"})
.then(r=>{if(!r.ok)throw new Error("HTTP "+r.status);return r.json()})
.then(j=>{
 if(!j.success)throw new Error(j.error||"Erreur serveur");
 const rows=Array.isArray(j.data.parMinistere)?j.data.parMinistere:[];
 if(rows.length===0){document.getElementById("tableContainer").innerHTML="<div class='empty'>Aucune donnée disponible.</div>";return}
 const alloue=rows.reduce((s,r)=>s+num(r.montantAlloue),0);
 const engage=rows.reduce((s,r)=>s+num(r.montantEngage),0);
 const decaisse=rows.reduce((s,r)=>s+num(r.montantDecaisse),0);
 document.getElementById("kpis").innerHTML=
  "<article class='card kpi'><span>Alloué</span><strong>"+money(alloue)+"</strong></article>"+
  "<article class='card kpi'><span>Engagé</span><strong>"+money(engage)+"</strong></article>"+
  "<article class='card kpi'><span>Décaissé</span><strong>"+money(decaisse)+"</strong></article>";
 const labels=rows.map(r=>r.ministere);
 const alloueData=rows.map(r=>num(r.montantAlloue));
 new Chart(document.getElementById("barChart"),{type:"bar",data:{labels,datasets:[{label:"Montant alloué",data:alloueData,backgroundColor:COLORS[0],borderRadius:6}]},options:{indexAxis:"y",responsive:true,maintainAspectRatio:false,plugins:{legend:{display:false},tooltip:{callbacks:{label:c=>money(c.raw)}}},scales:{x:{beginAtZero:true,ticks:{callback:v=>money(v)}},y:{ticks:{autoSkip:false}}}}});
 new Chart(document.getElementById("pieChart"),{type:"doughnut",data:{labels,datasets:[{data:alloueData,backgroundColor:labels.map((_,i)=>COLORS[i%%COLORS.length]),borderWidth:2}]},options:{responsive:true,maintainAspectRatio:false,cutout:"58%%",plugins:{legend:{position:"bottom"},tooltip:{callbacks:{label:c=>c.label+": "+money(c.raw)}}}});
 let html="<table><thead><tr><th>Ministère</th><th>Projets</th><th class='right'>Alloué</th><th class='right'>Engagé</th><th class='right'>Décaissé</th><th class='right'>Exécution</th><th class='right'>Poids</th></tr></thead><tbody>";
 rows.forEach(r=>{html+="<tr><td>"+safe(r.ministere)+"</td><td>"+num(r.nbProjets)+"</td><td class='right'>"+money(r.montantAlloue)+"</td><td class='right'>"+money(r.montantEngage)+"</td><td class='right'>"+money(r.montantDecaisse)+"</td><td class='right'>"+num(r.tauxExecution).toLocaleString("fr-FR",{maximumFractionDigits:2})+" %%</td><td class='right'>"+num(r.poids).toLocaleString("fr-FR",{maximumFractionDigits:2})+" %%</td></tr>"});
 document.getElementById("tableContainer").innerHTML=html+"</tbody></table>";
})
.catch(e=>{document.getElementById("tableContainer").innerHTML="<div class='empty'>Erreur : "+safe(e.message)+"</div>"});
</script>
</body>
</html>
""".formatted(contextPath,
                safe(currentUser != null ? currentUser.getNom() : ""),
                safe(currentUser != null ? currentUser.getPrenom() : ""),
                quoteJs(contextPath));

        String palette = "\""+cfg.get("primary")+"\","
                +"\""+cfg.get("accent")+"\","
                +"\""+cfg.get("success")+"\","
                +"\""+cfg.get("warning")+"\","
                +"\""+cfg.get("error")+"\","
                +"\""+cfg.get("info")+"\","
                +"\""+ThemeConfig.eclaircir(cfg.get("primary"), 0.35)+"\","
                +"\""+ThemeConfig.assombrir(cfg.get("accent"), 0.20)+"\","
                +"\""+cfg.get("text-secondary")+"\","
                +"\""+ThemeConfig.eclaircir(cfg.get("warning"), 0.30)+"\"";

        return html
                .replace("__MODE__", mode == ThemeConfig.Mode.DARK ? "dark" : "light")
                .replace("__COLOR_SCHEME__", mode == ThemeConfig.Mode.DARK ? "dark" : "light")
                .replace("__BG__", cfg.get("background"))
                .replace("__TEXT__", cfg.get("text-primary"))
                .replace("__CARD__", cfg.get("card-bg"))
                .replace("__BORDER__", cfg.get("border"))
                .replace("__ACCENT__", cfg.get("accent"))
                .replace("__MUTED__", cfg.get("text-secondary"))
                .replace("__PRIMARY__", cfg.get("primary"))
                .replace("__TEXT_ON_PRIMARY__", cfg.get("text-on-primary"))
                .replace("__PALETTE__", palette);
    }

    private static String safe(String value) {
        return value == null ? "" : value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static String quoteJs(String value) {
        if (value == null) return "''";
        return "'" + value.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("<", "\\u003C")
                .replace(">", "\\u003E")
                .replace("&", "\\u0026") + "'";
    }
}
