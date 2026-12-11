
import java.io.PrintWriter;
import java.util.Map;

public final class UIMap {

    private UIMap() {
        // Classe utilitaire
    }

    public static void render(PrintWriter out,
                              ThemeDefined theme,
                              ThemeConfig cfg,
                              String ctx,
                              User currentUser,
                              String deptCode,
                              String anneesOptions,
                              String selectedIndicateur,
                              int dataCount,
                              String totalsJson,
                              String allouesJson,
                              String autorisesJson,
                              String tauxJson,
                              String projetsJson) {

        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        // =====================================================
        // COULEURS DU THEME
        // =====================================================

        String primary = cfg.get("primary");

        String mapLow = ThemeConfig.eclaircir(
                primary, dark ? 0.10 : 0.75);

        String mapHigh = dark
                ? ThemeConfig.eclaircir(primary, 0.35)
                : ThemeConfig.assombrir(primary, 0.25);

        String mapEmpty = cfg.get("surface-alt");
        String mapStroke = cfg.get("card-bg");
        String mapSel = cfg.get("accent");
        String mapSelStroke = cfg.get("accent-active");

        String context = MapHaitiOthers.esc(ctx);

        // =====================================================
        // HEAD
        // =====================================================

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\""
                + cfg.getMode().name().toLowerCase() + "\">");

        out.println("<head>");

        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");

        out.println("<title>DASIP - Carte nationale des investissements</title>");

        out.println("<link rel=\"stylesheet\" href=\"https://unpkg.com/leaflet@1.9.4/dist/leaflet.css\">");

        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");

        printStyles(out, theme);

        out.println("</head>");
        out.println("<body>");

        out.println("<div class=\"app-container\">");

        // =====================================================
        // FILTRES
        // =====================================================

        out.println("<section class=\"filters-section\">");

        out.println("<form method=\"GET\" id=\"filterForm\" action=\""
                + context + "/ui-map-haiti-direct\" class=\"filters-row\">");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"anneeFiscale\">Année fiscale</label>");
        out.println("<select id=\"anneeFiscale\" name=\"anneeFiscale\" class=\"auto-filter\">");
        out.println(anneesOptions);
        out.println("</select>");
        out.println("</div>");

        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"indicateur\">Indicateur</label>");
        out.println("<select id=\"indicateur\" name=\"indicateur\" class=\"auto-filter\">");

        printIndicateurOption(out,
                "Montant alloué (millions Gdes)",
                "Montant alloué",
                selectedIndicateur);

        printIndicateurOption(out,
                "Nombre de projets",
                "Nombre de projets",
                selectedIndicateur);

        printIndicateurOption(out,
                "Montant décaissé (millions Gdes)",
                "Montant décaissé",
                selectedIndicateur);

        printIndicateurOption(out,
                "Taux d'exécution (%)",
                "Taux d'exécution",
                selectedIndicateur);

        out.println("</select>");
        out.println("</div>");

        out.println("<input type=\"hidden\" name=\"deptCode\" id=\"deptCode\" value=\""
                + MapHaitiOthers.esc(deptCode) + "\">");

        out.println("<div class=\"filter-buttons\">");

        out.println("<a href=\"" + context
                + "/ui-map-haiti-direct\" class=\"btn-filter btn-filter-secondary\">"
                + "Réinitialiser</a>");

        out.println("</div>");

        out.println("<div class=\"header-actions\">");

        out.println("<span class=\"info-badge\">📊 "
                + dataCount + " investissements</span>");

        out.println("<a href=\"" + context
                + "/ui-investissements\" class=\"btn btn-ghost\">"
                + "📋 Investissements</a>");

        out.println("<a href=\"" + context
                + "/dashboard\" class=\"btn btn-ghost\">"
                + "← Dashboard</a>");

        out.println("</div>");

        out.println("</form>");
        out.println("</section>");

        // =====================================================
        // SECTION CARTE
        // =====================================================

        out.println("<div class=\"section\">");

        out.println("<div class=\"section-header\">");

        out.println("<h2>🗺️ Carte administrative des investissements</h2>");

        out.println("<span class=\"results-count\">"
                + "Sélectionnez un département ou le Territoire National"
                + "</span>");

        out.println("</div>");

        out.println("<div class=\"section-body map-layout\">");

        out.println("<aside class=\"slicer-panel\" id=\"slicerPanel\"></aside>");

        out.println("<div class=\"map-container\">");

        out.println("<div id=\"map\"></div>");

        out.println("<div class=\"loading-overlay\" id=\"loadingOverlay\">");

        out.println("<div class=\"spinner\"></div>");
        out.println("<div class=\"loading-text\">Chargement de la carte…</div>");

        out.println("</div>");
        out.println("</div>");
        out.println("</div>");
        out.println("</div>");

        // =====================================================
        // FOOTER
        // =====================================================

        out.println("<div class=\"page-footer\">");

        String nom = MapHaitiOthers.safe(
                currentUser.getNom(), "");

        String prenom = MapHaitiOthers.safe(
                currentUser.getPrenom(), "");

        out.println("<span>Connecté : <strong>"
                + MapHaitiOthers.esc(nom) + " "
                + MapHaitiOthers.esc(prenom)
                + "</strong></span>");

        out.println("<span>DASIP - République d'Haïti</span>");

        out.println("</div>");

        out.println("</div>");

        // =====================================================
        // SCRIPTS
        // =====================================================

        out.println("<script src=\"https://unpkg.com/leaflet@1.9.4/dist/leaflet.js\"></script>");

        out.println("<script>");

        out.println("'use strict';");

        // =====================================================
        // DONNEES
        // =====================================================

        out.println("var totals = " + safeJson(totalsJson) + ";");
        out.println("var allouesMap = " + safeJson(allouesJson) + ";");
        out.println("var autorisesMap = " + safeJson(autorisesJson) + ";");
        out.println("var tauxMap = " + safeJson(tauxJson) + ";");
        out.println("var projetsMap = " + safeJson(projetsJson) + ";");

        out.println("var currentSelectedDept = '"
                + MapHaitiOthers.escapeJs(
                        deptCode == null ? "" : deptCode.trim())
                + "';");

        out.println("var geojsonData = null;");
        out.println("var geojsonLayer = null;");
        out.println("var map = null;");

        out.println("var GEOJSON_URL = '"
                + MapHaitiOthers.escapeJs(
                        ctx + MapHaitiDirectServlet.GEOJSON_URL)
                + "';");

        // =====================================================
        // THEME
        // =====================================================

        out.println("var THEME = {");

        out.println("  low: '" + MapHaitiOthers.escapeJs(mapLow) + "',");
        out.println("  high: '" + MapHaitiOthers.escapeJs(mapHigh) + "',");
        out.println("  empty: '" + MapHaitiOthers.escapeJs(mapEmpty) + "',");
        out.println("  stroke: '" + MapHaitiOthers.escapeJs(mapStroke) + "',");
        out.println("  sel: '" + MapHaitiOthers.escapeJs(mapSel) + "',");
        out.println("  selStroke: '" + MapHaitiOthers.escapeJs(mapSelStroke) + "'");

        out.println("};");

        // =====================================================
        // COULEURS FIXES DES DEPARTEMENTS
        // =====================================================

        out.println("var DEPT_COLORS = {");

        out.println("  '01': '#2563EB',"); // Artibonite
        out.println("  '02': '#16A34A',"); // Centre
        out.println("  '03': '#9333EA',"); // Grand'Anse
        out.println("  '04': '#EA580C',"); // Nippes
        out.println("  '05': '#0891B2',"); // Nord
        out.println("  '06': '#DB2777',"); // Nord-Est
        out.println("  '07': '#CA8A04',"); // Nord-Ouest
        out.println("  '08': '#DC2626',"); // Ouest
        out.println("  '09': '#0D9488',"); // Sud
        out.println("  '10': '#6366F1'");  // Sud-Est

        out.println("};");

        // =====================================================
        // GEOJSON -> CODE
        // =====================================================

        StringBuilder sb = new StringBuilder();

        boolean first = true;

        for (Map.Entry<String, String> e
                : Constantes.GEOJSON_TO_CODE.entrySet()) {

            if (!first) {
                sb.append(",");
            }

            first = false;

            sb.append("'")
                    .append(MapHaitiOthers.escapeJs(e.getKey()))
                    .append("':'")
                    .append(MapHaitiOthers.escapeJs(e.getValue()))
                    .append("'");
        }

        out.println("var GEOJSON_TO_CODE = {" + sb + "};");

        // =====================================================
        // DEPARTEMENTS
        // =====================================================

        out.println("var allDepartments = [");

        for (Map.Entry<String, String> entry
                : Constantes.DEPARTEMENTS.entrySet()) {

            if ("00".equals(entry.getKey())) {
                continue;
            }

            out.println("  { code: '"
                    + MapHaitiOthers.escapeJs(entry.getKey())
                    + "', libelle: '"
                    + MapHaitiOthers.escapeJs(entry.getValue())
                    + "', geo: true },");
        }

        out.println("  { code: '00', libelle: 'Territoire National', geo: false }");

        out.println("];");

        // =====================================================
        // HELPERS
        // =====================================================

        out.println("function escHtml(s) {");

        out.println("  return String(s == null ? '' : s)");
        out.println("    .replace(/&/g,'&amp;')");
        out.println("    .replace(/</g,'&lt;')");
        out.println("    .replace(/>/g,'&gt;')");
        out.println("    .replace(/\"/g,'&quot;')");
        out.println("    .replace(/'/g,'&#39;');");

        out.println("}");

        // =====================================================
        // NORMALISATION DES CODES
        // =====================================================

        out.println("function normaliserCodeDept(raw) {");

        out.println("  if (raw == null) return null;");

        out.println("  var s = String(raw).trim();");

        out.println("  if (!s) return null;");

        out.println("  var upper = s.toUpperCase();");

        out.println("  if (/^HT\\d{2}$/.test(upper)) {");
        out.println("    return GEOJSON_TO_CODE[upper] || null;");
        out.println("  }");

        out.println("  if (/^\\d{2}$/.test(s)) {");
        out.println("    return allDepartments.some(function(d) { return d.code === s && d.code !== '00'; }) ? s : null;");
        out.println("  }");

        out.println("  if (/^\\d$/.test(s)) {");
        out.println("    var code = '0' + s;");
        out.println("    return allDepartments.some(function(d) { return d.code === code; }) ? code : null;");
        out.println("  }");

        out.println("  return null;");

        out.println("}");

        // =====================================================
        // IDENTIFICATION DEPARTEMENT
        // =====================================================

        out.println("function getDepartmentCode(feature) {");

        out.println("  var props = feature.properties || {};");

        out.println("  var raw = props.adm1_pcode || props.ADM1_PCODE ||");
        out.println("            props.adm1Pcode || props.code ||");
        out.println("            props.CODE || props.id || '';");

        out.println("  var code = normaliserCodeDept(raw);");

        out.println("  if (code) return code;");

        out.println("  var nom = props.adm1_name || props.nom || props.name || '';");

        out.println("  var found = allDepartments.find(function(d) {");
        out.println("    return d.code !== '00' &&");
        out.println("      d.libelle.toLowerCase() === String(nom).trim().toLowerCase();");
        out.println("  });");

        out.println("  return found ? found.code : null;");

        out.println("}");

        // =====================================================
        // LIBELLE
        // =====================================================

        out.println("function getLibelleFromFeature(feature, code) {");

        out.println("  var found = allDepartments.find(function(d) {");
        out.println("    return d.code === code;");
        out.println("  });");

        out.println("  if (found) return found.libelle;");

        out.println("  var props = feature.properties || {};");

        out.println("  return props.adm1_name || props.nom || props.name || 'Département inconnu';");

        out.println("}");

        // =====================================================
        // FORMATAGE
        // =====================================================

        out.println("function formatNumber(v) {");

        out.println("  var n = Number(v);");

        out.println("  if (!Number.isFinite(n)) n = 0;");

        out.println("  return n.toLocaleString('fr-FR', {");
        out.println("    minimumFractionDigits: 2,");
        out.println("    maximumFractionDigits: 2");
        out.println("  });");

        out.println("}");

        out.println("function formatInteger(v) {");

        out.println("  var n = Number(v);");

        out.println("  if (!Number.isFinite(n)) n = 0;");

        out.println("  return Math.round(n).toLocaleString('fr-FR');");

        out.println("}");

        // =====================================================
        // POPUP DES INFORMATIONS
        // =====================================================

        out.println("function buildDepartmentPopup(code) {");
        out.println("  var national = code === '00';");
        out.println("  var found = allDepartments.find(function(d) { return d.code === code; });");
        out.println("  var title = national ? 'Territoire National' : (found ? found.libelle : 'Département');");
        out.println("  return '<div class=\"map-popup\">' +");
        out.println("    '<h4>' + (national ? '🇭🇹 ' : '📍 ') + escHtml(title) + '</h4>' +");
        out.println("    '<div class=\"metric-row\"><span class=\"metric-label\">Montant alloué</span><span class=\"metric-value\">' + formatNumber(allouesMap[code] || 0) + ' Gdes</span></div>' +");
        out.println("    '<div class=\"metric-row\"><span class=\"metric-label\">Montant autorisé</span><span class=\"metric-value\">' + formatNumber(autorisesMap[code] || 0) + ' Gdes</span></div>' +");
        out.println("    '<div class=\"metric-row\"><span class=\"metric-label\">Taux d\\'exécution</span><span class=\"metric-value\">' + formatNumber(tauxMap[code] || 0) + ' %</span></div>' +");
        out.println("    '<div class=\"metric-row\"><span class=\"metric-label\">Nombre de projets</span><span class=\"metric-value\">' + formatInteger(projetsMap[code] || 0) + '</span></div>' +");
        out.println("  '</div>';");
        out.println("}");

        // =====================================================
        // COULEUR DEPARTEMENT
        // =====================================================

        out.println("function getDepartmentColor(code) {");

        out.println("  return DEPT_COLORS[code] || '#94A3B8';");

        out.println("}");

        // =====================================================
        // STYLE DEPARTEMENT
        // =====================================================

        out.println("function styleFor(code, selected, nationalSelected) {");

        out.println("  var color = getDepartmentColor(code);");

        out.println("  return {");

        out.println("    fillColor: color,");

        out.println("    color: selected ? THEME.selStroke : THEME.stroke,");

        out.println("    weight: selected ? 4 : (nationalSelected ? 2.5 : 1.5),");

        out.println("    fillOpacity: selected ? 1 : 0.85,");

        out.println("    opacity: 1");

        out.println("  };");

        out.println("}");

        // =====================================================
        // SELECTION
        // =====================================================

        out.println("function selectDepartment(code) {");

        out.println("  if (code !== '00' && code !== '') {");

        out.println("    var exists = allDepartments.some(function(d) {");
        out.println("      return d.code === code && d.code !== '00';");
        out.println("    });");

        out.println("    if (!exists) return;");

        out.println("  }");

        out.println("  currentSelectedDept = code || '';");

        out.println("  var input = document.getElementById('deptCode');");

        out.println("  if (input) input.value = currentSelectedDept;");

        out.println("  updateMapSelection(currentSelectedDept);");

        out.println("  renderSlicer();");

        out.println("  mettreAJourURL(currentSelectedDept);");

        out.println("}");

        // =====================================================
        // URL
        // =====================================================

        out.println("function mettreAJourURL(code) {");

        out.println("  if (!window.history || !window.history.replaceState) return;");

        out.println("  var url = new URL(window.location.href);");

        out.println("  if (code) {");
        out.println("    url.searchParams.set('deptCode', code);");
        out.println("  } else {");
        out.println("    url.searchParams.delete('deptCode');");
        out.println("  }");

        out.println("  window.history.replaceState({}, '', url.toString());");

        out.println("}");

        // =====================================================
        // MISE A JOUR VISUELLE
        // =====================================================

        out.println("function updateMapSelection(code) {");

        out.println("  if (!geojsonLayer) return;");

        out.println("  var nationalSelected = (code === '00');");

        out.println("  geojsonLayer.eachLayer(function(layer) {");

        out.println("    var layerCode = getDepartmentCode(layer.feature);");

        out.println("    var isSelected = (code !== '00' && code !== '' && layerCode === code);");

        out.println("    layer.setStyle(styleFor(");
        out.println("      layerCode,");
        out.println("      isSelected,");
        out.println("      nationalSelected");
        out.println("    ));");

        out.println("    if (isSelected && layer.bringToFront) {");
        out.println("      layer.bringToFront();");
        out.println("    }");

        out.println("  });");

        out.println("}");

        // =====================================================
        // PANNEAU LATERAL
        // =====================================================

        out.println("function renderSlicer() {");

        out.println("  var panel = document.getElementById('slicerPanel');");

        out.println("  if (!panel) return;");

        out.println("  var detailsHtml = '';");

        out.println("  if (currentSelectedDept !== '') {");

        out.println("    var foundDept = allDepartments.find(function(d) {");
        out.println("      return d.code === currentSelectedDept;");
        out.println("    });");

        out.println("    var deptName = foundDept ? foundDept.libelle : 'Département';");

        out.println("    var national = currentSelectedDept === '00';");

        out.println("    var icon = national ? '🇭🇹' : '📍';");

        out.println("    detailsHtml = '<div class=\"card-details\">' +");

        out.println("      '<h4>' + icon + ' ' + escHtml(deptName) + '</h4>' +");

        out.println("      '<div class=\"metric-row\"><span class=\"metric-label\">Montant alloué</span><span class=\"metric-value\">' + formatNumber(allouesMap[currentSelectedDept] || 0) + ' Gdes</span></div>' +");

        out.println("      '<div class=\"metric-row\"><span class=\"metric-label\">Montant autorisé</span><span class=\"metric-value\">' + formatNumber(autorisesMap[currentSelectedDept] || 0) + ' Gdes</span></div>' +");

        out.println("      '<div class=\"metric-row\"><span class=\"metric-label\">Taux d\\'exécution</span><span class=\"metric-value\">' + formatNumber(tauxMap[currentSelectedDept] || 0) + ' %</span></div>' +");

        out.println("      '<div class=\"metric-row\"><span class=\"metric-label\">Nombre de projets</span><span class=\"metric-value\">' + formatInteger(projetsMap[currentSelectedDept] || 0) + '</span></div>' +");

        out.println("      '</div>';");

        out.println("  }");

        out.println("  var html = '<div class=\"dept-header\"><h3>Départements</h3><span>Chaque département possède sa couleur</span></div>';");

        out.println("  html += detailsHtml;");

        out.println("  html += '<div class=\"dept-list\">';");

        // National en premier

        out.println("  var isNat = currentSelectedDept === '00';");

        out.println("  html += '<div class=\"dept-item national' + (isNat ? ' selected' : '') + '\" onclick=\"selectDepartment(\\'00\\')\">' +");

        out.println("    '<span class=\"dept-name\">🇭🇹 Territoire National</span>' +");

        out.println("    '<span class=\"dept-code\">Code : 00</span></div>';");

        // Départements

        out.println("  allDepartments.forEach(function(dept) {");

        out.println("    if (dept.code === '00') return;");

        out.println("    var isSel = dept.code === currentSelectedDept;");

        out.println("    var color = getDepartmentColor(dept.code);");

        out.println("    html += '<div class=\"dept-item' + (isSel ? ' selected' : '') + '\" onclick=\"selectDepartment(\\'' + dept.code + '\\')\">' +");

        out.println("      '<span class=\"dept-name\"><span class=\"dept-color\" style=\"background:' + color + '\"></span>' + escHtml(dept.libelle) + '</span>' +");

        out.println("      '<span class=\"dept-code\">' + dept.code + '</span></div>';");

        out.println("  });");

        out.println("  html += '</div>';");

        out.println("  panel.innerHTML = html;");

        out.println("}");

        // =====================================================
        // INITIALISATION CARTE
        // =====================================================

        out.println("function initCarte() {");

        out.println("  if (typeof L === 'undefined') {");
        out.println("    throw new Error('Leaflet indisponible');");
        out.println("  }");

        out.println("  map = L.map('map', {");

        out.println("    zoomControl: true,");
        out.println("    attributionControl: false,");

        out.println("    scrollWheelZoom: true,");

        out.println("    minZoom: 6,");

        out.println("    maxZoom: 13");

        out.println("  });");

        // GeoJSON

        out.println("  geojsonLayer = L.geoJSON(geojsonData, {");

        out.println("    bubblingMouseEvents: false,");

        out.println("    filter: function(feature) {");

        out.println("      return getDepartmentCode(feature) !== null;");

        out.println("    },");

        out.println("    style: function(feature) {");
        out.println("      var code = getDepartmentCode(feature);");
        out.println("      var nationalSelected = currentSelectedDept === '00';");
        out.println("      var selected = currentSelectedDept !== '' &&");
        out.println("                     !nationalSelected &&");
        out.println("                     code === currentSelectedDept;");
        out.println("      return styleFor(code, selected, nationalSelected);");
        out.println("    },");
        out.println("    onEachFeature: function(feature, layer) {");
        out.println("      var code = getDepartmentCode(feature);");
        out.println("      if (!code) return;");
        out.println("      layer.on('click', function(e) {");

        out.println("        if (e && e.originalEvent) {");
        out.println("          L.DomEvent.stopPropagation(e.originalEvent);");
        out.println("        }");

        out.println("        selectDepartment(code);");
        out.println("        layer.bindPopup(buildDepartmentPopup(code), {");
        out.println("          closeButton: true,");
        out.println("          maxWidth: 320");
        out.println("        }).openPopup();");

        out.println("      });");

        out.println("      layer.bindTooltip(getLibelleFromFeature(feature, code));");

        out.println("    }");

        out.println("  }).addTo(map);");

        // Diagnostic

        // Cadrage national

        out.println("  var bounds = geojsonLayer.getBounds();");

        out.println("  if (!bounds.isValid()) {");
        out.println("    throw new Error('Les limites géographiques du GeoJSON sont invalides');");
        out.println("  }");

        out.println("  map.fitBounds(bounds, {");
        out.println("    padding: [25, 25],");
        out.println("    maxZoom: 8");
        out.println("  });");

        // Clic hors polygone = National

        out.println("  map.on('click', function(e) {");
        out.println("    selectDepartment('00');");
        out.println("    L.popup({ closeButton: true, maxWidth: 320 })");
        out.println("      .setLatLng(e.latlng)");
        out.println("      .setContent(buildDepartmentPopup('00'))");
        out.println("      .openOn(map);");
        out.println("  });");

        out.println("  renderSlicer();");

        out.println("  updateMapSelection(currentSelectedDept);");

        out.println("  document.getElementById('loadingOverlay').style.display = 'none';");

        out.println("  setTimeout(function() {");
        out.println("    map.invalidateSize();");
        out.println("    map.fitBounds(bounds, { padding: [25, 25], maxZoom: 8 });");
        out.println("  }, 200);");

        out.println("}");

        // =====================================================
        // CHARGEMENT GEOJSON
        // =====================================================

        out.println("function chargerGeoJsonEtInitialiser() {");

        out.println("  fetch(GEOJSON_URL, { cache: 'no-store' })");

        out.println("    .then(function(r) {");

        out.println("      if (!r.ok) {");
        out.println("        throw new Error('HTTP ' + r.status + ' sur ' + GEOJSON_URL);");
        out.println("      }");

        out.println("      return r.text();");

        out.println("    })");

        out.println("    .then(function(text) {");

        out.println("      try {");

        out.println("        geojsonData = JSON.parse(text);");

        out.println("      } catch(e) {");

        out.println("        throw new Error('JSON.parse échoué : ' + e.message);");

        out.println("      }");

        out.println("      if (!geojsonData || !Array.isArray(geojsonData.features)) {");

        out.println("        throw new Error('Aucune feature GeoJSON valide');");

        out.println("      }");

        out.println("      initCarte();");

        out.println("    })");

        out.println("    .catch(function(err) {");

        out.println("      document.getElementById('loadingOverlay').innerHTML =");

        out.println("        '<div class=\"load-error\"><b>❌ Impossible de charger le GeoJSON</b><br><br>' +");
        out.println("        escHtml(err.message) +");
        out.println("        '<br><br><small>URL : ' + escHtml(GEOJSON_URL) + '</small></div>';");

        out.println("    });");

        out.println("}");

        // =====================================================
        // FILTRES AUTOMATIQUES
        // =====================================================

        out.println("document.addEventListener('DOMContentLoaded', function() {");

        out.println("  var form = document.getElementById('filterForm');");

        out.println("  document.querySelectorAll('.auto-filter').forEach(function(sel) {");

        out.println("    sel.addEventListener('change', function() {");

        out.println("      if (form) form.submit();");

        out.println("    });");

        out.println("  });");

        out.println("});");

        out.println("chargerGeoJsonEtInitialiser();");

        out.println("</script>");

        out.println("</body>");
        out.println("</html>");
    }

    // =========================================================
    // JSON SECURISE
    // =========================================================

    private static String safeJson(String json) {

        if (json == null || json.isBlank()) {
            return "{}";
        }

        return json.replace("</", "<\\/");
    }

    // =========================================================
    // OPTION INDICATEUR
    // =========================================================

    private static void printIndicateurOption(PrintWriter out,
                                              String value,
                                              String label,
                                              String selected) {

        out.println("<option value=\""
                + MapHaitiOthers.esc(value)
                + "\""
                + (value.equals(selected) ? " selected" : "")
                + ">"
                + MapHaitiOthers.esc(label)
                + "</option>");
    }

    // =========================================================
    // STYLES
    // =========================================================

    private static void printStyles(PrintWriter out,
                                    ThemeDefined theme) {

        out.println("<style>");

        out.println("*{box-sizing:border-box;margin:0;padding:0;}");

        out.println(":root{");
        out.print(MapHaitiOthers.buildCssVars(theme));
        out.println("}");

        out.println("html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px;}");

        out.println(".app-container{display:flex;flex-direction:column;height:100vh;width:100%;padding:10px 16px 8px;gap:8px;}");

        // FILTRES

        out.println(".header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto;}");

        out.println(".btn{display:inline-flex;align-items:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;white-space:nowrap;}");

        out.println(".btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow);}");

        out.println(".info-badge{background:var(--primaire-leger);color:var(--primaire);padding:4px 12px;border-radius:50px;font-size:11px;font-weight:700;border:1px solid var(--border);}");

        out.println(".filters-section{flex-shrink:0;}");

        out.println(".filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);}");

        out.println(".filter-field{display:flex;flex-direction:column;gap:3px;flex:0 1 200px;min-width:140px;}");

        out.println(".filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:0.5px;}");

        out.println(".filter-field select{padding:7px 9px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;cursor:pointer;}");

        out.println(".filter-buttons{display:flex;gap:8px;align-items:center;}");

        out.println(".btn-filter{display:inline-flex;align-items:center;justify-content:center;padding:8px 14px;border-radius:9px;font-family:inherit;font-size:11.5px;font-weight:800;cursor:pointer;text-decoration:none;white-space:nowrap;text-transform:uppercase;}");

        out.println(".btn-filter-secondary{background:var(--card);color:var(--primaire);border:1.5px solid var(--primaire);}");

        // SECTION

        out.println(".section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}");

        out.println(".section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0;}");

        out.println(".section-header h2{font-size:13.5px;font-weight:700;}");

        out.println(".results-count{background:color-mix(in srgb,var(--text-on-primary) 20%,transparent);padding:2px 10px;border-radius:50px;font-size:11px;font-weight:700;}");

        out.println(".section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0;}");

        // DISPOSITION

        out.println(".map-layout{display:flex;overflow:hidden;height:100%;}");

        out.println(".slicer-panel{width:340px;flex-shrink:0;background:var(--card);border-right:1px solid var(--border);padding:14px;overflow-y:auto;display:flex;flex-direction:column;gap:12px;}");

        out.println(".dept-header{border-bottom:2px solid var(--primaire);padding-bottom:8px;display:flex;flex-direction:column;gap:2px;}");

        out.println(".dept-header h3{font-size:14px;color:var(--text);}");

        out.println(".dept-header span{font-size:11px;color:var(--muted);}");

        // INDICATEURS

        out.println(".card-details{background:var(--bg-alt);border:1px solid var(--border);border-radius:10px;padding:12px;box-shadow:0 2px 0 var(--border);}");

        out.println(".card-details h4{font-size:13px;color:var(--text);margin-bottom:10px;border-bottom:1px dashed var(--border);padding-bottom:6px;}");

        out.println(".metric-row{display:flex;justify-content:space-between;gap:8px;margin-bottom:7px;font-size:12px;}");

        out.println(".metric-label{color:var(--muted);font-weight:500;}");

        out.println(".metric-value{color:var(--text);font-weight:700;font-variant-numeric:tabular-nums;text-align:right;}");

        // LISTE DEPARTEMENTS

        out.println(".dept-list{display:flex;flex-direction:column;gap:6px;}");

        out.println(".dept-item{display:flex;align-items:center;justify-content:space-between;padding:8px 10px;border-radius:8px;cursor:pointer;border:1px solid var(--border);background:var(--bg);transition:transform .15s ease,background .15s ease,border-color .15s ease;}");

        out.println(".dept-item:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px);}");

        out.println(".dept-item.national{background:var(--primaire-leger);border-color:var(--primaire);}");

        out.println(".dept-item.selected{background:color-mix(in srgb,var(--secondaire) 20%,var(--card));border-color:var(--secondaire);}");

        out.println(".dept-name{display:flex;align-items:center;gap:8px;font-weight:600;font-size:12.5px;color:var(--text);}");

        out.println(".dept-code{font-size:11px;color:var(--muted);}");

        out.println(".dept-color{display:inline-block;width:13px;height:13px;flex-shrink:0;border-radius:4px;border:1px solid rgba(0,0,0,.15);}");

        // CARTE

        out.println(".map-container{flex:1 1 auto;position:relative;min-width:0;min-height:0;padding:8px;background:var(--card);}");

        out.println("#map{width:100%;height:100%;min-height:420px;border-radius:10px;background:var(--bg-alt);border:1px solid var(--border);}");

        out.println(".loading-overlay{position:absolute;inset:8px;background:color-mix(in srgb,var(--card) 92%,transparent);display:flex;flex-direction:column;align-items:center;justify-content:center;z-index:1000;border-radius:10px;}");

        out.println(".loading-text{margin-top:10px;color:var(--muted);}");

        out.println(".spinner{border:4px solid var(--border);border-top:4px solid var(--primaire);border-radius:50%;width:40px;height:40px;animation:spin 1s linear infinite;}");

        out.println("@keyframes spin{0%{transform:rotate(0deg);}100%{transform:rotate(360deg);}}");

        // LEAFLET

        out.println(".leaflet-container{font-family:inherit;background:var(--bg-alt);}");

        out.println(".leaflet-tooltip{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 8px var(--shadow);font-weight:600;}");
        out.println(".leaflet-popup-content-wrapper{background:var(--card);color:var(--text);border:1px solid var(--border);border-radius:10px;box-shadow:0 8px 24px var(--shadow);}");
        out.println(".leaflet-popup-tip{background:var(--card);}");
        out.println(".leaflet-popup-close-button{color:var(--muted)!important;font-size:18px!important;}");
        out.println(".map-popup{min-width:260px;padding:4px 2px;}");
        out.println(".map-popup h4{margin:0 0 8px;font-size:14px;color:var(--primaire);}");

        // FOOTER

        out.println(".page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0;}");


        out.println(".load-error{padding:20px;color:var(--text);max-width:500px;overflow-wrap:anywhere;}");

        // RESPONSIVE

        out.println("@media(max-width:800px){");

        out.println("  .app-container{height:auto;min-height:100vh;}");

        out.println("  .map-layout{flex-direction:column;height:auto;}");

        out.println("  .slicer-panel{width:100%;max-height:350px;border-right:none;border-bottom:1px solid var(--border);}");

        out.println("  .map-container{height:550px;flex:none;}");

        out.println("  #map{height:100%;}");

        out.println("}");

        out.println("</style>");
    }
}
