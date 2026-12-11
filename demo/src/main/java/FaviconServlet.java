import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class FaviconServlet extends HttpServlet {

    private static byte[] cache;

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        byte[] data = charger();
        if (data == null) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String etag = "\"" + Integer.toHexString(Arrays.hashCode(data)) + "\"";
        if (etag.equals(req.getHeader("If-None-Match"))) {
            resp.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
            return;
        }

        resp.setContentType("image/png");
        resp.setContentLength(data.length);
        resp.setHeader("ETag", etag);
        resp.setHeader("Cache-Control", "public, max-age=86400");
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cross-Origin-Resource-Policy", "same-origin");
        resp.getOutputStream().write(data);
    }

    private static synchronized byte[] charger() throws IOException {
        if (cache != null) return cache;
        ClassLoader cl = FaviconServlet.class.getClassLoader();
        String[] candidats = { "resources/logo_centre.png", "logo_centre.png" };
        for (String chemin : candidats) {
            try (InputStream in = cl.getResourceAsStream(chemin)) {
                if (in != null) {
                    cache = in.readAllBytes();
                    return cache;
                }
            }
        }
        return null;
    }
}