import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

public class UITableauDonnees {

    private static final NumberFormat FMT_MONEY;
    static {
        FMT_MONEY = NumberFormat.getInstance(Locale.US);
        FMT_MONEY.setMinimumFractionDigits(2);
        FMT_MONEY.setMaximumFractionDigits(2);
        FMT_MONEY.setGroupingUsed(true);
    }

    // ============================================================
    //  POINT D'ENTRÉE — rétro-compat (thème par défaut)
    // ============================================================
    public static String generatePage(List<Investissement> projets,
                                      String contextPath,
                                      boolean canImport,
                                      String csrfToken) {
        return generatePage(projets, contextPath, canImport, csrfToken,
                ThemeDefined.parDefaut());
    }

    // ============================================================
    //  POINT D'ENTRÉE — thème résolu dynamiquement
    // ============================================================
  public static String generatePage(List<Investissement> projets,
                                  String contextPath,
                                  boolean canImport,
                                  String csrfToken,
                                  ThemeDefined theme) {
    if (contextPath == null) contextPath = "";
    if (csrfToken == null) csrfToken = "";
    if (theme == null) theme = ThemeDefined.parDefaut();

    StringBuilder sb = new StringBuilder(16384);

    // ==================== HEAD ====================
    sb.append("<!DOCTYPE html><html lang='fr'><head>");
    sb.append("<meta charset='UTF-8'>");
    sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
    sb.append("<meta name='robots' content='noindex, nofollow'>");
    sb.append("<meta http-equiv='X-Content-Type-Options' content='nosniff'>");
    sb.append("<meta http-equiv='Referrer-Policy' content='no-referrer'>");
    sb.append("<title>DASIP - Tableau des Données</title>");
    sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap' rel='stylesheet'>");
    sb.append("<style>").append(getStyles(theme)).append("</style>");
    sb.append("</head><body>");

    // ==================== LAYOUT PLEIN ÉCRAN ====================
    sb.append("<div class='app-shell'>");

    // ---------- TOOLBAR ----------
    sb.append("<header class='app-toolbar'>");

    // Recherche
    sb.append("<div class='search-wrapper'>");
    sb.append("<span class='search-icon'>🔍</span>");
    sb.append("<input type='text' id='searchInput' class='search-input' ")
      .append("placeholder='Recherche instantanée (Projet ID, Libellé, Bailleur, Département...)' ")
      .append("autocomplete='off' autofocus>");
    sb.append("<button type='button' id='clearBtn' class='clear-btn' ")
      .append("title='Effacer la recherche'>✕</button>");
    sb.append("</div>");

    // Filtres dynamiques
    sb.append("<div class='filters-inline'>");
    sb.append(buildFilterSelect("exercice", "Exercice",
            extraireValeurs(projets, Investissement::getExerciceFiscal)));

    // ✅ Multi-bailleurs : on collecte tous les sigles de la liste
    sb.append(buildFilterSelect("bailleur", "Bailleur",
            extraireBailleurs(projets)));

    sb.append(buildFilterSelect("departement", "Département",
            extraireLibellesDepartement(projets)));
    sb.append(buildFilterSelect("pouvoir", "Pouvoir",
            extraireLibellesPouvoir(projets)));
    sb.append(buildFilterSelect("secteur", "Secteur",
            extraireLibellesSecteur(projets)));
    sb.append(buildFilterSelect("entite", "Ministère",
            extraireLibellesEntite(projets)));
    sb.append(buildFilterSelect("grandChantier", "Grand Chantier",
            extraireValeurs(projets, Investissement::getGrandChantier)));
    sb.append("</div>");

    // Actions
    sb.append("<div class='actions-inline'>");
    sb.append("<span id='resultCount' class='count-badge'>0</span>");
    sb.append("<button type='button' id='resetFilters' class='btn-icon' title='Réinitialiser les filtres'>↺</button>");
    sb.append("<button type='button' class='btn-icon' onclick='window.location.reload()' title='Recharger les données'>🔄</button>");
    if (canImport) {
        sb.append("<button type='button' id='btnImport' class='btn-icon btn-icon-primary' title='Importer en masse'>📥</button>");
    }
    sb.append("<a href='").append(esc(contextPath)).append("/dashboard' class='btn-icon' title='Retour au dashboard'>⬅</a>");
    sb.append("</div>");

    sb.append("</header>");

    // ---------- TABLEAU ----------
    sb.append("<main class='app-main'>");
    sb.append("<div class='table-container'>");
    sb.append("<table id='dataTable'>");
    sb.append("<thead><tr>");

    String[][] columns = {
        { "alineaId",       "Alinéa",         "center" },
        { "projetId",       "Projet ID",      "center" },
        { "exerciceFiscal", "Exercice",       "center" },
        { "libelle",        "Libellé",        "left"   },
        { "grandChantier",  "Grand Chantier", "left"   },
        { "departement",    "Département",    "center" },
        { "pouvoir",        "Pouvoir",        "center" },
        { "secteur",        "Secteur",        "center" },
        { "entite",         "Entité",         "center" },
        { "chapitre",       "Chap.",          "center" },
        { "section",        "Sect.",          "center" },
        { "programme",      "Prog.",          "center" },
        { "ttAllocations",  "Alloué",         "right"  },
        { "bailleur",       "Bailleurs",      "left"   },   // ✅ libellé pluriel
        { "dureeProjet",    "Durée",          "center" }
    };

    for (String[] col : columns) {
        sb.append("<th data-col='").append(col[0]).append("' class='th-").append(col[2]).append("'>")
          .append(esc(col[1])).append("</th>");
    }
    sb.append("</tr></thead><tbody>");

    int total = 0;
    if (projets != null) {
        for (Investissement p : projets) {
            if (p == null) continue;
            total++;
            sb.append(renderRow(p));
        }
    }

    if (total == 0) {
        sb.append("<tr><td colspan='").append(columns.length)
          .append("' class='empty-cell'>Aucun projet enregistré.</td></tr>");
    }

    sb.append("</tbody></table>");
    sb.append("</div>");

    sb.append("<div id='noResult' class='no-result' style='display:none;'>");
    sb.append("Aucun projet ne correspond aux filtres sélectionnés.");
    sb.append("</div>");

    sb.append("</main>");
    sb.append("</div>"); // app-shell

    // ==================== MODALE IMPORT ====================
    if (canImport) {
        sb.append(renderImportModal(contextPath, csrfToken));
    }

    // ==================== SCRIPTS ====================
    sb.append("<script>").append(getFilterScript()).append("</script>");
    if (canImport) {
        sb.append("<script>").append(getImportScript()).append("</script>");
    }

    sb.append("</body></html>");
    return sb.toString();
}

  private static String renderRow(Investissement p) {
    StringBuilder sb = new StringBuilder(512);

    String projetId    = safe(p.getProjetId());
    String libelle     = safe(p.getLibelle());
    String departementCode = safe(p.getDepartement());
    String departement = obtenirLibelleDepartement(departementCode);
    String duree       = safe(p.getDureeProjet());
    String exercice    = safe(p.getExerciceFiscal());
    String grandCh     = safe(p.getGrandChantier());

    // Bailleurs multiples : valeurs séparées par | pour le filtrage.
    List<String> sigles = extraireSiglesBailleurs(p);
    String bailleursCsv = String.join("|", sigles);
    String bailleursAffich = sigles.isEmpty() ? "-" : String.join(", ", sigles);

    // Codes conservés dans le modèle ; libellés utilisés dans l'interface.
    String pouvoirLib = safe(Constantes.getPouvoirLibelle(p.getPouvoir()));
    String secteurLib = safe(Constantes.getSecteurLibelle(p.getSecteur()));
    String entiteLib = obtenirNomEntite(p);

    sb.append("<tr class='data-row' ")
      .append("data-exercice='").append(esc(exercice)).append("' ")
      .append("data-bailleur='").append(esc(bailleursCsv)).append("' ")
      .append("data-departement='").append(esc(departement)).append("' ")
      .append("data-pouvoir='").append(esc(pouvoirLib)).append("' ")
      .append("data-secteur='").append(esc(secteurLib)).append("' ")
      .append("data-entite='").append(esc(entiteLib)).append("' ")
      .append("data-grand-chantier='").append(esc(grandCh)).append("' ")
      .append("data-search='").append(esc(
            (projetId + " " + libelle + " " + departement + " "
             + pouvoirLib + " " + secteurLib + " " + entiteLib + " "
             + String.join(" ", sigles) + " "
             + exercice + " " + grandCh + " " + p.getAlineaId()).toLowerCase()
      )).append("'>");

    sb.append("<td class='center'><span class='badge-alinea'>")
      .append(p.getAlineaId()).append("</span></td>");

    sb.append("<td class='center'><span class='badge-projet'>")
      .append(esc(projetId.isEmpty() ? "-" : projetId)).append("</span></td>");

    sb.append("<td class='center'>")
      .append(esc(exercice.isEmpty() ? "-" : exercice)).append("</td>");

    sb.append("<td class='left libelle-cell' title='").append(esc(libelle)).append("'>")
      .append(esc(libelle.isEmpty() ? "-" : libelle)).append("</td>");

    sb.append("<td class='left grand-chantier-cell' title='").append(esc(grandCh)).append("'>")
      .append(esc(grandCh.isEmpty() ? "-" : grandCh)).append("</td>");

    sb.append("<td class='center'>")
      .append(esc(departement.isEmpty() ? "-" : departement)).append("</td>");

    sb.append("<td class='center'><span class='badge-pouvoir' title='Pouvoir institutionnel'>")
      .append(esc(pouvoirLib)).append("</span></td>");

    sb.append("<td class='center'><span class='badge-secteur' title='Secteur d'intervention'>")
      .append(esc(secteurLib)).append("</span></td>");

    sb.append("<td class='center'><span class='badge-entite' title='")
      .append(esc(entiteLib)).append("'>")
      .append(esc(entiteLib)).append("</span></td>");

    sb.append("<td class='center'>").append(p.getChapitre()).append("</td>");
    sb.append("<td class='center'>").append(p.getSection()).append("</td>");
    sb.append("<td class='center'>").append(p.getProgramme()).append("</td>");

    sb.append("<td class='right money'>")
      .append(formatMoney(p.getTtAllocations()))
      .append("</td>");

    // ✅ Cellule bailleurs : tous les sigles, avec title pour les longues listes
    sb.append("<td class='left bailleurs-cell' title='")
      .append(esc(bailleursAffich)).append("'>")
      .append(esc(bailleursAffich)).append("</td>");

    sb.append("<td class='center'>")
      .append(esc(duree.isEmpty() ? "-" : duree)).append("</td>");

    sb.append("</tr>");
    return sb.toString();
}

    private static String buildFilterSelect(String id, String label, List<String> values) {
        StringBuilder sb = new StringBuilder(512);
        sb.append("<div class='filter-group'>");
        sb.append("<select id='filter-").append(id).append("' class='filter-select' ")
          .append("data-filter='").append(id).append("' ")
          .append("title='").append(esc(label)).append("'>");
        sb.append("<option value=''>").append(esc(label)).append(" : tous</option>");
        for (String v : values) {
            if (v == null || v.isBlank()) continue;
            sb.append("<option value='").append(esc(v)).append("'>")
              .append(esc(v)).append("</option>");
        }
        sb.append("</select>");
        sb.append("</div>");
        return sb.toString();
    }

    private static List<String> extraireValeurs(List<Investissement> list,
                                                 java.util.function.Function<Investissement, String> getter) {
        Set<String> set = new LinkedHashSet<>();
        if (list != null) {
            for (Investissement p : list) {
                if (p == null) continue;
                String v = getter.apply(p);
                if (v != null && !v.isBlank()) set.add(v.trim());
            }
        }
        List<String> result = new ArrayList<>(set);
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    // ============================================================
    //  LIBELLÉS DES DÉPARTEMENTS
    // ============================================================
    private static List<String> extraireLibellesDepartement(List<Investissement> projets) {
        Set<String> valeurs = new LinkedHashSet<>();
        if (projets != null) {
            for (Investissement p : projets) {
                if (p == null) continue;
                String libelle = obtenirLibelleDepartement(p.getDepartement());
                if (libelle != null && !libelle.isBlank()) valeurs.add(libelle.trim());
            }
        }
        List<String> resultat = new ArrayList<>(valeurs);
        resultat.sort(String.CASE_INSENSITIVE_ORDER);
        return resultat;
    }

    private static String obtenirLibelleDepartement(String codeOuNom) {
        if (codeOuNom == null || codeOuNom.isBlank()) return "Département inconnu";
        String valeur = codeOuNom.trim();
        String libelle = Constantes.getDepartementLibelle(valeur);
        return (libelle == null || libelle.isBlank()) ? valeur : libelle.trim();
    }

    // ============================================================
    //  LIBELLÉS DES POUVOIRS, SECTEURS ET MINISTÈRES
    // ============================================================
    private static List<String> extraireLibellesPouvoir(List<Investissement> projets) {
        Set<String> valeurs = new LinkedHashSet<>();
        if (projets != null) {
            for (Investissement p : projets) {
                if (p == null) continue;
                String libelle = Constantes.getPouvoirLibelle(p.getPouvoir());
                if (libelle != null && !libelle.isBlank()) valeurs.add(libelle.trim());
            }
        }
        List<String> resultat = new ArrayList<>(valeurs);
        resultat.sort(String.CASE_INSENSITIVE_ORDER);
        return resultat;
    }

    private static List<String> extraireLibellesSecteur(List<Investissement> projets) {
        Set<String> valeurs = new LinkedHashSet<>();
        if (projets != null) {
            for (Investissement p : projets) {
                if (p == null) continue;
                String libelle = Constantes.getSecteurLibelle(p.getSecteur());
                if (libelle != null && !libelle.isBlank()) valeurs.add(libelle.trim());
            }
        }
        List<String> resultat = new ArrayList<>(valeurs);
        resultat.sort(String.CASE_INSENSITIVE_ORDER);
        return resultat;
    }

    private static List<String> extraireLibellesEntite(List<Investissement> projets) {
        Set<String> valeurs = new LinkedHashSet<>();
        if (projets != null) {
            for (Investissement p : projets) {
                if (p == null) continue;
                String libelle = obtenirNomEntite(p);
                if (libelle != null && !libelle.isBlank()) valeurs.add(libelle.trim());
            }
        }
        List<String> resultat = new ArrayList<>(valeurs);
        resultat.sort(String.CASE_INSENSITIVE_ORDER);
        return resultat;
    }

    private static String obtenirNomEntite(Investissement p) {
        if (p == null) return "Entité inconnue";

        String code = String.format(Locale.ROOT, "%04d", p.getEntite());
        String sigle = Constantes.getSigleFromCode(code);
        String definition = Constantes.getDefinitionFromCode(code);

        if (sigle == null || sigle.isBlank()) {
            return (definition == null || definition.isBlank())
                    ? "Entité inconnue (" + code + ")"
                    : definition.trim();
        }
        if (definition == null || definition.isBlank()) return sigle.trim();
        return sigle.trim() + " — " + definition.trim();
    }

    private static String renderImportModal(String contextPath, String csrfToken) {
        StringBuilder sb = new StringBuilder(2048);

        sb.append("<div id='importModal' class='modal-overlay' style='display:none;'>");
        sb.append("<div class='modal-content'>");
        sb.append("<div class='modal-header'>");
        sb.append("<h2>📥 Import en masse de projets</h2>");
        sb.append("<button type='button' id='modalCloseBtn' class='modal-close'>✕</button>");
        sb.append("</div>");

        sb.append("<div class='modal-body'>");
        sb.append("<p class='modal-intro'>Sélectionnez un fichier <strong>CSV</strong>, ")
          .append("<strong>XLS</strong> ou <strong>XLSX</strong> à importer.</p>");

        sb.append("<form id='importForm' method='post' action='")
          .append(esc(contextPath)).append("/tableau-donnees/importer' ")
          .append("enctype='multipart/form-data'>");

        sb.append("<input type='hidden' name='csrfToken' value='")
          .append(esc(csrfToken)).append("'>");

        sb.append("<div class='file-drop-zone' id='importDropZone'>");
        sb.append("<input type='file' name='fichier' id='importFile' ")
          .append("accept='.csv,.xls,.xlsx' required class='file-input'>");
        sb.append("<label for='importFile' class='file-label-drop'>");
        sb.append("<div class='file-icon'>📎</div>");
        sb.append("<div class='file-text'>Cliquez pour choisir un fichier</div>");
        sb.append("<div class='file-hint'>Formats acceptés : CSV, XLS, XLSX — Max 50 Mo</div>");
        sb.append("</label>");
        sb.append("<div class='file-selected' id='importFileSelected'></div>");
        sb.append("</div>");

        sb.append("<div id='importStatus' class='import-status' style='display:none;'></div>");

        sb.append("<div class='modal-actions'>");
        sb.append("<button type='button' id='modalCancelBtn' class='btn-secondary'>Annuler</button>");
        sb.append("<button type='submit' id='importSubmitBtn' class='btn-primary'>📥 Lancer l'import</button>");
        sb.append("</div>");

        sb.append("</form>");
        sb.append("</div>");
        sb.append("</div>");
        sb.append("</div>");

        return sb.toString();
    }

    private static String formatMoney(long v) { return FMT_MONEY.format((double) v); }

    private static String safe(Object o) { return o == null ? "" : String.valueOf(o); }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

private static List<String> extraireSiglesBailleurs(Investissement inv) {
    List<String> out = new ArrayList<>();
    if (inv == null) return out;

    List<BailleurMontant> liste = inv.getBailleursMontants();
    if (liste == null || liste.isEmpty()) return out;

    for (BailleurMontant bm : liste) {
        if (bm == null) continue;
        String s = bm.getSigleBailleur();
        if (s == null) continue;
        String t = s.trim();
        if (t.isEmpty()) continue;

        boolean dejaVu = false;
        for (String existant : out) {
            if (existant.equalsIgnoreCase(t)) { dejaVu = true; break; }
        }
        if (!dejaVu) out.add(t);
    }
    return out;
}

private static List<String> extraireBailleurs(List<Investissement> projets) {
    if (projets == null) return Collections.emptyList();

    TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    for (Investissement p : projets) {
        if (p == null) continue;
        List<BailleurMontant> liste = p.getBailleursMontants();
        if (liste == null) continue;
        for (BailleurMontant bm : liste) {
            if (bm == null) continue;
            String s = bm.getSigleBailleur();
            if (s != null && !s.isBlank()) set.add(s.trim());
        }
    }
    return new ArrayList<>(set);
}
    private static String getFilterScript() {
        return """
            (function () {
                'use strict';

                function initFilters() {
                    var searchInput = document.getElementById('searchInput');
                    var clearBtn    = document.getElementById('clearBtn');
                    var resetBtn    = document.getElementById('resetFilters');
                    var counter     = document.getElementById('resultCount');
                    var noResult    = document.getElementById('noResult');
                    var table       = document.getElementById('dataTable');

                    if (!table) return;

                    var rows = table.querySelectorAll('tbody tr.data-row');
                    var total = rows.length;
                    if (total === 0) {
                        if (counter) counter.textContent = '0';
                        return;
                    }

                    var selects = document.querySelectorAll('.filter-select');

                    function normalize(s) {
                        if (!s) return '';
                        return String(s).toLowerCase()
                            .normalize('NFD')
                            .replace(/[\\u0300-\\u036f]/g, '');
                    }

                    function tokenize(q) {
                        if (!q) return [];
                        return q.split(/\\s+/).filter(function (t) { return t.length > 0; });
                    }

                    function filtrer() {
                        var rawQuery = searchInput ? searchInput.value.trim() : '';
                        var tokens = tokenize(normalize(rawQuery));

                        var actifs = {};
                        selects.forEach(function (sel) {
                            if (sel.value) actifs[sel.dataset.filter] = sel.value;
                        });

                        var matches = 0;
                        rows.forEach(function (row) {
                            var ok = true;

                            if (tokens.length > 0) {
                                var haystack = row.dataset.search || '';
                                for (var i = 0; i < tokens.length; i++) {
                                    if (haystack.indexOf(tokens[i]) === -1) {
                                        ok = false;
                                        break;
                                    }
                                }
                            }

                            if (ok && actifs['exercice']
                                && row.dataset.exercice !== actifs['exercice']) ok = false;
                            if (ok && actifs['bailleur']) {
                                var bailleurs = (row.dataset.bailleur || '').split('|');
                                if (bailleurs.indexOf(actifs['bailleur']) === -1) ok = false;
                            }
                            if (ok && actifs['departement']
                                && row.dataset.departement !== actifs['departement']) ok = false;
                            if (ok && actifs['pouvoir']
                                && row.dataset.pouvoir !== actifs['pouvoir']) ok = false;
                            if (ok && actifs['secteur']
                                && row.dataset.secteur !== actifs['secteur']) ok = false;
                            if (ok && actifs['entite']
                                && row.dataset.entite !== actifs['entite']) ok = false;
                            if (ok && actifs['grandChantier']
                                && row.dataset.grandChantier !== actifs['grandChantier']) ok = false;

                            if (ok) {
                                row.style.display = '';
                                matches++;
                            } else {
                                row.style.display = 'none';
                            }
                        });

                        if (counter) counter.textContent = String(matches);
                        if (noResult) noResult.style.display = (matches === 0) ? 'block' : 'none';
                    }

                    if (searchInput) {
                        searchInput.addEventListener('input', function () {
                            filtrer();
                            updateClearVisibility();
                        });
                        searchInput.addEventListener('keyup', function () {
                            filtrer();
                            updateClearVisibility();
                        });
                    }

                    selects.forEach(function (sel) {
                        sel.addEventListener('change', filtrer);
                        sel.addEventListener('input', filtrer);
                    });

                    if (clearBtn) {
                        clearBtn.addEventListener('click', function () {
                            if (searchInput) searchInput.value = '';
                            filtrer();
                            updateClearVisibility();
                            if (searchInput) searchInput.focus();
                        });
                    }

                    if (searchInput) {
                        searchInput.addEventListener('keydown', function (e) {
                            if (e.key === 'Escape' || e.key === 'Esc') {
                                searchInput.value = '';
                                filtrer();
                                updateClearVisibility();
                            }
                        });
                    }

                    if (resetBtn) {
                        resetBtn.addEventListener('click', function () {
                            if (searchInput) searchInput.value = '';
                            selects.forEach(function (sel) { sel.value = ''; });
                            filtrer();
                            updateClearVisibility();
                        });
                    }

                    function updateClearVisibility() {
                        if (!clearBtn || !searchInput) return;
                        clearBtn.style.display = searchInput.value.length > 0 ? 'flex' : 'none';
                    }
                    updateClearVisibility();

                    filtrer();
                }

                if (document.readyState === 'loading') {
                    document.addEventListener('DOMContentLoaded', initFilters);
                } else {
                    initFilters();
                }
            })();
        """;
    }

    private static String getImportScript() {
        return """
            (function () {
                'use strict';

                function initImport() {
                    var modal      = document.getElementById('importModal');
                    var openBtn    = document.getElementById('btnImport');
                    var closeBtn   = document.getElementById('modalCloseBtn');
                    var cancelBtn  = document.getElementById('modalCancelBtn');
                    var form       = document.getElementById('importForm');
                    var fileInput  = document.getElementById('importFile');
                    var fileBox    = document.getElementById('importFileSelected');
                    var status     = document.getElementById('importStatus');
                    var submitBtn  = document.getElementById('importSubmitBtn');

                    if (!modal || !openBtn) return;

                    function ouvrir() {
                        modal.style.display = 'flex';
                        if (status) { status.style.display = 'none'; status.textContent = ''; }
                        setTimeout(function () {
                            if (fileInput) fileInput.focus();
                        }, 50);
                    }

                    function fermer() {
                        modal.style.display = 'none';
                        if (form) form.reset();
                        if (fileBox) { fileBox.style.display = 'none'; fileBox.textContent = ''; }
                        if (status) { status.style.display = 'none'; status.textContent = ''; }
                        if (submitBtn) {
                            submitBtn.disabled = false;
                            submitBtn.textContent = "📥 Lancer l'import";
                        }
                    }

                    openBtn.addEventListener('click', ouvrir);
                    if (closeBtn)  closeBtn.addEventListener('click', fermer);
                    if (cancelBtn) cancelBtn.addEventListener('click', fermer);

                    modal.addEventListener('click', function (e) {
                        if (e.target === modal) fermer();
                    });

                    document.addEventListener('keydown', function (e) {
                        if ((e.key === 'Escape' || e.key === 'Esc') && modal.style.display === 'flex') {
                            fermer();
                        }
                    });

                    if (fileInput) {
                        fileInput.addEventListener('change', function () {
                            if (!fileBox) return;
                            if (this.files && this.files.length > 0) {
                                var f = this.files[0];
                                var sizeMo = (f.size / 1024 / 1024).toFixed(2);
                                fileBox.textContent = '✔ ' + f.name + ' (' + sizeMo + ' Mo)';
                                fileBox.style.display = 'block';
                            } else {
                                fileBox.style.display = 'none';
                            }
                        });
                    }

                    if (form) {
                        form.addEventListener('submit', function (e) {
                            if (!fileInput || !fileInput.files || fileInput.files.length === 0) {
                                e.preventDefault();
                                if (status) {
                                    status.className = 'import-status error';
                                    status.textContent = '⚠️ Veuillez sélectionner un fichier.';
                                    status.style.display = 'block';
                                }
                                return;
                            }
                            if (fileInput.files[0].size > 50 * 1024 * 1024) {
                                e.preventDefault();
                                if (status) {
                                    status.className = 'import-status error';
                                    status.textContent = '⚠️ Fichier trop volumineux (max 50 Mo).';
                                    status.style.display = 'block';
                                }
                                return;
                            }
                            if (submitBtn) {
                                submitBtn.disabled = true;
                                submitBtn.textContent = '⏳ Import en cours...';
                            }
                            if (status) {
                                status.className = 'import-status loading';
                                status.textContent = '⏳ Import en cours, veuillez patienter...';
                                status.style.display = 'block';
                            }
                        });
                    }
                }

                if (document.readyState === 'loading') {
                    document.addEventListener('DOMContentLoaded', initImport);
                } else {
                    initImport();
                }
            })();
        """;
    }

    // ============================================================
    //  ✅ STYLES — injecte les vars CSS depuis ThemeDefined
    // ============================================================
    private static String getStyles(ThemeDefined theme) {
        return """
            :root {
__CSS_VARS__
                --toolbar-h: 56px;
            }
            * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', 'Segoe UI', sans-serif; }
            html, body {
                height: 100%;
                overflow: hidden;
                background: var(--bg);
                color: var(--text);
            }

            /* ==================== LAYOUT ==================== */
            .app-shell {
                display: flex;
                flex-direction: column;
                height: 100vh;
                width: 100%;
            }

            /* ==================== TOOLBAR ==================== */
            .app-toolbar {
                display: flex;
                align-items: center;
                gap: 10px;
                padding: 8px 14px;
                background: var(--white);
                border-bottom: 2px solid var(--primaire);
                height: var(--toolbar-h);
                flex-shrink: 0;
                box-shadow: 0 2px 8px color-mix(in srgb, var(--text) 5%, transparent);
            }

            /* Recherche */
            .search-wrapper {
                position: relative;
                display: flex;
                align-items: center;
                flex: 1 1 340px;
                min-width: 240px;
                max-width: 520px;
            }
            .search-icon {
                position: absolute;
                left: 12px;
                font-size: 14px;
                pointer-events: none;
                opacity: 0.6;
            }
            .search-input {
                padding: 10px 38px 10px 36px;
                font-size: 13.5px;
                border: 1.5px solid var(--border);
                border-radius: 10px;
                width: 100%;
                outline: none;
                transition: border .12s, box-shadow .12s;
                background: var(--bg);
                font-family: inherit;
                color: var(--text);
            }
            .search-input:focus {
                border-color: var(--primaire);
                background: var(--white);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 12%, transparent);
            }
            .clear-btn {
                position: absolute;
                right: 8px; top: 50%; transform: translateY(-50%);
                background: var(--border); border: none; color: var(--muted);
                width: 24px; height: 24px; border-radius: 50%;
                cursor: pointer; font-size: 12px; font-weight: 700;
                display: none; align-items: center; justify-content: center;
                transition: all .15s;
            }
            .clear-btn:hover { background: var(--muted); color: var(--white); }

            /* Filtres inline */
            .filters-inline {
                display: flex;
                flex-wrap: wrap;
                gap: 6px;
                flex: 2 1 auto;
                align-items: center;
                overflow-x: auto;
                overflow-y: hidden;
                max-height: 44px;
            }
            .filter-group { display: flex; flex-direction: column; }
            .filter-select {
                padding: 8px 12px;
                font-size: 12.5px;
                border: 1.5px solid var(--border);
                border-radius: 8px;
                background: var(--bg);
                color: var(--text);
                cursor: pointer;
                outline: none;
                transition: border .12s, box-shadow .12s;
                font-family: inherit;
                min-width: 130px;
                max-width: 180px;
            }
            .filter-select:focus, .filter-select:hover {
                border-color: var(--primaire);
                background: var(--white);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 8%, transparent);
            }

            /* Actions */
            .actions-inline {
                display: flex;
                gap: 6px;
                align-items: center;
                flex-shrink: 0;
            }
            .count-badge {
                background: var(--primaire);
                color: var(--white);
                padding: 4px 12px;
                border-radius: 50px;
                font-weight: 700;
                font-size: 12.5px;
                font-variant-numeric: tabular-nums;
                box-shadow: 0 2px 6px color-mix(in srgb, var(--primaire) 25%, transparent);
                min-width: 44px;
                text-align: center;
            }
            .btn-icon {
                background: var(--bg);
                border: 1px solid var(--border);
                color: var(--text);
                width: 38px; height: 38px;
                border-radius: 10px;
                cursor: pointer;
                font-size: 16px;
                display: inline-flex; align-items: center; justify-content: center;
                transition: all .15s;
                text-decoration: none;
                font-family: inherit;
            }
            .btn-icon:hover {
                background: var(--primaire-leger);
                border-color: var(--primaire);
                color: var(--primaire-fonce);
                transform: translateY(-1px);
            }
            .btn-icon-primary {
                background: var(--primaire);
                color: var(--white);
                border-color: var(--primaire-fonce);
            }
            .btn-icon-primary:hover {
                background: var(--primaire-fonce);
                color: var(--white);
            }

            /* ==================== TABLEAU PLEIN ÉCRAN ==================== */
            .app-main {
                flex: 1 1 auto;
                overflow: hidden;
                display: flex;
                flex-direction: column;
                padding: 10px 14px;
                min-height: 0;
            }

            .table-container {
                flex: 1 1 auto;
                width: 100%;
                overflow: auto;
                border: 1px solid var(--border);
                border-radius: 12px;
                background: var(--white);
                box-shadow: 0 2px 12px color-mix(in srgb, var(--text) 4%, transparent);
                min-height: 0;
            }

            table {
                width: 100%;
                border-collapse: separate;
                border-spacing: 0;
                font-size: 12.5px;
                white-space: nowrap;
            }

            /* En-tête collant */
            thead th {
                background: var(--primaire);
                color: var(--white);
                padding: 11px 12px;
                text-align: center;
                border-right: 1px solid color-mix(in srgb, var(--white) 15%, transparent);
                border-bottom: 2px solid var(--primaire-fonce);
                font-weight: 600;
                font-size: 11.5px;
                text-transform: uppercase;
                letter-spacing: 0.3px;
                position: sticky;
                top: 0;
                z-index: 10;
                white-space: nowrap;
            }
            thead th.th-left  { text-align: left; }
            thead th.th-right { text-align: right; }
            thead th:last-child { border-right: none; }

            tbody td {
                padding: 8px 12px;
                border-bottom: 1px solid color-mix(in srgb, var(--border) 60%, var(--white));
                border-right: 1px solid color-mix(in srgb, var(--border) 30%, var(--white));
                color: var(--text);
                font-size: 12.5px;
                vertical-align: middle;
            }
            tbody td:last-child { border-right: none; }

            td.center { text-align: center; }
            td.left   { text-align: left; }
            td.right  {
                text-align: right;
                font-variant-numeric: tabular-nums;
                font-feature-settings: 'tnum';
            }
            td.money {
                font-weight: 600;
                color: var(--primaire-fonce);
                font-family: 'Consolas', 'Monaco', monospace;
                font-size: 12px;
            }

            tbody tr:nth-child(even) td { background: var(--bg); }
            tbody tr.data-row { transition: background .12s; }
            tbody tr.data-row:hover td { background: var(--primaire-leger); }

            /* Tronquage */
            .libelle-cell,
            .grand-chantier-cell {
                max-width: 240px;
                overflow: hidden;
                text-overflow: ellipsis;
                white-space: nowrap;
            }
            .grand-chantier-cell {
                font-size: 12px;
                color: var(--muted);
            }

            /* Badges — 3 couleurs uniquement */
            .badge-alinea {
                background: var(--primaire); color: var(--white);
                padding: 2px 9px; border-radius: 6px;
                font-weight: 700; font-size: 11px;
                font-variant-numeric: tabular-nums;
                display: inline-block; min-width: 38px;
            }
            .badge-projet {
                background: var(--primaire-leger); color: var(--primaire-fonce);
                padding: 2px 9px; border-radius: 6px;
                font-weight: 700; font-family: 'Courier New', monospace; font-size: 11px;
            }
            .badge-pouvoir {
                background: var(--primaire-leger); color: var(--primaire-fonce);
                padding: 2px 9px; border-radius: 50px;
                font-weight: 600; font-size: 11px;
                display: inline-block;
            }
            .badge-secteur {
                background: var(--primaire-leger); color: var(--primaire);
                padding: 2px 9px; border-radius: 50px;
                font-weight: 600; font-size: 11px;
                border: 1px solid var(--primaire-clair);
                display: inline-block;
            }
            .badge-entite {
                background: var(--secondaire-leger); color: var(--secondaire-fonce);
                padding: 2px 9px; border-radius: 50px;
                font-weight: 600; font-size: 11px;
                display: inline-block;
            }

            .empty-cell {
                text-align: center;
                padding: 40px;
                color: var(--muted);
            }

            .no-result {
                padding: 20px;
                text-align: center;
                background: var(--primaire-leger);
                color: var(--primaire-fonce);
                border: 1px dashed var(--primaire);
                border-radius: 10px;
                font-size: 13px;
                font-weight: 500;
                margin-top: 10px;
                flex-shrink: 0;
            }

            /* ==================== MODALE ==================== */
            .modal-overlay {
                position: fixed; inset: 0; z-index: 1000;
                background: color-mix(in srgb, var(--text) 55%, transparent);
                backdrop-filter: blur(2px);
                display: none; align-items: center; justify-content: center;
                padding: 20px;
            }
            .modal-content {
                background: var(--white); border-radius: 16px; width: 100%; max-width: 560px;
                box-shadow: 0 20px 60px color-mix(in srgb, var(--text) 30%, transparent);
                overflow: hidden;
            }
            .modal-header {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce));
                color: var(--white); padding: 16px 22px;
                display: flex; justify-content: space-between; align-items: center;
            }
            .modal-header h2 { font-size: 16px; font-weight: 700; }
            .modal-close {
                background: color-mix(in srgb, var(--white) 15%, transparent);
                color: var(--white); border: none;
                width: 30px; height: 30px; border-radius: 50%; cursor: pointer;
                font-size: 14px; font-weight: 700; transition: background .15s;
            }
            .modal-close:hover {
                background: color-mix(in srgb, var(--white) 30%, transparent);
            }
            .modal-body { padding: 22px; }
            .modal-intro { font-size: 13.5px; color: var(--muted); margin-bottom: 18px; }
            .modal-actions { display: flex; gap: 10px; justify-content: flex-end; margin-top: 20px; }

            .file-drop-zone {
                border: 2px dashed var(--muted); border-radius: 12px;
                padding: 24px; background: var(--bg); text-align: center;
                transition: all .2s ease;
            }
            .file-drop-zone:hover {
                border-color: var(--primaire); background: var(--primaire-leger);
            }
            .file-input { display: none; }
            .file-label-drop { display: block; cursor: pointer; padding: 12px; }
            .file-icon { font-size: 42px; margin-bottom: 10px; }
            .file-text { font-size: 14px; color: var(--text); font-weight: 600; margin-bottom: 4px; }
            .file-hint { font-size: 11.5px; color: var(--muted); }
            .file-selected {
                display: none; margin-top: 12px; padding: 10px 14px;
                background: var(--tertiaire-leger); color: var(--tertiaire-fonce);
                border-radius: 8px; font-size: 12.5px; font-weight: 600;
            }

            .import-status {
                margin-top: 12px; padding: 10px 14px;
                border-radius: 8px; font-size: 13px; font-weight: 600;
            }
            .import-status.loading {
                background: var(--secondaire-leger); color: var(--secondaire-fonce);
            }
            .import-status.error {
                background: var(--primaire-leger); color: var(--primaire-fonce);
            }
            .import-status.success {
                background: var(--tertiaire-leger); color: var(--tertiaire-fonce);
            }

            .btn-primary, .btn-secondary {
                padding: 10px 22px; border: none; border-radius: 8px;
                font-size: 13px; font-weight: 600; cursor: pointer;
                font-family: inherit; transition: all .15s;
                display: inline-flex; align-items: center; gap: 6px;
            }
            .btn-primary {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-fonce));
                color: var(--white);
                box-shadow: 0 4px 12px color-mix(in srgb, var(--primaire) 25%, transparent);
            }
            .btn-primary:hover {
                transform: translateY(-1px);
                box-shadow: 0 6px 16px color-mix(in srgb, var(--primaire) 35%, transparent);
            }
            .btn-primary:disabled { opacity: 0.6; cursor: wait; transform: none; }
            .btn-secondary { background: var(--border); color: var(--text); }
            .btn-secondary:hover { background: var(--muted); color: var(--white); }

            /* ==================== RESPONSIVE ==================== */
            @media (max-width: 1200px) {
                .filters-inline { max-height: 90px; }
            }
            @media (max-width: 900px) {
                :root { --toolbar-h: auto; }
                .app-toolbar {
                    flex-direction: column;
                    align-items: stretch;
                    height: auto;
                    padding: 10px;
                    gap: 8px;
                }
                .search-wrapper { max-width: none; }
                .filters-inline {
                    max-height: none;
                    flex-wrap: wrap;
                    justify-content: flex-start;
                }
                .actions-inline { justify-content: flex-end; }
                .app-main { padding: 8px; }
            }

            @media print {
                .app-toolbar, .no-result { display: none !important; }
                .app-shell { height: auto; }
                .app-main { padding: 0; }
                .table-container { overflow: visible; border: none; }
                thead th {
                    background: var(--primaire) !important;
                    color: var(--white) !important;
                    -webkit-print-color-adjust: exact;
                    print-color-adjust: exact;
                }
            }
        """.replace("__CSS_VARS__", buildCssVars(theme));
    }

    // ============================================================
    //  ✅ GÉNÉRATION DES VARS CSS (depuis ThemeDefined)
    // ============================================================
    private static String buildCssVars(ThemeDefined t) {
        String p  = getColor(t, "primary",         "#0051ff");
        String s  = getColor(t, "accent",          "#ffaa00");
        String te = getColor(t, "success",         "#00c853");
        String bg = getColor(t, "background",      "#ffffff");
        String tx = getColor(t, "text-primary",    "#0f172a");
        String mu = getColor(t, "text-secondary",  "#475569");
        String bd = getColor(t, "border",          "#cbd5e1");
        String wh = getColor(t, "white",           "#ffffff");

        StringBuilder sb = new StringBuilder(512);
        // Primaire
        sb.append("    --primaire: ").append(p).append(";\n");
        sb.append("    --primaire-fonce: ").append(ThemeConfig.assombrir(p, 0.25)).append(";\n");
        sb.append("    --primaire-ombre: ").append(ThemeConfig.assombrir(p, 0.40)).append(";\n");
        sb.append("    --primaire-clair: ").append(ThemeConfig.eclaircir(p, 0.50)).append(";\n");
        sb.append("    --primaire-leger: ").append(ThemeConfig.eclaircir(p, 0.85)).append(";\n");
        // Secondaire (accent)
        sb.append("    --secondaire: ").append(s).append(";\n");
        sb.append("    --secondaire-fonce: ").append(ThemeConfig.assombrir(s, 0.25)).append(";\n");
        sb.append("    --secondaire-clair: ").append(ThemeConfig.eclaircir(s, 0.40)).append(";\n");
        sb.append("    --secondaire-leger: ").append(ThemeConfig.eclaircir(s, 0.85)).append(";\n");
        // Tertiaire (success)
        sb.append("    --tertiaire: ").append(te).append(";\n");
        sb.append("    --tertiaire-fonce: ").append(ThemeConfig.assombrir(te, 0.25)).append(";\n");
        sb.append("    --tertiaire-clair: ").append(ThemeConfig.eclaircir(te, 0.40)).append(";\n");
        sb.append("    --tertiaire-leger: ").append(ThemeConfig.eclaircir(te, 0.85)).append(";\n");
        // Neutres
        sb.append("    --bg: ").append(bg).append(";\n");
        sb.append("    --text: ").append(tx).append(";\n");
        sb.append("    --muted: ").append(mu).append(";\n");
        sb.append("    --border: ").append(bd).append(";\n");
        sb.append("    --white: ").append(wh).append(";\n");
        return sb.toString();
    }

    private static String getColor(ThemeDefined t, String key, String fallback) {
        try {
            String v = t.get(key);
            return (v != null && !v.isBlank()) ? v : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }
}