import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UILoadtzHtml {

    private static final SimpleDateFormat DATE_FORMAT =
            new SimpleDateFormat("dd/MM/yyyy HH:mm");


    public static String generateListe(List<Loadtz> fichiers,
                                       String userEmail,
                                       String csrfToken,
                                       String contextPath) {
        return generateListe(fichiers, userEmail, csrfToken, contextPath, null);
    }

    public static String generateListe(List<Loadtz> fichiers,
                                       String userEmail,
                                       String csrfToken,
                                       String contextPath,
                                       Map<String, String> filtresActuels) {

        if (fichiers == null) fichiers = new ArrayList<>();
        if (contextPath == null) contextPath = "";
        if (filtresActuels == null) filtresActuels = new LinkedHashMap<>();

        String fExercice     = NullSafe.str(filtresActuels.get("exercice"));
        String fTypeBudget   = NullSafe.str(filtresActuels.get("typeBudget"));
        String fEntite       = NullSafe.str(filtresActuels.get("entite"));
        String fReference    = NullSafe.str(filtresActuels.get("reference"));
        String fReferenceMef = NullSafe.str(filtresActuels.get("referenceMef"));
        String fRefCorr      = NullSafe.str(filtresActuels.get("referenceCorrespondance"));
        String fProjetId     = NullSafe.str(filtresActuels.get("projetId"));
        String fMois         = NullSafe.str(filtresActuels.get("mois"));

        StringBuilder sb = new StringBuilder(32768);

        LoadtzData loadtzData = new LoadtzData();
        List<String> exercices         = loadtzData.findDistinctExercices();
        List<String> typeBudgetsDispos = loadtzData.findDistinctTypeBudgets();
        List<String> entitesDispos     = loadtzData.findDistinctEntites();
        List<String> projetIdsDispos   = loadtzData.findDistinctProjetIds();

        // ============================================================
        //  HEAD
        // ============================================================
        sb.append("<!DOCTYPE html><html lang=\"fr\"><head>");
        sb.append("<meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");
        sb.append("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        sb.append("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        sb.append("<meta name=\"csrf-token\" content=\"").append(esc(csrfToken)).append("\">");
        sb.append("<title>Transferts de fichiers</title>");
        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        sb.append("<style>").append(getStyles()).append(getListStyles()).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class=\"app-container\">");

        // ============================================================
        //  FILTRES
        // ============================================================
        sb.append("<section class=\"filters-section\">");
        sb.append("<form id=\"filtersForm\" method=\"get\" action=\"")
          .append(esc(contextPath)).append("/admin/loadtz/list\" class=\"filters-grid\">");

        // Exercice
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-exercice\">Exercice</label>");
        sb.append("<select id=\"f-exercice\" name=\"exercice\">");
        sb.append("<option value=\"\">Tous</option>");
        if (exercices.isEmpty()) {
            sb.append("<option value=\"\" disabled>—</option>");
        } else {
            for (String ex : exercices) {
                if (ex == null || ex.isBlank()) continue;
                boolean sel = ex.equals(fExercice);
                sb.append("<option value=\"").append(esc(ex)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(ex)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // Type de budget
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-typeBudget\">Budget</label>");
        sb.append("<select id=\"f-typeBudget\" name=\"typeBudget\">");
        sb.append("<option value=\"\">Tous</option>");
        if (typeBudgetsDispos.isEmpty()) {
            sb.append("<option value=\"\" disabled>—</option>");
        } else {
            for (String tb : typeBudgetsDispos) {
                String label = switch (tb) {
                    case "BUDGET_INITIAL"      -> "Initial";
                    case "BUDGET_RECTIFICATIF" -> "Rectificatif";
                    case "BUDGET_RECONDUIT"    -> "Reconduit";
                    case "AUTRE"               -> "Autre";
                    default                     -> tb;
                };
                boolean sel = tb.equals(fTypeBudget);
                sb.append("<option value=\"").append(esc(tb)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(label)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // Entité
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-entite\">Entité</label>");
        sb.append("<select id=\"f-entite\" name=\"entite\">");
        sb.append("<option value=\"\">Toutes</option>");
        if (entitesDispos.isEmpty()) {
            sb.append("<option value=\"\" disabled>—</option>");
        } else {
            for (String entite : entitesDispos) {
                boolean sel = entite.equals(fEntite);
                sb.append("<option value=\"").append(esc(entite)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(entite)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // Champs texte
        filtreTexteValeur(sb, "reference", "Réf. DGB", "DGB/...", fReference);
        filtreTexteValeur(sb, "referenceMef", "Réf. MEF", "MEF/...", fReferenceMef);
        filtreTexteValeur(sb, "referenceCorrespondance", "Réf. Corr.", "CORR/...", fRefCorr);

        // Projet ID
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-projetId\">Projet</label>");
        sb.append("<select id=\"f-projetId\" name=\"projetId\">");
        sb.append("<option value=\"\">Tous</option>");
        if (projetIdsDispos.isEmpty()) {
            sb.append("<option value=\"\" disabled>—</option>");
        } else {
            for (String pid : projetIdsDispos) {
                boolean sel = pid.equals(fProjetId);
                sb.append("<option value=\"").append(esc(pid)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(pid)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // Mois
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-mois\">Mois</label>");
        sb.append("<select id=\"f-mois\" name=\"mois\">");
        sb.append("<option value=\"\">Tous</option>");
        String[] moisLabels = {"Janvier","Février","Mars","Avril","Mai","Juin",
                               "Juillet","Août","Septembre","Octobre","Novembre","Décembre"};
        for (int i = 1; i <= 12; i++) {
            boolean sel = String.valueOf(i).equals(fMois);
            sb.append("<option value=\"").append(i).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(moisLabels[i - 1]).append("</option>");
        }
        sb.append("</select></div>");

        // Actions
        sb.append("<div class=\"filter-actions\">");
        sb.append("<button type=\"submit\" class=\"btn-filter btn-filter-primary\">");
        sb.append("🔍</button>");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/list\" class=\"btn-filter btn-filter-secondary\">");
        sb.append("↺</a>");
        sb.append("</div>");

        sb.append("</form>");
        sb.append("</section>");

        // ============================================================
        //  HEADER DE PAGE
        // ============================================================
        sb.append("<header class=\"page-header\">");
        sb.append("<div class=\"header-left\">");
        sb.append("<h1>📁 Transferts de fichiers</h1>");
        sb.append("<p class=\"subtitle\">Gestion des transferts Loadtz</p>");
        sb.append("</div>");
        sb.append("<div class=\"header-actions\">");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/new\" class=\"btn btn-primary\">➕ Nouveau transfert</a>");
        sb.append("</div>");
        sb.append("</header>");

        // ============================================================
        //  RÉSULTATS
        // ============================================================
        int total = fichiers.size();
        sb.append("<div class=\"results-header\">");
        sb.append("<span class=\"results-count\" id=\"resultsCount\">")
          .append(total)
          .append(total > 1 ? " transferts" : " transfert")
          .append("</span>");
        sb.append("<span class=\"live-indicator\" id=\"liveIndicator\">●</span>");
        sb.append("</div>");

        if (total == 0) {
            sb.append("<div class=\"empty-state\">");
            sb.append("<div class=\"empty-icon\">📭</div>");
            sb.append("<h2>Aucun transfert trouvé</h2>");
            sb.append("<p>Aucun résultat ne correspond aux critères sélectionnés.</p>");
            sb.append("<a href=\"").append(esc(contextPath))
              .append("/admin/loadtz/new\" class=\"btn btn-primary\">➕ Créer un transfert</a>");
            sb.append("</div>");
        } else {
            sb.append("<div class=\"table-card\">");
            sb.append("<div class=\"table-scroll\">"); // <-- AJOUT DE LA DIV CONTENEUR SCROLLABLE
            sb.append("<table class=\"data-table\" id=\"dataTable\">");
            sb.append("<thead><tr>");
            sb.append("<th>Code</th>");
            sb.append("<th>Référence DGB</th>");
            sb.append("<th>Référence MEF</th>");
            sb.append("<th>Entité</th>");
            sb.append("<th>Objet</th>");
            sb.append("<th>Type Budget</th>");
            sb.append("<th>Sens</th>");
            sb.append("<th>Statut</th>");
            sb.append("<th>Date</th>");
            sb.append("<th class=\"col-actions\">Actions</th>");
            sb.append("</tr></thead><tbody>");

            for (Loadtz l : fichiers) {
                if (l == null) continue;

                String id = String.valueOf(l.getId());
                String idEnc = urlEncode(id);

                sb.append("<tr>");
                sb.append("<td><span class=\"code-cell\">")
                  .append(esc(NullSafe.str(l.getCode()))).append("</span></td>");
                sb.append("<td>").append(esc(NullSafe.str(l.getReference()))).append("</td>");
                sb.append("<td>").append(esc(NullSafe.str(l.getReferenceMef()))).append("</td>");
                sb.append("<td>").append(esc(NullSafe.str(l.getEntite()))).append("</td>");
                sb.append("<td class=\"obj-cell\">")
                  .append(esc(NullSafe.str(l.getObjet()))).append("</td>");

                String typeBudget = NullSafe.str(l.getTypeBudget());
                String typeBudgetLabel = switch (typeBudget) {
                    case "BUDGET_INITIAL"      -> "Initial";
                    case "BUDGET_RECTIFICATIF" -> "Rectificatif";
                    case "BUDGET_RECONDUIT"    -> "Reconduit";
                    case "AUTRE"               -> "Autre";
                    default                     -> "—";
                };
                sb.append("<td><span class=\"type-tag\">")
                  .append(esc(typeBudgetLabel)).append("</span></td>");

                String sens = NullSafe.str(l.getSens());
                String sensClass = "ENVOI".equalsIgnoreCase(sens) ? "badge-out" : "badge-in";
                String sensLabel = "ENVOI".equalsIgnoreCase(sens) ? "📤 Envoi" : "📥 Réception";
                sb.append("<td><span class=\"badge ").append(sensClass).append("\">")
                  .append(sensLabel).append("</span></td>");

                String statut = NullSafe.str(l.getStatut());
                String statutClass = switch (statut) {
                    case "TRAITE" -> "badge-ok";
                    case "ERREUR" -> "badge-err";
                    default -> "badge-wait";
                };
                sb.append("<td><span class=\"badge ").append(statutClass).append("\">")
                  .append(esc(statut)).append("</span></td>");

                java.util.Date d = l.getDateEffective();
                sb.append("<td class=\"date-cell\">")
                  .append(d != null ? DATE_FORMAT.format(d) : "—").append("</td>");

                // Actions
                sb.append("<td class=\"actions\">");

                sb.append("<a href=\"").append(esc(contextPath))
                  .append("/admin/loadtz/view/").append(idEnc)
                  .append("\" class=\"action-btn action-btn-view\" title=\"Voir\">👁️ Voir</a>");

                // Actions
sb.append("<td class=\"actions\">");

sb.append("<a href=\"").append(esc(contextPath))
  .append("/admin/loadtz/view/").append(idEnc)
  .append("\" class=\"action-btn action-btn-view\" title=\"Voir\">👁️ Voir</a>");

String chemin = l.getCheminFichier();

if (chemin != null && !chemin.isBlank()) {
    sb.append("<a href=\"").append(esc(contextPath))
      .append("/admin/loadtz/download/").append(idEnc)
      .append("\" class=\"action-btn action-btn-download\" title=\"Télécharger\">⬇️</a>");
}

sb.append("<a href=\"").append(esc(contextPath))
  .append("/admin/loadtz/edit/").append(idEnc)
  .append("\" class=\"action-btn action-btn-edit\" title=\"Modifier\">✏️ Modifier</a>");

sb.append("<button type=\"button\" ")
  .append("class=\"action-btn action-btn-delete js-delete-loadtz\" ")
  .append("data-delete-id=\"").append(esc(id)).append("\" ")
  .append("title=\"Supprimer\">")
  .append("🗑️ Supprimer</button>");

sb.append("</td>");
sb.append("</tr>");
            }

            sb.append("</tbody></table>");
            sb.append("</div>"); // <-- FIN DE LA DIV TABLE-SCROLL
            sb.append("</div>");
        }

        sb.append("</div>");

        sb.append(UILoadtzScript.getScript(
    contextPath == null ? "" : contextPath,
    csrfToken == null ? "" : csrfToken
));

        sb.append("</body></html>");
        return sb.toString();
    }

    // ============================================================
    //  DÉTAIL
    // ============================================================
    public static String generateDetail(Loadtz l, String contextPath) {
        if (l == null) {
            return "<!DOCTYPE html><html lang=\"fr\"><head><meta charset=\"UTF-8\">"
                 + "<meta name=\"robots\" content=\"noindex, nofollow\">"
                 + "<title>Introuvable</title></head>"
                 + "<body><h1>Transfert introuvable</h1></body></html>";
        }
        if (contextPath == null) contextPath = "";

        String idEnc = urlEncode(String.valueOf(l.getId()));

        StringBuilder sb = new StringBuilder(8192);
        sb.append("<!DOCTYPE html><html lang=\"fr\"><head>");
        sb.append("<meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");
        sb.append("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        sb.append("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        sb.append("<title>Transfert ").append(esc(NullSafe.str(l.getCode()))).append("</title>");
        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        sb.append("<style>").append(getStyles()).append(getDetailStyles()).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class=\"app-container detail-wrap\">");

        sb.append("<header class=\"page-header\">");
        sb.append("<div class=\"header-left\">");
        sb.append("<h1>📄 Détail du transfert</h1>");
        sb.append("<p class=\"subtitle\">").append(esc(NullSafe.str(l.getCode()))).append("</p>");
        sb.append("</div>");
        sb.append("<div class=\"header-actions\">");
        if (l.getCheminFichier() != null) {
            sb.append("<a href=\"").append(esc(contextPath))
              .append("/admin/loadtz/download/").append(idEnc)
              .append("\" class=\"btn btn-primary\">⬇️ Télécharger</a>");
        }
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/edit/").append(idEnc)
          .append("\" class=\"btn btn-ghost\">✏️ Modifier</a>");
        sb.append("<a href=\"").append(esc(contextPath))
          .append("/admin/loadtz/list\" class=\"btn btn-ghost\">← Retour</a>");
        sb.append("</div>");
        sb.append("</header>");

        String statut = NullSafe.str(l.getStatut());
        String statutClass = switch (statut) {
            case "TRAITE" -> "badge-ok";
            case "ERREUR" -> "badge-err";
            default -> "badge-wait";
        };
        String sens = NullSafe.str(l.getSens());
        String sensClass = "ENVOI".equalsIgnoreCase(sens) ? "badge-out" : "badge-in";

        sb.append("<div class=\"detail-badges\">");
        sb.append("<span class=\"badge ").append(sensClass).append("\">")
          .append("ENVOI".equalsIgnoreCase(sens) ? "📤 Envoi" : "📥 Réception").append("</span>");
        sb.append("<span class=\"badge ").append(statutClass).append("\">")
          .append(esc(statut)).append("</span>");
        sb.append("</div>");

        sb.append("<div class=\"detail-card\">");
        sb.append("<table class=\"detail-table\">");
        ligne(sb, "Code", l.getCode());
        ligne(sb, "Référence", l.getReference());
        ligne(sb, "Référence MEF", l.getReferenceMef());
        ligne(sb, "Référence Correspondance", l.getReferenceCorrespondance());
        ligne(sb, "Entité", l.getEntite());
        ligne(sb, "Année fiscale", l.getAnneeFiscale());
        ligne(sb, "Objet", l.getObjet());
        ligne(sb, "Code Projet PIP", l.getProjetId());
        ligne(sb, "Libellé Projet", l.getLibelleProjet());
        ligne(sb, "Type de FIOP", l.getTypeFiop());
        ligne(sb, "Type de fichier", l.getTypeFichier());
        ligne(sb, "Nom du fichier", l.getNomFichier());
        ligne(sb, "Taille", l.getTailleFormatee());
        ligne(sb, "Type MIME", l.getMimeType());
        ligne(sb, "Utilisateur", NullSafe.str(l.getMailUser()));
        ligne(sb, "Date d'envoi",
                l.getDateEnvoi() != null ? DATE_FORMAT.format(l.getDateEnvoi()) : null);
        ligne(sb, "Date de réception",
                l.getDateReception() != null ? DATE_FORMAT.format(l.getDateReception()) : null);
        ligne(sb, "Commentaire", l.getCommentaire());
        ligne(sb, "Source", l.getSource());
        sb.append("</table>");
        sb.append("</div>");

        sb.append("</div>");
        sb.append("</body></html>");
        return sb.toString();
    }

    // ============================================================
    //  DÉTAIL + ASSIGNATIONS
    // ============================================================
    public static String generateDetailAvecAssignations(Loadtz l,
                                                        List<AssignationLoadtz> assignations,
                                                        List<User> destinataires,
                                                        String userEmail,
                                                        String csrfToken,
                                                        String contextPath,
                                                        boolean peutAssigner,
                                                        boolean peutVoir) {

        if (l == null) {
            return "<!DOCTYPE html><html lang=\"fr\"><head><meta charset=\"UTF-8\">"
                 + "<meta name=\"robots\" content=\"noindex, nofollow\">"
                 + "<title>Introuvable</title></head>"
                 + "<body><h1>Transfert introuvable</h1></body></html>";
        }
        if (contextPath == null) contextPath = "";

        String detailHtml = generateDetail(l, contextPath);

        String blocAssignHtml = UIAssignations.generateBlocAssignations(
                l, assignations, destinataires, userEmail, csrfToken,
                contextPath, peutAssigner, peutVoir);

        return injecterAvantFin(detailHtml, blocAssignHtml);
    }

    private static String injecterAvantFin(String html, String bloc) {
        if (html == null) return bloc == null ? "" : bloc;
        if (bloc == null || bloc.isBlank()) return html;

        int bodyIdx = html.lastIndexOf("</body>");
        if (bodyIdx < 0) return html + bloc;

        int divIdx = html.lastIndexOf("</div>", bodyIdx);
        if (divIdx < 0) {
            return html.substring(0, bodyIdx) + bloc + html.substring(bodyIdx);
        }
        return html.substring(0, divIdx) + bloc + html.substring(divIdx);
    }

    // ============================================================
    //  HELPERS DE FILTRES
    // ============================================================
    private static void filtreTexteValeur(StringBuilder sb,
                                          String name,
                                          String label,
                                          String placeholder,
                                          String valeur) {
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"f-").append(esc(name)).append("\">")
          .append(esc(label)).append("</label>");
        sb.append("<input type=\"text\" id=\"f-").append(esc(name))
          .append("\" name=\"").append(esc(name))
          .append("\" placeholder=\"").append(esc(placeholder))
          .append("\" value=\"").append(esc(NullSafe.str(valeur)))
          .append("\" autocomplete=\"off\"/>");
        sb.append("</div>");
    }

    private static void ligne(StringBuilder sb, String label, String value) {
        sb.append("<tr>");
        sb.append("<td class=\"label\">").append(esc(label)).append("</td>");
        sb.append("<td class=\"value\">")
          .append(value != null && !value.isBlank() ? esc(value) : "<em>—</em>")
          .append("</td>");
        sb.append("</tr>");
    }

    // ============================================================
    //  UTILITAIRES
    // ============================================================
    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

   
    private static String urlEncode(String s) {
        if (s == null) return "";
        try {
            return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static String getStyles() {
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
                padding: 18px 24px;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border: 1px solid var(--gris-border);
                border-radius: 16px;
                box-shadow:
                    0 4px 0 rgba(0,0,0,0.06),
                    0 8px 24px rgba(0,0,0,0.08),
                    inset 0 1px 0 var(--gris-card);
                position: relative;
            }
            .page-header::before {
                content: '';
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 4px;
                background: linear-gradient(90deg, var(--rouge), var(--rouge-fonce));
                border-radius: 16px 16px 0 0;
            }
            .page-header h1 {
                font-size: 20px;
                font-weight: 800;
                color: var(--rouge-fonce);
                letter-spacing: -0.3px;
            }
            .page-header .subtitle {
                font-size: 12px;
                color: var(--gris-texte);
                margin-top: 4px;
            }
            .header-actions { display: flex; gap: 10px; flex-wrap: wrap; }

            .btn {
                display: inline-flex;
                align-items: center;
                gap: 8px;
                padding: 11px 20px;
                border-radius: 10px;
                font-size: 12.5px;
                font-weight: 800;
                text-decoration: none;
                border: none;
                cursor: pointer;
                font-family: inherit;
                transition: all .15s ease;
                white-space: nowrap;
                text-transform: uppercase;
                letter-spacing: 0.4px;
            }
            .btn-primary {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                box-shadow:
                    0 4px 0 var(--shadow-btn-dark),
                    0 6px 14px var(--shadow-btn-glow),
                    inset 0 1px 0 rgba(255,255,255,0.2);
            }
            .btn-primary:hover {
                transform: translateY(-3px);
                background: linear-gradient(135deg,
                    color-mix(in srgb, var(--rouge) 80%, white), var(--rouge));
                box-shadow:
                    0 7px 0 var(--shadow-btn-dark),
                    0 12px 24px var(--shadow-btn-glow-strong);
            }
            .btn-primary:active {
                transform: translateY(2px);
                box-shadow:
                    0 1px 0 var(--shadow-btn-dark),
                    0 2px 6px var(--shadow-btn-glow);
            }
            .btn-ghost {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                border: 1.5px solid var(--gris-border);
                box-shadow:
                    0 4px 0 var(--gris-border),
                    0 6px 14px rgba(0,0,0,0.08);
            }
            .btn-ghost:hover {
                transform: translateY(-3px);
                background: var(--gris-card);
                border-color: var(--gris-texte);
                box-shadow:
                    0 7px 0 var(--gris-border),
                    0 12px 24px rgba(0,0,0,0.12);
            }
            .btn-ghost:active {
                transform: translateY(2px);
                box-shadow: 0 1px 0 var(--gris-border), 0 2px 6px rgba(0,0,0,0.08);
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
            .badge-out { background: var(--bleu-leger); color: var(--bleu); }
            .badge-in  { background: var(--vert-clair); color: var(--vert); }
            .badge-ok  { background: var(--vert-clair); color: var(--vert); }
            .badge-err { background: var(--danger-soft); color: var(--danger-active); }
            .badge-wait { background: var(--orange-clair); color: var(--orange); }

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
    //  STYLES LISTE — filtres sans scroll, tableau scrollable horizontalement
    // ============================================================
    public static String getListStyles() {
        return """
            /* ===== FILTRES — UNE LIGNE, SANS DÉFILEMENT ===== */
            .filters-section { margin-bottom: 20px; }

            .filters-grid {
                display: flex;
                flex-wrap: nowrap;
                align-items: flex-end;
                gap: 6px;
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                padding: 8px 12px;
                border-radius: 12px;
                border: 1px solid var(--gris-border);
                box-shadow: 0 3px 0 var(--gris-border), 0 6px 16px rgba(0,0,0,0.06);

                overflow: visible;
                overflow-x: visible;
                overflow-y: visible;
            }

            .filter-field {
                display: flex;
                flex-direction: column;
                gap: 2px;
                flex: 1 1 0;
                min-width: 0;
            }
            .filter-field label {
                font-size: 9px;
                font-weight: 800;
                color: var(--gris-texte);
                text-transform: uppercase;
                letter-spacing: 0.4px;
                white-space: nowrap;
                overflow: hidden;
                text-overflow: ellipsis;
            }
            .filter-field input,
            .filter-field select {
                width: 100%;
                padding: 6px 8px;
                border: 2px solid var(--gris-border);
                border-radius: 8px;
                font-size: 11.5px;
                font-family: inherit;
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--gris-fonce);
                font-weight: 600;
                transition: all .15s ease;
                box-shadow: 0 2px 0 rgba(0,0,0,0.05), inset 0 1px 2px rgba(0,0,0,0.03);
                text-overflow: ellipsis;
            }
            .filter-field input:hover,
            .filter-field select:hover {
                border-color: var(--gris-texte);
            }
            .filter-field input:focus,
            .filter-field select:focus {
                outline: none;
                border-color: var(--rouge);
                background: var(--gris-card);
                box-shadow: 0 0 0 3px var(--shadow-focus);
            }

            .filter-actions {
                display: flex;
                gap: 4px;
                align-items: flex-end;
                flex: 0 0 auto;
                padding-bottom: 1px;
            }
            .btn-filter {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                width: 34px;
                height: 30px;
                padding: 0;
                border-radius: 8px;
                font-family: inherit;
                font-size: 13px;
                font-weight: 800;
                cursor: pointer;
                border: none;
                text-decoration: none;
                white-space: nowrap;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .btn-filter-primary {
                background: linear-gradient(135deg, var(--rouge), var(--rouge-fonce));
                color: var(--txt-on-dark);
                box-shadow: 0 3px 0 var(--shadow-btn-dark),
                            0 5px 10px var(--shadow-btn-glow);
            }
            .btn-filter-primary:hover {
                transform: translateY(-2px);
                box-shadow: 0 5px 0 var(--shadow-btn-dark),
                            0 8px 16px var(--shadow-btn-glow-strong);
            }
            .btn-filter-primary:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--shadow-btn-dark);
            }
            .btn-filter-secondary {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--rouge);
                border: 2px solid var(--rouge);
                box-shadow: 0 3px 0 var(--rouge), 0 5px 10px var(--shadow-focus);
            }
            .btn-filter-secondary:hover {
                transform: translateY(-2px);
                background: var(--rouge-clair);
            }
            .btn-filter-secondary:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--rouge);
            }

            /* ===== RÉSULTATS ===== */
            .results-header {
                display: flex;
                justify-content: space-between;
                align-items: center;
                margin-bottom: 12px;
                padding: 0 4px;
            }
            .results-count {
                font-size: 12px;
                font-weight: 700;
                color: var(--gris-texte);
                text-transform: uppercase;
                letter-spacing: 0.6px;
            }
            .live-indicator {
                color: var(--rouge);
                opacity: 0;
                transition: opacity .3s;
                font-size: 10px;
            }
            .live-indicator.active { opacity: 1; }

            /* ===== TABLEAU ET DÉFILEMENT HORIZONTAL ===== */
            .table-card {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border-radius: 16px;
                overflow: hidden;
                border: 1px solid var(--gris-border);
                box-shadow: var(--shadow-card);
            }
            
            /* ✅ Conteneur scrollable horizontalement pour voir tous les coins du tableau */
            .table-scroll {
                width: 100%;
                overflow-x: auto;
                -webkit-overflow-scrolling: touch;
            }

            .data-table { width: 100%; border-collapse: collapse; min-width: 1050px; }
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
                font-weight: 700;
                text-transform: uppercase;
                font-size: 10.5px;
                letter-spacing: 0.6px;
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

            .code-cell {
                font-family: 'JetBrains Mono', 'Courier New', monospace;
                font-size: 11.5px;
                background: linear-gradient(180deg, var(--gris-surface), var(--gris-border));
                padding: 3px 9px;
                border-radius: 6px;
                color: var(--gris-fonce);
                font-weight: 700;
            }
            .type-tag {
                font-size: 11px;
                padding: 3px 9px;
                border-radius: 6px;
                background: var(--bleu-clair);
                color: var(--bleu);
                font-weight: 700;
            }
            .obj-cell {
                max-width: 240px;
                overflow: hidden;
                text-overflow: ellipsis;
                white-space: nowrap;
                color: var(--gris-texte);
            }
            .date-cell {
                font-size: 11.5px;
                color: var(--gris-texte);
                white-space: nowrap;
                font-weight: 500;
            }
            .col-actions { text-align: center; }
            .actions {
                text-align: center;
                white-space: nowrap;
                display: flex;
                gap: 6px;
                justify-content: center;
                align-items: center;
            }

            /* ===== BOUTONS D'ACTION ===== */
            .action-btn {
                display: inline-flex;
                align-items: center;
                gap: 6px;
                padding: 7px 12px;
                border-radius: 8px;
                font-family: inherit;
                font-size: 11.5px;
                font-weight: 800;
                letter-spacing: 0.3px;
                text-decoration: none;
                cursor: pointer;
                border: none;
                white-space: nowrap;
                text-transform: uppercase;
                transition: transform .15s ease, box-shadow .15s ease, background .15s ease;
            }
            .action-btn-view {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--bleu);
                border: 2px solid var(--bleu);
                box-shadow: 0 3px 0 var(--bleu), 0 5px 10px var(--shadow-focus);
            }
            .action-btn-view:hover {
                transform: translateY(-2px);
                background: var(--bleu-clair);
            }
            .action-btn-view:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--bleu);
            }
            .action-btn-download {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--vert);
                border: 2px solid var(--vert);
                box-shadow: 0 3px 0 var(--vert), 0 5px 10px rgba(0,128,0,0.15);
            }
            .action-btn-download:hover {
                transform: translateY(-2px);
                background: var(--vert-clair);
            }
            .action-btn-download:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--vert);
            }
            .action-btn-edit {
                background: linear-gradient(180deg, var(--gris-card), var(--gris-surface));
                color: var(--orange);
                border: 2px solid var(--orange);
                box-shadow: 0 3px 0 var(--orange), 0 5px 10px rgba(255,165,0,0.15);
            }
            .action-btn-edit:hover {
                transform: translateY(-2px);
                background: var(--orange-clair);
            }
            .action-btn-edit:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--orange);
            }
            .action-btn-delete {
                background: linear-gradient(135deg, var(--danger-active), var(--danger-dark));
                color: var(--txt-on-dark);
                box-shadow: 0 3px 0 var(--danger-dark), 0 5px 10px var(--danger-glow);
            }
            .action-btn-delete:hover {
                transform: translateY(-2px);
                box-shadow: 0 5px 0 var(--danger-dark), 0 8px 16px var(--danger-glow-strong);
            }
            .action-btn-delete:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--danger-dark), 0 2px 4px var(--danger-glow);
            }

            /* ===== RESPONSIVE ===== */
            @media (max-width: 1200px) {
                .app-container { padding: 18px 20px; }
            }
            @media (max-width: 900px) {
                .app-container { padding: 16px 14px; }
                .filters-grid {
                    flex-wrap: wrap;
                    gap: 8px;
                }
                .filter-field {
                    flex: 1 1 140px;
                    min-width: 120px;
                }
                .filter-actions {
                    flex: 1 1 100%;
                    justify-content: flex-end;
                }
                .data-table { font-size: 11px; }
                .data-table th, .data-table td { padding: 10px 10px; }
                .page-header h1 { font-size: 18px; }
            }
            @media (max-width: 600px) {
                .data-table th, .data-table td { padding: 8px 8px; font-size: 10.5px; }
                .action-btn { padding: 5px 8px; font-size: 10px; }
                .header-actions { width: 100%; }
                .header-actions .btn { flex: 1; justify-content: center; }
            }
            """;
    }

    // ============================================================
    //  STYLES DÉTAIL
    // ============================================================
    public static String getDetailStyles() {
        return """
            .detail-wrap { max-width: 1100px; margin: 0 auto; }
            .detail-badges { margin-bottom: 18px; display: flex; gap: 8px; }
            .detail-card {
                background: linear-gradient(145deg, var(--gris-card), var(--gris-surface));
                border-radius: 16px;
                overflow: hidden;
                border: 1px solid var(--gris-border);
                box-shadow: var(--shadow-card);
            }
            .detail-table { width: 100%; border-collapse: collapse; }
            .detail-table td {
                padding: 14px 20px;
                border-bottom: 1px solid var(--gris-divider);
                font-size: 13px;
                vertical-align: top;
            }
            .detail-table tr:last-child td { border-bottom: none; }
            .detail-table tr:hover td { background: var(--rouge-clair); }
            .detail-table .label {
                background: linear-gradient(180deg, var(--gris-surface), var(--gris-border));
                font-weight: 800;
                color: var(--rouge-fonce);
                width: 240px;
                font-size: 11px;
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }
            .detail-table .value { color: var(--gris-fonce); font-weight: 500; }

            @media (max-width: 700px) {
                .detail-table .label { width: 130px; font-size: 10px; padding: 10px 12px; }
                .detail-table td { padding: 10px 12px; font-size: 12px; }
            }
            """;
    }
}
