import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UIAssignations {

    private static final SimpleDateFormat DATE_FORMAT =
            new SimpleDateFormat("dd/MM/yyyy HH:mm");

    private static final SimpleDateFormat DATE_SHORT =
            new SimpleDateFormat("dd/MM/yyyy");

    // ============================================================
    //  API publique
    // ============================================================
    public static String generateMesAssignations(List<AssignationLoadtz> assignations,
                                                 String userEmail,
                                                 String csrfToken,
                                                 String contextPath) {
        return generateMesAssignations(assignations, userEmail, csrfToken,
                contextPath, null, null, null, ThemeDefined.parDefaut());
    }

    public static String generateMesAssignations(List<AssignationLoadtz> assignations,
                                                 String userEmail,
                                                 String csrfToken,
                                                 String contextPath,
                                                 Map<String, String> filtresActuels) {
        return generateMesAssignations(assignations, userEmail, csrfToken,
                contextPath, filtresActuels, null, null, ThemeDefined.parDefaut());
    }

    public static String generateMesAssignations(List<AssignationLoadtz> assignations,
                                                 String userEmail,
                                                 String csrfToken,
                                                 String contextPath,
                                                 Map<String, String> filtresActuels,
                                                 List<String> entitesDispos,
                                                 List<String> emetteursDispos,
                                                 ThemeDefined theme) {

        if (assignations == null) assignations = new ArrayList<>();
        if (contextPath == null) contextPath = "";
        if (filtresActuels == null) filtresActuels = new LinkedHashMap<>();
        if (entitesDispos == null) entitesDispos = new ArrayList<>();
        if (emetteursDispos == null) emetteursDispos = new ArrayList<>();
        if (theme == null) theme = ThemeDefined.parDefaut();

        String fEntite     = NullSafe.str(filtresActuels.get("entite"));
        String fDateAssign = NullSafe.str(filtresActuels.get("dateAssignation"));
        String fStatut     = NullSafe.str(filtresActuels.get("statut"));
        String fPriorite   = NullSafe.str(filtresActuels.get("priorite"));
        String fEmetteur   = NullSafe.str(filtresActuels.get("emetteur"));

        int total = assignations.size();
        int nouvelles = 0, enCours = 0, traitees = 0, rejetees = 0;
        for (AssignationLoadtz a : assignations) {
            if (a == null || a.getStatut() == null) continue;
            switch (a.getStatut()) {
                case "NOUVELLE" -> nouvelles++;
                case "EN_COURS" -> enCours++;
                case "TRAITEE"  -> traitees++;
                case "REJETEE"  -> rejetees++;
                default -> { }
            }
        }

        StringBuilder sb = new StringBuilder(16384);

        sb.append("<!DOCTYPE html><html lang=\"fr\"><head>");
        sb.append("<meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");
        sb.append("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        sb.append("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        sb.append("<meta name=\"csrf-token\" content=\"").append(esc(csrfToken)).append("\">");
        sb.append("<title>Mes assignations</title>");
        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        sb.append("<style>").append(getThemeCss(theme)).append(getStyles()).append(getListStyles()).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class=\"app-container\">");

        // HEADER
        sb.append("<header class=\"page-header\">");
        sb.append("<div class=\"header-left\">");
        sb.append("<h1>📎 Mes assignations</h1>");
        sb.append("<p class=\"subtitle\">Documents qui vous ont été assignés — ")
          .append(esc(userEmail)).append("</p>");
        sb.append("</div>");
        sb.append("<div class=\"header-actions\">");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/list\" class=\"btn btn-ghost\">📁 Transferts</a>");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/dashboard\" class=\"btn btn-ghost\">← Dashboard</a>");
        sb.append("</div>");
        sb.append("</header>");

        // STATS
        sb.append("<section class=\"stats-grid\">");
        statCard(sb, "📋", "Total",     String.valueOf(total),     "stat-total");
        statCard(sb, "🆕", "Nouvelles", String.valueOf(nouvelles), "stat-new");
        statCard(sb, "⚙️", "En cours",  String.valueOf(enCours),   "stat-progress");
        statCard(sb, "✅", "Traitées",  String.valueOf(traitees),  "stat-done");
        statCard(sb, "❌", "Rejetées",  String.valueOf(rejetees),  "stat-rejected");
        sb.append("</section>");

        // FILTRES
        sb.append("<section class=\"filters-section\">");
        sb.append("<form id=\"filtersForm\" method=\"get\" action=\"")
          .append(esc(contextPath)).append("/admin/loadtz/mes-assignations\" class=\"filters-grid\">");

        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-entite\">Entité</label>");
        sb.append("<select id=\"f-entite\" name=\"entite\">");
        sb.append("<option value=\"\">Toutes</option>");
        if (entitesDispos.isEmpty()) {
            sb.append("<option value=\"\" disabled>— Aucune —</option>");
        } else {
            for (String e : entitesDispos) {
                if (e == null || e.isBlank()) continue;
                boolean sel = e.equals(fEntite);
                sb.append("<option value=\"").append(esc(e)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(e)).append("</option>");
            }
        }
        sb.append("</select></div>");

        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-dateAssign\">Date d'assignation</label>");
        sb.append("<input type=\"date\" id=\"f-dateAssign\" name=\"dateAssignation\" ")
          .append("value=\"").append(esc(fDateAssign)).append("\" ")
          .append("autocomplete=\"off\"/>");
        sb.append("</div>");

        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-statut\">Statut</label>");
        sb.append("<select id=\"f-statut\" name=\"statut\">");
        sb.append("<option value=\"\">Tous</option>");
        for (String s : new String[]{"NOUVELLE","EN_COURS","TRAITEE","REJETEE","ARCHIVEE"}) {
            boolean sel = s.equals(fStatut);
            sb.append("<option value=\"").append(esc(s)).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(libelleStatut(s))).append("</option>");
        }
        sb.append("</select></div>");

        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-priorite\">Priorité</label>");
        sb.append("<select id=\"f-priorite\" name=\"priorite\">");
        sb.append("<option value=\"\">Toutes</option>");
        for (String p : new String[]{"URGENTE","HAUTE","NORMALE","BASSE"}) {
            boolean sel = p.equals(fPriorite);
            sb.append("<option value=\"").append(esc(p)).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(libellePriorite(p))).append("</option>");
        }
        sb.append("</select></div>");

        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-emetteur\">Émetteur</label>");
        sb.append("<select id=\"f-emetteur\" name=\"emetteur\">");
        sb.append("<option value=\"\">Tous</option>");
        if (emetteursDispos.isEmpty()) {
            sb.append("<option value=\"\" disabled>— Aucun —</option>");
        } else {
            for (String e : emetteursDispos) {
                if (e == null || e.isBlank()) continue;
                boolean sel = e.equals(fEmetteur);
                sb.append("<option value=\"").append(esc(e)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(e)).append("</option>");
            }
        }
        sb.append("</select></div>");

        sb.append("<div class=\"filter-actions\">");
        sb.append("<button type=\"submit\" class=\"btn-filter btn-filter-primary\">");
        sb.append("🔍 Filtrer</button>");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/mes-assignations\" class=\"btn-filter btn-filter-secondary\">");
        sb.append("↺ Réinitialiser</a>");
        sb.append("</div>");

        sb.append("</form>");
        sb.append("</section>");

        // RÉSULTATS
        sb.append("<div class=\"results-header\">");
        sb.append("<span class=\"results-count\" id=\"resultsCount\">")
          .append(total)
          .append(total > 1 ? " assignations" : " assignation")
          .append("</span>");
        sb.append("<span class=\"live-indicator\" id=\"liveIndicator\">●</span>");
        sb.append("</div>");

        if (total == 0) {
            sb.append("<div class=\"empty-state\">");
            sb.append("<div class=\"empty-icon\">🎉</div>");
            sb.append("<h2>Aucune assignation</h2>");
            sb.append("<p>Vous n'avez aucun document assigné pour l'instant.</p>");
            sb.append("<a href=\"").append(esc(contextPath))
              .append("/admin/loadtz/list\" class=\"btn btn-primary\">📁 Voir les transferts</a>");
            sb.append("</div>");
        } else {
            sb.append("<div class=\"table-card\">");
            sb.append("<table class=\"data-table\" id=\"dataTable\">");
            sb.append("<thead><tr>");
            sb.append("<th>Référence</th>");
            sb.append("<th>Entité</th>");
            sb.append("<th>Émetteur</th>");
            sb.append("<th>Message</th>");
            sb.append("<th>Priorité</th>");
            sb.append("<th>Statut</th>");
            sb.append("<th>Assigné le</th>");
            sb.append("<th>Échéance</th>");
            sb.append("<th class=\"col-actions\">Actions</th>");
            sb.append("</tr></thead><tbody>");

            for (AssignationLoadtz a : assignations) {
                if (a == null) continue;
                renderRow(sb, a, userEmail, csrfToken, contextPath);
            }

            sb.append("</tbody></table>");
            sb.append("</div>");
        }

        sb.append("</div>");

        // SCRIPT
        sb.append("<script>");
        sb.append("const CTX = '").append(escJs(contextPath)).append("';\n");
        sb.append("const CSRF_TOKEN = '").append(escJs(csrfToken)).append("';\n");
        sb.append("""
            const liveIndicator = document.getElementById('liveIndicator');
            const resultsCount  = document.getElementById('resultsCount');
            const filtersForm   = document.getElementById('filtersForm');

            function updateResultsCount(n) {
                if (!resultsCount) return;
                resultsCount.textContent = n + (n > 1 ? ' assignations' : ' assignation');
            }

            if (filtersForm) {
                filtersForm.querySelectorAll('select').forEach(sel => {
                    sel.addEventListener('change', () => filtersForm.submit());
                });
            }

            // ✅ FIX : marquage automatique "lu" au chargement (une seule fois)
            document.addEventListener('DOMContentLoaded', () => {
                const dot = document.querySelector('.dot-new');
                if (dot) {
                    const tr = dot.closest('tr');
                    if (tr) {
                        const id = tr.getAttribute('data-assign-id');
                        if (id) marquerLu(id);
                    }
                }
            });

            function changerStatut(id, statut) {
                const msg = prompt('Commentaire (optionnel) :');
                if (msg === null) return;
                const params = new URLSearchParams();
                params.append('csrfToken', CSRF_TOKEN);
                params.append('id', id);
                params.append('statut', statut);
                params.append('commentaire', msg);
                fetch(CTX + '/admin/loadtz/statut-assignation', {
                    method: 'POST', credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params.toString()
                }).then(r => {
                    if (r.redirected || r.ok) location.reload();
                    else alert('Action non autorisée.');
                }).catch(() => alert('Erreur réseau'));
            }

            function marquerLu(id) {
                const params = new URLSearchParams();
                params.append('csrfToken', CSRF_TOKEN);
                params.append('id', id);
                fetch(CTX + '/admin/loadtz/marquer-lu', {
                    method: 'POST', credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params.toString()
                }).catch(() => {});
            }

            // ✅ FIX : fonction manquante — désassigner
            function desassigner(assignationId, loadtzId) {
                if (!confirm('Retirer cette assignation ?')) return;
                const params = new URLSearchParams();
                params.append('csrfToken', CSRF_TOKEN);
                params.append('id', assignationId);
                params.append('loadtzId', loadtzId);
                fetch(CTX + '/admin/loadtz/desassigner', {
                    method: 'POST', credentials: 'same-origin',
                    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                    body: params.toString()
                }).then(r => {
                    if (r.status === 204 || r.ok || r.redirected) {
                        location.reload();
                    } else if (r.status === 403) {
                        alert('Jeton CSRF ou session invalide.');
                    } else {
                        alert('Erreur lors de la désassignation.');
                    }
                }).catch(() => alert('Erreur réseau'));
            }
        """);
        sb.append("</script>");

        sb.append("</body></html>");
        // ✅ FIX : ne plus appeler UILoadtz.injectThemeCss — ThemeDefined est déjà appliqué
        return sb.toString();
    }


    private static void renderRow(StringBuilder sb,
                                  AssignationLoadtz a,
                                  String userEmail,
                                  String csrfToken,
                                  String contextPath) {

        String statut   = safeStr(a.getStatut());
        String priorite = safeStr(a.getPriorite());
        String statutCls = statutCss(statut);
        String prioCls   = prioriteCss(priorite);

        String loadtzIdEnc = urlEncode(String.valueOf(a.getLoadtzId()));

        boolean nonLue   = "NOUVELLE".equals(statut) && a.getDateLecture() == null;
        boolean enRetard = a.getDateEcheance() != null
                        && a.getDateEcheance().before(new Date())
                        && !"TRAITEE".equals(statut)
                        && !"REJETEE".equals(statut);

        sb.append("<tr class=\"");
        if (nonLue)   sb.append("row-new ");
        if (enRetard) sb.append("row-late ");
        sb.append("\" data-assign-id=\"").append(esc(String.valueOf(a.getId())))
          .append("\" data-statut=\"").append(esc(statut))
          .append("\" data-priorite=\"").append(esc(priorite)).append("\">");

        String ref = safeStr(a.getLoadtzReference());
        if (ref.isBlank()) ref = "Document #" + a.getLoadtzId();
        sb.append("<td><span class=\"code-cell\">")
          .append(esc(ref)).append("</span>");
        if (nonLue) sb.append(" <span class=\"dot-new\" title=\"Non lue\"></span>");
        sb.append("</td>");

        sb.append("<td>").append(esc(safeStr(a.getLoadtzEntite()))).append("</td>");

        String emetteur = safeStr(a.getAssigneParNomComplet());
        if (emetteur.isBlank()) emetteur = safeStr(a.getAssignePar());
        sb.append("<td>").append(esc(emetteur)).append("</td>");

        String msg = safeStr(a.getMessage());
        if (msg.length() > 60) msg = msg.substring(0, 60) + "…";
        sb.append("<td class=\"obj-cell\">").append(esc(msg)).append("</td>");

        sb.append("<td><span class=\"badge ").append(prioCls).append("\">")
          .append(esc(libellePriorite(priorite))).append("</span></td>");

        sb.append("<td><span class=\"badge ").append(statutCls).append("\">")
          .append(esc(libelleStatut(statut))).append("</span></td>");

        sb.append("<td class=\"date-cell\">")
          .append(a.getDateAssignation() != null
                  ? DATE_FORMAT.format(a.getDateAssignation()) : "—")
          .append("</td>");

        sb.append("<td class=\"date-cell");
        if (enRetard) sb.append(" date-late");
        sb.append("\">")
          .append(a.getDateEcheance() != null
                  ? DATE_SHORT.format(a.getDateEcheance()) : "—")
          .append("</td>");

        sb.append("<td class=\"actions\">");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/view/").append(loadtzIdEnc)
          .append("\" class=\"icon-btn\" title=\"Ouvrir\">👁️</a>");

        if ("NOUVELLE".equals(statut)) {
            sb.append("<button type=\"button\" class=\"icon-btn icon-progress\" title=\"Démarrer\" ")
              .append("onclick=\"changerStatut('").append(escJs(String.valueOf(a.getId())))
              .append("','EN_COURS')\">▶️</button>");
        }
        if ("EN_COURS".equals(statut)) {
            sb.append("<button type=\"button\" class=\"icon-btn icon-ok\" title=\"Traiter\" ")
              .append("onclick=\"changerStatut('").append(escJs(String.valueOf(a.getId())))
              .append("','TRAITEE')\">✅</button>");
        }
        if (!"TRAITEE".equals(statut) && !"REJETEE".equals(statut)) {
            sb.append("<button type=\"button\" class=\"icon-btn icon-danger\" title=\"Rejeter\" ")
              .append("onclick=\"changerStatut('").append(escJs(String.valueOf(a.getId())))
              .append("','REJETEE')\">❌</button>");
        }
        sb.append("</td>");
        sb.append("</tr>");
    }


    public static String generateBlocAssignations(Loadtz l,
                                                  List<AssignationLoadtz> assignations,
                                                  List<User> destinataires,
                                                  String userEmail,
                                                  String csrfToken,
                                                  String contextPath,
                                                  boolean peutAssigner,
                                                  boolean peutVoir) {

        if (l == null || contextPath == null) return "";
        if (assignations == null) assignations = new ArrayList<>();
        if (destinataires == null) destinataires = new ArrayList<>();

        StringBuilder sb = new StringBuilder();
        sb.append("<section class=\"assign-section\">");

        sb.append("<div class=\"assign-header\">");
        sb.append("<h2 class=\"assign-title\">📎 Assignations</h2>");
        sb.append("<span class=\"assign-count\">").append(assignations.size())
          .append(assignations.size() > 1 ? " personne(s)" : " personne")
          .append("</span>");
        sb.append("</div>");

        if (peutAssigner) {
            sb.append("<form method=\"post\" action=\"")
              .append(esc(contextPath)).append("/admin/loadtz/assigner\" ")
              .append("class=\"assign-form\" id=\"assignForm\">");
            sb.append("<input type=\"hidden\" name=\"csrfToken\" value=\"")
              .append(esc(csrfToken)).append("\">");
            sb.append("<input type=\"hidden\" name=\"loadtzId\" value=\"")
              .append(l.getId()).append("\">");

            sb.append("<div class=\"assign-form-grid\">");

            sb.append("<div class=\"assign-field assign-field-wide\">");
            sb.append("<label for=\"af-dest\">👤 Destinataire <span class=\"req\">*</span></label>");
            sb.append("<input type=\"text\" id=\"af-dest\" name=\"emailDestinataire\" ")
              .append("list=\"af-dest-list\" required autocomplete=\"off\" ")
              .append("placeholder=\"Tapez un nom ou un email…\">");
            sb.append("<datalist id=\"af-dest-list\">");
            for (User u : destinataires) {
                if (u == null || u.getEmail() == null) continue;
                String label = (safeStr(u.getPrenom()) + " " + safeStr(u.getNom())
                        + " — " + safeStr(u.getPoste())).trim();
                sb.append("<option value=\"").append(esc(u.getEmail())).append("\">")
                  .append(esc(label)).append("</option>");
            }
            sb.append("</datalist>");
            sb.append("</div>");

            sb.append("<div class=\"assign-field\">");
            sb.append("<label for=\"af-prio\">⚡ Priorité</label>");
            sb.append("<select id=\"af-prio\" name=\"priorite\">");
            sb.append("<option value=\"BASSE\">Basse</option>");
            sb.append("<option value=\"NORMALE\" selected>Normale</option>");
            sb.append("<option value=\"HAUTE\">Haute</option>");
            sb.append("<option value=\"URGENTE\">Urgente</option>");
            sb.append("</select></div>");

            sb.append("<div class=\"assign-field\">");
            sb.append("<label for=\"af-echeance\">📅 Échéance</label>");
            sb.append("<input type=\"date\" id=\"af-echeance\" name=\"dateEcheance\">");
            sb.append("</div>");

            sb.append("<div class=\"assign-field assign-field-full\">");
            sb.append("<label for=\"af-msg\">💬 Message (optionnel)</label>");
            sb.append("<textarea id=\"af-msg\" name=\"message\" rows=\"2\" ")
              .append("placeholder=\"Précisez ce que vous attendez…\"></textarea>");
            sb.append("</div>");

            sb.append("</div>");

            sb.append("<div class=\"assign-form-actions\">");
            sb.append("<button type=\"submit\" class=\"btn-assign\">");
            sb.append("📤 Assigner le document</button>");
            sb.append("</div>");

            sb.append("</form>");
        }

        if (peutVoir && !assignations.isEmpty()) {
            sb.append("<div class=\"assign-list\">");
            for (AssignationLoadtz a : assignations) {
                if (a == null) continue;
                renderAssignationRow(sb, a, userEmail, csrfToken, contextPath);
            }
            sb.append("</div>");
        } else if (peutVoir) {
            sb.append("<p class=\"assign-empty\">Aucune assignation pour ce document.</p>");
        }

        sb.append("</section>");
        return sb.toString();
    }

    private static void renderAssignationRow(StringBuilder sb,
                                             AssignationLoadtz a,
                                             String userEmail,
                                             String csrfToken,
                                             String contextPath) {

        String statut   = safeStr(a.getStatut());
        String priorite = safeStr(a.getPriorite());
        String statutCls = statutCss(statut);
        String prioCls   = prioriteCss(priorite);

        boolean moi = userEmail != null && userEmail.equalsIgnoreCase(a.getAssigneA());
        boolean peutSupprimer = moi || (userEmail != null
                && userEmail.equalsIgnoreCase(a.getAssignePar()));

        sb.append("<div class=\"assign-row");
        if (moi) sb.append(" assign-row-me");
        sb.append("\">");

        sb.append("<div class=\"assign-row-id\">");
        String destNom = safeStr(a.getAssigneANomComplet());
        if (destNom.isBlank()) destNom = safeStr(a.getAssigneA());
        sb.append("<span class=\"avatar\">")
          .append(esc(initiales(destNom)))
          .append("</span>");
        sb.append("<div class=\"assign-row-who\">");
        sb.append("<span class=\"who-name\">").append(esc(destNom)).append("</span>");
        if (moi) sb.append("<span class=\"who-me\">(vous)</span>");
        sb.append("<span class=\"who-date\">Assigné le ")
          .append(a.getDateAssignation() != null
                  ? DATE_FORMAT.format(a.getDateAssignation()) : "—")
          .append("</span>");
        sb.append("</div></div>");

        sb.append("<div class=\"assign-row-body\">");
        sb.append("<div class=\"assign-row-tags\">");
        sb.append("<span class=\"badge ").append(statutCls).append("\">")
          .append(esc(libelleStatut(statut))).append("</span>");
        sb.append("<span class=\"badge ").append(prioCls).append("\">")
          .append(esc(libellePriorite(priorite))).append("</span>");
        if (a.getDateEcheance() != null) {
            sb.append("<span class=\"badge badge-wait\">📅 ")
              .append(DATE_SHORT.format(a.getDateEcheance())).append("</span>");
        }
        sb.append("</div>");

        String msg = safeStr(a.getMessage());
        if (!msg.isBlank()) {
            sb.append("<p class=\"assign-row-msg\">").append(esc(msg)).append("</p>");
        }
        if (a.getCommentaireTraitement() != null && !a.getCommentaireTraitement().isBlank()) {
            sb.append("<p class=\"assign-row-comment\">💬 ")
              .append(esc(a.getCommentaireTraitement())).append("</p>");
        }
        sb.append("</div>");

        sb.append("<div class=\"assign-row-actions\">");
        if (peutSupprimer) {
            sb.append("<button type=\"button\" class=\"icon-btn icon-danger\" ")
              .append("title=\"Retirer cette assignation\" ")
              .append("onclick=\"desassigner('")
              .append(escJs(String.valueOf(a.getId()))).append("','")
              .append(escJs(String.valueOf(a.getLoadtzId())))
              .append("')\">🗑️</button>");
        }
        sb.append("</div>");

        sb.append("</div>");
    }

    // ============================================================
    //  Helpers
    // ============================================================
    private static void statCard(StringBuilder sb, String ico, String label,
                                 String value, String cls) {
        sb.append("<div class=\"stat-card ").append(cls).append("\">");
        sb.append("<span class=\"stat-ico\">").append(ico).append("</span>");
        sb.append("<div class=\"stat-body\">");
        sb.append("<span class=\"stat-value\">").append(esc(value)).append("</span>");
        sb.append("<span class=\"stat-label\">").append(esc(label)).append("</span>");
        sb.append("</div></div>");
    }

    private static String statutCss(String statut) {
        return switch (statut) {
            case "TRAITEE"  -> "badge-ok";
            case "REJETEE"  -> "badge-err";
            case "EN_COURS" -> "badge-progress";
            case "ARCHIVEE" -> "badge-archived";
            default         -> "badge-wait";
        };
    }

    private static String libelleStatut(String statut) {
        return switch (statut) {
            case "NOUVELLE" -> "🆕 Nouvelle";
            case "EN_COURS" -> "⚙️ En cours";
            case "TRAITEE"  -> "✅ Traitée";
            case "REJETEE"  -> "❌ Rejetée";
            case "ARCHIVEE" -> "📦 Archivée";
            default         -> statut;
        };
    }

    private static String prioriteCss(String priorite) {
        return switch (priorite) {
            case "URGENTE" -> "badge-urgent";
            case "HAUTE"   -> "badge-high";
            case "BASSE"   -> "badge-low";
            default        -> "badge-normal";
        };
    }

    private static String libellePriorite(String priorite) {
        return switch (priorite) {
            case "URGENTE" -> "🔥 Urgente";
            case "HAUTE"   -> "⚠️ Haute";
            case "BASSE"   -> "🌱 Basse";
            default        -> "• Normale";
        };
    }

    private static String initiales(String nom) {
        if (nom == null || nom.isBlank()) return "?";
        String[] parts = nom.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, parts.length); i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Character.toUpperCase(parts[i].charAt(0)));
            }
        }
        return sb.length() == 0 ? "?" : sb.toString();
    }

    // ============================================================
    //  Utilitaires
    // ============================================================
    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String escJs(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '\'' -> out.append("\\'");
                case '"'  -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<'  -> out.append("\\u003C");
                case '>'  -> out.append("\\u003E");
                case '&'  -> out.append("\\u0026");
                case '\u2028' -> out.append("\\u2028");
                case '\u2029' -> out.append("\\u2029");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04X", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }

    private static String urlEncode(String s) {
        if (s == null) return "";
        try {
            return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private static String safeStr(String s) { return s == null ? "" : s; }

    // ============================================================
    //  Thème — STRICTEMENT aligné sur UIFormulaireLoadtzStyles
    // ============================================================
    static String getThemeCss(ThemeDefined theme) {
        if (theme == null) theme = ThemeDefined.parDefaut();

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        StringBuilder css = new StringBuilder(2048);

        // 1) Variables --color-* officielles
        css.append(theme.toCss());

        // 2) Alias historiques + ombres calculées (identique au formulaire)
        css.append(":root {\n");
        css.append("  --primary-rgb: ").append(primaryRgb).append(";\n");

        css.append("  --rouge:        var(--color-primary);\n");
        css.append("  --rouge-fonce:  var(--color-primary-hover);\n");
        css.append("  --rouge-clair:  var(--color-primary-subtle);\n");
        css.append("  --rouge-active: var(--color-primary-active);\n");

        css.append("  --bleu:        var(--color-institutional-blue);\n");
        css.append("  --bleu-leger:  var(--color-institutional-blue-pale);\n");
        css.append("  --bleu-clair:  var(--color-institutional-blue-soft);\n");
        css.append("  --bleu-deep:   var(--color-institutional-blue-deep);\n");

        css.append("  --vert:          var(--color-success);\n");
        css.append("  --vert-clair:    var(--color-success-subtle);\n");
        css.append("  --orange:        var(--color-warning);\n");
        css.append("  --orange-clair:  var(--color-warning-subtle);\n");

        css.append("  --gris-bg:      var(--color-background-alt);\n");
        css.append("  --gris-card:    var(--color-surface);\n");
        css.append("  --gris-border:  var(--color-border);\n");
        css.append("  --gris-divider: var(--color-divider);\n");
        css.append("  --gris-surface: var(--color-surface-alt);\n");
        css.append("  --gris-texte:   var(--color-text-secondary);\n");
        css.append("  --gris-fonce:   var(--color-text-primary);\n");
        css.append("  --gris-disabled:var(--color-text-disabled);\n");
        css.append("  --txt-on-dark:  var(--color-text-on-primary);\n");

        css.append("  --shadow-btn-dark:  color-mix(in srgb, var(--rouge-active) 70%, black);\n");
        css.append("  --shadow-btn-glow:  rgba(").append(primaryRgb).append(", 0.35);\n");
        css.append("  --shadow-btn-glow-strong: rgba(").append(primaryRgb).append(", 0.45);\n");
        css.append("  --shadow-focus:     rgba(").append(primaryRgb).append(", 0.15);\n");
        css.append("  --shadow-focus-strong: rgba(").append(primaryRgb).append(", 0.25);\n");
        css.append("  --shadow-card:      0 6px 0 rgba(0,0,0,0.06), 0 12px 32px rgba(0,0,0,0.08);\n");
        css.append("  --shadow-card-soft: 0 3px 0 rgba(0,0,0,0.04), 0 6px 16px rgba(0,0,0,0.05);\n");
        css.append("  --danger-active:    var(--color-error-active);\n");
        css.append("  --danger-soft:      var(--color-error-subtle);\n");
        css.append("  --danger-dark:      color-mix(in srgb, var(--color-error-active) 70%, black);\n");
        css.append("  --danger-glow:      rgba(")
           .append(ThemeConfig.rgb(theme.get("error")))
           .append(", 0.35);\n");
        css.append("  --danger-glow-strong: rgba(")
           .append(ThemeConfig.rgb(theme.get("error")))
           .append(", 0.45);\n");
        css.append("}\n\n");

        return css.toString();
    }

    // ============================================================
    //  Styles globaux — STRICTEMENT sur variables ThemeDefined
    // ============================================================
    static String getStyles() {
        return """
            * { box-sizing: border-box; margin: 0; padding: 0; }
            html, body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--gris-bg);
                color: var(--gris-fonce);
                min-height: 100vh;
                font-size: 13px;
                -webkit-font-smoothing: antialiased;
            }
            .app-container {
                width: 100%;
                max-width: 100%;
                margin: 0;
                padding: 20px 24px;
            }
            .page-header {
                display: flex;
                justify-content: space-between;
                align-items: center;
                flex-wrap: wrap;
                gap: 16px;
                margin-bottom: 20px;
                padding-bottom: 16px;
                border-bottom: 1px solid var(--gris-border);
            }
            .page-header h1 {
                font-size: 22px;
                font-weight: 800;
                color: var(--rouge-fonce);
                letter-spacing: -0.3px;
            }
            .page-header .subtitle {
                font-size: 12px;
                color: var(--gris-texte);
                margin-top: 3px;
            }
            .header-actions { display: flex; gap: 10px; flex-wrap: wrap; }

            .btn {
                display: inline-flex;
                align-items: center;
                gap: 6px;
                padding: 10px 18px;
                border-radius: 10px;
                font-size: 13px;
                font-weight: 700;
                text-decoration: none;
                border: none;
                cursor: pointer;
                font-family: inherit;
                transition: all .15s ease;
                white-space: nowrap;
            }
            .btn-primary {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                box-shadow:
                    0 3px 0 var(--shadow-btn-dark),
                    0 4px 12px var(--shadow-btn-glow);
            }
            .btn-primary:hover {
                transform: translateY(-2px);
                box-shadow:
                    0 5px 0 var(--shadow-btn-dark),
                    0 8px 20px var(--shadow-btn-glow-strong);
            }
            .btn-ghost {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                border: 1.5px solid var(--gris-border);
                box-shadow:
                    0 2px 0 var(--gris-border),
                    0 3px 8px rgba(0,0,0,0.08);
            }
            .btn-ghost:hover {
                background: var(--gris-card);
                border-color: var(--gris-texte);
                transform: translateY(-2px);
                box-shadow:
                    0 4px 0 var(--gris-texte),
                    0 6px 14px rgba(0,0,0,0.12);
            }

            .badge {
                display: inline-block;
                padding: 4px 11px;
                border-radius: 20px;
                font-size: 11px;
                font-weight: 700;
                white-space: nowrap;
                letter-spacing: 0.2px;
            }
            .badge-ok         { background: var(--vert-clair);   color: var(--vert); }
            .badge-err        { background: var(--danger-soft);  color: var(--danger-active); }
            .badge-wait       { background: var(--orange-clair); color: var(--orange); }
            .badge-progress   { background: var(--bleu-clair);   color: var(--bleu); }
            .badge-archived   { background: var(--gris-surface); color: var(--gris-texte); }
            .badge-urgent     { background: var(--danger-soft);  color: var(--danger-active); font-weight: 800; }
            .badge-high       { background: var(--orange-clair); color: var(--orange); }
            .badge-normal     { background: var(--bleu-clair);   color: var(--bleu); }
            .badge-low        { background: color-mix(in srgb, var(--bleu-clair) 60%, var(--gris-card));
                                color: var(--bleu); opacity: 0.85; }

            .empty-state {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border-radius: 16px;
                padding: 70px 24px;
                text-align: center;
                border: 1px solid var(--gris-border);
                box-shadow: var(--shadow-card);
            }
            .empty-icon { font-size: 48px; margin-bottom: 16px; }
            .empty-state h2 { font-size: 18px; color: var(--gris-fonce); margin-bottom: 8px; }
            .empty-state p { color: var(--gris-texte); margin-bottom: 20px; }
            """;
    }

    // ============================================================
    //  Styles liste + stats + filtres + tableau + assignations
    // ============================================================
    static String getListStyles() {
        return """
            /* ===== STATS ===== */
            .stats-grid {
                display: grid;
                grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
                gap: 16px;
                margin-bottom: 24px;
            }
            .stat-card {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border-radius: 14px;
                padding: 18px 20px;
                border: 1px solid var(--gris-border);
                display: flex;
                align-items: center;
                gap: 16px;
                box-shadow: var(--shadow-card);
                transition: all .2s ease;
                position: relative;
                overflow: hidden;
            }
            .stat-card::before {
                content: '';
                position: absolute;
                top: 0; left: 0;
                width: 4px; height: 100%;
                background: var(--rouge);
            }
            .stat-card:hover {
                transform: translateY(-3px);
                box-shadow: var(--shadow-card);
            }
            .stat-total::before    { background: var(--gris-texte); }
            .stat-new::before      { background: var(--orange); }
            .stat-progress::before { background: var(--bleu); }
            .stat-done::before     { background: var(--vert); }
            .stat-rejected::before { background: var(--danger-active); }
            .stat-ico { font-size: 28px; line-height: 1; }
            .stat-body { display: flex; flex-direction: column; gap: 3px; }
            .stat-value {
                font-size: 24px; font-weight: 800;
                color: var(--gris-fonce); line-height: 1;
            }
            .stat-label {
                font-size: 11px; font-weight: 700;
                color: var(--gris-texte);
                text-transform: uppercase;
                letter-spacing: 0.6px;
            }

            /* ===== FILTRES ===== */
            .filters-section { margin-bottom: 24px; perspective: 1000px; }
            .filters-grid {
                display: grid;
                grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
                gap: 18px;
                align-items: end;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                padding: 26px 28px;
                border-radius: 16px;
                border: 1px solid var(--gris-border);
                box-shadow: var(--shadow-card);
                transition: box-shadow .25s ease;
            }
            .filters-grid:hover { box-shadow: var(--shadow-card); }
            .filter-field {
                display: flex; flex-direction: column; gap: 8px;
                transition: transform .18s ease; min-width: 0;
            }
            .filter-field:hover { transform: translateY(-2px); }
            .filter-field label {
                font-size: 10.5px; font-weight: 800;
                color: var(--gris-texte);
                text-transform: uppercase; letter-spacing: 0.6px;
            }
            .filter-field input,
            .filter-field select {
                padding: 12px 14px;
                border: 2px solid var(--gris-border);
                border-radius: 10px;
                font-size: 13px;
                font-family: inherit;
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                transition: all .18s ease;
                box-shadow:
                    0 2px 0 rgba(0,0,0,0.05),
                    inset 0 1px 2px rgba(0,0,0,0.03);
                font-weight: 500;
                width: 100%;
            }
            .filter-field input:hover,
            .filter-field select:hover {
                border-color: var(--gris-texte);
                background: var(--gris-card);
                transform: translateY(-1px);
            }
            .filter-field input:focus,
            .filter-field select:focus {
                outline: none;
                border-color: var(--rouge);
                background: var(--gris-card);
                box-shadow:
                    0 0 0 4px var(--shadow-focus),
                    0 3px 0 var(--shadow-focus-strong);
                transform: translateY(-1px);
            }

            .filter-actions {
                grid-column: 1 / -1;
                display: flex; gap: 14px;
                justify-content: flex-end; align-items: center;
                margin-top: 12px; padding-top: 20px;
                border-top: 2px dashed var(--gris-border);
            }
            .btn-filter {
                display: inline-flex;
                align-items: center; justify-content: center;
                gap: 10px;
                padding: 14px 32px;
                border-radius: 12px;
                font-family: inherit;
                font-size: 14px; font-weight: 800;
                letter-spacing: 0.4px;
                cursor: pointer; border: none; text-decoration: none;
                transition: all 0.15s ease;
                white-space: nowrap; min-width: 170px;
                text-transform: uppercase;
            }
            .btn-filter-primary {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                box-shadow:
                    0 4px 0 var(--shadow-btn-dark),
                    0 6px 14px var(--shadow-btn-glow);
            }
            .btn-filter-primary:hover {
                transform: translateY(-3px);
                background: linear-gradient(135deg,
                    color-mix(in srgb, var(--rouge) 80%, white), var(--rouge));
                box-shadow:
                    0 7px 0 var(--shadow-btn-dark),
                    0 12px 24px var(--shadow-btn-glow-strong);
            }
            .btn-filter-primary:active {
                transform: translateY(2px);
                box-shadow:
                    0 1px 0 var(--shadow-btn-dark),
                    0 2px 6px var(--shadow-btn-glow);
            }
            .btn-filter-secondary {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--rouge);
                border: 2px solid var(--rouge);
                box-shadow:
                    0 4px 0 var(--rouge),
                    0 6px 14px var(--shadow-focus);
            }
            .btn-filter-secondary:hover {
                transform: translateY(-3px);
                background: linear-gradient(180deg,
                    color-mix(in srgb, var(--rouge) 10%, var(--gris-card)),
                    color-mix(in srgb, var(--rouge) 20%, var(--gris-card)));
                box-shadow:
                    0 7px 0 var(--rouge),
                    0 12px 24px var(--shadow-focus-strong);
            }
            .btn-filter-secondary:active {
                transform: translateY(2px);
                box-shadow:
                    0 1px 0 var(--rouge),
                    0 2px 6px var(--shadow-focus);
            }

            .results-header {
                display: flex; justify-content: space-between;
                align-items: center; margin-bottom: 14px; padding: 0 4px;
            }
            .results-count {
                font-size: 12px; font-weight: 700;
                color: var(--gris-texte);
                text-transform: uppercase; letter-spacing: 0.6px;
            }
            .live-indicator {
                color: var(--rouge);
                opacity: 0; transition: opacity .3s; font-size: 10px;
            }
            .live-indicator.active { opacity: 1; }

            /* ===== TABLEAU ===== */
            .table-card {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border-radius: 16px;
                overflow: hidden;
                border: 1px solid var(--gris-border);
                box-shadow: var(--shadow-card);
            }
            .data-table { width: 100%; border-collapse: collapse; }
            .data-table thead {
                background: linear-gradient(135deg, var(--bleu-deep), var(--bleu));
                color: var(--txt-on-dark);
                box-shadow: 0 3px 0 rgba(0,0,0,0.15);
            }
            .data-table th, .data-table td {
                padding: 13px 16px;
                text-align: left;
                font-size: 12.5px;
            }
            .data-table th {
                font-weight: 700; text-transform: uppercase;
                font-size: 10.5px; letter-spacing: 0.6px;
                color: var(--txt-on-dark);
            }
            .data-table tbody tr {
                border-bottom: 1px solid var(--gris-divider);
                transition: all .18s ease;
            }
            .data-table tbody tr:hover {
                background: linear-gradient(90deg, var(--rouge-clair), var(--gris-card));
                transform: translateX(2px);
                box-shadow: -4px 0 0 var(--rouge);
            }
            .data-table tbody tr:last-child { border-bottom: none; }

            .row-new { background: color-mix(in srgb, var(--orange) 8%, var(--gris-card)); }
            .row-late { background: color-mix(in srgb, var(--danger-active) 8%, var(--gris-card)); }

            .code-cell {
                font-family: 'JetBrains Mono', 'Courier New', monospace;
                font-size: 11.5px;
                background: linear-gradient(180deg, var(--gris-surface), var(--gris-border));
                padding: 3px 9px;
                border-radius: 6px;
                color: var(--gris-fonce);
                font-weight: 600;
            }
            .obj-cell {
                max-width: 240px; overflow: hidden;
                text-overflow: ellipsis; white-space: nowrap;
                color: var(--gris-texte);
            }
            .date-cell {
                font-size: 11.5px; color: var(--gris-texte);
                white-space: nowrap; font-weight: 500;
            }
            .date-late { color: var(--danger-active); font-weight: 700; }
            .dot-new {
                display: inline-block;
                width: 10px; height: 10px;
                border-radius: 50%;
                background: var(--orange);
                margin-left: 6px;
                box-shadow: 0 0 0 3px color-mix(in srgb, var(--orange) 25%, transparent);
                animation: pulse 1.6s infinite;
            }
            @keyframes pulse {
                0%,100% { box-shadow: 0 0 0 3px color-mix(in srgb, var(--orange) 25%, transparent); }
                50%     { box-shadow: 0 0 0 7px color-mix(in srgb, var(--orange) 0%, transparent); }
            }
            .col-actions { text-align: center; }
            .actions { text-align: center; white-space: nowrap; }

            .icon-btn {
                display: inline-flex;
                align-items: center; justify-content: center;
                width: 32px; height: 32px;
                border-radius: 9px;
                background: linear-gradient(180deg, var(--gris-surface), var(--gris-border));
                border: 1px solid var(--gris-border);
                cursor: pointer; margin: 0 3px;
                font-size: 14px; text-decoration: none;
                transition: all .15s ease;
                font-family: inherit;
                box-shadow: 0 2px 0 var(--gris-border), 0 3px 8px rgba(0,0,0,0.06);
            }
            .icon-btn:hover {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                transform: translateY(-2px);
                box-shadow: 0 4px 0 var(--gris-texte), 0 6px 14px rgba(0,0,0,0.08);
                border-color: var(--gris-texte);
            }
            .icon-btn:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--gris-texte), 0 2px 4px rgba(0,0,0,0.06);
            }
            .icon-progress { color: var(--bleu); }
            .icon-progress:hover {
                background: linear-gradient(180deg,
                    var(--bleu-clair),
                    color-mix(in srgb, var(--bleu-clair) 80%, var(--bleu)));
                border-color: var(--bleu);
                box-shadow: 0 4px 0 var(--bleu),
                            0 6px 14px color-mix(in srgb, var(--bleu) 20%, transparent);
            }
            .icon-ok { color: var(--vert); }
            .icon-ok:hover {
                background: linear-gradient(180deg,
                    var(--vert-clair),
                    color-mix(in srgb, var(--vert-clair) 80%, var(--vert)));
                border-color: var(--vert);
                box-shadow: 0 4px 0 var(--vert),
                            0 6px 14px color-mix(in srgb, var(--vert) 20%, transparent);
            }
            .icon-danger { color: var(--danger-active); }
            .icon-danger:hover {
                background: linear-gradient(180deg,
                    var(--danger-soft),
                    color-mix(in srgb, var(--danger-soft) 80%, var(--danger-active)));
                border-color: var(--danger-active);
                box-shadow: 0 4px 0 var(--danger-active),
                            0 6px 14px var(--danger-glow);
            }

            /* ===== BLOC ASSIGNATIONS ===== */
            .assign-section {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border: 1px solid var(--gris-border);
                border-radius: 16px;
                padding: 24px 26px;
                margin-top: 24px;
                box-shadow: var(--shadow-card);
            }
            .assign-header {
                display: flex; justify-content: space-between;
                align-items: center; margin-bottom: 18px;
                padding-bottom: 14px;
                border-bottom: 2px dashed var(--gris-border);
            }
            .assign-title {
                font-size: 16px; font-weight: 800;
                color: var(--rouge-fonce);
            }
            .assign-count {
                font-size: 11px; font-weight: 700;
                color: var(--gris-texte);
                background: var(--gris-card);
                padding: 4px 12px;
                border-radius: 20px;
                border: 1px solid var(--gris-border);
            }
            .assign-form {
                background: var(--gris-card);
                border: 1px solid var(--gris-border);
                border-radius: 12px;
                padding: 20px;
                margin-bottom: 22px;
                box-shadow: inset 0 1px 0 var(--gris-card);
            }
            .assign-form-grid {
                display: grid;
                grid-template-columns: 1fr 1fr;
                gap: 16px;
            }
            .assign-field { display: flex; flex-direction: column; gap: 8px; }
            .assign-field-wide { grid-column: span 1; }
            .assign-field-full { grid-column: span 2; }
            .assign-field label {
                font-size: 10.5px; font-weight: 800;
                color: var(--gris-texte);
                text-transform: uppercase; letter-spacing: 0.6px;
            }
            .req { color: var(--rouge); }
            .assign-field input,
            .assign-field select,
            .assign-field textarea {
                padding: 12px 14px;
                border: 2px solid var(--gris-border);
                border-radius: 10px;
                font-size: 13px;
                font-family: inherit;
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                transition: all .18s ease;
                font-weight: 500;
                resize: vertical;
            }
            .assign-field input:focus,
            .assign-field select:focus,
            .assign-field textarea:focus {
                outline: none;
                border-color: var(--rouge);
                background: var(--gris-card);
                box-shadow: 0 0 0 4px var(--shadow-focus);
            }
            .assign-form-actions {
                display: flex; justify-content: flex-end;
                margin-top: 18px; padding-top: 16px;
                border-top: 1px dashed var(--gris-border);
            }
            .btn-assign {
                display: inline-flex;
                align-items: center; gap: 8px;
                padding: 13px 30px;
                border-radius: 11px;
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                font-family: inherit;
                font-size: 13px; font-weight: 800;
                letter-spacing: 0.4px;
                border: none; cursor: pointer;
                box-shadow:
                    0 4px 0 var(--shadow-btn-dark),
                    0 6px 14px var(--shadow-btn-glow);
                transition: all .15s ease;
                text-transform: uppercase;
            }
            .btn-assign:hover {
                transform: translateY(-3px);
                box-shadow:
                    0 7px 0 var(--shadow-btn-dark),
                    0 12px 24px var(--shadow-btn-glow-strong);
            }
            .btn-assign:active {
                transform: translateY(2px);
                box-shadow:
                    0 1px 0 var(--shadow-btn-dark),
                    0 2px 6px var(--shadow-btn-glow);
            }
            .assign-list {
                display: flex; flex-direction: column; gap: 12px;
            }
            .assign-row {
                display: grid;
                grid-template-columns: 240px 1fr auto;
                gap: 18px;
                align-items: center;
                padding: 16px 18px;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border: 1px solid var(--gris-border);
                border-radius: 12px;
                transition: all .18s ease;
            }
            .assign-row:hover {
                transform: translateY(-2px);
                box-shadow: var(--shadow-card-soft);
                border-color: var(--gris-texte);
            }
            .assign-row-me {
                background: linear-gradient(145deg, var(--bleu-clair), var(--gris-card));
                border-color: var(--bleu);
            }
            .assign-row-id { display: flex; align-items: center; gap: 12px; }
            .avatar {
                width: 40px; height: 40px;
                border-radius: 12px;
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                font-weight: 800; font-size: 14px;
                display: flex;
                align-items: center; justify-content: center;
                box-shadow:
                    0 3px 0 var(--shadow-btn-dark),
                    0 4px 10px var(--shadow-btn-glow);
                flex-shrink: 0;
            }
            .assign-row-who { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
            .who-name { font-weight: 700; font-size: 13px; color: var(--gris-fonce); }
            .who-me {
                font-size: 10px;
                color: var(--bleu);
                font-weight: 700;
                text-transform: uppercase; letter-spacing: 0.5px;
            }
            .who-date { font-size: 11px; color: var(--gris-texte); }
            .assign-row-body { display: flex; flex-direction: column; gap: 8px; min-width: 0; }
            .assign-row-tags { display: flex; gap: 6px; flex-wrap: wrap; }
            .assign-row-msg {
                font-size: 12.5px;
                color: var(--gris-texte);
                line-height: 1.5;
                padding-left: 10px;
                border-left: 3px solid var(--gris-border);
            }
            .assign-row-comment {
                font-size: 12px;
                color: var(--gris-texte);
                font-style: italic;
                padding: 6px 10px;
                background: var(--gris-surface);
                border-radius: 6px;
            }
            .assign-row-actions { display: flex; gap: 6px; align-items: center; }
            .assign-empty {
                text-align: center;
                color: var(--gris-texte);
                font-style: italic;
                padding: 24px;
                background: var(--gris-surface);
                border-radius: 10px;
                border: 1px dashed var(--gris-border);
            }

            /* ===== RESPONSIVE ===== */
            @media (max-width: 1200px) {
                .app-container { padding: 18px 20px; }
            }
            @media (max-width: 900px) {
                .app-container { padding: 16px 14px; }
                .filters-grid {
                    grid-template-columns: 1fr 1fr;
                    padding: 20px 18px;
                    gap: 14px;
                }
                .filter-actions { grid-column: span 2; justify-content: stretch; }
                .filter-actions .btn-filter { flex: 1; min-width: 0; }
                .stats-grid { grid-template-columns: repeat(2, 1fr); }
                .data-table { font-size: 11px; }
                .data-table th, .data-table td { padding: 10px 10px; }
                .page-header h1 { font-size: 18px; }
                .assign-form-grid { grid-template-columns: 1fr; }
                .assign-field-wide, .assign-field-full { grid-column: span 1; }
                .assign-row { grid-template-columns: 1fr; }
                .assign-row-actions { justify-content: flex-end; }
            }
            @media (max-width: 600px) {
                .filters-grid {
                    grid-template-columns: 1fr;
                    padding: 18px 16px;
                    gap: 12px;
                }
                .filter-actions {
                    grid-column: span 1;
                    flex-direction: column; align-items: stretch;
                }
                .filter-actions .btn-filter { width: 100%; }
                .table-card { border-radius: 12px; }
                .data-table th, .data-table td { padding: 8px 10px; font-size: 10.5px; }
                .icon-btn { width: 28px; height: 28px; font-size: 12px; }
                .header-actions { width: 100%; }
                .header-actions .btn { flex: 1; justify-content: center; }
                .stats-grid { grid-template-columns: 1fr 1fr; gap: 10px; }
                .stat-card { padding: 14px 16px; }
                .stat-value { font-size: 20px; }
            }
            """;
    }
}