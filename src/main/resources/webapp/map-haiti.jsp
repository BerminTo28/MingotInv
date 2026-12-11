<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt" %>

<!DOCTYPE html>
<html lang="fr">

<head>

    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">

    <title>DASIP - Carte Interactive des Investissements</title>

    <!-- Leaflet CSS -->
    <link
        rel="stylesheet"
        href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css"
    />

    <!-- Google Font -->
    <link
        href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap"
        rel="stylesheet"
    >

    <style>

        * {
            box-sizing: border-box;
            margin: 0;
            padding: 0;
            font-family: 'Inter', 'Segoe UI', sans-serif;
        }

        body {
            background-color: #f5f8fd;
            color: #212529;
            min-height: 100vh;
            display: flex;
            flex-direction: column;
        }

        /* ============================================================
           HEADER
           ============================================================ */

        .header {
            background: linear-gradient(
                135deg,
                #050A23 0%,
                #0a1a4a 100%
            );

            padding: 20px 40px;

            border-bottom: 3px solid #c8102e;
        }

        .header h1 {
            color: white;
            font-weight: 700;
            font-size: 1.6rem;
        }

        .header p {
            color: #dcdcdc;
            font-size: 0.9rem;
            margin-top: 4px;
        }

        /* ============================================================
           FILTER PANEL
           ============================================================ */

        .filter-panel {
            background: white;

            padding: 12px 40px;

            border-bottom: 1px solid #e2e8f0;

            display: flex;

            align-items: center;

            gap: 20px;

            flex-wrap: wrap;

            z-index: 10;
        }

        .filter-panel label {
            font-weight: 600;
            font-size: 0.85rem;
        }

        .filter-panel select {

            padding: 6px 12px;

            border-radius: 6px;

            border: 1px solid #d1d5db;

            font-size: 0.85rem;

            background: white;

            min-width: 180px;
        }

        .filter-panel .btn {

            padding: 6px 18px;

            border: none;

            border-radius: 6px;

            font-weight: 600;

            font-size: 0.8rem;

            cursor: pointer;

            transition: all 0.2s ease;
        }

        .btn-primary {
            background: #c8102e;
            color: white;
        }

        .btn-primary:hover {
            background: #a00d24;
        }

        .btn-secondary {
            background: #6c757d;
            color: white;
        }

        .btn-secondary:hover {
            background: #5a6268;
        }

        /* ============================================================
           MAIN CONTENT
           ============================================================ */

        .main-content {

            display: flex;

            flex: 1;

            min-height: 500px;
        }

        /* ============================================================
           MAP
           ============================================================ */

        .map-container {

            flex: 1;

            padding: 10px;

            background: white;

            position: relative;
        }

        #map {

            width: 100%;

            height: 550px;

            border-radius: 8px;

            background: #f0f2f5;
        }

        /* ============================================================
           DETAIL PANEL
           ============================================================ */

        .detail-panel {

            width: 420px;

            background: white;

            border-left: 2px solid #e2e8f0;

            padding: 20px;

            overflow-y: auto;

            max-height: 580px;
        }

        .detail-panel .dept-header {

            border-bottom: 2px solid #c8102e;

            padding-bottom: 12px;

            margin-bottom: 15px;
        }

        .detail-panel .dept-header h3 {

            font-weight: 700;

            font-size: 1.2rem;

            color: #050A23;
        }

        .detail-panel .dept-header .code {

            color: #6c757d;

            font-size: 0.8rem;
        }

        /* ============================================================
           STATISTICS
           ============================================================ */

        .stats-grid {

            display: grid;

            grid-template-columns: 1fr 1fr 1fr;

            gap: 8px;

            margin: 12px 0;
        }

        .stat-item {

            background: #f8f9fa;

            padding: 10px;

            border-radius: 6px;

            text-align: center;
        }

        .stat-item .value {

            font-weight: 700;

            font-size: 1rem;

            color: #050A23;
        }

        .stat-item .label {

            font-size: 0.65rem;

            color: #6c757d;

            text-transform: uppercase;
        }

        /* ============================================================
           DETAILS
           ============================================================ */

        .details-text {

            font-size: 0.85rem;

            line-height: 1.6;

            margin-top: 12px;
        }

        .details-text .section-title {

            font-weight: 700;

            color: #050A23;

            margin-top: 12px;

            margin-bottom: 6px;
        }

        .top-projet {

            background: #f8f9fa;

            padding: 8px 12px;

            border-radius: 4px;

            margin-bottom: 6px;

            font-size: 0.8rem;
        }

        .top-projet .montant {

            font-weight: 600;

            color: #c8102e;
        }

        .etape-item {

            display: flex;

            justify-content: space-between;

            padding: 4px 8px;

            border-bottom: 1px solid #f1f3f5;

            font-size: 0.85rem;
        }

        .etape-item .count {

            font-weight: 600;

            color: #050A23;
        }

        /* ============================================================
           FOOTER
           ============================================================ */

        .footer {

            background-color: #050A23;

            color: white;

            padding: 12px 40px;

            display: flex;

            justify-content: space-between;

            align-items: center;
        }

        .footer .btn-exit {

            background: #c8102e;

            color: white;

            border: none;

            border-radius: 8px;

            padding: 8px 24px;

            font-weight: 600;

            cursor: pointer;

            text-decoration: none;

            transition: background 0.2s;
        }

        .footer .btn-exit:hover {

            background: #a00d24;
        }

        /* ============================================================
           INFO BADGE
           ============================================================ */

        .info-badge {

            display: inline-block;

            background: #e9ecef;

            padding: 2px 12px;

            border-radius: 12px;

            font-size: 0.75rem;

            color: #495057;
        }

        /* ============================================================
           LOADING
           ============================================================ */

        .loading-overlay {

            position: absolute;

            top: 0;

            left: 0;

            right: 0;

            bottom: 0;

            background: rgba(255,255,255,0.8);

            display: flex;

            align-items: center;

            justify-content: center;

            z-index: 1000;

            border-radius: 8px;
        }

        .loading-overlay .spinner {

            font-size: 2rem;

            animation: spin 1s linear infinite;
        }

        @keyframes spin {

            0% {
                transform: rotate(0deg);
            }

            100% {
                transform: rotate(360deg);
            }
        }

        /* ============================================================
           RESPONSIVE
           ============================================================ */

        @media (max-width: 992px) {

            .main-content {
                flex-direction: column;
            }

            .detail-panel {

                width: 100%;

                border-left: none;

                border-top: 2px solid #e2e8f0;

                max-height: 400px;
            }

            .filter-panel {
                padding: 12px 20px;
            }

            #map {
                height: 400px;
            }
        }

    </style>

</head>

<body>


<!-- ================================================================
     HEADER
     ================================================================ -->

<div class="header">

    <h1>
        🗺️ CARTE INTERACTIVE DES INVESTISSEMENTS PAR DÉPARTEMENT
    </h1>

    <p>
        Cliquez sur un département pour analyser les investissements en détail
    </p>

</div>


<!-- ================================================================
     FILTRES
     ================================================================ -->

<div class="filter-panel">

    <form
        method="get"
        id="filterForm"
        style="
            display:flex;
            align-items:center;
            gap:20px;
            flex-wrap:wrap;
            width:100%;
        "
    >

        <!-- ANNÉE FISCALE -->

        <div>

            <label for="anneeFiscale">
                Année Fiscale :
            </label>

            <select
                id="anneeFiscale"
                name="anneeFiscale"
                onchange="this.form.submit()"
            >

                <option
                    value="Toutes"
                    ${selectedAnnee == 'Toutes' ? 'selected' : ''}
                >
                    Toutes
                </option>

                <c:forEach
                    var="annee"
                    items="${anneesDisponibles}"
                >

                    <option
                        value="${annee}"
                        ${selectedAnnee == annee ? 'selected' : ''}
                    >
                        ${annee}
                    </option>

                </c:forEach>

            </select>

        </div>


        <!-- INDICATEUR -->

        <div>

            <label for="indicateur">
                Indicateur :
            </label>

            <select
                id="indicateur"
                name="indicateur"
                onchange="this.form.submit()"
            >

                <option
                    value="Montant alloué (millions Gdes)"
                    ${selectedIndicateur == 'Montant alloué (millions Gdes)' ? 'selected' : ''}
                >
                    Montant alloué
                </option>

                <option
                    value="Nombre de projets"
                    ${selectedIndicateur == 'Nombre de projets' ? 'selected' : ''}
                >
                    Nombre de projets
                </option>

                <option
                    value="Montant décaissé (millions Gdes)"
                    ${selectedIndicateur == 'Montant décaissé (millions Gdes)' ? 'selected' : ''}
                >
                    Montant décaissé
                </option>

                <option
                    value="Taux d'exécution (%)"
                    ${selectedIndicateur == "Taux d'exécution (%)" ? 'selected' : ''}
                >
                    Taux d'exécution
                </option>

            </select>

        </div>


        <!-- DÉPARTEMENT SÉLECTIONNÉ -->

        <input
            type="hidden"
            name="deptCode"
            id="deptCode"
            value="${selectedDept}"
        >


        <!-- BOUTON -->

        <button
            type="submit"
            class="btn btn-primary"
        >
            Appliquer
        </button>


        <!-- RÉINITIALISER -->

        <a
            href="${pageContext.request.contextPath}/ui-map-haiti"
            class="btn btn-secondary"
        >
            ↻ Réinitialiser
        </a>


        <!-- NOMBRE D'INVESTISSEMENTS -->

        <span class="info-badge">
            📊 ${dataCount} investissements
        </span>


        <!-- TOTAL -->

        <span class="info-badge">

            💰 Total:

            <fmt:formatNumber
                value="${totalNational / 1000000}"
                pattern="#,##0.0"
            />

            M Gdes

        </span>

    </form>

</div>


<!-- ================================================================
     CONTENU PRINCIPAL
     ================================================================ -->

<div class="main-content">


    <!-- ============================================================
         CARTE
         ============================================================ -->

    <div class="map-container">

        <div id="map"></div>

        <div
            class="loading-overlay"
            id="loadingOverlay"
        >

            <div class="spinner">
                ⏳
            </div>

        </div>

    </div>


    <!-- ============================================================
         PANNEAU DE DÉTAILS
         ============================================================ -->

    <div
        class="detail-panel"
        id="detailPanel"
    >

        <c:choose>

            <!-- ====================================================
                 DÉPARTEMENT SÉLECTIONNÉ
                 ==================================================== -->

            <c:when
                test="${not empty deptDetails and deptDetails.investsCount > 0}"
            >

                <div class="dept-header">

                    <h3>
                        ${deptDetails.libelle}
                    </h3>

                    <span class="code">
                        Code: ${deptDetails.code}
                    </span>

                </div>


                <!-- STATISTIQUES -->

                <div class="stats-grid">


                    <!-- MONTANT ALLOUÉ -->

                    <div class="stat-item">

                        <div class="value">

                            <fmt:formatNumber
                                value="${deptDetails.totalAlloue / 1000000}"
                                pattern="#,##0.0"
                            />

                        </div>

                        <div class="label">
                            Alloué (M Gdes)
                        </div>

                    </div>


                    <!-- TAUX EXÉCUTION -->

                    <div class="stat-item">

                        <div class="value">

                            <fmt:formatNumber
                                value="${deptDetails.tauxExec}"
                                pattern="#0.0"
                            />%

                        </div>

                        <div class="label">
                            Taux exécution
                        </div>

                    </div>


                    <!-- NOMBRE DE PROJETS -->

                    <div class="stat-item">

                        <div class="value">
                            ${deptDetails.investsCount}
                        </div>

                        <div class="label">
                            Projets
                        </div>

                    </div>

                </div>


                <!-- DÉTAILS -->

                <div class="details-text">


                    <!-- RÉPARTITION -->

                    <div class="section-title">
                        📊 RÉPARTITION PAR TYPE DE BUDGET
                    </div>


                    <c:forEach
                        var="etape"
                        items="${deptDetails.etapes}"
                    >

                        <div class="etape-item">

                            <span>
                                ${etape.key}
                            </span>

                            <span class="count">

                                ${etape.value}

                                projet${etape.value > 1 ? 's' : ''}

                            </span>

                        </div>

                    </c:forEach>


                    <!-- TOP 5 -->

                    <div class="section-title">
                        🏆 TOP 5 PROJETS
                    </div>


                    <c:forEach
                        var="projet"
                        items="${deptDetails.projets}"
                    >

                        <div class="top-projet">


                            <div>

                                ${projet.activite != null && !projet.activite.isEmpty()
                                    ? projet.activite
                                    : 'Projet'}

                                (${projet.projetId})

                            </div>


                            <div class="montant">

                                Alloué:

                                <fmt:formatNumber
                                    value="${projet.totalAllocations}"
                                    pattern="#,##0"
                                />

                                Gdes

                            </div>


                            <div
                                style="
                                    font-size:0.7rem;
                                    color:#6c757d;
                                "
                            >

                                Décaissé:

                                <fmt:formatNumber
                                    value="${projet.totalDecaissement}"
                                    pattern="#,##0"
                                />

                                Gdes

                            </div>


                        </div>

                    </c:forEach>


                </div>

            </c:when>


            <!-- ====================================================
                 AUCUN DÉPARTEMENT
                 ==================================================== -->

            <c:otherwise>

                <div class="dept-header">

                    <h3>
                        Sélectionnez un département
                    </h3>

                    <span class="code">
                        Cliquez sur une zone de la carte
                    </span>

                </div>


                <div
                    style="
                        color:#6c757d;
                        font-size:0.9rem;
                        margin-top:20px;
                        text-align:center;
                    "
                >

                    <div style="font-size:3rem;">
                        🗺️
                    </div>

                    <p style="margin-top:10px;">

                        Cliquez sur un département
                        pour voir les détails des investissements

                    </p>

                    <p
                        style="
                            font-size:0.8rem;
                            margin-top:10px;
                            color:#adb5bd;
                        "
                    >

                        Total:
                        ${dataCount}
                        investissements chargés

                    </p>

                </div>

            </c:otherwise>

        </c:choose>

    </div>

</div>


<!-- ================================================================
     FOOTER
     ================================================================ -->

<div class="footer">

    <div>
        DASIP - République d'Haïti
    </div>


    <a
        href="${pageContext.request.contextPath}/dashboard"
        class="btn-exit"
    >
        ⬅ RETOUR AU TABLEAU DE BORD
    </a>


    <div>

        Utilisateur:

        ${currentUser.nom}
        ${currentUser.prenom}

        (${currentUser.role})

    </div>

</div>


<!-- ================================================================
     LEAFLET JS
     ================================================================ -->

<script
    src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"
></script>


<!-- ================================================================
     DONNÉES JSON
     
     IMPORTANT :
     On place les données JSON dans des balises séparées.
     Cela évite le problème JSX et les problèmes d'apostrophes
     dans le GeoJSON.
     ================================================================ -->

<script
    type="application/json"
    id="geojsonData"
>${geojsonData}</script>


<script
    type="application/json"
    id="totalsData"
>${totalsJson}</script>


<!-- ================================================================
     JAVASCRIPT PRINCIPAL
     ================================================================ -->

<script>

    // ============================================================
    // VARIABLES
    // ============================================================

    var geojsonData = null;

    var totals = {};


    // ============================================================
    // RÉCUPÉRATION DU GEOJSON
    // ============================================================

    try {

        var geoJsonElement =
            document.getElementById('geojsonData');


        if (geoJsonElement) {

            var geoJsonStr =
                geoJsonElement.textContent.trim();


            if (geoJsonStr.length > 0) {

                geojsonData =
                    JSON.parse(geoJsonStr);

            }

        }


        if (!geojsonData) {

            geojsonData = {

                type: "FeatureCollection",

                features: []

            };

        }

    }
    catch (e) {

        console.error(
            'Erreur parsing GeoJSON:',
            e
        );


        geojsonData = {

            type: "FeatureCollection",

            features: []

        };

    }


    // ============================================================
    // RÉCUPÉRATION DES TOTAUX
    // ============================================================

    try {

        var totalsElement =
            document.getElementById('totalsData');


        if (totalsElement) {

            var totalsStr =
                totalsElement.textContent.trim();


            if (totalsStr.length > 0) {

                totals =
                    JSON.parse(totalsStr);

            }

        }


        if (!totals) {

            totals = {};

        }

    }
    catch (e) {

        console.error(
            'Erreur parsing totals:',
            e
        );

        totals = {};

    }


    // ============================================================
    // VARIABLES JSP
    // ============================================================

    var selectedDept =
        '${selectedDept != null ? selectedDept : ""}';


var selectedIndicateur = '${empty selectedIndicateur ? "Montant alloué (millions Gdes)" : selectedIndicateur}';


    // ============================================================
    // DEBUG
    // ============================================================

    console.log(
        '=== DÉBOGAGE MAP ==='
    );


    console.log(
        'GeoJSON features:',
        geojsonData &&
        geojsonData.features
            ? geojsonData.features.length
            : 0
    );


    console.log(
        'Totals keys:',
        Object.keys(totals)
    );


    console.log(
        'Selected dept:',
        selectedDept
    );


    console.log(
        'Selected indicateur:',
        selectedIndicateur
    );


    // ============================================================
    // CALCUL DES VALEURS MINIMUM / MAXIMUM
    // ============================================================

    var values =
        Object.values(totals);


    var maxVal =
        values.length > 0
            ? Math.max.apply(null, values)
            : 1;


    var minVal =
        values.length > 0
            ? Math.min.apply(null, values)
            : 0;


    // ============================================================
    // COULEUR DE LA CARTE
    // ============================================================

    function getColor(value) {

        if (maxVal === minVal) {

            return '#2ecc71';

        }


        var ratio =
            (value - minVal)
            /
            (maxVal - minVal);


        var r =
            Math.round(
                236 * (1 - ratio)
                +
                46 * ratio
            );


        var g =
            Math.round(
                46 * (1 - ratio)
                +
                204 * ratio
            );


        var b =
            Math.round(
                46 * (1 - ratio)
                +
                113 * ratio
            );


        return (
            'rgb('
            +
            r
            +
            ', '
            +
            g
            +
            ', '
            +
            b
            +
            ')'
        );

    }


    // ============================================================
    // INITIALISATION DE LA CARTE
    // ============================================================

    var map =
        L.map('map')
        .setView(
            [18.9712, -72.2852],
            8
        );


    // ============================================================
    // FOND DE CARTE
    // ============================================================

    L.tileLayer(

        'https://{s}.basemaps.cartocdn.com/light_all/{z}/{x}/{y}{r}.png',

        {

            attribution:
                '&copy; OpenStreetMap, &copy; CartoDB'

        }

    ).addTo(map);


    // ============================================================
    // CHARGEMENT DU GEOJSON
    // ============================================================

    if (

        geojsonData
        &&
        geojsonData.features
        &&
        geojsonData.features.length > 0

    ) {

        try {


            // ====================================================
            // CRÉATION DE LA COUCHE GEOJSON
            // ====================================================

            var geoJsonLayer =

                L.geoJSON(

                    geojsonData,

                    {


                        // ========================================
                        // STYLE DES DÉPARTEMENTS
                        // ========================================

                        style: function(feature) {


                            var code =

                                feature.properties.code
                                ||
                                feature.properties.departement
                                ||
                                feature.properties.nom
                                ||
                                feature.properties.id;


                            var value =
                                totals[code] || 0;


                            return {

                                fillColor:
                                    getColor(value),

                                weight: 2,

                                opacity: 1,

                                color: 'white',

                                fillOpacity: 0.7

                            };

                        },


                        // ========================================
                        // ÉVÉNEMENTS
                        // ========================================

                        onEachFeature:
                            function(feature, layer) {


                                // =================================
                                // CODE DÉPARTEMENT
                                // =================================

                                var code =

                                    feature.properties.code
                                    ||
                                    feature.properties.departement
                                    ||
                                    feature.properties.nom
                                    ||
                                    feature.properties.id;


                                // =================================
                                // NOM DÉPARTEMENT
                                // =================================

                                var name =

                                    feature.properties.nom
                                    ||
                                    feature.properties.departement
                                    ||
                                    feature.properties.libelle
                                    ||
                                    code;


                                // =================================
                                // VALEUR
                                // =================================

                                var value =
                                    totals[code] || 0;


                                // =================================
                                // TOOLTIP
                                // =================================

                                layer.bindTooltip(

                                    name
                                    +
                                    ': '
                                    +
                                    Number(value).toFixed(1)

                                );


                                // =================================
                                // CLIC
                                // =================================

                                layer.on(
                                    'click',
                                    function() {


                                        document
                                            .getElementById(
                                                'deptCode'
                                            )
                                            .value = code;


                                        document
                                            .getElementById(
                                                'filterForm'
                                            )
                                            .submit();

                                    }
                                );


                                // =================================
                                // SOURIS SUR LE DÉPARTEMENT
                                // =================================

                                layer.on(
                                    'mouseover',
                                    function() {

                                        this.setStyle({

                                            weight: 4,

                                            color: '#c8102e'

                                        });

                                    }
                                );


                                // =================================
                                // SOURIS QUITTE
                                // =================================

                                layer.on(
                                    'mouseout',
                                    function() {

                                        this.setStyle({

                                            weight: 2,

                                            color: 'white'

                                        });

                                    }
                                );

                            }

                    }

                )
                .addTo(map);


            // ====================================================
            // AJUSTEMENT DE LA CARTE
            // ====================================================

            if (
                geoJsonLayer.getBounds().isValid()
            ) {

                map.fitBounds(
                    geoJsonLayer.getBounds()
                );

            }


            // ====================================================
            // DÉPARTEMENT SÉLECTIONNÉ
            // ====================================================

            if (
                selectedDept
                &&
                selectedDept !== ''
            ) {


                geoJsonLayer.eachLayer(

                    function(layer) {


                        var code =

                            layer.feature.properties.code
                            ||
                            layer.feature.properties.departement
                            ||
                            layer.feature.properties.nom
                            ||
                            layer.feature.properties.id;


                        if (
                            String(code)
                            ===
                            String(selectedDept)
                        ) {


                            // ====================================
                            // METTRE EN ÉVIDENCE
                            // ====================================

                            layer.setStyle({

                                weight: 4,

                                color: '#c8102e',

                                fillOpacity: 0.9

                            });


                            // ====================================
                            // ZOOM
                            // ====================================

                            if (
                                layer.getBounds
                                &&
                                layer.getBounds().isValid()
                            ) {

                                map.fitBounds(
                                    layer.getBounds()
                                );

                            }

                        }

                    }

                );

            }


            // ====================================================
            // MASQUER LOADING
            // ====================================================

            document
                .getElementById(
                    'loadingOverlay'
                )
                .style.display = 'none';


        }
        catch (error) {


            console.error(
                'Erreur lors du chargement de la carte:',
                error
            );


            document
                .getElementById(
                    'loadingOverlay'
                )
                .innerHTML =
                    '❌ Erreur: '
                    +
                    error.message;

        }


    }
    else {


        // ========================================================
        // GEOJSON VIDE
        // ========================================================

        console.error(
            '❌ GeoJSON invalide ou vide'
        );


        document
            .getElementById(
                'loadingOverlay'
            )
            .innerHTML =
                '❌ Données GeoJSON invalides ou vides';

    }


    // ============================================================
    // LÉGENDE
    // ============================================================

    var legend =
        L.control({
            position: 'bottomright'
        });


    legend.onAdd =
        function() {


            var div =
                L.DomUtil.create(
                    'div',
                    'info legend'
                );


            div.style.background =
                'white';


            div.style.padding =
                '12px 16px';


            div.style.borderRadius =
                '8px';


            div.style.boxShadow =
                '0 2px 8px rgba(0,0,0,0.1)';


            div.style.fontSize =
                '12px';


            var labels = [

                'Faible',

                'Moyen',

                'Élevé',

                'Très élevé'

            ];


            var colors = [

                '#e74c3c',

                '#f39c12',

                '#2ecc71',

                '#27ae60'

            ];


            div.innerHTML =

                '<div style="font-weight:600;margin-bottom:4px;">'
                +
                selectedIndicateur
                +
                '</div>';


            for (
                var i = 0;
                i < colors.length;
                i++
            ) {


                div.innerHTML +=

                    '<div style="display:flex;align-items:center;gap:6px;margin:2px 0;">'
                    +

                    '<div style="width:16px;height:16px;background:'
                    +
                    colors[i]
                    +
                    ';border-radius:4px;"></div>'
                    +

                    '<span>'
                    +
                    labels[i]
                    +
                    '</span>'
                    +

                    '</div>';

            }


            return div;

        };


    // ============================================================
    // AJOUTER LA LÉGENDE À LA CARTE
    // ============================================================

    legend.addTo(map);


</script>


</body>

</html>