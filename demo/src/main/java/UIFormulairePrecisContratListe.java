import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public final class UIFormulairePrecisContratListe {

    private UIFormulairePrecisContratListe() {}

    public static void afficherListe(HttpServletRequest request,
                                     HttpServletResponse response,
                                     ContratManager contratManager) throws IOException {

        String ctx = request.getContextPath();

        String search        = UIContratHtml.safeStr(request.getParameter("search")).trim();
        String exercice      = UIContratHtml.safeStr(request.getParameter("exercice")).trim();
        String entite        = UIContratHtml.safeStr(request.getParameter("entite")).trim();
        String typeContrat   = UIContratHtml.safeStr(request.getParameter("typeContrat")).trim();
        String statut        = UIContratHtml.safeStr(request.getParameter("statut")).trim();
        String projetId      = UIContratHtml.safeStr(request.getParameter("projetId")).trim();

        String codeMinistere = Constantes.resolveMinistereCode(entite);
        if (codeMinistere == null) codeMinistere = "";

        List<Contrat> contrats = contratManager.trouverTous();
        if (contrats == null) contrats = new ArrayList<>();

        ThemeDefined theme = chargerTheme(request);
        if (theme == null) theme = ThemeDefined.parDefaut();

        StringBuilder sb = new StringBuilder(32768);

        sb.append("<!DOCTYPE html><html lang='fr'><head><meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<title>Impression des contrats - DASIP</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>");
        sb.append("<style>").append(UIContratStyles.styles(theme)).append(cssExtra()).append("</style>");
        sb.append("</head><body><div class='page'>");

        ajouterFiltres(sb, contrats, search, exercice, codeMinistere, typeContrat, statut, projetId);
        ajouterBarreResultats(sb, ctx, contrats);
        ajouterTableau(sb, ctx, contrats);

        sb.append("</div>");

        sb.append("<div id='toasts' class='toasts' aria-live='polite'>");
        String error = request.getParameter("error");
        if (error != null && !error.isBlank()) {
            sb.append("<div class='toast toast-error'><span>✕ ")
              .append(UIContratHtml.escapeHtml(error))
              .append("</span><button type='button' class='toast-close' aria-label='Fermer'>×</button></div>");
        }
        sb.append("</div>");

        sb.append("<script>").append(script(ctx)).append("</script>");
        sb.append("</body></html>");

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        try (PrintWriter out = response.getWriter()) {
            out.print(sb);
        }
    }


    private static String cssExtra() {
        return """
            @media (min-width: 1151px) {
                .filter-form {
                    grid-template-columns:
                        minmax(200px, 2.2fr)
                        minmax(115px, 1fr)
                        minmax(170px, 1.8fr)
                        minmax(125px, 1fr)
                        minmax(125px, 1.1fr)
                        minmax(110px, 1fr)
                        auto;
                }
            }
            .results-toolbar {
                display: flex; align-items: center; justify-content: space-between;
                gap: 12px; flex-wrap: wrap; flex: 0 0 auto;
            }
            .results-count { color: var(--muted); font-size: 12.5px; }
            .results-count strong { color: var(--text); }
            .results-actions { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }
            .col-chk { width: 34px; text-align: center; }
            .col-chk input { width: 15px; height: 15px; cursor: pointer; accent-color: var(--primaire); }
            """;
    }

    private static void ajouterFiltres(StringBuilder sb, List<Contrat> contrats,
                                       String search, String exercice, String codeMinistere,
                                       String typeContrat, String statut, String projetId) {

        Set<String> exercices = valeursDistinctes(
                contrats, Contrat::getExerciceBudgetaire, Comparator.reverseOrder());
        Set<String> types = valeursDistinctes(
                contrats, Contrat::getTypeContrat, String.CASE_INSENSITIVE_ORDER);

        Set<String> projets = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Contrat c : contrats) {
            if (c == null) continue;
            String p = UIContratHtml.safeStr(c.getProjetId()).trim();
            if (estProjetIdValide(p)) projets.add(p);
        }

        Map<String, String> ministeres = new TreeMap<>(Constantes.SIGLE_DEFINITIONS);

        sb.append("<section class='filter-panel'>");
        sb.append("<form id='filter-form' class='filter-form' autocomplete='off' role='search'>");

        sb.append("<div class='search-box'><span aria-hidden='true'>🔍</span>");
        sb.append("<input type='search' id='f-search' name='search' class='field' ")
          .append("placeholder='Rechercher : référence, entreprise, objet, projet…   ( / )' ")
          .append("aria-label='Recherche générale' value='")
          .append(UIContratHtml.escapeHtml(search)).append("'></div>");

        sb.append("<select id='f-exercice' name='exercice' class='field' aria-label='Exercice budgétaire'>");
        sb.append("<option value=''>Tous les exercices</option>");
        ajouterOptions(sb, exercices, exercice);
        sb.append("</select>");

        sb.append("<select id='f-entite' name='entite' class='field' aria-label='Ministère ou institution'>");
        sb.append("<option value=''>Tous les ministères et institutions</option>");
        for (Map.Entry<String, String> e : ministeres.entrySet()) {
            String code = e.getKey();
            String libelle = e.getValue();
            int idx = libelle.indexOf(" - ");
            String nom = idx >= 0 ? libelle.substring(idx + 3) : libelle;
            String sigle = Constantes.getSigleFromCode(code);
            sb.append("<option value='").append(UIContratHtml.escapeHtml(code)).append("'")
              .append(code.equals(codeMinistere) ? " selected" : "").append(">")
              .append(UIContratHtml.escapeHtml(sigle + " - " + nom)).append("</option>");
        }
        sb.append("</select>");

        sb.append("<select id='f-type' name='typeContrat' class='field' aria-label='Type de contrat'>");
        sb.append("<option value=''>Tous les types</option>");
        ajouterOptions(sb, types, typeContrat);
        sb.append("</select>");

        sb.append("<select id='f-projet' name='projetId' class='field' aria-label='Identifiant du projet'>");
        sb.append("<option value=''>Tous les projets</option>");
        for (String p : projets) {
            if (!codeMinistere.isEmpty() && !codeMinistere.equals(p.substring(0, 4))) continue;
            sb.append("<option value='").append(UIContratHtml.escapeHtml(p)).append("'")
              .append(p.equalsIgnoreCase(projetId) ? " selected" : "").append(">")
              .append(UIContratHtml.escapeHtml(p)).append("</option>");
        }
        sb.append("</select>");

        sb.append("<select id='f-statut' name='statut' class='field' aria-label='Statut'>");
        sb.append("<option value=''>Tous les statuts</option>");
        for (String s : new String[]{"En cours", "Terminé", "Brouillon", "Annulé"}) {
            sb.append("<option value='").append(UIContratHtml.escapeHtml(s)).append("'")
              .append(s.equalsIgnoreCase(statut) ? " selected" : "").append(">")
              .append(UIContratHtml.escapeHtml(s)).append("</option>");
        }
        sb.append("</select>");

        sb.append("<button type='button' id='btn-reset' class='btn btn-secondary btn-reset' disabled>✕ Réinitialiser</button>");

        sb.append("</form></section>");
    }

    private static void ajouterBarreResultats(StringBuilder sb, String ctx, List<Contrat> contrats) {
        int total = (int) contrats.stream().filter(Objects::nonNull).count();

        sb.append("<div class='results-toolbar'>");
        sb.append("<div class='results-count' aria-live='polite'>")
          .append("<strong id='compteur-affiches'>").append(total).append("</strong> sur ")
          .append("<span id='compteur-total'>").append(total).append("</span> contrat(s)")
          .append(" • <strong id='compteur-selection'>0</strong> sélectionné(s)</div>");

        sb.append("<div class='results-actions'>");
        sb.append("<a href='").append(ctx).append("/ui-contrats' class='btn btn-secondary'>← Gestion des contrats</a>");
        sb.append("<button type='button' id='btn-pdf-lot' class='btn btn-success' disabled>📄 PDF de la sélection</button>");
        sb.append("<button type='button' id='btn-print-lot' class='btn btn-primary' disabled>🖨️ Imprimer la sélection</button>");
        sb.append("</div></div>");
    }

    private static void ajouterTableau(StringBuilder sb, String ctx, List<Contrat> contrats) {
        int total = (int) contrats.stream().filter(Objects::nonNull).count();

        sb.append("<div class='table-container'><table>");
        sb.append("<thead><tr>");
        sb.append("<th class='col-chk'><input type='checkbox' id='chk-tous' title='Sélectionner les contrats affichés'></th>");
        sb.append("<th>Référence</th><th>Exercice</th><th>Ministère / Entité</th><th>Type de contrat</th>");
        sb.append("<th>Entreprise</th><th>Objet</th><th>Montant</th><th>Statut</th><th>Projet ID</th><th>Actions</th>");
        sb.append("</tr></thead><tbody id='contrats-body'>");

        for (Contrat c : contrats) {
            if (c == null) continue;

            String ref = UIContratHtml.safeStr(c.getReferenceContrat());
            String refEnc = UIContratHtml.urlEncode(ref);
            String statut = UIContratHtml.safeStr(c.getStatut());
            String exercice = UIContratHtml.safeStr(c.getExerciceBudgetaire()).trim();
            String type = UIContratHtml.safeStr(c.getTypeContrat()).trim();
            String projet = UIContratHtml.safeStr(c.getProjetId()).trim();
            String entreprise = UIContratHtml.safeStr(c.getEntreprise());
            String objet = UIContratHtml.safeStr(c.getObjet());
            String codeMin = UIContratHtml.obtenirCodeMinistere(c);
            String libMin = UIContratHtml.resolveLibelleMinistere(c);

            String recherche = String.join(" ", ref, entreprise, objet, projet,
                    UIContratHtml.safeStr(c.getMinistere()),
                    UIContratHtml.safeStr(c.getEntiteId()),
                    exercice, type, libMin, statut);

            sb.append("<tr data-ref='").append(UIContratHtml.escapeHtml(ref)).append("'")
              .append(" data-search='").append(UIContratHtml.escapeHtml(recherche)).append("'")
              .append(" data-exercice='").append(UIContratHtml.escapeHtml(exercice)).append("'")
              .append(" data-entite='").append(UIContratHtml.escapeHtml(codeMin == null ? "" : codeMin)).append("'")
              .append(" data-type='").append(UIContratHtml.escapeHtml(type)).append("'")
              .append(" data-statut='").append(UIContratHtml.escapeHtml(statut)).append("'")
              .append(" data-projet='").append(UIContratHtml.escapeHtml(projet)).append("'>");

            sb.append("<td class='col-chk'><input type='checkbox' class='chk-ligne' aria-label='Sélectionner ")
              .append(UIContratHtml.escapeHtml(ref)).append("'></td>");
            sb.append("<td class='cell-ref'>").append(UIContratHtml.escapeHtml(ref)).append("</td>");
            sb.append("<td>").append(UIContratHtml.escapeHtml(exercice)).append("</td>");
            sb.append("<td class='cell-trunc' title='").append(UIContratHtml.escapeHtml(libMin)).append("'>")
              .append(UIContratHtml.escapeHtml(libMin)).append("</td>");
            sb.append("<td>").append(UIContratHtml.escapeHtml(type)).append("</td>");
            sb.append("<td class='cell-trunc' title='").append(UIContratHtml.escapeHtml(entreprise)).append("'>")
              .append(UIContratHtml.escapeHtml(entreprise)).append("</td>");
            sb.append("<td class='cell-trunc' title='").append(UIContratHtml.escapeHtml(objet)).append("'>")
              .append(UIContratHtml.escapeHtml(objet)).append("</td>");
            sb.append("<td class='cell-montant'>").append(UIContratHtml.formatMontant(c.getCoutTotal())).append("</td>");
            sb.append("<td><span class='badge ").append(UIContratHtml.getBadgeClass(statut)).append("'>")
              .append(UIContratHtml.escapeHtml(statut)).append("</span></td>");
            sb.append("<td>").append(UIContratHtml.escapeHtml(projet)).append("</td>");

            String base = ctx + "/contrat-imprimer?reference=" + refEnc + "&action=";
            sb.append("<td class='actions'>");
            sb.append("<a href='").append(base).append("apercu' target='_blank' ")
              .append("class='btn btn-secondary btn-sm btn-icon' title='Aperçu'>👁</a>");
            sb.append("<a href='").append(base).append("imprimer' target='_blank' ")
              .append("class='btn btn-info btn-sm btn-icon' title='Imprimer directement'>🖨️</a>");
            sb.append("<a href='").append(base).append("pdf' ")
              .append("data-ref='").append(UIContratHtml.escapeHtml(ref)).append("' ")
              .append("class='btn btn-success btn-sm btn-icon js-pdf' title='Télécharger le PDF'>📄</a>");
            sb.append("</td></tr>");
        }

        sb.append("<tr id='ligne-vide'").append(total > 0 ? " hidden" : "").append(">")
          .append("<td colspan='11' class='empty-state'>Aucun contrat ne correspond aux critères sélectionnés.</td></tr>");
        sb.append("</tbody></table></div>");
    }


    private static String script(String ctx) {
        StringBuilder js = new StringBuilder(8192);
        js.append("(function () {\n'use strict';\n");
        js.append("const CTX = '").append(escapeJs(UIContratHtml.safeStr(ctx))).append("';\n");

        js.append("""
            const champs = {
                search: document.getElementById('f-search'),
                exercice: document.getElementById('f-exercice'),
                entite: document.getElementById('f-entite'),
                typeContrat: document.getElementById('f-type'),
                statut: document.getElementById('f-statut'),
                projetId: document.getElementById('f-projet')
            };

            const corps = document.getElementById('contrats-body');
            const ligneVide = document.getElementById('ligne-vide');
            const compteurAffiches = document.getElementById('compteur-affiches');
            const compteurTotal = document.getElementById('compteur-total');
            const compteurSelection = document.getElementById('compteur-selection');
            const btnReset = document.getElementById('btn-reset');
            const btnPrintLot = document.getElementById('btn-print-lot');
            const btnPdfLot = document.getElementById('btn-pdf-lot');
            const chkTous = document.getElementById('chk-tous');
            const formulaire = document.getElementById('filter-form');
            const zoneToasts = document.getElementById('toasts');

            function normaliser(v) {
                return String(v || '')
                    .toLowerCase()
                    .normalize('NFD')
                    .replace(/[\\u0300-\\u036f]/g, '')
                    .trim();
            }

            let lignes = Array.from(corps.querySelectorAll('tr[data-ref]')).map(function (tr) {
                return {
                    el: tr,
                    chk: tr.querySelector('.chk-ligne'),
                    recherche: normaliser(tr.dataset.search),
                    exercice: normaliser(tr.dataset.exercice),
                    entite: tr.dataset.entite || '',
                    type: normaliser(tr.dataset.type),
                    statut: normaliser(tr.dataset.statut),
                    projet: normaliser(tr.dataset.projet)
                };
            });

            function etat() {
                return {
                    mots: normaliser(champs.search.value).split(' ').filter(Boolean),
                    exercice: normaliser(champs.exercice.value),
                    entite: champs.entite.value,
                    type: normaliser(champs.typeContrat.value),
                    statut: normaliser(champs.statut.value),
                    projet: normaliser(champs.projetId.value)
                };
            }

            function correspond(l, e) {
                if (e.exercice && l.exercice !== e.exercice) return false;
                if (e.entite && l.entite !== e.entite) return false;
                if (e.type && l.type !== e.type) return false;
                if (e.statut && l.statut !== e.statut) return false;
                if (e.projet && l.projet !== e.projet) return false;
                for (const mot of e.mots) {
                    if (l.recherche.indexOf(mot) === -1) return false;
                }
                return true;
            }

            function majUrl() {
                const p = new URLSearchParams();
                Object.keys(champs).forEach(function (k) {
                    const v = champs[k].value.trim();
                    if (v) p.set(k, v);
                });
                const qs = p.toString();
                try {
                    history.replaceState(null, '', location.pathname + (qs ? '?' + qs : ''));
                } catch (err) { /* ignore */ }
            }

            function refsSelectionnees() {
                return lignes
                    .filter(function (l) { return !l.el.hidden && l.chk.checked; })
                    .map(function (l) { return l.el.dataset.ref; });
            }

            function majSelection() {
                const n = refsSelectionnees().length;
                const visibles = lignes.filter(function (l) { return !l.el.hidden; });
                compteurSelection.textContent = n;
                btnPrintLot.disabled = n === 0;
                btnPdfLot.disabled = n === 0;
                chkTous.checked = visibles.length > 0 && n === visibles.length;
            }

            function appliquer() {
                const e = etat();
                let visibles = 0;

                for (const l of lignes) {
                    const ok = correspond(l, e);
                    if (l.el.hidden === ok) l.el.hidden = !ok;
                    if (ok) visibles++;
                }

                compteurAffiches.textContent = visibles;
                compteurTotal.textContent = lignes.length;
                ligneVide.hidden = visibles !== 0;

                let actifs = 0;
                Object.keys(champs).forEach(function (k) {
                    const actif = champs[k].value.trim() !== '';
                    champs[k].classList.toggle('is-active', actif);
                    if (actif) actifs++;
                });
                btnReset.disabled = actifs === 0;

                majUrl();
                majSelection();
            }

            function actualiserProjets() {
                const ministere = String(champs.entite.value || '').trim().toUpperCase();
                const selectionActuelle = champs.projetId.value;
                const projets = new Set();

                lignes.forEach(function (ligne) {
                    const projet = String(ligne.el.dataset.projet || '').trim();
                    if (!/^[0-9]{11}$/.test(projet)) return;
                    const codeProjet = projet.substring(0, 4).toUpperCase();
                    if (!ministere || codeProjet === ministere) projets.add(projet);
                });

                const tries = Array.from(projets).sort(function (a, b) {
                    return a.localeCompare(b, 'fr', { numeric: true });
                });

                champs.projetId.replaceChildren();
                const optionTous = document.createElement('option');
                optionTous.value = '';
                optionTous.textContent = 'Tous les projets';
                champs.projetId.appendChild(optionTous);

                tries.forEach(function (projet) {
                    const option = document.createElement('option');
                    option.value = projet;
                    option.textContent = projet;
                    champs.projetId.appendChild(option);
                });

                champs.projetId.value = tries.indexOf(selectionActuelle) !== -1 ? selectionActuelle : '';
            }

            let minuteur = null;
            champs.search.addEventListener('input', function () {
                clearTimeout(minuteur);
                minuteur = setTimeout(appliquer, 120);
            });
            champs.entite.addEventListener('change', function () {
                actualiserProjets();
                appliquer();
            });
            ['exercice', 'typeContrat', 'statut', 'projetId'].forEach(function (k) {
                champs[k].addEventListener('change', appliquer);
            });
            champs.search.addEventListener('keydown', function (ev) {
                if (ev.key === 'Escape' && champs.search.value) {
                    champs.search.value = '';
                    appliquer();
                }
            });
            formulaire.addEventListener('submit', function (ev) {
                ev.preventDefault();
                appliquer();
            });
            btnReset.addEventListener('click', function () {
                Object.keys(champs).forEach(function (k) { champs[k].value = ''; });
                actualiserProjets();
                appliquer();
                champs.search.focus();
            });
            document.addEventListener('keydown', function (ev) {
                const balise = document.activeElement ? document.activeElement.tagName : '';
                if (ev.key === '/' && !/^(INPUT|SELECT|TEXTAREA)$/.test(balise)) {
                    ev.preventDefault();
                    champs.search.focus();
                    champs.search.select();
                }
            });
            window.addEventListener('pageshow', appliquer);

            // ---------- Sélection et impression par lot ----------
            chkTous.addEventListener('change', function () {
                lignes.forEach(function (l) {
                    if (!l.el.hidden) l.chk.checked = chkTous.checked;
                });
                majSelection();
            });
            corps.addEventListener('change', function (ev) {
                if (ev.target.classList.contains('chk-ligne')) majSelection();
            });

            function soumettreFormPost(action, refs, target) {
                const f = document.createElement('form');
                f.method = 'post';
                f.action = CTX + '/contrat-imprimer';
                if (target) f.target = target;

                const a = document.createElement('input');
                a.type = 'hidden'; a.name = 'action'; a.value = action;
                f.appendChild(a);

                refs.forEach(function (r) {
                    const i = document.createElement('input');
                    i.type = 'hidden'; i.name = 'reference'; i.value = r;
                    f.appendChild(i);
                });

                document.body.appendChild(f);
                f.submit();
                f.remove();
            }

            btnPrintLot.addEventListener('click', function () {
                const refs = refsSelectionnees();
                if (refs.length === 0) {
                    toast('S\\u00e9lectionnez au moins un contrat.', 'error');
                    return;
                }
                soumettreFormPost('imprimer-lot', refs, '_blank');
            });

            // ---------- Téléchargement PDF avec repli sécurisé ----------
            function afficherPdf(blob, nom) {
                const u = URL.createObjectURL(blob);

                const fond = document.createElement('div');
                fond.style.cssText = 'position:fixed;inset:0;z-index:100;background:rgba(0,0,0,.55);'
                    + 'display:flex;align-items:center;justify-content:center;padding:14px;';

                const boite = document.createElement('div');
                boite.style.cssText = 'background:#fff;border-radius:12px;width:min(1000px,100%);height:100%;'
                    + 'display:flex;flex-direction:column;overflow:hidden;';

                const barre = document.createElement('div');
                barre.style.cssText = 'display:flex;gap:8px;align-items:center;justify-content:space-between;'
                    + 'padding:10px 14px;border-bottom:1px solid #e2e8f0;flex-wrap:wrap;';

                const titre = document.createElement('strong');
                titre.textContent = nom;
                titre.style.cssText = 'font-size:13px;';

                const actions = document.createElement('div');
                actions.style.cssText = 'display:flex;gap:8px;flex-wrap:wrap;';

                const ouvrirOnglet = document.createElement('a');
                ouvrirOnglet.href = u;
                ouvrirOnglet.target = '_blank';
                ouvrirOnglet.rel = 'noopener';
                ouvrirOnglet.textContent = 'Ouvrir dans un onglet';
                ouvrirOnglet.className = 'btn btn-info btn-sm';

                const enregistrer = document.createElement('a');
                enregistrer.href = u;
                enregistrer.download = nom;
                enregistrer.textContent = 'Enregistrer';
                enregistrer.className = 'btn btn-success btn-sm';

                const imprimer = document.createElement('button');
                imprimer.type = 'button';
                imprimer.textContent = 'Imprimer';
                imprimer.className = 'btn btn-primary btn-sm';

                const fermer = document.createElement('button');
                fermer.type = 'button';
                fermer.textContent = 'Fermer';
                fermer.className = 'btn btn-secondary btn-sm';

                const cadre = document.createElement('iframe');
                cadre.src = u;
                cadre.title = nom;
                cadre.style.cssText = 'flex:1 1 auto;width:100%;border:0;';

                function fin() {
                    document.removeEventListener('keydown', surTouche);
                    fond.remove();
                    URL.revokeObjectURL(u);
                }
                function surTouche(ev) { if (ev.key === 'Escape') fin(); }

                imprimer.addEventListener('click', function () {
                    try {
                        if (cadre.contentWindow) {
                            cadre.contentWindow.focus();
                            cadre.contentWindow.print();
                        } else {
                            window.open(u, '_blank', 'noopener');
                        }
                    } catch (e) {
                        window.open(u, '_blank', 'noopener');
                        toast('Impression directe bloqu\\u00e9e : ouverture dans un onglet.', 'error');
                    }
                });
                fermer.addEventListener('click', fin);
                fond.addEventListener('click', function (ev) { if (ev.target === fond) fin(); });
                document.addEventListener('keydown', surTouche);

                actions.appendChild(ouvrirOnglet);
                actions.appendChild(enregistrer);
                actions.appendChild(imprimer);
                actions.appendChild(fermer);
                barre.appendChild(titre);
                barre.appendChild(actions);
                boite.appendChild(barre);
                boite.appendChild(cadre);
                fond.appendChild(boite);
                document.body.appendChild(fond);
            }

            async function telecharger(url, options, nom, bouton) {
                const libelle = bouton ? bouton.textContent : '';
                if (bouton) { bouton.style.pointerEvents = 'none'; bouton.textContent = '\\u23f3'; }
                try {
                    const r = await fetch(url, Object.assign({ credentials: 'same-origin' }, options || {}));
                    if (r.redirected) {
                        throw new Error('session expir\\u00e9e ou redirection serveur');
                    }
                    if (!r.ok) throw new Error('HTTP ' + r.status);
                    const ct = (r.headers.get('Content-Type') || '').toLowerCase();
                    if (ct.indexOf('application/pdf') === -1) {
                        throw new Error('r\\u00e9ponse non-PDF (' + (ct || 'type inconnu') + ')');
                    }
                    const blob = await r.blob();
                    if (!blob || blob.size === 0) throw new Error('fichier PDF vide');
                    afficherPdf(blob, nom);
                } catch (err) {
                    toast('T\\u00e9l\\u00e9chargement impossible : ' + (err && err.message ? err.message : 'erreur'), 'error');
                } finally {
                    if (bouton) { bouton.style.pointerEvents = ''; bouton.textContent = libelle; }
                }
            }

            corps.addEventListener('click', function (ev) {
                const lien = ev.target.closest('a.js-pdf');
                if (!lien) return;
                ev.preventDefault();
                const ref = lien.getAttribute('data-ref') || '';
                if (!ref) {
                    toast('R\\u00e9f\\u00e9rence de contrat manquante.', 'error');
                    return;
                }
                soumettreFormPost('pdf-unitaire', [ref], null);
            });

            btnPdfLot.addEventListener('click', function () {
                const refs = refsSelectionnees();
                if (refs.length === 0) {
                    toast('S\\u00e9lectionnez au moins un contrat.', 'error');
                    return;
                }
                const p = new URLSearchParams();
                p.append('action', 'pdf-lot');
                refs.forEach(function (r) { p.append('reference', r); });
                telecharger(CTX + '/contrat-imprimer', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8' },
                    body: p.toString()
                }, 'Contrats_' + refs.length + '.pdf', btnPdfLot);
            });

            // ---------- Notifications ----------
            function armerToast(el) {
                const fermer = el.querySelector('.toast-close');
                if (fermer) fermer.addEventListener('click', function () { el.remove(); });
                setTimeout(function () { el.remove(); }, 6000);
            }
            function toast(message, type) {
                const el = document.createElement('div');
                el.className = 'toast ' + (type === 'success' ? 'toast-success' : 'toast-error');
                const texte = document.createElement('span');
                texte.textContent = (type === 'success' ? '\\u2713 ' : '\\u2715 ') + message;
                const fermer = document.createElement('button');
                fermer.type = 'button';
                fermer.className = 'toast-close';
                fermer.setAttribute('aria-label', 'Fermer');
                fermer.textContent = '\\u00d7';
                el.appendChild(texte);
                el.appendChild(fermer);
                zoneToasts.appendChild(el);
                armerToast(el);
            }
            zoneToasts.querySelectorAll('.toast').forEach(armerToast);

            actualiserProjets();
            appliquer();
            """);

        js.append("})();\n");
        return js.toString();
    }

    private static ThemeDefined chargerTheme(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String userEmail = null;

        if (session != null) {
            User u = (User) session.getAttribute("currentUser");
            if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
                userEmail = u.getEmail();
            }
        }

        if (userEmail != null) {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                return ThemeCache.charger(conn, userEmail);
            } catch (SQLException e) {
                // ignore
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    private static void ajouterOptions(StringBuilder sb, Set<String> valeurs, String selection) {
        String choix = selection == null ? "" : selection.trim();
        for (String v : valeurs) {
            sb.append("<option value='").append(UIContratHtml.escapeHtml(v)).append("'")
              .append(v.equalsIgnoreCase(choix) ? " selected" : "").append(">")
              .append(UIContratHtml.escapeHtml(v)).append("</option>");
        }
    }

    private static Set<String> valeursDistinctes(List<Contrat> contrats,
                                                 Function<Contrat, String> extracteur,
                                                 Comparator<String> ordre) {
        Set<String> valeurs = new TreeSet<>(ordre);
        if (contrats == null) return valeurs;
        for (Contrat c : contrats) {
            if (c == null) continue;
            String v = extracteur.apply(c);
            if (v != null && !v.trim().isEmpty()) valeurs.add(v.trim());
        }
        return valeurs;
    }

    private static boolean estProjetIdValide(String projetId) {
        if (projetId == null) return false;
        String id = projetId.trim();
        if (id.length() != Constantes.PROJET_ID_LENGTH) return false;
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return Constantes.isValidProjetId(id);
    }

    private static String escapeJs(String s) {
        return s.replace("\\", "\\\\").replace("'", "\\'")
                .replace("\n", "\\n").replace("\r", "\\r");
    }
}