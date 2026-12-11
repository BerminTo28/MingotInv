import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


public final class UIFormulairePrecisContratImprimer {

    /** Route de ContratServlet (voir JettyServerConfig). */
    public static final String URL_CONTRAT_SERVLET = "/contrat-document";

    /** Page de retour / de redirection en cas d'erreur (gestion des contrats). */
    public static final String URL_RETOUR = "/ui-contrats";

    private UIFormulairePrecisContratImprimer() {}

    // =========================================================
    // LIENS VERS ContratServlet
    // =========================================================

    public static String lienImpression(String ctx, String reference) {
        return ctx + URL_CONTRAT_SERVLET + "?action=imprimer&reference=" + encoder(reference);
    }

    public static String lienApercu(String ctx, String reference) {
        return ctx + URL_CONTRAT_SERVLET + "?action=apercu&reference=" + encoder(reference);
    }

    public static String lienPdf(String ctx, String reference) {
        return ctx + URL_CONTRAT_SERVLET + "?action=pdf&reference=" + encoder(reference);
    }

    // =========================================================
    // APERÇU / IMPRESSION PAR LOT
    // =========================================================

    public static void envoyerApercu(HttpServletRequest request,
                                     HttpServletResponse response,
                                     String html,
                                     boolean autoPrint,
                                     List<String> refs) throws IOException {

        String ctx = request.getContextPath();

        // IMPORTANT : aucune règle @page ici et aucun style qui modifie .document-sheet.
        // Celle de ContratDocumentRenderer (@page margin:0, feuille A4 de 290 mm)
        // doit rester seule : sinon le navigateur ajoute des marges, imprime
        // date/heure, adresse et numéro de page, et le contrat passe sur 2 pages.
        String css =
                ".toolbar{max-width:210mm;margin:0 auto 12px;display:flex;gap:10px;"
              + "justify-content:flex-end;font-family:'Segoe UI',Arial,sans-serif;}"
              + ".toolbar a,.toolbar button{padding:9px 20px;border:none;border-radius:10px;font-weight:600;"
              + "font-size:13px;cursor:pointer;text-decoration:none;color:#fff;font-family:inherit;}"
              + ".b-print{background:#0a1637;}.b-pdf{background:#b4141e;}.b-back{background:#6c757d;}"
              + ".lot-page{page-break-after:always;margin-bottom:24px;}"
              + ".lot-page:last-child{page-break-after:auto;}"
              + "@media print{"
              + ".toolbar{display:none!important;}"
              + "html,body{margin:0!important;padding:0!important;background:#fff!important;}"
              + ".lot-page{margin:0!important;}"
              + "}";

        StringBuilder tb = new StringBuilder("<div class='toolbar'>");
        tb.append("<a class='b-back' href='").append(ctx).append(URL_RETOUR).append("'>&larr; Retour</a>");
        if (refs != null && refs.size() == 1) {
            tb.append("<a class='b-pdf' download href='")
              .append(lienPdf(ctx, refs.get(0)).replace("&", "&amp;"))
              .append("'>Télécharger le PDF</a>");
        }
        tb.append("<button class='b-print' type='button' onclick='window.print()'>Imprimer</button>");
        tb.append("</div>");

        String script = autoPrint
                ? "<script>window.addEventListener('load',function(){setTimeout(function(){window.print();},400);});</script>"
                : "";

        html = html.replace("</style>", css + "</style>")
                   .replace("<body>", "<body>" + tb)
                   .replace("</body>", script + "</body>");

        response.setContentType("text/html;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        try (PrintWriter out = response.getWriter()) {
            out.print(html);
        }
    }

    // =========================================================
    // PDF (lot) — généré en mémoire, envoyé avec Content-Length
    // =========================================================

    public static void envoyerPdf(HttpServletRequest request,
                                  HttpServletResponse response,
                                  ServletContext servletContext,
                                  String html,
                                  String nom) throws IOException {

        String ctx = request.getContextPath();
        String baseUrl = PdfGenerator.resoudreBaseUrl(servletContext);
        byte[] pdf;

        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(65536);
            PdfGenerator.generer(html, buffer, baseUrl);
            pdf = buffer.toByteArray();
        } catch (Throwable e) {
            servletContext.log("Erreur de génération du PDF", e);
            if (!response.isCommitted()) {
                response.reset();
                response.sendRedirect(ctx + URL_RETOUR + "?error=Erreur+generation+PDF");
            }
            return;
        }

        if (pdf.length == 0) {
            if (!response.isCommitted()) {
                response.reset();
                response.sendRedirect(ctx + URL_RETOUR + "?error=PDF+vide");
            }
            return;
        }

        String nomAscii = nom.replaceAll("[^\\x20-\\x7E]", "_");
        String nomEncode = URLEncoder.encode(nom, StandardCharsets.UTF_8).replace("+", "%20");

        response.reset();
        response.setContentType("application/pdf");
        response.setContentLength(pdf.length);
        response.setHeader("Content-Disposition",
                "attachment; filename=\"" + nomAscii + "\"; filename*=UTF-8''" + nomEncode);
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");

        try (OutputStream out = response.getOutputStream()) {
            out.write(pdf);
            out.flush();
        } catch (IOException e) {
            servletContext.log("Connexion interrompue par le client : " + e.getMessage());
        }
    }

    // =========================================================
    // LOT : un contrat par page
    // =========================================================

    public static String combiner(List<String> documents) {
        if (documents == null || documents.isEmpty()) return "";
        String premier = documents.get(0);
        int debutCorps = premier.indexOf("<body>") + "<body>".length();

        StringBuilder sb = new StringBuilder(documents.size() * 12000);
        sb.append(premier, 0, debutCorps);

        for (String doc : documents) {
            int d = doc.indexOf("<body>");
            int f = doc.lastIndexOf("</body>");
            if (d < 0 || f < 0) continue;
            sb.append("<div class='lot-page'>")
              .append(doc, d + "<body>".length(), f)
              .append("</div>");
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    public static String nomFichier(String ref) {
        return ref.replaceAll("[^\\w.-]", "_");
    }

    private static String encoder(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }
}