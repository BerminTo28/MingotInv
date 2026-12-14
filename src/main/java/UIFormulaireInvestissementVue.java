import java.io.PrintWriter;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

final class UIFormulaireInvestissementVue {

    static final int MAX_EXERCICE_LEN        = 20;
    static final int MAX_PROJET_ID_LEN       = 20;
    static final int MAX_PROJET_NOM_YEAR_LEN = 500;

    static final int ALINEA_DEFAUT = 910;

    private UIFormulaireInvestissementVue() {
    }

    static void rendrePage(
            PrintWriter out,
            HttpServletRequest request,
            boolean isEdit,
            Investissement p,
            long coutAnnuel,
            String exercice,
            Map<String, Long> coutsAnnuelsParActivite,
            boolean projetExisteInitial,
            List<Bailleurs> tousLesBailleurs,
            List<ActiviteMontant> activites,
            String nomProjet,
            String csrf,
            String success,
            String error,
            ThemeDefined theme) {

        if (p == null) {
            p = new Investissement();
        }
        if (activites == null) {
            activites = new ArrayList<>();
        }
        if (coutsAnnuelsParActivite == null) {
            coutsAnnuelsParActivite = new LinkedHashMap<>();
        }

        String ctx = request.getContextPath();
        String titre = isEdit
                ? "Modifier le projet"
                : "Enregistrer un nouveau projet";

        String postAction = ctx + "/ajouter";

        ThemeConfig.Mode mode = theme != null && theme.getMode() != null
                ? theme.getMode()
                : ThemeConfig.Mode.LIGHT;

        Map<String, String> bailleursDisponibles =
                dedoublonnerBailleurs(tousLesBailleurs);

        List<BailleurMontant> bailleursInit = new ArrayList<>();
        if (p.getBailleursMontants() != null) {
            bailleursInit.addAll(p.getBailleursMontants());
        }

        final String libelleProjet = safe(nomProjet).trim();

        final String candidat = safe(p.getActivite()).trim();
        final String activiteDefaut = (!candidat.isEmpty()
                && activites.stream().anyMatch(a ->
                        a != null
                        && candidat.equalsIgnoreCase(
                                safe(a.getNom()).trim())))
                ? candidat : "";

        final int alineaNumDefaut = p.getAlineaId() > 0
                ? p.getAlineaId()
                : ALINEA_DEFAUT;

        final String exerciceAffiche = safe(exercice).trim();

        NumberFormat nf = nf();

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\""
                + mode.name().toLowerCase(Locale.ROOT) + "\">");

        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" "
                + "content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>" + esc(titre) + " - DASIP</title>");

        out.println("<link href=\"https://fonts.googleapis.com/css2?"
                + "family=Inter:wght@400;500;600;700;800&display=swap\" "
                + "rel=\"stylesheet\">");

        printStyles(out, theme);

        out.println("</head><body>");
        out.println("<div class=\"container\">");

        // =====================================================
        // EN-TÊTE CENTRÉ
        // =====================================================
        out.println("<header class=\"page-header\">");
        out.println("<h1>" + esc(titre) + "</h1>");
        out.println("<p class=\"subtitle\">"
                + "Répartition des coûts annuels par activité et par bailleur."
                + "</p>");
        out.println("</header>");

        if (success != null && !success.isBlank()) {
            out.println("<div class=\"flash flash-success\">"
                    + "✓ " + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"flash flash-error\">"
                    + "✕ " + esc(error) + "</div>");
        }

        out.println("<form method=\"post\" id=\"projetForm\" action=\""
                + esc(postAction)
                + "\" accept-charset=\"UTF-8\" novalidate>");

        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\""
                + esc(csrf) + "\">");

        if (isEdit) {
            out.println("<input type=\"hidden\" name=\"action\" value=\"update\">");
            out.println("<input type=\"hidden\" name=\"id\" value=\""
                    + esc(String.valueOf(p.getId())) + "\">");
        } else {
            out.println("<input type=\"hidden\" name=\"action\" value=\"add\">");
        }

        // =====================================================
        // 1. INFORMATIONS GÉNÉRALES
        // =====================================================
        out.println("<fieldset class=\"section-center\">");
        out.println("<legend>1. Informations générales</legend>");
        out.println("<div class=\"form-grid\">");

        out.println("<div class=\"form-group\">");
        out.println("<label>Année fiscale *</label>");
        out.println("<input type=\"text\" name=\"exerciceFiscal\" value=\""
                + esc(safe(p.getExerciceFiscal()))
                + "\" placeholder=\"Ex. : 2025-2026\" maxlength=\""
                + MAX_EXERCICE_LEN + "\" required>");
        out.println("</div>");

        out.println("<div class=\"form-group\">");
        out.println("<label>Projet ID *</label>");
        out.println("<input type=\"text\" id=\"projetIdInput\" "
                + "name=\"projetId\" value=\""
                + esc(safe(p.getProjetId()))
                + "\" maxlength=\"" + MAX_PROJET_ID_LEN
                + "\" autocomplete=\"off\" required>");
        out.println("<small id=\"projetIdStatus\" class=\""
                + (projetExisteInitial ? "status-ok" : "status-neutral")
                + "\">");
        out.println(projetExisteInitial
                ? "Projet avec activités enregistrées"
                : "Saisir un Projet ID ayant des activités");
        out.println("</small>");
        out.println("</div>");

        out.println("<div class=\"form-group span-2\">");
        out.println("<label>Libellé du projet</label>");
        out.println("<input type=\"text\" "
                + "id=\"libelleProjetInput\" "
                + "name=\"libelle\" "
                + "value=\"" + esc(libelleProjet) + "\" "
                + "readonly>");
        out.println("</div>");

        out.println("<div class=\"form-group span-2\">");
        out.println("<label>Motif</label>");
        out.println("<input type=\"text\" "
                + "id=\"projetNomYearInput\" "
                + "name=\"projetNomYear\" "
                + "value=\"" + esc(safe(p.getProjetNomYear())) + "\" "
                + "placeholder=\"Saisir le motif\" "
                + "maxlength=\"" + MAX_PROJET_NOM_YEAR_LEN + "\" required>");
        out.println("</div>");

        out.println("<div class=\"form-group span-2\">");
        out.println("<label>Grand chantier (PSDH)</label>");
        out.println("<select name=\"grandChantier\">");
        out.println("<option value=\"\">-- Sélectionner --</option>");

        String gcActuel = safe(p.getGrandChantier());
        for (Map.Entry<Integer, String> entry
                : Constantes.CHANTIERS.entrySet()) {
            String libelle = entry.getValue();
            if (libelle == null) continue;
            out.println("<option value=\"" + esc(libelle) + "\""
                    + (libelle.equals(gcActuel) ? " selected" : "")
                    + ">" + esc(libelle) + "</option>");
        }
        out.println("</select>");
        out.println("</div>");

        out.println("</div>");
        out.println("</fieldset>");

        // =====================================================
        // 2. CLASSIFICATION ET LOCALISATION
        // =====================================================
        out.println("<fieldset class=\"section-center\">");
        out.println("<legend>2. Classification et localisation</legend>");
        out.println("<div class=\"form-grid\">");

        out.println("<div class=\"form-group\">");
        out.println("<label>Département *</label>");
        out.println("<select name=\"departement\" required>");
        for (Map.Entry<String, String> entry
                : Constantes.DEPARTEMENTS.entrySet()) {
            boolean sel = entry.getKey().equals(p.getDepartement());
            out.println("<option value=\"" + esc(entry.getKey()) + "\""
                    + (sel ? " selected" : "") + ">"
                    + esc(entry.getValue()) + "</option>");
        }
        out.println("</select>");
        out.println("</div>");

        out.println("<div class=\"form-group\">");
        out.println("<label>Pouvoir *</label>");
        out.println("<input type=\"text\" id=\"pouvoirInput\" value=\""
                + esc(String.valueOf(p.getPouvoir())) + "\" readonly>");
        out.println("</div>");

        out.println("<div class=\"form-group\">");
        out.println("<label>Secteur *</label>");
        out.println("<input type=\"text\" id=\"secteurInput\" value=\""
                + esc(String.valueOf(p.getSecteur())) + "\" readonly>");
        out.println("</div>");

        out.println("<div class=\"form-group span-2\">");
        out.println("<label>Entité / Ministère *</label>");
        out.println("<input type=\"text\" id=\"entiteInput\" value=\""
                + esc(String.valueOf(p.getEntite())) + "\" readonly>");
        out.println("</div>");

        String pid = p.getProjetId();
        String chapInit = pid != null ? Constantes.getChapitreCode(pid) : "";
        String secInit  = pid != null ? Constantes.getSectionCode(pid) : "";
        String progInit = pid != null ? Constantes.getProgrammeCode(pid) : "";

        out.println("<div class=\"form-group\">");
        out.println("<label>Chapitre</label>");
        out.println("<input type=\"text\" id=\"chapitreInput\" value=\""
                + esc(safe(chapInit)) + "\" readonly>");
        out.println("</div>");

        out.println("<div class=\"form-group\">");
        out.println("<label>Section</label>");
        out.println("<input type=\"text\" id=\"sectionInput\" value=\""
                + esc(safe(secInit)) + "\" readonly>");
        out.println("</div>");

        out.println("<div class=\"form-group\">");
        out.println("<label>Programme</label>");
        out.println("<input type=\"text\" id=\"programmeInput\" value=\""
                + esc(safe(progInit)) + "\" readonly>");
        out.println("</div>");

        out.println("</div>");
        out.println("</fieldset>");

        // =====================================================
        // 3. BAILLEURS ET MONTANTS PAR ALINÉA
        // =====================================================
        out.println("<fieldset class=\"section-center\">");
        out.println("<legend>3. Répartition des coûts annuels et financements</legend>");

        out.println("<div class=\"info-financiere\">");
        out.println("<strong>Règle financière :</strong> la somme des montants "
                + "alloués pour une activité, tous bailleurs confondus, ne doit "
                + "pas dépasser le coût annuel de cette activité. Le coût "
                + "annuel de l'activité est affiché en lecture seule.");
        out.println("</div>");

        out.println("<div class=\"bailleurs-scroll\">");

        out.println("<div class=\"bailleurs-header\">");
        out.println("<span>Alinéa</span>");
        out.println("<span>Activité</span>");
        out.println("<span>Coût annuel de l'activité</span>");
        out.println("<span>Bailleur</span>");
        out.println("<span>Montant alloué</span>");
        out.println("<span>Solde</span>");
        out.println("<span></span>");
        out.println("</div>");

        out.println("<div id=\"bailleursContainer\">");

        if (bailleursInit.isEmpty()) {
            printLigneBailleur(out, bailleursDisponibles, activites,
                    coutsAnnuelsParActivite,
                    ALINEA_DEFAUT, activiteDefaut, "", 0L);
        } else {
            for (BailleurMontant bm : bailleursInit) {
                if (bm == null) continue;
                int num = bm.getAlineaNum() > 0
                        ? bm.getAlineaNum()
                        : alineaNumDefaut;
                printLigneBailleur(out, bailleursDisponibles, activites,
                        coutsAnnuelsParActivite,
                        num, activiteDefaut,
                        safe(bm.getSigleBailleur()), bm.getMontant());
            }
        }

        out.println("</div>");
        out.println("</div>");

        out.println("<div class=\"bailleurs-actions\">");
        out.println("<button type=\"button\" id=\"btnAjouterBailleur\" "
                + "class=\"btn btn-secondary btn-small\">"
                + "+ Ajouter une ligne");
        out.println("</button>");
        out.println("</div>");

        out.println("<div class=\"bailleurs-total\">");
        out.println("<span>Total des allocations :</span>");
        out.println("<input type=\"text\" id=\"ttAllocationsInput\" "
                + "name=\"ttAllocations\" readonly value=\""
                + esc(nf.format(p.getTtAllocations())) + "\">");
        out.println("</div>");

        out.println("<div id=\"controleActivites\" "
                + "class=\"controle-alineas\" aria-live=\"polite\"></div>");

        out.println("</fieldset>");

        // =====================================================
        // 4. COÛT ANNUEL DU PROJET
        // =====================================================
        out.println("<fieldset class=\"section-center\">");
        out.println("<legend>4. Coût annuel du projet</legend>");
        out.println("<div class=\"form-grid\">");

        out.println("<div class=\"form-group span-2\">");
        out.println("<label>Coût annuel du projet (lecture seule)</label>");
        out.println("<input type=\"text\" id=\"coutAnnuelInput\" value=\""
                + esc(nf.format(coutAnnuel)) + "\" readonly>");
        out.println("<small class=\"status-neutral\">"
                + (exerciceAffiche.isEmpty()
                    ? "Exercice non défini : coût annuel indisponible."
                    : "Exercice : " + esc(exerciceAffiche))
                + "</small>");
        out.println("</div>");

        out.println("</div>");
        out.println("</fieldset>");

        // =====================================================
        // ACTIONS
        // =====================================================
        out.println("<div class=\"form-actions\">");

        out.println("<a href=\"" + esc(ctx)
                + "/ui-investissements\" class=\"btn btn-secondary\">"
                + "Annuler</a>");

        out.println("<button type=\"submit\" class=\"btn btn-primary\" "
                + "id=\"submitBtn\">");
        out.println("<span class=\"btn-spinner\" style=\"display:none;\"></span>");
        out.println("<span class=\"btn-text\">"
                + (isEdit ? "Mettre à jour" : "Enregistrer le projet")
                + "</span>");
        out.println("</button>");

        out.println("</div>");

        out.println("</form>");
        out.println("</div>");

        UIFormulaireInvestissementScript.ecrire(
                out,
                ctx,
                projetExisteInitial,
                safe(p.getProjetId()).trim(),
                bailleursDisponibles,
                activites,
                coutsAnnuelsParActivite
        );

        out.println("</body></html>");
    }

    // ============================================================
    // LIGNE BAILLEUR — coût ANNUEL (fallback plafond si absent)
    // ============================================================
    private static void printLigneBailleur(
            PrintWriter out,
            Map<String, String> bailleursDisponibles,
            List<ActiviteMontant> activites,
            Map<String, Long> coutsAnnuelsParActivite,
            int alineaNum,
            String activiteSelectionnee,
            String sigleSelectionne,
            long montant) {

        NumberFormat nf = nf();
        String montantAffiche = montant > 0 ? nf.format(montant) : "";
        String actSel = safe(activiteSelectionnee).trim();

        out.println("<div class=\"bailleur-row\">");

        // Alinéa
        int alineaValide = (alineaNum >= 100 && alineaNum <= 999)
                ? alineaNum
                : ALINEA_DEFAUT;

        out.println("<input type=\"number\" class=\"alinea-num\" "
                + "name=\"alineaNum_0\" "
                + "min=\"100\" max=\"999\" step=\"1\" "
                + "value=\"" + alineaValide + "\" "
                + "data-label=\"Alinéa\" "
                + "inputmode=\"numeric\" required>");

        // Activité — data-cout = coût annuel (ou plafond en fallback)
        out.println("<select class=\"activite-select\" "
                + "name=\"activite_0\" data-label=\"Activité\" required>");
        out.println("<option value=\"\">"
                + "-- Sélectionner une activité --</option>");
        if (activites != null) {
            for (ActiviteMontant act : activites) {
                if (act == null) continue;
                String nomAct = safe(act.getNom()).trim();
                if (nomAct.isEmpty()) continue;

                long coutAnnuelAct = 0L;
                Long v = coutsAnnuelsParActivite.get(
                        nomAct.toLowerCase(Locale.ROOT));
                if (v != null) {
                    coutAnnuelAct = v;
                } else {
                    // Fallback : plafond de l'activité
                    coutAnnuelAct = act.getMontant();
                }

                boolean selected = nomAct.equalsIgnoreCase(actSel);
                out.println("<option value=\"" + esc(nomAct)
                        + "\" data-cout=\"" + coutAnnuelAct + "\""
                        + (selected ? " selected" : "")
                        + ">" + esc(nomAct) + "</option>");
            }
        }
        out.println("</select>");

        // Coût annuel de l'activité (LECTURE SEULE)
        out.println("<input type=\"text\" class=\"activite-cout\" "
                + "value=\"\" readonly tabindex=\"-1\" "
                + "data-label=\"Coût annuel de l'activité\">");

        // Bailleur
        out.println("<select class=\"bailleur-select\" "
                + "name=\"bailleur_0\" data-label=\"Bailleur\" required>");
        out.println("<option value=\"\">"
                + "-- Sélectionner un bailleur --</option>");
        if (bailleursDisponibles != null) {
            for (Map.Entry<String, String> entry
                    : bailleursDisponibles.entrySet()) {
                String sigle = entry.getKey();
                String nom = entry.getValue();
                boolean selected = sigle.equalsIgnoreCase(
                        safe(sigleSelectionne));
                String label = nom.equalsIgnoreCase(sigle)
                        ? sigle : sigle + " — " + nom;
                out.println("<option value=\"" + esc(sigle) + "\""
                        + (selected ? " selected" : "") + ">"
                        + esc(label) + "</option>");
            }
        }
        out.println("</select>");

        // Montant alloué
        out.println("<input type=\"text\" class=\"bailleur-montant\" "
                + "name=\"montant_0\" placeholder=\"0.00\" value=\""
                + esc(montantAffiche)
                + "\" autocomplete=\"off\" inputmode=\"decimal\" "
                + "data-label=\"Montant alloué\">");

        // Solde
        out.println("<input type=\"text\" class=\"activite-solde\" "
                + "value=\"0.00\" readonly tabindex=\"-1\" "
                + "data-label=\"Solde\">");

        // Suppression
        out.println("<button type=\"button\" class=\"btn btn-remove\" "
                + "title=\"Supprimer cette ligne\" "
                + "aria-label=\"Supprimer cette ligne\">✖</button>");

        out.println("</div>");
    }

    // ============================================================
    // STYLES
    // ============================================================
    private static void printStyles(PrintWriter out, ThemeDefined theme) {

        String bgPage      = theme.get("background");
        String bgAlt       = theme.get("background-alt");
        String bgCard      = theme.get("card-bg");
        String bgGentle    = theme.get("input-bg");
        String textColor   = theme.get("text-primary");
        String mutedColor  = theme.get("text-secondary");
        String border      = theme.get("border");
        String primary     = theme.get("primary");
        String primaryTxt  = theme.get("text-on-primary");
        String danger      = theme.get("error");
        String success     = theme.get("success");
        String shadow      = theme.get("shadow");
        String inputBorder = theme.get("input-border");
        String inputFocus  = theme.get("input-border-focus");
        String placeholder = theme.get("input-placeholder");
        String inputText   = theme.get("input-text");

        out.println("<style>");

        out.println(":root {");
        out.println("  --bg: " + bgPage + ";");
        out.println("  --bg-alt: " + bgAlt + ";");
        out.println("  --card-bg: " + bgCard + ";");
        out.println("  --bg-gentle: " + bgGentle + ";");
        out.println("  --text: " + textColor + ";");
        out.println("  --muted: " + mutedColor + ";");
        out.println("  --border: " + border + ";");
        out.println("  --primary: " + primary + ";");
        out.println("  --primary-text: " + primaryTxt + ";");
        out.println("  --danger: " + danger + ";");
        out.println("  --success: " + success + ";");
        out.println("  --shadow: " + shadow + ";");
        out.println("  --input-border: " + inputBorder + ";");
        out.println("  --input-focus: " + inputFocus + ";");
        out.println("  --input-placeholder: " + placeholder + ";");
        out.println("  --input-text: " + inputText + ";");
        out.println("}");

        out.println("""
            * { box-sizing: border-box; }

            html, body {
                margin: 0;
                padding: 0;
                min-height: 100%;
                font-family: Inter, Arial, sans-serif;
                font-size: 14px;
                line-height: 1.5;
                color: var(--text);
                background: var(--bg);
            }

            body {
                padding: 8px;
                min-height: 100vh;
            }

            .container {
                width: 100%;
                max-width: 100%;
                margin: 0;
                padding: 16px;
                background: var(--card-bg);
                border: 1px solid var(--border);
                border-radius: 12px;
                box-shadow: 0 8px 28px var(--shadow);
            }

            .page-header {
                text-align: center;
                margin-bottom: 28px;
                padding-bottom: 22px;
                border-bottom: 1px solid var(--border);
            }
            .page-header h1 {
                margin: 0 0 8px;
                font-size: 28px;
                font-weight: 800;
                color: var(--text);
            }
            .page-header .subtitle {
                margin: 0;
                color: var(--muted);
                font-size: 13px;
            }

            #projetForm {
                display: flex;
                flex-direction: column;
                gap: 22px;
            }

            fieldset {
                min-width: 0;
                margin: 0;
                padding: 14px;
                border: 1px solid var(--border);
                border-radius: 12px;
                background: var(--card-bg);
                text-align: center;
            }

            legend {
                margin: 0 auto;
                padding: 0 12px;
                color: var(--primary);
                font-size: 16px;
                font-weight: 800;
                text-align: center;
            }

            .form-grid {
                display: grid;
                grid-template-columns: repeat(4, minmax(0, 1fr));
                gap: 20px;
                margin-top: 14px;
                text-align: left;
            }

            .form-group {
                display: flex;
                flex-direction: column;
                min-width: 0;
                gap: 7px;
            }

            .form-group label {
                font-size: 13px;
                font-weight: 700;
                text-align: center;
            }

            .span-2 { grid-column: span 2; }
            .span-3 { grid-column: span 3; }

            .form-group input,
            .form-group select {
                width: 100%;
                min-width: 0;
                height: 45px;
                padding: 10px 13px;
                color: var(--input-text);
                background: var(--bg-gentle);
                border: 1px solid var(--input-border);
                border-radius: 9px;
                font: inherit;
                text-align: center;
                outline: none;
            }

            .form-group input::placeholder {
                color: var(--input-placeholder);
            }

            .form-group input:focus,
            .form-group select:focus {
                border-color: var(--input-focus);
                box-shadow: 0 0 0 3px color-mix(in srgb,
                    var(--input-focus) 18%, transparent);
            }

            .form-group input[readonly] {
                background: var(--bg-gentle);
                color: var(--muted);
                cursor: default;
            }

            .status-ok { color: var(--success); text-align: center; }
            .status-neutral { color: var(--muted); text-align: center; }

            .info-financiere {
                margin: 8px auto 18px;
                padding: 13px 16px;
                max-width: 900px;
                color: var(--text);
                background: var(--bg-gentle);
                border: 1px solid var(--border);
                border-left: 4px solid var(--primary);
                border-radius: 9px;
                font-size: 12px;
                line-height: 1.7;
                text-align: center;
            }

            .bailleurs-scroll {
                width: 100%;
                overflow-x: auto;
                border: 1px solid var(--border);
                border-radius: 12px;
                background: var(--bg-gentle);
            }

            .bailleurs-header,
            .bailleur-row {
                display: grid;
                grid-template-columns:
                    minmax(80px, .7fr)
                    minmax(220px, 2fr)
                    minmax(140px, 1.2fr)
                    minmax(140px, 1.2fr)
                    minmax(130px, 1fr)
                    minmax(110px, .9fr)
                    minmax(42px, 42px);
                gap: 11px;
                min-width: 0;
                align-items: center;
            }

            .bailleurs-header {
                padding: 14px;
                font-size: 12px;
                font-weight: 800;
                background: var(--card-bg);
                border-bottom: 1px solid var(--border);
                text-align: center;
                color: var(--text);
            }

            #bailleursContainer {
                display: flex;
                flex-direction: column;
                gap: 12px;
                width: 100%;
                padding: 14px;
                background: var(--bg-gentle);
            }

            .bailleur-row {
                width: 100%;
                padding: 13px;
                background: var(--card-bg);
                border: 1px solid var(--border);
                border-radius: 12px;
                box-shadow: 0 3px 9px color-mix(in srgb,
                    var(--shadow) 40%, transparent);
                transition: transform .18s, box-shadow .18s;
            }
            .bailleur-row:hover {
                transform: translateY(-2px);
                box-shadow: 0 7px 18px color-mix(in srgb,
                    var(--shadow) 60%, transparent);
            }

            .bailleur-row select,
            .bailleur-row input {
                width: 100%;
                min-width: 0;
                height: 43px;
                padding: 9px 12px;
                color: var(--input-text);
                background: var(--bg-gentle);
                border: 1px solid var(--input-border);
                border-radius: 9px;
                font: inherit;
                font-size: 13px;
                text-align: center;
            }

            .bailleur-row input::placeholder {
                color: var(--input-placeholder);
            }

            .bailleur-row input[readonly],
            .bailleur-row input.activite-cout {
                background: var(--bg-gentle);
                color: var(--muted);
                cursor: default;
                font-weight: 600;
            }

            .bailleur-row input.solde-negatif {
                color: var(--danger);
                border-color: var(--danger);
            }
            .bailleur-row input.solde-positif {
                color: var(--success);
                border-color: var(--success);
            }

            .btn-remove {
                width: 38px;
                height: 38px;
                color: var(--danger);
                background: var(--bg-gentle);
                border: 1px solid var(--border);
                border-radius: 9px;
                cursor: pointer;
                transition: background .18s, color .18s;
            }
            .btn-remove:hover {
                color: var(--primary-text);
                background: var(--danger);
            }

            .bailleurs-actions {
                margin-top: 15px;
                text-align: center;
            }

            .bailleurs-total {
                display: flex;
                align-items: center;
                justify-content: center;
                flex-wrap: wrap;
                gap: 12px;
                margin-top: 20px;
                font-weight: 700;
            }
            .bailleurs-total input {
                width: 210px;
                height: 44px;
                padding: 10px;
                color: var(--input-text);
                background: var(--bg-gentle);
                border: 1px solid var(--input-border);
                border-radius: 9px;
                font-weight: 700;
                text-align: center;
            }

            .controle-alineas {
                margin-top: 15px;
                text-align: center;
            }

            .ligne-ok    { color: var(--success); }
            .ligne-alerte{ color: var(--danger); }

            .form-actions {
                display: flex;
                justify-content: center;
                flex-wrap: wrap;
                gap: 12px;
            }

            .btn {
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 8px;
                min-height: 44px;
                padding: 11px 20px;
                border: 1px solid transparent;
                border-radius: 10px;
                font-family: inherit;
                font-size: 13px;
                font-weight: 700;
                text-decoration: none;
                cursor: pointer;
                transition: transform .18s, box-shadow .18s;
            }
            .btn:hover { transform: translateY(-2px); }

            .btn-primary {
                color: var(--primary-text);
                background: var(--primary);
            }
            .btn-secondary {
                color: var(--text);
                background: var(--bg-gentle);
                border-color: var(--border);
            }
            .btn-small {
                min-height: 39px;
                padding: 9px 15px;
            }

            .flash {
                margin-bottom: 20px;
                padding: 14px;
                border-radius: 10px;
                font-weight: 600;
                text-align: center;
            }
            .flash-success {
                color: var(--success);
                background: color-mix(in srgb, var(--success) 12%, transparent);
            }
            .flash-error {
                color: var(--danger);
                background: color-mix(in srgb, var(--danger) 12%, transparent);
            }

            @media (max-width: 1050px) {
                .form-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
            }

            @media (max-width: 900px) {

                .bailleurs-scroll {
                    overflow-x: visible;
                    border: none;
                    background: transparent;
                }

                .bailleurs-header {
                    display: none;
                }

                #bailleursContainer {
                    padding: 0;
                }

                .bailleur-row {
                    display: grid;
                    grid-template-columns: minmax(0, 1fr);
                    gap: 12px;
                    padding: 16px;
                }

                .bailleur-row > * {
                    width: 100%;
                }

                .bailleur-row > *[data-label]::before {
                    content: attr(data-label);
                    display: block;
                    margin-bottom: 4px;
                    font-size: 11px;
                    font-weight: 700;
                    text-align: center;
                    color: var(--muted);
                }

                .bailleur-row .btn-remove {
                    width: 100%;
                    height: 40px;
                }
            }

            @media (max-width: 600px) {
                body { padding: 4px; }
                .container { padding: 10px; border-radius: 8px; }
                .form-grid { grid-template-columns: minmax(0, 1fr); }
                .form-group.span-2,
                .form-group.span-3 { grid-column: span 1; }
                fieldset { padding: 10px 8px; }
                .form-actions { flex-direction: column-reverse; }
                .form-actions .btn { width: 100%; }
                .bailleurs-total {
                    flex-direction: column;
                    align-items: stretch;
                }
                .bailleurs-total input { width: 100%; }
            }

            @media (prefers-reduced-motion: reduce) {
                *, *::before, *::after {
                    transition: none !important;
                    animation: none !important;
                }
            }
            """);

        out.println("</style>");
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================
    static Map<String, String> dedoublonnerBailleurs(
            List<Bailleurs> liste) {

        Map<String, String> map = new LinkedHashMap<>();
        if (liste == null) return map;

        for (Bailleurs b : liste) {
            if (b == null) continue;
            String sigle = safe(b.getSigleBailleur()).trim();
            if (sigle.isEmpty()) continue;
            String nom = safe(b.getNomBailleur()).trim();
            if (nom.isEmpty()) nom = sigle;
            map.putIfAbsent(sigle, nom);
        }
        return map;
    }

    private static NumberFormat nf() {
        NumberFormat nf = NumberFormat.getInstance(Locale.US);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        nf.setGroupingUsed(true);
        return nf;
    }

    static String safe(String s) { return s == null ? "" : s; }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}