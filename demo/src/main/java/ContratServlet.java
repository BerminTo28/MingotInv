import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@WebServlet("/contrat-document")
public class ContratServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final ContratManager contratManager = new ContratManager();
    private final ContratData contratData = new ContratData();
    private final UserData userData = new UserData();

    private void log(String traceId, String message) {
        getServletContext().log("[CONTRAT-SERVLET][" + traceId + "] " + message);
    }

    private void log(String traceId, String message, Throwable erreur) {
        getServletContext().log("[CONTRAT-SERVLET][" + traceId + "] " + message, erreur);
    }

    // =========================================================
    // GET
    // =========================================================

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String traceId = UUID.randomUUID().toString().substring(0, 8);
        String contextPath = request.getContextPath();
        String action = request.getParameter("action");
        String reference = request.getParameter("reference");

        if (action == null || action.isBlank()) action = "imprimer";

        log(traceId, "DÉBUT action=" + action + " référence=" + reference);

        try {
            // ---------- Sécurité ----------
            HttpSession session = request.getSession(false);
            if (session == null) {
                UrlUtils.redirectWithError(response, request, "/login", "Session expirée");
                return;
            }

            User currentUser = (User) session.getAttribute("currentUser");
            Acces currentAcces = (Acces) session.getAttribute("currentAcces");

            if (currentUser == null || currentAcces == null) {
                UrlUtils.redirectWithError(response, request, "/login", "Accès refusé");
                return;
            }
            if (!currentAcces.hasRead("contrat")) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            if (reference == null || reference.trim().isEmpty()) {
                UrlUtils.redirectWithError(response, request, "/ui-contrats", "Référence manquante");
                return;
            }
            reference = reference.trim();

            // ---------- Données ----------
            Contrat contrat = contratManager.trouverParReference(reference);
            if (contrat == null) {
                UrlUtils.redirectWithError(response, request, "/ui-contrats", "Contrat introuvable");
                return;
            }

            User technicien = userData.findByEmail(currentUser.getEmail());
            if (technicien == null) technicien = currentUser;

            List<Object[]> supports = contratData.chargerSupports(reference);
            if (supports == null) supports = Collections.emptyList();

            List<ContratTranche> tranches = contrat.getTranches();
            if (tranches == null || tranches.isEmpty()) {
                tranches = contratData.chargerTranches(reference);
                contrat.setTranches(tranches);
            }
            if (tranches == null) tranches = Collections.emptyList();

            Map<Integer, Boolean> validees = new HashMap<>();
            double pourcentageExecution = chargerValidations(reference, validees, traceId);

            // ---------- Sorties ----------
            boolean pdf = "pdf".equals(action);

            String html = ContratDocumentRenderer.render(
                    contrat, supports, tranches, validees, pourcentageExecution,
                    technicien, contextPath, request.getLocalPort(), pdf);

            if (pdf) {
                envoyerPdf(response, html,
                        "Contrat_" + reference.replaceAll("[^A-Za-z0-9_-]", "_") + ".pdf", traceId);
            } else {
                envoyerHtml(response, html, contextPath, !"apercu".equals(action), reference);
            }

            log(traceId, "FIN");

        } catch (Exception e) {
            log(traceId, "ERREUR INATTENDUE", e);

            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");

                try (PrintWriter out = response.getWriter()) {
                    out.println("<!DOCTYPE html>");
                    out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\">");
                    out.println("<title>Erreur</title></head><body>");
                    out.println("<h2>Impossible de générer le document.</h2>");
                    out.println("<p>Une erreur technique est survenue.</p>");
                    out.println("<p>Diagnostic : " + traceId + "</p>");
                    out.println("</body></html>");
                }
            }
        }
    }

    // =========================================================
    // DONNÉES
    // =========================================================

    /** Remplit la map des tranches validées et retourne le pourcentage d'exécution. */
    private double chargerValidations(String reference, Map<Integer, Boolean> validees, String traceId) {
        double pourcentage = 0.0;
        String sql = "SELECT numero_tranche, validee, pourcentage "
                   + "FROM tranches_contrat WHERE reference_contrat = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, reference);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    boolean validee = rs.getBoolean("validee");
                    validees.put(rs.getInt("numero_tranche"), validee);
                    if (validee) pourcentage += rs.getDouble("pourcentage");
                }
            }
        } catch (SQLException e) {
            log(traceId, "Erreur SQL chargement validations tranches", e);
        }
        return pourcentage;
    }

    // =========================================================
    // SORTIE HTML (impression / aperçu)
    // =========================================================

    private void envoyerHtml(HttpServletResponse response, String html, String contextPath,
                             boolean autoPrint, String reference) throws IOException {

        html = html.replace("</style>", cssBarreOutils() + "</style>")
                   .replace("<body>", "<body>" + barreOutils(contextPath, reference))
                   .replace("</body>", scriptImpression(contextPath, autoPrint) + "</body>");

        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("text/html;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Expires", "0");
        response.setHeader("X-Content-Type-Options", "nosniff");

        try (PrintWriter out = response.getWriter()) {
            out.print(html);
            out.flush();
        }
    }

    // =========================================================
    // SORTIE PDF (généré en mémoire, envoyé avec Content-Length)
    // =========================================================

    private void envoyerPdf(HttpServletResponse response, String html, String nom, String traceId)
            throws IOException {

        byte[] pdf;
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream(65536);
            PdfGenerator.generer(html, buffer, null);
            pdf = buffer.toByteArray();
        } catch (Throwable e) {
            log(traceId, "Échec génération PDF", e);
            response.reset();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Génération PDF impossible");
            return;
        }

        if (pdf.length == 0) {
            response.reset();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "PDF vide");
            return;
        }

        response.reset();
        response.setContentType("application/pdf");
        response.setContentLength(pdf.length);
        response.setHeader("Content-Disposition", "attachment; filename=\"" + nom + "\"");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("X-Content-Type-Options", "nosniff");

        try (OutputStream out = response.getOutputStream()) {
            out.write(pdf);
            out.flush();
        } catch (IOException e) {
            log(traceId, "Connexion interrompue par le client : " + e.getMessage());
        }
    }

    // =========================================================
    // BARRE D'OUTILS (écran uniquement) + SCRIPT
    // =========================================================

    private static String cssBarreOutils() {
        // Aucune règle @page ici : celle du renderer (margin:0) doit rester seule.
        return ".print-actions{max-width:210mm;margin:0 auto 12px;display:flex;gap:10px;"
             + "justify-content:flex-end;align-items:center;"
             + "font-family:'Segoe UI',Arial,sans-serif;}"
             + ".print-actions .btn{padding:10px 20px;border:0;border-radius:8px;cursor:pointer;"
             + "font-weight:600;font-size:13px;font-family:inherit;text-decoration:none;"
             + "display:inline-block;}"
             + ".print-actions .btn-primary{background:#0a1637;color:#fff;}"
             + ".print-actions .btn-pdf{background:#b4141e;color:#fff;}"
             + ".print-actions .btn-secondary{background:#6c757d;color:#fff;}"
             + ".print-actions .hint{color:#6c757d;font-size:11px;max-width:320px;"
             + "text-align:right;line-height:1.3;}"
             + "@media print{"
             + ".print-actions{display:none!important;}"
             + "html,body{margin:0!important;padding:0!important;background:#fff!important;}"
             + "}";
    }

    private static String barreOutils(String contextPath, String reference) {
        String refEnc = URLEncoder.encode(reference, StandardCharsets.UTF_8);
        return "<div class=\"print-actions\">"
             + "<span class=\"hint\">Si la boîte d'impression ne s'ouvre pas, "
             + "cliquez sur « Imprimer » ou appuyez sur Ctrl+P. "
             + "Dans les options, décochez « En-têtes et pieds de page ».</span>"
             + "<a class=\"btn btn-pdf\" download href=\"" + contextPath
             + "/contrat-document?action=pdf&amp;reference=" + refEnc + "\">PDF</a>"
             + "<button type=\"button\" id=\"btn-imprimer\" class=\"btn btn-primary\">Imprimer</button>"
             + "<button type=\"button\" id=\"btn-fermer\" class=\"btn btn-secondary\">Fermer</button>"
             + "</div>";
    }

    private static String scriptImpression(String contextPath, boolean autoPrint) {
        return "<script>(function(){"
             + "var derniere=0;"
             + "function imprimer(){"
             + "var t=Date.now();if(t-derniere<800)return;derniere=t;"
             + "try{window.focus();window.print();}catch(e){console.error(e);}"
             + "}"
             + "document.addEventListener('DOMContentLoaded',function(){"
             + "var b=document.getElementById('btn-imprimer');"
             + "if(b)b.addEventListener('click',function(e){e.preventDefault();imprimer();});"
             + "var f=document.getElementById('btn-fermer');"
             + "if(f)f.addEventListener('click',function(){"
             + "if(window.opener&&!window.opener.closed){window.close();}"
             + "else{window.location.href='" + jsString(contextPath + "/ui-contrats") + "';}"
             + "});"
             + "});"
             + (autoPrint
                ? "window.addEventListener('load',function(){setTimeout(imprimer,600);});"
                : "")
             + "})();</script>";
    }

    private static String jsString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\x3C")
                .replace(">", "\\x3E")
                .replace("&", "\\x26");
    }
}