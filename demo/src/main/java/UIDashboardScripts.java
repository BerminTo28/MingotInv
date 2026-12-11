public final class UIDashboardScripts {

    private UIDashboardScripts() {
    }

    public static String generer(String contextPath) {

        String base = contextPath == null ? "" : contextPath.trim();
        base = base.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\r", "")
                   .replace("\n", "");

        return """
        <script>
        (() => {
            "use strict";

            // =====================================================
            // CONFIGURATION DES API
            // =====================================================

            const BASE = "__BASE__";

            const API_FILTRES   = BASE + "/admin/dashboard/api/filtres";
            const API_DASHBOARD = BASE + "/admin/dashboard/api/dashboard";

            const SELECTEURS = {
                exercice: "filtreExercice",
                pouvoir: "filtrePouvoir",
                secteur: "filtreSecteur",
                entite: "filtreEntite",
                departement: "filtreDepartement",
                bailleur: "filtreBailleur",
                projet: "filtreProjet"
            };

            // Debounce léger : absorbe les changements rapides
            const DEBOUNCE_FILTRE_MS = 80;

            let donneesDashboard = null;
            let requeteFiltres = null;
            let requeteDashboard = null;

            // Garde de génération : seule la dernière réponse s'applique
            let generationRequete = 0;

            let timerFiltre = null;

            // =====================================================
            // OUTILS GÉNÉRAUX
            // =====================================================

            function element(id) {
                return document.getElementById(id);
            }

            function afficherErreur(message) {
                const zone = element("dashboardError");

                if (!zone) {
                    console.error(message);
                    return;
                }

                zone.textContent = message || "";
                zone.style.display = message ? "block" : "none";
            }

            function masquerErreur() {
                afficherErreur("");
            }

            function valeurNumerique(value) {
                if (value === null || value === undefined || value === "") {
                    return 0;
                }

                const nombre = Number(value);

                return Number.isFinite(nombre) ? nombre : 0;
            }

            function formaterNombre(value, decimales = 0) {
                return valeurNumerique(value).toLocaleString("fr-FR", {
                    minimumFractionDigits: decimales,
                    maximumFractionDigits: decimales
                });
            }

            // Format comptable : séparateur de milliers + virgule décimale
            function formaterComptable(value, decimales = 0) {
                return valeurNumerique(value).toLocaleString("fr-FR", {
                    minimumFractionDigits: decimales,
                    maximumFractionDigits: decimales,
                    useGrouping: true
                });
            }

            function formaterPourcentage(value) {
                return formaterNombre(value, 2) + " " +
                    String.fromCharCode(37);
            }

            // =====================================================
            // COMMUNICATION AVEC LE SERVEUR
            // =====================================================

            async function requeteJSON(url, options = {}) {

                const response = await fetch(url, {
                    method: options.method || "GET",
                    credentials: "same-origin",
                    cache: "no-store",
                    headers: {
                        "Accept": "application/json",
                        ...(options.headers || {})
                    },
                    signal: options.signal
                });

                let resultat;

                try {
                    resultat = await response.json();
                } catch (error) {
                    throw new Error(
                        "Le serveur a retourné une réponse JSON invalide."
                    );
                }

                if (!response.ok) {
                    throw new Error(
                        resultat?.message ||
                        resultat?.error ||
                        "Erreur HTTP " + response.status
                    );
                }

                if (resultat && resultat.success === false) {
                    throw new Error(
                        resultat.message ||
                        resultat.error ||
                        "La requête a échoué."
                    );
                }

                return resultat;
            }

            function extrairePayload(response) {

                if (!response) {
                    throw new Error("Réponse vide du serveur.");
                }

                if (response.success === false) {
                    throw new Error(
                        response.message ||
                        response.error ||
                        "Erreur lors du chargement des données."
                    );
                }

                if (response.data !== undefined &&
                    response.data !== null) {
                    return response.data;
                }

                return response;
            }

            // =====================================================
            // GESTION DES LISTES DÉROULANTES
            // =====================================================

            function obtenirValeurOption(item) {

                if (item === null || item === undefined) {
                    return "";
                }

                if (typeof item !== "object") {
                    return String(item);
                }

                return String(
                    item.value ??
                    item.id ??
                    item.code ??
                    item.nom ??
                    item.libelle ??
                    item.label ??
                    item.exerciceFiscal ??
                    item.pouvoir ??
                    item.secteur ??
                    item.entite ??
                    item.departement ??
                    item.bailleur ??
                    item.projetId ??
                    ""
                );
            }

            function obtenirLibelleOption(item) {

                if (item === null || item === undefined) {
                    return "";
                }

                if (typeof item !== "object") {
                    return String(item);
                }

                return String(
                    item.label ??
                    item.libelle ??
                    item.nom ??
                    item.description ??
                    item.exerciceFiscal ??
                    item.pouvoir ??
                    item.secteur ??
                    item.entite ??
                    item.departement ??
                    item.bailleur ??
                    item.value ??
                    item.code ??
                    item.id ??
                    item.projetId ??
                    ""
                );
            }

            function remplirSelect(id, valeurs, texteDefaut) {

                const select = element(id);

                if (!select) {
                    console.warn("Select introuvable :", id);
                    return;
                }

                const ancienneValeur = select.value;

                select.innerHTML = "";

                const optionDefaut = document.createElement("option");
                optionDefaut.value = "";
                optionDefaut.textContent = texteDefaut;

                select.appendChild(optionDefaut);

                if (!Array.isArray(valeurs)) {
                    console.warn(
                        "Les données du filtre ne sont pas un tableau :",
                        id,
                        valeurs
                    );
                    return;
                }

                const dejaAjoutes = new Set();

                valeurs.forEach(item => {

                    const valeur = obtenirValeurOption(item);
                    const libelle = obtenirLibelleOption(item);

                    if (!valeur || dejaAjoutes.has(valeur)) {
                        return;
                    }

                    dejaAjoutes.add(valeur);

                    const option = document.createElement("option");
                    option.value = valeur;
                    option.textContent = libelle || valeur;

                    select.appendChild(option);
                });

                if (ancienneValeur &&
                    [...select.options].some(
                        option => option.value === ancienneValeur
                    )) {
                    select.value = ancienneValeur;
                }
            }

            // =====================================================
            // CHARGEMENT DES FILTRES
            // =====================================================

            async function chargerFiltres() {

                if (requeteFiltres) {
                    requeteFiltres.abort();
                }

                requeteFiltres = new AbortController();

                try {

                    const response = await requeteJSON(
                        API_FILTRES,
                        { signal: requeteFiltres.signal }
                    );

                    const data = extrairePayload(response);

                    remplirSelect(SELECTEURS.exercice, data.exercices, "Tous les exercices");
                    remplirSelect(SELECTEURS.pouvoir, data.pouvoirs, "Tous les pouvoirs");
                    remplirSelect(SELECTEURS.secteur, data.secteurs, "Tous les secteurs");
                    remplirSelect(SELECTEURS.entite, data.entites, "Toutes les entités");
                    remplirSelect(SELECTEURS.departement, data.departements, "Tous les départements");
                    remplirSelect(SELECTEURS.bailleur, data.bailleurs, "Tous les bailleurs");
                    remplirSelect(SELECTEURS.projet, data.projets, "Tous les projets");

                    console.log("Filtres chargés avec succès.", data);

                } catch (error) {

                    if (error.name === "AbortError") {
                        return;
                    }

                    console.error(
                        "Erreur lors du chargement des filtres :",
                        error
                    );

                    afficherErreur(
                        "Impossible de charger les filtres : " +
                        error.message
                    );
                }
            }

            // =====================================================
            // RÉCUPÉRATION DES FILTRES SÉLECTIONNÉS
            // =====================================================

            function obtenirFiltres() {

                const filtres = {};

                Object.entries(SELECTEURS).forEach(([cle, id]) => {

                    const select = element(id);

                    if (select && select.value !== "") {
                        filtres[cle] = select.value;
                    }
                });

                return filtres;
            }

            function construireURLDashboard() {

                const params = new URLSearchParams();
                const filtres = obtenirFiltres();

                Object.entries(filtres).forEach(([cle, valeur]) => {
                    params.set(cle, valeur);
                });

                const query = params.toString();

                return API_DASHBOARD +
                    (query ? "?" + query : "");
            }

            // =====================================================
            // ACTUALISATION DES KPI
            // =====================================================

            function actualiserKPI(data) {

                if (!data) {
                    return;
                }

                const nbProjets = valeurNumerique(data.nbProjets);
                const nbAlineas = valeurNumerique(data.nbAlineas);
                const totalAllocations = valeurNumerique(data.totalAllocations);
                const coutTotal = valeurNumerique(data.coutTotal);
                const coutMoyen = valeurNumerique(data.coutMoyen);
                const tauxAllocation = valeurNumerique(data.tauxAllocation);

                const afficher = (id, valeur) => {
                    const cible = element(id);
                    if (cible) {
                        cible.textContent = valeur;
                    }
                };

                afficher("kpiNombreProjets", formaterComptable(nbProjets));
                afficher("kpiNombreAlineas", formaterComptable(nbAlineas));
                afficher("kpiTotalAllocation", formaterComptable(totalAllocations));
                afficher("kpiCoutTotal", formaterComptable(coutTotal));
                afficher("kpiCoutMoyen", formaterComptable(coutMoyen));
                afficher("kpiTauxAllocation", formaterPourcentage(tauxAllocation));

                const barre = element("kpiTauxAllocationBar");

                if (barre) {
                    const tauxVisuel = Math.max(0, Math.min(100, tauxAllocation));

                    barre.style.width = tauxVisuel +
                        String.fromCharCode(37);
                }

                afficher(
                    "kpiTauxAllocationHint",
                    nbProjets > 0
                        ? formaterComptable(nbProjets) +
                          " projet(s) enregistré(s)"
                        : "Aucun projet enregistré"
                );
            }

            // =====================================================
            // GRAPHIQUES : délégués à UIDashboardCharts
            // =====================================================

            function actualiserGraphiques(data) {

                if (!data) {
                    return;
                }

                if (!window.UIDashboardCharts) {
                    afficherErreur(
                        "Le module des graphiques n'est pas chargé."
                    );
                    return;
                }

                window.UIDashboardCharts.actualiser(data);
            }

            // =====================================================
            // ÉTAT VISUEL PENDANT LE CHARGEMENT
            // =====================================================

            // Seul le bouton Réinitialiser est désactivé : les listes
            // restent actives pour ne pas perdre le focus clavier.
            // La garde "generationRequete" évite les réponses obsolètes.
            function setBoutonsFiltresEnAttente(actif) {

                const boutonReinitialiser =
                    element("btnReinitialiserFiltres");

                if (boutonReinitialiser) {
                    boutonReinitialiser.disabled = !!actif;
                    boutonReinitialiser.classList.toggle(
                        "is-loading",
                        !!actif
                    );
                }
            }

            function setEtatChargement(actif) {
                document.body.classList.toggle(
                    "dashboard-loading",
                    !!actif
                );
            }

            // =====================================================
            // CHARGEMENT DU DASHBOARD
            // =====================================================

            async function chargerDashboard() {

                if (requeteDashboard) {
                    requeteDashboard.abort();
                }

                requeteDashboard = new AbortController();

                const maGeneration = ++generationRequete;

                masquerErreur();
                setBoutonsFiltresEnAttente(true);
                setEtatChargement(true);

                try {

                    const response = await requeteJSON(
                        construireURLDashboard(),
                        { signal: requeteDashboard.signal }
                    );

                    if (maGeneration !== generationRequete) {
                        return;
                    }

                    const data = extrairePayload(response);

                    donneesDashboard = data;

                    actualiserKPI(data.kpis || {});
                    actualiserGraphiques(data);

                    console.log("Dashboard chargé avec succès.", data);

                } catch (error) {

                    if (error.name === "AbortError") {
                        return;
                    }

                    if (maGeneration !== generationRequete) {
                        return;
                    }

                    console.error(
                        "Erreur de chargement du dashboard :",
                        error
                    );

                    afficherErreur(
                        "Impossible de charger le tableau de bord : " +
                        error.message
                    );

                } finally {

                    if (maGeneration === generationRequete) {
                        setBoutonsFiltresEnAttente(false);
                        setEtatChargement(false);
                    }
                }
            }

            // =====================================================
            // APPLICATION DES FILTRES (automatique, avec debounce)
            // =====================================================

            function appliquerFiltres() {

                if (timerFiltre) {
                    clearTimeout(timerFiltre);
                }

                timerFiltre = setTimeout(() => {
                    timerFiltre = null;
                    chargerDashboard();
                }, DEBOUNCE_FILTRE_MS);
            }

            // =====================================================
            // RÉINITIALISATION DES FILTRES
            // =====================================================

            function reinitialiserFiltres() {

                Object.values(SELECTEURS).forEach(id => {

                    const select = element(id);

                    if (select) {
                        select.selectedIndex = 0;
                    }
                });

                chargerDashboard();
            }

            // =====================================================
            // ÉVÉNEMENTS
            // =====================================================

            function initialiserEvenements() {

                const boutonReinitialiser =
                    element("btnReinitialiserFiltres");

                if (boutonReinitialiser) {
                    boutonReinitialiser.addEventListener(
                        "click",
                        reinitialiserFiltres
                    );
                }

                Object.values(SELECTEURS).forEach(id => {

                    const select = element(id);

                    if (!select) {
                        return;
                    }

                    select.addEventListener("change", appliquerFiltres);

                    select.addEventListener("keydown", event => {
                        if (event.key === "Enter") {
                            appliquerFiltres();
                        }
                    });
                });
            }

            // =====================================================
            // INITIALISATION GÉNÉRALE
            // =====================================================

            async function initialiserDashboard() {

                initialiserEvenements();

                if (!window.Chart) {
                    afficherErreur(
                        "La bibliothèque Chart.js n'a pas été chargée."
                    );
                    return;
                }

                await chargerFiltres();
                await chargerDashboard();
            }

            if (document.readyState === "loading") {

                document.addEventListener(
                    "DOMContentLoaded",
                    initialiserDashboard
                );

            } else {

                initialiserDashboard();
            }

            // =====================================================
            // ACCÈS POUR LE DÉBOGAGE
            // =====================================================

            window.UIDashboard = {
                chargerFiltres,
                chargerDashboard,
                appliquerFiltres,
                reinitialiserFiltres,

                getDonnees() {
                    return donneesDashboard;
                }
            };

        })();
        </script>
        """.replace("__BASE__", base);
    }
}