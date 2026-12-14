public class UIDashboardCharts {

    private UIDashboardCharts() {

    }

    public static String generer() {

        return """
<script>
"use strict";
window.UIDashboardCharts = (() => {


    const FONT = "'Plus Jakarta Sans', -apple-system, BlinkMacSystemFont, sans-serif";
    const GRILLE = "rgba(148,163,184,0.18)";
    const GRIS_AUTRES = "#cbd5e1";

    const CODE_TERRITOIRE_NATIONAL = "00";
    const COULEUR_TERRITOIRE_NATIONAL = "#888888";

    const LABEL_KEYS = [
        "label", "libelle", "nom", "name", "description",
        "exerciceFiscal", "exercice", "annee", "anneeFiscal",
        "pouvoir", "secteur", "entite", "departement",
        "bailleur", "projet", "projetId"
    ];

    const ALLOC_KEYS = [
        "allocations", "allocation", "montantAlloue",
        "totalAllocation", "totalAllocations", "alloue"
    ];

    const COUT_KEYS = [
        "cout", "coutTotal", "coutProjet", "coutTotalProjet"
    ];

    const VALEUR_KEYS = [
        "valeur", "value", "montant", "total",
        "allocations", "allocation", "montantAlloue", "totalAllocation",
        "cout", "coutTotal", "budget",
        "nombre", "nbProjets", "nbAlineas"
    ];

    const instances = {};

    let initialised = false;
    let defautsAppliques = false;

    function nombre(value) {
        if (value === null || value === undefined || value === "") {
            return 0;
        }
        const result = Number(value);
        return Number.isFinite(result) ? result : 0;
    }

    function texte(value) {
        return (value === null || value === undefined) ? "" : String(value);
    }

    function norm(cle) {
        return String(cle).toLowerCase().replace(/[^a-z0-9]/g, "");
    }

    function premier(objet, cles) {
        if (!objet || typeof objet !== "object") {
            return undefined;
        }

        const index = {};

        Object.keys(objet).forEach(k => {
            index[norm(k)] = k;
        });

        for (const cle of cles) {
            const reel = index[norm(cle)];

            if (reel !== undefined
                    && objet[reel] !== undefined
                    && objet[reel] !== null) {
                return objet[reel];
            }
        }
        return undefined;
    }

    function court(label, max) {
        const s = texte(label);
        return s.length <= max ? s : s.substring(0, max - 1) + "…";
    }

    const formateur = new Intl.NumberFormat("fr-FR", {
        maximumFractionDigits: 2
    });

    function formatNombre(value) {
        return formateur.format(nombre(value));
    }

    function formatCompact(value) {
        const n = nombre(value);
        const abs = Math.abs(n);

        if (abs >= 1000000000) {
            return (n / 1000000000).toFixed(1).replace(".", ",") + " Md";
        }
        if (abs >= 1000000) {
            return (n / 1000000).toFixed(1).replace(".", ",") + " M";
        }
        if (abs >= 1000) {
            return (n / 1000).toFixed(0) + " k";
        }
        return String(n);
    }

    function formatPct(value) {
        return nombre(value).toFixed(1).replace(".", ",") + " %";
    }

    function avecAlpha(couleur, alpha) {
        if (/^#[0-9a-f]{6}$/i.test(couleur)) {
            const r = parseInt(couleur.substring(1, 3), 16);
            const g = parseInt(couleur.substring(3, 5), 16);
            const b = parseInt(couleur.substring(5, 7), 16);
            return "rgba(" + r + "," + g + "," + b + "," + alpha + ")";
        }
        return couleur;
    }

    function getElement(id) {
        return document.getElementById(id);
    }

    function canvasDisponible(id) {
        const canvas = getElement(id);

        if (!canvas) {
            console.warn("[UIDashboardCharts] Canvas introuvable : " + id);
            return null;
        }
        if (typeof Chart === "undefined") {
            console.error("[UIDashboardCharts] Chart.js n'est pas chargé.");
            return null;
        }
        return canvas;
    }

    function estTerritoireNational(code) {
        // Priorité au helper exposé par UIDashboardScripts
        if (window.UIDashboard && typeof window.UIDashboard.estTerritoireNational === "function") {
            return window.UIDashboard.estTerritoireNational(code);
        }
        // Repli local
        const valeur = String(code ?? "").trim();
        return valeur === CODE_TERRITOIRE_NATIONAL || valeur === "0";
    }

    function estItemTerritoireNational(item) {
        return estTerritoireNational(item.code)
            || item.label === "Territoire National"
            || item.label === "Territoire National (00)";
    }

    function libelleDepartement(code, libelleParDefaut) {
        if (window.UIDashboard && typeof window.UIDashboard.libelleDepartement === "function") {
            return window.UIDashboard.libelleDepartement(code, libelleParDefaut);
        }
        return estTerritoireNational(code)
            ? "Territoire National"
            : (libelleParDefaut || String(code ?? ""));
    }

    function cssVar(nom, defaut) {
        const v = getComputedStyle(document.documentElement)
            .getPropertyValue(nom).trim();
        return v || defaut;
    }

    function themeCouleurs() {
        return {
            primaire:   cssVar("--primaire", "#0051ff"),
            secondaire: cssVar("--secondaire", "#ffaa00"),
            tertiaire:  cssVar("--tertiaire", "#00c853"),
            texte:      cssVar("--text", "#0f172a"),
            muted:      cssVar("--muted", "#475569"),
            carte:      cssVar("--card", "#ffffff")
        };
    }

    function palette(c) {
        return [
            c.primaire, c.secondaire, c.tertiaire,
            "#8b5cf6", "#06b6d4", "#ec4899",
            "#f97316", "#10b981", "#ef4444", "#64748b"
        ];
    }


    function lignes(donnees) {

        if (Array.isArray(donnees)) {
            return donnees;
        }

        if (!donnees || typeof donnees !== "object") {
            return [];
        }

        const labels = donnees.labels || donnees.categories;
        const valeurs = donnees.values || donnees.valeurs || donnees.data;

        if (Array.isArray(labels) && Array.isArray(valeurs)) {
            return labels.map((label, i) => ({
                label: label,
                valeur: valeurs[i] ?? 0
            }));
        }

        return Object.entries(donnees).map(([cle, v]) =>
            (v !== null && typeof v === "object")
                ? Object.assign({ label: cle }, v)
                : { label: cle, valeur: v }
        );
    }

    function tableau(data, cles, motif) {

        if (!data || typeof data !== "object") {
            return [];
        }

        const index = {};

        Object.keys(data).forEach(k => {
            index[norm(k)] = k;
        });

        for (const cle of cles) {
            const reel = index[norm(cle)];

            if (reel !== undefined
                    && data[reel] !== null
                    && data[reel] !== undefined) {
                return lignes(data[reel]);
            }
        }

        // Repli : clé dont le nom ressemble à la série recherchée
        if (motif) {
            const trouve = Object.keys(data).find(k =>
                motif.test(k)
                && data[k] !== null
                && typeof data[k] === "object"
            );

            if (trouve) {
                console.info("[UIDashboardCharts] Série '" + cles[0]
                    + "' lue via la clé '" + trouve + "'.");
                return lignes(data[trouve]);
            }
        }

        console.warn("[UIDashboardCharts] Aucune série pour '" + cles[0]
            + "'. Clés reçues :", Object.keys(data));

        return [];
    }

    function items(rows) {

        return rows.map((ligne, i) => {

            const defaut = "Élément " + (i + 1);

            if (ligne === null || ligne === undefined) {
                return { label: defaut, valeur: 0, alloc: 0, cout: 0,
                         aAlloc: false, aCout: false, code: null };
            }

            if (typeof ligne !== "object") {
                return { label: texte(ligne), valeur: nombre(ligne),
                         alloc: 0, cout: 0, aAlloc: false, aCout: false,
                         code: null };
            }

            const alloc = premier(ligne, ALLOC_KEYS);
            const cout = premier(ligne, COUT_KEYS);

            const codeBrut = premier(ligne, ["code", "valeurCode", "rawCode"]);
            const labelBrut = texte(premier(ligne, LABEL_KEYS) ?? defaut);

            return {
                label: labelBrut,
                code: codeBrut !== undefined ? String(codeBrut) : null,
                valeur: nombre(premier(ligne, VALEUR_KEYS)),
                alloc: nombre(alloc),
                cout: nombre(cout),
                aAlloc: alloc !== undefined,
                aCout: cout !== undefined
            };
        });
    }

    function estDouble(liste) {
        return liste.some(x => x.aAlloc) && liste.some(x => x.aCout);
    }

    function trierDesc(liste, cle) {
        return liste.slice().sort((a, b) => b[cle] - a[cle]);
    }

    function regrouper(liste, n) {

        const tri = trierDesc(liste, "valeur");

        if (tri.length <= n + 1) {
            return tri;
        }

        const reste = tri.slice(n).reduce((s, x) => s + x.valeur, 0);

        return tri.slice(0, n).concat([
            { label: "Autres", valeur: reste, autres: true }
        ]);
    }

    function regrouperEnPreservantTerritoireNational(liste, n) {

        const tn = liste.filter(estItemTerritoireNational);
        const autres = liste.filter(x => !estItemTerritoireNational(x));

        const regroupes = regrouper(autres, n);

        // Le Territoire National est toujours en dernier
        tn.forEach(x => regroupes.push(x));

        return regroupes;
    }

    function appliquerDefauts(c) {

        if (defautsAppliques || typeof Chart === "undefined") {
            return;
        }

        Chart.defaults.font.family = FONT;
        Chart.defaults.font.size = 11;
        Chart.defaults.color = c.muted;

        defautsAppliques = true;
    }

    function libelleTooltip(ctx) {

        const brut = ctx.parsed;
        const horizontal = ctx.chart.options.indexAxis === "y";

        const valeur = (brut !== null && typeof brut === "object")
            ? (horizontal ? brut.x : brut.y)
            : brut;

        const nom = ctx.dataset.label ? ctx.dataset.label + " : " : "";
        const unite = ctx.dataset.unite || "";

        return " " + nom + formatNombre(valeur) + unite;
    }

    function optionsBase() {

        return {
            responsive: true,
            maintainAspectRatio: false,
            animation: { duration: 350 },
            layout: { padding: { top: 4, right: 8, bottom: 0, left: 0 } },
            interaction: { mode: "index", intersect: false },
            plugins: {
                legend: { display: false },
                datalabels: { display: false },
                tooltip: {
                    backgroundColor: "#111827",
                    titleColor: "#ffffff",
                    bodyColor: "#ffffff",
                    titleFont: { family: FONT, weight: "700" },
                    bodyFont: { family: FONT },
                    padding: 12,
                    cornerRadius: 8,
                    displayColors: true,
                    callbacks: { label: libelleTooltip }
                }
            }
        };
    }

    function legende(afficher) {
        return {
            display: afficher,
            position: "bottom",
            labels: {
                usePointStyle: true,
                padding: 14,
                font: { family: FONT, size: 11, weight: "600" }
            }
        };
    }

    function optionsBarres(c, horizontal, avecLegende, avecValeurs) {

        const o = optionsBase();

        const axeValeur = {
            beginAtZero: true,
            grace: "12%",
            border: { display: false },
            grid: { color: GRILLE },
            ticks: {
                color: c.muted,
                font: { family: FONT, size: 10 },
                callback: v => formatCompact(v)
            }
        };

        const axeCategorie = {
            border: { display: false },
            grid: { display: false },
            ticks: {
                color: c.texte,
                autoSkip: false,
                font: { family: FONT, size: 10 },
                callback: function (v) {
                    return court(this.getLabelForValue(v), horizontal ? 34 : 14);
                }
            }
        };

        o.indexAxis = horizontal ? "y" : "x";
        o.interaction = {
            mode: "index",
            intersect: false,
            axis: horizontal ? "y" : "x"
        };
        o.scales = horizontal
            ? { x: axeValeur, y: axeCategorie }
            : { x: axeCategorie, y: axeValeur };

        o.plugins.legend = legende(avecLegende);

        o.plugins.datalabels = avecValeurs
            ? {
                display: true,
                anchor: "end",
                align: "end",
                clamp: true,
                color: c.texte,
                font: { family: FONT, size: 10, weight: "700" },
                formatter: v => formatCompact(v)
            }
            : { display: false };

        return o;
    }

    function optionsDoughnut() {

        const o = optionsBase();

        const totalDe = ctx => ctx.dataset.data
            .reduce((s, x) => s + nombre(x), 0);

        o.cutout = "64%";
        o.interaction = { mode: "nearest", intersect: true };

        o.plugins.legend = legende(true);
        o.plugins.legend.labels.generateLabels = function (chart) {
            const base = Chart.overrides.doughnut.plugins.legend.labels
                .generateLabels(chart);
            base.forEach(l => { l.text = court(l.text, 26); });
            return base;
        };

        o.plugins.tooltip.callbacks = {
            label: function (ctx) {
                const total = totalDe(ctx);
                const part = total > 0 ? (ctx.parsed / total) * 100 : 0;
                return " " + ctx.label + " : " + formatNombre(ctx.parsed)
                    + " (" + formatPct(part) + ")";
            }
        };

        o.plugins.datalabels = {
            display: function (ctx) {
                const total = totalDe(ctx);
                return total > 0
                    && nombre(ctx.dataset.data[ctx.dataIndex]) / total >= 0.06;
            },
            color: "#ffffff",
            font: { family: FONT, size: 11, weight: "700" },
            formatter: function (v, ctx) {
                const total = totalDe(ctx);
                return total > 0 ? formatPct((nombre(v) / total) * 100) : "";
            }
        };

        return o;
    }

    function pluginCentre(c) {
        return {
            id: "centreTotal",
            afterDraw: function (chart) {

                const meta = chart.getDatasetMeta(0);

                if (!meta || !meta.data.length) {
                    return;
                }

                const total = chart.data.datasets[0].data
                    .reduce((s, x) => s + nombre(x), 0);

                const x = meta.data[0].x;
                const y = meta.data[0].y;
                const ctx = chart.ctx;

                ctx.save();
                ctx.textAlign = "center";
                ctx.textBaseline = "middle";

                ctx.fillStyle = c.muted;
                ctx.font = "600 10px " + FONT;
                ctx.fillText("TOTAL", x, y - 10);

                ctx.fillStyle = c.texte;
                ctx.font = "800 16px " + FONT;
                ctx.fillText(formatCompact(total), x, y + 8);

                ctx.restore();
            }
        };
    }

    function basculerVide(id, canvas, vide) {
        const message = getElement(id + "Empty");

        if (message) {
            message.hidden = !vide;
        }

        canvas.style.visibility = vide ? "hidden" : "visible";
    }

    function creerOuActualiser(id, type, labels, datasets, options, plugins) {

        const canvas = canvasDisponible(id);

        if (!canvas) {
            return;
        }

        const vide = labels.length === 0;

        basculerVide(id, canvas, vide);

        let chart = instances[id];

        if (vide) {
            if (chart) {
                chart.destroy();
                delete instances[id];
            }
            return;
        }

        if (chart && (chart.config.type !== type
                || chart.data.datasets.length !== datasets.length)) {
            chart.destroy();
            delete instances[id];
            chart = null;
        }

        if (!chart) {

            const existant = Chart.getChart(canvas);

            if (existant) {
                existant.destroy();
            }

            instances[id] = new Chart(canvas, {
                type: type,
                data: { labels: labels, datasets: datasets },
                options: options,
                plugins: plugins || []
            });

            return;
        }

        chart.data.labels = labels;
        chart.data.datasets = datasets;
        chart.options = options;

        chart.update("none");
    }

    function serieBarres(label, valeurs, couleur, extra) {
        return Object.assign({
            label: label,
            data: valeurs,
            backgroundColor: couleur,
            borderColor: couleur,
            borderWidth: 0,
            borderRadius: 5,
            maxBarThickness: 28
        }, extra || {});
    }

    function libellesComplets(options) {
        options.scales.x.ticks.callback = function (v) {
            return this.getLabelForValue(v);
        };
    }

    function graphiqueEvolution(rows, c) {

        const liste = items(rows).sort(
            (a, b) => a.label.localeCompare(b.label, "fr", { numeric: true })
        );

        const labels = liste.map(x => x.label);

        if (estDouble(liste)) {

            const taux = liste.map(x =>
                x.cout > 0 ? Math.round((x.alloc / x.cout) * 1000) / 10 : null
            );

            const datasets = [
                serieBarres("Allocation", liste.map(x => x.alloc),
                    c.primaire, { order: 2, maxBarThickness: 36 }),
                serieBarres("Coût des projets", liste.map(x => x.cout),
                    c.secondaire, { order: 2, maxBarThickness: 36 }),
                {
                    type: "line",
                    label: "Taux d'allocation",
                    unite: " %",
                    data: taux,
                    yAxisID: "y1",
                    order: 1,
                    borderColor: c.tertiaire,
                    backgroundColor: c.tertiaire,
                    borderWidth: 3,
                    tension: 0.3,
                    pointRadius: 4,
                    pointHoverRadius: 6,
                    pointBackgroundColor: "#ffffff",
                    pointBorderColor: c.tertiaire,
                    pointBorderWidth: 2,
                    spanGaps: true
                }
            ];

            const options = optionsBarres(c, false, true, false);
            libellesComplets(options);

            options.scales.y1 = {
                position: "right",
                beginAtZero: true,
                grace: "10%",
                border: { display: false },
                grid: { drawOnChartArea: false },
                ticks: {
                    color: c.muted,
                    font: { family: FONT, size: 10 },
                    callback: v => v + " %"
                }
            };

            creerOuActualiser("chartEvolutionBudget", "bar",
                labels, datasets, options);
            return;
        }

        const datasets = [{
            label: "Montant",
            data: liste.map(x => x.valeur),
            borderColor: c.primaire,
            backgroundColor: avecAlpha(c.primaire, 0.14),
            fill: true,
            tension: 0.35,
            borderWidth: 3,
            pointRadius: 4,
            pointHoverRadius: 6,
            pointBackgroundColor: "#ffffff",
            pointBorderColor: c.primaire,
            pointBorderWidth: 2
        }];

        const options = optionsBarres(c, false, false, false);
        libellesComplets(options);

        creerOuActualiser("chartEvolutionBudget", "line",
            labels, datasets, options);
    }

    function graphiquePouvoir(rows, c) {

        const liste = trierDesc(
            items(rows).filter(x => x.valeur > 0), "valeur"
        );

        const datasets = [{
            label: "Montant",
            data: liste.map(x => x.valeur),
            backgroundColor: liste.map((_, i) => palette(c)[i % 10]),
            borderColor: c.carte,
            borderWidth: 2,
            hoverOffset: 6
        }];

        creerOuActualiser("chartPouvoir", "doughnut",
            liste.map(x => x.label), datasets,
            optionsDoughnut(), [pluginCentre(c)]);
    }

    /* 8.3 Secteur / Entité / Bailleur : barres horizontales Top N */

    function graphiqueBarresTop(id, rows, c, n, couleur) {

        const liste = regrouper(items(rows).filter(x => x.valeur > 0), n);

        const datasets = [
            serieBarres(
                "Montant",
                liste.map(x => x.valeur),
                liste.map(x => x.autres ? GRIS_AUTRES : couleur)
            )
        ];

        creerOuActualiser(id, "bar",
            liste.map(x => x.label), datasets,
            optionsBarres(c, true, false, true));
    }

    function graphiqueDepartement(rows, c) {

        const bruts = items(rows).filter(x => x.valeur > 0);

        // Stratégie B : le Territoire National est isolé et préservé
        const liste = regrouperEnPreservantTerritoireNational(bruts, 10);
        const labels = liste.map(x => {
            const estTN = estItemTerritoireNational(x);
            return estTN
                ? libelleDepartement(x.code, x.label)
                : x.label;
        });

        // Couleur grise pour le Territoire National
        const couleurs = liste.map(x => {
            if (estItemTerritoireNational(x)) {
                return COULEUR_TERRITOIRE_NATIONAL;
            }
            return x.autres ? GRIS_AUTRES : c.tertiaire;
        });

        const datasets = [
            serieBarres(
                "Montant",
                liste.map(x => x.valeur),
                couleurs,
                { maxBarThickness: 44 }
            )
        ];

        creerOuActualiser("chartDepartement", "bar",
            labels, datasets,
            optionsBarres(c, false, false, true));
    }

    function graphiqueTopProjets(rows, c) {

        const brut = items(rows);

        if (estDouble(brut)) {

            const liste = trierDesc(brut, "cout").slice(0, 10);

            const datasets = [
                serieBarres("Coût", liste.map(x => x.cout),
                    c.secondaire, { maxBarThickness: 18 }),
                serieBarres("Allocation", liste.map(x => x.alloc),
                    c.primaire, { maxBarThickness: 18 })
            ];

            creerOuActualiser("chartTopProjets", "bar",
                liste.map(x => x.label), datasets,
                optionsBarres(c, true, true, false));
            return;
        }

        const liste = trierDesc(
            brut.filter(x => x.valeur > 0), "valeur"
        ).slice(0, 10);

        const datasets = [
            serieBarres("Montant", liste.map(x => x.valeur),
                c.primaire, { maxBarThickness: 24 })
        ];

        creerOuActualiser("chartTopProjets", "bar",
            liste.map(x => x.label), datasets,
            optionsBarres(c, true, false, true));
    }

    function actualiser(data) {

        if (!data || typeof data !== "object") {
            console.warn("[UIDashboardCharts] Données graphiques invalides.");
            return;
        }

        const c = themeCouleurs();

        appliquerDefauts(c);

        console.info("[UIDashboardCharts] Clés reçues :", Object.keys(data));

        graphiqueEvolution(
            tableau(data,
                ["evolution", "evolutionBudget", "evolutionBudgetaire",
                 "budgetEvolution", "parExercice", "parExerciceFiscal",
                 "exercices", "evolutionExercice"],
                /evol|exercice|annee/i), c);

        graphiquePouvoir(
            tableau(data, ["parPouvoir", "pouvoir", "repartitionPouvoir"]), c);

        graphiqueBarresTop("chartSecteur",
            tableau(data, ["parSecteur", "secteur", "repartitionSecteur"]),
            c, 10, c.tertiaire);

        graphiqueBarresTop("chartEntite",
            tableau(data, ["parEntite", "entite", "repartitionEntite"]),
            c, 10, c.primaire);

        graphiqueBarresTop("chartBailleur",
            tableau(data, ["parBailleur", "bailleur", "repartitionBailleur"]),
            c, 8, c.secondaire);

        graphiqueDepartement(
            tableau(data, ["parDepartement", "departement", "repartitionDepartement"]), c);

        graphiqueTopProjets(
            tableau(data, ["topProjets", "top10Projets", "meilleursProjets"]), c);

        initialised = true;
    }

    function detruireTout() {

        Object.keys(instances).forEach(id => {
            if (instances[id]) {
                instances[id].destroy();
            }
            delete instances[id];
        });

        initialised = false;
    }

    function redimensionner() {
        Object.values(instances).forEach(chart => {
            if (chart) {
                chart.resize();
            }
        });
    }


    return {
        actualiser,
        detruireTout,
        redimensionner,
        estInitialise: () => initialised,
        obtenirInstances: () => ({ ...instances }),

        // Helpers exposés pour tests / usage externe
        estTerritoireNational,
        libelleDepartement
    };

})();

window.addEventListener("resize", () => {
    if (window.UIDashboardCharts) {
        window.UIDashboardCharts.redimensionner();
    }
});

</script>
""";
    }
}