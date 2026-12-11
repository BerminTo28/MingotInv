import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@WebServlet("/api-montant-alloue")
public class ApiMontantAlloue extends HttpServlet {

    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");

        String projetId  = trim(request.getParameter("projetId"));
        String alineaIdS = trim(request.getParameter("alineaId"));
        String exercice  = trim(request.getParameter("exercice"));

        try (PrintWriter out = response.getWriter()) {

            if (projetId == null || exercice == null) {
                out.println("{\"ok\":false,\"montant\":0,\"message\":\"Paramètres manquants\"}");
                return;
            }

            // ============================================================
            //  CAS 1 : pas d'alinéa → on cherche juste le libellé/bailleur du projet
            // ============================================================
            if (alineaIdS == null) {
                String libelle = null, bailleur = null;

                // 1) Table `projets`
                String sqlProjets = "SELECT MAX(activite) AS libelle, "
                                  + "MAX(bailleurId) AS bailleur "
                                  + "FROM projets "
                                  + "WHERE projetId = ? AND exerciceFiscal = ?";
                try (Connection conn = DatabaseConnection.getInstance()
                                            .getDataSource().getConnection();
                     PreparedStatement ps = conn.prepareStatement(sqlProjets)) {
                    ps.setString(1, projetId);
                    ps.setString(2, exercice);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            libelle = rs.getString("libelle");
                            bailleur = rs.getString("bailleur");
                        }
                    }
                } catch (SQLException ignored) {}

                // 2) Fallback : `investissements` (si rien trouvé dans projets)
                if (libelle == null) {
                    String sqlInvest = "SELECT MAX(libelle) AS libelle, "
                                     + "MAX(bailleur) AS bailleur "
                                     + "FROM investissements "
                                     + "WHERE projetId = ? AND exerciceFiscal = ?";
                    try (Connection conn = DatabaseConnection.getInstance()
                                                .getDataSource().getConnection();
                         PreparedStatement ps = conn.prepareStatement(sqlInvest)) {
                        ps.setString(1, projetId);
                        ps.setString(2, exercice);
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                libelle = rs.getString("libelle");
                                bailleur = rs.getString("bailleur");
                            }
                        }
                    } catch (SQLException ignored) {}
                }

                if (libelle != null) {
                    out.println("{\"ok\":true,\"montant\":0"
                            + ",\"libelle\":" + json(libelle)
                            + ",\"bailleur\":" + json(bailleur) + "}");
                } else {
                    out.println("{\"ok\":false,\"montant\":0,\"message\":\"Projet introuvable\"}");
                }
                return;
            }

            // ============================================================
            //  CAS 2 : projet + alinéa → on cherche le montant alloué
            // ============================================================

            // 2.1) Table `projets`
            String sqlProjets = "SELECT montantAlloue, activite AS libelle, "
                              + "bailleurId AS bailleur "
                              + "FROM projets "
                              + "WHERE projetId = ? AND alinea = ? AND exerciceFiscal = ? "
                              + "LIMIT 1";
            try (Connection conn = DatabaseConnection.getInstance()
                                        .getDataSource().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sqlProjets)) {
                ps.setString(1, projetId);
                ps.setString(2, alineaIdS);
                ps.setString(3, exercice);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        long montant = rs.getLong("montantAlloue");
                        String libelle = rs.getString("libelle");
                        String bailleur = rs.getString("bailleur");
                        out.println("{\"ok\":true,\"montant\":" + montant
                                + ",\"libelle\":" + json(libelle)
                                + ",\"bailleur\":" + json(bailleur) + "}");
                        return;
                    }
                }
            } catch (SQLException ignored) {}

            // 2.2) Fallback : `investissements`
            Integer alineaInt;
            try {
                alineaInt = Integer.parseInt(alineaIdS);
            } catch (NumberFormatException e) {
                out.println("{\"ok\":false,\"montant\":0,\"message\":\"Alinéa invalide\"}");
                return;
            }

            String sqlInvest = "SELECT ttAllocations, libelle, bailleur "
                             + "FROM investissements "
                             + "WHERE projetId = ? AND alineaId = ? AND exerciceFiscal = ? "
                             + "LIMIT 1";
            try (Connection conn = DatabaseConnection.getInstance()
                                        .getDataSource().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sqlInvest)) {
                ps.setString(1, projetId);
                ps.setInt(2, alineaInt);
                ps.setString(3, exercice);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        long montant = rs.getLong("ttAllocations");
                        String libelle = rs.getString("libelle");
                        String bailleur = rs.getString("bailleur");
                        out.println("{\"ok\":true,\"montant\":" + montant
                                + ",\"libelle\":" + json(libelle)
                                + ",\"bailleur\":" + json(bailleur) + "}");
                    } else {
                        out.println("{\"ok\":false,\"montant\":0,\"message\":\"Alinéa introuvable\"}");
                    }
                }
            } catch (SQLException e) {
                out.println("{\"ok\":false,\"montant\":0,\"message\":\"Erreur SQL\"}");
            }
        }
    }

    // ============================================================
    //  HELPERS
    // ============================================================
    private static String trim(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static String json(String s) {
        if (s == null) return "null";
        return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}