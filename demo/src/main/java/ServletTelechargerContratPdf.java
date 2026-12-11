import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@WebServlet("/telecharger-contrat-pdf")
public class ServletTelechargerContratPdf extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final ContratManager contratManager = new ContratManager();
    private final ContratData contratData = new ContratData();
    private final UserData userData = new UserData();

    private void log(String traceId, String message) {
        getServletContext().log("[PDF-CONTRAT][" + traceId + "] " + message);
    }

    private void log(String traceId, String message, Throwable e) {
        getServletContext().log("[PDF-CONTRAT][" + traceId + "] " + message, e);
    }

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        String traceId = UUID.randomUUID().toString().substring(0, 8);
        String reference = request.getParameter("reference");

        log(traceId, "========== DÉBUT PDF ==========");
        log(traceId, "Référence : " + reference);

        try {
            // ---------- Sécurité ----------
            HttpSession session = request.getSession(false);
            if (session == null) {
                log(traceId, "Session absente.");
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Session expirée");
                return;
            }

            User currentUser = (User) session.getAttribute("currentUser");
            Acces currentAcces = (Acces) session.getAttribute("currentAcces");

            if (currentUser == null || currentAcces == null) {
                log(traceId, "Utilisateur/permissions absents.");
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Accès refusé");
                return;
            }

            if (!currentAcces.hasRead("contrat")) {
                log(traceId, "Permission lecture refusée.");
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            if (reference == null || reference.trim().isEmpty()) {
                log(traceId, "Référence manquante.");
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Référence manquante");
                return;
            }
            reference = reference.trim();

            // ---------- Données ----------
            Contrat contrat = contratManager.trouverParReference(reference);
            if (contrat == null) {
                log(traceId, "Contrat introuvable.");
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Contrat introuvable");
                return;
            }

            User technicien = userData.findByEmail(currentUser.getEmail());
            if (technicien == null) technicien = currentUser;

            List<Object[]> supports = contratData.chargerSupports(reference);
            if (supports == null) supports = Collections.emptyList();

            List<ContratTranche> tranches = contrat.getTranches();
            if (tranches == null || tranches.isEmpty()) {
                tranches = contratData.chargerTranches(reference);
            }
            if (tranches == null) tranches = Collections.emptyList();

            // ---------- Validations + pourcentage d'exécution ----------
            Map<Integer, Boolean> validees = new HashMap<>();
            double pctExecution = 0.0;

            try (Connection conn = DatabaseConnection.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "SELECT numero_tranche, validee, pourcentage "
                       + "FROM tranches_contrat WHERE reference_contrat = ?")) {
                ps.setString(1, reference);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        validees.put(rs.getInt("numero_tranche"), rs.getBoolean("validee"));
                        if (rs.getBoolean("validee")) {
                            pctExecution += rs.getDouble("pourcentage");
                        }
                    }
                }
            } catch (SQLException e) {
                log(traceId, "Erreur SQL chargement validations tranches", e);
            }

            log(traceId, "Génération XHTML.");

            // URL absolue pour le logo (le serveur Jetty tourne déjà)
            int port = request.getLocalPort();
            String ctx = request.getContextPath();

            String xhtml = ContratDocumentRenderer.render(
                    contrat, supports, tranches, validees, pctExecution,
                    technicien, ctx, port, true);

            // ---------- Génération PDF en mémoire ----------
            log(traceId, "Génération PDF.");

            ByteArrayOutputStream buffer = new ByteArrayOutputStream(65536);
            try {
                PdfGenerator.generer(xhtml, buffer, null);
            } catch (Exception e) {
                log(traceId, "Échec génération PDF", e);
                response.reset();
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Génération PDF impossible");
                return;
            }

            byte[] pdf = buffer.toByteArray();
            log(traceId, "PDF généré : " + pdf.length + " octets");

            if (pdf.length == 0) {
                log(traceId, "PDF vide.");
                response.reset();
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "PDF vide");
                return;
            }

            // ---------- Réponse : tout est prêt AVANT d'écrire ----------
            String nomFichier = "Contrat_"
                    + reference.replaceAll("[^A-Za-z0-9_-]", "_") + ".pdf";

            response.reset();
            response.setContentType("application/pdf");
            response.setContentLength(pdf.length);   // ← indispensable pour ngrok
            response.setHeader("Content-Disposition",
                    "attachment; filename=\"" + nomFichier + "\"");
            response.setHeader("Cache-Control",
                    "no-store, no-cache, must-revalidate");
            response.setHeader("Pragma", "no-cache");
            response.setHeader("X-Content-Type-Options", "nosniff");

            try (OutputStream out = response.getOutputStream()) {
                out.write(pdf);
                out.flush();
            }

            log(traceId, "========== FIN PDF OK ==========");

        } catch (IOException e) {
            // Connexion coupée par le client : ce n'est pas une erreur fatale.
            log(traceId, "Connexion interrompue par le client : " + e.getMessage());
        } catch (Exception e) {
            log(traceId, "ERREUR PDF", e);
            if (!response.isCommitted()) {
                response.reset();
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Génération PDF impossible");
            }
        }
    }
}