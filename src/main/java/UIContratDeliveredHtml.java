import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

final class UIContratDeliveredHtml {

    record Filtres(String search,
                   String exercice,
                   String codeMinistere,
                   String typeContrat,
                   String statut,
                   String projetId) {}

    private UIContratDeliveredHtml() {}

    static String renderPage(String ctx,
                             List<Contrat> contrats,
                             Filtres filtres,
                             ThemeDefined theme) {

        if (theme == null) {
            theme = ThemeDefined.parDefaut();
        }

        StringBuilder sb = new StringBuilder(65536);

        sb.append("<!DOCTYPE html><html lang='fr'><head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<title>Dashboard Analytique des Contrats - DASIP</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap' rel='stylesheet'>");
        sb.append("<style>").append(UIContratDeliveredStyles.styles(theme)).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class='fullscreen-dashboard'>");

        ajouterHeader(sb, ctx);
        ajouterFiltres(sb, ctx, contrats, filtres);
        ajouterKpiStrip(sb);
        ajouterGrillesGraphiques(sb);

        sb.append("</div>");

        // Injection des données brutes en JSON pour réactivité immédiate côté client
        sb.append("<script id='contrats-data' type='application/json'>")
          .append(serialiserContratsJson(contrats))
          .append("</script>");

        sb.append("<script>").append(script()).append("</script>");
        sb.append("</body></html>");

        return sb.toString();
    }

    // =========================================================
    // SECTIONS HTML
    // =========================================================

    private static void ajouterHeader(StringBuilder sb, String ctx) {
        sb.append("<header class='dash-header'>");
        sb.append("<div class='header-left'>");
        sb.append("<span class='eyebrow'>DASIP • ANALYTIQUE & PERFORMANCE EN TEMPS RÉEL</span>");
        sb.append("<h1>Dashboard Graphique d'Exécution des Contrats</h1>");
        sb.append("</div>");
        sb.append("<div class='header-right'>");
        sb.append("<a href='").append(escapeHtml(safeStr(ctx))).append("/ui-contrats' class='btn btn-secondary'>← Gestion des contrats</a>");
        sb.append("<a href='").append(escapeHtml(safeStr(ctx))).append("/dashboard' class='btn btn-primary'>Accueil</a>");
        sb.append("</div>");
        sb.append("</header>");
    }

 private static void ajouterFiltres(
        StringBuilder sb,
        String ctx,
        List<Contrat> contrats,
        Filtres f) {

    if (f == null) {
        f = new Filtres("", "", "", "", "", "");
    }

    String ministereSelectionne = normaliserCodeMinistere(f.codeMinistere());

    Set<String> exercices = valeursDistinctes(
            contrats,
            Contrat::getExerciceBudgetaire,
            Comparator.reverseOrder()
    );

    Set<String> types = valeursDistinctes(
            contrats,
            Contrat::getTypeContrat,
            String.CASE_INSENSITIVE_ORDER
    );

    // Projets correspondant uniquement au ministère sélectionné.
    Set<String> projets = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    if (contrats != null) {
        for (Contrat c : contrats) {
            if (c == null) {
                continue;
            }

            String codeMinContrat = obtenirCodeMinistere(c);
            String projetId = safeStr(c.getProjetId()).trim();

            boolean memeMinistere = ministereSelectionne.isEmpty()
                    || (codeMinContrat != null
                    && codeMinContrat.equalsIgnoreCase(ministereSelectionne));

            if (memeMinistere && !projetId.isEmpty()) {
                projets.add(projetId);
            }
        }
    }

    Map<String, String> ministeres =
            new TreeMap<>(Constantes.SIGLE_DEFINITIONS);

    sb.append("<section class='filter-bar'>");
    sb.append("<form id='filter-form' method='get' action='")
      .append(escapeHtml(ctx))
      .append("/ui-contrats-delivered' class='filter-row' autocomplete='off' role='search'>");

    // 1. Recherche instantanée
    sb.append("<div class='f-field f-search'>");
    sb.append("<label for='f-search'>Recherche <small>( / )</small></label>");
    sb.append("<input type='search' id='f-search' name='search' class='field' ")
      .append("placeholder='Réf., entreprise, objet, projet...' value='")
      .append(escapeHtml(safeStr(f.search()))).append("'>");
    sb.append("</div>");

    // 2. Exercice
    sb.append("<div class='f-field'>");
    sb.append("<label for='f-exercice'>Exercice</label>");
    sb.append("<select id='f-exercice' name='exercice' class='field'>");
    sb.append("<option value=''>Tous</option>");
    ajouterOptions(sb, exercices, f.exercice());
    sb.append("</select>");
    sb.append("</div>");

    // 3. Ministère / Institution
    sb.append("<div class='f-field f-entite'>");
    sb.append("<label for='f-entite'>Ministère / Institution</label>");
    sb.append("<select id='f-entite' name='entite' class='field'>");
    sb.append("<option value=''>Toutes les institutions</option>");

    for (Map.Entry<String, String> entry : ministeres.entrySet()) {
        String code = entry.getKey();
        String libelle = entry.getValue();

        int idx = libelle.indexOf(" - ");
        String nom = idx >= 0 ? libelle.substring(idx + 3) : libelle;
        String sigle = Constantes.getSigleFromCode(code);

        sb.append("<option value='")
          .append(escapeHtml(code))
          .append("'")
          .append(code.equalsIgnoreCase(ministereSelectionne) ? " selected" : "")
          .append(">")
          .append(escapeHtml(sigle + " - " + nom))
          .append("</option>");
    }

    sb.append("</select>");
    sb.append("</div>");

    // 4. Type de contrat
    sb.append("<div class='f-field'>");
    sb.append("<label for='f-type'>Type de contrat</label>");
    sb.append("<select id='f-type' name='typeContrat' class='field'>");
    sb.append("<option value=''>Tous les types</option>");
    ajouterOptions(sb, types, f.typeContrat());
    sb.append("</select>");
    sb.append("</div>");

    // 5. Projet : uniquement les projets du ministère sélectionné
    sb.append("<div class='f-field'>");
    sb.append("<label for='f-projet'>Projet</label>");
    sb.append("<select id='f-projet' name='projetId' class='field'>");
    sb.append("<option value=''>Tous les projets</option>");
    ajouterOptions(sb, projets, f.projetId());
    sb.append("</select>");
    sb.append("</div>");

    // 6. Statut
    sb.append("<div class='f-field'>");
    sb.append("<label for='f-statut'>Statut</label>");
    sb.append("<select id='f-statut' name='statut' class='field'>");
    sb.append("<option value=''>Tous</option>");

    for (String statut : new String[]{
            "En cours", "Terminé", "Brouillon", "Annulé"
    }) {
        String selection = statut.equalsIgnoreCase(safeStr(f.statut()))
                ? " selected"
                : "";

        sb.append("<option value='")
          .append(escapeHtml(statut))
          .append("'")
          .append(selection)
          .append(">")
          .append(escapeHtml(statut))
          .append("</option>");
    }

    sb.append("</select>");
    sb.append("</div>");

    // Réinitialisation
    sb.append("<div class='f-actions'>");
    sb.append("<button type='button' id='btn-reset' class='btn btn-secondary' disabled>")
      .append("✕ Réinitialiser")
      .append("</button>");
    sb.append("</div>");

    sb.append("</form>");
    sb.append("</section>");
}
    private static void ajouterKpiStrip(StringBuilder sb) {
        sb.append("<section class='kpi-strip'>");

        sb.append("<div class='kpi-box kpi-primary'>")
          .append("<div class='kpi-title'>Volume Contrats</div>")
          .append("<div class='kpi-val' id='kpi-volume'>0</div>")
          .append("<div class='kpi-foot' id='kpi-volume-sub'>0 terminés • 0 en cours</div>")
          .append("</div>");

        sb.append("<div class='kpi-box kpi-info'>")
          .append("<div class='kpi-title'>Budget Engagé</div>")
          .append("<div class='kpi-val' id='kpi-engage'>0 Gdes</div>")
          .append("<div class='kpi-foot' id='kpi-engage-sub'>Acomptes : 0 Gdes</div>")
          .append("</div>");

        sb.append("<div class='kpi-box kpi-success'>")
          .append("<div class='kpi-title'>Total Décaissé</div>")
          .append("<div class='kpi-val' id='kpi-decaisse'>0 Gdes</div>")
          .append("<div class='kpi-foot' id='kpi-decaisse-sub'>0.0% du budget engagé</div>")
          .append("</div>");

        sb.append("<div class='kpi-box kpi-warning'>")
          .append("<div class='kpi-title'>Solde à Décaisser</div>")
          .append("<div class='kpi-val' id='kpi-solde'>0 Gdes</div>")
          .append("<div class='kpi-foot' id='kpi-solde-sub'>Exécution moy. : 0.0%</div>")
          .append("</div>");

        sb.append("<div class='kpi-box kpi-success' id='kpi-alertes-box'>")
          .append("<div class='kpi-title'>Alertes Échéances</div>")
          .append("<div class='kpi-val' id='kpi-alertes'>0 retard(s)</div>")
          .append("<div class='kpi-foot' id='kpi-alertes-sub'>0 tranche(s) validée(s)</div>")
          .append("</div>");

        sb.append("</section>");
    }

  
private static void ajouterGrillesGraphiques(StringBuilder sb) {

    // =====================================================
    // RANGÉE 1 : ABSORPTION + STATUTS
    // =====================================================

    sb.append("<section class='charts-row-2'>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Absorption Budgétaire</h2>")
      .append("<span>Décaissé vs Solde restant</span>")
      .append("</div>")
      .append("<div class='chart-body donut-layout' id='chart-absorption'></div>")
      .append("</article>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Portefeuille par Statut</h2>")
      .append("<span id='subtitle-statut'>Distribution</span>")
      .append("</div>")
      .append("<div class='chart-body donut-layout' id='chart-statuts'></div>")
      .append("</article>");

    sb.append("</section>");

    // =====================================================
    // RANGÉE 2 : CONFORMITÉ + COMPARATIF FINANCIER
    // =====================================================

    sb.append("<section class='charts-row-2'>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Conformité des Tranches & Taux</h2>")
      .append("<span>Suivi contractuel</span>")
      .append("</div>")
      .append("<div class='chart-body donut-layout' id='chart-conformite'></div>")
      .append("</article>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Comparatif Financier par Ministère (Engagé vs Décaissé)</h2>")
      .append("<div class='inline-legend'>")
      .append("<span><i class='swatch sw-primary'></i> Engagé</span>")
      .append("<span><i class='swatch sw-success'></i> Décaissé</span>")
      .append("</div>")
      .append("</div>")
      .append("<div class='chart-body' id='chart-ministeres-fin'></div>")
      .append("</article>");

    sb.append("</section>");

    // =====================================================
    // RANGÉE 3 : EXÉCUTION + TYPES DE CONTRAT
    // =====================================================

    sb.append("<section class='charts-row-2'>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Taux d'Exécution Moyen par Institution (%)</h2>")
      .append("<span>Progression moyenne pondérée</span>")
      .append("</div>")
      .append("<div class='chart-body' id='chart-ministeres-exec'></div>")
      .append("</article>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Volume Financier par Type de Contrat</h2>")
      .append("<span>Part du budget total</span>")
      .append("</div>")
      .append("<div class='chart-body' id='chart-types'></div>")
      .append("</article>");

    sb.append("</section>");

    // =====================================================
    // RANGÉE 4 : EXERCICES + RADAR DES ÉCHÉANCES
    // =====================================================

    sb.append("<section class='charts-row-2'>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Dynamique par Exercice Budgétaire</h2>")
      .append("<span>Engagements & décaissements annuels</span>")
      .append("</div>")
      .append("<div class='chart-body' id='chart-exercices'></div>")
      .append("</article>");

    sb.append("<article class='chart-card'>")
      .append("<div class='chart-head'>")
      .append("<h2>Radar Visuel des Échéances (≤ 60 jours)</h2>")
      .append("<span>Proximité temporelle</span>")
      .append("</div>")
      .append("<div class='chart-body' id='chart-radar'></div>")
      .append("</article>");

    sb.append("</section>");
}

    private static String serialiserContratsJson(List<Contrat> contrats) {
        StringBuilder json = new StringBuilder(32768);
        LocalDate aujourdhui = LocalDate.now();
        json.append("[");

        boolean first = true;
        if (contrats != null) for (Contrat c : contrats) {
            if (c == null) continue;
            if (!first) json.append(",");
            first = false;

            String codeMin = obtenirCodeMinistere(c);
            String sigleMin = (codeMin != null)
                    ? Constantes.getSigleFromCode(codeMin)
                    : (safeStr(c.getMinistere()).isEmpty() ? "N/D" : c.getMinistere().trim());

            String typeBrut = safeStr(c.getTypeContrat()).trim();
            String typeLib = typeBrut.isEmpty() ? "Autres" : formaterLibelleType(typeBrut);

            String recherche = String.join(" ",
                    safeStr(c.getReferenceContrat()),
                    safeStr(c.getEntreprise()),
                    safeStr(c.getObjet()),
                    safeStr(c.getProjetId()),
                    sigleMin,
                    safeStr(c.getMinistere()),
                    safeStr(c.getExerciceBudgetaire()),
                    typeLib,
                    safeStr(c.getStatut())
            );

            json.append("{")
                .append("\"ref\":\"").append(escapeJson(safeStr(c.getReferenceContrat()))).append("\",")
                .append("\"search\":\"").append(escapeJson(recherche)).append("\",")
                .append("\"exercice\":\"").append(escapeJson(safeStr(c.getExerciceBudgetaire()).trim())).append("\",")
                .append("\"codeMin\":\"").append(escapeJson(codeMin == null ? "" : codeMin)).append("\",")
                .append("\"sigleMin\":\"").append(escapeJson(sigleMin)).append("\",")
                .append("\"type\":\"").append(escapeJson(typeBrut)).append("\",")
                .append("\"typeLib\":\"").append(escapeJson(typeLib)).append("\",")
                .append("\"statut\":\"").append(escapeJson(safeStr(c.getStatut()).trim())).append("\",")
                .append("\"projet\":\"").append(escapeJson(safeStr(c.getProjetId()).trim())).append("\",")
                .append("\"cout\":").append(c.getCoutTotal()).append(",")
                .append("\"decaisse\":").append(c.getDecaissementAnterieur()).append(",")
                .append("\"acompte\":").append(c.getMontantAcompte()).append(",")
                .append("\"exec\":").append(String.format(Locale.US, "%.2f", calculerExecutionReelle(c))).append(",");

            // Tranches
            json.append("\"tranches\":[");
            if (c.getTranches() != null) {
                boolean fT = true;
                for (ContratTranche t : c.getTranches()) {
                    if (t == null) continue;
                    if (!fT) json.append(",");
                    fT = false;
                    Long jours = t.getDateEcheance() != null
                            ? ChronoUnit.DAYS.between(aujourdhui, t.getDateEcheance())
                            : null;
                    String desc = safeStr(t.getDescription()).isEmpty()
                            ? t.getPourcentage() + "% du contrat"
                            : t.getDescription();
                    json.append("{")
                        .append("\"num\":").append(t.getNumero()).append(",")
                        .append("\"validee\":").append(t.isValidee()).append(",")
                        .append("\"montant\":").append(t.getMontant()).append(",")
                        .append("\"desc\":\"").append(escapeJson(desc)).append("\",")
                        .append("\"jours\":").append(jours == null ? "null" : jours)
                        .append("}");
                }
            }
            json.append("],");

            // Taux / Garanties
            json.append("\"taux\":[");
            if (c.getTauxEcheances() != null) {
                boolean fTx = true;
                for (ContratTauxEcheance tx : c.getTauxEcheances()) {
                    if (tx == null) continue;
                    if (!fTx) json.append(",");
                    fTx = false;
                    Long jours = tx.getDateEcheance() != null
                            ? ChronoUnit.DAYS.between(aujourdhui, tx.getDateEcheance())
                            : null;
                    json.append("{")
                        .append("\"verifie\":").append(tx.isVerifie()).append(",")
                        .append("\"montant\":").append(tx.getMontant()).append(",")
                        .append("\"libelle\":\"").append(escapeJson(safeStr(tx.getLibelle()))).append("\",")
                        .append("\"jours\":").append(jours == null ? "null" : jours)
                        .append("}");
                }
            }
            json.append("]}");
        }

        json.append("]");
        return json.toString();
    }

    // =========================================================
    // MOTEUR JAVASCRIPT HYPER-RÉACTIF (FILTRAGE + SVG TEMPS RÉEL)
    // =========================================================

    private static String script() {
        return """
            (function () {
                'use strict';

                const rawJson = document.getElementById('contrats-data').textContent;
                const DATA = JSON.parse(rawJson || '[]');

                const champs = {
                    search:      document.getElementById('f-search'),
                    exercice:    document.getElementById('f-exercice'),
                    entite:      document.getElementById('f-entite'),
                    typeContrat: document.getElementById('f-type'),
                    statut:      document.getElementById('f-statut'),
                    projetId:    document.getElementById('f-projet')
                };

                const btnReset = document.getElementById('btn-reset');
                const formulaire = document.getElementById('filter-form');


function actualiserListeProjets() {
    const ministere = String(champs.entite.value || '').trim().toUpperCase();
    const projetActuel = champs.projetId.value;

    const projets = new Set();

    DATA.forEach(c => {
        const projet = String(c.projet || '').trim();
        // Le code ministère provient toujours des quatre premiers chiffres
        // de l'identifiant projet, jamais du libellé libre du contrat.
        const codeMin = /^\\d{11}$/.test(projet) ? projet.substring(0, 4) : '';

        if (!projet || !/^\\d{11}$/.test(projet)) return;

        // Si aucun ministère n'est choisi, tous les projets sont proposés.
        // Sinon, seuls les projets de ce ministère sont proposés.
        if (!ministere || codeMin.toUpperCase() === ministere) {
            projets.add(projet);
        }
    });

    const listeTriee = Array.from(projets)
        .sort((a, b) => a.localeCompare(b, 'fr', {
            sensitivity: 'base',
            numeric: true
        }));

    champs.projetId.innerHTML =
        '<option value="">Tous les projets</option>';

    listeTriee.forEach(projet => {
        const option = document.createElement('option');
        option.value = projet;
        option.textContent = projet;
        champs.projetId.appendChild(option);
    });

    // Conserver le projet sélectionné s'il appartient toujours
    // au ministère choisi.
    if (projets.has(projetActuel)) {
        champs.projetId.value = projetActuel;
    } else {
        champs.projetId.value = '';
    }
}

                function normaliser(v) {
                    return String(v || '')
                        .toLowerCase()
                        .normalize('NFD')
                        .replace(/[\\u0300-\\u036f]/g, '')
                        .trim();
                }

                // Pré-indexation ultra-rapide en mémoire
                const INDEX = DATA.map(c => ({
                    raw: c,
                    searchNorm:   normaliser(c.search),
                    exerciceNorm: normaliser(c.exercice),
                    codeMin:      /^\\d{11}$/.test(String(c.projet || '').trim())
                                      ? String(c.projet).trim().substring(0, 4) : '',
                    typeNorm:     normaliser(c.type),
                    statutNorm:   normaliser(c.statut),
                    projetNorm:   normaliser(c.projet)
                }));

                function esc(s) {
                    return String(s || '')
                        .replace(/&/g, '&amp;')
                        .replace(/</g, '&lt;')
                        .replace(/>/g, '&gt;')
                        .replace(/"/g, '&quot;');
                }

                function fmtMontant(m) {
                    if (!m) return '0 Gdes';
                    return Math.round(m).toLocaleString('en-US') + ' Gdes';
                }

                function fmtCompact(m) {
                    if (m >= 1e9) return (m / 1e9).toFixed(2) + ' Md Gdes';
                    if (m >= 1e6) return (m / 1e6).toFixed(2) + ' M Gdes';
                    return fmtMontant(m);
                }

                function fmtCourt(m) {
                    if (m >= 1e9) return (m / 1e9).toFixed(1) + 'Md';
                    if (m >= 1e6) return (m / 1e6).toFixed(1) + 'M';
                    if (m >= 1e3) return Math.round(m / 1e3) + 'k';
                    return String(Math.round(m));
                }

                function tronquer(s, max) {
                    s = String(s || '');
                    return s.length <= max ? s : s.slice(0, max - 1) + '…';
                }

                function majUrl() {
                    const p = new URLSearchParams();
                    Object.keys(champs).forEach(k => {
                        const v = champs[k].value.trim();
                        if (v) p.set(k, v);
                    });
                    const qs = p.toString();
                    try {
                        history.replaceState(null, '', location.pathname + (qs ? '?' + qs : ''));
                    } catch (e) {}
                }

                function etatFiltres() {
                    return {
                        mots:     normaliser(champs.search.value).split(/\\s+/).filter(Boolean),
                        exercice: normaliser(champs.exercice.value),
                        entite:   champs.entite.value.trim(),
                        type:     normaliser(champs.typeContrat.value),
                        statut:   normaliser(champs.statut.value),
                        projet:   normaliser(champs.projetId.value)
                    };
                }

                function matchContrat(item, f) {
                    if (f.exercice && item.exerciceNorm !== f.exercice) return false;
                    if (f.entite   && String(item.codeMin).toUpperCase() !== String(f.entite).trim().toUpperCase()) return false;
                    if (f.type     && item.typeNorm !== f.type) return false;
                    if (f.statut   && item.statutNorm !== f.statut) return false;
                    if (f.projet   && item.projetNorm !== f.projet) return false;
                    for (let i = 0; i < f.mots.length; i++) {
                        if (item.searchNorm.indexOf(f.mots[i]) === -1) return false;
                    }
                    return true;
                }

                function renderDonut(pct, mainTxt, subTxt, colorActive) {
                    const p = Math.max(0, Math.min(100, pct));
                    const r = 54;
                    const circ = 2 * Math.PI * r;
                    const offset = circ * (1 - p / 100);
                    return `
                        <div class="svg-donut-wrap">
                            <svg viewBox="0 0 140 140" class="donut-svg">
                                <circle cx="70" cy="70" r="${r}" fill="none" stroke="var(--color-surface-alt)" stroke-width="14"/>
                                <circle cx="70" cy="70" r="${r}" fill="none" stroke="${colorActive}" stroke-width="14"
                                        stroke-dasharray="${circ.toFixed(2)}" stroke-dashoffset="${offset.toFixed(2)}"
                                        stroke-linecap="round" transform="rotate(-90 70 70)"/>
                                <text x="70" y="68" text-anchor="middle" class="donut-main-txt">${esc(mainTxt)}</text>
                                <text x="70" y="86" text-anchor="middle" class="donut-sub-txt">${esc(subTxt)}</text>
                            </svg>
                        </div>`;
                }

                function renderMultiDonut(termines, enCours, brouillons, annules, total) {
                    const r = 54;
                    const circ = 2 * Math.PI * r;
                    let segments = '';
                    if (total > 0) {
                        const vals = [termines, enCours, brouillons, annules];
                        const cols = ['var(--color-success)', 'var(--color-warning)', 'var(--color-info)', 'var(--color-error)'];
                        let cumul = 0;
                        vals.forEach((v, i) => {
                            if (v <= 0) return;
                            const part = v / total;
                            const len = part * circ;
                            const rot = -90 + cumul * 360;
                            segments += `<circle cx="70" cy="70" r="${r}" fill="none" stroke="${cols[i]}" stroke-width="14"
                                stroke-dasharray="${len.toFixed(2)} ${circ.toFixed(2)}" transform="rotate(${rot.toFixed(2)} 70 70)"/>`;
                            cumul += part;
                        });
                    }
                    return `
                        <div class="svg-donut-wrap">
                            <svg viewBox="0 0 140 140" class="donut-svg">
                                <circle cx="70" cy="70" r="${r}" fill="none" stroke="var(--color-surface-alt)" stroke-width="14"/>
                                ${segments}
                                <text x="70" y="68" text-anchor="middle" class="donut-main-txt">${total}</text>
                                <text x="70" y="86" text-anchor="middle" class="donut-sub-txt">Contrats</text>
                            </svg>
                        </div>`;
                }

                function recalculerEtAfficher() {
                    const f = etatFiltres();

                    // Surbrillance active des champs filtrés
                    let actifs = 0;
                    Object.keys(champs).forEach(k => {
                        const isActif = champs[k].value.trim() !== '';
                        champs[k].classList.toggle('is-active', isActif);
                        if (isActif) actifs++;
                    });
                    btnReset.disabled = actifs === 0;
                    majUrl();

                    let nbContrats = 0;
                    let totalCout = 0, totalDec = 0, totalAcompte = 0, sumExec = 0;
                    let nbEnCours = 0, nbTermines = 0, nbBrouillons = 0, nbAnnules = 0;
                    let trVal = 0, trAtt = 0, trRet = 0;
                    let txVer = 0, txRet = 0;

                    const mapMin = new Map();
                    const mapType = new Map();
                    const mapEx = new Map();
                    const echeances = [];

                    for (let i = 0; i < INDEX.length; i++) {
                        const item = INDEX[i];
                        if (!matchContrat(item, f)) continue;

                        const c = item.raw;
                        nbContrats++;
                        totalCout += c.cout;
                        totalDec += c.decaisse;
                        totalAcompte += c.acompte;
                        sumExec += c.exec;

                        const st = item.statutNorm;
                        if (st === 'en cours') nbEnCours++;
                        else if (st === 'termine' || st === 'terminé') nbTermines++;
                        else if (st === 'annule' || st === 'annulé') nbAnnules++;
                        else nbBrouillons++;

                        // Ministère
                        const cleMin = c.codeMin || 'AUTRE';
                        if (!mapMin.has(cleMin)) {
                            mapMin.set(cleMin, { libelle: c.sigleMin || 'N/D', nb: 0, cout: 0, dec: 0, sumExec: 0 });
                        }
                        const gM = mapMin.get(cleMin);
                        gM.nb++; gM.cout += c.cout; gM.dec += c.decaisse; gM.sumExec += c.exec;

                        // Type
                        const cleT = c.type || 'AUTRE';
                        if (!mapType.has(cleT)) {
                            mapType.set(cleT, { libelle: c.typeLib || 'Autres', nb: 0, cout: 0 });
                        }
                        const gT = mapType.get(cleT);
                        gT.nb++; gT.cout += c.cout;

                        // Exercice
                        const cleE = c.exercice || 'Non défini';
                        if (!mapEx.has(cleE)) {
                            mapEx.set(cleE, { libelle: cleE, cout: 0, dec: 0 });
                        }
                        const gE = mapEx.get(cleE);
                        gE.cout += c.cout; gE.dec += c.decaisse;

                        // Tranches
                        (c.tranches || []).forEach(t => {
                            if (t.validee) {
                                trVal++;
                            } else if (t.jours !== null) {
                                if (t.jours < 0) trRet++; else trAtt++;
                                if (t.jours <= 60) {
                                    echeances.push({
                                        ref: c.ref, cat: 'Tranche #' + t.num,
                                        lib: t.desc, montant: t.montant, jours: t.jours
                                    });
                                }
                            } else {
                                trAtt++;
                            }
                        });

                        // Taux / Garanties
                        (c.taux || []).forEach(tx => {
                            if (tx.verifie) {
                                txVer++;
                            } else if (tx.jours !== null) {
                                if (tx.jours < 0) txRet++;
                                if (tx.jours <= 60) {
                                    echeances.push({
                                        ref: c.ref, cat: 'Garantie / Taux',
                                        lib: tx.libelle, montant: tx.montant, jours: tx.jours
                                    });
                                }
                            }
                        });
                    }

                    echeances.sort((a, b) => a.jours - b.jours);

                    const solde = Math.max(0, totalCout - totalDec);
                    const tauxExecMoyen = nbContrats > 0 ? sumExec / nbContrats : 0;
                    const tauxAbs = totalCout > 0 ? (totalDec / totalCout) * 100 : 0;
                    const totalRetards = trRet + txRet;

                    // Mise à jour KPI
                    document.getElementById('kpi-volume').textContent = nbContrats;
                    document.getElementById('kpi-volume-sub').textContent = `${nbTermines} terminés • ${nbEnCours} en cours`;
                    document.getElementById('kpi-engage').textContent = fmtCompact(totalCout);
                    document.getElementById('kpi-engage-sub').textContent = `Acomptes : ${fmtCompact(totalAcompte)}`;
                    document.getElementById('kpi-decaisse').textContent = fmtCompact(totalDec);
                    document.getElementById('kpi-decaisse-sub').textContent = `${tauxAbs.toFixed(1)}% du budget engagé`;
                    document.getElementById('kpi-solde').textContent = fmtCompact(solde);
                    document.getElementById('kpi-solde-sub').textContent = `Exécution moy. : ${tauxExecMoyen.toFixed(1)}%`;
                    document.getElementById('kpi-alertes').textContent = `${totalRetards} retard(s)`;
                    document.getElementById('kpi-alertes-sub').textContent = `${trVal} tranche(s) validée(s)`;

                    const alertBox = document.getElementById('kpi-alertes-box');
                    alertBox.className = 'kpi-box ' + (totalRetards > 0 ? 'kpi-danger' : 'kpi-success');

                    // Graphique 1 : Absorption
                    document.getElementById('chart-absorption').innerHTML =
                        renderDonut(tauxAbs, tauxAbs.toFixed(1) + '%', 'Décaissé', 'var(--color-success)') +
                        `<div class="donut-legend">
                            <div class="leg-row"><span class="swatch sw-success"></span><span>Décaissé</span><strong>${fmtCompact(totalDec)}</strong></div>
                            <div class="leg-row"><span class="swatch sw-muted"></span><span>Solde restant</span><strong>${fmtCompact(solde)}</strong></div>
                            <div class="leg-row"><span class="swatch sw-primary"></span><span>Engagé total</span><strong>${fmtCompact(totalCout)}</strong></div>
                        </div>`;

                    // Graphique 2 : Statuts
                    document.getElementById('subtitle-statut').textContent = `Distribution des ${nbContrats} contrat(s)`;
                    document.getElementById('chart-statuts').innerHTML =
                        renderMultiDonut(nbTermines, nbEnCours, nbBrouillons, nbAnnules, nbContrats) +
                        `<div class="donut-legend">
                            <div class="leg-row"><span class="swatch sw-success"></span><span>Terminés</span><strong>${nbTermines}</strong></div>
                            <div class="leg-row"><span class="swatch sw-warning"></span><span>En cours</span><strong>${nbEnCours}</strong></div>
                            <div class="leg-row"><span class="swatch sw-info"></span><span>Brouillons</span><strong>${nbBrouillons}</strong></div>
                            <div class="leg-row"><span class="swatch sw-danger"></span><span>Annulés</span><strong>${nbAnnules}</strong></div>
                        </div>`;

                    // Graphique 3 : Conformité
                    document.getElementById('chart-conformite').innerHTML =
                        renderDonut(tauxExecMoyen, tauxExecMoyen.toFixed(1) + '%', 'Exécution moy.', 'var(--color-primary)') +
                        `<div class="donut-legend">
                            <div class="leg-row"><span class="swatch sw-success"></span><span>Tranches validées</span><strong>${trVal}</strong></div>
                            <div class="leg-row"><span class="swatch sw-warning"></span><span>Tranches en attente</span><strong>${trAtt}</strong></div>
                            <div class="leg-row"><span class="swatch sw-danger"></span><span>Échéances en retard</span><strong>${totalRetards}</strong></div>
                            <div class="leg-row"><span class="swatch sw-info"></span><span>Garanties vérifiées</span><strong>${txVer}</strong></div>
                        </div>`;

                    // Graphique 4 : Histogramme Ministères
                    const listMin = Array.from(mapMin.values()).sort((a, b) => b.cout - a.cout);
                    const elMinFin = document.getElementById('chart-ministeres-fin');
                    if (listMin.length === 0) {
                        elMinFin.innerHTML = `<div class="chart-empty">Aucune donnée disponible pour ce graphique.</div>`;
                    } else {
                        const top = listMin.slice(0, 8);
                        const maxVal = Math.max(1, ...top.map(g => g.cout));
                        const w = 640, h = 250, pL = 55, pB = 38, pT = 18;
                        const plotH = h - pT - pB, plotW = w - pL - 20;
                        const groupW = plotW / top.length;
                        const barW = Math.max(12, Math.min(26, Math.floor((groupW - 18) / 2)));
                        let svg = `<svg viewBox="0 0 ${w} ${h}" class="responsive-svg">`;
                        for (let i = 0; i <= 4; i++) {
                            const y = pT + Math.round((plotH * i) / 4);
                            const tick = maxVal - (maxVal * i) / 4;
                            svg += `<line x1="${pL}" y1="${y}" x2="${w - 15}" y2="${y}" class="grid-line"/>`;
                            svg += `<text x="${pL - 6}" y="${y + 4}" text-anchor="end" class="axis-lbl">${esc(fmtCourt(tick))}</text>`;
                        }
                        top.forEach((g, i) => {
                            const cx = Math.round(pL + i * groupW + groupW / 2);
                            const hE = Math.round((g.cout / maxVal) * plotH);
                            const hD = Math.round((g.dec / maxVal) * plotH);
                            svg += `<rect x="${cx - barW - 2}" y="${pT + plotH - hE}" width="${barW}" height="${Math.max(2, hE)}" rx="4" fill="var(--color-primary)"><title>${esc(g.libelle)} - Engagé : ${fmtMontant(g.cout)}</title></rect>`;
                            svg += `<rect x="${cx + 2}" y="${pT + plotH - hD}" width="${barW}" height="${Math.max(2, hD)}" rx="4" fill="var(--color-success)"><title>${esc(g.libelle)} - Décaissé : ${fmtMontant(g.dec)}</title></rect>`;
                            svg += `<text x="${cx}" y="${h - 12}" text-anchor="middle" class="axis-lbl-bold">${esc(tronquer(g.libelle, 10))}</text>`;
                        });
                        svg += `</svg>`;
                        elMinFin.innerHTML = svg;
                    }

                    // Graphique 5 : Barres Exécution Ministères
                    const elMinExec = document.getElementById('chart-ministeres-exec');
                    if (listMin.length === 0) {
                        elMinExec.innerHTML = `<div class="chart-empty">Aucune donnée d'exécution disponible.</div>`;
                    } else {
                        const sortedExec = [...listMin].sort((a, b) => (b.sumExec / b.nb) - (a.sumExec / a.nb));
                        elMinExec.innerHTML = `<div class="hbar-list">` + sortedExec.map(g => {
                            const taux = Math.min(100, Math.max(0, g.sumExec / g.nb));
                            const pct = Math.round(taux);
                            const cls = pct >= 80 ? 'fill-success' : (pct >= 40 ? 'fill-primary' : 'fill-warning');
                            return `<div class="hbar-item">
                                <div class="hbar-meta"><strong>${esc(g.libelle)} <small>(${g.nb})</small></strong><span>${taux.toFixed(1)}%</span></div>
                                <div class="hbar-track"><div class="hbar-fill ${cls}" style="width:${pct}%"></div></div>
                            </div>`;
                        }).join('') + `</div>`;
                    }

                    // Graphique 6 : Types de contrat
                    const listTypes = Array.from(mapType.values()).sort((a, b) => b.cout - a.cout);
                    const elTypes = document.getElementById('chart-types');
                    if (listTypes.length === 0) {
                        elTypes.innerHTML = `<div class="chart-empty">Aucun type de contrat trouvé.</div>`;
                    } else {
                        elTypes.innerHTML = `<div class="hbar-list">` + listTypes.map(g => {
                            const part = totalCout > 0 ? (g.cout / totalCout) * 100 : 0;
                            const pct = Math.min(100, Math.round(part));
                            return `<div class="hbar-item">
                                <div class="hbar-meta"><strong>${esc(g.libelle)} <small>(${g.nb})</small></strong><span>${fmtCompact(g.cout)} (${Math.round(part)}%)</span></div>
                                <div class="hbar-track"><div class="hbar-fill fill-info" style="width:${pct}%"></div></div>
                            </div>`;
                        }).join('') + `</div>`;
                    }

                    // Graphique 7 : Exercices
                    const listEx = Array.from(mapEx.values()).sort((a, b) => a.libelle.localeCompare(b.libelle));
                    const elEx = document.getElementById('chart-exercices');
                    if (listEx.length === 0) {
                        elEx.innerHTML = `<div class="chart-empty">Aucun exercice budgétaire disponible.</div>`;
                    } else {
                        const maxVal = Math.max(1, ...listEx.map(g => g.cout));
                        const w = 440, h = 220, pL = 48, pB = 34, pT = 18;
                        const plotH = h - pT - pB, plotW = w - pL - 20;
                        const n = listEx.length;
                        const stepX = n > 1 ? plotW / (n - 1) : plotW / 2;
                        let svg = `<svg viewBox="0 0 ${w} ${h}" class="responsive-svg">`;
                        for (let i = 0; i <= 3; i++) {
                            const y = pT + Math.round((plotH * i) / 3);
                            const tick = maxVal - (maxVal * i) / 3;
                            svg += `<line x1="${pL}" y1="${y}" x2="${w - 15}" y2="${y}" class="grid-line"/>`;
                            svg += `<text x="${pL - 6}" y="${y + 4}" text-anchor="end" class="axis-lbl">${esc(fmtCourt(tick))}</text>`;
                        }
                        const ptsE = [], ptsD = [];
                        listEx.forEach((g, i) => {
                            const x = Math.round(n === 1 ? pL + plotW / 2 : pL + i * stepX);
                            const yE = pT + plotH - Math.round((g.cout / maxVal) * plotH);
                            const yD = pT + plotH - Math.round((g.dec / maxVal) * plotH);
                            ptsE.push(`${x},${yE}`);
                            ptsD.push(`${x},${yD}`);
                            svg += `<text x="${x}" y="${h - 10}" text-anchor="middle" class="axis-lbl-bold">${esc(g.libelle)}</text>`;
                        });
                        if (n > 1) {
                            svg += `<polyline fill="none" stroke="var(--color-primary)" stroke-width="3" points="${ptsE.join(' ')}"/>`;
                            svg += `<polyline fill="none" stroke="var(--color-success)" stroke-width="3" points="${ptsD.join(' ')}"/>`;
                        }
                        listEx.forEach((g, i) => {
                            const x = Math.round(n === 1 ? pL + plotW / 2 : pL + i * stepX);
                            const yE = pT + plotH - Math.round((g.cout / maxVal) * plotH);
                            const yD = pT + plotH - Math.round((g.dec / maxVal) * plotH);
                            svg += `<circle cx="${x}" cy="${yE}" r="5" fill="var(--color-primary)"><title>Engagé ${esc(g.libelle)} : ${fmtMontant(g.cout)}</title></circle>`;
                            svg += `<circle cx="${x}" cy="${yD}" r="5" fill="var(--color-success)"><title>Décaissé ${esc(g.libelle)} : ${fmtMontant(g.dec)}</title></circle>`;
                        });
                        svg += `</svg>`;
                        elEx.innerHTML = svg;
                    }

                    // Graphique 8 : Radar Échéances
                    const elRadar = document.getElementById('chart-radar');
                    if (echeances.length === 0) {
                        elRadar.innerHTML = `<div class="chart-ok">✓ Aucune échéance critique dans les 60 prochains jours.</div>`;
                    } else {
                        elRadar.innerHTML = `<div class="radar-list">` + echeances.slice(0, 6).map(ep => {
                            const clamped = Math.max(-30, Math.min(60, ep.jours));
                            const posPct = Math.round(((clamped + 30) / 90) * 100);
                            const tone = ep.jours < 0 ? 'tone-danger' : (ep.jours <= 15 ? 'tone-warning' : 'tone-info');
                            const tag = ep.jours < 0 ? `Retard ${Math.abs(ep.jours)}j` : (ep.jours === 0 ? "Aujourd'hui" : `J-${ep.jours}`);
                            return `<div class="radar-item">
                                <div class="radar-top"><strong>${esc(ep.ref)} <small>(${esc(ep.cat)})</small></strong><span class="radar-tag ${tone}">${tag}</span></div>
                                <div class="radar-track">
                                    <div class="radar-today" style="left:33.3%" title="Aujourd'hui"></div>
                                    <div class="radar-dot ${tone}" style="left:${posPct}%" title="${esc(ep.lib)} — ${fmtMontant(ep.montant)}"></div>
                                </div>
                                <div class="radar-foot"><span>${esc(tronquer(ep.lib, 28))}</span><strong>${fmtCompact(ep.montant)}</strong></div>
                            </div>`;
                        }).join('') + `</div>`;
                    }
                }

                // Écouteurs ultra-réactifs
                let timer = null;
                champs.search.addEventListener('input', () => {
                    clearTimeout(timer);
                    timer = setTimeout(recalculerEtAfficher, 60);
                });

                champs.entite.addEventListener('change', () => {
                    actualiserListeProjets();
                    recalculerEtAfficher();
                });

                ['exercice', 'typeContrat', 'statut', 'projetId'].forEach(k => {
                    champs[k].addEventListener('change', recalculerEtAfficher);
                });

                champs.search.addEventListener('keydown', ev => {
                    if (ev.key === 'Escape' && champs.search.value) {
                        champs.search.value = '';
                        recalculerEtAfficher();
                    }
                });

                formulaire.addEventListener('submit', ev => {
                    ev.preventDefault();
                    recalculerEtAfficher();
                });

                btnReset.addEventListener('click', () => {
                    Object.keys(champs).forEach(k => { champs[k].value = ''; });
                    recalculerEtAfficher();
                    champs.search.focus();
                });

                document.addEventListener('keydown', ev => {
                    const tag = document.activeElement ? document.activeElement.tagName : '';
                    if (ev.key === '/' && !/^(INPUT|SELECT|TEXTAREA)$/.test(tag)) {
                        ev.preventDefault();
                        champs.search.focus();
                        champs.search.select();
                    }
                });

                window.addEventListener('pageshow', recalculerEtAfficher);

                // Reconstruit la liste selon le ministère initialement sélectionné.
                actualiserListeProjets();

                // Rendu initial immédiat
                recalculerEtAfficher();
            })();
            """;
    }

    // =========================================================
    // HELPERS MÉTIER & UTILITAIRES
    // =========================================================

    private static void ajouterOptions(StringBuilder sb, Set<String> valeurs, String selection) {
        String choix = selection == null ? "" : selection.trim();
        for (String val : valeurs) {
            if (val == null || val.trim().isEmpty()) continue;
            String sel = val.equalsIgnoreCase(choix) ? " selected" : "";
            sb.append("<option value='").append(escapeHtml(val)).append("'").append(sel).append(">")
              .append(escapeHtml(val)).append("</option>");
        }
    }

    private static Set<String> valeursDistinctes(List<Contrat> contrats,
                                                 Function<Contrat, String> extracteur,
                                                 Comparator<String> ordre) {
        Set<String> valeurs = new TreeSet<>(ordre);
        if (contrats == null || extracteur == null) return valeurs;
        for (Contrat c : contrats) {
            if (c == null) continue;
            String v = extracteur.apply(c);
            if (v != null && !v.trim().isEmpty()) {
                valeurs.add(v.trim());
            }
        }
        return valeurs;
    }

    static double calculerExecutionReelle(Contrat c) {
        if (c == null) return 0.0;
        if (c.getEtatExecution() > 0) {
            return Math.min(100.0, c.getEtatExecution());
        }
        if (c.getCoutTotal() > 0 && c.getDecaissementAnterieur() > 0) {
            double calc = ((double) c.getDecaissementAnterieur() / c.getCoutTotal()) * 100.0;
            return Math.min(100.0, Math.max(0.0, calc));
        }
        return 0.0;
    }

    /**
     * Le ministère est déterminé en priorité par les quatre premiers chiffres
     * du projet (identifiant de 11 chiffres conforme à Constantes).
     * Les autres champs ne servent de repli que si aucun projet n'est renseigné.
     */
    static String obtenirCodeMinistere(Contrat contrat) {
        if (contrat == null) return null;

        String projetId = safeStr(contrat.getProjetId()).trim();
        if (!projetId.isEmpty()) {
            if (Constantes.isValidProjetId(projetId)) {
                return projetId.substring(0, 4);
            }
            // Ne pas classer un projet invalide à partir d'un champ ministère
            // potentiellement incohérent : cela mélangerait les portefeuilles.
            return null;
        }

        String code = Constantes.resolveMinistereCode(contrat.getEntiteId());
        if (code != null) return code;
        return Constantes.resolveMinistereCode(contrat.getMinistere());
    }

    private static String normaliserCodeMinistere(String valeur) {
        String code = Constantes.resolveMinistereCode(valeur);
        return code == null ? "" : code;
    }

    static String formaterLibelleType(String type) {
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "TRAVAUX" -> "Travaux";
            case "FOURNITURES" -> "Fournitures";
            case "SERVICES" -> "Services";
            case "PRESTATIONS_INTELLECTUELLES" -> "Prestations intellectuelles";
            case "CONSULTANCE" -> "Consultance";
            default -> type;
        };
    }

    static String safeStr(String s) {
        return s == null ? "" : s;
    }

    static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '<'  -> sb.append("\\u003c");
                case '>'  -> sb.append("\\u003e");
                default   -> sb.append(c < 0x20 ? ' ' : c);
            }
        }
        return sb.toString();
    }
}