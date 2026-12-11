
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;


public final class UIInvestissementsRenderer {

    private UIInvestissementsRenderer() {
    }

    private static final NumberFormat FORMAT_MONTANT =
            NumberFormat.getInstance(Locale.US);

    static {
        FORMAT_MONTANT.setMinimumFractionDigits(2);
        FORMAT_MONTANT.setMaximumFractionDigits(2);
        FORMAT_MONTANT.setGroupingUsed(true);
    }


    public static class LigneBailleurView {
        public Investissement projet;
        public BailleurMontant bailleurMontant;
    }

    public static class PageData {

        public String contextPath;
        public User currentUser;

        public boolean canCreate;
        public boolean canModify;
        public boolean canDelete;

        public String exerciceFilter;
        public String pouvoirFilter;
        public String secteurFilter;
        public String entiteFilter;
        public String bailleurFilter;
        public String activiteFilter;

        public List<String> exercices;
        public List<String> bailleursDisponibles;
        public List<String> activitesDisponibles;

        public List<LigneBailleurView> lignes;

        public String success;
        public String error;

        public ThemeDefined theme;
    }


    public static String render(PageData d) {

        StringBuilder sb = new StringBuilder(64_000);

        ThemeConfig.Mode mode =
                d.theme != null && d.theme.getMode() != null
                        ? d.theme.getMode()
                        : ThemeConfig.Mode.LIGHT;

        sb.append("<!DOCTYPE html>");

        sb.append("<html lang=\"fr\" data-theme=\"")
          .append(mode.name().toLowerCase())
          .append("\">");

        renderHead(sb, d);

        sb.append("<body>");
        sb.append("<div class=\"app-container\">");

        renderAlerts(sb, d);
        renderFilters(sb, d);
        renderTable(sb, d);
        renderFooter(sb, d);

        sb.append("</div>");

        sb.append("<script>");
        sb.append(UIInvestissementsRendererScripts.js());
        sb.append("</script>");

        sb.append("</body></html>");

        return sb.toString();
    }


    private static void renderHead(StringBuilder sb, PageData d) {

        sb.append("<head>");

        sb.append("<meta charset=\"UTF-8\">");

        sb.append("<meta name=\"viewport\" ")
          .append("content=\"width=device-width, initial-scale=1.0\">");

        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");

        sb.append("<title>DASIP - Gestion des Investissements</title>");

        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");

        sb.append("<style>");
        sb.append(UIInvestissementsStyles.css(d.theme));
        sb.append("</style>");

        sb.append("</head>");
    }


    private static void renderAlerts(StringBuilder sb, PageData d) {

        if (d.success != null && !d.success.isBlank()) {
            sb.append("<div class=\"alert alert-success\" data-auto-hide=\"5000\">")
              .append("✅ ")
              .append(escapeHtml(d.success))
              .append("</div>");
        }

        if (d.error != null && !d.error.isBlank()) {
            sb.append("<div class=\"alert alert-error\" data-auto-hide=\"5000\">")
              .append("❌ ")
              .append(escapeHtml(d.error))
              .append("</div>");
        }
    }


    private static void renderFilters(StringBuilder sb, PageData d) {

        String ctx = escapeHtml(d.contextPath == null ? "" : d.contextPath);

        sb.append("<section class=\"filters-section\">");

        sb.append("<form method=\"GET\" id=\"filtersForm\" action=\"")
          .append(ctx)
          .append("/ui-investissements\" class=\"filters-row\">");

        // ---------------- EXERCICE ----------------
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"exercice\">Exercice</label>");
        sb.append("<select id=\"exercice\" name=\"exercice\" ")
          .append("class=\"auto-filter\" data-reset-sub=\"true\">");
        sb.append("<option value=\"\">Tous</option>");

        if (d.exercices != null) {
            for (String ex : d.exercices) {
                if (ex == null) continue;
                sb.append("<option value=\"").append(escapeHtml(ex)).append("\"");
                if (ex.equals(d.exerciceFilter)) sb.append(" selected");
                sb.append(">").append(escapeHtml(ex)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // ---------------- POUVOIR ----------------
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"pouvoir\">Pouvoir</label>");
        sb.append("<select id=\"pouvoir\" name=\"pouvoir\" ")
          .append("class=\"auto-filter\" data-reset-sub=\"true\">");
        sb.append("<option value=\"\">Tous</option>");

        for (int i = 1; i <= 4; i++) {
            String lib = Constantes.getPouvoirLibelle(i);
            sb.append("<option value=\"").append(i).append("\"");
            if (String.valueOf(i).equals(d.pouvoirFilter)) sb.append(" selected");
            sb.append(">").append(i).append(" - ")
              .append(escapeHtml(lib)).append("</option>");
        }
        sb.append("</select></div>");

        // ---------------- SECTEUR ----------------
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"secteur\">Secteur</label>");
        sb.append("<select id=\"secteur\" name=\"secteur\" ")
          .append("class=\"auto-filter\" data-reset-sub=\"true\">");
        sb.append("<option value=\"\">Tous</option>");

        for (int i = 1; i <= 4; i++) {
            String lib = Constantes.getSecteurLibelle(i);
            sb.append("<option value=\"").append(i).append("\"");
            if (String.valueOf(i).equals(d.secteurFilter)) sb.append(" selected");
            sb.append(">").append(i).append(" - ")
              .append(escapeHtml(lib)).append("</option>");
        }
        sb.append("</select></div>");

        // ---------------- ENTITÉ ----------------
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"entite\">Entité</label>");
        sb.append("<select id=\"entite\" name=\"entite\" ")
          .append("class=\"auto-filter\" data-reset-sub=\"true\">");
        sb.append("<option value=\"\">Toutes</option>");

        if (Constantes.CODE_TO_SIGLE != null) {
            for (String code : Constantes.CODE_TO_SIGLE.keySet()) {
                String sigle = Constantes.CODE_TO_SIGLE.get(code);
                sb.append("<option value=\"").append(escapeHtml(code)).append("\"");
                if (code.equals(d.entiteFilter)) sb.append(" selected");
                sb.append(">").append(escapeHtml(sigle))
                  .append(" (").append(escapeHtml(code)).append(")</option>");
            }
        }
        sb.append("</select></div>");

        // ---------------- BAILLEUR ----------------
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"bailleur\">Bailleur</label>");
        sb.append("<select id=\"bailleur\" name=\"bailleur\" ")
          .append("class=\"auto-filter\" data-reset-activite=\"true\">");
        sb.append("<option value=\"\">Tous</option>");

        if (d.bailleursDisponibles != null) {
            for (String b : d.bailleursDisponibles) {
                if (b == null) continue;
                sb.append("<option value=\"").append(escapeHtml(b)).append("\"");
                if (d.bailleurFilter != null && b.equalsIgnoreCase(d.bailleurFilter)) {
                    sb.append(" selected");
                }
                sb.append(">").append(escapeHtml(b)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // ---------------- ACTIVITÉ ----------------
        sb.append("<div class=\"filter-field\">");
        sb.append("<label for=\"activite\">Activité</label>");
        sb.append("<select id=\"activite\" name=\"activite\" ")
          .append("class=\"auto-filter\">");
        sb.append("<option value=\"\">Toutes</option>");

        if (d.activitesDisponibles != null) {
            for (String act : d.activitesDisponibles) {
                if (act == null) continue;
                sb.append("<option value=\"").append(escapeHtml(act)).append("\"");
                if (d.activiteFilter != null && act.equalsIgnoreCase(d.activiteFilter)) {
                    sb.append(" selected");
                }
                sb.append(">").append(escapeHtml(act)).append("</option>");
            }
        }
        sb.append("</select></div>");

        // ---------------- RÉINITIALISATION ----------------
        sb.append("<div class=\"filter-buttons\">");
        sb.append("<a href=\"").append(ctx).append("/ui-investissements\" ")
          .append("class=\"btn-filter btn-filter-secondary\">")
          .append("Réinitialiser")
          .append("</a>");
        sb.append("</div>");

        // ---------------- ACTIONS GLOBALES ----------------
        sb.append("<div class=\"header-actions\">");

        if (d.canCreate) {
            sb.append("<a href=\"").append(ctx).append("/ui-form-investissement\" ")
              .append("class=\"btn btn-primary\">")
              .append("➕ Ajouter un projet")
              .append("</a>");
        }

        sb.append("<a href=\"").append(ctx).append("/ui-bailleurs\" ")
          .append("class=\"btn btn-ghost\">")
          .append("💼 Bailleurs")
          .append("</a>");

        sb.append("<a href=\"").append(ctx).append("/ui-activites\" ")
          .append("class=\"btn btn-ghost\">")
          .append("📋 Activités")
          .append("</a>");

        sb.append("<a href=\"").append(ctx).append("/ui-activites-montants\" ")
          .append("class=\"btn btn-ghost\">")
          .append("💰 Montants des activités")
          .append("</a>");

        sb.append("<a href=\"").append(ctx).append("/ui-cout-annuel-activite\" ")
          .append("class=\"btn btn-ghost\" ")
          .append("title=\"Gérer les coûts annuels par activité\">")
          .append("📅 Coûts annuels")
          .append("</a>");

        sb.append("<a href=\"").append(ctx).append("/ui-nom-projet\" ")
          .append("class=\"btn btn-ghost\" ")
          .append("title=\"Gérer les noms des projets\">")
          .append("🏷️ Noms des projets")
          .append("</a>");

        sb.append("<a href=\"").append(ctx).append("/dashboard\" ")
          .append("class=\"btn btn-ghost\">")
          .append("← Dashboard")
          .append("</a>");

        sb.append("</div>");

        sb.append("</form>");
        sb.append("</section>");
    }


    private static void renderTable(StringBuilder sb, PageData d) {

        int nb = d.lignes != null ? d.lignes.size() : 0;

        sb.append("<div class=\"section\">");

        sb.append("<div class=\"section-header\">");
        sb.append("<h2>📋 Investissements par bailleur</h2>");
        sb.append("<span class=\"results-count\">")
          .append(nb)
          .append(" ligne(s)")
          .append("</span>");
        sb.append("</div>");

        if (d.lignes == null || d.lignes.isEmpty()) {
            sb.append("<div class=\"section-body\">");
            sb.append("<div class=\"empty-state\">");
            sb.append("<div class=\"empty-icon\">📭</div>");
            sb.append("<h2>Aucune ligne trouvée</h2>");
            sb.append("<p>Aucun bailleur / investissement ne correspond aux critères sélectionnés.</p>");
            sb.append("</div></div></div>");
            return;
        }

        boolean actions = d.canModify || d.canDelete;
        int largeur = 1665 + (actions ? 0 : -90);

        sb.append("<div class=\"section-body\">");

        sb.append("<table class=\"data-table\" style=\"min-width:")
          .append(largeur).append("px\">");

        sb.append("<colgroup>");
        sb.append("<col style=\"width:105px\">");   // Projet ID
        sb.append("<col style=\"width:85px\">");    // Exercice
        sb.append("<col style=\"width:220px\">");   // Libellé
        sb.append("<col style=\"width:120px\">");   // Bailleur
        sb.append("<col style=\"width:200px\">");   // Activité
        sb.append("<col style=\"width:160px\">");   // Grand Chantier
        sb.append("<col style=\"width:120px\">");   // Département
        sb.append("<col style=\"width:115px\">");   // Pouvoir
        sb.append("<col style=\"width:115px\">");   // Secteur
        sb.append("<col style=\"width:90px\">");    // Entité
        sb.append("<col style=\"width:150px\">");   // Montant bailleur
        sb.append("<col style=\"width:150px\">");   // Total projet
        if (actions) sb.append("<col style=\"width:90px\">");
        sb.append("</colgroup>");

        sb.append("<thead><tr>");
        sb.append("<th>Projet ID</th>");
        sb.append("<th>Exercice</th>");
        sb.append("<th>Libellé</th>");
        sb.append("<th>Bailleur</th>");
        sb.append("<th>Activité</th>");
        sb.append("<th>Grand Chantier</th>");
        sb.append("<th>Département</th>");
        sb.append("<th>Pouvoir</th>");
        sb.append("<th>Secteur</th>");
        sb.append("<th>Entité</th>");
        sb.append("<th class=\"right\">Montant bailleur (Gdes)</th>");
        sb.append("<th class=\"right\">Total projet (Gdes)</th>");
        if (actions) sb.append("<th class=\"center\">Actions</th>");
        sb.append("</tr></thead><tbody>");

        for (LigneBailleurView ligne : d.lignes) {
            if (ligne == null || ligne.projet == null || ligne.bailleurMontant == null) continue;
            renderRow(sb, d, ligne.projet, ligne.bailleurMontant);
        }

        sb.append("</tbody></table>");
        sb.append("</div></div>");
    }


    private static void renderRow(StringBuilder sb, PageData d,
                                  Investissement p, BailleurMontant bm) {

        String ctx = escapeHtml(d.contextPath == null ? "" : d.contextPath);

        String pouvoirLibelle = Constantes.getPouvoirLibelle(p.getPouvoir());
        String secteurLibelle = Constantes.getSecteurLibelle(p.getSecteur());

        String entiteCode = String.format("%04d", p.getEntite());
        String sigle = Constantes.getSigleFromCode(entiteCode);
        if (sigle == null) {
            sigle = entiteCode;
        }

        String departementLib = p.getDepartement();
        if (departementLib != null) {
            String norm = Constantes.normalizeDepartmentCode(departementLib);
            if (norm != null) {
                String lib = Constantes.getDepartementLibelle(norm);
                if (lib != null) {
                    departementLib = lib;
                }
            }
        }

        String sigleBailleur = safe(bm.getSigleBailleur(), "-");
        String activiteNom   = safe(bm.getActivite(), "-");

        sb.append("<tr>");

        sb.append("<td><span class=\"code-cell\">")
          .append(escapeHtml(safe(p.getProjetId(), "-")))
          .append("</span></td>");

        sb.append("<td>")
          .append(escapeHtml(safe(p.getExerciceFiscal(), "-")))
          .append("</td>");

        sb.append("<td class=\"libelle-cell\" title=\"")
          .append(escapeHtml(safe(p.getLibelle(), "")))
          .append("\">")
          .append(escapeHtml(safe(p.getLibelle(), "-")))
          .append("</td>");

        sb.append("<td><span class=\"badge badge-entite\">")
          .append(escapeHtml(sigleBailleur))
          .append("</span></td>");

        sb.append("<td class=\"libelle-cell\" title=\"")
          .append(escapeHtml(activiteNom))
          .append("\">")
          .append(escapeHtml(activiteNom))
          .append("</td>");

        sb.append("<td>")
          .append(escapeHtml(safe(p.getGrandChantier(), "-")))
          .append("</td>");

        sb.append("<td>")
          .append(escapeHtml(safe(departementLib, "-")))
          .append("</td>");

        sb.append("<td><span class=\"badge badge-pouvoir\">")
          .append(escapeHtml(pouvoirLibelle))
          .append("</span></td>");

        sb.append("<td><span class=\"badge badge-secteur\">")
          .append(escapeHtml(secteurLibelle))
          .append("</span></td>");

        sb.append("<td><span class=\"badge badge-entite\">")
          .append(escapeHtml(sigle))
          .append("</span></td>");

        sb.append("<td class=\"right\"><strong>")
          .append(FORMAT_MONTANT.format(bm.getMontant()))
          .append("</strong></td>");

        sb.append("<td class=\"right\">")
          .append(FORMAT_MONTANT.format(p.getTtAllocations()))
          .append("</td>");

        // ---------------- ACTIONS PAR PROJET ----------------
        if (d.canModify || d.canDelete) {

            sb.append("<td class=\"center actions\">");

            if (d.canModify) {
                sb.append("<a href=\"")
                  .append(ctx)
                  .append("/ui-form-investissement?action=edit&id=")
                  .append(p.getId())
                  .append("\" class=\"icon-btn\" title=\"Modifier\">")
                  .append("✏️</a>");
            }

            if (d.canDelete) {
                sb.append("<form method=\"post\" action=\"")
                  .append(ctx)
                  .append("/ajouter\" style=\"display:inline;\" ")
                  .append("onsubmit=\"return confirm('Supprimer ce projet ?');\">");

                sb.append("<input type=\"hidden\" name=\"action\" value=\"delete\">");

                sb.append("<input type=\"hidden\" name=\"id\" value=\"")
                  .append(p.getId())
                  .append("\">");

                sb.append("<button type=\"submit\" ")
                  .append("class=\"icon-btn icon-danger\" ")
                  .append("title=\"Supprimer\">🗑️</button>");

                sb.append("</form>");
            }

            sb.append("</td>");
        }

        sb.append("</tr>");
    }

    private static void renderFooter(StringBuilder sb, PageData d) {

        int nb = d.lignes != null ? d.lignes.size() : 0;

        sb.append("<div class=\"page-footer\">");

        sb.append("<span>Connecté : <strong>");
        if (d.currentUser != null) {
            sb.append(escapeHtml(safe(d.currentUser.getNom(), "")))
              .append(" ")
              .append(escapeHtml(safe(d.currentUser.getPrenom(), "")));
        }
        sb.append("</strong></span>");

        sb.append("<span>Total lignes affichées : <strong>")
          .append(nb)
          .append("</strong></span>");

        sb.append("</div>");
    }

    // ------------------------------------------------------------
    // UTILITAIRES
    // ------------------------------------------------------------

    /** Vrai si la ligne correspond au bailleur ET à l'activité demandés (vides = ignorés). */
    public static boolean ligneCorrespond(BailleurMontant bm, String bailleur, String activite) {
        if (bm == null) return false;
        if (bailleur != null && !bailleur.isBlank()) {
            String s = bm.getSigleBailleur();
            if (s == null || !s.trim().equalsIgnoreCase(bailleur.trim())) return false;
        }
        if (activite != null && !activite.isBlank()) {
            String a = bm.getActivite();
            if (a == null || !a.trim().equalsIgnoreCase(activite.trim())) return false;
        }
        return true;
    }

    public static String escapeHtml(String s) {

        if (s == null) {
            return "";
        }

        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }
}
