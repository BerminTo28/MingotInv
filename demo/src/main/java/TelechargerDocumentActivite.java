import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/telecharger-document-activite")
public class TelechargerDocumentActivite extends HttpServlet {

    private static final Logger LOGGER =
            Logger.getLogger(TelechargerDocumentActivite.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("currentUser");
        Acces acces = session == null ? null : (Acces) session.getAttribute("currentAcces");

        if (user == null || acces == null
                || !acces.isAccesConnexion() || !acces.hasRead("rapports")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        int id;
        try {
            id = Integer.parseInt(request.getParameter("id"));
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String doc;
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            RapportActivites r = new RapportActivitesData(conn).trouverParId(id);
            doc = r == null ? null : r.getDocumentActivite();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Téléchargement : erreur base", e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }

        Path fichier = StockageDocuments.resoudre(doc);
        if (fichier == null || !Files.isRegularFile(fichier)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        response.setContentType("application/octet-stream");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Disposition",
                StockageDocuments.contentDisposition(StockageDocuments.nomAffiche(doc)));
        response.setContentLengthLong(Files.size(fichier));

        try (OutputStream out = response.getOutputStream()) {
            Files.copy(fichier, out);
        }
    }
}