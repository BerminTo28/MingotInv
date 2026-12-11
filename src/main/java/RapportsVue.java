import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

public final class RapportsVue {

    private static final Logger LOGGER = Logger.getLogger(RapportsVue.class.getName());

    private RapportsVue() {}


    public record Contexte(
            HttpServletRequest request,
            ThemeDefined theme,
            List<Investissement> allData,
            List<Investissement> filteredData,
            String action,
            String typeRapport,
            String[] annees,
            String[] bailleurs,
            String[] pouvoirs,
            String[] secteurs,
            String[] ministeres,
            String[] chapitres,
            String[] programmes,
            String[] departements
    ) {}

    public static void rendre(PrintWriter out, Contexte ctx) {

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<title>Module de Gestion des Rapports Budgétaires - DASIP</title>");
        out.println("<script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.0/dist/chart.umd.min.js\"></script>");
        out.println("<script src=\"https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2.2.0/dist/chartjs-plugin-datalabels.min.js\"></script>");
        ecrireStylesEcran(out, ctx.theme());
        RapportsImpression.ecrireStyles(out);
        out.println("</head>");
        out.println("<body>");
        out.println("<form action=\"" + ctx.request().getContextPath() + "/ui-rapports\" method=\"GET\" "
                + "class=\"rapport-form\">");
        out.println("<input type=\"hidden\" name=\"action\" value=\"generate\">");
        out.println("<input type=\"hidden\" name=\"_filtresPresent\" value=\"1\">");

        printSidebar(out, ctx);
        out.println("<div class=\"main-content\">");
        printTopBar(out, ctx);
        out.println("<div class=\"preview-container\" id=\"previewContainer\">");

        if ("generate".equals(ctx.action())) {
            printRapport(out, ctx);
        } else {
            out.println("<div class=\"welcome-card\">");
            out.println("<h3>Module de Gestion des Rapports Budgétaires</h3>");
            out.println("<p>Sélectionnez le format du rapport souhaité ainsi que vos axes d'analyse, "
                    + "puis cliquez sur <b>Générer le Rapport</b>.</p>");
            out.println("<div class=\"welcome-hint\">Architecture web DASIP - Jakarta Servlets & Jetty</div>");
            out.println("</div>");
        }
        out.println("</div>"); 
        out.println("</div>"); 
        out.println("</form>");
        RapportsImpression.ecrireScript(out);
        out.println("</body>");
        out.println("</html>");
    }
    private static void printRapport(PrintWriter out, Contexte ctx) {

        printEntete(out, ctx.request());

        out.println("<h2 class=\"report-title\">Rapport Consolidé des Investissements Publics</h2>");
        out.println("<p class=\"report-subtitle\"><b>" + escapeHtml(ctx.typeRapport().toUpperCase())
                + "</b> — <b>" + ctx.filteredData().size() + "</b> enregistrement(s)</p>");

        if (ctx.filteredData().isEmpty()) {
            out.println("<div class=\"welcome-card warning\">");
            out.println("<h3>Aucune donnée ne correspond aux filtres sélectionnés</h3>");
            out.println("<p>Modifiez vos critères d'analyse puis relancez la génération.</p>");
            out.println("</div>");
            return;
        }

        final List<Investissement> alineasFiltres = ctx.filteredData().stream()
                .filter(inv -> inv != null && inv.getAlineaId() > 0)
                .collect(Collectors.toList());

        switch (ctx.typeRapport()) {
            case "tous"         -> printRapportComplet(out, ctx.filteredData(), alineasFiltres);
            case "evolution"    -> printSection(out, "Évolution Pluriannuelle",
                    () -> ModuleRapportEvolution.buildTable(ctx.filteredData()));
            case "departement"  -> printSection(out, "Consolidations Départementales",
                    () -> ModuleRapportDepartement.buildTable(ctx.filteredData()));
            case "bailleur"     -> printSection(out, "Synthèse par Bailleur",
                    () -> ModuleRapportBailleur.buildTable(ctx.filteredData()));
            case "ministere"    -> printSection(out, "Synthèse par Ministère",
                    () -> ModuleRapportMinistere.buildTable(ctx.filteredData()));
            case "secteur"      -> printSection(out, "Synthèse par Secteur",
                    () -> ModuleRapportSecteur.buildTable(ctx.filteredData()));
            case "pouvoir"      -> printSection(out, "Répartition par Pouvoir",
                    () -> ModuleRapportPouvoir.buildTable(ctx.filteredData()));
            case "chapitre"     -> printSection(out, "Répartition par Chapitre",
                    () -> ModuleRapportChapitre.buildTable(ctx.filteredData()));
            case "programme"    -> printSection(out, "Analyse par Programmes",
                    () -> ModuleRapportProgramme.buildTable(ctx.filteredData()));
            case "nomenclature" -> printSection(out, "Analyse Nomenclature",
                    () -> ModuleRapportNomenclature.buildTable(ctx.filteredData()));
            case "kpi"          -> printSection(out, "Indicateurs Clés de Performance",
                    () -> ModuleRapportKPI.buildKPISection(ctx.filteredData()));
            default             -> printSectionAlineas(out, "Rapport par Article Économique", alineasFiltres);
        }

        out.println("<div class=\"footer-print\">");
        out.println(DocumentFooter.buildHTML("MEF/DGB/DASIP-"
                + new SimpleDateFormat("yyyy").format(new Date())));
        out.println("</div>");
    }

    private static void printRapportComplet(PrintWriter out, List<Investissement> data,
                                            List<Investissement> alineasFiltres) {
        printSection(out, "1. Indicateurs Clés de Performance",       () -> ModuleRapportKPI.buildKPISection(data));
        printSection(out, "2. Évolution Pluriannuelle",               () -> ModuleRapportEvolution.buildTable(data));
        printSection(out, "3. Consolidations Départementales",        () -> ModuleRapportDepartement.buildTable(data));
        printSectionAlineas(out, "4. Rapport par Article Économique", alineasFiltres);
        printSection(out, "5. Synthèse par Bailleur",                 () -> ModuleRapportBailleur.buildTable(data));
        printSection(out, "6. Synthèse par Ministère / Entité",       () -> ModuleRapportMinistere.buildTable(data));
        printSection(out, "7. Synthèse par Secteur Stratégique",      () -> ModuleRapportSecteur.buildTable(data));
        printSection(out, "8. Répartition par Pouvoir",               () -> ModuleRapportPouvoir.buildTable(data));
        printSection(out, "9. Répartition par Chapitre",              () -> ModuleRapportChapitre.buildTable(data));
        printSection(out, "10. Analyse par Programmes",               () -> ModuleRapportProgramme.buildTable(data));
        printSection(out, "11. Analyse Nomenclature",                 () -> ModuleRapportNomenclature.buildTable(data));
    }

    @FunctionalInterface
    private interface SectionBuilder { String build() throws Exception; }

    private static void printSection(PrintWriter out, String titre, SectionBuilder builder) {
        out.println("<div class=\"section-spacer\"><h3>" + escapeHtml(titre) + "</h3>");
        try {
            out.println(builder.build());
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Erreur section " + titre, e);
            out.println("<div class=\"section-error\">Erreur : " + escapeHtml(e.getMessage()) + "</div>");
        }
        out.println("</div>");
    }

    private static void printSectionAlineas(PrintWriter out, String titre, List<Investissement> alineas) {
        out.println("<div class=\"section-spacer\"><h3>" + escapeHtml(titre) + "</h3>");
        if (alineas != null && !alineas.isEmpty()) {
            try {
                out.println(ModuleRapportArticle.buildTableFromAlineas(alineas));
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Erreur section " + titre, e);
                out.println("<div class=\"section-error\">Erreur : " + escapeHtml(e.getMessage()) + "</div>");
            }
        } else {
            out.println("<div class=\"section-warning\">Aucun alinéa trouvé.</div>");
        }
        out.println("</div>");
    }

    private static void printEntete(PrintWriter out, HttpServletRequest request) {
        String logoPath = request.getContextPath() + "/resources/logo_centre.png";
        String annee = new SimpleDateFormat("yyyy").format(new Date());
        String horodatage = new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date());

        out.println("<div class=\"report-header\">");
        out.println("  <div class=\"report-logo\"><img src=\"" + logoPath + "\" alt=\"Logo\"></div>");
        out.println("  <div class=\"report-org\">");
        out.println("    <div class=\"report-country\">RÉPUBLIQUE D'HAÏTI</div>");
        out.println("    <div class=\"report-ministry\">MINISTÈRE</div>");
        out.println("    <div class=\"report-ministry-name\">DE L'ÉCONOMIE ET DES FINANCES</div>");
        out.println("    <div class=\"report-dgb\">DIRECTION GENERALE DU BUDGET</div>");
        out.println("    <div class=\"report-dasip\">Direction d'Analyse et de Suivi des Investissements Publics</div>");
        out.println("    <div class=\"report-doc-title\">RAPPORT D'ANALYSE DES INVESTISSEMENTS PUBLICS</div>");
        out.println("  </div>");
        out.println("  <div class=\"report-meta\">");
        out.println("    <div><b>Réf. :</b> MEF/DGB/DASIP-" + annee + "</div>");
        out.println("    <div class=\"report-date\">" + horodatage + "</div>");
        out.println("  </div>");
        out.println("</div>");
    }

    private static void printTopBar(PrintWriter out, Contexte ctx) {
        out.println("<div class=\"top-bar\">");
        out.println("<a href=\"" + ctx.request().getContextPath() + "/dashboard\" class=\"btn-back\">⬅️ Retour au Tableau de Bord</a>");
        out.println("<div class=\"top-bar-actions\">");
        if ("generate".equals(ctx.action())) {
            out.println("<button type=\"button\" onclick=\"printReport(); return false;\" class=\"btn-print\">🖨️ Imprimer ce Rapport</button>");
        }
        out.println("<span class=\"top-bar-brand\">MEF / DGB / DASIP</span>");
        out.println("</div>");
        out.println("</div>");
    }

  
private static void printSidebar(PrintWriter out, Contexte ctx) {

    out.println("<div class=\"sidebar\">");
    out.println("<div class=\"sidebar-header\">Axes d'Analyses & Filtres</div>");
    out.println("<div class=\"sidebar-content\">");

    out.println("<div class=\"form-group\">");
    out.println("<label for=\"typeRapport\">Format du Rapport :</label>");
    out.println("<select name=\"typeRapport\" id=\"typeRapport\" class=\"form-control\">");

    addOption(out, "tous", "🎯 Tous les Rapports Combinés", ctx.typeRapport());
    addOption(out, "evolution", "📈 Évolution Pluriannuelle", ctx.typeRapport());
    addOption(out, "article", "Rapport par Article Économique", ctx.typeRapport());
    addOption(out, "departement", "Consolidations Départementales", ctx.typeRapport());
    addOption(out, "bailleur", "Synthèse par Bailleur", ctx.typeRapport());
    addOption(out, "ministere", "Synthèse par Ministère / Entité", ctx.typeRapport());
    addOption(out, "secteur", "Synthèse par Secteur Stratégique", ctx.typeRapport());
    addOption(out, "pouvoir", "Répartition par Pouvoir de l'État", ctx.typeRapport());
    addOption(out, "chapitre", "Répartition par Chapitre Budgétaire", ctx.typeRapport());
    addOption(out, "programme", "Analyse par Programmes", ctx.typeRapport());
    addOption(out, "nomenclature", "Analyse par rapport au Portefeuille de l'Entité", ctx.typeRapport());
    addOption(out, "kpi", "Indicateurs Clés de Performance (KPI)", ctx.typeRapport());

    out.println("</select>");
    out.println("</div>");

    // =====================================================
    // ANNÉE FISCALE
    // =====================================================

    printAccordion(out, "Année Fiscale", true, () ->
            ctx.allData().stream()
                    .map(Investissement::getExerciceFiscal)
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "annees", v, ctx.annees()))
    );

    // =====================================================
    // BAILLEURS MULTIPLES
    // =====================================================

    printAccordion(out, "Bailleur", false, () ->
            ctx.allData().stream()
                    .filter(Objects::nonNull)
                    .filter(inv -> inv.getBailleursMontants() != null)
                    .flatMap(inv -> inv.getBailleursMontants().stream())
                    .filter(Objects::nonNull)
                    .map(BailleurMontant::getSigleBailleur)
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(v -> addCheckbox(out, "bailleurs", v, ctx.bailleurs()))
    );

    // =====================================================
    // POUVOIR DE L'ÉTAT
    // =====================================================

    printAccordion(out, "Pouvoir de l'État", false, () ->
            ctx.allData().stream()
                    .map(i -> Constantes.getPouvoirLibelle(i.getPouvoir()))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "pouvoirs", v, ctx.pouvoirs()))
    );

    // =====================================================
    // SECTEUR
    // =====================================================

    printAccordion(out, "Secteur", false, () ->
            ctx.allData().stream()
                    .map(i -> Constantes.getSecteurLibelle(i.getSecteur()))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "secteurs", v, ctx.secteurs()))
    );

    // =====================================================
    // MINISTÈRE / ENTITÉ
    // =====================================================

    printAccordion(out, "Entité (Ministère)", false, () ->
            ctx.allData().stream()
                    .map(i -> Constantes.getSigleFromCode(
                            String.format("%04d", i.getEntite())))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "ministeres", v, ctx.ministeres()))
    );

    // =====================================================
    // CHAPITRE
    // =====================================================

    printAccordion(out, "Chapitre", false, () ->
            ctx.allData().stream()
                    .map(i -> Constantes.getChapitreCode(i.getProjetId()))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "chapitres", v, ctx.chapitres()))
    );

    // =====================================================
    // PROGRAMME
    // =====================================================

    printAccordion(out, "PROGRAMME", false, () ->
            ctx.allData().stream()
                    .map(i -> Constantes.getProgrammeCode(i.getProjetId()))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "programmes", v, ctx.programmes()))
    );

    printAccordion(out, "Département", false, () ->
            ctx.allData().stream()
                    .map(i -> Constantes.getDepartementLibelle(
                            Constantes.normalizeDepartmentCode(i.getDepartement())))
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .filter(s -> !s.isBlank())
                    .distinct()
                    .sorted()
                    .forEach(v -> addCheckbox(out, "departements", v, ctx.departements()))
    );
    out.println("</div>");
    out.println("<div class=\"sidebar-footer\">");
    out.println("<button type=\"submit\" class=\"btn-submit\">📊 Générer le Rapport</button>");
    out.println("<div class=\"hint\">Le rapport s'affichera directement à droite</div>");
    out.println("</div>");

    out.println("</div>");
}

    @FunctionalInterface
    private interface BodyPrinter { void print(); }

    private static void printAccordion(PrintWriter out, String title, boolean open, BodyPrinter body) {
        out.println("<details" + (open ? " open" : "") + "><summary>" + escapeHtml(title)
                + "</summary><div class=\"accordion-body\">");
        body.print();
        out.println("</div></details>");
    }

    private static void addCheckbox(PrintWriter out, String name, String value, String[] selected) {
        boolean checked = false;
        if (selected != null && value != null) {
            String valueNorm = RapportsFiltre.normaliserValeur(value);
            for (String s : selected) {
                if (s != null && RapportsFiltre.normaliserValeur(s).equals(valueNorm)) {
                    checked = true;
                    break;
                }
            }
        }
        out.println("<label class=\"checkbox-label\"><input type=\"checkbox\" name=\"" + name
                + "\" value=\"" + escapeHtml(value) + "\"" + (checked ? " checked" : "") + "> "
                + escapeHtml(value) + "</label>");
    }

    private static void addOption(PrintWriter out, String value, String label, String current) {
        out.println("<option value=\"" + value + "\""
                + (value.equals(current) ? " selected" : "") + ">" + label + "</option>");
    }


    private static void ecrireStylesEcran(PrintWriter out, ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        out.println("<style>");
        out.println(theme.toCss());

        out.println(":root {");
        out.println("  --accent-dark:       var(--color-primary-hover);");
        out.println("  --accent-darker:     var(--color-primary-active);");
        out.println("  --accent-red:        var(--color-error);");
        out.println("  --accent-green:      var(--color-success);");
        out.println("  --accent-green-hover:var(--color-success-hover);");
        out.println("  --bg-page:           var(--color-background-alt);");
        out.println("  --bg-card:           var(--color-surface);");
        out.println("  --bg-soft:           var(--color-surface-alt);");
        out.println("  --bg-hover:          var(--color-surface-hover);");
        out.println("  --txt-main:          var(--color-text-primary);");
        out.println("  --txt-soft:          var(--color-text-secondary);");
        out.println("  --txt-muted:         var(--color-text-disabled);");
        out.println("  --bdr:               var(--color-border);");
        out.println("  --bdr-soft:          var(--color-divider);");
        out.println("  --shadow-sidebar:    2px 0 10px rgba(" + primaryRgb + ", 0.03);");
        out.println("  --shadow-section:    0 1px 3px rgba(" + primaryRgb + ", 0.05);");
        out.println("}");

        out.println("* { box-sizing: border-box; }");
        out.println("body { font-family: 'Segoe UI', Arial, sans-serif; "
                + "background-color: var(--bg-page); margin: 0; padding: 0; "
                + "color: var(--txt-main); display: flex; height: 100vh; overflow: hidden; }");
        out.println("form.rapport-form { display: flex; width: 100%; height: 100%; margin: 0; }");
        out.println(".sidebar { width: 340px; background: var(--bg-card); "
                + "border-right: 1px solid var(--bdr); display: flex; flex-direction: column; "
                + "height: 100%; box-shadow: var(--shadow-sidebar); flex-shrink: 0; }");
        out.println(".sidebar-header { padding: 20px; background: var(--accent-dark); "
                + "color: var(--color-text-on-primary); font-weight: bold; font-size: 14px; "
                + "text-transform: uppercase; letter-spacing: 0.5px; "
                + "border-bottom: 2px solid var(--accent-red); }");
        out.println(".sidebar-content { flex: 1; overflow-y: auto; padding: 15px; }");
        out.println(".sidebar-footer { padding: 15px 20px; background: var(--bg-card); "
                + "border-top: 1px solid var(--bdr-soft); }");

        out.println("details { margin-bottom: 10px; border: 1px solid var(--bdr-soft); "
                + "border-radius: 6px; background: var(--bg-soft); overflow: hidden; }");
        out.println("summary { padding: 10px 15px; font-weight: 600; font-size: 12px; "
                + "color: var(--accent-dark); background: var(--bg-card); cursor: pointer; "
                + "user-select: none; outline: none; border-bottom: 1px solid transparent; "
                + "transition: background 0.2s; }");
        out.println("details[open] summary { background: var(--bg-hover); "
                + "border-bottom-color: var(--bdr-soft); color: var(--accent-red); }");
        out.println(".accordion-body { padding: 10px 15px; max-height: 150px; "
                + "overflow-y: auto; background: var(--bg-card); }");
        out.println(".checkbox-label { display: flex; align-items: center; font-size: 11px; "
                + "margin-bottom: 6px; cursor: pointer; color: var(--txt-soft); }");
        out.println(".checkbox-label input { margin-right: 8px; cursor: pointer; "
                + "accent-color: var(--color-primary); }");

        out.println(".form-group { margin-bottom: 12px; }");
        out.println(".form-group label { display: block; font-weight: 600; font-size: 11px; "
                + "color: var(--accent-dark); margin-bottom: 4px; }");
        out.println(".form-control { width: 100%; padding: 8px; font-size: 12px; "
                + "border: 1px solid var(--bdr); border-radius: 4px; "
                + "background: var(--bg-card); color: var(--txt-main); }");

        out.println(".main-content { flex: 1; display: flex; flex-direction: column; "
                + "height: 100%; overflow: hidden; background: var(--bg-card); }");
        out.println(".top-bar { padding: 15px 25px; background: var(--bg-card); "
                + "border-bottom: 1px solid var(--bdr-soft); "
                + "display: flex; justify-content: space-between; align-items: center; }");
        out.println(".top-bar-actions { display: flex; align-items: center; gap: 15px; }");
        out.println(".btn-back { text-decoration: none; color: var(--accent-dark); "
                + "font-weight: 600; font-size: 13px; display: inline-flex; align-items: center; gap: 6px; }");
        out.println(".btn-print { background: var(--accent-green); "
                + "color: var(--color-text-on-primary); border: none; padding: 8px 16px; "
                + "font-size: 12px; font-weight: bold; border-radius: 4px; cursor: pointer; "
                + "display: inline-flex; align-items: center; gap: 6px; transition: background 0.2s; }");
        out.println(".btn-print:hover { background: var(--accent-green-hover); }");
        out.println(".top-bar-brand { font-size: 12px; font-weight: 600; color: var(--txt-soft); }");

        out.println(".preview-container { flex: 1; padding: 40px; "
                + "overflow-y: auto; background: var(--bg-card); }");
        out.println(".section-spacer { margin-top: 40px; }");
        out.println(".welcome-card { background: var(--bg-soft); padding: 40px; "
                + "border-radius: 10px; border: 1px solid var(--bdr-soft); text-align: center; "
                + "max-width: 600px; margin: 50px auto; "
                + "border-top: 4px solid var(--accent-red); }");
        out.println(".welcome-card.warning { border-top-color: var(--color-warning); }");
        out.println(".welcome-card h3 { color: var(--accent-dark); margin-top: 0; font-size: 20px; }");
        out.println(".welcome-card p { color: var(--txt-soft); font-size: 13px; "
                + "line-height: 1.6; margin-bottom: 20px; }");
        out.println(".welcome-hint { font-size: 11px; color: var(--txt-muted); }");

        out.println(".btn-submit { width: 100%; background: var(--accent-dark); "
                + "color: var(--color-text-on-primary); border: none; padding: 12px; "
                + "font-size: 13px; font-weight: bold; border-radius: 6px; cursor: pointer; "
                + "transition: background 0.2s; text-transform: uppercase; }");
        out.println(".btn-submit:hover { background: var(--accent-darker); }");
        out.println(".hint { font-size: 10px; color: var(--txt-muted); font-style: italic; "
                + "margin-top: 4px; text-align: center; }");

        out.println("h2, h3, h4 { text-align: center !important; font-size: 15px !important; "
                + "font-weight: bold !important; color: var(--accent-dark) !important; "
                + "background: var(--bg-soft) !important; padding: 12px 15px !important; "
                + "margin: 30px 0 15px 0 !important; border: none !important; "
                + "border-radius: 4px !important; box-shadow: var(--shadow-section); }");
        out.println("th, td { text-align: center !important; vertical-align: middle !important; }");

        out.println(".section-error { color: var(--color-error); padding: 10px; }");
        out.println(".section-warning { color: var(--color-warning); padding: 10px; }");

        out.println(".report-header { width: 100%; border-bottom: 2px solid var(--color-institutional-blue); "
                + "padding-bottom: 15px; margin-bottom: 30px; display: flex; align-items: center; "
                + "justify-content: space-between; font-family: 'Segoe UI', Arial, sans-serif; }");
        out.println(".report-logo { width: 100px; }");
        out.println(".report-logo img { width: 80px; height: 80px; }");
        out.println(".report-org { flex: 1; text-align: center; }");
        out.println(".report-country { font-size: 22px; color: var(--color-institutional-blue); font-weight: bold; }");
        out.println(".report-ministry { font-size: 16px; font-weight: bold; margin-top: 5px; color: var(--txt-main); }");
        out.println(".report-ministry-name { font-size: 18px; color: var(--color-institutional-blue); font-weight: bold; }");
        out.println(".report-dgb { font-size: 13px; color: var(--color-institutional-blue); margin-top: 2px; }");
        out.println(".report-dasip { font-size: 13px; color: var(--txt-soft); margin-top: 4px; }");
        out.println(".report-doc-title { font-size: 18px; color: var(--color-institutional-red); "
                + "font-weight: bold; margin-top: 12px; }");
        out.println(".report-meta { width: 180px; text-align: right; font-size: 11px; color: var(--txt-soft); }");
        out.println(".report-date { margin-top: 8px; }");

        out.println(".report-title { text-align: center; color: var(--accent-dark); "
                + "font-size: 18px; margin-top: 20px; }");
        out.println(".report-subtitle { font-size: 12px; color: var(--txt-soft); text-align: center; }");

        out.println(".footer-print { background: var(--bg-soft); border-top: 1px solid var(--bdr-soft); "
                + "padding: 10px 20px; font-size: 10px; color: var(--txt-muted); "
                + "text-align: center; margin-top: 40px; }");

        out.println("</style>");
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}