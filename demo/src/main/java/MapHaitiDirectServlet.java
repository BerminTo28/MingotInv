import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet(name = "MapHaitiDirectServlet", urlPatterns = {"/ui-map-haiti-direct"})
public class MapHaitiDirectServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(MapHaitiDirectServlet.class.getName());

    /** URL publique du GeoJSON, servie par StaticFileHandler sur /resources */
    public static final String GEOJSON_URL = "/resources/haiti_departements.geojson";

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        appliquerHeadersSecurite(response);

        LOGGER.info("[MapHaiti] doGet URI=" + request.getRequestURI()
                + " deptCode=" + request.getParameter("deptCode")
                + " annee=" + request.getParameter("anneeFiscale")
                + " indicateur=" + request.getParameter("indicateur"));

        // ==================== SESSION ====================
        HttpSession session = request.getSession(false);
        User currentUser = null;
        Acces currentAcces = null;
        if (session != null) {
            currentUser = (User) session.getAttribute("currentUser");
            currentAcces = (Acces) session.getAttribute("currentAcces");
        }
        if (currentUser == null || currentAcces == null || !currentAcces.isAccesConnexion()) {
            LOGGER.warning("[MapHaiti] Accès refusé : session absente ou accès connexion manquant.");
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        try {
            ThemeDefined theme = MapHaitiOthers.resolveTheme(currentUser);
            ThemeConfig cfg = theme.toThemeConfig();

            // ==================== CHARGEMENT DES DONNÉES ====================
            String userEmail = (currentUser.getEmail() != null && !currentUser.getEmail().isBlank())
                    ? currentUser.getEmail().trim() : "default";

            MapHaitiDataModel dataModel = chargerModele(userEmail);

            if (dataModel == null) {
                LOGGER.severe("[MapHaiti] Modèle de données null pour " + userEmail);
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur de chargement des données de la carte.");
                return;
            }

            // ==================== FILTRES ====================
            String anneeFiscale = request.getParameter("anneeFiscale");
            String indicateur = request.getParameter("indicateur");
            String deptCodeRaw = request.getParameter("deptCode");

            String deptCode = "";
            if (deptCodeRaw != null && !deptCodeRaw.isBlank()) {
                String norm = Constantes.normalizeDepartmentCode(deptCodeRaw);
                if (norm != null) deptCode = norm;
            }

            // Section critique : le modèle peut être partagé par le cache
            String totalsJson, allouesJson, autorisesJson, tauxJson, projetsJson;
            int dataCount;
            String anneesOptions, selectedIndicateur;

            synchronized (dataModel) {
                if (anneeFiscale != null && !anneeFiscale.isEmpty()) {
                    dataModel.filtrerParAnneeFiscale(anneeFiscale);
                } else {
                    dataModel.filtrerParAnneeFiscale("Toutes");
                }
                if (indicateur != null && !indicateur.isEmpty()) {
                    dataModel.setSelectedIndicateur(indicateur);
                }

                // Copies : on ne modifie jamais les maps du modèle partagé
                Map<String, Double> totals            = new HashMap<>(dataModel.getDepartementTotals());
                Map<String, Double> montantsAlloues   = new HashMap<>(dataModel.getDepartementMontantsAlloues());
                Map<String, Double> montantsAutorises = new HashMap<>(dataModel.getDepartementMontantsAutorises());
                Map<String, Double> tauxExecutions    = new HashMap<>(dataModel.getDepartementTauxExecutions());
                Map<String, Integer> nombresProjets   = new HashMap<>(dataModel.getDepartementNombresProjets());

                ajouterAgregatNational(totals, montantsAlloues, montantsAutorises,
                        tauxExecutions, nombresProjets);

                totalsJson    = MapHaitiOthers.convertToJson(totals);
                allouesJson   = MapHaitiOthers.convertToJson(montantsAlloues);
                autorisesJson = MapHaitiOthers.convertToJson(montantsAutorises);
                tauxJson      = MapHaitiOthers.convertToJson(tauxExecutions);
                projetsJson   = MapHaitiOthers.convertIntJson(nombresProjets);

                dataCount = dataModel.getDataCount();
                anneesOptions = buildAnneesOptions(dataModel);
                selectedIndicateur = dataModel.getSelectedIndicateur();
            }

            String ctx = request.getContextPath();
            LOGGER.info("[MapHaiti] Rendu de la carte : " + dataCount
                    + " investissements, GeoJSON=" + ctx + GEOJSON_URL);

            // ==================== RENDU ====================
            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                UIMap.render(out, theme, cfg, ctx, currentUser, deptCode,
                        anneesOptions, selectedIndicateur, dataCount,
                        totalsJson, allouesJson, autorisesJson, tauxJson, projetsJson);
            }

        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "[MapHaiti] Erreur inattendue lors de l'affichage de la carte", e);
            if (!response.isCommitted()) {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur interne lors de l'affichage de la carte.");
            }
        }
    }

    // ============================================================
    // Chargement du modèle (cache, puis repli direct)
    // ============================================================

    private MapHaitiDataModel chargerModele(String userEmail) {
        try {
            MapHaitiDataModel model = MapHaitiCache.getOrLoad(userEmail);
            if (model != null) {
                return model;
            }
            LOGGER.warning("[MapHaiti] MapHaitiCache.getOrLoad a retourné null, repli direct.");
        } catch (Exception e) {
            LOGGER.log(Level.WARNING,
                    "[MapHaiti] Erreur lors de l'accès au cache des données, repli direct", e);
        }

        try {
            InvestissementData dao = new InvestissementData();
            MapHaitiDataModel model = new MapHaitiDataModel(dao);
            model.loadData();
            return model;
        } catch (SQLException ex) {
            LOGGER.log(Level.SEVERE, "[MapHaiti] Erreur SQL critique au chargement direct", ex);
        } catch (RuntimeException ex) {
            LOGGER.log(Level.SEVERE, "[MapHaiti] Erreur inattendue au chargement direct", ex);
        }
        return null;
    }

    // ============================================================
    // Agrégation "00" : Territoire National
    // ============================================================

    private void ajouterAgregatNational(Map<String, Double> totals,
                                        Map<String, Double> montantsAlloues,
                                        Map<String, Double> montantsAutorises,
                                        Map<String, Double> tauxExecutions,
                                        Map<String, Integer> nombresProjets) {

        double totalAlloueNat = sommeDoubles(montantsAlloues);
        double totalAutoriseNat = sommeDoubles(montantsAutorises);
        double totalCoutNat = sommeDoubles(totals);

        int totalProjetsNat = 0;
        for (Map.Entry<String, Integer> e : nombresProjets.entrySet()) {
            if (!"00".equals(e.getKey()) && e.getValue() != null) {
                totalProjetsNat += e.getValue();
            }
        }

        double tauxNat = 0;
        int countTaux = 0;
        for (Map.Entry<String, Double> e : tauxExecutions.entrySet()) {
            if (!"00".equals(e.getKey()) && e.getValue() != null) {
                tauxNat += e.getValue();
                countTaux++;
            }
        }
        tauxNat = (countTaux > 0) ? (tauxNat / countTaux) : 0;

        totals.put("00", totalCoutNat);
        montantsAlloues.put("00", totalAlloueNat);
        montantsAutorises.put("00", totalAutoriseNat);
        tauxExecutions.put("00", tauxNat);
        nombresProjets.put("00", totalProjetsNat);
    }

    private double sommeDoubles(Map<String, Double> map) {
        double somme = 0;
        for (Map.Entry<String, Double> e : map.entrySet()) {
            if (!"00".equals(e.getKey()) && e.getValue() != null) {
                somme += e.getValue();
            }
        }
        return somme;
    }

    // ============================================================
    // Utilitaires
    // ============================================================

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private String buildAnneesOptions(MapHaitiDataModel dataModel) {
        StringBuilder sb = new StringBuilder();
        String selectedAnnee = dataModel.getSelectedAnneeFiscale();
        sb.append("<option value=\"Toutes\" ")
          .append("Toutes".equals(selectedAnnee) ? "selected" : "")
          .append(">Toutes</option>");
        for (String annee : dataModel.getUniqueAnneesFiscales()) {
            if (!"Toutes".equals(annee)) {
                sb.append("<option value=\"").append(MapHaitiOthers.esc(annee)).append("\" ");
                if (annee.equals(selectedAnnee)) sb.append("selected");
                sb.append(">").append(MapHaitiOthers.esc(annee)).append("</option>");
            }
        }
        return sb.toString();
    }
}