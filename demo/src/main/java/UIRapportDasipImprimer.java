import java.util.List;

public final class UIRapportDasipImprimer {

    private UIRapportDasipImprimer() {
    }

    public static String render(RapportDasip rapport, String contextPath, String returnUrl) {
        String reference = rapport.getId() == null
                ? "" : "DASIP-" + rapport.getId();
        String header = DocumentHeader.buildHTML(reference)
                .replace("/resources/logo_centre.png",
                        contextPath + "/resources/logo_centre.png");
        String footer = DocumentFooter.buildHTML(reference);

        StringBuilder html = new StringBuilder(16000);
        html.append("<!DOCTYPE html><html lang=\"fr\"><head>")
                .append("<meta charset=\"UTF-8\">")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
                .append("<meta name=\"robots\" content=\"noindex, nofollow\">")
                .append("<title>Rapport DASIP - ")
                .append(escapeHtml(rapport.getExercice()))
                .append("</title><style>")
                .append("""
                        *{box-sizing:border-box}
                        html,body{margin:0;padding:0;background:#f3f5f7;color:#212529;
                          font-family:'Segoe UI',Arial,sans-serif}
                        .toolbar{display:flex;justify-content:center;gap:10px;padding:18px}
                        .toolbar a,.toolbar button{border:0;border-radius:6px;padding:10px 18px;
                          color:#fff;background:#0056B3;text-decoration:none;
                          font:600 14px 'Segoe UI',Arial,sans-serif;
                          cursor:pointer}
                        .toolbar a{background:#606b75}
                        .document{max-width:210mm;margin:0 auto 30px;padding:18mm 17mm;
                          background:#fff;box-shadow:0 2px 12px #0002}
                        .report-header{margin-bottom:24px}
                        .report-title{text-align:center;margin:0 0 8px;color:#0056B3;
                          font-size:20px;text-transform:uppercase}
                        .report-subtitle{text-align:center;margin:0 0 28px;color:#505A64;font-size:14px}
                        .report-section{margin:0 0 24px;break-inside:auto}
                        .report-section h2{color:#0056B3;border-bottom:1px solid #cbd5e0;
                          padding-bottom:6px;font-size:16px;break-after:avoid}
                        .report-paragraph{margin:12px 0;line-height:1.6;white-space:pre-wrap;
                          orphans:3;widows:3}
                        .paragraph-subtitle{display:block;margin-bottom:4px;font-weight:700}
                        .report-footer{margin-top:36px}
                        @page{size:A4;margin:20mm 16mm 25mm}
                        @media print{
                          html,body{background:#fff}
                          .toolbar{display:none!important}
                          .document{max-width:none;margin:0;padding:0;box-shadow:none}
                          .report-header{position:fixed;top:0;left:0;right:0;margin:0}
                          .report-content{padding-top:125px;padding-bottom:24px}
                          .report-footer{position:fixed;bottom:0;left:0;right:0;margin:0}
                          .report-footer>div{margin-top:0!important}
                          .report-section{break-inside:auto}
                          .report-paragraph{break-inside:avoid}
                        }
                        """)
                .append("</style></head><body>")
                .append("<nav class=\"toolbar\" aria-label=\"Actions d'impression\">")
                .append("<a href=\"").append(escapeHtml(returnUrl)).append("\">Retour aux rapports</a>")
                .append("<button type=\"button\" onclick=\"window.print()\">Imprimer</button>")
                .append("</nav><article class=\"document\">")
                .append("<div class=\"report-header\">").append(header).append("</div>")
                .append("<main class=\"report-content\"><h1 class=\"report-title\">Rapport d'activités DASIP</h1>")
                .append("<p class=\"report-subtitle\">Exercice fiscal : ")
                .append(escapeHtml(rapport.getExercice()));
        if (rapport.getPeriode() != null && !rapport.getPeriode().isBlank()) {
            html.append(" — Période : ").append(escapeHtml(rapport.getPeriode()));
        }
        html.append("</p>");

        for (SectionRapport section : rapport.getSections()) {
            html.append("<section class=\"report-section\"><h2>")
                    .append(escapeHtml(section.getTitre()))
                    .append("</h2>");
            List<ParagrapheEditable> paragraphes = section.getParagraphes();
            for (ParagrapheEditable paragraphe : paragraphes) {
                String sousTitre = paragraphe.getSousTitre();
                String contenu = paragraphe.rendreContenu();
                if ((sousTitre == null || sousTitre.isBlank())
                        && (contenu == null || contenu.isBlank())) {
                    continue;
                }
                html.append("<p class=\"report-paragraph\">");
                if (sousTitre != null && !sousTitre.isBlank()) {
                    html.append("<span class=\"paragraph-subtitle\">")
                            .append(escapeHtml(sousTitre))
                            .append("</span>");
                }
                if (contenu != null && !contenu.isBlank()) {
                    html.append(escapeHtml(contenu));
                }
                html.append("</p>");
            }
            html.append("</section>");
        }

        html.append("</main><footer class=\"report-footer\">")
                .append(footer)
                .append("</footer></article></body></html>");
        return html.toString();
    }

    public static String renderError(String message, String returnUrl) {
        return "<!DOCTYPE html><html lang=\"fr\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"robots\" content=\"noindex, nofollow\"><title>Rapport introuvable</title>"
                + "<style>body{font-family:Arial,sans-serif;margin:3rem;color:#212529}"
                + "a{color:#0056B3}</style></head><body><h1>Rapport introuvable</h1><p>"
                + escapeHtml(message) + "</p><a href=\"" + escapeHtml(returnUrl)
                + "\">Retour aux rapports</a></body></html>";
    }

    private static String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
