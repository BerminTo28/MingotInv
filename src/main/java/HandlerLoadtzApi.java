import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


class HandlerLoadtzApi {

    private static final Logger LOGGER = Logger.getLogger(HandlerLoadtzApi.class.getName());

    private final LoadtzData      dao;
    private final AssignationData assignationDao;
    private final UserData        userDao;

    HandlerLoadtzApi(LoadtzData dao,
                     AssignationData assignationDao,
                     UserData userDao) {
        this.dao = dao;
        this.assignationDao = assignationDao;
        this.userDao = userDao;
    }


    void handleApiProjetsPip(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        prepareJson(response);

        try (PrintWriter out = response.getWriter()) {
            HttpSession session = request.getSession(false);
            if (session == null || session.getAttribute(HandlerLoadtz.SESS_USER) == null) {
                response.setStatus(401);
                out.print("{\"ok\":false,\"error\":\"Non authentifié\"}");
                return;
            }

            String entite = HandlerLoadtz.trimOrNull(request.getParameter("entite"));
            if (entite == null) {
                out.print("{\"ok\":false,\"error\":\"Paramètre entite manquant\"}");
                return;
            }

            String codeEntite = Constantes.resolveMinistereCode(entite);
            if (codeEntite == null) {
                out.print("{\"ok\":false,\"error\":\"Entité inconnue : "
                        + HandlerLoadtz.escapeJson(entite) + "\"}");
                return;
            }

            javax.sql.DataSource ds;
            try { ds = DatabaseConnection.getInstance().getDataSource(); }
            catch (Exception e) {
                out.print("{\"ok\":false,\"error\":\"DataSource indisponible\"}");
                return;
            }

            Integer entiteInt = HandlerLoadtz.tryParseInt(codeEntite);
            if (entiteInt == null) {
                out.print("{\"ok\":false,\"error\":\"Code entité invalide\"}");
                return;
            }

            Map<String, String[]> projets = new LinkedHashMap<>();
            Map<String, String>   exercices = new LinkedHashMap<>();

            String sql = "SELECT DISTINCT projetId, libelle, exerciceFiscal "
                       + "FROM investissements "
                       + "WHERE projetId IS NOT NULL AND projetId <> '' "
                       + "  AND entite = ? "
                       + "  AND LEFT(projetId, 4) = ? "
                       + "ORDER BY projetId";

            try (Connection conn = ds.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, entiteInt);
                ps.setString(2, codeEntite);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String pid = rs.getString("projetId");
                        if (pid == null || pid.isBlank()) continue;
                        projets.putIfAbsent(pid, new String[]{
                                rs.getString("libelle") != null ? rs.getString("libelle") : "", ""
                        });
                        String exerc = rs.getString("exerciceFiscal");
                        if (exerc != null && !exerc.isBlank()) exercices.putIfAbsent(pid, exerc);
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "❌ [PIP] Erreur SQL", e);
                String msg = e.getMessage() != null ? e.getMessage()
                        : "SQLState=" + e.getSQLState();
                out.print("{\"ok\":false,\"error\":\"Erreur SQL : "
                        + HandlerLoadtz.escapeJson(msg) + "\"}");
                return;
            }

            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true,")
                .append("\"entite\":\"").append(HandlerLoadtz.escapeJson(codeEntite)).append("\",")
                .append("\"projets\":[");

            boolean first = true;
            for (Map.Entry<String, String[]> e : projets.entrySet()) {
                if (!first) json.append(",");
                first = false;
                String pid = e.getKey();
                String[] info = e.getValue();
                String ex = exercices.getOrDefault(pid, "");
                json.append("{")
                    .append("\"projetId\":\"").append(HandlerLoadtz.escapeJson(pid)).append("\",")
                    .append("\"libelle\":\"").append(HandlerLoadtz.escapeJson(info[0])).append("\",")
                    .append("\"anneeFiscale\":\"").append(HandlerLoadtz.escapeJson(ex)).append("\"")
                    .append("}");
            }
            json.append("]}");
            out.print(json.toString());
        }
    }


    void handleApiProjetsFiop(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        prepareJson(response);

        try (PrintWriter out = response.getWriter()) {
            HttpSession session = request.getSession(false);
            if (session == null || session.getAttribute(HandlerLoadtz.SESS_USER) == null) {
                response.setStatus(401);
                out.print("{\"ok\":false,\"error\":\"Non authentifié\"}");
                return;
            }

            String typeFiop  = HandlerLoadtz.trimOrNull(request.getParameter("typeFiop"));
            String entite    = HandlerLoadtz.trimOrNull(request.getParameter("entite"));
            String projetIds = HandlerLoadtz.trimOrNull(request.getParameter("projetIds"));

            if (typeFiop == null || entite == null || projetIds == null || projetIds.isBlank()) {
                out.print("{\"ok\":false,\"error\":\"Paramètres manquants\"}");
                return;
            }

            List<String> listeProjets = new ArrayList<>();
            for (String s : projetIds.split(",")) {
                String t = s.trim();
                if (!t.isEmpty()) listeProjets.add(t);
            }
            if (listeProjets.isEmpty()) {
                out.print("{\"ok\":false,\"error\":\"Aucun projet sélectionné\"}");
                return;
            }

            String codeEntite = Constantes.resolveMinistereCode(entite);
            if (codeEntite == null) {
                out.print("{\"ok\":false,\"error\":\"Entité inconnue : "
                        + HandlerLoadtz.escapeJson(entite) + "\"}");
                return;
            }

            Integer entiteInt = HandlerLoadtz.tryParseInt(codeEntite);
            if (entiteInt == null) {
                out.print("{\"ok\":false,\"error\":\"Code entité invalide\"}");
                return;
            }

            javax.sql.DataSource ds;
            try { ds = DatabaseConnection.getInstance().getDataSource(); }
            catch (Exception e) {
                out.print("{\"ok\":false,\"error\":\"DataSource indisponible\"}");
                return;
            }

            Map<String, String[]> projets = new LinkedHashMap<>();
            String placeholders = String.join(",", Collections.nCopies(listeProjets.size(), "?"));

            String sql = "SELECT DISTINCT projetId, libelle "
                       + "FROM investissements "
                       + "WHERE projetId IS NOT NULL AND projetId <> '' "
                       + "  AND entite = ? AND LEFT(projetId, 4) = ? "
                       + "  AND projetId IN (" + placeholders + ") "
                       + "ORDER BY projetId";

            try (Connection conn = ds.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                int idx = 1;
                ps.setInt(idx++, entiteInt);
                ps.setString(idx++, codeEntite);
                for (String pid : listeProjets) ps.setString(idx++, pid);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String pid = rs.getString("projetId");
                        if (pid == null || pid.isBlank()) continue;
                        projets.putIfAbsent(pid, new String[]{
                                rs.getString("libelle") != null ? rs.getString("libelle") : ""
                        });
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "❌ [FIOP] Erreur SQL", e);
                String msg = e.getMessage() != null ? e.getMessage()
                        : "SQLState=" + e.getSQLState();
                out.print("{\"ok\":false,\"error\":\"Erreur SQL : "
                        + HandlerLoadtz.escapeJson(msg) + "\"}");
                return;
            }

            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true,")
                .append("\"typeFiop\":\"").append(HandlerLoadtz.escapeJson(typeFiop)).append("\",")
                .append("\"entite\":\"").append(HandlerLoadtz.escapeJson(codeEntite)).append("\",")
                .append("\"projetIds\":\"").append(HandlerLoadtz.escapeJson(projetIds)).append("\",")
                .append("\"projets\":[");

            boolean first = true;
            for (Map.Entry<String, String[]> e : projets.entrySet()) {
                if (!first) json.append(",");
                first = false;
                json.append("{")
                    .append("\"projetId\":\"").append(HandlerLoadtz.escapeJson(e.getKey())).append("\",")
                    .append("\"libelle\":\"").append(HandlerLoadtz.escapeJson(e.getValue()[0])).append("\"")
                    .append("}");
            }
            json.append("]}");
            out.print(json.toString());
        }
    }

    void handleApiUtilisateurs(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        prepareJson(response);

        try (PrintWriter out = response.getWriter()) {
            HttpSession session = request.getSession(false);
            if (session == null || session.getAttribute(HandlerLoadtz.SESS_USER) == null) {
                response.setStatus(401);
                out.print("{\"ok\":false,\"error\":\"Non authentifié\"}");
                return;
            }

            String q       = HandlerLoadtz.trimOrNull(request.getParameter("q"));
            String role    = HandlerLoadtz.trimOrNull(request.getParameter("role"));
            String exclude = HandlerLoadtz.trimOrNull(request.getParameter("exclude"));
            int limite = 20;
            try {
                String l = request.getParameter("limite");
                if (l != null && !l.isBlank()) {
                    limite = Math.min(50, Math.max(1, Integer.parseInt(l.trim())));
                }
            } catch (NumberFormatException ignored) {}

            List<User> users;
            if (q != null) users = userDao.search(q, limite);
            else if (role != null) users = userDao.findByRole(role);
            else users = userDao.findAllOrdered();
            if (users.size() > limite) users = users.subList(0, limite);

            StringBuilder json = new StringBuilder();
            json.append("{\"ok\":true,\"utilisateurs\":[");
            boolean first = true;
            for (User u : users) {
                if (exclude != null && exclude.equalsIgnoreCase(u.getEmail())) continue;
                if (!first) json.append(",");
                first = false;
                String nomComplet = (HandlerLoadtz.safeStr(u.getPrenom()) + " "
                        + HandlerLoadtz.safeStr(u.getNom())).trim();
                json.append("{")
                    .append("\"email\":\"").append(HandlerLoadtz.escapeJson(u.getEmail())).append("\",")
                    .append("\"nom\":\"").append(HandlerLoadtz.escapeJson(nomComplet)).append("\",")
                    .append("\"poste\":\"").append(HandlerLoadtz.escapeJson(HandlerLoadtz.safeStr(u.getPoste()))).append("\",")
                    .append("\"role\":\"").append(HandlerLoadtz.escapeJson(HandlerLoadtz.safeStr(u.getRole()))).append("\"")
                    .append("}");
            }
            json.append("]}");
            out.print(json.toString());
        }
    }

    void handleAssigner(HttpServletRequest request, HttpServletResponse response,
                        String userEmail)
            throws SQLException, IOException {

        Long loadtzId = HandlerLoadtz.parseLong(request.getParameter("loadtzId"));
        String emailDest = HandlerLoadtz.trimOrNull(request.getParameter("emailDestinataire"));
        String message   = HandlerLoadtz.trimOrNull(request.getParameter("message"));
        String priorite  = HandlerLoadtz.trimOrNull(request.getParameter("priorite"));
        String echStr    = HandlerLoadtz.trimOrNull(request.getParameter("dateEcheance"));

        if (loadtzId == null) {
            HandlerLoadtz.redirectListError(request, response, "ID du document manquant.");
            return;
        }
        if (emailDest == null) {
            HandlerLoadtz.redirectViewError(request, response, loadtzId,
                    "Veuillez sélectionner un destinataire.");
            return;
        }
        if (emailDest.equalsIgnoreCase(userEmail)) {
            HandlerLoadtz.redirectViewError(request, response, loadtzId,
                    "Vous ne pouvez pas vous auto-assigner un document.");
            return;
        }

        User dest = userDao.findByEmail(emailDest);
        if (dest == null) {
            HandlerLoadtz.redirectViewError(request, response, loadtzId,
                    "Destinataire introuvable : " + emailDest);
            return;
        }

        Loadtz l = dao.findById(loadtzId);
        if (l == null) {
            HandlerLoadtz.redirectListError(request, response, "Document introuvable.");
            return;
        }

        Date echeance = null;
        if (echStr != null && !echStr.isBlank()) {
            try {
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd");
                sdf.setLenient(false);
                echeance = sdf.parse(echStr);
            } catch (java.text.ParseException e) {
                LOGGER.warning(() -> "Date d'échéance invalide : " + echStr);
            }
        }

        AssignationLoadtz a = new AssignationLoadtz();
        a.setLoadtzId(loadtzId);
        a.setAssigneA(emailDest);
        a.setAssignePar(userEmail);
        a.setMessage(message);
        a.setPriorite(priorite != null ? priorite : "NORMALE");
        a.setStatut("NOUVELLE");
        a.setDateEcheance(echeance);

        Long idAssign = assignationDao.insert(a);

        if (idAssign != null) {
            String nomDest = (HandlerLoadtz.safeStr(dest.getPrenom()) + " "
                    + HandlerLoadtz.safeStr(dest.getNom())).trim();
            LOGGER.info(() -> "✅ Assignation créée id=" + idAssign
                    + " loadtz=" + loadtzId + " → " + emailDest);
            Flash.success(request, "Document assigné à "
                    + (nomDest.isBlank() ? emailDest : nomDest) + ".");
            response.sendRedirect(request.getContextPath()
                    + "/admin/loadtz/view/" + loadtzId);
        } else {
            HandlerLoadtz.redirectViewError(request, response, loadtzId,
                    "Erreur lors de l'assignation du document.");
        }
    }

  void handleStatutAssignation(HttpServletRequest request, HttpServletResponse response,
                             String userEmail)
        throws SQLException, IOException {

    Long idAssign  = HandlerLoadtz.parseLong(request.getParameter("id"));
    String statut  = HandlerLoadtz.trimOrNull(request.getParameter("statut"));
    String comment = HandlerLoadtz.trimOrNull(request.getParameter("commentaire"));

    if (idAssign == null || statut == null) {
        response.sendError(400, "Paramètres manquants");
        return;
    }

    boolean ok = assignationDao.marquerStatut(idAssign, statut, comment, userEmail);
    if (ok) {
        response.setStatus(204);
    } else {
        response.sendError(403, "Modification non autorisée ou assignation introuvable");
    }
}

    void handleMarquerLu(HttpServletRequest request, HttpServletResponse response,
                         String userEmail)
            throws SQLException, IOException {

        Long idAssign = HandlerLoadtz.parseLong(request.getParameter("id"));
        if (idAssign == null) { response.sendError(400, "ID manquant"); return; }

        boolean ok = assignationDao.marquerLu(idAssign, userEmail);
        response.setStatus(ok ? 204 : 403);
    }


  void handleDesassigner(HttpServletRequest request, HttpServletResponse response,
                       String userEmail)
        throws SQLException, IOException {

    Long idAssign = HandlerLoadtz.parseLong(request.getParameter("id"));
    if (idAssign == null) {
        response.sendError(400, "Identifiant d'assignation manquant.");
        return;
    }

    boolean ok = assignationDao.desactiver(idAssign, userEmail);
    if (ok) {
        response.setStatus(204);
    } else {
        response.sendError(403, "Désassignation non autorisée.");
    }
}

    private static void prepareJson(HttpServletResponse response) {
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }
}