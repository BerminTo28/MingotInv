import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

final class UIContratHtml {

    record Filtres(String search,
                   String exercice,
                   String codeMinistere,
                   String typeContrat,
                   String projetId) {}

    private UIContratHtml() {}

    static String renderPage(String ctx,
                             List<Contrat> contrats,
                             Filtres filtres,
                             String success,
                             String error,
                             Acces acces,
                             ThemeDefined theme) {

        if (theme == null) {
            theme = ThemeDefined.parDefaut();
        }

        StringBuilder sb = new StringBuilder(32768);

        sb.append("<!DOCTYPE html><html lang='fr'><head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<title>Gestion des contrats - DASIP</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>");
        sb.append("<style>").append(UIContratStyles.styles(theme)).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class='page'>");

        List<Contrat> listeContrats = contrats == null ? List.of() : contrats;
        Filtres filtresEffectifs = filtres == null
                ? new Filtres("", "", "", "", "") : filtres;

        int total = (int) listeContrats.stream().filter(Objects::nonNull).count();

        ajouterFiltres(sb, listeContrats, filtresEffectifs);
        ajouterBarreResultats(sb, ctx, acces, total);
        ajouterTableau(sb, ctx, listeContrats, acces, total);

        sb.append("</div>");

        ajouterNotifications(sb, success, error);

        sb.append("<script>").append(script(ctx)).append("</script>");
        sb.append("</body></html>");

        return sb.toString();
    }

    private static void ajouterFiltres(StringBuilder sb,
                                       List<Contrat> contrats,
                                       Filtres f) {

        Set<String> exercices = valeursDistinctes(
                contrats, Contrat::getExerciceBudgetaire, Comparator.reverseOrder());

        Set<String> types = valeursDistinctes(
                contrats, Contrat::getTypeContrat, String.CASE_INSENSITIVE_ORDER);

        // Ne proposer que les identifiants de projet valides.
        // Le filtrage par ministère est aussi appliqué côté navigateur.
        Set<String> projets = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (contrats != null) {
            for (Contrat contrat : contrats) {
                if (contrat == null) continue;
                String projet = safeStr(contrat.getProjetId()).trim();
                if (estProjetIdValide(projet)) projets.add(projet);
            }
        }

        Map<String, String> ministeres = new TreeMap<>(Constantes.SIGLE_DEFINITIONS);

        sb.append("<section class='filter-panel'>");
        sb.append("<form id='filter-form' class='filter-form' autocomplete='off' role='search'>");

        // Recherche
        sb.append("<div class='search-box'>");
        sb.append("<span aria-hidden='true'>🔍</span>");
        sb.append("<input type='search' id='f-search' name='search' class='field' ")
          .append("placeholder='Rechercher : référence, entreprise, objet, projet…   ( / )' ")
          .append("aria-label='Recherche générale' value='")
          .append(escapeHtml(f.search()))
          .append("'>");
        sb.append("</div>");

        // Exercice
        sb.append("<select id='f-exercice' name='exercice' class='field' aria-label='Exercice budgétaire'>");
        sb.append("<option value=''>Tous les exercices</option>");
        ajouterOptions(sb, exercices, f.exercice());
        sb.append("</select>");

        // Ministère / Institution
        sb.append("<select id='f-entite' name='entite' class='field' aria-label='Ministère ou institution'>");
        sb.append("<option value=''>Tous les ministères et institutions</option>");

        for (Map.Entry<String, String> entry : ministeres.entrySet()) {

            String code = entry.getKey();
            String libelle = entry.getValue();

            int idx = libelle.indexOf(" - ");
            String nom = idx >= 0 ? libelle.substring(idx + 3) : libelle;

            String sigle = Constantes.getSigleFromCode(code);

            sb.append("<option value='").append(escapeHtml(code)).append("'")
              .append(code.equals(f.codeMinistere()) ? " selected" : "")
              .append(">")
              .append(escapeHtml(sigle + " - " + nom))
              .append("</option>");
        }

        sb.append("</select>");

        // Type de contrat
        sb.append("<select id='f-type' name='typeContrat' class='field' aria-label='Type de contrat'>");
        sb.append("<option value=''>Tous les types</option>");
        ajouterOptions(sb, types, f.typeContrat());
        sb.append("</select>");

        // Projet
        sb.append("<select id='f-projet' name='projetId' class='field' aria-label='Identifiant du projet'>");
        sb.append("<option value=''>Tous les projets</option>");
        String ministereSelectionne = normaliserCodeMinistere(f.codeMinistere());
        String projetSelectionne = safeStr(f.projetId()).trim();
        for (String projet : projets) {
            String codeProjet = projet.substring(0, 4);
            if (!ministereSelectionne.isEmpty()
                    && !ministereSelectionne.equals(codeProjet)) {
                continue;
            }
            sb.append("<option value='").append(escapeHtml(projet)).append("'")
              .append(projet.equalsIgnoreCase(projetSelectionne) ? " selected" : "")
              .append(">").append(escapeHtml(projet)).append("</option>");
        }
        sb.append("</select>");

        // Réinitialiser
        sb.append("<button type='button' id='btn-reset' class='btn btn-secondary btn-reset' disabled>")
          .append("✕ Réinitialiser")
          .append("</button>");

        sb.append("</form>");
        sb.append("</section>");
    }

    private static void ajouterOptions(StringBuilder sb,
                                       Set<String> valeurs,
                                       String selection) {

        String choix = selection == null ? "" : selection.trim();

        for (String valeur : valeurs) {

            sb.append("<option value='").append(escapeHtml(valeur)).append("'")
              .append(valeur.equalsIgnoreCase(choix) ? " selected" : "")
              .append(">")
              .append(escapeHtml(valeur))
              .append("</option>");
        }
    }

    private static void ajouterBarreResultats(StringBuilder sb,
                                              String ctx,
                                              Acces acces,
                                              int total) {

        sb.append("<div class='results-toolbar'>");

        sb.append("<div class='results-count' aria-live='polite'>");
        sb.append("<strong id='compteur-affiches'>").append(total).append("</strong>")
          .append(" sur <span id='compteur-total'>").append(total).append("</span>")
          .append(" contrat(s)");
        sb.append("</div>");

        sb.append("<div class='results-actions'>");

        sb.append("<a href='").append(ctx)
          .append("/ui-contrats-delivered' class='btn btn-info'>📊 Suivi des exécutions</a>");

        if (acces.hasCreate("contrat")) {
            sb.append("<a href='").append(ctx)
              .append("/ui-form-contrat?action=add' class='btn btn-success'>+ Ajouter un contrat</a>");
        }

        sb.append("</div>");
        sb.append("</div>");
    }

    private static void ajouterTableau(StringBuilder sb,
                                       String ctx,
                                       List<Contrat> contrats,
                                       Acces acces,
                                       int total) {

        sb.append("<div class='table-container'>");
        sb.append("<table>");

        sb.append("<thead><tr>");
        sb.append("<th>Référence</th>");
        sb.append("<th>Exercice</th>");
        sb.append("<th>Ministère / Entité</th>");
        sb.append("<th>Type de contrat</th>");
        sb.append("<th>Entreprise</th>");
        sb.append("<th>Objet</th>");
        sb.append("<th>Montant</th>");
        sb.append("<th>Statut</th>");
        sb.append("<th>Projet ID</th>");
        sb.append("<th>Actions</th>");
        sb.append("</tr></thead>");

        sb.append("<tbody id='contrats-body'>");

        for (Contrat c : contrats) {
            if (c != null) {
                ajouterLigne(sb, ctx, c, acces);
            }
        }

        sb.append("<tr id='ligne-vide'").append(total > 0 ? " hidden" : "").append(">");
        sb.append("<td colspan='10' class='empty-state'>")
          .append("Aucun contrat ne correspond aux critères sélectionnés.")
          .append("</td></tr>");

        sb.append("</tbody>");
        sb.append("</table>");
        sb.append("</div>");
    }

    private static void ajouterLigne(StringBuilder sb,
                                     String ctx,
                                     Contrat c,
                                     Acces acces) {

        String ref = safeStr(c.getReferenceContrat());
        String refEnc = urlEncode(ref);

        String statut = safeStr(c.getStatut());
        String exercice = safeStr(c.getExerciceBudgetaire()).trim();
        String type = safeStr(c.getTypeContrat()).trim();
        String projet = safeStr(c.getProjetId()).trim();
        String entreprise = safeStr(c.getEntreprise());
        String objet = safeStr(c.getObjet());

        String codeMinistere = obtenirCodeMinistere(c);
        String libelleMinistere = resolveLibelleMinistere(c);

        // Texte de recherche : tout ce qui est affiché + champs d'origine
        String recherche = String.join(" ",
                ref,
                entreprise,
                objet,
                projet,
                safeStr(c.getMinistere()),
                safeStr(c.getEntiteId()),
                exercice,
                type,
                libelleMinistere,
                statut);

        sb.append("<tr data-ref='").append(escapeHtml(ref)).append("'")
          .append(" data-search='").append(escapeHtml(recherche)).append("'")
          .append(" data-exercice='").append(escapeHtml(exercice)).append("'")
          .append(" data-entite='").append(escapeHtml(codeMinistere == null ? "" : codeMinistere)).append("'")
          .append(" data-type='").append(escapeHtml(type)).append("'")
          .append(" data-projet='").append(escapeHtml(projet)).append("'")
          .append(">");

        sb.append("<td data-label='Référence' class='cell-ref'>")
          .append(escapeHtml(ref)).append("</td>");

        sb.append("<td data-label='Exercice'>")
          .append(escapeHtml(exercice)).append("</td>");

        sb.append("<td data-label='Ministère' class='cell-trunc' title='")
          .append(escapeHtml(libelleMinistere)).append("'>")
          .append(escapeHtml(libelleMinistere)).append("</td>");

        sb.append("<td data-label='Type'>")
          .append(escapeHtml(type)).append("</td>");

        sb.append("<td data-label='Entreprise' class='cell-trunc' title='")
          .append(escapeHtml(entreprise)).append("'>")
          .append(escapeHtml(entreprise)).append("</td>");

        sb.append("<td data-label='Objet' class='cell-trunc' title='")
          .append(escapeHtml(objet)).append("'>")
          .append(escapeHtml(objet)).append("</td>");

        sb.append("<td data-label='Montant' class='cell-montant'>")
          .append(formatMontant(c.getCoutTotal())).append("</td>");

        sb.append("<td data-label='Statut'>")
          .append("<span class='badge ").append(getBadgeClass(statut)).append("'>")
          .append(escapeHtml(statut)).append("</span></td>");

        sb.append("<td data-label='Projet ID'>")
          .append(escapeHtml(projet)).append("</td>");

        // Actions
        sb.append("<td data-label='Actions' class='actions'>");

        if (acces.hasModify("contrat")) {
            sb.append("<a href='").append(ctx)
              .append("/ui-form-contrat?action=edit&reference=").append(refEnc)
              .append("' class='btn btn-warning btn-sm btn-icon' title='Modifier'>✏️</a>");
        }

        if (acces.hasDelete("contrat")) {
            sb.append("<form method='post' action='").append(ctx)
              .append("/ui-contrats' class='form-suppression'>");
            sb.append("<input type='hidden' name='action' value='delete'>");
            sb.append("<input type='hidden' name='reference' value='")
              .append(escapeHtml(ref)).append("'>");
            sb.append("<button type='submit' class='btn btn-danger btn-sm btn-icon' title='Supprimer'>🗑️</button>");
            sb.append("</form>");
        }

        // Impression : simple lien, sans JavaScript, indépendant du reste de la page
        sb.append("<a href='").append(ctx)
          .append("/impression-contrat?reference=").append(refEnc)
          .append("' target='_blank' rel='opener' ")
          .append("class='btn btn-info btn-sm btn-icon' ")
          .append("title='Imprimer le contrat'>🖨️</a>");

        // PDF : téléchargement direct côté serveur (dépôt dans Downloads)
sb.append("<button type='button' ")
  .append("class='btn btn-success btn-sm btn-icon js-pdf-save' ")
  .append("title='Télécharger en PDF' ")
  .append("data-ref='").append(escapeHtml(ref)).append("'>")
  .append("📄</button>");

        sb.append("</td>");
        sb.append("</tr>");
    }

    // =========================================================
    // NOTIFICATIONS
    // =========================================================

    private static void ajouterNotifications(StringBuilder sb,
                                             String success,
                                             String error) {

        sb.append("<div id='toasts' class='toasts' aria-live='polite'>");

        if (success != null && !success.isBlank()) {
            sb.append("<div class='toast toast-success'><span>✓ ")
              .append(escapeHtml(success))
              .append("</span><button type='button' class='toast-close' aria-label='Fermer'>×</button></div>");
        }

        if (error != null && !error.isBlank()) {
            sb.append("<div class='toast toast-error'><span>✕ ")
              .append(escapeHtml(error))
              .append("</span><button type='button' class='toast-close' aria-label='Fermer'>×</button></div>");
        }

        sb.append("</div>");
    }

    private static String script(String ctx) {
        String safeCtx = escapeJs(safeStr(ctx));

        StringBuilder js = new StringBuilder(8192);
        js.append("(function () {\n");
        js.append("'use strict';\n");
        js.append("const CTX = '").append(safeCtx).append("';\n");

        js.append("""
                const champs = {
                    search: document.getElementById('f-search'),
                    exercice: document.getElementById('f-exercice'),
                    entite: document.getElementById('f-entite'),
                    typeContrat: document.getElementById('f-type'),
                    projetId: document.getElementById('f-projet')
                };

                const corps = document.getElementById('contrats-body');
                const ligneVide = document.getElementById('ligne-vide');
                const compteurAffiches = document.getElementById('compteur-affiches');
                const compteurTotal = document.getElementById('compteur-total');
                const btnReset = document.getElementById('btn-reset');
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
                        recherche: normaliser(tr.dataset.search),
                        exercice: normaliser(tr.dataset.exercice),
                        entite: tr.dataset.entite || '',
                        type: normaliser(tr.dataset.type),
                        projet: normaliser(tr.dataset.projet)
                    };
                });

                function etat() {
                    return {
                        mots: normaliser(champs.search.value).split(' ').filter(Boolean),
                        exercice: normaliser(champs.exercice.value),
                        entite: champs.entite.value,
                        type: normaliser(champs.typeContrat.value),
                        projet: normaliser(champs.projetId.value)
                    };
                }

                function correspond(l, e) {
                    if (e.exercice && l.exercice !== e.exercice) return false;
                    if (e.entite && l.entite !== e.entite) return false;
                    if (e.type && l.type !== e.type) return false;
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
                    } catch (err) { /* ignoré */ }
                }
                    // ---------- Téléchargement PDF avec choix de l'emplacement ----------
corps.addEventListener('click', async function (ev) {
    const bouton = ev.target.closest('.js-pdf-save');
    if (!bouton) return;

    ev.preventDefault();

    const ref = bouton.getAttribute('data-ref');
    if (!ref) return;

    const libelle = bouton.textContent;
    bouton.disabled = true;
    bouton.textContent = '⏳';

    try {
        // 1) Récupérer le PDF depuis le serveur
        const reponse = await fetch(
            CTX + '/telecharger-contrat-pdf?reference=' + encodeURIComponent(ref),
            { credentials: 'same-origin' }
        );

        if (!reponse.ok) {
            throw new Error('HTTP ' + reponse.status);
        }

        const blob = await reponse.blob();

        // 2) Vérifier le support de showSaveFilePicker
        if ('showSaveFilePicker' in window) {
            try {
                const handle = await window.showSaveFilePicker({
                    suggestedName: 'Contrat_' + ref.replace(/[^A-Za-z0-9_-]/g, '_') + '.pdf',
                    types: [{
                        description: 'Fichier PDF',
                        accept: { 'application/pdf': ['.pdf'] }
                    }]
                });

                const writable = await handle.createWritable();
                await writable.write(blob);
                await writable.close();

                toast('PDF enregistré.', 'success');
                return;
            } catch (err) {
                // L'utilisateur a annulé la boîte de dialogue
                if (err.name === 'AbortError') {
                    return;
                }
                // Si l'API échoue (par exemple non prise en charge), passer à la solution de secours
                console.warn('showSaveFilePicker a échoué, utilisation de la solution de secours :', err);
            }
        }

        // 3) Solution de secours : téléchargement <a download> (dans le répertoire par défaut)
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = 'Contrat_' + ref.replace(/[^A-Za-z0-9_-]/g, '_') + '.pdf';
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);

        toast('PDF téléchargé (répertoire par défaut).', 'success');

    } catch (err) {
        toast('Impossible de télécharger le PDF : ' + (err && err.message ? err.message : 'erreur'), 'error');
    } finally {
        bouton.disabled = false;
        bouton.textContent = libelle;
    }
});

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
                }

                function actualiserProjets() {
                    const ministere = String(champs.entite.value || '').trim().toUpperCase();
                    const selectionActuelle = champs.projetId.value;
                    const projets = new Set();

                    lignes.forEach(function (ligne) {
                        const projet = String(ligne.projet || '').trim();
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

                    if (tries.indexOf(selectionActuelle) !== -1) {
                        champs.projetId.value = selectionActuelle;
                    } else {
                        champs.projetId.value = '';
                    }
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

                ['exercice', 'typeContrat', 'projetId'].forEach(function (k) {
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

                corps.addEventListener('submit', function (ev) {
                    const f = ev.target.closest('form.form-suppression');
                    if (!f) return;

                    ev.preventDefault();

                    const tr = f.closest('tr');
                    const ref = tr ? tr.dataset.ref : '';

                    if (!confirm('Supprimer d\\u00e9finitivement le contrat ' + ref + ' ?')) return;

                    tr.classList.add('en-cours');

                    fetch(f.action, {
                        method: 'POST',
                        credentials: 'same-origin',
                        headers: {
                            'X-Requested-With': 'XMLHttpRequest',
                            'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8',
                            'Accept': 'application/json'
                        },
                        body: new URLSearchParams(new FormData(f)).toString()
                    })
                    .then(function (r) { return r.json(); })
                    .then(function (res) {
                        if (res.success) {
                            lignes = lignes.filter(function (l) { return l.el !== tr; });
                            tr.remove();
                            appliquer();
                            toast(res.message, 'success');
                        } else {
                            tr.classList.remove('en-cours');
                            toast(res.message, 'error');
                        }
                    })
                    .catch(function () {
                        tr.classList.remove('en-cours');
                        toast('Suppression impossible. Rechargez la page ou reconnectez-vous.', 'error');
                    });
                });

                actualiserProjets();
                appliquer();
                """);

        js.append("})();\n");
        return js.toString();
    }

    static String obtenirCodeMinistere(Contrat contrat) {
        if (contrat == null) return null;

        String projetId = safeStr(contrat.getProjetId()).trim();
        if (!projetId.isEmpty()) {
            return estProjetIdValide(projetId) ? projetId.substring(0, 4) : null;
        }
        String code = Constantes.resolveMinistereCode(contrat.getEntiteId());
        if (code != null) return code;
        return Constantes.resolveMinistereCode(contrat.getMinistere());
    }

    private static String normaliserCodeMinistere(String valeur) {
        String code = Constantes.resolveMinistereCode(valeur);
        return code == null ? "" : code;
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

    static String resolveLibelleMinistere(Contrat c) {

        if (c == null) {
            return "";
        }

        String codeMinistere = obtenirCodeMinistere(c);

        if (codeMinistere != null) {
            String libelle = Constantes.getDefinitionFromCode(codeMinistere);
            if (libelle != null && !libelle.isBlank()) {
                return libelle;
            }
        }

        // Fallback : valeur brute éventuellement stockée
        if (c.getMinistere() != null && !c.getMinistere().isBlank()) {
            return c.getMinistere();
        }

        return safeStr(c.getEntiteId());
    }

    static String getBadgeClass(String statut) {

        if (statut == null) {
            return "badge-secondary";
        }

        return switch (statut.trim().toLowerCase()) {
            case "en cours" -> "badge-warning";
            case "terminé", "termine" -> "badge-success";
            case "annulé", "annule" -> "badge-danger";
            default -> "badge-secondary";
        };
    }

    private static Set<String> valeursDistinctes(List<Contrat> contrats,
                                                 Function<Contrat, String> extracteur,
                                                 Comparator<String> ordre) {

        Set<String> valeurs = new TreeSet<>(ordre);

        if (contrats == null) return valeurs;
        for (Contrat contrat : contrats) {

            if (contrat == null) {
                continue;
            }

            String valeur = extracteur.apply(contrat);

            if (valeur != null && !valeur.trim().isEmpty()) {
                valeurs.add(valeur.trim());
            }
        }

        return valeurs;
    }

    static String formatMontant(long montant) {
        if (montant == 0) {
            return "0";
        }
        return String.format("%,d", montant) + " Gdes";
    }

    static String safeStr(String s) {
        return s == null ? "" : s;
    }

    static String escapeHtml(String s) {

        if (s == null) {
            return "";
        }

        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String escapeJs(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    static String urlEncode(String s) {

        if (s == null) {
            return "";
        }

        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}