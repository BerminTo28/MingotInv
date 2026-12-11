import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class UIGuideConformite {

    private UIGuideConformite() {
    }

    public static String generateHTML(
            List<GuideConformite> guides,
            List<String> exercices,
            String exerciceFiltre,
            boolean canCreate,
            boolean canUpdate,
            boolean canDelete,
            String messageErreur,
            String messageSucces) {

        return generateHTML(
                guides, exercices, exerciceFiltre, "", "",
                canCreate, canUpdate, canDelete,
                messageErreur, messageSucces, null, "");
    }

    public static String generateHTML(
            List<GuideConformite> guides,
            List<String> exercices,
            String exerciceFiltre,
            boolean canCreate,
            boolean canUpdate,
            boolean canDelete,
            String messageErreur,
            String messageSucces,
            ThemeDefined theme,
            String csrfToken) {

        return generateHTML(
                guides, exercices, exerciceFiltre, "", "",
                canCreate, canUpdate, canDelete,
                messageErreur, messageSucces, theme, csrfToken);
    }

    // ============================================================
    // GÉNÉRATION PRINCIPALE
    // ============================================================
    public static String generateHTML(
            List<GuideConformite> guides,
            List<String> exercices,
            String exerciceFiltre,
            String entiteFiltre,
            String numeroRequisitionFiltre,
            boolean canCreate,
            boolean canUpdate,
            boolean canDelete,
            String messageErreur,
            String messageSucces,
            ThemeDefined theme,
            String csrfToken) {

        if (guides == null) guides = new ArrayList<>();
        if (exercices == null) exercices = new ArrayList<>();
        if (theme == null) theme = ThemeDefined.parDefaut();

        exerciceFiltre = safe(exerciceFiltre);
        entiteFiltre = safe(entiteFiltre);
        numeroRequisitionFiltre = safe(numeroRequisitionFiltre);
        messageErreur = safe(messageErreur);
        messageSucces = safe(messageSucces);
        csrfToken = safe(csrfToken);

        ThemeConfig themeConfig = theme.toThemeConfig();
        ThemeConfig.Mode mode = themeConfig.getMode() != null ? themeConfig.getMode() : ThemeConfig.Mode.LIGHT;

        // ---------- Listes distinctes pour les filtres ----------
        Set<String> entites = new LinkedHashSet<>();
        Set<String> requisitions = new LinkedHashSet<>();

        for (GuideConformite guide : guides) {
            if (guide == null) continue;
            String entite = safe(guide.getEntite()).trim();
            String requisition = safe(guide.getNumeroRequisition()).trim();
            if (!entite.isBlank()) entites.add(entite);
            if (!requisition.isBlank()) requisitions.add(requisition);
        }

        StringBuilder html = new StringBuilder(22000);

        html.append("<!DOCTYPE html>");
        html.append("<html lang=\"fr\" data-theme=\"").append(mode.name().toLowerCase()).append("\">");
        html.append("<head>");
        html.append("<meta charset=\"UTF-8\">");
        html.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        html.append("<title>Guides de conformité - DASIP</title>");
        html.append("<link rel=\"preconnect\" href=\"https://fonts.googleapis.com\">");
        html.append("<link rel=\"preconnect\" href=\"https://fonts.gstatic.com\" crossorigin>");
        html.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        html.append("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");

        html.append("<style>");
        html.append(":root {\n");
        html.append(buildCssVars(theme));
        html.append("}\n");
        html.append(UIGuideConformiteStyles.getStyles(themeConfig));
        html.append(getDialogStyles());
        html.append("</style>");

        html.append("</head>");
        html.append("<body>");
        html.append("<div class=\"app-container\">");

        // ---------- Messages ----------
        if (!messageErreur.isBlank()) {
            html.append("<div class=\"gc-alert gc-alert-error\">");
            html.append("<i class=\"fa-solid fa-circle-exclamation\"></i>");
            html.append("<span>").append(escapeHtml(messageErreur)).append("</span>");
            html.append("</div>");
        }

        if (!messageSucces.isBlank()) {
            html.append("<div class=\"gc-alert gc-alert-success\">");
            html.append("<i class=\"fa-solid fa-circle-check\"></i>");
            html.append("<span>").append(escapeHtml(messageSucces)).append("</span>");
            html.append("</div>");
        }

        // ---------- Filtres ----------
        html.append("<section class=\"gc-filter-panel\">");

        html.append("<div class=\"gc-filter-heading\">");
        html.append("<div class=\"gc-filter-icon\"><i class=\"fa-solid fa-sliders\"></i></div>");
        html.append("<div>");
        html.append("<h2>Filtres de recherche</h2>");
        html.append("<p>Sélectionnez les critères pour affiner les résultats.</p>");
        html.append("</div>");
        html.append("</div>");

        html.append("<form class=\"gc-filter-form\" method=\"GET\" action=\"list\">");

        // Filtre 1 : année fiscale
        html.append("<div class=\"gc-field\">");
        html.append("<label for=\"exercice\"><i class=\"fa-regular fa-calendar\"></i> Année fiscale</label>");
        html.append("<div class=\"gc-select-wrapper\">");
        html.append("<i class=\"fa-solid fa-calendar-days\"></i>");
        html.append("<select id=\"exercice\" name=\"exercice\" class=\"gc-select\">");
        html.append("<option value=\"\">Toutes les années</option>");
        for (String exercice : exercices) {
            if (exercice == null) continue;
            String valeur = escapeHtml(exercice);
            html.append("<option value=\"").append(valeur).append("\"");
            if (exercice.equals(exerciceFiltre)) html.append(" selected");
            html.append(">").append(valeur).append("</option>");
        }
        html.append("</select>");
        html.append("<i class=\"fa-solid fa-chevron-down gc-select-arrow\"></i>");
        html.append("</div></div>");

        // Filtre 2 : entité
        html.append("<div class=\"gc-field\">");
        html.append("<label for=\"entite\"><i class=\"fa-solid fa-building-columns\"></i> Ministère / Entité</label>");
        html.append("<div class=\"gc-select-wrapper\">");
        html.append("<i class=\"fa-solid fa-landmark\"></i>");
        html.append("<select id=\"entite\" name=\"entite\" class=\"gc-select\">");
        html.append("<option value=\"\">Toutes les entités</option>");
        for (String entite : entites) {
            String valeur = escapeHtml(entite);
            html.append("<option value=\"").append(valeur).append("\"");
            if (entite.equals(entiteFiltre)) html.append(" selected");
            html.append(">").append(valeur).append("</option>");
        }
        html.append("</select>");
        html.append("<i class=\"fa-solid fa-chevron-down gc-select-arrow\"></i>");
        html.append("</div></div>");

        // Filtre 3 : numéro de réquisition
        html.append("<div class=\"gc-field\">");
        html.append("<label for=\"numeroRequisition\"><i class=\"fa-solid fa-hashtag\"></i> N° Réquisition</label>");
        html.append("<div class=\"gc-select-wrapper\">");
        html.append("<i class=\"fa-solid fa-file-invoice\"></i>");
        html.append("<select id=\"numeroRequisition\" name=\"numeroRequisition\" class=\"gc-select\">");
        html.append("<option value=\"\">Toutes les réquisitions</option>");
        for (String requisition : requisitions) {
            String valeur = escapeHtml(requisition);
            html.append("<option value=\"").append(valeur).append("\"");
            if (requisition.equals(numeroRequisitionFiltre)) html.append(" selected");
            html.append(">").append(valeur).append("</option>");
        }
        html.append("</select>");
        html.append("<i class=\"fa-solid fa-chevron-down gc-select-arrow\"></i>");
        html.append("</div></div>");

        html.append("<div class=\"gc-filter-actions\">");
        html.append("<button type=\"submit\" class=\"gc-filter-button\">");
        html.append("<i class=\"fa-solid fa-magnifying-glass\"></i> <span>Appliquer les filtres</span>");
        html.append("</button>");
        html.append("<a href=\"list\" class=\"gc-reset-button\">");
        html.append("<i class=\"fa-solid fa-rotate-left\"></i> <span>Réinitialiser</span>");
        html.append("</a>");
        html.append("</div>");

        html.append("</form>");
        html.append("</section>");

        // ---------- Tableau ----------
        html.append("<section class=\"section\">");
        html.append("<div class=\"section-header\">");
        html.append("<div class=\"section-title-group\">");
        html.append("<h2>📋 Liste des guides de conformité</h2>");
        html.append("</div>");
        html.append("<span class=\"results-count\">").append(guides.size()).append(" résultat(s)</span>");
        html.append("</div>");

        if (guides.isEmpty()) {
            html.append("<div class=\"section-body\">");
            afficherEtatVide(html, canCreate);
            html.append("</div>");
        } else {
            html.append("<div class=\"section-body\">");
            html.append("<div class=\"gc-table-scroll\">");
            html.append("<table class=\"data-table\">");

            html.append("<thead><tr>");
            html.append("<th>Réquisition</th>");
            html.append("<th>Exercice fiscal</th>");
            html.append("<th>Entité</th>");
            html.append("<th>Bénéficiaire</th>");
            html.append("<th class=\"center\">Étape</th>");
            html.append("<th class=\"center\">Conclusion</th>");
            html.append("<th class=\"center gc-actions-column\">Actions</th>");
            html.append("</tr></thead>");

            html.append("<tbody>");

            for (GuideConformite guide : guides) {
                if (guide == null) continue;
                String id = safe(guide.getId());

                html.append("<tr>");
                html.append("<td><span class=\"code-cell\">").append(escapeHtml(guide.getNumeroRequisition())).append("</span></td>");
                html.append("<td>").append(escapeHtml(guide.getExerciceFiscal())).append("</td>");
                html.append("<td class=\"libelle-cell\" title=\"").append(escapeHtml(guide.getEntite())).append("\">").append(escapeHtml(guide.getEntite())).append("</td>");
                html.append("<td class=\"libelle-cell\" title=\"").append(escapeHtml(guide.getBeneficiaire())).append("\">").append(escapeHtml(guide.getBeneficiaire())).append("</td>");
                html.append("<td class=\"center\">").append(guide.getEtapeId()).append("</td>");
                html.append("<td class=\"center\">").append(badgeConclusion(guide.getConclusion())).append("</td>");

                html.append("<td class=\"center actions\">");
                html.append("<a class=\"btn-icon\" href=\"print/").append(encodePathSegment(id))
                    .append("\" title=\"Consulter\" target=\"_blank\">🖨️</a>");
                if (canUpdate) {
                    html.append("<a class=\"btn-icon\" href=\"edit/").append(encodePathSegment(id))
                        .append("\" title=\"Modifier\">✏️</a>");
                }
                if (canDelete) {
                    // L'identifiant est dans un attribut HTML échappé : aucun JavaScript inline
                    html.append("<button type=\"button\" class=\"btn-icon js-delete\" title=\"Supprimer\" data-id=\"")
                        .append(escapeHtml(id)).append("\" data-ref=\"")
                        .append(escapeHtml(guide.getNumeroRequisition())).append("\">🗑️</button>");
                }
                html.append("</td>");
                html.append("</tr>");
            }

            html.append("</tbody></table>");
            html.append("</div>");
            html.append("</div>");
        }

        html.append("</section>");

        // ---------- Bouton nouveau guide ----------
        if (canCreate) {
            html.append("<div style=\"display:flex;justify-content:flex-end;gap:8px;margin-top:4px;\">");
            html.append("<a class=\"btn btn-primary\" href=\"new\"><i class=\"fa-solid fa-plus\"></i> Nouveau guide</a>");
            html.append("</div>");
        }

        html.append("<div class=\"page-footer\">");
        html.append("<span>Module Conformité</span>");
        html.append("<span>DASIP — République d'Haïti</span>");
        html.append("</div>");

        html.append("</div>"); // .app-container

        // ---------- Boîte de confirmation de suppression ----------
        if (canDelete) {
            html.append("<dialog id=\"gcDialog\" class=\"gc-dialog\">");
            html.append("<form id=\"gcDeleteForm\" method=\"post\" action=\"../guide-conformite\">");
            html.append("<input type=\"hidden\" name=\"csrfToken\" value=\"").append(escapeHtml(csrfToken)).append("\">");
            html.append("<input type=\"hidden\" name=\"action\" value=\"delete\">");
            html.append("<input type=\"hidden\" name=\"id\" id=\"gcDeleteId\" value=\"\">");
            html.append("<h3>Supprimer ce guide ?</h3>");
            html.append("<p>Réquisition : <strong id=\"gcDeleteRef\"></strong><br>Cette action est définitive.</p>");
            html.append("<div class=\"gc-dialog-actions\">");
            html.append("<button type=\"button\" class=\"btn-icon gc-dialog-cancel\" id=\"gcCancel\">Annuler</button>");
            html.append("<button type=\"submit\" class=\"btn-primary\">🗑️ Supprimer</button>");
            html.append("</div>");
            html.append("</form>");
            html.append("</dialog>");

            html.append("<script>");
            html.append("(function () {");
            html.append("  var dlg = document.getElementById('gcDialog');");
            html.append("  if (!dlg) return;");
            html.append("  document.addEventListener('click', function (e) {");
            html.append("    var b = e.target.closest ? e.target.closest('.js-delete') : null;");
            html.append("    if (b) {");
            html.append("      document.getElementById('gcDeleteId').value = b.getAttribute('data-id') || '';");
            html.append("      document.getElementById('gcDeleteRef').textContent = b.getAttribute('data-ref') || '';");
            html.append("      if (typeof dlg.showModal === 'function') { dlg.showModal(); }");
            html.append("      else { dlg.setAttribute('open', ''); }");
            html.append("      return;");
            html.append("    }");
            html.append("    if (e.target.id === 'gcCancel') {");
            html.append("      if (typeof dlg.close === 'function') { dlg.close(); } else { dlg.removeAttribute('open'); }");
            html.append("    }");
            html.append("    if (e.target === dlg) { dlg.close(); }");
            html.append("  });");
            html.append("})();");
            html.append("</script>");
        }

        html.append("</body>");
        html.append("</html>");

        return html.toString();
    }

    // ============================================================
    // STYLES DE LA BOÎTE DE DIALOGUE
    // ============================================================
    private static String getDialogStyles() {
        return """
            .gc-dialog {
                border: 1px solid var(--border);
                border-radius: 12px;
                padding: 20px 22px;
                background: var(--surface);
                color: var(--text);
                max-width: 420px;
                width: calc(100% - 32px);
                box-shadow: 0 2px 0 var(--border), 0 20px 50px rgba(15, 23, 42, .35);
            }
            .gc-dialog::backdrop {
                background: rgba(15, 23, 42, .55);
                backdrop-filter: blur(2px);
            }
            .gc-dialog h3 { margin: 0 0 8px; font-size: 15px; font-weight: 800; }
            .gc-dialog p  { margin: 0 0 16px; color: var(--text-secondary); font-size: 12.5px; line-height: 1.5; }
            .gc-dialog p strong { color: var(--text); font-family: 'Courier New', monospace; }
            .gc-dialog-actions { display: flex; gap: 8px; justify-content: flex-end; }
            .gc-dialog-cancel { width: auto !important; padding: 0 14px; font-weight: 700; font-size: 12px; }
            """;
    }

    // ============================================================
    // ÉTAT VIDE
    // ============================================================
    private static void afficherEtatVide(StringBuilder html, boolean canCreate) {
        html.append("<div class=\"empty-state\">");
        html.append("<div class=\"empty-icon\"><i class=\"fa-regular fa-folder-open\"></i></div>");
        html.append("<h2>Aucun guide disponible</h2>");
        html.append("<p>Aucun guide de conformité ne correspond à votre recherche.</p>");
        if (canCreate) {
            html.append("<p style=\"margin-top:14px;\"><a href=\"new\" class=\"btn btn-primary\">➕ Créer un guide</a></p>");
        }
        html.append("</div>");
    }

    // ============================================================
    // CONCLUSIONS
    // ============================================================
    private static boolean estConforme(String conclusion) {
        return "OUI".equalsIgnoreCase(safe(conclusion).trim());
    }

    private static boolean estNonConforme(String conclusion) {
        return "NON".equalsIgnoreCase(safe(conclusion).trim());
    }

    private static boolean avecReserves(String conclusion) {
        String valeur = safe(conclusion).trim();
        return "RESERVES".equalsIgnoreCase(valeur) || "RÉSERVES".equalsIgnoreCase(valeur);
    }

    private static String badgeConclusion(String conclusion) {
        String valeur = safe(conclusion).trim();

        if (estConforme(valeur)) {
            return "<span class=\"badge\" style=\"background:var(--success-subtle);color:var(--success-active);\">🟢 Conforme</span>";
        }
        if (estNonConforme(valeur)) {
            return "<span class=\"badge\" style=\"background:var(--error-subtle);color:var(--error-active);\">🔴 Non conforme</span>";
        }
        if (avecReserves(valeur)) {
            return "<span class=\"badge\" style=\"background:var(--warning-subtle);color:var(--warning-active);\">🟡 Avec réserves</span>";
        }
        return "<span class=\"badge\" style=\"background:var(--info-subtle);color:var(--info-active);\">⏳ En attente</span>";
    }

    // ============================================================
    // VARIABLES CSS (thème)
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

    // ============================================================
    // UTILITAIRES
    // ============================================================
    private static String safe(String valeur) {
        return valeur == null ? "" : valeur;
    }

    private static String escapeHtml(String valeur) {
        if (valeur == null) return "";
        return valeur
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String encodePathSegment(String valeur) {
        try {
            return URLEncoder.encode(safe(valeur), StandardCharsets.UTF_8).replace("+", "%20");
        } catch (Exception e) {
            return "";
        }
    }
}