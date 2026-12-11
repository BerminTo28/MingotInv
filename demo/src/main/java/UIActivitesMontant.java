import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-activites-montants")
public class UIActivitesMontant extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIActivitesMontant.class.getName());

    private static final String MODULE     = "activites";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";

    private static final String API_ACTIVITES_MONTANTS = "/api/activites/montants";
    private static final String API_ACTIVITES          = "/api/activites";

    private static final SecureRandom RNG = new SecureRandom();

    private final ActiviteData activiteData = new ActiviteData();

    private static final NumberFormat FORMAT_MONTANT = NumberFormat.getInstance(Locale.US);
    static {
        FORMAT_MONTANT.setMinimumFractionDigits(2);
        FORMAT_MONTANT.setMaximumFractionDigits(2);
        FORMAT_MONTANT.setGroupingUsed(true);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UIActivitesMontant.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                redirectTo(request, response, "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
            if (currentUser == null || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                redirectTo(request, response, "/?error=" + encode("Accès refusé"));
                return;
            }

            boolean canModify = currentAcces.hasModify(MODULE);

            String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = resolveTheme(currentUser);

            List<ActiviteMontant> activites = activiteData.listerTout();
            if (activites == null) activites = new ArrayList<>();

            Map<String, List<String>> projetsParMinistere = new TreeMap<>();
            for (ActiviteMontant a : activites) {
                String pid = a.getProjetId();
                if (pid == null || pid.length() < 4) continue;
                String ministere = pid.substring(0, 4);
                projetsParMinistere.computeIfAbsent(ministere, k -> new ArrayList<>());
                if (!projetsParMinistere.get(ministere).contains(pid)) {
                    projetsParMinistere.get(ministere).add(pid);
                }
            }
            for (List<String> l : projetsParMinistere.values()) {
                l.sort(String.CASE_INSENSITIVE_ORDER);
            }

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, canModify, csrf, projetsParMinistere, theme);
            }

            LOGGER.info("UIActivitesMontant.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UIActivitesMontant.doGet() ERREUR", t);
            afficherErreurHtml(response, t);
        }
    }

  private void printPage(PrintWriter out, HttpServletRequest request,
                           User currentUser, boolean canModify, String csrf,
                           Map<String, List<String>> projetsParMinistere,
                           ThemeDefined theme) {

        String ctx = request.getContextPath();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        int nbMinisteres = projetsParMinistere.size();
        int nbProjets = projetsParMinistere.values().stream().mapToInt(List::size).sum();

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\"" + mode.name().toLowerCase() + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<meta name=\"color-scheme\" content=\"" + (mode == ThemeConfig.Mode.DARK ? "dark" : "light") + "\">");
        out.println("<title>DASIP - Gestion des montants des activités</title>");
        out.println("<link rel=\"preconnect\" href=\"https://fonts.googleapis.com\">");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        printSectionFiltres(out, ctx, canModify, projetsParMinistere);

        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<div class=\"section-title-group\">");
        out.println("<h2>💵 Activités — Saisie des montants</h2>");
        out.println("<span class=\"projet-pill\" id=\"info-projet\">Sélectionnez un projet pour éditer ses montants.</span>");
        out.println("</div>");
        out.println("<span class=\"results-count\" id=\"compteur\"></span>");
        out.println("</div>");

        out.println("<div class=\"section-body\">");
        out.println("<table class=\"data-table\">");
        out.println("<thead><tr>");
        out.println("<th class=\"center col-numero\">N°</th>");
        out.println("<th>Activité</th>");
        out.println("<th class=\"right\">Montant actuel</th>");
        out.println("<th class=\"right\">Nouveau montant</th>");
        out.println("<th class=\"center col-actions\">Actions</th>");
        out.println("</tr></thead>");
        out.println("<tbody id=\"tbody\">");
        out.println("<tr><td colspan=\"5\" class=\"empty\">Sélectionnez un projet pour afficher ses activités.</td></tr>");
        out.println("</tbody></table>");
        out.println("</div>");

        out.println("<div class=\"tableau-footer\">");
        out.println("<div class=\"totaux-grid\">");
        out.println("<div class=\"total-card\"><span>Total actuel</span><b id=\"total-actuel\">0.00 HTG</b></div>");
        out.println("<div class=\"total-card\"><span>Total modifié</span><b id=\"total-modifie\">0.00 HTG</b></div>");
        out.println("</div>");
        out.println("<div class=\"form-actions\">");
        out.println("<button type=\"button\" id=\"btn-reset\" class=\"btn btn-ghost\">↺ Annuler</button>");
        out.println("<button type=\"button\" id=\"btn-save\" class=\"btn btn-primary\" disabled>💾 Enregistrer tous les montants</button>");
        out.println("</div>");
        out.println("</div>");

        out.println("</div>");

        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("<span>Ministères : <strong>" + nbMinisteres
                + "</strong> — Projets : <strong>" + nbProjets + "</strong></span>");
        out.println("</div>");

        out.println("</div>");

        out.println("<div id=\"toast-container\" class=\"toast-container\" aria-live=\"polite\"></div>");

        printScript(out, ctx, csrf, "/ui-formulaire-activites");
        out.println("</body>");
        out.println("</html>");
    }
    private void printScript(PrintWriter out, String ctx, String csrf, String formActivitesPath) {
        out.println("<script>");
        out.println("(function(){");
        out.println("'use strict';");

        out.println("var CTX = " + jsString(ctx) + ";");
        out.println("var CSRF = " + jsString(csrf) + ";");
        out.println("var API_MONTANTS  = CTX + " + jsString(API_ACTIVITES_MONTANTS) + ";");
        out.println("var API_ACTIVITES = CTX + " + jsString(API_ACTIVITES) + ";");
        out.println("var FORM          = CTX + " + jsString(formActivitesPath) + ";");
        out.println("var STORAGE_KEY_PROJET = 'dasip_ui_activites_montants_projet';");

        out.println("var el = {");
        out.println("  ministere: document.getElementById('ministere'),");
        out.println("  projet: document.getElementById('projet'),");
        out.println("  tbody: document.getElementById('tbody'),");
        out.println("  compteur: document.getElementById('compteur'),");
        out.println("  infoProjet: document.getElementById('info-projet'),");
        out.println("  totalActuel: document.getElementById('total-actuel'),");
        out.println("  totalModifie: document.getElementById('total-modifie'),");
        out.println("  btnNouvelle: document.getElementById('btn-nouvelle'),");
        out.println("  btnReset: document.getElementById('btn-reset'),");
        out.println("  btnSave: document.getElementById('btn-save'),");
        out.println("  toasts: document.getElementById('toast-container')");
        out.println("};");

        out.println("var state = { activites: [], projetsByMinistere: {}, modifications: new Map() };");

        out.println("function fmt(n){return new Intl.NumberFormat('en-US',{minimumFractionDigits:2,maximumFractionDigits:2}).format(Number(n)||0)+' HTG';}");
        out.println("function fmtInput(n){return new Intl.NumberFormat('en-US',{minimumFractionDigits:2,maximumFractionDigits:2}).format(Number(n)||0);}");
        out.println("function parseMontant(str){");
        out.println("  if(str==null) return NaN;");
        out.println("  var cleaned=String(str).replace(/,/g,'').replace(/\\s|HTG/gi,'').trim();");
        out.println("  if(cleaned===''||cleaned==='.'||cleaned==='-') return NaN;");
        out.println("  var n=Number(cleaned); return Number.isFinite(n)?n:NaN;");
        out.println("}");

        out.println("function toast(message,type){");
        out.println("  type=type||'success';");
        out.println("  var t=document.createElement('div'); t.className='toast '+type; t.textContent=message;");
        out.println("  el.toasts.appendChild(t);");
        out.println("  setTimeout(function(){ t.classList.add('leaving'); setTimeout(function(){t.remove();},240); },3500);");
        out.println("}");

        out.println("function chargerActivites(){");
        out.println("  return fetch(API_ACTIVITES+'?tout=true',{credentials:'same-origin',cache:'no-store'})");
        out.println("    .then(function(r){return r.json();})");
        out.println("    .then(function(data){");
        out.println("      state.activites = Array.isArray(data)?data:(data.activites||[]);");
        out.println("      state.projetsByMinistere = {};");
        out.println("      state.activites.forEach(function(a){");
        out.println("        var pid=String(a.projetId||'').trim();");
        out.println("        if(pid.length<4) return;");
        out.println("        var m=pid.substring(0,4);");
        out.println("        (state.projetsByMinistere[m]=state.projetsByMinistere[m]||[]);");
        out.println("        if(state.projetsByMinistere[m].indexOf(pid)===-1) state.projetsByMinistere[m].push(pid);");
        out.println("      });");
        out.println("      Object.keys(state.projetsByMinistere).forEach(function(k){ state.projetsByMinistere[k].sort(); });");
        out.println("    })");
        out.println("    .catch(function(e){ toast('Chargement des activités impossible : '+e.message,'error'); });");
        out.println("}");

        out.println("function option(value,label){var o=document.createElement('option');o.value=value;o.textContent=label;return o;}");

        out.println("function remplirProjets(projetCible){");
        out.println("  var m=el.ministere.value;");
        out.println("  var cible=projetCible||el.projet.value;");
        out.println("  el.projet.replaceChildren();");
        out.println("  if(!m){");
        out.println("    el.projet.appendChild(option('','Sélectionnez un ministère'));");
        out.println("    el.projet.disabled=true; renderTable(); return;");
        out.println("  }");
        out.println("  el.projet.appendChild(option('','Sélectionnez un projet'));");
        out.println("  var liste=state.projetsByMinistere[m]||[];");
        out.println("  liste.forEach(function(p){ el.projet.appendChild(option(p,p)); });");
        out.println("  el.projet.disabled=false;");
        out.println("  if(cible && liste.indexOf(cible)!==-1){ el.projet.value=cible; }");
        out.println("  renderTable();");
        out.println("}");

        out.println("function restaurerSelection(projetId){");
        out.println("  var pid=String(projetId||sessionStorage.getItem(STORAGE_KEY_PROJET)||'').trim();");
        out.println("  if(pid.length>=4){");
        out.println("    var m=pid.substring(0,4);");
        out.println("    if(el.ministere.querySelector('option[value=\"'+m+'\"]')){");
        out.println("      el.ministere.value=m;");
        out.println("      remplirProjets(pid);");
        out.println("      return;");
        out.println("    }");
        out.println("  }");
        out.println("  if(el.ministere.value){ remplirProjets(); } else { renderTable(); }");
        out.println("}");

        out.println("function activitesDuProjet(){");
        out.println("  var p=el.projet.value; if(!p) return [];");
        out.println("  return state.activites.filter(function(a){ return String(a.projetId)===p; });");
        out.println("}");

        out.println("function cell(text,cls){var td=document.createElement('td');if(cls)td.className=cls;td.textContent=text;return td;}");
        out.println("function emptyRow(text){var tr=document.createElement('tr');var td=document.createElement('td');td.colSpan=5;td.className='empty';td.textContent=text;tr.appendChild(td);return tr;}");

        out.println("function renderTable(){");
        out.println("  var projet=el.projet.value;");
        out.println("  var lignes=activitesDuProjet();");
        out.println("  el.tbody.replaceChildren();");
        out.println("  if(!projet){");
        out.println("    el.tbody.appendChild(emptyRow('Sélectionnez un projet pour afficher ses activités.'));");
        out.println("    el.infoProjet.textContent='Sélectionnez un projet pour éditer ses montants.';");
        out.println("    el.compteur.textContent=''; updateTotals(); return;");
        out.println("  }");
        out.println("  if(lignes.length===0){");
        out.println("    el.tbody.appendChild(emptyRow('Aucune activité pour ce projet.'));");
        out.println("    el.infoProjet.textContent='Projet : '+projet;");
        out.println("    el.compteur.textContent='0 activité'; updateTotals(); return;");
        out.println("  }");
        out.println("  el.infoProjet.textContent='Projet : '+projet;");
        out.println("  el.compteur.textContent=lignes.length+' activité(s)';");

        out.println("  lignes.forEach(function(a,i){");
        out.println("    var tr=document.createElement('tr'); tr.dataset.id=a.id;");
        out.println("    tr.appendChild(cell(String(i+1),'center col-numero'));");
        out.println("    tr.appendChild(cell(a.nom||'','activity-name'));");
        out.println("    tr.appendChild(cell(fmt(a.montant),'right'));");

        out.println("    var tdInput=document.createElement('td'); tdInput.className='right input-cell';");
        out.println("    var input=document.createElement('input');");
        out.println("    input.type='text'; input.inputMode='decimal'; input.className='montant-input';");
        out.println("    input.value=fmtInput(a.montant); input.dataset.id=a.id;");

        out.println("    input.addEventListener('input',function(){");
        out.println("      var val=parseMontant(input.value); var orig=Number(a.montant||0);");
        out.println("      if(!Number.isFinite(val)||val<0){");
        out.println("        input.classList.add('modified','invalid');");
        out.println("        state.modifications.set(a.id,{id:a.id,montantOriginal:orig,montant:0,invalid:true});");
        out.println("      } else if(val===orig){");
        out.println("        input.classList.remove('modified','invalid');");
        out.println("        state.modifications.delete(a.id);");
        out.println("      } else {");
        out.println("        input.classList.add('modified'); input.classList.remove('invalid');");
        out.println("        state.modifications.set(a.id,{id:a.id,montantOriginal:orig,montant:val});");
        out.println("      }");
        out.println("      updateTotals();");
        out.println("    });");

        out.println("    input.addEventListener('blur',function(){");
        out.println("      var val=parseMontant(input.value);");
        out.println("      if(Number.isFinite(val)&&val>=0){ input.value=fmtInput(val); input.classList.remove('invalid'); }");
        out.println("    });");

        out.println("    tdInput.appendChild(input); tr.appendChild(tdInput);");

        out.println("    var tdActions=document.createElement('td'); tdActions.className='center col-actions';");
        out.println("    var wrap=document.createElement('div'); wrap.style.display='inline-flex'; wrap.style.gap='4px';");

        out.println("    var btnEdit=document.createElement('a');");
        out.println("    btnEdit.className='icon-btn';");
        out.println("    btnEdit.href=FORM+'?mode=modifier&id='+encodeURIComponent(a.id)+'&projetId='+encodeURIComponent(a.projetId);");
        out.println("    btnEdit.title='Modifier l’activité'; btnEdit.textContent='✏️';");
        out.println("    wrap.appendChild(btnEdit);");

        out.println("    var btnDel=document.createElement('button');");
        out.println("    btnDel.type='button'; btnDel.className='icon-btn danger';");
        out.println("    btnDel.title='Supprimer cette activité'; btnDel.textContent='🗑️';");
        out.println("    btnDel.addEventListener('click',function(){ supprimerActivite(a.id); });");
        out.println("    wrap.appendChild(btnDel);");

        out.println("    tdActions.appendChild(wrap); tr.appendChild(tdActions);");
        out.println("    el.tbody.appendChild(tr);");
        out.println("  });");
        out.println("  updateTotals();");
        out.println("}");

        out.println("function updateTotals(){");
        out.println("  var lignes=activitesDuProjet();");
        out.println("  var totalActuel=0, totalModifie=0, hasModif=false;");
        out.println("  lignes.forEach(function(a){");
        out.println("    var orig=Number(a.montant||0); totalActuel+=orig;");
        out.println("    var mod=state.modifications.get(a.id);");
        out.println("    if(mod){ totalModifie+=Number(mod.montant||0); hasModif=true; } else { totalModifie+=orig; }");
        out.println("  });");
        out.println("  el.totalActuel.textContent=fmt(totalActuel);");
        out.println("  el.totalModifie.textContent=fmt(totalModifie);");
        out.println("  var invalide=Array.from(state.modifications.values()).some(function(m){return m.invalid;});");
        out.println("  el.btnSave.disabled=!hasModif||invalide||!el.projet.value;");
        out.println("}");

        out.println("function enregistrerTout(){");
        out.println("  var projet=el.projet.value;");
        out.println("  if(!projet){ toast('Sélectionnez un projet.','error'); return; }");
        out.println("  var lignes=activitesDuProjet();");
        out.println("  if(lignes.length===0){ toast('Aucune activité pour ce projet.','error'); return; }");
        out.println("  var montants=lignes.map(function(a){");
        out.println("    var mod=state.modifications.get(a.id);");
        out.println("    var valeur=mod?Number(mod.montant):Number(a.montant||0);");
        out.println("    return { id: a.id, montant: Math.round(valeur) };");
        out.println("  });");
        out.println("  if(montants.some(function(m){return !Number.isFinite(m.montant)||m.montant<0;})){");
        out.println("    toast('Un ou plusieurs montants sont invalides.','error'); return;");
        out.println("  }");
        out.println("  el.btnSave.disabled=true;");
        out.println("  var label=el.btnSave.textContent;");
        out.println("  el.btnSave.textContent='⏳ Enregistrement…';");

        out.println("  fetch(API_MONTANTS,{");
        out.println("    method:'POST', credentials:'same-origin', cache:'no-store',");
        out.println("    headers:{'Content-Type':'application/json','Accept':'application/json','X-CSRF-Token':CSRF},");
        out.println("    body:JSON.stringify({projetId:projet,montants:montants})");
        out.println("  }).then(function(r){ return r.json().then(function(d){ return {ok:r.ok,data:d}; }); })");
        out.println("    .then(function(res){");
        out.println("      if(!res.ok||!res.data.succes) throw new Error(res.data.message||'Enregistrement impossible.');");
        out.println("      montants.forEach(function(m){");
        out.println("        var a=state.activites.find(function(x){return Number(x.id)===Number(m.id);});");
        out.println("        if(a) a.montant=m.montant;");
        out.println("      });");
        out.println("      state.modifications.clear(); renderTable();");
        out.println("      toast(res.data.message||'Montants enregistrés avec succès.','success');");
        out.println("    })");
        out.println("    .catch(function(e){ toast(e.message,'error'); })");
        out.println("    .finally(function(){ el.btnSave.textContent=label; updateTotals(); });");
        out.println("}");

        out.println("function supprimerActivite(id){");
        out.println("  if(!confirm('Supprimer cette activité ?')) return;");
        out.println("  fetch(API_ACTIVITES+'?id='+encodeURIComponent(id),{");
        out.println("    method:'DELETE', credentials:'same-origin', cache:'no-store',");
        out.println("    headers:{'Accept':'application/json','X-CSRF-Token':CSRF}");
        out.println("  }).then(function(r){ return r.json().then(function(d){ return {ok:r.ok,data:d}; }); })");
        out.println("    .then(function(res){");
        out.println("      if(!res.ok||!res.data.succes) throw new Error(res.data.message||'Suppression impossible.');");
        out.println("      state.activites=state.activites.filter(function(a){return Number(a.id)!==Number(id);});");
        out.println("      state.modifications.delete(id); renderTable();");
        out.println("      toast(res.data.message||'Activité supprimée.','success');");
        out.println("    })");
        out.println("    .catch(function(e){ toast(e.message,'error'); });");
        out.println("}");

        out.println("el.ministere.addEventListener('change',function(){ state.modifications.clear(); remplirProjets(); });");
        out.println("el.projet.addEventListener('change',function(){");
        out.println("  state.modifications.clear();");
        out.println("  if(el.projet.value){ sessionStorage.setItem(STORAGE_KEY_PROJET, el.projet.value); }");
        out.println("  renderTable();");
        out.println("});");

        out.println("el.btnNouvelle.addEventListener('click',function(){");
        out.println("  var projet=el.projet.value;");
        out.println("  if(!projet){ toast('Sélectionnez d’abord un projet.','error'); return; }");
        out.println("  sessionStorage.setItem(STORAGE_KEY_PROJET, projet);");
        out.println("  window.location.href=FORM+'?mode=ajouter&projetId='+encodeURIComponent(projet);");
        out.println("});");

        out.println("el.btnReset.addEventListener('click',function(){");
        out.println("  if(state.modifications.size===0) return;");
        out.println("  if(!confirm('Annuler toutes les modifications non enregistrées ?')) return;");
        out.println("  state.modifications.clear(); renderTable(); toast('Modifications annulées.');");
        out.println("});");
        out.println("el.btnSave.addEventListener('click',enregistrerTout);");

        out.println("window.addEventListener('pageshow',function(){");
        out.println("  chargerActivites().then(function(){ restaurerSelection(); });");
        out.println("});");

        out.println("window.addEventListener('message',function(event){");
        out.println("  if(event.origin !== window.location.origin) return;");
        out.println("  var d=event.data;");
        out.println("  if(d && d.type==='ACTIVITE_MODIFIEE'){");
        out.println("    state.modifications.clear();");
        out.println("    chargerActivites().then(function(){ restaurerSelection(d.projetId); });");
        out.println("  }");
        out.println("});");

        out.println("chargerActivites().then(function(){ restaurerSelection(); });");

        out.println("})();");
        out.println("</script>");
    }
    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println("*{box-sizing:border-box;margin:0;padding:0;}");
        out.println(":root{");
        out.print(buildCssVars(theme));
        out.println("}");
        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");

        out.println(".app-container{display:flex;flex-direction:column;height:100vh;width:100%;padding:10px 16px 8px;gap:8px;}");

        // Boutons
        out.println(".header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto;}");
        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;}");
        out.println(".btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:hover:not(:disabled){transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);}");
        out.println(".btn-primary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire-ombre),0 1px 3px color-mix(in srgb, var(--primaire) 25%, transparent);}");
        out.println(".btn-primary:disabled{opacity:0.65;cursor:not-allowed;}");
        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");
        out.println(".btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire),0 6px 12px var(--shadow);}");
        out.println(".btn-ghost:active{transform:translateY(1px);box-shadow:0 0 0 var(--border);}");

        // Filtres
        out.println(".filters-section{flex-shrink:0;}");
        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");
        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 180px;min-width:130px;}");
        out.println(".filter-field-wide{flex:1 1 280px;min-width:200px;}");
        out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".filter-field select{padding:7px 9px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;transition:all .15s ease;cursor:pointer;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".filter-field select:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);}");
        out.println(".filter-field select:hover:not(:disabled){border-color:var(--primaire);background:var(--card);}");
        out.println(".filter-field select:disabled{opacity:0.6;cursor:not-allowed;}");

        out.println(".filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto;}");
        out.println(".btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:8px 14px;border-radius:9px;font-family:inherit;font-size:11.5px;font-weight:800;letter-spacing:0.4px;cursor:pointer;border:none;text-decoration:none;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap;text-transform:uppercase;}");
        out.println(".btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);box-shadow:0 2px 0 var(--primaire),0 3px 8px color-mix(in srgb, var(--primaire) 12%, transparent);}");
        out.println(".btn-filter-secondary:hover:not(:disabled){transform:translateY(-1px);background:var(--primaire-leger);box-shadow:0 3px 0 var(--primaire),0 6px 12px color-mix(in srgb, var(--primaire) 20%, transparent);}");
        out.println(".btn-filter-secondary:active:not(:disabled){transform:translateY(1px);box-shadow:0 0 0 var(--primaire);}");
        out.println(".btn-filter-secondary:disabled{opacity:0.55;cursor:not-allowed;}");

        // Section
        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");
        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".section-title-group{display:flex;align-items:center;gap:10px;flex-wrap:wrap;}");
        out.println(".section-header h2{font-size:13.5px;font-weight:700;display:flex;align-items:center;gap:8px;}");
        out.println(".projet-pill{background:color-mix(in srgb, var(--text-on-primary) 16%, transparent);border:1px solid color-mix(in srgb, var(--text-on-primary) 30%, transparent);padding:2px 10px;border-radius:50px;font-size:11.5px;font-weight:600;}");
        out.println(".results-count{background:color-mix(in srgb, var(--text-on-primary) 20%, transparent);padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");

        out.println(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");

        // Table
        out.println(".data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12.5px;}");
        out.println(".data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 14px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10.5px;letter-spacing:0.6px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow);}");
        out.println(".data-table thead th.right{text-align:right;}");
        out.println(".data-table thead th.center{text-align:center;}");
        out.println(".data-table td{padding:8px 14px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease;}");
        out.println(".data-table tbody tr{transition:transform .15s ease,box-shadow .15s ease;}");
        out.println(".data-table tbody tr:hover{transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow);z-index:2;}");
        out.println(".data-table tbody tr:hover td{background:var(--primaire-leger);}");
        out.println(".data-table tbody tr:hover td:first-child{box-shadow:inset 3px 0 0 var(--primaire);}");
        out.println(".data-table .right{text-align:right;font-variant-numeric:tabular-nums;font-weight:600;}");
        out.println(".data-table .center{text-align:center;}");
        out.println(".data-table .col-numero{width:55px;color:var(--muted);font-weight:600;}");
        out.println(".data-table .col-actions{width:90px;}");
        out.println(".data-table .empty{padding:40px 15px;text-align:center;color:var(--muted);}");
        out.println(".data-table .activity-name{font-weight:600;}");

        // Input montant
        out.println(".input-cell{width:190px;}");
        out.println(".montant-input{width:100%;padding:6px 10px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;text-align:right;font-variant-numeric:tabular-nums;font-family:'Inter','Segoe UI',sans-serif;background:var(--bg);color:var(--text);font-weight:700;transition:all .15s ease;box-shadow:inset 0 1px 2px var(--shadow);}");
        out.println(".montant-input:hover:not(:read-only){border-color:var(--primaire);background:var(--card);}");
        out.println(".montant-input:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px color-mix(in srgb, var(--primaire) 16%, transparent);}");
        out.println(".montant-input.modified{border-color:var(--primaire);background:var(--primaire-leger);font-weight:800;}");
        out.println(".montant-input.invalid{border-color:var(--error);background:var(--error-subtle);color:var(--error-active);}");

        // Boutons icônes
        out.println(".icon-btn{display:inline-flex;align-items:center;justify-content:center;width:28px;height:28px;border:1px solid var(--border);border-radius:7px;background:var(--card);color:var(--text);font-size:13px;cursor:pointer;text-decoration:none;transition:background .15s ease,border-color .15s ease,color .15s ease;}");
        out.println(".icon-btn:hover{border-color:var(--primaire);color:var(--primaire);background:var(--primaire-leger);}");
        out.println(".icon-btn.danger:hover{border-color:var(--error);color:var(--error-active);background:var(--error-subtle);}");

        // Footer tableau
        out.println(".tableau-footer{flex-shrink:0;padding:10px 16px 12px;border-top:1px solid var(--border);background:var(--bg-alt);display:flex;flex-direction:column;gap:10px;}");
        out.println(".totaux-grid{display:grid;grid-template-columns:repeat(2,1fr);gap:10px;}");
        out.println(".total-card{background:var(--card);border:1px solid var(--border);border-radius:10px;padding:8px 14px;display:flex;flex-direction:column;gap:2px;box-shadow:0 2px 0 var(--border);}");
        out.println(".total-card span{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");
        out.println(".total-card b{font-variant-numeric:tabular-nums;color:var(--primaire);font-size:14px;font-weight:800;}");
        out.println(".form-actions{display:flex;justify-content:center;gap:10px;flex-wrap:wrap;}");

        // Toasts
        out.println(".toast-container{position:fixed;top:18px;right:18px;z-index:3000;display:flex;flex-direction:column;gap:10px;pointer-events:none;}");
        out.println(".toast{max-width:380px;padding:11px 15px;border-radius:8px;border-left:4px solid var(--primaire);background:var(--card);color:var(--text);box-shadow:0 8px 24px var(--shadow);font-size:12.5px;font-weight:600;pointer-events:auto;animation:toast-in .22s ease forwards;}");
        out.println(".toast.success{border-left-color:var(--success);}");
        out.println(".toast.error{border-left-color:var(--error);}");
        out.println(".toast.leaving{animation:toast-out .22s ease forwards;}");
        out.println("@keyframes toast-in{from{opacity:0;transform:translateX(20px);}to{opacity:1;transform:translateX(0);}}");
        out.println("@keyframes toast-out{from{opacity:1;transform:translateX(0);}to{opacity:0;transform:translateX(20px);}}");

        // Pied de page
        out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}");
        out.println(".page-footer strong{color:var(--text);}");

        // Responsive
        out.println("@media(max-width:1100px){.header-actions{margin-left:0;flex:1 1 100%;}}");
        out.println("@media(max-width:900px){");
        out.println("  .app-container{height:auto;min-height:100vh;padding:10px;}");
        out.println("  .section{min-height:300px;}");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 45%;}");
        out.println("  .filter-buttons{flex:1 1 100%;justify-content:flex-end;}");
        out.println("  .totaux-grid{grid-template-columns:1fr 1fr;}");
        out.println("  .data-table{font-size:11px;}");
        out.println("  .data-table td,.data-table thead th{padding:8px 10px;}");
        out.println("}");
        out.println("@media(max-width:600px){");
        out.println("  .filter-field,.filter-field-wide{flex:1 1 100%;}");
        out.println("  .totaux-grid{grid-template-columns:1fr;}");
        out.println("  .filter-buttons{flex-direction:column;}");
        out.println("  .btn-filter{width:100%;}");
        out.println("  .header-actions .btn{flex:1;justify-content:center;}");
        out.println("  .form-actions{flex-direction:column;}");
        out.println("  .form-actions .btn{width:100%;}");
        out.println("}");
        out.println("</style>");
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

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible pour user=" + user.getEmail()
                    + " → thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

   private void printSectionFiltres(PrintWriter out, String ctx, boolean canModify,
                                     Map<String, List<String>> projetsParMinistere) {

        out.println("<section class=\"filters-section\">");
        out.println("<div class=\"filters-row\">");

        // Ministère
        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"ministere\">Ministère</label>");
        out.println("<select id=\"ministere\">");
        out.println("<option value=\"\">Tous</option>");
        for (String code : projetsParMinistere.keySet()) {
            out.println("<option value=\"" + esc(code) + "\">" + esc(code) + "</option>");
        }
        out.println("</select></div>");

        // Projet
        out.println("<div class=\"filter-field filter-field-wide\">");
        out.println("<label for=\"projet\">Projet</label>");
        out.println("<select id=\"projet\" disabled>");
        out.println("<option value=\"\">Sélectionnez un ministère</option>");
        out.println("</select></div>");

        // Bouton nouvelle activité
        out.println("<div class=\"filter-buttons\">");
        out.println("<button type=\"button\" id=\"btn-nouvelle\" class=\"btn-filter btn-filter-secondary\""
                + (canModify ? "" : " disabled") + ">＋ Nouvelle activité</button>");
        out.println("</div>");

        // Actions de navigation
        out.println("<div class=\"header-actions\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-projet\" class=\"btn btn-ghost\">📁 Projets</a>");
        out.println("<a href=\"" + esc(ctx) + "/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        out.println("</div>");

        out.println("</div>");
        out.println("</section>");
    }


    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";
        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) return s;
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void afficherErreurHtml(HttpServletResponse response, Throwable t) {
        try {
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");
                try (PrintWriter out = response.getWriter()) {
                    out.println("<h1>Erreur</h1>");
                    out.println("<pre>" + esc(t.getMessage()) + "</pre>");
                }
            }
        } catch (Exception ignored) { }
    }

    private void redirectTo(HttpServletRequest request, HttpServletResponse response,
                            String path) throws IOException {
        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;
        String ctx = request.getContextPath() == null ? "" : request.getContextPath();
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", ctx + path);
        response.setHeader("Cache-Control", "no-store");
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String jsString(String s) {
        if (s == null) return "''";
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('\'');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\'' -> sb.append("\\'");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '<'  -> sb.append("\\x3c");
                default -> sb.append(c);
            }
        }
        sb.append('\'');
        return sb.toString();
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}