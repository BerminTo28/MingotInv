import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-investissements")
public class UIInvestissements extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER =
            Logger.getLogger(UIInvestissements.class.getName());

    private static final String MODULE     = "investissements";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";

    private final InvestissementData projetData = new InvestissementData();

  @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UIInvestissements.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                response.sendRedirect(request.getContextPath()
                        + "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);
            if (currentUser == null || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                response.sendRedirect(request.getContextPath()
                        + "/?error=" + encode("Accès refusé"));
                return;
            }

            boolean canCreate = currentAcces.hasCreate(MODULE);
            boolean canModify = currentAcces.hasModify(MODULE);
            boolean canDelete = currentAcces.hasDelete(MODULE);

            // ---------- Filtres ----------
            String exerciceFilter = trimOrEmpty(request.getParameter("exercice"));
            String pouvoirFilter  = trimOrEmpty(request.getParameter("pouvoir"));
            String secteurFilter  = trimOrEmpty(request.getParameter("secteur"));
            String entiteFilter   = trimOrEmpty(request.getParameter("entite"));
            String bailleurFilter = trimOrEmpty(request.getParameter("bailleur"));
            String activiteFilter = trimOrEmpty(request.getParameter("activite"));

            List<String> exercices = projetData.findDistinctExercices();

            // Filtrage base sur exercice, pouvoir, secteur, entité
            List<Investissement> projetsFiltresBase = projetData.findByCriteres(
                    exerciceFilter.isEmpty() ? null : exerciceFilter,
                    pouvoirFilter.isEmpty()  ? null : pouvoirFilter,
                    secteurFilter.isEmpty()  ? null : secteurFilter,
                    entiteFilter.isEmpty()   ? null : entiteFilter,
                    null
            );

            // Options Bailleur : issues des lignes des projets correspondant aux filtres de base
            TreeSet<String> bailleursSet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Investissement p : projetsFiltresBase) {
                if (p == null || p.getBailleursMontants() == null) continue;
                for (BailleurMontant bm : p.getBailleursMontants()) {
                    if (bm == null) continue;
                    String sigle = bm.getSigleBailleur();
                    if (sigle != null && !sigle.isBlank()) {
                        bailleursSet.add(sigle.trim());
                    }
                }
            }
            List<String> bailleursDisponibles = new ArrayList<>(bailleursSet);

            // Si le bailleur sélectionné n'existe plus dans le périmètre courant, on le réinitialise
            if (!bailleurFilter.isEmpty()) {
                final String rechercheBailleur = bailleurFilter;
                if (bailleursDisponibles.stream().noneMatch(b -> b.equalsIgnoreCase(rechercheBailleur))) {
                    bailleurFilter = "";
                    activiteFilter = "";
                }
            }

            final String bailleurActif = bailleurFilter;

            // Options Activité : issues des lignes correspondant aux filtres de base + bailleur actif
            TreeSet<String> activitesSet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Investissement p : projetsFiltresBase) {
                if (p == null || p.getBailleursMontants() == null) continue;
                for (BailleurMontant bm : p.getBailleursMontants()) {
                    if (!UIInvestissementsRenderer.ligneCorrespond(bm, bailleurActif, null)) {
                        continue;
                    }
                    String act = bm.getActivite();
                    if (act != null && !act.isBlank()) {
                        activitesSet.add(act.trim());
                    }
                }
            }
            List<String> activitesDisponibles = new ArrayList<>(activitesSet);

            // Si l'activité sélectionnée n'existe plus dans le périmètre courant, on la réinitialise
            if (!activiteFilter.isEmpty()) {
                final String rechercheActivite = activiteFilter;
                if (activitesDisponibles.stream().noneMatch(a -> a.equalsIgnoreCase(rechercheActivite))) {
                    activiteFilter = "";
                }
            }

            final String activiteActive = activiteFilter;

            // Construction d'une ligne par bailleur (un projet peut générer plusieurs lignes)
            List<UIInvestissementsRenderer.LigneBailleurView> lignes = new ArrayList<>();
            for (Investissement p : projetsFiltresBase) {
                if (p == null) continue;
                List<BailleurMontant> listeBm = p.getBailleursMontants();
                if (listeBm == null || listeBm.isEmpty()) continue;

                for (BailleurMontant bm : listeBm) {
                    if (bm == null) continue;
                    if (!UIInvestissementsRenderer.ligneCorrespond(bm, bailleurActif, activiteActive)) {
                        continue;
                    }
                    UIInvestissementsRenderer.LigneBailleurView ligne =
                            new UIInvestissementsRenderer.LigneBailleurView();
                    ligne.projet = p;
                    ligne.bailleurMontant = bm;
                    lignes.add(ligne);
                }
            }

            String success = trimOrNull(request.getParameter("success"));
            String error   = trimOrNull(request.getParameter("error"));

            ThemeDefined theme = resolveTheme(currentUser);

            // ---------- Délégation au renderer ----------
            UIInvestissementsRenderer.PageData data =
                    new UIInvestissementsRenderer.PageData();
            data.contextPath          = request.getContextPath();
            data.currentUser          = currentUser;
            data.canCreate            = canCreate;
            data.canModify            = canModify;
            data.canDelete            = canDelete;
            data.exerciceFilter       = exerciceFilter;
            data.pouvoirFilter        = pouvoirFilter;
            data.secteurFilter        = secteurFilter;
            data.entiteFilter         = entiteFilter;
            data.bailleurFilter       = bailleurActif;
            data.activiteFilter       = activiteActive;
            data.exercices            = exercices;
            data.bailleursDisponibles = bailleursDisponibles;
            data.activitesDisponibles = activitesDisponibles;
            data.lignes               = lignes;
            data.success              = success;
            data.error                = error;
            data.theme                = theme;

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                out.print(UIInvestissementsRenderer.render(data));
            }

            LOGGER.info("UIInvestissements.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "UIInvestissements.doGet() ERREUR", t);
            afficherErreurHtml(response, t);
        }
    }


    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void afficherErreurHtml(HttpServletResponse response, Throwable t) {
        try {
            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");
                try (PrintWriter out = response.getWriter()) {
                    out.println("<h1>Erreur</h1><pre>"
                            + UIInvestissementsRenderer.escapeHtml(t.getMessage())
                            + "</pre>");
                }
            }
        } catch (Exception ignored) { }
    }

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection()) {
            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);
        } catch (Exception e) {
            LOGGER.log(Level.FINE, "Thème indisponible, thème par défaut utilisé.", e);
            return ThemeDefined.parDefaut();
        }
    }

    private static String trimOrEmpty(String s) { return s == null ? "" : s.trim(); }
    private static String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
    private static String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
