import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class UIFicheRetourFormulaire {

    public static String generateFormulaire(FicheRetourFormContext ctx, ThemeDefined theme) {
        if (theme == null) theme = ThemeDefined.parDefaut();
        boolean edit = (ctx.getFichier() != null);
        FichierRetour fichier = edit ? ctx.getFichier() : new FichierRetour();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;

        StringBuilder sb = new StringBuilder();

        sb.append("<!DOCTYPE html><html lang=\"fr\" data-theme=\"").append(mode.name().toLowerCase()).append("\"><head>");
        sb.append("<meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");
        sb.append("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        sb.append("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        sb.append("<title>").append(edit ? "Modifier" : "Nouvelle").append(" Fiche de Retour - DASIP</title>");
        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        sb.append("<link rel=\"stylesheet\" href=\"https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css\">");
        sb.append("<style>").append(getFormStyles(theme)).append("</style>");

        sb.append("<script>");
        sb.append("const PROJETS_MAP = {");
        boolean first = true;
        for (FicheRetourFormContext.ProjetPipOption p : ctx.getProjets()) {
            if (!first) sb.append(",");
            sb.append("'").append(UIFicheRetour.echapperJs(p.getProjetId())).append("':'")
              .append(UIFicheRetour.echapperJs(NullSafe.str(p.getLibelle()))).append("'");
            first = false;
        }
        sb.append("};");
        sb.append("const MINISTERES_CODES = {");
        boolean firstMinistere = true;
        for (Map.Entry<String, String> e : ctx.getMinisteres().entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            if (!firstMinistere) sb.append(",");
            sb.append("'").append(UIFicheRetour.echapperJs(e.getKey())).append("':'")
              .append(UIFicheRetour.echapperJs(e.getValue())).append("'");
            firstMinistere = false;
        }
        sb.append("};");
        sb.append("function onProjetChange(sel){");
        sb.append("  const lib = PROJETS_MAP[sel.value] || '';");
        sb.append("  document.getElementById('libelleProjet').value = lib;");
        sb.append("  verifierMinistereRequisition();");
        sb.append("}");
        sb.append("""
            function verifierMinistereRequisition() {
                const reference = document.getElementById('codeDemande');
                const projet = document.getElementById('projetId');
                const entite = document.getElementById('entite');
                const entiteDisplay = document.getElementById('entiteDisplay');
                const warning = document.getElementById('ministereWarning');
                if (!reference || !projet || !entite || !entiteDisplay || !warning) return true;

                const digitsReference = reference.value.replace(/\\D/g, '');
                const digitsProjet = projet.value.replace(/\\D/g, '');
                const codeReference = digitsReference.slice(0, 4);
                const codeProjet = digitsProjet.slice(0, 4);
                let message = '';

                reference.setCustomValidity('');
                projet.setCustomValidity('');
                if (digitsReference.length < 4) {
                    entite.value = '';
                    entiteDisplay.value = '';
                    if (reference.value.trim()) {
                        message = 'Le code de demande doit contenir au moins 4 chiffres pour identifier le ministère.';
                        reference.setCustomValidity(message);
                    }
                } else if (!Object.prototype.hasOwnProperty.call(MINISTERES_CODES, codeReference)) {
                    entite.value = '';
                    entiteDisplay.value = '';
                    message = 'Le code ministère ' + codeReference + ' du code de demande est inconnu.';
                    reference.setCustomValidity(message);
                } else {
                    entite.value = MINISTERES_CODES[codeReference];
                    entiteDisplay.value = MINISTERES_CODES[codeReference];
                    if (codeProjet.length === 4 && codeReference !== codeProjet) {
                        message = 'Le code ministère du code de demande (' + codeReference
                            + ') ne correspond pas à celui du projet (' + codeProjet
                            + '). Les 4 premiers chiffres doivent être identiques.';
                        projet.setCustomValidity(message);
                    }
                }

                warning.textContent = message;
                warning.hidden = !message;
                return !message;
            }

            document.addEventListener('DOMContentLoaded', function() {
                const form = document.getElementById('ficheRetourForm');
                if (form) {
                    form.addEventListener('submit', function(event) {
                        if (!verifierMinistereRequisition()) {
                            event.preventDefault();
                            const champInvalide = form.querySelector(':invalid');
                            if (champInvalide) champInvalide.reportValidity();
                        }
                    });
                }
                verifierMinistereRequisition();
            });
            """);
        sb.append("</script>");

        sb.append("</head><body>");

        sb.append("<div class=\"app-container\">");

        sb.append("<form method=\"post\" id=\"ficheRetourForm\" action=\"").append(edit ? "update" : "save")
          .append("\" class=\"fiche-form-wrapper\">");

        sb.append("<input type=\"hidden\" name=\"csrfToken\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(ctx.getCsrfToken())))
          .append("\">");

        if (edit) {
            sb.append("<input type=\"hidden\" name=\"id\" value=\"")
              .append(UIFicheRetour.echapper(NullSafe.str(fichier.getId()))).append("\">");
        }

        sb.append("<div class=\"section\">");
        sb.append("<div class=\"section-header\">");
        sb.append("<div class=\"section-title-group\">");
        sb.append("<h2>📋 ").append(edit ? "Modifier la Fiche de Retour" : "Nouvelle Fiche de Retour").append("</h2>");
        sb.append("</div>");
        sb.append("<div class=\"header-actions\">");
        sb.append("<a href=\"list\" class=\"btn btn-ghost\">← Retour à la liste</a>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("<div class=\"section-body form-body-content\">");

        sb.append("<div class=\"form-section-title\">Identification du dossier</div>");
        sb.append("<table class=\"info-table\">");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Ministère / Institution</td>");
        sb.append("<td class=\"value\">");
        String currentEntite = NullSafe.str(fichier.getEntite());
        sb.append("<input type=\"text\" id=\"entiteDisplay\" readonly aria-readonly=\"true\" value=\"")
          .append(UIFicheRetour.echapper(currentEntite)).append("\">");
        sb.append("<input type=\"hidden\" name=\"entite\" id=\"entite\" value=\"")
          .append(UIFicheRetour.echapper(currentEntite)).append("\">");
        sb.append("<div id=\"ministereWarning\" class=\"field-warning\" role=\"alert\" ")
          .append("aria-live=\"assertive\" hidden></div>");
        sb.append("</td>");
        sb.append("<td class=\"label\">Code de Demande</td>");
        sb.append("<td class=\"value\">");
        sb.append("<input type=\"text\" id=\"codeDemande\" name=\"codeDemande\" ")
          .append("oninput=\"verifierMinistereRequisition()\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getCodeDemande())))
          .append("\" placeholder=\"11162608DIT005\" required>");
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Exercice budgétaire</td>");
        sb.append("<td class=\"value\">");
        sb.append("<select name=\"exerciceFiscal\" required>");
        sb.append("<option value=\"\">-- Sélectionner --</option>");
        String currentEx = NullSafe.str(fichier.getExerciceFiscal());
        for (String ex : ctx.getExercices()) {
            boolean selected = ex.equals(currentEx);
            sb.append("<option value=\"").append(UIFicheRetour.echapper(ex)).append("\"")
              .append(selected ? " selected" : "").append(">")
              .append(UIFicheRetour.echapper(ex)).append("</option>");
        }
        sb.append("</select>");
        sb.append("</td>");
        sb.append("<td class=\"label\">Bénéficiaire / NIF</td>");
        sb.append("<td class=\"value\">");
        sb.append("<input type=\"text\" name=\"nomBeneficiaire\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getNomBeneficiaire())))
          .append("\" placeholder=\"UNIGESTION HOLDING S.A\" class=\"input-benef\">");
        sb.append("<span class=\"sep\">/</span>");
        sb.append("<input type=\"text\" name=\"nifBeneficiaire\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getNifBeneficiaire())))
          .append("\" placeholder=\"000-405-526-7\" class=\"input-nif\">");
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Code / Projet PIP</td>");
        sb.append("<td class=\"value\">");
        sb.append("<select name=\"projetId\" id=\"projetId\" onchange=\"onProjetChange(this)\" required>");
        sb.append("<option value=\"\">-- Sélectionner un projet --</option>");
        String currentProjet = NullSafe.str(fichier.getProjetId());
        for (FicheRetourFormContext.ProjetPipOption p : ctx.getProjets()) {
            boolean selected = p.getProjetId().equals(currentProjet);
            sb.append("<option value=\"").append(UIFicheRetour.echapper(p.getProjetId())).append("\"")
              .append(selected ? " selected" : "").append(">")
              .append(UIFicheRetour.echapper(p.getProjetId()))
              .append(" — ").append(UIFicheRetour.echapper(NullSafe.str(p.getLibelle())))
              .append("</option>");
        }
        sb.append("</select>");
        sb.append("<input type=\"hidden\" id=\"libelleProjet\" name=\"libelleProjet\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getLibelleProjet()))).append("\">");
        sb.append("</td>");
        sb.append("<td class=\"label\">Montant</td>");
        sb.append("<td class=\"value\">");
        sb.append("<span class=\"currency\">HTG</span>");
        sb.append("<input type=\"text\" name=\"montant\" value=\"")
          .append(fichier.getMontant() > 0 ? UIFicheRetour.echapper(UIFicheRetour.formatNombre(fichier.getMontant())) : "")
          .append("\" placeholder=\"29 707 425,00\" class=\"input-montant\">");
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Code du Visa Préalable</td>");
        sb.append("<td class=\"value\">");
        sb.append("<input type=\"text\" name=\"codeVisa\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getCodeVisa())))
          .append("\" placeholder=\"1116112-2608-0038\">");
        sb.append("</td>");
        sb.append("<td class=\"label\">Type Demande</td>");
        sb.append("<td class=\"value\">");
        sb.append("<input type=\"text\" name=\"typeDemande\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getTypeDemande())))
          .append("\" placeholder=\"DIT\">");
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Motif</td>");
        sb.append("<td class=\"value\" colspan=\"3\">");
        sb.append("<input type=\"text\" name=\"motif\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getMotif())))
          .append("\" placeholder=\"MdE / Payroll des journaliers / Gestion de déchets\">");
        sb.append("</td></tr>");

        sb.append("</table>");

        sb.append("<div class=\"form-section-title\">Motifs de retour de la requête</div>");

        List<MotifRetour> motifs = fichier.getMotifsRetour();
        if (motifs == null || motifs.isEmpty()) {
            motifs = new ArrayList<>();
            for (MotifsRetourDefinitions.MotifDef def : MotifsRetourDefinitions.TOUS_LES_MOTIFS) {
                motifs.add(new MotifRetour(def.code(), def.libelle()));
            }
        }

        sb.append("<table class=\"motifs-table\">");
        sb.append("<thead><tr>");
        sb.append("<th class=\"col-check\">Cocher</th>");
        sb.append("<th>Motif de retour</th>");
        sb.append("<th class=\"col-check\">Cocher</th>");
        sb.append("<th>Motif de retour</th>");
        sb.append("</tr></thead><tbody>");

        int total = motifs.size();
        int moitie = (total + 1) / 2;

        for (int i = 0; i < moitie; i++) {
            MotifRetour gauche = motifs.get(i);
            MotifRetour droite = (i + moitie < total) ? motifs.get(i + moitie) : null;

            sb.append("<tr>");
            sb.append(celluleMotif(gauche));
            sb.append(celluleMotif(droite));
            sb.append("</tr>");
        }

        sb.append("</tbody></table>");

        sb.append("<div class=\"remarques-form\">");
        sb.append("<div class=\"remarques-titre\">Remarques :</div>");
        sb.append("<textarea name=\"remarques\" rows=\"3\" class=\"remarques-input\">")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getRemarques()))).append("</textarea>");
        sb.append("</div>");

        sb.append("<div class=\"signatures-form\">");
        sb.append("<div class=\"sig-col\">");
        sb.append("<div class=\"sig-titre\">Responsable Sectoriel</div>");
        sb.append("<input type=\"text\" name=\"responsableSectoriel\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getResponsableSectoriel())))
          .append("\" placeholder=\"Nom du responsable\" class=\"sig-input\">");
        sb.append("<div class=\"sig-line\">Signature : ___________________________</div>");
        sb.append("</div>");
        sb.append("<div class=\"sig-col\">");
        sb.append("<div class=\"sig-titre\">Vu et approuvé par</div>");
        sb.append("<input type=\"text\" name=\"vuEtApprouvePar\" value=\"")
          .append(UIFicheRetour.echapper(NullSafe.str(fichier.getVuEtApprouvePar())))
          .append("\" placeholder=\"Nom\" class=\"sig-input\">");
        sb.append("<div class=\"sig-line\">Signature : ___________________________</div>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("<div class=\"form-actions\">");
        sb.append("<button type=\"submit\" class=\"btn btn-primary\">💾 Enregistrer</button>");
        sb.append("<a href=\"list\" class=\"btn btn-ghost\">✖ Annuler</a>");
        sb.append("</div>");

        sb.append("</div>"); // .section-body
        sb.append("</div>"); // .section

        sb.append("</form>");

        sb.append("<div class=\"page-footer\">");
        sb.append("<span>Module Fiches de Retour</span>");
        sb.append("<span>DASIP — République d'Haïti</span>");
        sb.append("</div>");

        sb.append("</div>"); // .app-container

        sb.append("</body></html>");
        return sb.toString();
    }

    private static String celluleMotif(MotifRetour m) {
        if (m == null) return "<td></td><td></td>";
        return "<td class=\"center\">"
             + "<input type=\"checkbox\" name=\"motif_" + UIFicheRetour.echapper(m.getCode()) + "\" value=\"1\""
             + (m.isCoche() ? " checked" : "") + ">"
             + "</td>"
             + "<td class=\"motif-cell\">" + UIFicheRetour.echapper(NullSafe.str(m.getLibelle())) + "</td>";
    }

    private static String getFormStyles(ThemeDefined theme) {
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
                font-size: 12px;
            }

            .app-container {
                display: flex;
                flex-direction: column;
                height: 100vh;
                width: 100%;
                padding: 10px 16px 8px;
                gap: 8px;
            }

            .fiche-form-wrapper {
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
                min-height: 0;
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
            .btn-primary:hover {
                transform: translateY(-1px);
                box-shadow: 0 3px 0 var(--primaire-ombre),
                            0 6px 14px color-mix(in srgb, var(--primaire) 35%, transparent);
            }
            .btn-primary:active {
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

            /* ==================== SECTION / TABLEAUX ==================== */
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
            .header-actions {
                display: flex; gap: 6px; flex-wrap: wrap;
                align-items: center; margin-left: auto;
            }
            .section-body { flex: 1 1 auto; overflow: auto; padding: 16px; min-height: 0; }

            .form-section-title {
                background: var(--bg-alt);
                color: var(--text);
                text-align: center;
                font-weight: 800;
                padding: 6px;
                font-size: 11px;
                margin: 12px 0 8px 0;
                border: 1px solid var(--border);
                text-transform: uppercase;
                letter-spacing: .5px;
                border-radius: 6px;
            }

            .info-table {
                width: 100%;
                border-collapse: collapse;
                margin-bottom: 12px;
                table-layout: fixed;
            }
            .info-table td {
                border: 1px solid var(--border);
                padding: 7px 10px;
                font-size: 12px;
                vertical-align: middle;
                color: var(--text);
                background: var(--card);
            }
            .info-table .label {
                background: var(--bg-alt);
                font-weight: 700;
                width: 18%;
            }
            .info-table .value { width: 32%; }
            .info-table input[type='text'],
            .info-table select {
                width: 100%;
                border: none;
                background: transparent;
                font-size: 12px;
                font-family: inherit;
                padding: 2px 4px;
                color: var(--text);
            }
            .info-table input[type='text']:focus,
            .info-table select:focus {
                outline: none;
                background: var(--primaire-leger);
                box-shadow: 0 0 0 1px var(--primaire);
                border-radius: 4px;
            }
            .info-table input[readonly] {
                background: var(--bg-alt);
                color: var(--muted);
                cursor: not-allowed;
            }
            .field-warning {
                margin-top: 6px;
                padding: 7px 9px;
                border: 1px solid var(--error);
                border-radius: 5px;
                background: var(--error-subtle);
                color: var(--error-active);
                font-size: 11px;
                font-weight: 700;
            }
            .info-table .input-montant {
                text-align: right;
                font-weight: bold;
            }
            .info-table .currency {
                font-weight: bold;
                margin-right: 4px;
                color: var(--muted);
            }
            .input-benef {
                width: 58% !important;
                display: inline-block !important;
            }
            .input-nif {
                width: 32% !important;
                display: inline-block !important;
            }
            .sep {
                margin: 0 4px;
                color: var(--muted);
            }

            .motifs-table {
                width: 100%;
                border-collapse: collapse;
                margin-bottom: 12px;
            }
            .motifs-table thead th {
                background: var(--thead-bg);
                color: var(--thead-text);
                text-align: center;
                font-weight: 700;
                text-transform: uppercase;
                font-size: 10.5px;
                padding: 6px;
                border: 1px solid var(--border);
                letter-spacing: .5px;
            }
            .motifs-table td {
                border: 1px solid var(--border);
                padding: 6px 8px;
                font-size: 12px;
                vertical-align: middle;
                color: var(--text);
                background: var(--card);
            }
            .motifs-table .col-check { width: 55px; }
            .motifs-table .center { text-align: center; }
            .motifs-table .motif-cell { width: 40%; }
            .motifs-table input[type='checkbox'] {
                width: 16px;
                height: 16px;
                cursor: pointer;
                accent-color: var(--primaire);
            }

            .remarques-form {
                border: 1px solid var(--border);
                padding: 10px;
                margin-bottom: 12px;
                background: var(--bg-alt);
                border-radius: 8px;
            }
            .remarques-titre {
                font-weight: 700;
                margin-bottom: 6px;
                font-size: 11.5px;
                color: var(--text);
                text-transform: uppercase;
            }
            .remarques-input {
                width: 100%;
                min-height: 70px;
                border: 1px solid var(--border);
                padding: 8px;
                font-family: inherit;
                font-size: 12px;
                resize: vertical;
                background: var(--card);
                color: var(--text);
                border-radius: 6px;
            }
            .remarques-input:focus {
                outline: none;
                border-color: var(--primaire);
                box-shadow: 0 0 0 2px color-mix(in srgb, var(--primaire) 15%, transparent);
            }

            .signatures-form {
                display: flex;
                gap: 12px;
                margin-top: 12px;
                margin-bottom: 12px;
            }
            .sig-col {
                flex: 1;
                border: 1px solid var(--border);
                padding: 10px;
                min-height: 90px;
                background: var(--card);
                border-radius: 8px;
            }
            .sig-titre {
                font-weight: 700;
                text-align: center;
                background: var(--bg-alt);
                color: var(--text);
                padding: 6px;
                margin: -10px -10px 10px -10px;
                font-size: 10.5px;
                text-transform: uppercase;
                border-bottom: 1px solid var(--border);
                border-radius: 8px 8px 0 0;
            }
            .sig-input {
                width: 100%;
                border: none;
                border-bottom: 1px solid var(--border);
                padding: 4px;
                font-size: 12px;
                font-family: inherit;
                margin-bottom: 8px;
                text-align: center;
                background: transparent;
                color: var(--text);
            }
            .sig-input:focus {
                outline: none;
                border-bottom-color: var(--primaire);
                background: var(--primaire-leger);
            }
            .sig-line {
                margin-top: 15px;
                font-size: 11px;
                text-align: center;
                color: var(--muted);
            }

            .form-actions {
                display: flex;
                gap: 10px;
                justify-content: center;
                margin-top: 16px;
                padding-top: 12px;
                border-top: 1px solid var(--border);
            }

            .page-footer {
                display: flex; justify-content: space-between; align-items: center;
                padding: 4px 4px 0; font-size: 12px; color: var(--muted);
                flex-wrap: wrap; gap: 8px; flex-shrink: 0;
            }

            @media (max-width: 768px) {
                .info-table td { font-size: 11px; padding: 4px; }
                .info-table .label { width: auto; }
                .motifs-table td { font-size: 11px; }
                .signatures-form { flex-direction: column; }
            }
            """);

        return sb.toString();
    }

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