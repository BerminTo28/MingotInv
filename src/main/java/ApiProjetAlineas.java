import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/api/projet-alineas")
public class ApiProjetAlineas extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String MODULE     = "projets";

    private final ProjetData projetData = new ProjetData();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(SESS_USER) == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.getWriter().write("{\"error\":\"non connecté\"}");
            return;
        }

        Object accesObj = session.getAttribute(SESS_ACCES);
        if (accesObj instanceof Acces acces
                && (!acces.isAccesConnexion() || !acces.hasRead(MODULE))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.getWriter().write("{\"error\":\"accès refusé\"}");
            return;
        }

        String projetId = trim(request.getParameter("projetId"));
        String exercice = trim(request.getParameter("exercice"));

        if (projetId == null || exercice == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"error\":\"paramètres manquants\"}");
            return;
        }

        List<ProjetAlinea> lignes = projetData.listerAlineas(projetId, exercice);

        try (PrintWriter out = response.getWriter()) {
            out.print("{\"projetId\":\"" + escJson(projetId) + "\",");
            out.print("\"exercice\":\"" + escJson(exercice) + "\",");
            out.print("\"alineas\":[");
            for (int i = 0; i < lignes.size(); i++) {
                ProjetAlinea a = lignes.get(i);
                if (i > 0) out.print(",");
                out.print("{");
                out.print("\"id\":" + a.getId() + ",");
                out.print("\"alinea\":\"" + escJson(a.getAlinea()) + "\",");
                out.print("\"raisonProjet\":\"" + escJson(a.getRaisonProjet()) + "\",");
                out.print("\"activite\":\"" + escJson(a.getActivite()) + "\",");
                out.print("\"montantAlloue\":" + a.getMontantAlloue() + ",");
                out.print("\"montantEngage\":" + a.getMontantEngage() + ",");
                out.print("\"montantAutorise\":" + a.getMontantAutorise() + ",");
                out.print("\"montantDecaisse\":" + a.getMontantDecaisse());
                out.print("}");
            }
            out.print("]}");
        }
    }

    private String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String escJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '"'  -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}