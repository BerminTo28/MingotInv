import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UIFicheRetourListe {

    // Compatibilité : sans droit de suppression
    public static String generateListe(List<FichierRetour> fichiers,
                                       String success,
                                       String error,
                                       String csrfToken,
                                       ThemeDefined theme) {
        return generateListe(fichiers, success, error, csrfToken, theme, false);
    }

    public static String generateListe(List<FichierRetour> fichiers,
                                       String success,
                                       String error,
                                       String csrfToken,
                                       ThemeDefined theme,
                                       boolean canDelete) {

        if (theme == null) theme = ThemeDefined.parDefaut();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;
        StringBuilder sb = new StringBuilder(16384);

        sb.append("<!DOCTYPE html><html lang=\"fr\" data-theme=\"").append(mode.name().toLowerCase()).append("\"><head>");
        sb.append("<meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");
        sb.append("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        sb.append("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        sb.append("<meta name=\"csrf-token\" content=\"").append(UIFicheRetour.echapper(csrfToken)).append("\">");
        sb.append("<title>Fiches de Retour - DASIP</title>");
        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        sb.append("<style>").append(getListStyles(theme)).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class=\"app-container\">");

        // ==================== MESSAGES ====================
        if (success != null && !success.isBlank()) {
            sb.append("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ ")
              .append(UIFicheRetour.echapper(success)).append("</div>");
        }
        if (error != null && !error.isBlank()) {
            sb.append("<div class=\"alert alert-error\" data-auto-hide=\"5000\">❌ ")
              .append(UIFicheRetour.echapper(error)).append("</div>");
        }

        // ==================== BARRE D'OUTILS ====================
        sb.append("<section class=\"filters-section\">");
        sb.append("<div class=\"filters-row\">");

        sb.append("<div class=\"filter-field filter-field-wide\">");
        sb.append("<label for=\"searchInput\">Recherche</label>");
        sb.append("<div class=\"search-wrapper\">");
        sb.append("<span class=\"search-icon\">🔍</span>");
        sb.append("<input type=\"text\" id=\"searchInput\" class=\"search-input\" ")
          .append("placeholder=\"Code, entité, bénéficiaire, projet, type...\" ")
          .append("autocomplete=\"off\" autofocus>");
        sb.append("<button type=\"button\" id=\"clearBtn\" class=\"clear-btn\" ")
          .append("title=\"Effacer la recherche\">✕</button>");
        sb.append("</div></div>");

        // 3 boutons de filtre : Tous + 2 types les plus fréquents
        sb.append("<div class=\"filter-field filter-field-auto\">");
        sb.append("<label>Type de demande</label>");
        sb.append("<div class=\"filters-inline\">");
        sb.append("<button type=\"button\" class=\"filter-btn active\" data-type=\"\">Tous</button>");
        for (String type : typesFrequents(fichiers, 2)) {
            sb.append("<button type=\"button\" class=\"filter-btn\" data-type=\"")
              .append(UIFicheRetour.echapper(type)).append("\">")
              .append(UIFicheRetour.echapper(type)).append("</button>");
        }
        sb.append("</div></div>");

        sb.append("<div class=\"filter-buttons\">");
        sb.append("<button type=\"button\" id=\"resetFilters\" class=\"btn-filter btn-filter-secondary\">↺ Réinitialiser</button>");
        sb.append("</div>");

        sb.append("<div class=\"header-actions\">");
        sb.append("<a href=\"new\" class=\"btn btn-primary\">➕ Nouvelle fiche</a>");
        sb.append("<a href=\"../dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        sb.append("</div>");

        sb.append("</div>");
        sb.append("</section>");

        // ==================== SECTION TABLEAU ====================
        sb.append("<div class=\"section\">");
        sb.append("<div class=\"section-header\">");
        sb.append("<div class=\"section-title-group\">");
        sb.append("<h2>📋 Fiches de Retour</h2>");
        sb.append("</div>");
        sb.append("<span class=\"results-count\"><span id=\"resultCount\">0</span> fiche(s)</span>");
        sb.append("</div>");

        if (fichiers == null || fichiers.isEmpty()) {
            sb.append("<div class=\"section-body\">");
            sb.append("<div class=\"empty-state\">");
            sb.append("<div class=\"empty-icon\">📭</div>");
            sb.append("<h2>Aucune fiche de retour</h2>");
            sb.append("<p>Aucune fiche n'a encore été enregistrée.</p>");
            sb.append("<p style=\"margin-top:14px;\"><a href=\"new\" class=\"btn btn-primary\">➕ Créer la première fiche</a></p>");
            sb.append("</div></div>");
        } else {
            sb.append("<div class=\"section-body\">");
            sb.append("<table class=\"data-table\" id=\"dataTable\">");
            sb.append("<thead><tr>");
            sb.append("<th>Code Demande</th>");
            sb.append("<th>Entité</th>");
            sb.append("<th>Bénéficiaire</th>");
            sb.append("<th>Projet</th>");
            sb.append("<th class=\"right\">Montant</th>");
            sb.append("<th>Type</th>");
            sb.append("<th class=\"center\">Actions</th>");
            sb.append("</tr></thead><tbody>");

            for (FichierRetour f : fichiers) {
                if (f == null) continue;

                String rawId   = NullSafe.str(f.getId());
                String idEnc   = UIFicheRetour.urlEncode(rawId);
                String code    = NullSafe.str(f.getCodeDemande());
                String entite  = NullSafe.str(f.getEntite());
                String benef   = NullSafe.str(f.getNomBeneficiaire());
                String projet  = NullSafe.str(f.getLibelleProjet());
                String type    = NullSafe.str(f.getTypeDemande());
                String montant = UIFicheRetour.formatNombre(f.getMontant());

                String recherche = (code + " " + entite + " " + benef + " "
                                  + projet + " " + type + " " + montant).toLowerCase();

                sb.append("<tr class=\"data-row\" data-type=\"")
                  .append(UIFicheRetour.echapper(type)).append("\" data-search=\"")
                  .append(UIFicheRetour.echapper(recherche)).append("\">");

                sb.append("<td><span class=\"code-cell\">").append(UIFicheRetour.echapper(code)).append("</span></td>");
                sb.append("<td class=\"libelle-cell\" title=\"").append(UIFicheRetour.echapper(entite)).append("\">")
                  .append(UIFicheRetour.echapper(entite)).append("</td>");
                sb.append("<td class=\"libelle-cell\" title=\"").append(UIFicheRetour.echapper(benef)).append("\">")
                  .append(UIFicheRetour.echapper(benef)).append("</td>");
                sb.append("<td class=\"libelle-cell\" title=\"").append(UIFicheRetour.echapper(projet)).append("\">")
                  .append(UIFicheRetour.echapper(projet)).append("</td>");
                sb.append("<td class=\"right\">").append(UIFicheRetour.echapper(montant)).append(" HTG</td>");
                sb.append("<td>");
                if (!type.isEmpty()) {
                    sb.append("<span class=\"badge badge-type\">").append(UIFicheRetour.echapper(type)).append("</span>");
                }
                sb.append("</td>");

                sb.append("<td class=\"center actions\">");
                sb.append("<a href=\"print/").append(idEnc)
                  .append("\" target=\"_blank\" class=\"btn-icon\" title=\"Imprimer\">🖨️</a>");
                sb.append("<a href=\"edit/").append(idEnc)
                  .append("\" class=\"btn-icon\" title=\"Modifier\">✏️</a>");
                if (canDelete) {
                    sb.append("<button type=\"button\" class=\"btn-icon js-delete\" title=\"Supprimer\" data-id=\"")
                      .append(UIFicheRetour.echapper(rawId))
                      .append("\" data-ref=\"")
                      .append(UIFicheRetour.echapper(code))
                      .append("\">🗑️</button>");
                }
                sb.append("</td></tr>");
            }

            sb.append("</tbody></table>");

            sb.append("<div id=\"noResult\" class=\"no-result\" style=\"display:none;\">");
            sb.append("Aucune fiche ne correspond aux filtres sélectionnés.");
            sb.append("</div>");
            sb.append("</div>");
        }

        sb.append("</div>"); // .section

        // ==================== PIED DE PAGE ====================
        sb.append("<div class=\"page-footer\">");
        sb.append("<span>Module Fiches de Retour</span>");
        sb.append("<span>Total fiches : <strong>").append(fichiers != null ? fichiers.size() : 0).append("</strong></span>");
        sb.append("</div>");

        sb.append("</div>"); // .app-container

        // ==================== BOÎTE DE SUPPRESSION ====================
        if (canDelete) {
            sb.append("<dialog id=\"frDialog\" class=\"fr-dialog\">");
            sb.append("<form id=\"frDeleteForm\" method=\"post\" action=\"\">");
            sb.append("<input type=\"hidden\" name=\"csrfToken\" value=\"")
              .append(UIFicheRetour.echapper(csrfToken)).append("\">");
            sb.append("<h3>Supprimer cette fiche ?</h3>");
            sb.append("<p>Code demande : <strong id=\"frDeleteRef\"></strong><br>Cette action est définitive.</p>");
            sb.append("<div class=\"fr-dialog-actions\">");
            sb.append("<button type=\"button\" class=\"btn btn-ghost\" id=\"frCancel\">Annuler</button>");
            sb.append("<button type=\"submit\" class=\"btn btn-primary\">🗑️ Supprimer</button>");
            sb.append("</div></form></dialog>");

            sb.append("<script>");
            sb.append("(function () {");
            sb.append("  var dlg = document.getElementById('frDialog');");
            sb.append("  var form = document.getElementById('frDeleteForm');");
            sb.append("  if (!dlg || !form) return;");
            sb.append("  document.addEventListener('click', function (e) {");
            sb.append("    var b = e.target.closest ? e.target.closest('.js-delete') : null;");
            sb.append("    if (b) {");
            sb.append("      form.action = 'delete/' + encodeURIComponent(b.getAttribute('data-id') || '');");
            sb.append("      document.getElementById('frDeleteRef').textContent = b.getAttribute('data-ref') || '';");
            sb.append("      if (typeof dlg.showModal === 'function') dlg.showModal(); else dlg.setAttribute('open', '');");
            sb.append("      return;");
            sb.append("    }");
            sb.append("    if (e.target.id === 'frCancel' || e.target === dlg) {");
            sb.append("      if (typeof dlg.close === 'function') dlg.close(); else dlg.removeAttribute('open');");
            sb.append("    }");
            sb.append("  });");
            sb.append("})();");
            sb.append("</script>");
        }

        sb.append("<script>").append(getFilterScript()).append("</script>");

        sb.append("</body></html>");
        return sb.toString();
    }

    // ============================================================
    //  Types de demande les plus fréquents
    // ============================================================
    private static List<String> typesFrequents(List<FichierRetour> fichiers, int max) {
        Map<String, Integer> compteur = new LinkedHashMap<>();
        if (fichiers != null) {
            for (FichierRetour f : fichiers) {
                if (f == null) continue;
                String t = NullSafe.str(f.getTypeDemande()).trim();
                if (!t.isEmpty()) compteur.merge(t, 1, Integer::sum);
            }
        }

        List<Map.Entry<String, Integer>> entrees = new ArrayList<>(compteur.entrySet());
        entrees.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<String> resultat = new ArrayList<>();
        for (int i = 0; i < Math.min(max, entrees.size()); i++) {
            resultat.add(entrees.get(i).getKey());
        }
        return resultat;
    }

    // ============================================================
    //  SCRIPT : recherche + filtres + masquage auto des alertes
    // ============================================================
    private static String getFilterScript() {
        return """
            (function () {
                'use strict';

                function init() {
                    var searchInput = document.getElementById('searchInput');
                    var clearBtn    = document.getElementById('clearBtn');
                    var resetBtn    = document.getElementById('resetFilters');
                    var counter     = document.getElementById('resultCount');
                    var noResult    = document.getElementById('noResult');
                    var table       = document.getElementById('dataTable');
                    var btns        = document.querySelectorAll('.filter-btn');

                    document.querySelectorAll('[data-auto-hide]').forEach(function (el) {
                        var delay = parseInt(el.getAttribute('data-auto-hide')) || 5000;
                        setTimeout(function () {
                            el.style.transition = 'opacity .5s ease, transform .5s ease';
                            el.style.opacity = '0';
                            el.style.transform = 'translateY(-8px)';
                            setTimeout(function () { el.style.display = 'none'; }, 500);
                        }, delay);
                    });

                    if (!table) {
                        if (counter) counter.textContent = '0';
                        return;
                    }

                    var rows = table.querySelectorAll('tbody tr.data-row');
                    var typeActif = '';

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
                        var tokens = tokenize(normalize(searchInput ? searchInput.value.trim() : ''));
                        var matches = 0;

                        rows.forEach(function (row) {
                            var ok = true;
                            if (typeActif && row.dataset.type !== typeActif) ok = false;

                            if (ok && tokens.length > 0) {
                                var haystack = normalize(row.dataset.search || '');
                                for (var i = 0; i < tokens.length; i++) {
                                    if (haystack.indexOf(tokens[i]) === -1) { ok = false; break; }
                                }
                            }

                            row.style.display = ok ? '' : 'none';
                            if (ok) matches++;
                        });

                        if (counter) counter.textContent = String(matches);
                        if (noResult) noResult.style.display = (matches === 0) ? 'block' : 'none';
                    }

                    function updateClear() {
                        if (!clearBtn || !searchInput) return;
                        clearBtn.style.display = searchInput.value.length > 0 ? 'flex' : 'none';
                    }

                    function setType(type) {
                        typeActif = type || '';
                        btns.forEach(function (b) {
                            b.classList.toggle('active', (b.dataset.type || '') === typeActif);
                        });
                        filtrer();
                    }

                    if (searchInput) {
                        searchInput.addEventListener('input', function () {
                            filtrer();
                            updateClear();
                        });
                        searchInput.addEventListener('keydown', function (e) {
                            if (e.key === 'Escape' || e.key === 'Esc') {
                                searchInput.value = '';
                                filtrer();
                                updateClear();
                            }
                        });
                    }

                    if (clearBtn) {
                        clearBtn.addEventListener('click', function () {
                            if (searchInput) { searchInput.value = ''; searchInput.focus(); }
                            filtrer();
                            updateClear();
                        });
                    }

                    btns.forEach(function (b) {
                        b.addEventListener('click', function () { setType(b.dataset.type); });
                    });

                    if (resetBtn) {
                        resetBtn.addEventListener('click', function () {
                            if (searchInput) searchInput.value = '';
                            updateClear();
                            setType('');
                        });
                    }

                    updateClear();
                    filtrer();
                }

                if (document.readyState === 'loading') {
                    document.addEventListener('DOMContentLoaded', init);
                } else {
                    init();
                }
            })();
        """;
    }

    // ============================================================
    //  STYLES (3D, hover, thème)
    // ============================================================
    private static String getListStyles(ThemeDefined theme) {
        StringBuilder sb = new StringBuilder();
        sb.append(":root {\n");
        sb.append(buildCssVars(theme));
        sb.append("}\n");

        sb.append("""
            * { box-sizing: border-box; margin: 0; padding: 0; }
            html, body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--bg-alt);
                color: var(--text);
                min-height: 100vh;
                font-size: 13px;
            }

            .app-container {
                display: flex;
                flex-direction: column;
                height: 100vh;
                width: 100%;
                padding: 10px 16px 8px;
                gap: 8px;
            }

            /* ==================== BOUTONS 3D ==================== */
            .btn {
                display: inline-flex; align-items: center; gap: 6px;
                padding: 8px 14px; border-radius: 9px;
                font-size: 12px; font-weight: 700;
                text-decoration: none; border: none; cursor: pointer;
                font-family: inherit; white-space: nowrap;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .btn-primary {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
                box-shadow: 0 2px 0 var(--primaire-ombre),
                            0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);
            }
            .btn-primary:hover:not(:disabled) {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primaire-ombre),
                            0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);
            }
            .btn-primary:active:not(:disabled) {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--primaire-ombre),
                            0 1px 3px color-mix(in srgb, var(--primaire) 25%, transparent);
            }
            .btn-ghost {
                background: var(--card); color: var(--text);
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 3px 8px var(--shadow);
            }
            .btn-ghost:hover {
                background: var(--primaire-leger);
                border-color: var(--primaire);
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primaire), 0 6px 12px var(--shadow);
            }
            .btn-ghost:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--border);
            }

            .btn-filter {
                display: inline-flex; align-items: center; justify-content: center;
                padding: 8px 14px; border-radius: 9px;
                font-family: inherit; font-size: 11.5px; font-weight: 800;
                letter-spacing: .4px; cursor: pointer; text-transform: uppercase;
                white-space: nowrap; text-decoration: none;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .btn-filter-secondary {
                background: var(--card); color: var(--primaire);
                border: 1.5px solid var(--primaire);
                box-shadow: 0 2px 0 var(--primaire),
                            0 3px 8px color-mix(in srgb, var(--primaire) 12%, transparent);
            }
            .btn-filter-secondary:hover {
                transform: translateY(-1px);
                background: var(--primaire-leger);
                box-shadow: 0 3px 0 var(--primaire),
                            0 6px 12px color-mix(in srgb, var(--primaire) 20%, transparent);
            }
            .btn-filter-secondary:active {
                transform: translateY(1px);
                box-shadow: 0 0 0 var(--primaire);
            }

            /* ==================== ALERTES ==================== */
            .alert {
                padding: 8px 14px; border-radius: 9px;
                font-size: 12.5px; font-weight: 600;
                display: flex; align-items: center; gap: 10px; flex-shrink: 0;
            }
            .alert-success {
                background: var(--success-subtle);
                color: var(--success-active);
                border: 1px solid var(--success);
            }
            .alert-error {
                background: var(--error-subtle);
                color: var(--error-active);
                border: 1px solid var(--error);
            }

            /* ==================== BARRE D'OUTILS ==================== */
            .filters-section { flex-shrink: 0; }
            .filters-row {
                display: flex; flex-wrap: wrap; align-items: flex-end;
                gap: 8px 12px;
                background: var(--card);
                padding: 9px 14px;
                border-radius: 12px;
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 4px 10px var(--shadow);
            }
            .filter-field {
                display: flex; flex-direction: column; gap: 3px;
                flex: 0 1 180px; min-width: 130px;
            }
            .filter-field-wide { flex: 1 1 280px; min-width: 220px; max-width: 480px; }
            .filter-field-auto { flex: 0 0 auto; }
            .filter-field label {
                font-size: 10px; font-weight: 800; color: var(--muted);
                text-transform: uppercase; letter-spacing: .5px;
            }
            .filter-buttons { display: flex; gap: 8px; align-items: center; flex: 0 0 auto; }
            .header-actions {
                display: flex; gap: 6px; flex-wrap: wrap;
                align-items: center; margin-left: auto;
            }

            .search-wrapper { position: relative; display: flex; align-items: center; }
            .search-icon {
                position: absolute; left: 11px; font-size: 13px;
                pointer-events: none; opacity: .6;
            }
            .search-input {
                width: 100%;
                padding: 7px 34px 7px 32px;
                border: 1.5px solid var(--border);
                border-radius: 8px;
                font-size: 12.5px; font-family: inherit; font-weight: 500;
                background: var(--bg); color: var(--text);
                outline: none;
                box-shadow: inset 0 1px 2px var(--shadow);
                transition: all .15s ease;
            }
            .search-input:hover { border-color: var(--primaire); background: var(--card); }
            .search-input:focus {
                border-color: var(--primaire); background: var(--card);
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--primaire) 14%, transparent);
            }
            .clear-btn {
                position: absolute; right: 7px; top: 50%; transform: translateY(-50%);
                width: 22px; height: 22px; border-radius: 50%; border: none;
                background: var(--border); color: var(--muted);
                font-size: 11px; font-weight: 700; cursor: pointer;
                display: none; align-items: center; justify-content: center;
                transition: all .15s ease;
            }
            .clear-btn:hover { background: var(--muted); color: var(--card); }

            .filters-inline { display: flex; gap: 6px; align-items: center; flex-wrap: wrap; }
            .filter-btn {
                padding: 7px 14px;
                font-size: 12px; font-weight: 700; font-family: inherit;
                border: 1.5px solid var(--border);
                border-radius: 8px;
                background: var(--card); color: var(--text);
                cursor: pointer; white-space: nowrap;
                max-width: 220px; overflow: hidden; text-overflow: ellipsis;
                box-shadow: 0 2px 0 var(--border);
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .filter-btn:hover {
                transform: translateY(-1px);
                border-color: var(--primaire);
                background: var(--primaire-leger);
                box-shadow: 0 3px 0 var(--primaire);
            }
            .filter-btn:active { transform: translateY(1px); box-shadow: 0 0 0 var(--border); }
            .filter-btn.active {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                border-color: var(--primaire-fonce);
                color: var(--text-on-primary);
                box-shadow: 0 2px 0 var(--primaire-ombre),
                            0 3px 8px color-mix(in srgb, var(--primaire) 25%, transparent);
            }

            /* ==================== SECTION / TABLEAU ==================== */
            .section {
                flex: 1 1 auto;
                display: flex; flex-direction: column;
                background: var(--card);
                border-radius: 12px;
                overflow: hidden;
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border), 0 6px 16px var(--shadow);
                min-height: 0;
            }
            .section-header {
                background: linear-gradient(180deg, var(--primaire), var(--primaire-fonce));
                color: var(--text-on-primary);
                padding: 8px 16px;
                display: flex; justify-content: space-between; align-items: center;
                flex-wrap: wrap; gap: 8px; flex-shrink: 0;
            }
            .section-title-group { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
            .section-header h2 {
                font-size: 13.5px; font-weight: 700;
                display: flex; align-items: center; gap: 8px;
            }
            .results-count {
                background: color-mix(in srgb, var(--text-on-primary) 20%, transparent);
                padding: 2px 10px; border-radius: 50px;
                font-size: 11px; font-weight: 700;
                font-variant-numeric: tabular-nums;
            }
            .section-body { flex: 1 1 auto; overflow: auto; min-height: 0; }

            .data-table {
                width: 100%;
                border-collapse: separate; border-spacing: 0;
                font-size: 12.5px;
            }
            .data-table thead th {
                position: sticky; top: 0; z-index: 5;
                background: var(--thead-bg); color: var(--thead-text);
                padding: 10px 14px; text-align: left;
                font-weight: 700; text-transform: uppercase;
                font-size: 10.5px; letter-spacing: .6px; white-space: nowrap;
                box-shadow: 0 2px 4px var(--shadow);
            }
            .data-table thead th.right  { text-align: right; }
            .data-table thead th.center { text-align: center; }
            .data-table td {
                padding: 8px 14px;
                border-bottom: 1px solid var(--border);
                vertical-align: middle;
                background: var(--card);
                transition: background .15s ease;
            }
            .data-table tbody tr {
                position: relative;
                transition: transform .15s ease, box-shadow .15s ease;
            }
            .data-table tbody tr:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 8px var(--shadow);
                z-index: 2;
            }
            .data-table tbody tr:hover td { background: var(--primaire-leger); }
            .data-table tbody tr:hover td:first-child { box-shadow: inset 3px 0 0 var(--primaire); }
            .data-table .right {
                text-align: right; font-variant-numeric: tabular-nums; font-weight: 600;
            }
            .data-table .center { text-align: center; }
            .libelle-cell {
                max-width: 260px; overflow: hidden;
                text-overflow: ellipsis; white-space: nowrap;
            }

            .code-cell {
                font-family: 'Courier New', monospace; font-size: 11.5px; font-weight: 700;
                background: var(--bg-alt); color: var(--text);
                padding: 2px 8px; border-radius: 6px;
                border: 1px solid var(--border);
                box-shadow: 0 1px 0 var(--border);
            }
            .badge {
                padding: 3px 10px; border-radius: 20px;
                font-size: 11px; font-weight: 700; white-space: nowrap;
                box-shadow: 0 1px 0 var(--shadow);
            }
            .badge-type { background: var(--info-subtle); color: var(--info-active); }

            .btn-icon {
                display: inline-flex; align-items: center; justify-content: center;
                width: 30px; height: 30px; margin: 0 2px;
                border-radius: 8px; font-size: 14px; text-decoration: none;
                background: var(--card); color: var(--text);
                border: 1px solid var(--border);
                box-shadow: 0 2px 0 var(--border);
                cursor: pointer;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .btn-icon:hover {
                transform: translateY(-1px);
                background: var(--primaire-leger);
                border-color: var(--primaire);
                box-shadow: 0 3px 0 var(--primaire);
            }
            .btn-icon:active { transform: translateY(1px); box-shadow: 0 0 0 var(--border); }
            .btn-icon.js-delete:hover {
                background: var(--error-subtle);
                border-color: var(--error);
                box-shadow: 0 3px 0 var(--error);
            }
            td.actions { white-space: nowrap; }

            .no-result {
                margin: 14px;
                padding: 18px; text-align: center;
                background: var(--primaire-leger); color: var(--primaire);
                border: 1.5px dashed var(--primaire);
                border-radius: 10px;
                font-size: 13px; font-weight: 600;
            }

            .empty-state { text-align: center; padding: 50px 20px; color: var(--muted); }
            .empty-icon { font-size: 48px; margin-bottom: 16px; }
            .empty-state h2 { font-size: 18px; color: var(--text); margin-bottom: 8px; }
            .empty-state p { font-size: 14px; max-width: 520px; margin: 0 auto; line-height: 1.5; }

            .page-footer {
                display: flex; justify-content: space-between; align-items: center;
                padding: 4px 4px 0; font-size: 12px; color: var(--muted);
                flex-wrap: wrap; gap: 8px; flex-shrink: 0;
            }
            .page-footer strong { color: var(--text); }

            /* ==================== BOÎTE DE SUPPRESSION ==================== */
            .fr-dialog {
                border: 1px solid var(--border);
                border-radius: 12px;
                padding: 20px 22px;
                background: var(--card);
                color: var(--text);
                max-width: 420px;
                width: calc(100% - 32px);
                margin: auto;
                box-shadow: 0 2px 0 var(--border), 0 20px 50px rgba(15, 23, 42, .35);
            }
            .fr-dialog::backdrop { background: rgba(15, 23, 42, .55); backdrop-filter: blur(2px); }
            .fr-dialog h3 { margin: 0 0 8px; font-size: 15px; font-weight: 800; }
            .fr-dialog p { margin: 0 0 16px; color: var(--muted); font-size: 12.5px; line-height: 1.5; }
            .fr-dialog p strong { color: var(--text); font-family: 'Courier New', monospace; }
            .fr-dialog-actions { display: flex; gap: 8px; justify-content: flex-end; }

            /* ==================== RESPONSIVE ==================== */
            @media (max-width: 1100px) {
                .header-actions { margin-left: 0; flex: 1 1 100%; }
            }
            @media (max-width: 900px) {
                .app-container { height: auto; min-height: 100vh; padding: 10px; }
                .section { min-height: 300px; }
                .filter-field-wide { flex: 1 1 100%; max-width: none; }
                .filter-buttons { flex: 1 1 100%; justify-content: flex-end; }
                .data-table { font-size: 11px; }
                .data-table td, .data-table thead th { padding: 8px 10px; }
            }
            @media (max-width: 600px) {
                .btn-filter { width: 100%; }
                .header-actions .btn { flex: 1; justify-content: center; }
            }
            """);

        return sb.toString();
    }

    // ============================================================
    //  VARIABLES CSS (ThemeDefined / ThemeConfig)
    // ============================================================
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
}