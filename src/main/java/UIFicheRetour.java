import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UIFicheRetour {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private static final ZoneId ZONE_HAITI = ZoneId.of("America/Port-au-Prince");

    public static String generateHTML(FichierRetour fichier) {
        return generateHTML(fichier, ThemeDefined.parDefaut());
    }

    public static String generateListe(List<FichierRetour> fichiers,
                                       String success, String error, String csrfToken) {
        return UIFicheRetourListe.generateListe(fichiers, success, error, csrfToken,
                                                 ThemeDefined.parDefaut());
    }

    public static String generateFormulaire(FicheRetourFormContext ctx) {
        return UIFicheRetourFormulaire.generateFormulaire(ctx, ThemeDefined.parDefaut());
    }

    public static String generateHTML(FichierRetour fichier, ThemeDefined theme) {
        if (fichier == null) {
            return "<!DOCTYPE html><html lang='fr'><head><meta charset='UTF-8'>"
                 + "<meta name='robots' content='noindex, nofollow'>"
                 + "<title>Fiche de retour non trouvée</title></head>"
                 + "<body><h1>Fiche de retour non trouvée</h1></body></html>";
        }
        if (theme == null) theme = ThemeDefined.parDefaut();

        StringBuilder sb = new StringBuilder();

        sb.append("<!DOCTYPE html>");
        sb.append("<html lang='fr'>");
        sb.append("<head>");
        sb.append("<meta charset='UTF-8'>");
        sb.append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>");
        sb.append("<meta name='robots' content='noindex, nofollow'>");
        sb.append("<meta http-equiv='X-Content-Type-Options' content='nosniff'>");
        sb.append("<meta http-equiv='Referrer-Policy' content='no-referrer'>");
        sb.append("<title>Fiche de Retour - ")
          .append(echapper(NullSafe.str(fichier.getCodeDemande())))
          .append("</title>");
        sb.append("<link href='https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap' rel='stylesheet'>");
        sb.append("<style>");
        sb.append(getStyles(theme));
        sb.append("</style>");
        sb.append("</head><body>");

        sb.append("<div class='page-container'>");

        sb.append("<div class='header-wrapper'>");
        sb.append(DocumentHeader.buildHTML(NullSafe.str(fichier.getCodeDemande())));
        sb.append("</div>");

        sb.append("<div class='fiche-container'>");

        sb.append("<h1 class='titre-principal'>FICHE DE RETOUR</h1>");

        // ==================== IDENTIFICATION ====================
        sb.append("<div class='section-titre'>Identification du dossier</div>");
        sb.append("<table class='info-table'>");

        sb.append("<tr>");
        sb.append("<td class='label'>Ministère / Institution</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(fichier.getEntite()))).append("</td>");
        sb.append("<td class='label'>Code de Demande</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(fichier.getCodeDemande()))).append("</td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Exercice budgétaire</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(fichier.getExerciceFiscal()))).append("</td>");
        sb.append("<td class='label'>Bénéficiaire / NIF</td>");
        sb.append("<td class='value'>");
        String benef = NullSafe.str(fichier.getNomBeneficiaire());
        String nif = NullSafe.str(fichier.getNifBeneficiaire());
        if (!benef.isEmpty()) {
            sb.append(echapper(benef));
            if (!nif.isEmpty()) sb.append(" / ").append(echapper(nif));
        } else if (!nif.isEmpty()) {
            sb.append(echapper(nif));
        }
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Code / Projet PIP</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(fichier.getProjetId())))
          .append(" / ").append(echapper(NullSafe.str(fichier.getLibelleProjet()))).append("</td>");
        sb.append("<td class='label'>Montant</td>");
        sb.append("<td class='value montant-cell'>");
        sb.append("HTG ").append(echapper(formatNombre(fichier.getMontant())));
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Code du Visa Préalable</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(fichier.getCodeVisa()))).append("</td>");
        sb.append("<td class='label'>Type Demande</td>");
        sb.append("<td class='value'>").append(echapper(NullSafe.str(fichier.getTypeDemande()))).append("</td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class='label'>Motif</td>");
        sb.append("<td class='value' colspan='3'>").append(echapper(NullSafe.str(fichier.getMotif()))).append("</td>");
        sb.append("</tr>");

        sb.append("</table>");

        // ==================== MOTIFS DE RETOUR ====================
        sb.append("<div class='section-titre'>Motifs de retour de la requête</div>");
        sb.append("<table class='motifs-table'>");
        sb.append("<thead>");
        sb.append("<tr>");
        sb.append("<th class='col-check'>Cocher</th>");
        sb.append("<th>Motif de retour</th>");
        sb.append("<th class='col-check'>Cocher</th>");
        sb.append("<th>Motif de retour</th>");
        sb.append("</tr>");
        sb.append("</thead><tbody>");

        List<MotifRetour> motifs = NullSafe.list(fichier.getMotifsRetour());
        if (motifs.isEmpty()) {
            motifs = new ArrayList<>();
            for (MotifsRetourDefinitions.MotifDef def : MotifsRetourDefinitions.TOUS_LES_MOTIFS) {
                motifs.add(new MotifRetour(def.code(), def.libelle()));
            }
        }

        int total = motifs.size();
        int moitie = (total + 1) / 2;

        for (int i = 0; i < moitie; i++) {
            MotifRetour gauche = motifs.get(i);
            MotifRetour droite = (i + moitie < total) ? motifs.get(i + moitie) : null;

            sb.append("<tr>");
            sb.append("<td class='center'>")
              .append(gauche != null && gauche.isCoche() ? "☑" : "☐")
              .append("</td>");
            sb.append("<td>")
              .append(gauche != null ? echapper(NullSafe.str(gauche.getLibelle())) : "")
              .append("</td>");
            sb.append("<td class='center'>")
              .append(droite != null && droite.isCoche() ? "☑" : "☐")
              .append("</td>");
            sb.append("<td>")
              .append(droite != null ? echapper(NullSafe.str(droite.getLibelle())) : "")
              .append("</td>");
            sb.append("</tr>");
        }

        sb.append("</tbody></table>");

        // ==================== REMARQUES ====================
        sb.append("<div class='remarques'>");
        sb.append("<div class='remarques-titre'>Remarques :</div>");
        sb.append("<div class='remarques-texte'>");
        String remarques = NullSafe.str(fichier.getRemarques());
        if (!remarques.isEmpty()) {
            sb.append(echapper(remarques));
        } else {
            sb.append("&nbsp;");
        }
        sb.append("</div></div>");

        // ==================== SIGNATURES ====================
        sb.append("<div class='signatures'>");
        sb.append("<div class='sig-box'>");
        sb.append("<div class='sig-titre'>Responsable Sectoriel</div>");
        String resp = NullSafe.str(fichier.getResponsableSectoriel());
        if (!resp.isEmpty()) {
            sb.append("<div class='sig-nom'>").append(echapper(resp)).append("</div>");
        }
        sb.append("<div class='sig-line'>Signature : _______________________________</div>");
        sb.append("</div>");
        sb.append("<div class='sig-box'>");
        sb.append("<div class='sig-titre'>Vu et approuvé par</div>");
        String vu = NullSafe.str(fichier.getVuEtApprouvePar());
        if (!vu.isEmpty()) {
            sb.append("<div class='sig-nom'>").append(echapper(vu)).append("</div>");
        }
        sb.append("<div class='sig-line'>Signature : _______________________________</div>");
        sb.append("</div>");
        sb.append("</div>");

        // ==================== PIED DE FICHE ====================
        sb.append("<div class='footer-fiche'>");
        sb.append("<span>Référence : Guide d'utilisation de la nomenclature</span>");
        sb.append("<span>").append(LocalDateTime.now(ZONE_HAITI).format(DATE_FORMAT)).append("</span>");
        sb.append("</div>");

        sb.append("</div>");
        sb.append("</div>");

        // ==================== FOOTER OFFICIEL ====================
        sb.append("<footer class='footer-officiel'>");
        sb.append(DocumentFooter.buildHTML(NullSafe.str(fichier.getCodeDemande())));
        sb.append("</footer>");

        // ==================== BOUTONS ====================
        sb.append("<div class='actions-bar no-print'>");
        sb.append("<button onclick='window.print()' class='btn-print'>🖨️ Imprimer</button>");
        sb.append("<button onclick='window.close()' class='btn-close'>✖ Fermer</button>");
        sb.append("</div>");

        sb.append("</body></html>");
        return sb.toString();
    }



public static String generateListe(List<FichierRetour> fichiers,
                                   String success, String error, String csrfToken,
                                   ThemeDefined theme) {
    return UIFicheRetourListe.generateListe(fichiers, success, error, csrfToken, theme);
}
public static String generateListe(List<FichierRetour> fichiers,
                                   String success, String error, String csrfToken,
                                   ThemeDefined theme, boolean canDelete) {
    return UIFicheRetourListe.generateListe(fichiers, success, error, csrfToken, theme, canDelete);
}
public static String generateFormulaire(FicheRetourFormContext ctx, ThemeDefined theme) {
    return UIFicheRetourFormulaire.generateFormulaire(ctx, theme);
}

    public static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String echapperJs(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\'' -> sb.append("\\'");
                case '"'  -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '<'  -> sb.append("\\u003C");
                case '>'  -> sb.append("\\u003E");
                case '&'  -> sb.append("\\u0026");
                case '\u2028' -> sb.append("\\u2028");
                case '\u2029' -> sb.append("\\u2029");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04X", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String urlEncode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public static String formatNombre(long n) {
        NumberFormat nf = NumberFormat.getInstance(Locale.FRENCH);
        nf.setGroupingUsed(true);
        nf.setMinimumFractionDigits(0);
        nf.setMaximumFractionDigits(0);
        return nf.format(n);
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
                line-height: 1.35;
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
                margin: 0 auto;
                width: 100%;
                background: var(--color-surface);
                padding: 20px 30px;
                box-shadow: 0 0 20px var(--color-shadow);
                border: 1px solid var(--color-border);
            }
            .titre-principal {
                text-align: center;
                font-size: 18px;
                font-weight: bold;
                text-transform: uppercase;
                margin: 10px 0 15px 0;
                letter-spacing: 0.5px;
                border-bottom: 2px solid var(--color-text-primary);
                padding-bottom: 8px;
                color: var(--color-text-primary);
            }
            .section-titre {
                background: var(--color-text-primary);
                color: var(--color-surface);
                text-align: center;
                font-weight: bold;
                padding: 6px;
                font-size: 12px;
                margin: 10px 0 5px 0;
                text-transform: uppercase;
                letter-spacing: 0.3px;
            }
            .info-table, .motifs-table {
                width: 100%;
                border-collapse: collapse;
                margin-bottom: 10px;
            }
            .info-table td, .motifs-table td, .motifs-table th {
                border: 1px solid var(--color-text-primary);
                padding: 5px 8px;
                font-size: 12px;
                vertical-align: middle;
                color: var(--color-text-primary);
            }
            .info-table .label {
                background: var(--color-surface-alt);
                font-weight: bold;
                width: 130px;
            }
            .info-table .value {
                font-size: 12px;
            }
            .info-table .montant-cell {
                text-align: right;
                font-weight: bold;
            }
            .motifs-table thead th {
                background: var(--color-surface-alt);
                text-align: center;
                font-weight: bold;
                text-transform: uppercase;
                font-size: 11px;
            }
            .motifs-table .col-check {
                width: 55px;
            }
            .motifs-table .center {
                text-align: center;
                font-size: 16px;
            }
            .remarques {
                border: 2px solid var(--color-text-primary);
                padding: 6px;
                min-height: 60px;
                margin-bottom: 10px;
                background: var(--color-warning-subtle);
            }
            .remarques-titre {
                font-weight: bold;
                margin-bottom: 4px;
                font-size: 12px;
                color: var(--color-text-primary);
            }
            .remarques-texte {
                font-family: 'Courier New', monospace;
                font-size: 12px;
                color: var(--color-text-primary);
                padding: 3px;
                min-height: 40px;
                white-space: pre-wrap;
            }
            .signatures {
                display: flex;
                gap: 15px;
                margin-top: 15px;
                margin-bottom: 10px;
            }
            .sig-box {
                flex: 1;
                border: 1px solid var(--color-text-primary);
                padding: 8px;
                min-height: 75px;
            }
            .sig-titre {
                font-weight: bold;
                text-align: center;
                background: var(--color-text-primary);
                color: var(--color-surface);
                padding: 4px;
                margin: -8px -8px 8px -8px;
                font-size: 11px;
                text-transform: uppercase;
            }
            .sig-nom {
                font-weight: bold;
                color: var(--color-primary);
                font-size: 12px;
                text-align: center;
                margin-bottom: 6px;
            }
            .sig-line {
                margin-top: 30px;
                font-size: 11px;
                color: var(--color-text-primary);
            }
            .footer-fiche {
                display: flex;
                justify-content: space-between;
                font-size: 10px;
                font-style: italic;
                color: var(--color-text-secondary);
                border-top: 1px solid var(--color-border);
                padding-top: 6px;
                margin-top: 10px;
            }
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
            .btn-print {
                background: var(--color-primary);
                color: var(--color-text-on-primary);
                box-shadow: 0 4px 12px color-mix(in srgb, var(--color-primary) 25%, transparent);
            }
            .btn-print:hover {
                background: var(--color-primary-hover);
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
                    margin: 6mm 8mm;
                }

                * {
                    -webkit-print-color-adjust: exact !important;
                    print-color-adjust: exact !important;
                    color-adjust: exact !important;
                }

                html, body {
                    width: 210mm !important;
                    height: auto !important;
                    margin: 0 !important;
                    padding: 0 !important;
                    background: #fff !important;
                    font-size: 10px !important;
                    line-height: 1.15 !important;
                }

                .page-container {
                    display: block !important;
                    padding: 0 !important;
                    margin: 0 !important;
                    width: 100% !important;
                }

                .header-wrapper {
                    margin: 0 0 3mm 0 !important;
                    padding: 0 !important;
                    box-shadow: none !important;
                }

                .fiche-container {
                    display: block !important;
                    padding: 0 !important;
                    margin: 0 !important;
                    box-shadow: none !important;
                    border: none !important;
                    max-width: 100% !important;
                    width: 100% !important;
                }

                .titre-principal {
                    font-size: 13px !important;
                    margin: 2mm 0 3mm 0 !important;
                    padding-bottom: 2px !important;
                    border-bottom: 1px solid #000 !important;
                }

                .section-titre {
                    font-size: 9px !important;
                    padding: 2px 4px !important;
                    margin: 3mm 0 1.5mm 0 !important;
                    background: #333 !important;
                    color: #fff !important;
                }

                .info-table,
                .motifs-table {
                    margin-bottom: 2mm !important;
                }

                .info-table td,
                .motifs-table td,
                .motifs-table th {
                    padding: 2mm 4px !important;
                    font-size: 8.5px !important;
                    border-color: #000 !important;
                }

                .motifs-table thead th {
                    font-size: 8px !important;
                    padding: 2px !important;
                    background: #e0e0e0 !important;
                }

                .motifs-table .center {
                    font-size: 11px !important;
                    padding: 0 !important;
                }

                .remarques {
                    padding: 4px 6px !important;
                    min-height: 18mm !important;
                    margin-bottom: 2mm !important;
                    border: 1px solid #000 !important;
                    background: #fffef8 !important;
                }
                .remarques-titre {
                    font-size: 8.5px !important;
                    margin-bottom: 1px !important;
                }
                .remarques-texte {
                    font-size: 8.5px !important;
                    min-height: 12mm !important;
                    padding: 1px !important;
                }

                .signatures {
                    display: flex !important;
                    margin-top: 2mm !important;
                    margin-bottom: 2mm !important;
                    gap: 6mm !important;
                }
                .sig-box {
                    flex: 1 !important;
                    padding: 4px !important;
                    min-height: 22mm !important;
                }
                .sig-titre {
                    font-size: 8px !important;
                    padding: 2px !important;
                    margin: -4px -4px 3px -4px !important;
                    background: #333 !important;
                    color: #fff !important;
                }
                .sig-nom {
                    font-size: 8.5px !important;
                    margin-bottom: 2px !important;
                    color: #0056B3 !important;
                }
                .sig-line {
                    margin-top: 8mm !important;
                    font-size: 7.5px !important;
                }

                .footer-fiche {
                    font-size: 7.5px !important;
                    padding-top: 2px !important;
                    margin-top: 2mm !important;
                    border-top: 0.5px solid #999 !important;
                }

                .footer-officiel,
                .actions-bar,
                .no-print,
                a[href*="ngrok"] {
                    display: none !important;
                }

                .info-table,
                .motifs-table,
                .signatures,
                .remarques,
                tr {
                    page-break-inside: avoid !important;
                }
            }
            """);

        return sb.toString();
    }
}