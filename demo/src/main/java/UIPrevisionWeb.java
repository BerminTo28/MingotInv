
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-prevision-web")
public class UIPrevisionWeb extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIPrevisionWeb.class.getName());

    // =========================================================
    // VALEURS PAR DÉFAUT
    // =========================================================

    static final String DEFAULT_HORIZON = "5";

    static final String DEFAULT_FILTRE_GRAPHIQUE = "Montant Alloué";

    static final String DEFAULT_ANNEE = "Toutes";
    static final String DEFAULT_POUVOIR = "Tous";
    static final String DEFAULT_SECTEUR = "Tous";
    static final String DEFAULT_ENTITE = "Tous";
    static final String DEFAULT_CHAPITRE = "Tous";
    static final String DEFAULT_PROGRAMME = "Tous";
    static final String DEFAULT_DEPARTEMENT = "Tous";
    static final String DEFAULT_BAILLEUR = "Tous";

// =========================================================
// LIBELLÉS DES POUVOIRS ET DES SECTEURS
// =========================================================

private String extraireNomPouvoir(Investissement inv) {

    if (inv == null) {
        return "Inconnu";
    }

    String projetId = inv.getProjetId();

    if (projetId != null
            && projetId.length() == Constantes.PROJET_ID_LENGTH
            && Character.isDigit(projetId.charAt(0))) {

        int code = Character.getNumericValue(projetId.charAt(0));

        return Constantes.getPouvoirLibelle(code);
    }

    return "Inconnu";
}

private String extraireNomSecteur(Investissement inv) {

    if (inv == null) {
        return "Inconnu";
    }

    String projetId = inv.getProjetId();

    if (projetId != null
            && projetId.length() == Constantes.PROJET_ID_LENGTH
            && Character.isDigit(projetId.charAt(1))) {

        int code = Character.getNumericValue(projetId.charAt(1));

        return Constantes.getSecteurLibelle(code);
    }

    return "Inconnu";
}

private boolean correspondPouvoir(
        Investissement inv,
        String valeur) {

    return inv != null
            && valeur != null
            && extraireNomPouvoir(inv).equalsIgnoreCase(valeur.trim());
}

private boolean correspondSecteur(
        Investissement inv,
        String valeur) {

    return inv != null
            && valeur != null
            && extraireNomSecteur(inv).equalsIgnoreCase(valeur.trim());
}
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        response.setContentType("text/html;charset=UTF-8");

        response.setHeader(
                "Cache-Control",
                "no-store, no-cache, must-revalidate, private"
        );

        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        String ctx = request.getContextPath();

        // =====================================================
        // 1. VÉRIFICATION DE LA SESSION
        // =====================================================

        HttpSession session = request.getSession(false);

        if (session == null
                || session.getAttribute("currentUser") == null) {

            response.sendRedirect(
                    ctx + "/login?error=Session+expiree"
            );
            return;
        }

        Object userObject = session.getAttribute("currentUser");
        Object accesObject = session.getAttribute("currentAcces");

        if (!(userObject instanceof User)
                || !(accesObject instanceof Acces)) {

            response.sendRedirect(
                    ctx + "/dashboard?error=Acces+refuse"
            );
            return;
        }

        User currentUser = (User) userObject;
        Acces currentAcces = (Acces) accesObject;

        if (!currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("rapports")) {

            response.sendRedirect(
                    ctx + "/dashboard?error=Acces+refuse"
            );
            return;
        }

        // =====================================================
        // 2. CHARGEMENT DU THÈME
        // =====================================================

        ThemeDefined theme = chargerTheme(request);

        // =====================================================
        // 3. RÉCUPÉRATION DES PARAMÈTRES
        // =====================================================

        String horizon = parametre(
                request, "horizon", DEFAULT_HORIZON
        );

        String filtreGraphique = parametre(
                request,
                "filtreGraphique",
                DEFAULT_FILTRE_GRAPHIQUE
        );

        String anneeFiscale = parametre(
                request, "anneeFiscale", DEFAULT_ANNEE
        );

        String pouvoir = parametre(
                request, "pouvoir", DEFAULT_POUVOIR
        );

        String secteur = parametre(
                request, "secteur", DEFAULT_SECTEUR
        );

        String entite = parametre(
                request, "entite", DEFAULT_ENTITE
        );

        String chapitre = parametre(
                request, "chapitre", DEFAULT_CHAPITRE
        );

        String programme = parametre(
                request, "programme", DEFAULT_PROGRAMME
        );

        String departement = parametre(
                request, "departement", DEFAULT_DEPARTEMENT
        );

        String bailleur = parametre(
                request, "bailleur", DEFAULT_BAILLEUR
        );

        int horizonInt = parseHorizon(horizon);

        // =====================================================
        // 4. INITIALISATION DU GESTIONNAIRE
        // =====================================================

        PrevisionManager manager;

        try {
            manager = new PrevisionManager();

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Impossible d'initialiser PrevisionManager",
                    e
            );

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Impossible de charger les données prévisionnelles."
            );
            return;
        }

        /*
         * Les investissements sont chargés par PrevisionManager.
         * On évite ici de créer une deuxième instance de
         * InvestissementData.
         */
        List<Investissement> allData =
                new ArrayList<>(manager.getAllInvestments());

        if (allData.isEmpty()) {
            LOGGER.warning(
                    "Aucun investissement trouvé pour les prévisions."
            );
        }

        // =====================================================
        // 5. APPLICATION DES FILTRES
        // =====================================================

        List<Investissement> filteredData = filterData(
                allData,
                anneeFiscale,
                pouvoir,
                secteur,
                entite,
                chapitre,
                programme,
                departement,
                bailleur
        );

        LOGGER.info(
                "Prévisions : investissements chargés = "
                + allData.size()
                + ", après filtrage = "
                + filteredData.size()
        );

        // =====================================================
        // 6. AGRÉGATION ANNUELLE
        // =====================================================

        Map<String, Map<String, Double>> annualData =
                manager.agregerDonnees(filteredData);

        LOGGER.info(
                "Prévisions : exercices agrégés = "
                + annualData.size()
        );

        // =====================================================
        // 7. CALCUL DES PRÉVISIONS GLOBALES
        // =====================================================

        Map<String, PrevisionManager.PrevisionSerie> globalForecasts =
                manager.calculerPrevisionsGlobales(
                        annualData,
                        horizonInt
                );

        // =====================================================
        // 8. CALCUL DES PRÉVISIONS PAR DIMENSION
        // =====================================================

        Map<String, PrevisionManager.PrevisionSerie> deptForecasts =
                manager.calculerPrevisionsDimension(
                        filteredData,
                        "departement",
                        horizonInt
                );

        Map<String, PrevisionManager.PrevisionSerie> entiteForecasts =
                manager.calculerPrevisionsDimension(
                        filteredData,
                        "entite",
                        horizonInt
                );

        Map<String, PrevisionManager.PrevisionSerie> bailleurForecasts =
                manager.calculerPrevisionsDimension(
                        filteredData,
                        "bailleur",
                        horizonInt
                );

        // =====================================================
        // 9. CONSTRUCTION DES OPTIONS DE GRAPHIQUE
        // =====================================================

        Set<String> graphFilterOptions =
                new LinkedHashSet<>();

        graphFilterOptions.add("Montant Alloué");
        graphFilterOptions.add("Montant Coût Projet");

        deptForecasts.keySet()
                .stream()
                .filter(Objects::nonNull)
                .sorted()
                .forEach(d ->
                        graphFilterOptions.add(
                                "Département : " + d
                        )
                );

        entiteForecasts.keySet()
                .stream()
                .filter(Objects::nonNull)
                .sorted()
                .forEach(e ->
                        graphFilterOptions.add(
                                "Entité : " + e
                        )
                );

        bailleurForecasts.keySet()
                .stream()
                .filter(Objects::nonNull)
                .sorted()
                .forEach(b ->
                        graphFilterOptions.add(
                                "Bailleur : " + b
                        )
                );

        /*
         * Si un paramètre reçu ne correspond à aucune option,
         * on revient à la série par défaut.
         */
        if (!graphFilterOptions.contains(filtreGraphique)) {
            filtreGraphique = DEFAULT_FILTRE_GRAPHIQUE;
        }

        // =====================================================
        // 10. SÉLECTION DES SÉRIES À AFFICHER
        // =====================================================

        List<PrevisionManager.PrevisionSerie> seriesAfficher =
                new ArrayList<>();

        if ("Montant Alloué".equals(filtreGraphique)) {

            ajouterSerie(
                    seriesAfficher,
                    globalForecasts,
                    "Alloué"
            );

        } else if ("Montant Coût Projet".equals(filtreGraphique)) {

            ajouterSerie(
                    seriesAfficher,
                    globalForecasts,
                    "Coût Projet"
            );

        } else if (filtreGraphique.startsWith("Département :")) {

            String nom = filtreGraphique
                    .substring("Département :".length())
                    .trim();

            ajouterSerie(
                    seriesAfficher,
                    deptForecasts,
                    nom
            );

        } else if (filtreGraphique.startsWith("Entité :")) {

            String nom = filtreGraphique
                    .substring("Entité :".length())
                    .trim();

            ajouterSerie(
                    seriesAfficher,
                    entiteForecasts,
                    nom
            );

        } else if (filtreGraphique.startsWith("Bailleur :")) {

            String nom = filtreGraphique
                    .substring("Bailleur :".length())
                    .trim();

            ajouterSerie(
                    seriesAfficher,
                    bailleurForecasts,
                    nom
            );
        }

        // =====================================================
        // 11. CONSTRUCTION DES OPTIONS DES FILTRES
        // =====================================================

        Set<String> annees = collectString(
                allData,
                Investissement::getExerciceFiscal
        );

        Set<String> pouvoirs = collect(
        allData,
        this::extraireNomPouvoir
);

Set<String> secteurs = collect(
        allData,
        this::extraireNomSecteur
);

        Set<String> entites = collect(
                allData,
                i -> Constantes.getSigleFromCode(
                        String.format("%04d", i.getEntite())
                )
        );

        Set<String> chapitres = collect(
                allData,
                i -> Constantes.getChapitreCode(i.getProjetId())
        );

        Set<String> programmes = collect(
                allData,
                i -> Constantes.getProgrammeCode(i.getProjetId())
        );

        Set<String> departements = collect(
                allData,
                i -> Constantes.getDepartementLibelle(
                        Constantes.normalizeDepartmentCode(
                                i.getDepartement()
                        )
                )
        );

        Set<String> bailleurs = collectBailleurs(allData);

        // =====================================================
        // 12. PRÉPARATION DES DONNÉES DU RENDU
        // =====================================================

        UIPrevisionWebRenderer.PageData data =
                new UIPrevisionWebRenderer.PageData();

        data.contextPath = ctx;
        data.currentUser = currentUser;
        data.theme = theme;

        data.horizon = String.valueOf(horizonInt);
        data.filtreGraphique = filtreGraphique;

        data.anneeFiscale = anneeFiscale;
        data.pouvoir = pouvoir;
        data.secteur = secteur;
        data.entite = entite;
        data.chapitre = chapitre;
        data.programme = programme;
        data.departement = departement;
        data.bailleur = bailleur;

        data.annees = annees;
        data.pouvoirs = pouvoirs;
        data.secteurs = secteurs;
        data.entites = entites;
        data.chapitres = chapitres;
        data.programmes = programmes;
        data.departements = departements;
        data.bailleurs = bailleurs;

        data.graphFilterOptions = graphFilterOptions;

        data.nbGlobal = globalForecasts.size();
        data.nbDept = deptForecasts.size();
        data.nbMinistere = entiteForecasts.size();

        data.nbInvestFiltres = filteredData.size();

        data.seriesAfficher = seriesAfficher;

        // =====================================================
        // 13. JOURNALISATION
        // =====================================================

        LOGGER.info(
                "Prévisions prêtes : "
                + "globales=" + globalForecasts.size()
                + ", départements=" + deptForecasts.size()
                + ", entités=" + entiteForecasts.size()
                + ", bailleurs=" + bailleurForecasts.size()
                + ", séries affichées=" + seriesAfficher.size()
        );

        // =====================================================
        // 14. AFFICHAGE
        // =====================================================

        try (PrintWriter out = response.getWriter()) {

            out.print(
                    UIPrevisionWebRenderer.render(data)
            );

            out.flush();

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "Erreur lors du rendu de UIPrevisionWeb",
                    e
            );

            if (!response.isCommitted()) {
                response.sendError(
                        HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        "Erreur lors de l'affichage des prévisions."
                );
            }
        }
    }

    // =========================================================
    // AJOUT D'UNE SÉRIE À AFFICHER
    // =========================================================

    private void ajouterSerie(
            List<PrevisionManager.PrevisionSerie> destination,
            Map<String, PrevisionManager.PrevisionSerie> source,
            String cle) {

        if (destination == null || source == null || cle == null) {
            return;
        }

        PrevisionManager.PrevisionSerie serie = source.get(cle);

        if (serie != null) {
            destination.add(serie);
        }
    }

    // =========================================================
    // CHARGEMENT DU THÈME
    // =========================================================

    private ThemeDefined chargerTheme(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        String userEmail = null;

        if (session != null) {

            Object obj = session.getAttribute("currentUser");

            if (obj instanceof User) {

                User user = (User) obj;

                if (user.getEmail() != null
                        && !user.getEmail().isBlank()) {

                    userEmail = user.getEmail();
                }
            }
        }

        if (userEmail != null) {

            try (Connection conn =
                    DatabaseConnection.getInstance().getConnection()) {

                return ThemeCache.charger(conn, userEmail);

            } catch (SQLException e) {

                LOGGER.log(
                        Level.FINE,
                        "ThemeCache indisponible pour " + userEmail,
                        e
                );
            }
        }

        return ThemeDefined.fromThemeConfig(
                ThemeResolver.resolve(request)
        );
    }

    // =========================================================
    // RÉCUPÉRATION D'UN PARAMÈTRE
    // =========================================================

    private String parametre(
            HttpServletRequest request,
            String nom,
            String valeurDefaut) {

        String valeur = request.getParameter(nom);

        return isBlank(valeur)
                ? valeurDefaut
                : valeur.trim();
    }

    private boolean isBlank(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    // =========================================================
    // VALIDATION DE L'HORIZON
    // =========================================================

    private int parseHorizon(String valeur) {

        try {

            int horizon = Integer.parseInt(valeur);

            if (horizon < 1) {
                return 5;
            }

            return Math.min(horizon, 15);

        } catch (NumberFormatException e) {

            return 5;
        }
    }

    // =========================================================
    // FILTRAGE DES INVESTISSEMENTS
    // =========================================================

    private List<Investissement> filterData(
            List<Investissement> allData,
            String anneeFiscale,
            String pouvoir,
            String secteur,
            String entite,
            String chapitre,
            String programme,
            String departement,
            String bailleur) {

        if (allData == null || allData.isEmpty()) {
            return new ArrayList<>();
        }

        return allData.stream()

                .filter(Objects::nonNull)

                .filter(inv ->
                        DEFAULT_ANNEE.equals(anneeFiscale)
                        || Objects.equals(
                                inv.getExerciceFiscal(),
                                anneeFiscale
                        )
                )

                .filter(inv ->
        DEFAULT_POUVOIR.equals(pouvoir)
        || correspondPouvoir(inv, pouvoir)
)

                .filter(inv ->
        DEFAULT_SECTEUR.equals(secteur)
        || correspondSecteur(inv, secteur)
)

                .filter(inv ->
                        DEFAULT_ENTITE.equals(entite)
                        || entite.equals(
                                Constantes.getSigleFromCode(
                                        String.format(
                                                "%04d",
                                                inv.getEntite()
                                        )
                                )
                        )
                )

                .filter(inv ->
                        DEFAULT_CHAPITRE.equals(chapitre)
                        || Objects.equals(
                                Constantes.getChapitreCode(
                                        inv.getProjetId()
                                ),
                                chapitre
                        )
                )

                .filter(inv ->
                        DEFAULT_PROGRAMME.equals(programme)
                        || Objects.equals(
                                Constantes.getProgrammeCode(
                                        inv.getProjetId()
                                ),
                                programme
                        )
                )

                .filter(inv ->
                        DEFAULT_DEPARTEMENT.equals(departement)
                        || departement.equalsIgnoreCase(
                                Constantes.getDepartementLibelle(
                                        Constantes.normalizeDepartmentCode(
                                                inv.getDepartement()
                                        )
                                )
                        )
                )

                .filter(inv ->
                        DEFAULT_BAILLEUR.equals(bailleur)
                        || possedeBailleur(inv, bailleur)
                )

                .collect(Collectors.toList());
    }

    // =========================================================
    // FILTRE MULTI-BAILLEURS
    // =========================================================

    private boolean possedeBailleur(
            Investissement inv,
            String sigle) {

        if (inv == null || sigle == null || sigle.isBlank()) {
            return false;
        }

        List<BailleurMontant> liste =
                inv.getBailleursMontants();

        if (liste == null || liste.isEmpty()) {
            return false;
        }

        String cible = sigle.trim();

        for (BailleurMontant bm : liste) {

            if (bm == null) {
                continue;
            }

            String valeur = bm.getSigleBailleur();

            if (valeur != null
                    && valeur.trim().equalsIgnoreCase(cible)) {

                return true;
            }
        }

        return false;
    }

    // =========================================================
    // COLLECTE DES BAILLEURS
    // =========================================================

    private Set<String> collectBailleurs(
            List<Investissement> list) {

        Set<String> result =
                new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        if (list == null) {
            return result;
        }

        for (Investissement inv : list) {

            if (inv == null) {
                continue;
            }

            List<BailleurMontant> bailleurs =
                    inv.getBailleursMontants();

            if (bailleurs == null) {
                continue;
            }

            for (BailleurMontant bm : bailleurs) {

                if (bm == null) {
                    continue;
                }

                String sigle = bm.getSigleBailleur();

                if (sigle != null && !sigle.isBlank()) {
                    result.add(sigle.trim());
                }
            }
        }

        return result;
    }

    // =========================================================
    // COLLECTE DES OPTIONS
    // =========================================================

    private Set<String> collectString(
            List<Investissement> list,
            java.util.function.Function<Investissement, String> extractor) {

        if (list == null) {
            return new LinkedHashSet<>();
        }

        return list.stream()
                .filter(Objects::nonNull)
                .map(extractor)
                .filter(Objects::nonNull)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private Set<String> collect(
            List<Investissement> list,
            java.util.function.Function<Investissement, String> extractor) {

        if (list == null) {
            return new LinkedHashSet<>();
        }

        return list.stream()
                .filter(Objects::nonNull)
                .map(extractor)
                .filter(Objects::nonNull)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
