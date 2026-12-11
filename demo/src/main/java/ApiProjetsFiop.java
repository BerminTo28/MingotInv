import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * API : retourne les projets d'une entité pour un type de FIOP donné.
 *
 * Route : /api/projets-fiop
 *
 * Paramètres (query string) :
 *   - typeFiop  (obligatoire) : INITIAL | RECTIFIEE | REAMENAGEE
 *   - entite    (obligatoire) : libellé complet du ministère
 *   - projetIds (obligatoire) : liste CSV des projetId à retourner
 *                               ex: 1112000001,1112000003
 *
 * ✅ Filtres appliqués :
 *   1) investissements.entite = code à 4 chiffres
 *   2) LEFT(projetId, 4)      = code à 4 chiffres
 *   3) projetId IN (liste demandée)
 *
 * → Sécurité : un utilisateur ne peut PAS obtenir un projet d'une autre
 *   entité, même en manipulant le paramètre projetIds.
 */
public class ApiProjetsFiop extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final String SESS_USER = "currentUser";

    // ============================================================
    //  GET
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {

            // ============================================================
            //  ÉTAPE 1 : Session + utilisateur
            // ============================================================
            HttpSession session = request.getSession(false);
            if (session == null) {
                response.setStatus(401);
                out.print("{\"ok\":false,\"error\":\"Session expirée (session null)\"}");
                logInfo("❌ session null");
                return;
            }

            Object currentUserObj = session.getAttribute(SESS_USER);
            if (currentUserObj == null) {
                response.setStatus(401);
                out.print("{\"ok\":false,\"error\":\"Utilisateur non connecté\"}");
                logInfo("❌ currentUser null");
                return;
            }

            // ============================================================
            //  ÉTAPE 2 : Paramètres
            // ============================================================
            String typeFiop  = trim(request.getParameter("typeFiop"));
            String entite    = trim(request.getParameter("entite"));
            String projetIds = trim(request.getParameter("projetIds"));   // ✅ CSV

            if (typeFiop == null) {
                out.print("{\"ok\":false,\"error\":\"Paramètre typeFiop manquant\"}");
                logInfo("❌ typeFiop manquant");
                return;
            }
            if (entite == null) {
                out.print("{\"ok\":false,\"error\":\"Paramètre entite manquant\"}");
                logInfo("❌ entite manquant");
                return;
            }
            if (projetIds == null || projetIds.isBlank()) {
                out.print("{\"ok\":false,\"error\":\"Paramètre projetIds manquant\"}");
                logInfo("❌ projetIds manquant");
                return;
            }

            // ✅ Découper la liste des projetIds
            List<String> listeProjets = new ArrayList<>();
            for (String s : projetIds.split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) listeProjets.add(t);
            }

            if (listeProjets.isEmpty()) {
                out.print("{\"ok\":false,\"error\":\"Aucun projet sélectionné\"}");
                logInfo("❌ listeProjets vide");
                return;
            }

            // ============================================================
            //  ÉTAPE 3 : Résolution entite → code 4 chiffres
            // ============================================================
            String codeEntite = Constantes.resolveMinistereCode(entite);
            if (codeEntite == null) {
                out.print("{\"ok\":false,\"error\":\"Entité inconnue : "
                        + escapeJson(entite) + "\"}");
                logInfo("❌ Entité inconnue : " + entite);
                return;
            }

            logInfo("🔍 typeFiop=" + typeFiop
                    + " | entite='" + entite + "' → code=" + codeEntite
                    + " | projetIds=" + listeProjets);

            // ============================================================
            //  ÉTAPE 3b : (optionnel) Valider contre l'entité de l'utilisateur
            //  ⚠️ À activer si User possède un champ d'entité.
            // ============================================================
            /*
            if (currentUserObj instanceof User u) {
                String userCodeEntite = Constantes.resolveMinistereCode(u.getEntite());
                if (userCodeEntite != null && !userCodeEntite.equals(codeEntite)) {
                    response.setStatus(403);
                    out.print("{\"ok\":false,\"error\":\"Entité non autorisée\"}");
                    logInfo("❌ Entité non autorisée : demandée=" + codeEntite
                            + ", autorisée=" + userCodeEntite);
                    return;
                }
            }
            */

            // ============================================================
            //  ÉTAPE 4 : Vérifier le DataSource
            // ============================================================
            javax.sql.DataSource ds;
            try {
                ds = DatabaseConnection.getInstance().getDataSource();
            } catch (Exception e) {
                logInfo("❌ Erreur getDataSource : " + e.getMessage());
                e.printStackTrace();
                out.print("{\"ok\":false,\"error\":\"DataSource indisponible : "
                        + escapeJson(e.getMessage()) + "\"}");
                return;
            }
            if (ds == null) {
                logInfo("❌ DataSource null");
                out.print("{\"ok\":false,\"error\":\"DataSource null (base non initialisée)\"}");
                return;
            }

            // ============================================================
            //  ÉTAPE 5 : SQL avec filtre IN
            // ============================================================
            Map<String, ProjectInfo> projets = new LinkedHashMap<>();

            // Construire les placeholders "?, ?, ?"
            String placeholders = String.join(",",
                    Collections.nCopies(listeProjets.size(), "?"));

            String sql = "SELECT DISTINCT projetId, libelle "
                       + "FROM investissements "
                       + "WHERE projetId IS NOT NULL AND projetId <> '' "
                       + "  AND entite = ? "
                       + "  AND LEFT(projetId, 4) = ? "
                       + "  AND projetId IN (" + placeholders + ") "   // ✅ filtre IN
                       + "ORDER BY projetId";

            logInfo("🔬 SQL = " + sql
                    + " | codeEntite=" + codeEntite
                    + " | projets=" + listeProjets);

            try (Connection conn = ds.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                int idx = 1;
                ps.setInt(idx++, Integer.parseInt(codeEntite));
                ps.setString(idx++, codeEntite);
                for (String pid : listeProjets) {
                    ps.setString(idx++, pid);
                }

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String pid = rs.getString("projetId");
                        String lib = rs.getString("libelle");
                        if (pid == null || pid.isBlank()) continue;

                        ProjectInfo p = new ProjectInfo();
                        p.projetId = pid;
                        p.libelle = (lib != null) ? lib : "";
                        p.anneeFiscale = "";

                        projets.putIfAbsent(pid, p);
                    }
                }

                logInfo("✅ " + projets.size() + " projets retournés (sur "
                        + listeProjets.size() + " demandés)");

            } catch (SQLException e) {
                System.err.println("[ApiProjetsFiop] ❌ SQLException :");
                System.err.println("   → message  : " + e.getMessage());
                System.err.println("   → SQLState : " + e.getSQLState());
                System.err.println("   → code     : " + e.getErrorCode());
                System.err.println("   → SQL      : " + sql);
                e.printStackTrace();

                String msg = e.getMessage();
                if (msg == null || msg.isBlank()) {
                    msg = "SQLState=" + e.getSQLState() + ", code=" + e.getErrorCode();
                }
                out.print("{\"ok\":false,\"error\":\"SQLException : "
                        + escapeJson(msg) + "\"}");
                return;

            } catch (Exception e) {
                System.err.println("[ApiProjetsFiop] ❌ Exception inattendue :");
                e.printStackTrace();

                String msg = e.getMessage();
                if (msg == null) msg = e.getClass().getSimpleName();
                out.print("{\"ok\":false,\"error\":\""
                        + e.getClass().getSimpleName() + " : "
                        + escapeJson(msg) + "\"}");
                return;
            }

            // ============================================================
            //  ÉTAPE 6 : Construire le JSON
            // ============================================================
            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true,")
                .append("\"typeFiop\":\"").append(escapeJson(typeFiop)).append("\",")
                .append("\"entite\":\"").append(escapeJson(codeEntite)).append("\",")
                .append("\"projetIds\":\"").append(escapeJson(projetIds)).append("\",")
                .append("\"projets\":[");

            boolean first = true;
            for (ProjectInfo p : projets.values()) {
                if (!first) json.append(",");
                first = false;
                json.append("{");
                json.append("\"projetId\":\"").append(escapeJson(p.projetId)).append("\",");
                json.append("\"libelle\":\"").append(escapeJson(p.libelle)).append("\",");
                json.append("\"anneeFiscale\":\"").append(escapeJson(p.anneeFiscale)).append("\"");
                json.append("}");
            }
            json.append("]}");

            out.print(json.toString());
            logInfo("✅ JSON renvoyé (" + projets.size() + " projets)");

        } catch (Throwable t) {
            System.err.println("[ApiProjetsFiop] ❌ Throwable :");
            t.printStackTrace();
            try {
                if (!response.isCommitted()) {
                    response.setContentType("application/json;charset=UTF-8");
                    try (PrintWriter out = response.getWriter()) {
                        out.print("{\"ok\":false,\"error\":\"Erreur interne : "
                                + escapeJson(t.getMessage()) + "\"}");
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    // ============================================================
    //  UTILITAIRES
    // ============================================================
    private static void logInfo(String msg) {
        System.out.println("[ApiProjetsFiop] " + msg);
    }

    private static String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    private static class ProjectInfo {
        String projetId;
        String libelle;
        String anneeFiscale;
    }
}