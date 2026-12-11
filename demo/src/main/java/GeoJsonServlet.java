import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet(name = "GeoJsonServlet", urlPatterns = {"/geojson/*"})
public class GeoJsonServlet extends HttpServlet {
    
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {
        
        String pathInfo = request.getPathInfo();
        if (pathInfo == null || pathInfo.equals("/")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        
        // Extraire le nom du fichier
        String filename = pathInfo.substring(1);
        
        // Sécurité : empêcher les attaques path traversal
        if (filename.contains("..") || filename.contains("/") || filename.contains("\\")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        
        // Déterminer le chemin complet dans le classpath
        String resourcePath = "/" + filename;
        
        // Essayer de charger depuis le classpath
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) {
                // Essayer depuis le contexte web
                try (InputStream is2 = getServletContext().getResourceAsStream("/" + filename)) {
                    if (is2 == null) {
                        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                        response.setContentType("text/html;charset=UTF-8");
                        PrintWriter out = response.getWriter();
                        out.println("<html><body>");
                        out.println("<h2>Fichier non trouvé</h2>");
                        out.println("<p>Le fichier <strong>" + filename + "</strong> n'a pas été trouvé.</p>");
                        out.println("<p>Chemins recherchés :</p>");
                        out.println("<ul>");
                        out.println("<li>Classpath: " + resourcePath + "</li>");
                        out.println("<li>Webapp: /" + filename + "</li>");
                        out.println("</ul>");
                        out.println("</body></html>");
                        return;
                    }
                    // Copier depuis le contexte web
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    byte[] buffer = new byte[4096];
                    int bytesRead;
                    while ((bytesRead = is2.read(buffer)) != -1) {
                        response.getOutputStream().write(buffer, 0, bytesRead);
                    }
                    response.getOutputStream().flush();
                    return;
                }
            }
            
            // Copier depuis le classpath
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = is.read(buffer)) != -1) {
                response.getOutputStream().write(buffer, 0, bytesRead);
            }
            response.getOutputStream().flush();
            System.out.println("✅ GeoJSON servi depuis le classpath: " + resourcePath);
            
        } catch (IOException e) {
            System.err.println("❌ Erreur lors du service du GeoJSON: " + e.getMessage());
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}