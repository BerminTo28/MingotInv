import java.text.NumberFormat;
import java.util.Locale;

public class UIFicheConformite {


    public static String generateHTML(GuideConformite guide) {
        return generateHTML(guide, ThemeDefined.parDefaut());
    }


    public static String generateHTML(GuideConformite guide, ThemeDefined theme) {
        if (guide == null) {
            return "<!DOCTYPE html><html lang='fr'><head><meta charset='UTF-8'>"
                 + "<meta name='robots' content='noindex, nofollow'>"
                 + "<title>Guide non trouvé</title></head>"
                 + "<body><h1>Guide non trouvé</h1></body></html>";
        }
        if (theme == null) theme = ThemeDefined.parDefaut();

        StringBuilder sb = new StringBuilder();

        // ==================== HEAD ====================
        sb.append("<!DOCTYPE html>");
        sb.append("<html lang='fr'>");
        sb.append("<head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<meta name='robots' content='noindex, nofollow'>");
        sb.append("<meta http-equiv='X-Content-Type-Options' content='nosniff'>");
        sb.append("<meta http-equiv='Referrer-Policy' content='no-referrer'>");
        sb.append("<title>Fiche de conformité - ")
          .append(echapper(NullSafe.str(guide.getNumeroRequisition())))
          .append("</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap' rel='stylesheet'>");
        sb.append("<style>");
        sb.append(getStyles(theme));
        sb.append("</style>");
        sb.append("</head><body>");

        // ==================== CONTENU ====================
        sb.append("<div class='page-container' id='ficheCapture'>");

        sb.append("<div class='header-wrapper'>");
        sb.append(DocumentHeader.buildHTML(NullSafe.str(guide.getNumeroRequisition())));
        sb.append("</div>");

        sb.append("<div class='fiche-container'>");

        sb.append("<h1 class='titre-principal'>FICHE D'ANALYSE ET DE CONTRÔLE DE CONFORMITÉ</h1>");
        sb.append("<h2 class='sous-titre'>ARTICLE 4 - IMMOBILISATIONS CORPORELLES</h2>");

        sb.append("<h3 class='sous-titre2'>ALINÉA ")
          .append(guide.getAlinea())
          .append(" - Bâtiments administratifs</h3>");

        // ==================== IDENTIFICATION ====================
        sb.append("<div class='section-titre'>Identification du dossier</div>");
        sb.append("<table class='info-table'>");

        sb.append("<tr>");
        sb.append("<td class='label'>Exercice budgétaire</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(guide.getExerciceFiscal()))).append("</td>");
        sb.append("<td class='label'>N° de réquisition</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(guide.getNumeroRequisition()))).append("</td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Institution</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(guide.getEntite()))).append("</td>");
        sb.append("<td class='label'>Bénéficiaire / NIF</td>");
        sb.append("<td class='value'>");
        String benef = NullSafe.str(guide.getBeneficiaire());
        String nif   = NullSafe.str(guide.getMatriculeFiscal());
        if (!benef.isEmpty()) {
            sb.append(echapper(benef));
            if (!nif.isEmpty()) sb.append(" / ").append(echapper(nif));
        } else if (!nif.isEmpty()) {
            sb.append(echapper(nif));
        }
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Code / Projet PIP</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(guide.getProjetId()))).append("</td>");
        sb.append("<td class='label'>Montant</td>");

        NumberFormat nf = NumberFormat.getInstance(Locale.FRENCH);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        String montantFormate = nf.format(guide.getMontant());

        sb.append("<td class='value'><strong>")
          .append(echapper(montantFormate))
          .append(" Gdes</strong></td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Motif</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(guide.getMotif()))).append("</td>");
        sb.append("<td class='label'>Étape SYSDEP</td>");
        sb.append("<td class='value'>");
        for (int etape : new int[]{30, 40, 60, 99}) {
            sb.append(guide.getEtapeId() == etape ? "☑" : "☐")
              .append(" ").append(etape).append("&nbsp;&nbsp;");
        }
        sb.append("</td></tr>");
        sb.append("</table>");

        // ==================== TYPE D'AUTORISATION ====================
        sb.append("<div class='type-autorisation'>");
        sb.append("<div>").append(guide.isDemandeSurFacture() ? "☑" : "☐")
          .append(" Demande d'autorisation sur facture</div>");
        sb.append("<div>").append(guide.isDemandeSurMarche() ? "☑" : "☐")
          .append(" Demande d'autorisation sur marché</div>");
        sb.append("</div>");

        // ==================== PIÈCES ====================
        sb.append("<div class='section-titre'>Contrôle des pièces justificatives</div>");
        sb.append("<table class='pieces-table'>");
        sb.append("<thead>");
        sb.append("<tr>");
        sb.append("<th style='width:55px;'>Fourni</th>");
        sb.append("<th>Pièce justificative requise</th>");
        sb.append("<th colspan='3' style='width:150px;'>Conformité</th>");
        sb.append("</tr>");
        sb.append("</thead><tbody>");

        sb.append("<tr>");
        sb.append("<td class='sous-section' colspan='2'><strong>Sur factures</strong></td>");
        sb.append("<td class='center sous-section' style='width:50px;'><strong>C</strong></td>");
        sb.append("<td class='center sous-section' style='width:50px;'><strong>NC</strong></td>");
        sb.append("<td class='center sous-section' style='width:50px;'><strong>S.O.</strong></td>");
        sb.append("</tr>");

        for (PieceJustificative p : NullSafe.list(guide.getPiecesByType("FACTURE"))) {
            if (p == null) continue;
            sb.append(lignePieceImprimable(p));
        }

        sb.append("<tr>");
        sb.append("<td class='sous-section' colspan='2'><strong>Sur marchés</strong></td>");
        sb.append("<td class='center sous-section' style='width:50px;'><strong>C</strong></td>");
        sb.append("<td class='center sous-section' style='width:50px;'><strong>NC</strong></td>");
        sb.append("<td class='center sous-section' style='width:50px;'><strong>S.O.</strong></td>");
        sb.append("</tr>");

        for (PieceJustificative p : NullSafe.list(guide.getPiecesByType("MARCHE"))) {
            if (p == null) continue;
            sb.append(lignePieceImprimable(p));
        }

        sb.append("</tbody></table>");

        // ==================== CONCLUSION ====================
        String conclusion = NullSafe.str(guide.getConclusion(), "RESERVES");
        sb.append("<div class='conclusion'>");
        sb.append("<span class='conclusion-label'>Dossier complet et conforme :</span>");
        sb.append("<span class='conclusion-option'>")
          .append("OUI".equals(conclusion) ? "☑" : "☐")
          .append(" Oui</span>");
        sb.append("<span class='conclusion-option'>")
          .append("NON".equals(conclusion) ? "☑" : "☐")
          .append(" Non</span>");
        sb.append("<span class='conclusion-option'>")
          .append("RESERVES".equals(conclusion) ? "☑" : "☐")
          .append(" Réserves (voir observations)</span>");
        sb.append("</div>");

        // ==================== OBSERVATIONS ====================
        sb.append("<div class='observations'>");
        sb.append("<div class='obs-titre'>Observations / motifs de non autorisation ou de réserve :</div>");
        sb.append("<div class='obs-texte'>");
        String obs = NullSafe.str(guide.getObservations());
        if (!obs.isEmpty()) {
            sb.append(echapper(obs));
        } else {
            sb.append("&nbsp;");
        }
        sb.append("</div></div>");

        // ==================== SIGNATURES ====================
        String technicien = NullSafe.str(guide.getTechnicienAnalyse());
        sb.append("<div class='signatures'>");

        sb.append("<div class='sig-box'>");
        sb.append("<div class='sig-titre'>Technicien ayant effectué l'analyse</div>");
        if (!technicien.isEmpty()) {
            sb.append("<div class='sig-nom'>").append(echapper(technicien)).append("</div>");
        }
        sb.append("<div class='sig-bottom'>");
        sb.append("<div class='sig-line-label'>Signature :</div>");
        sb.append("<div class='sig-line'></div>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("<div class='sig-box'>");
        sb.append("<div class='sig-titre'>Supervisé par</div>");
        sb.append("<div class='sig-bottom'>");
        sb.append("<div class='sig-line-label'>Signature :</div>");
        sb.append("<div class='sig-line'></div>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("</div>"); // signatures
        sb.append("</div>"); // fiche-container
        sb.append("</div>"); // page-container

        // ==================== FOOTER ====================
        sb.append("<footer class='footer-officiel'>");
        sb.append(DocumentFooter.buildHTML(NullSafe.str(guide.getNumeroRequisition())));
        sb.append("</footer>");

        // ==================== BOUTONS ====================
        sb.append("<div class='actions-bar no-print'>");
        sb.append("<button type='button' onclick='window.print()' class='btn-print'>🖨️ Imprimer</button>");
        sb.append("<button type='button' id='btnPdf' class='btn-pdf'>📄 Télécharger PDF</button>");
        sb.append("<button type='button' onclick='window.close()' class='btn-close'>✖ Fermer</button>");
        sb.append("</div>");

        // ==================== SCRIPTS ====================
        sb.append("<script src='https://cdnjs.cloudflare.com/ajax/libs/html2pdf.js/0.10.1/html2pdf.bundle.min.js'></script>");
        sb.append("<script>");
        sb.append(getPdfScript(nomFichier(guide.getNumeroRequisition())));
        sb.append("</script>");

        sb.append("</body></html>");
        return sb.toString();
    }

    // ============================================================
    //  SCRIPT : génération PDF + impression auto sur /print/
    // ============================================================
    private static String getPdfScript(String nomFichier) {
        return """
            (function () {
                'use strict';

                var btn = document.getElementById('btnPdf');

                function genererPdf() {
                    var cible = document.getElementById('ficheCapture');

                    // Bibliothèque indisponible : repli sur la boîte d'impression
                    if (!window.html2pdf || !cible) {
                        window.print();
                        return;
                    }

                    var libelle = btn ? btn.textContent : '';
                    if (btn) { btn.disabled = true; btn.textContent = '⏳ Génération...'; }

                    // Palette claire forcée pour le document
                    document.documentElement.classList.add('pdf-mode');

                    var options = {
                        margin:      [5, 5, 5, 5],
                        filename:    '__NOM__.pdf',
                        image:       { type: 'jpeg', quality: 0.98 },
                        html2canvas: { scale: 2, useCORS: true, backgroundColor: '#ffffff' },
                        jsPDF:       { unit: 'mm', format: 'a4', orientation: 'portrait' },
                        pagebreak:   { mode: ['css', 'legacy'], avoid: ['tr', '.signatures', '.observations'] }
                    };

                    function terminer() {
                        document.documentElement.classList.remove('pdf-mode');
                        if (btn) { btn.disabled = false; btn.textContent = libelle; }
                    }

                    window.html2pdf().set(options).from(cible).save()
                        .then(terminer)
                        .catch(function () { terminer(); window.print(); });
                }

                if (btn) btn.addEventListener('click', genererPdf);

                // Impression automatique si l'URL contient /print/
                window.addEventListener('load', function () {
                    if (location.pathname.indexOf('/print/') !== -1) {
                        setTimeout(function () { window.print(); }, 400);
                    }
                });
            })();
        """.replace("__NOM__", nomFichier);
    }

    // Nom de fichier sûr : lettres, chiffres, tiret et underscore uniquement
    private static String nomFichier(String numeroRequisition) {
        String base = NullSafe.str(numeroRequisition).replaceAll("[^A-Za-z0-9_-]", "_");
        if (base.isBlank()) base = "fiche";
        return "Fiche_conformite_" + base;
    }

    // ============================================================
    //  LIGNE DE PIÈCE
    // ============================================================
    private static String lignePieceImprimable(PieceJustificative p) {
        if (p == null) return "";
        String libelle = NullSafe.str(p.getLibelle());
        return "<tr>" +
               "<td class='center'>" + (p.isFourni() ? "☑" : "☐") + "</td>" +
               "<td>" + echapper(libelle) + "</td>" +
               "<td class='center'>" + (p.isConforme()    ? "☑" : "☐") + "</td>" +
               "<td class='center'>" + (p.isNonConforme() ? "☑" : "☐") + "</td>" +
               "<td class='center'>" + (p.isSansObjet()   ? "☑" : "☐") + "</td>" +
               "</tr>";
    }


    private static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String getStyles(ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        StringBuilder sb = new StringBuilder();

        sb.append(":root {\n");
        sb.append(theme.toCss());
        sb.append("  --primary-rgb: ").append(primaryRgb).append(";\n");
        sb.append("}\n");

        sb.append("""
            * { box-sizing: border-box; margin: 0; padding: 0; }
            html, body {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                background: var(--color-background-alt);
                font-size: 12px;
                color: var(--color-text-primary);
                line-height: 1.4;
            }
            body {
                display: flex;
                flex-direction: column;
                min-height: 100vh;
                padding-bottom: 100px;
            }
            .page-container {
                display: flex;
                flex-direction: column;
                flex: 1;
                padding: 20px;
            }
            .header-wrapper {
                background: var(--color-surface);
                margin-bottom: 15px;
                box-shadow: 0 2px 8px var(--color-shadow);
            }
            .fiche-container {
                flex: 1;
                max-width: 1200px;
                margin: 15px auto 0 auto;
                width: 100%;
                background: var(--color-surface);
                padding: 25px 35px;
                box-shadow: 0 0 20px var(--color-shadow);
                border: 1px solid var(--color-border);
            }
            .titre-principal {
                text-align: center;
                font-size: 17px;
                font-weight: bold;
                text-transform: uppercase;
                margin: 5px 0 8px 0;
                letter-spacing: 0.5px;
                color: var(--color-text-primary);
            }
            .sous-titre {
                text-align: center;
                font-size: 14px;
                font-weight: bold;
                margin-bottom: 4px;
                color: var(--color-text-primary);
            }
            .sous-titre2 {
                text-align: center;
                font-size: 12.5px;
                font-weight: 600;
                margin-bottom: 14px;
                color: var(--color-text-secondary);
            }
            .section-titre {
                background: var(--color-text-primary);
                color: var(--color-surface);
                text-align: center;
                font-weight: bold;
                padding: 6px;
                font-size: 11.5px;
                margin: 12px 0 6px 0;
                text-transform: uppercase;
                letter-spacing: 0.3px;
            }

            /* ============ TABLEAU IDENTIFICATION ============ */
            .info-table {
                width: 100%;
                border-collapse: collapse;
                margin-bottom: 8px;
                table-layout: fixed;
            }
            .info-table td {
                border: 1px solid var(--color-text-primary);
                padding: 6px 8px;
                font-size: 11.5px;
                vertical-align: middle;
                color: var(--color-text-primary);
            }
            .info-table .label {
                background: var(--color-surface-alt);
                font-weight: bold;
                width: 140px;
            }
            .info-table .value {
                font-size: 11.5px;
            }
            .pieces-table {
                width: 100%;
                border-collapse: collapse;
                margin-bottom: 8px;
                table-layout: fixed;
            }
            .pieces-table td,
            .pieces-table th {
                border: 1px solid var(--color-text-primary);
                padding: 6px 8px;
                font-size: 11.5px;
                vertical-align: middle;
                color: var(--color-text-primary);
            }
            .pieces-table thead th {
                background: var(--color-surface-alt);
                text-align: center;
                font-weight: bold;
                text-transform: uppercase;
                font-size: 10.5px;
            }
            .pieces-table th:nth-child(1),
            .pieces-table td:nth-child(1) { width: 55px; }
            .pieces-table th:nth-child(2),
            .pieces-table td:nth-child(2) { width: auto; }
            .pieces-table th:nth-child(3),
            .pieces-table td:nth-child(3),
            .pieces-table th:nth-child(4),
            .pieces-table td:nth-child(4),
            .pieces-table th:nth-child(5),
            .pieces-table td:nth-child(5) { width: 50px; }

            .pieces-table .center {
                text-align: center;
                font-size: 13px;
            }
            .pieces-table .sous-section {
                background: var(--color-surface-alt);
                font-style: italic;
                padding: 4px 8px;
                text-align: center;
            }

            /* ============ TYPE D'AUTORISATION ============ */
            .type-autorisation {
                display: flex;
                justify-content: space-between;
                font-weight: bold;
                font-size: 11.5px;
                margin: 10px 0;
                color: var(--color-text-primary);
            }

            /* ============ CONCLUSION ============ */
            .conclusion {
                display: flex;
                align-items: center;
                gap: 20px;
                font-weight: bold;
                font-size: 11.5px;
                margin: 10px 0;
                padding: 6px 10px;
                border: 1px solid var(--color-text-primary);
                background: var(--color-surface-alt);
                color: var(--color-text-primary);
            }
            .conclusion .conclusion-label {
                white-space: nowrap;
            }
            .conclusion .conclusion-option {
                font-family: 'Inter', 'Segoe UI', Arial, sans-serif;
                font-size: 11.5px;
            }

            /* ============ OBSERVATIONS ============ */
            .observations {
                border: 1px solid var(--color-text-primary);
                padding: 8px;
                min-height: 55px;
                margin-bottom: 10px;
                background: var(--color-warning-subtle);
            }
            .obs-titre {
                font-weight: bold;
                margin-bottom: 4px;
                font-size: 11.5px;
                color: var(--color-text-primary);
            }
            .obs-texte {
                font-size: 11.5px;
                color: var(--color-text-primary);
                padding: 2px;
                min-height: 35px;
                white-space: pre-wrap;
            }

            /* ============ SIGNATURES ============ */
            .signatures {
                display: flex;
                gap: 15px;
                margin-top: 12px;
                margin-bottom: 10px;
            }
            .sig-box {
                flex: 1;
                border: 1px solid var(--color-text-primary);
                padding: 8px;
                min-height: 85px;
                display: flex;
                flex-direction: column;
                position: relative;
            }
            .sig-titre {
                font-weight: bold;
                text-align: center;
                background: var(--color-text-primary);
                color: var(--color-surface);
                padding: 4px;
                margin: -8px -8px 8px -8px;
                font-size: 10.5px;
                text-transform: uppercase;
            }
            .sig-nom {
                font-weight: bold;
                color: var(--color-primary);
                font-size: 11.5px;
                text-align: center;
                margin-bottom: 6px;
            }
            .sig-bottom {
                margin-top: auto;
                padding-top: 15px;
            }
            .sig-line-label {
                font-size: 11px;
                font-weight: 600;
                margin-bottom: 4px;
                color: var(--color-text-primary);
            }
            .sig-line {
                border-bottom: 1.5px solid var(--color-text-primary);
                width: 100%;
                height: 0;
            }

            /* ============ FOOTER & ACTIONS ============ */
            .footer-officiel {
                position: fixed;
                bottom: 60px;
                left: 0;
                right: 0;
                background: var(--color-surface);
                border-top: 1px solid var(--color-primary);
                padding: 4px 20px;
                font-size: 10px;
                color: var(--color-text-secondary);
                text-align: center;
                z-index: 999;
                box-shadow: 0 -2px 8px var(--color-shadow);
            }
            .actions-bar {
                position: fixed;
                bottom: 0;
                left: 0;
                right: 0;
                background: var(--color-surface);
                border-top: 2px solid var(--color-primary);
                padding: 10px 20px;
                display: flex;
                justify-content: center;
                gap: 12px;
                box-shadow: 0 -4px 12px var(--color-shadow);
                z-index: 1000;
            }
            .actions-bar button {
                padding: 10px 28px;
                border: none;
                border-radius: 8px;
                cursor: pointer;
                font-weight: 600;
                font-size: 13px;
                font-family: inherit;
                display: inline-flex;
                align-items: center;
                gap: 6px;
                transition: all 0.2s ease;
            }
            .actions-bar button:disabled {
                opacity: 0.65;
                cursor: wait;
                transform: none;
            }
            .btn-print {
                background: var(--color-primary);
                color: var(--color-text-on-primary);
                box-shadow: 0 4px 12px color-mix(in srgb, var(--color-primary) 25%, transparent);
            }
            .btn-print:hover {
                background: var(--color-primary-hover);
                transform: translateY(-1px);
            }
            .btn-pdf {
                background: var(--color-success-active);
                color: #fff;
                box-shadow: 0 4px 12px color-mix(in srgb, var(--color-success) 30%, transparent);
            }
            .btn-pdf:hover:not(:disabled) {
                background: var(--color-success-hover);
                transform: translateY(-1px);
            }
            .btn-close {
                background: var(--color-text-secondary);
                color: var(--color-text-on-primary);
            }
            .btn-close:hover {
                background: var(--color-text-primary);
                transform: translateY(-1px);
            }

            /* ==================== MODE PDF — palette LIGHT forcée ==================== */
            :root.pdf-mode {
                --color-text-primary: #000;
                --color-text-secondary: #333;
                --color-text-disabled: #666;
                --color-text-on-primary: #fff;
                --color-border: #000;
                --color-divider: #666;
                --color-surface: #fff;
                --color-surface-alt: #e0e0e0;
                --color-surface-hover: #f0f0f0;
                --color-background-alt: #fff;
                --color-primary: #000;
                --color-primary-hover: #000;
                --color-primary-subtle: #f0f0f0;
                --color-warning-subtle: #fffef8;
                --color-shadow: rgba(0,0,0,0.05);
            }
            .pdf-mode body { padding-bottom: 0; background: #fff; }
            .pdf-mode .page-container { padding: 0; background: #fff; }
            .pdf-mode .header-wrapper { box-shadow: none; }
            .pdf-mode .fiche-container {
                box-shadow: none;
                border: none;
                max-width: 100%;
                margin: 0;
                padding: 4mm 6mm;
            }
            .pdf-mode .sig-nom { color: #0056B3; }
            .pdf-mode .footer-officiel,
            .pdf-mode .actions-bar { display: none !important; }

            /* ==================== IMPRESSION — palette LIGHT forcée ==================== */
            @media print {
                :root {
                    --color-text-primary: #000;
                    --color-text-secondary: #333;
                    --color-text-disabled: #666;
                    --color-text-on-primary: #fff;
                    --color-border: #000;
                    --color-divider: #666;
                    --color-surface: #fff;
                    --color-surface-alt: #e0e0e0;
                    --color-surface-hover: #f0f0f0;
                    --color-background-alt: #fff;
                    --color-primary: #000;
                    --color-primary-hover: #000;
                    --color-primary-subtle: #f0f0f0;
                    --color-warning-subtle: #fffef8;
                    --color-shadow: rgba(0,0,0,0.05);
                }

                @page {
                    size: A4 portrait;
                    margin: 5mm 7mm;
                }

                * {
                    -webkit-print-color-adjust: exact !important;
                    print-color-adjust: exact !important;
                    color-adjust: exact !important;
                }

                html, body {
                    width: 100% !important;
                    height: 100% !important;
                    margin: 0 !important;
                    padding: 0 !important;
                    background: white !important;
                    font-size: 9px !important;
                    line-height: 1.15 !important;
                }

                body {
                    display: flex !important;
                    flex-direction: column !important;
                    height: 287mm !important;
                }

                .page-container {
                    display: flex !important;
                    flex-direction: column !important;
                    flex: 1 !important;
                    padding: 0 !important;
                    margin: 0 !important;
                    width: 100% !important;
                }

                .header-wrapper {
                    flex: 0 0 auto !important;
                    margin: 0 0 2mm 0 !important;
                    padding: 0 !important;
                    box-shadow: none !important;
                }

                .fiche-container {
                    display: flex !important;
                    flex-direction: column !important;
                    flex: 1 !important;
                    padding: 0 !important;
                    margin: 0 !important;
                    box-shadow: none !important;
                    border: none !important;
                    max-width: 100% !important;
                    width: 100% !important;
                }

                .titre-principal {
                    flex: 0 0 auto !important;
                    font-size: 12px !important;
                    margin: 1mm 0 1.5mm 0 !important;
                }
                .sous-titre {
                    flex: 0 0 auto !important;
                    font-size: 10px !important;
                    margin-bottom: 1mm !important;
                }
                .sous-titre2 {
                    flex: 0 0 auto !important;
                    font-size: 9px !important;
                    margin-bottom: 2mm !important;
                }
                .section-titre {
                    flex: 0 0 auto !important;
                    font-size: 8.5px !important;
                    padding: 1.5px 4px !important;
                    margin: 1.5mm 0 1mm 0 !important;
                    background: #333 !important;
                    color: #fff !important;
                }
                .info-table {
                    flex: 0 0 auto !important;
                    margin-bottom: 1.5mm !important;
                }
                .info-table td {
                    padding: 1.5px 3px !important;
                    font-size: 7.8px !important;
                }
                .type-autorisation {
                    flex: 0 0 auto !important;
                    font-size: 8px !important;
                    margin: 1.5mm 0 !important;
                }
                .conclusion {
                    flex: 0 0 auto !important;
                    font-size: 8px !important;
                    margin: 1.5mm 0 !important;
                    padding: 1.5px 4px !important;
                    gap: 15px !important;
                }
                .conclusion .conclusion-option {
                    font-size: 8px !important;
                }

                .pieces-table {
                    flex: 1 1 auto !important;
                    margin-bottom: 1.5mm !important;
                }
                .pieces-table td,
                .pieces-table th {
                    padding: 2px 3px !important;
                    font-size: 8px !important;
                    line-height: 1.15 !important;
                }
                .pieces-table thead th {
                    font-size: 7.5px !important;
                    padding: 2px !important;
                    background: #e0e0e0 !important;
                }
                .pieces-table .center {
                    font-size: 10.5px !important;
                    padding: 0 !important;
                }
                .pieces-table .sous-section {
                    background: #f5f5f5 !important;
                }

                .observations {
                    flex: 0 0 auto !important;
                    height: 22mm !important;
                    display: flex !important;
                    flex-direction: column !important;
                    padding: 3px 5px !important;
                    margin-bottom: 1.5mm !important;
                    overflow: hidden !important;
                }
                .obs-titre {
                    flex: 0 0 auto !important;
                    font-size: 8px !important;
                    margin-bottom: 1mm !important;
                }
                .obs-texte {
                    flex: 1 1 auto !important;
                    font-size: 8px !important;
                    white-space: pre-wrap !important;
                    overflow: hidden !important;
                }

                .signatures {
                    flex: 0 0 auto !important;
                    display: flex !important;
                    margin-top: 1mm !important;
                    margin-bottom: 0 !important;
                    gap: 4mm !important;
                }
                .sig-box {
                    flex: 1 !important;
                    padding: 3px !important;
                    min-height: 14mm !important;
                    display: flex !important;
                    flex-direction: column !important;
                }
                .sig-titre {
                    font-size: 7.5px !important;
                    padding: 1px !important;
                    margin: -3px -3px 2px -3px !important;
                    flex: 0 0 auto !important;
                    background: #333 !important;
                    color: #fff !important;
                }
                .sig-nom {
                    font-size: 8px !important;
                    margin-bottom: 1mm !important;
                    flex: 0 0 auto !important;
                }
                .sig-bottom {
                    margin-top: auto !important;
                    padding-top: 2mm !important;
                }
                .sig-line-label {
                    font-size: 7.5px !important;
                    margin-bottom: 1px !important;
                }
                .sig-line {
                    border-bottom: 1.2px solid #000 !important;
                    width: 100% !important;
                }

                .footer-officiel,
                .actions-bar,
                .no-print {
                    display: none !important;
                }

                .info-table,
                .pieces-table,
                .signatures,
                tr {
                    page-break-inside: avoid !important;
                }
            }
            """);

        return sb.toString();
    }
}