import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public final class UIRapportDasip {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private UIRapportDasip() {
    }

    public static String render(
            String userEmail,
            int masqueAcces,
            String flashType,
            String flashMsg,
            String baseUrl,
            String editionUrl,
            String postUrl,
            String exportUrl,
            ThemeConfig theme,
            ThemeDefined themeDefined,
            List<RapportDasipData.DocumentRapport> rapports,
            String exerciceFiltre,
            String utilisateurFiltre) {

        ThemeConfig config = theme == null ? new ThemeConfig() : theme;
        ThemeDefined defined = themeDefined == null
                ? ThemeDefined.fromThemeConfig(config) : themeDefined;
        boolean canCreate = AccesPermissions.has(masqueAcces, "create");
        boolean canModify = AccesPermissions.has(masqueAcces, "modify");
        boolean canDelete = AccesPermissions.has(masqueAcces, "delete");
        List<RapportDasipData.DocumentRapport> lignes =
                rapports == null ? List.of() : rapports;

        StringBuilder html = new StringBuilder(16000);
        html.append("<!DOCTYPE html>\n")
                .append("<html lang=\"fr\" data-theme=\"")
                .append(defined.getMode().name().toLowerCase(Locale.ROOT))
                .append("\"><head>\n")
                .append("<meta charset=\"UTF-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<meta name=\"robots\" content=\"noindex, nofollow\">\n")
                .append("<title>DASIP — Rapports d'activités</title>\n")
                .append("<style>:root{").append(buildCssVars(config)).append("}\n")
                .append("""
                        *{box-sizing:border-box;margin:0;padding:0}
                        html,body{font-family:Inter,'Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100vh;font-size:13px}
                        .app-container{display:flex;flex-direction:column;min-height:100vh;width:100%;padding:10px 16px 8px;gap:8px}
                        .page-heading{display:flex;justify-content:center;align-items:center;text-align:center;flex-wrap:wrap;gap:8px;background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:10px 16px;border-radius:12px;box-shadow:0 2px 0 var(--primaire-ombre),0 4px 10px var(--shadow)}
                        .page-heading h1{font-size:16px;font-weight:800}
                        .page-heading p{font-size:11px;opacity:.88}
                        .header-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;margin-left:auto}
                        .btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;padding:8px 14px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;border:none;cursor:pointer;font-family:inherit;transition:transform .15s ease,box-shadow .15s ease,background .15s ease;white-space:nowrap}
                        .btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px var(--shadow)}
                        .btn-primary:hover{transform:translateY(-1px);box-shadow:0 3px 0 var(--primaire-ombre),0 6px 14px var(--shadow)}
                        .btn-ghost{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 8px var(--shadow)}
                        .btn-ghost:hover{background:var(--primaire-leger);border-color:var(--primaire);transform:translateY(-1px)}
                        .btn-danger{background:var(--error);color:#fff}
                        .btn-small{padding:6px 9px;font-size:11px}
                        .filters-section{flex-shrink:0}
                        .filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:8px 10px;background:var(--card);padding:10px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow)}
                        .filter-field{display:flex;flex-direction:column;gap:4px;flex:1 1 190px;min-width:145px}
                        .filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:.5px}
                        .filter-field input{padding:8px 10px;border:1.5px solid var(--border);border-radius:8px;font-size:12px;font-family:inherit;background:var(--bg);color:var(--text);transition:all .15s ease}
                        .filter-field input:focus{outline:none;border-color:var(--primaire);background:var(--card);box-shadow:0 0 0 3px var(--primaire-leger)}
                        .filter-buttons{display:flex;gap:8px;align-items:center;flex:0 0 auto}
                        .filter-buttons .btn{font-size:11px;text-transform:uppercase;letter-spacing:.3px}
                        .section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:220px}
                        .section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:9px 16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;flex-shrink:0}
                        .section-header h2{font-size:13px;font-weight:700}
                        .results-count{background:var(--primaire-leger);color:var(--text-on-primary);padding:3px 10px;border-radius:50px;font-size:11px;font-weight:700}
                        .section-body{flex:1 1 auto;padding:0;overflow:auto;min-height:0}
                        .data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12px}
                        .data-table thead th{position:sticky;top:0;z-index:5;background:var(--thead-bg);color:var(--thead-text);padding:10px 13px;text-align:left;font-weight:700;text-transform:uppercase;font-size:10px;letter-spacing:.55px;white-space:nowrap;box-shadow:0 2px 4px var(--shadow)}
                        .data-table td{padding:8px 13px;border-bottom:1px solid var(--border);vertical-align:middle;background:var(--card);transition:background .15s ease}
                        .report-id{display:block;color:var(--muted);font-size:10px;margin-top:3px}
                        .data-table tbody tr{transition:transform .15s ease,box-shadow .15s ease}
                        .data-table tbody tr:hover{transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow)}
                        .data-table tbody tr:hover td{background:var(--primaire-leger)}
                        .data-table .actions-cell{text-align:right;white-space:nowrap}
                        .row-actions{display:flex;justify-content:flex-end;align-items:center;gap:5px}
                        .row-delete{display:inline;margin:0}
                        .empty-state{text-align:center;padding:44px 20px;color:var(--muted)}
                        .empty-state strong{display:block;color:var(--text);font-size:15px;margin-bottom:6px}
                        .alert{padding:8px 14px;border-radius:9px;font-size:12px;font-weight:600;display:flex;align-items:center;gap:10px;flex-shrink:0}
                        .alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success)}
                        .alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error)}
                        .page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px;font-size:11px;color:var(--muted);flex-wrap:wrap;gap:8px;flex-shrink:0}
                        [hidden]{display:none!important}
                        @media(max-width:900px){.app-container{height:auto;min-height:100vh;padding:10px}.section{min-height:300px}.filter-field{flex:1 1 45%}}
                        @media(max-width:600px){.app-container{padding:8px}.filter-field{flex:1 1 100%}.filter-buttons{flex:1 1 100%}.filter-buttons .btn{flex:1}.header-actions{margin-left:0;flex:1 1 100%;justify-content:center}.page-footer{justify-content:center}}
                        </style></head><body>
                        <div class="app-container">
                        """);

        html.append("<header class=\"page-heading\"><div><h1>Rapports d'activités DASIP</h1>")
                .append("<p>Connecté : ").append(esc(userEmail))
                .append(" · Thème : ").append(esc(defined.getMode().name()))
                .append("</p></div><div class=\"header-actions\">");
        if (canCreate) {
            html.append("<a class=\"btn btn-ghost\" href=\"")
                    .append(esc(editionUrl))
                    .append("?mode=formulaire&amp;nouveau=true\">＋ Ajouter un rapport</a>");
        }
        html.append("</div></header>");

        if (flashMsg != null && !flashMsg.isBlank()) {
            html.append("<div class=\"alert ")
                    .append("error".equalsIgnoreCase(flashType)
                            ? "alert-error" : "alert-success")
                    .append("\" role=\"status\">")
                    .append(esc(flashMsg)).append("</div>");
        }

        html.append("<section class=\"filters-section\"><form method=\"get\" id=\"filtersForm\" ")
                .append("action=\"").append(esc(baseUrl)).append("\" class=\"filters-row\">")
                .append("<div class=\"filter-field\"><label for=\"exerciceFiltre\">Exercice fiscal</label>")
                .append("<input id=\"exerciceFiltre\" name=\"exerciceFiltre\" value=\"")
                .append(esc(exerciceFiltre)).append("\" placeholder=\"Ex. : 2025-2026\" autocomplete=\"off\"></div>")
                .append("<div class=\"filter-field\"><label for=\"utilisateur\">Utilisateur / dernier éditeur</label>")
                .append("<input id=\"utilisateur\" name=\"utilisateur\" value=\"")
                .append(esc(utilisateurFiltre)).append("\" placeholder=\"Nom ou courriel\" autocomplete=\"off\"></div>")
                .append("<div class=\"filter-buttons\"><a class=\"btn btn-ghost\" href=\"")
                .append(esc(baseUrl)).append("\">Réinitialiser</a>")
                .append("<button class=\"btn btn-primary\" type=\"submit\">Filtrer</button></div>")
                .append("</form></section>");

        html.append("<section class=\"section\"><div class=\"section-header\">")
                .append("<h2>Liste des rapports</h2><span class=\"results-count\"><span id=\"visibleCount\">")
                .append(lignes.size()).append("</span> / ").append(lignes.size())
                .append(" rapport(s)</span></div><div class=\"section-body\">")
                .append("<table class=\"data-table\"><thead><tr>")
                .append("<th>Exercice fiscal</th><th>Date de mise à jour</th>")
                .append("<th>Période</th><th>Utilisateur</th><th>Actions</th>")
                .append("</tr></thead><tbody id=\"reportRows\">");

        for (RapportDasipData.DocumentRapport rapport : lignes) {
                String editeur = rapport.auteurMaj() != null
                        && !rapport.auteurMaj().isBlank()
                        ? rapport.auteurMaj() : rapport.creePar();
                html.append("<tr class=\"report-row\" data-exercice=\"")
                        .append(esc(rapport.exercice())).append("\" data-utilisateur=\"")
                        .append(esc(editeur)).append("\"><td>")
                        .append(esc(rapport.exercice())).append("<small class=\"report-id\">Rapport #")
                        .append(rapport.id()).append("</small></td><td>")
                        .append(rapport.misAJourLe() == null
                                ? "—" : rapport.misAJourLe().format(DATE_FORMAT))
                        .append("</td><td>").append(esc(rapport.periode()))
                        .append("</td><td>").append(esc(editeur))
                        .append("</td><td class=\"actions-cell\"><div class=\"row-actions\">");
                if (canModify) {
                    html.append("<a class=\"btn btn-primary btn-small\" href=\"")
                            .append(esc(editionUrl))
                            .append("?mode=formulaire&amp;rapportId=")
                            .append(rapport.id()).append("&amp;exercice=")
                            .append(encoder(rapport.exercice())).append("\">Modifier</a>");
                }
                html.append("<a class=\"btn btn-ghost btn-small\" href=\"")
                        .append(esc(exportUrl)).append("?rapportId=")
                        .append(rapport.id()).append("&amp;exercice=")
                        .append(encoder(rapport.exercice())).append("\">Word</a>");
                html.append("<a class=\"btn btn-ghost btn-small\" href=\"")
                        .append(esc(baseUrl)).append("?mode=imprimer&amp;rapportId=")
                        .append(rapport.id()).append("&amp;exercice=")
                        .append(encoder(rapport.exercice())).append("\">Imprimer</a>");
                if (canDelete) {
                    html.append("<form class=\"row-delete\" method=\"post\" action=\"")
                            .append(esc(postUrl))
                            .append("\" onsubmit=\"return confirm('Supprimer ce rapport ?');\">")
                            .append("<input type=\"hidden\" name=\"action\" value=\"SUPPRIMER_RAPPORT\">")
                            .append("<input type=\"hidden\" name=\"rapportId\" value=\"")
                            .append(rapport.id()).append("\">")
                            .append("<input type=\"hidden\" name=\"exercice\" value=\"")
                            .append(esc(rapport.exercice())).append("\">")
                            .append("<button class=\"btn btn-danger btn-small\" type=\"submit\">Supprimer</button>")
                            .append("</form>");
                }
            html.append("</div></td></tr>");
        }

        html.append("<tr id=\"emptyRow\" hidden><td class=\"empty-state\" colspan=\"5\">")
                .append("<strong>Aucun rapport trouvé</strong>")
                .append("Ajustez les filtres ou ajoutez un nouveau rapport.")
                .append("</td></tr></tbody></table></div></section>")
                .append("<footer class=\"page-footer\"><span>Connecté : <strong>")
                .append(esc(userEmail)).append("</strong></span><span id=\"filterStatus\">")
                .append(lignes.size()).append(" rapport(s) affiché(s)</span></footer>")
                .append("</div><script>\n")
                .append("""
                        (function(){
                          const form=document.getElementById('filtersForm');
                          const exercice=document.getElementById('exerciceFiltre');
                          const utilisateur=document.getElementById('utilisateur');
                          const count=document.getElementById('visibleCount');
                          const status=document.getElementById('filterStatus');
                          const empty=document.getElementById('emptyRow');
                          function filtrer(){
                            const ex=exercice.value.trim().toLocaleLowerCase();
                            const user=utilisateur.value.trim().toLocaleLowerCase();
                            let visible=0;
                            document.querySelectorAll('.report-row').forEach(function(row){
                              const ok=row.dataset.exercice.toLocaleLowerCase().includes(ex)
                                &&row.dataset.utilisateur.toLocaleLowerCase().includes(user);
                              row.hidden=!ok;
                              if(ok)visible++;
                            });
                            count.textContent=visible;
                            status.textContent=visible+' rapport(s) affiché(s)';
                            empty.hidden=visible!==0;
                          }
                          form.addEventListener('input',filtrer);
                          form.addEventListener('change',filtrer);
                          filtrer();
                        })();
                        </script></body></html>
                        """);
        return html.toString();
    }

    private static String buildCssVars(ThemeConfig theme) {
        String primary = couleur(theme, "primary", "#1e3a8a");
        boolean dark = theme.getMode() == ThemeConfig.Mode.DARK;
        StringBuilder vars = new StringBuilder(1000);
        vars.append("color-scheme:").append(dark ? "dark" : "light").append(';')
                .append("--primaire:").append(primary).append(';')
                .append("--primaire-fonce:").append(ThemeConfig.assombrir(primary, .25)).append(';')
                .append("--primaire-ombre:").append(ThemeConfig.assombrir(primary, .40)).append(';')
                .append("--primaire-leger:").append(dark
                        ? ThemeConfig.assombrir(primary, .70)
                        : ThemeConfig.eclaircir(primary, .88)).append(';')
                .append("--bg:").append(couleur(theme, "background", "#f4f8fc")).append(';')
                .append("--bg-alt:").append(couleur(theme, "background-alt", "#eef2f7")).append(';')
                .append("--card:").append(couleur(theme, "card-bg", "#ffffff")).append(';')
                .append("--text:").append(couleur(theme, "text-primary", "#0f172a")).append(';')
                .append("--muted:").append(couleur(theme, "text-secondary", "#475569")).append(';')
                .append("--border:").append(couleur(theme, "border", "#cbd5e1")).append(';')
                .append("--text-on-primary:").append(couleur(theme, "text-on-primary", "#ffffff")).append(';')
                .append("--thead-bg:").append(ThemeConfig.assombrir(primary, .30)).append(';')
                .append("--thead-text:").append(couleur(theme, "text-on-primary", "#ffffff")).append(';')
                .append("--success:").append(couleur(theme, "success", "#16a34a")).append(';')
                .append("--success-subtle:").append(couleur(theme, "success-subtle", "#dcfce7")).append(';')
                .append("--success-active:").append(couleur(theme, "success-active", "#166534")).append(';')
                .append("--error:").append(couleur(theme, "error", "#dc2626")).append(';')
                .append("--error-subtle:").append(couleur(theme, "error-subtle", "#fee2e2")).append(';')
                .append("--error-active:").append(couleur(theme, "error-active", "#991b1b")).append(';')
                .append("--shadow:").append(couleur(theme, "shadow", "rgba(15,23,42,.12)")).append(';');
        return vars.toString();
    }

    private static String couleur(ThemeConfig theme, String cle, String defaut) {
        String valeur = theme.get(cle);
        if (valeur == null || valeur.isBlank()) return defaut;
        String candidate = valeur.trim();
        return candidate.matches("#[0-9a-fA-F]{3,8}")
                || candidate.matches("rgba?\\([0-9.,%\\s]+\\)")
                ? candidate : defaut;
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur == null ? "" : valeur, StandardCharsets.UTF_8);
    }

    private static String esc(String valeur) {
        if (valeur == null) return "";
        return valeur.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
