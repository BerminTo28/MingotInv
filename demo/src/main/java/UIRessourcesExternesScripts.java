public final class UIRessourcesExternesScripts {

    private UIRessourcesExternesScripts() {
    }

    public static String generate() {
        return """
(function(){
"use strict";
let rows=[];
function num(v){const n=Number(v);return Number.isFinite(n)?n:0}
function money(v){return num(v).toLocaleString("fr-FR",{minimumFractionDigits:2,maximumFractionDigits:2})}
function esc(value){const d=document.createElement("div");d.textContent=value==null?"":String(value);return d.innerHTML}
function codeEntite(value){const s=String(value||"").trim();return /^\\d+$/.test(s)?s.padStart(4,"0"):s}
function getFilters(){return{
 exercice:(document.getElementById("filterExercice").value||"").trim(),
 entite:(document.getElementById("filterEntite").value||"").trim(),
 projet:(document.getElementById("filterProjet").value||"").trim()
}}
function filteredRows(){
 const f=getFilters();
 return rows.filter(r=>{
  if(f.exercice && String(r.exerciceFiscal||"").trim()!==f.exercice)return false;
  if(f.entite && codeEntite(r.entite)!==f.entite)return false;
  if(f.projet && String(r.projetId||"")!==f.projet)return false;
  return true;
 });
}
function render(){
 const result=filteredRows();
 document.getElementById("resultCount").textContent=result.length+" résultat(s)";
 if(result.length===0){
  document.getElementById("tableContainer").innerHTML="<div class='empty'>Aucune ressource ne correspond aux filtres.</div>";
  return;
 }
 let html="<table><thead><tr><th>Projet</th><th>Exercice</th><th>Titre</th><th>Bailleurs</th><th>Activités</th><th class='right'>Alloué (HTG)</th><th class='right'>Engagé (HTG)</th><th class='right'>Décaissé (HTG)</th>";
 if(CAN_MODIFY||CAN_DELETE)html+="<th>Actions</th>";
 html+="</tr></thead><tbody>";
 let alloue=0,engage=0,decaisse=0;
 result.forEach(r=>{
  alloue+=num(r.montantAlloue);engage+=num(r.montantEngage);decaisse+=num(r.montantDecaisse);
  const bailleurs=Array.isArray(r.bailleur)?r.bailleur:(r.bailleur?[r.bailleur]:[]);
  const activites=Array.isArray(r.activites)?r.activites:(r.activite?[r.activite]:[]);
  html+="<tr><td>"+esc(r.projetId||"—")+"</td><td>"+esc(r.exerciceFiscal||"—")+"</td><td>"+esc(r.titreProjet||"—")+"</td>";
  html+="<td><div class='badges'>"+(bailleurs.length?bailleurs.map(v=>"<span class='badge'>"+esc(v)+"</span>").join(""):"—")+"</div></td>";
  html+="<td><div class='badges'>"+(activites.length?activites.map(v=>"<span class='badge'>"+esc(v)+"</span>").join(""):"—")+"</div></td>";
  html+="<td class='right amount'>"+money(r.montantAlloue)+"</td><td class='right amount'>"+money(r.montantEngage)+"</td><td class='right amount'>"+money(r.montantDecaisse)+"</td>";
  if(CAN_MODIFY||CAN_DELETE){
   html+="<td class='actions'>";
   if(CAN_MODIFY)html+="<a class='icon-btn' title='Modifier' href='"+CTX+"/handler-ressources-externes/edit?projetId="+encodeURIComponent(r.projetId||"")+"'>✏️</a>";
   if(CAN_DELETE)   html+="<form method='post' action='"+CTX+"/handler-ressources-externes' style='display:inline' onsubmit='return confirm(\\\"Supprimer cette ressource externe ?\\\")'><input type='hidden' name='action' value='delete'><input type='hidden' name='csrfToken' value='"+esc(CSRF_TOKEN)+"'><input type='hidden' name='projetId' value='"+esc(r.projetId||"")+"'><button class='icon-btn' type='submit' title='Supprimer'>🗑️</button></form>";
   html+="</td>";
  }
  html+="</tr>";
 });
 html+="</tbody><tfoot><tr><td colspan='"+(CAN_MODIFY||CAN_DELETE?"5":"5")+"'><strong>Total</strong></td><td class='right amount'>"+money(alloue)+"</td><td class='right amount'>"+money(engage)+"</td><td class='right amount'>"+money(decaisse)+"</td>";
 if(CAN_MODIFY||CAN_DELETE)html+="<td></td>";
 html+="</tr></tfoot></table>";
 document.getElementById("tableContainer").innerHTML=html;
}
function load(){
 document.getElementById("tableContainer").innerHTML="<div class='loading'>Chargement des ressources...</div>";
 const controller=typeof AbortController==="undefined"?null:new AbortController();
 const options={credentials:"same-origin"};
 if(controller)options.signal=controller.signal;
 let timeoutId;
 const timeout=new Promise((_,reject)=>{
  timeoutId=setTimeout(()=>{
   reject(new Error("Le serveur ne répond pas (délai dépassé)."));
   if(controller)controller.abort();
  },15000);
 });
 Promise.race([fetch(CTX+"/handler-ressources-externes/api/list",options),timeout])
 .then(r=>{if(!r.ok)throw new Error("HTTP "+r.status);return r.json()})
 .then(j=>{
  if(!j.success)throw new Error(j.error||"Erreur serveur");
  // Sécurisation de la lecture des tableaux de données (gère toutes les variantes de clés JSON)
  const rawData = j.data;
  if (Array.isArray(rawData)) {
      rows = rawData;
  } else if (rawData && typeof rawData === 'object') {
      rows = Array.isArray(rawData.resources) ? rawData.resources : (Array.isArray(rawData.ressources) ? rawData.ressources : []);
  } else {
      rows = [];
  }
  render();
 })
 .catch(e=>{
  console.error("Erreur de chargement des ressources :", e);
  document.getElementById("tableContainer").innerHTML="<div class='empty'>Erreur de chargement : "+esc(e.message)+"</div>";
 })
 .finally(()=>clearTimeout(timeoutId));
}
document.addEventListener("DOMContentLoaded", () => {
 ["filterExercice","filterEntite","filterProjet"].forEach(id=>{
  const el = document.getElementById(id);
  if(el) el.addEventListener("change", render);
 });
 const resetBtn = document.getElementById("resetFilters");
 if(resetBtn) resetBtn.addEventListener("click",()=>{["filterExercice","filterEntite","filterProjet"].forEach(id=>{const el=document.getElementById(id);if(el)el.value="";});render()});
 const refreshBtn = document.getElementById("refreshButton");
 if(refreshBtn) refreshBtn.addEventListener("click",load);
 document.querySelectorAll(".data-auto-hide").forEach(el=>setTimeout(()=>el.remove(),5000));
 load();
});
})();
""";
    }
}