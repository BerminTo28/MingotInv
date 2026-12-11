import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@WebServlet("/contrat-imprimer")
public class UIFormulairePrecisContrat extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final int LOT_MAX = 200;

    private final ContratManager contratManager = new ContratManager();
    private final ContratData contratData = new ContratData();
    private final UserData userData = new UserData();


    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User user = (User) session.getAttribute("currentUser");
        Acces acces = (Acces) session.getAttribute("currentAcces");
        if (!accesAutorise(user, acces)) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        String action = request.getParameter("action");
        String reference = UIContratHtml.safeStr(request.getParameter("reference")).trim();

        if (action == null || reference.isEmpty()) {
            UIFormulairePrecisContratListe.afficherListe(request, response, contratManager);
            return;
        }

        Contrat contrat = trouverContrat(reference);
        if (contrat == null) {
            response.sendRedirect(request.getContextPath()
                    + "/contrat-imprimer?error=Contrat+introuvable");
            return;
        }

        String html = genererHtml(contrat, user, request,
                "pdf".equals(action));

        switch (action) {
            case "pdf" -> UIFormulairePrecisContratImprimer.envoyerPdf(
                    request, response, getServletContext(), html,
                    "Contrat_" + UIFormulairePrecisContratImprimer.nomFichier(reference) + ".pdf");
            case "imprimer" -> UIFormulairePrecisContratImprimer.envoyerApercu(
                    request, response, html, true, List.of(reference));
            default -> UIFormulairePrecisContratImprimer.envoyerApercu(
                    request, response, html, false, List.of(reference));
        }
    }


    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User user = (User) session.getAttribute("currentUser");
        Acces acces = (Acces) session.getAttribute("currentAcces");
        if (!accesAutorise(user, acces)) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        String action = request.getParameter("action");
        String[] refs = request.getParameterValues("reference");

        // ---------- PDF unitaire ----------
        if ("pdf-unitaire".equals(action)) {
            String reference = (refs != null && refs.length > 0 && refs[0] != null)
                    ? refs[0].trim() : "";
            if (reference.isEmpty()) {
                response.sendRedirect(request.getContextPath()
                        + "/contrat-imprimer?error=Aucun+contrat+selectionne");
                return;
            }
            Contrat contrat = trouverContrat(reference);
            if (contrat == null) {
                response.sendRedirect(request.getContextPath()
                        + "/contrat-imprimer?error=Contrat+introuvable");
                return;
            }
            String html = genererHtml(contrat, user, request, true);
            UIFormulairePrecisContratImprimer.envoyerPdf(
                    request, response, getServletContext(), html,
                    "Contrat_" + UIFormulairePrecisContratImprimer.nomFichier(reference) + ".pdf");
            return;
        }

        // ---------- Lots ----------
        if (refs == null || refs.length == 0
                || !("imprimer-lot".equals(action) || "pdf-lot".equals(action))) {
            response.sendRedirect(request.getContextPath()
                    + "/contrat-imprimer?error=Aucun+contrat+selectionne");
            return;
        }

        Map<String, Contrat> index = new LinkedHashMap<>();
        List<Contrat> tous = contratManager.trouverTous();
        if (tous != null) {
            for (Contrat c : tous) {
                if (c != null && c.getReferenceContrat() != null) {
                    index.put(c.getReferenceContrat(), c);
                }
            }
        }

        boolean pdf = "pdf-lot".equals(action);

        List<String> pages = new ArrayList<>();
        List<String> refsOk = new ArrayList<>();
        for (String r : refs) {
            if (pages.size() >= LOT_MAX) break;
            Contrat c = index.get(r == null ? "" : r.trim());
            if (c == null) continue;
            pages.add(genererHtml(c, user, request, pdf));
            refsOk.add(c.getReferenceContrat());
        }

        if (pages.isEmpty()) {
            response.sendRedirect(request.getContextPath()
                    + "/contrat-imprimer?error=Contrats+introuvables");
            return;
        }

        String html = UIFormulairePrecisContratImprimer.combiner(pages);

        if (pdf) {
            UIFormulairePrecisContratImprimer.envoyerPdf(
                    request, response, getServletContext(), html,
                    "Contrats_" + pages.size() + ".pdf");
        } else {
            UIFormulairePrecisContratImprimer.envoyerApercu(
                    request, response, html, true, refsOk);
        }
    }

    private String genererHtml(Contrat contrat, User utilisateur,
                               HttpServletRequest request, boolean pourPdf) {

        String reference = contrat.getReferenceContrat();

        User technicien = userData.findByEmail(utilisateur.getEmail());
        if (technicien == null) technicien = utilisateur;

        List<Object[]> supports = contratData.chargerSupports(reference);
        if (supports == null) supports = new ArrayList<>();

        List<ContratTranche> tranches = contrat.getTranches();
        if (tranches == null || tranches.isEmpty()) {
            tranches = contratData.chargerTranches(reference);
        }
        if (tranches == null) tranches = new ArrayList<>();

        Map<Integer, Boolean> validees = new HashMap<>();
        double pct = 0.0;
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT numero_tranche, validee, pourcentage "
                   + "FROM tranches_contrat WHERE reference_contrat = ?")) {
            ps.setString(1, reference);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    boolean v = rs.getBoolean("validee");
                    validees.put(rs.getInt("numero_tranche"), v);
                    if (v) pct += rs.getDouble("pourcentage");
                }
            }
        } catch (SQLException e) {
            getServletContext().log("Erreur SQL validations tranches", e);
        }

        return ContratDocumentRenderer.render(
                contrat, supports, tranches, validees, pct,
                technicien, request.getContextPath(), request.getLocalPort(), pourPdf);
    }

    private Contrat trouverContrat(String reference) {
        Contrat c = contratManager.trouverParReference(reference);
        if (c != null) return c;

        List<Contrat> tous = contratManager.trouverTous();
        if (tous == null) return null;
        for (Contrat x : tous) {
            if (x != null && reference.equals(x.getReferenceContrat())) return x;
        }
        return null;
    }

    private boolean accesAutorise(User user, Acces acces) {
        return user != null
                && acces != null
                && acces.isAccesConnexion()
                && acces.hasRead("contrat");
    }
}