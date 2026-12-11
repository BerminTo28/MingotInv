import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-dashboard-rapport-activites")
public class UIDashboardRapportActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIDashboardRapportActivites.class.getName());

    private static final String MODULE     = "rapports";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";

    private static final DateTimeFormatter FORMAT_MOIS =
            DateTimeFormatter.ofPattern("MMM yy", Locale.FRANCE);

    // =========================================================
    // GET
    // =========================================================

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                redirectTo(request, response,
                        "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser   = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);

            if (currentUser == null
                    || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                redirectTo(request, response,
                        "/?error=" + encode("Accès refusé"));
                return;
            }

            String filtreTheme = trimOrNull(request.getParameter("theme"));
            String filtreType  = trimOrNull(request.getParameter("type"));

            // Paramètres déjà décodés par le conteneur.
            String success = request.getParameter("success");
            String error   = request.getParameter("error");

            List<RapportActivites> tousRapports = chargerRapports();

            Set<String> themes = new LinkedHashSet<>();
            Set<String> types  = new LinkedHashSet<>();
            for (RapportActivites rapport : tousRapports) {
                if (rapport == null) continue;
                String th = trimOrNull(rapport.getThemeActivite());
                String ty = trimOrNull(rapport.getTypeActivite());
                if (th != null) themes.add(th);
                if (ty != null) types.add(ty);
            }

            List<RapportActivites> rapportsFiltres =
                    filtrerRapports(tousRapports, filtreTheme, filtreType);

            DashboardStats stats = calculerStatistiques(rapportsFiltres);
            ThemeDefined theme   = resolveTheme(currentUser);

            response.setContentType("text/html;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser,
                        filtreTheme, filtreType,
                        new ArrayList<>(themes), new ArrayList<>(types),
                        stats, success, error, theme);
            }

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur dans le dashboard des rapports d'activités", e);
            afficherErreurHtml(response);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Allow", "GET");
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                "Méthode POST non autorisée.");
    }

    // =========================================================
    // DONNÉES
    // =========================================================

    private List<RapportActivites> chargerRapports() {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            List<RapportActivites> rapports =
                    new RapportActivitesData(conn).listerTous();
            return rapports != null ? rapports : new ArrayList<>();
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Impossible de charger les rapports", e);
            return new ArrayList<>();
        }
    }

    private List<RapportActivites> filtrerRapports(
            List<RapportActivites> source, String theme, String type) {

        List<RapportActivites> resultat = new ArrayList<>();
        for (RapportActivites rapport : source) {
            if (rapport == null) continue;

            if (theme != null && !theme.equalsIgnoreCase(
                    safe(rapport.getThemeActivite(), "").trim())) {
                continue;
            }
            if (type != null && !type.equalsIgnoreCase(
                    safe(rapport.getTypeActivite(), "").trim())) {
                continue;
            }
            resultat.add(rapport);
        }
        return resultat;
    }

    // =========================================================
    // STRUCTURES STATISTIQUES
    // =========================================================

    private record TechnicienEngagement(
            String nom,
            int totalActivites,
            int nbFormations,
            long joursCumules,
            double tauxParticipation,
            int scoreEngagement,
            String niveauEngagement) {}

    private record ActiviteDuree(
            String theme,
            String type,
            String organisation,
            String lieu,
            LocalDate dateDebut,
            LocalDate dateFin,
            long dureeJours,
            int nbParticipants) {}

    private record Compte(String label, int valeur) {}

    private record DashboardStats(
            int totalActivites,
            int totalFormations,
            int totalTechniciensDistincts,
            long totalJoursActivites,
            double dureeMoyenneJours,
            List<TechnicienEngagement> techniciens,
            List<ActiviteDuree> activites,
            List<Compte> parType,
            List<Compte> parMois) {}

    // =========================================================
    // CALCUL DES STATISTIQUES
    // =========================================================

    private DashboardStats calculerStatistiques(List<RapportActivites> rapports) {

        int totalActivites  = rapports.size();
        int totalFormations = 0;
        long totalJours     = 0;

        // [0] = activités, [1] = formations
        Map<String, int[]> compteursTech = new LinkedHashMap<>();
        Map<String, Long> joursTech      = new LinkedHashMap<>();
        Map<String, Integer> parType     = new LinkedHashMap<>();
        TreeMap<YearMonth, Integer> parMois = new TreeMap<>();

        List<ActiviteDuree> activites = new ArrayList<>();

        for (RapportActivites rapport : rapports) {
            if (rapport == null) continue;

            long duree = calculerDureeJours(rapport.getDateDebut(), rapport.getDateFin());
            totalJours += duree;

            boolean formation = estFormation(rapport);
            if (formation) totalFormations++;

            parType.merge(safe(rapport.getTypeActivite(), "Non précisé").trim(),
                    1, Integer::sum);

            if (rapport.getDateDebut() != null) {
                parMois.merge(YearMonth.from(rapport.getDateDebut()), 1, Integer::sum);
            }

            List<String> participants = rapport.getParticipants() != null
                    ? rapport.getParticipants() : List.of();

            // Un participant n'est compté qu'une fois par activité.
            Set<String> uniques = new LinkedHashSet<>();
            for (String p : participants) {
                if (p != null && !p.isBlank()) uniques.add(p.trim());
            }

            for (String technicien : uniques) {
                int[] c = compteursTech.computeIfAbsent(technicien, k -> new int[2]);
                c[0]++;
                if (formation) c[1]++;
                joursTech.merge(technicien, duree, Long::sum);
            }

            activites.add(new ActiviteDuree(
                    safe(rapport.getThemeActivite(), "—"),
                    safe(rapport.getTypeActivite(), "—"),
                    safe(rapport.getNomOrganisation(), "—"),
                    safe(rapport.getLieuExecution(), "—"),
                    rapport.getDateDebut(),
                    rapport.getDateFin(),
                    duree,
                    uniques.size()));
        }

        int maximumActivites = 1;
        for (int[] c : compteursTech.values()) {
            maximumActivites = Math.max(maximumActivites, c[0]);
        }

        List<TechnicienEngagement> techniciens = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : compteursTech.entrySet()) {
            String nom       = entry.getKey();
            int nbActivites  = entry.getValue()[0];
            int nbFormations = entry.getValue()[1];
            long jours       = joursTech.getOrDefault(nom, 0L);

            double taux = totalActivites > 0
                    ? nbActivites * 100.0 / totalActivites : 0.0;

            // Indice comparatif par rapport au technicien le plus actif.
            int score = (int) Math.min(100,
                    Math.round(nbActivites * 100.0 / maximumActivites));

            techniciens.add(new TechnicienEngagement(
                    nom, nbActivites, nbFormations, jours, taux, score,
                    determinerNiveauEngagement(score, nbActivites)));
        }

        techniciens.sort(
                Comparator.comparingInt(TechnicienEngagement::totalActivites).reversed()
                        .thenComparing(Comparator.comparingInt(
                                TechnicienEngagement::nbFormations).reversed())
                        .thenComparing(Comparator.comparingLong(
                                TechnicienEngagement::joursCumules).reversed())
                        .thenComparing(TechnicienEngagement::nom,
                                String.CASE_INSENSITIVE_ORDER));

        activites.sort(
                Comparator.comparingLong(ActiviteDuree::dureeJours).reversed()
                        .thenComparing(ActiviteDuree::theme,
                                String.CASE_INSENSITIVE_ORDER));

        List<Compte> typesTries = new ArrayList<>();
        for (Map.Entry<String, Integer> e : parType.entrySet()) {
            typesTries.add(new Compte(e.getKey(), e.getValue()));
        }
        typesTries.sort(Comparator.comparingInt(Compte::valeur).reversed()
                .thenComparing(Compte::label, String.CASE_INSENSITIVE_ORDER));

        // 12 derniers mois, sans trou entre le premier et le dernier.
        List<Compte> moisListe = new ArrayList<>();
        if (!parMois.isEmpty()) {
            YearMonth fin = parMois.lastKey();
            YearMonth debut = parMois.firstKey();
            if (debut.isBefore(fin.minusMonths(11))) debut = fin.minusMonths(11);
            for (YearMonth m = debut; !m.isAfter(fin); m = m.plusMonths(1)) {
                moisListe.add(new Compte(m.format(FORMAT_MOIS),
                        parMois.getOrDefault(m, 0)));
            }
        }

        double moyenne = totalActivites > 0
                ? (double) totalJours / totalActivites : 0.0;

        return new DashboardStats(totalActivites, totalFormations,
                techniciens.size(), totalJours, moyenne,
                techniciens, activites, typesTries, moisListe);
    }

    private long calculerDureeJours(LocalDate debut, LocalDate fin) {
        if (debut == null && fin == null) return 0L;
        if (debut == null || fin == null) return 1L;
        if (fin.isBefore(debut)) return 0L;
        return ChronoUnit.DAYS.between(debut, fin) + 1;
    }

    private boolean estFormation(RapportActivites rapport) {
        String type  = safe(rapport.getTypeActivite(), "").toLowerCase(Locale.ROOT);
        String theme = safe(rapport.getThemeActivite(), "").toLowerCase(Locale.ROOT);
        return type.contains("formation") || theme.contains("formation");
    }

    private String determinerNiveauEngagement(int score, int nbActivites) {
        if (score >= 70 || nbActivites >= 4) return "Élevé";
        if (score >= 35 || nbActivites >= 2) return "Modéré";
        return "Occasionnel";
    }

    // =========================================================
    // JSON POUR LES GRAPHIQUES
    // =========================================================

    private String construireJson(DashboardStats stats) {
        StringBuilder sb = new StringBuilder(2048);

        sb.append("{\"total\":").append(stats.totalActivites());

        sb.append(",\"techniciens\":[");
        boolean premier = true;
        for (TechnicienEngagement t : stats.techniciens()) {
            if (!premier) sb.append(',');
            premier = false;
            sb.append("{\"nom\":").append(jsonStr(t.nom()))
              .append(",\"total\":").append(t.totalActivites())
              .append(",\"formations\":").append(t.nbFormations()).append('}');
        }
        sb.append(']');

        sb.append(",\"types\":");
        ajouterComptes(sb, stats.parType());

        sb.append(",\"mois\":");
        ajouterComptes(sb, stats.parMois());

        sb.append('}');
        return sb.toString();
    }

    private void ajouterComptes(StringBuilder sb, List<Compte> comptes) {
        sb.append('[');
        boolean premier = true;
        for (Compte c : comptes) {
            if (!premier) sb.append(',');
            premier = false;
            sb.append("{\"label\":").append(jsonStr(c.label()))
              .append(",\"valeur\":").append(c.valeur()).append('}');
        }
        sb.append(']');
    }

    /** Chaîne JSON sûre, y compris à l'intérieur d'une balise script. */
    private String jsonStr(String s) {
        if (s == null) return "\"\"";
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '<'  -> sb.append("\\u003c");
                case '>'  -> sb.append("\\u003e");
                case '&'  -> sb.append("\\u0026");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    // =========================================================
    // PAGE
    // =========================================================

    private void printPage(
            PrintWriter out,
            HttpServletRequest request,
            User currentUser,
            String filtreTheme,
            String filtreType,
            List<String> themes,
            List<String> types,
            DashboardStats stats,
            String success,
            String error,
            ThemeDefined theme) {

        String ctx = request.getContextPath() == null ? "" : request.getContextPath();

        ThemeConfig.Mode mode = theme.getMode() != null
                ? theme.getMode() : ThemeConfig.Mode.LIGHT;

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\""
                + mode.name().toLowerCase(Locale.ROOT) + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex,nofollow\">");
        out.println("<title>DASIP — Dashboard Rapports d'Activités</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");
        out.println("<main class=\"app-container\" id=\"appContainer\">");

        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✓ "
                    + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"6000\">✕ "
                    + esc(error) + "</div>");
        }

        // ---------- Filtres ----------
        out.println("<section class=\"filters-section\">");
        out.println("<form method=\"GET\" id=\"dashFiltersForm\" action=\""
                + esc(ctx) + "/ui-dashboard-rapport-activites\" class=\"filters-row\">");

        out.println("<div class=\"filter-field filter-search\">");
        out.println("<label for=\"searchInput\">Recherche</label>");
        out.println("<input type=\"search\" id=\"searchInput\" "
                + "placeholder=\"Technicien, activité, lieu, organisation...\" "
                + "autocomplete=\"off\">");
        out.println("</div>");

        printSelect(out, "themeSelect", "theme", "Thème",
                "Tous les thèmes", themes, filtreTheme);
        printSelect(out, "typeSelect", "type", "Type d'activité",
                "Tous les types", types, filtreType);

        out.println("<div class=\"filter-actions\">");
        out.println("<a class=\"btn btn-light\" href=\"" + esc(ctx)
                + "/ui-dashboard-rapport-activites\">↺ Réinitialiser</a>");
        out.println("<button type=\"button\" class=\"btn btn-light\" "
                + "id=\"fullscreenBtn\">⛶ Plein écran</button>");
        out.println("</div>");

        out.println("<div class=\"header-actions\">");
        out.println("<a class=\"btn btn-light\" href=\"" + esc(ctx)
                + "/ui-rapports-activites\">📋 Rapports</a>");
        out.println("<a class=\"btn btn-primary\" href=\"" + esc(ctx)
                + "/ui-form-rapport-activites\">+ Nouveau rapport</a>");
        out.println("<a class=\"btn btn-light\" href=\"" + esc(ctx)
                + "/dashboard\">← Dashboard général</a>");
        out.println("</div>");

        out.println("</form>");
        out.println("</section>");

        // ---------- KPI ----------
        out.println("<section class=\"kpi-grid\">");
        printKpi(out, "📋", "Total activités",
                String.valueOf(stats.totalActivites()), "Rapports enregistrés");
        printKpi(out, "🎓", "Formations",
                String.valueOf(stats.totalFormations()), "Sessions de renforcement");
        printKpi(out, "👷", "Techniciens actifs",
                String.valueOf(stats.totalTechniciensDistincts()), "Participants distincts");
        printKpi(out, "⏱️", "Durée cumulée",
                stats.totalJoursActivites() + " j",
                "Moyenne : " + String.format(Locale.FRANCE, "%.1f",
                        stats.dureeMoyenneJours()) + " j / activité");
        out.println("</section>");

        // ---------- Graphiques ----------
        out.println("<section class=\"charts-grid\">");

        out.println("<article class=\"panel chart-card\">");
        out.println("<div class=\"panel-header\"><h2>🍩 Activités suivies par technicien</h2></div>");
        out.println("<div class=\"chart-body donut-wrap\">");
        out.println("<div class=\"donut-box\" id=\"donutTech\"></div>");
        out.println("<ul class=\"legend\" id=\"legendTech\"></ul>");
        out.println("</div></article>");

        out.println("<article class=\"panel chart-card\">");
        out.println("<div class=\"panel-header\"><h2>🥧 Répartition par type d'activité</h2></div>");
        out.println("<div class=\"chart-body donut-wrap\">");
        out.println("<div class=\"donut-box\" id=\"donutType\"></div>");
        out.println("<ul class=\"legend\" id=\"legendType\"></ul>");
        out.println("</div></article>");

        out.println("<article class=\"panel chart-card\">");
        out.println("<div class=\"panel-header\"><h2>📊 Classement des techniciens</h2>"
                + "<span class=\"chart-key\"><i class=\"key key-formation\"></i>Formations"
                + "<i class=\"key key-autre\"></i>Autres activités</span></div>");
        out.println("<div class=\"chart-body\"><div id=\"barsTech\" class=\"hbars\"></div></div>");
        out.println("</article>");

        out.println("<article class=\"panel chart-card\">");
        out.println("<div class=\"panel-header\"><h2>📈 Activités par mois</h2></div>");
        out.println("<div class=\"chart-body\"><div id=\"colsMois\" class=\"cols\"></div></div>");
        out.println("</article>");

        out.println("</section>");

        // ---------- Tableaux ----------
        out.println("<section class=\"dashboard-grid\">");
        afficherTableTechniciens(out, stats);
        afficherTableActivites(out, stats);
        out.println("</section>");

        // ---------- Pied de page ----------
        out.println("<footer class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), "")) + "</strong></span>");
        out.println("<span>Durée totale analysée : <strong>"
                + stats.totalJoursActivites() + " jour(s)</strong></span>");
        out.println("</footer>");

        out.println("</main>");

        out.println("<script>window.DASH=" + construireJson(stats) + ";</script>");
        printScript(out);

        out.println("</body>");
        out.println("</html>");
    }

    private void printSelect(PrintWriter out, String id, String name,
                             String label, String placeholder,
                             List<String> valeurs, String selection) {
        out.println("<div class=\"filter-field\">");
        out.println("<label for=\"" + id + "\">" + esc(label) + "</label>");
        out.println("<select id=\"" + id + "\" name=\"" + name + "\" class=\"auto-submit\">");
        out.println("<option value=\"\">" + esc(placeholder) + "</option>");
        for (String v : valeurs) {
            out.println("<option value=\"" + esc(v) + "\" "
                    + selected(v, selection) + ">" + esc(v) + "</option>");
        }
        out.println("</select></div>");
    }

    private void printKpi(PrintWriter out, String icone, String label,
                          String value, String description) {
        out.println("<article class=\"kpi-card\">");
        out.println("<span class=\"kpi-icon\">" + icone + "</span>");
        out.println("<div class=\"kpi-text\">");
        out.println("<span class=\"kpi-label\">" + esc(label) + "</span>");
        out.println("<strong class=\"kpi-value\">" + esc(value) + "</strong>");
        out.println("<span class=\"kpi-sub\">" + esc(description) + "</span>");
        out.println("</div>");
        out.println("</article>");
    }

    // =========================================================
    // TABLEAU DES TECHNICIENS
    // =========================================================

    private void afficherTableTechniciens(PrintWriter out, DashboardStats stats) {

        out.println("<section class=\"panel\">");
        out.println("<div class=\"panel-header\">");
        out.println("<h2>🏅 Participation et engagement</h2>");
        out.println("<span class=\"count\" id=\"techCount\">"
                + stats.techniciens().size() + " technicien(s)</span>");
        out.println("</div>");
        out.println("<div class=\"table-container\">");

        if (stats.techniciens().isEmpty()) {
            out.println("<div class=\"empty-state\"><div>👷</div>"
                    + "<h3>Aucune participation enregistrée</h3>"
                    + "<p>Ajoutez des techniciens aux rapports d'activités.</p></div>");
        } else {
            out.println("<table class=\"data-table\" id=\"techTable\">");
            out.println("<thead><tr><th>Rang</th><th>Technicien</th><th>Formations</th>"
                    + "<th>Activités</th><th>Durée cumulée</th><th>Engagement</th></tr></thead><tbody>");

            int rang = 1;
            for (TechnicienEngagement t : stats.techniciens()) {
                String classe = switch (t.niveauEngagement()) {
                    case "Élevé"  -> "high";
                    case "Modéré" -> "medium";
                    default       -> "low";
                };
                String recherche = (t.nom() + " " + t.niveauEngagement())
                        .toLowerCase(Locale.ROOT);

                out.println("<tr data-search=\"" + esc(recherche) + "\">");
                out.println("<td class=\"center\"><strong>#" + rang++ + "</strong></td>");
                out.println("<td><strong>" + esc(t.nom()) + "</strong></td>");
                out.println("<td class=\"center\"><span class=\"badge formation\">"
                        + t.nbFormations() + "</span></td>");
                out.println("<td class=\"center\">" + t.totalActivites()
                        + " <span class=\"muted\">("
                        + String.format(Locale.FRANCE, "%.0f%%", t.tauxParticipation())
                        + ")</span></td>");
                out.println("<td class=\"center\"><strong>" + t.joursCumules()
                        + " j</strong></td>");
                out.println("<td><div class=\"engagement\">");
                out.println("<span class=\"badge " + classe + "\">"
                        + esc(t.niveauEngagement()) + "</span>");
                out.println("<div class=\"progress\"><div class=\"progress-fill\" style=\"width:"
                        + t.scoreEngagement() + "%\"></div></div>");
                out.println("<strong class=\"score\">" + t.scoreEngagement() + "%</strong>");
                out.println("</div></td>");
                out.println("</tr>");
            }
            out.println("</tbody></table>");
        }

        out.println("</div>");
        out.println("</section>");
    }

    // =========================================================
    // TABLEAU DES ACTIVITÉS
    // =========================================================

    private void afficherTableActivites(PrintWriter out, DashboardStats stats) {

        out.println("<section class=\"panel\">");
        out.println("<div class=\"panel-header\">");
        out.println("<h2>⏱️ Durée des activités</h2>");
        out.println("<span class=\"count\" id=\"actCount\">"
                + stats.activites().size() + " activité(s)</span>");
        out.println("</div>");
        out.println("<div class=\"table-container\">");

        if (stats.activites().isEmpty()) {
            out.println("<div class=\"empty-state\"><div>📅</div>"
                    + "<h3>Aucune activité disponible</h3>"
                    + "<p>Aucun rapport ne correspond aux filtres sélectionnés.</p></div>");
        } else {
            out.println("<table class=\"data-table\" id=\"actTable\">");
            out.println("<thead><tr><th>Thème / Activité</th><th>Type</th>"
                    + "<th>Période</th><th>Durée</th><th>Participants</th></tr></thead><tbody>");

            for (ActiviteDuree a : stats.activites()) {
                String recherche = (a.theme() + " " + a.type() + " "
                        + a.organisation() + " " + a.lieu()).toLowerCase(Locale.ROOT);

                out.println("<tr data-search=\"" + esc(recherche) + "\">");
                out.println("<td><strong>" + esc(a.theme())
                        + "</strong><div class=\"sub-desc\">" + esc(a.organisation())
                        + " • " + esc(a.lieu()) + "</div></td>");
                out.println("<td><span class=\"badge\">" + esc(a.type()) + "</span></td>");
                out.println("<td class=\"nowrap\">"
                        + esc(formatPeriode(a.dateDebut(), a.dateFin())) + "</td>");
                out.println("<td class=\"center\"><span class=\"duration\">"
                        + a.dureeJours() + " j</span></td>");
                out.println("<td class=\"center\"><strong>" + a.nbParticipants()
                        + "</strong></td>");
                out.println("</tr>");
            }
            out.println("</tbody></table>");
        }

        out.println("</div>");
        out.println("</section>");
    }

    // =========================================================
    // STYLES
    // =========================================================

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println(":root{" + buildCssVars(theme) + "}");
        out.println("""
*{box-sizing:border-box;margin:0;padding:0}
html,body{font-family:Inter,'Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);min-height:100%;width:100%;font-size:13px}
.app-container{display:flex;flex-direction:column;min-height:100vh;width:100%;padding:12px 16px;gap:14px}
.filters-row{display:flex;flex-wrap:wrap;align-items:flex-end;gap:10px;background:var(--card);padding:12px;border:1px solid var(--border);border-radius:14px;box-shadow:0 3px 10px var(--shadow)}
.filter-field{display:flex;flex-direction:column;gap:5px;min-width:160px;flex:0 1 190px}
.filter-search{flex:1 1 250px}
.filter-field label{font-size:10px;font-weight:800;color:var(--muted);text-transform:uppercase}
.filter-field input,.filter-field select{padding:9px 11px;border:1px solid var(--border);border-radius:8px;background:var(--bg);color:var(--text);font:inherit;outline:none}
.filter-field input:focus,.filter-field select:focus{border-color:var(--primaire)}
.filter-actions,.header-actions{display:flex;gap:7px;flex-wrap:wrap;align-items:center}
.header-actions{margin-left:auto}
.btn{display:inline-flex;align-items:center;justify-content:center;padding:9px 12px;border-radius:8px;font-weight:700;font-size:12px;font-family:inherit;text-decoration:none;cursor:pointer;border:1px solid transparent;transition:all .15s ease}
.btn:hover{transform:translateY(-2px)}
.btn-light{background:var(--card);color:var(--text);border-color:var(--border);box-shadow:0 2px 0 var(--border)}
.btn-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);box-shadow:0 3px 0 var(--primaire-ombre)}
.kpi-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px}
.kpi-card{display:flex;align-items:center;gap:14px;padding:16px;background:var(--card);border:1px solid var(--border);border-radius:14px;box-shadow:0 3px 10px var(--shadow);transition:transform .15s ease,box-shadow .15s ease;position:relative;overflow:hidden}
.kpi-card::after{content:'';position:absolute;left:0;top:0;bottom:0;width:4px;background:linear-gradient(180deg,var(--primaire),var(--secondaire))}
.kpi-card:hover{transform:translateY(-3px);box-shadow:0 8px 20px var(--shadow)}
.kpi-icon{display:flex;align-items:center;justify-content:center;width:46px;height:46px;border-radius:12px;background:var(--primaire-leger);font-size:22px;flex-shrink:0}
.kpi-text{display:flex;flex-direction:column;gap:2px;min-width:0}
.kpi-label{font-size:10px;font-weight:800;text-transform:uppercase;color:var(--muted)}
.kpi-value{font-size:24px;font-weight:800;color:var(--primaire);line-height:1.1}
.kpi-sub{font-size:11px;color:var(--muted)}
.charts-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
.chart-card .chart-body{padding:16px;flex:1}
.panel{display:flex;flex-direction:column;min-width:0;background:var(--card);border:1px solid var(--border);border-radius:14px;overflow:hidden;box-shadow:0 3px 12px var(--shadow)}
.panel-header{display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap;padding:12px 15px;background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary)}
.panel-header h2{font-size:13px;font-weight:800}
.count{font-size:11px;font-weight:700;padding:4px 9px;border-radius:20px;background:rgba(255,255,255,.18)}
.chart-key{display:inline-flex;align-items:center;gap:6px;font-size:11px;font-weight:700}
.key{display:inline-block;width:10px;height:10px;border-radius:3px;margin-left:8px}
.key-formation{background:#fff}
.key-autre{background:rgba(255,255,255,.45)}
.donut-wrap{display:flex;align-items:center;gap:18px;flex-wrap:wrap;justify-content:center}
.donut-box{width:230px;height:230px;flex-shrink:0}
.donut{width:100%;height:100%;overflow:visible}
.donut-track{stroke:var(--bg-alt)}
.donut-slice{fill:none;cursor:pointer;transition:stroke-dasharray .9s cubic-bezier(.22,1,.36,1),opacity .2s ease,stroke-width .2s ease}
.donut-box.has-hover .donut-slice{opacity:.35}
.donut-box.has-hover .donut-slice.on{opacity:1;stroke-width:32}
.donut-num{font-size:30px;font-weight:800;fill:var(--text);text-anchor:middle}
.donut-lbl{font-size:10px;font-weight:700;fill:var(--muted);text-anchor:middle}
.legend{list-style:none;display:flex;flex-direction:column;gap:5px;flex:1 1 180px;min-width:170px;max-height:230px;overflow:auto}
.legend li{display:flex;align-items:center;gap:8px;padding:6px 9px;border-radius:8px;cursor:pointer;transition:background .15s ease,opacity .15s ease;font-size:12px}
.legend li:hover,.legend li.on{background:var(--primaire-leger)}
.legend.has-hover li:not(.on){opacity:.45}
.legend .dot{width:11px;height:11px;border-radius:4px;flex-shrink:0}
.legend .nm{flex:1;font-weight:600;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.legend .vl{font-weight:800}
.legend .pc{color:var(--muted);font-size:11px;min-width:38px;text-align:right}
.hbars{display:flex;flex-direction:column;gap:11px}
.hrow{display:grid;grid-template-columns:minmax(90px,150px) 1fr 44px;align-items:center;gap:10px}
.hname{font-weight:700;font-size:12px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.htrack{height:16px;background:var(--bg-alt);border-radius:20px;overflow:hidden;display:flex;border:1px solid var(--border)}
.hseg{height:100%;width:0;transition:width .9s cubic-bezier(.22,1,.36,1)}
.hseg.f{background:linear-gradient(90deg,var(--primaire),var(--primaire-fonce))}
.hseg.a{background:linear-gradient(90deg,var(--secondaire),var(--secondaire))}
.hval{font-weight:800;text-align:right}
.cols{display:flex;align-items:flex-end;gap:8px;height:230px;padding-top:22px}
.colwrap{flex:1;display:flex;flex-direction:column;align-items:center;justify-content:flex-end;height:100%;min-width:0;gap:5px}
.colbar{width:100%;max-width:44px;height:0;border-radius:8px 8px 3px 3px;background:linear-gradient(180deg,var(--secondaire),var(--primaire));transition:height .9s cubic-bezier(.22,1,.36,1);position:relative;min-height:0}
.colbar:hover{filter:brightness(1.12)}
.colval{font-size:11px;font-weight:800;color:var(--text)}
.collbl{font-size:10px;color:var(--muted);font-weight:600;white-space:nowrap}
.chart-empty{display:flex;align-items:center;justify-content:center;height:100%;min-height:120px;color:var(--muted);font-weight:600;text-align:center}
.dashboard-grid{display:grid;grid-template-columns:1.15fr 1fr;gap:12px;min-height:0}
.table-container{overflow:auto;max-height:65vh}
.data-table{width:100%;border-collapse:separate;border-spacing:0;font-size:12px}
.data-table th{position:sticky;top:0;z-index:2;background:var(--thead-bg);color:var(--thead-text);padding:11px 10px;text-align:left;font-size:10px;text-transform:uppercase;white-space:nowrap}
.data-table td{padding:10px;border-bottom:1px solid var(--border);background:var(--card);vertical-align:middle}
.data-table tbody tr:hover td{background:var(--primaire-leger)}
.center{text-align:center}
.nowrap{white-space:nowrap}
.sub-desc{font-size:10px;color:var(--muted);margin-top:3px}
.muted{font-size:10px;color:var(--muted)}
.badge{display:inline-block;padding:4px 8px;border-radius:20px;font-size:10px;font-weight:800;background:var(--primaire-leger);color:var(--primaire)}
.formation{background:var(--primaire);color:var(--text-on-primary)}
.high{background:var(--success-subtle);color:var(--success-active)}
.medium{background:var(--warning-subtle);color:var(--warning-active)}
.low{background:var(--bg-alt);color:var(--muted);border:1px solid var(--border)}
.engagement{display:flex;align-items:center;gap:7px;min-width:140px}
.progress{height:7px;flex:1;background:var(--bg-alt);border-radius:20px;overflow:hidden;border:1px solid var(--border)}
.progress-fill{height:100%;background:linear-gradient(90deg,var(--primaire),var(--secondaire));border-radius:20px}
.score{font-size:10px;color:var(--muted)}
.duration{display:inline-block;padding:4px 9px;border-radius:20px;background:var(--bg-alt);border:1px solid var(--border);font-weight:800}
.empty-state{text-align:center;padding:45px 15px;color:var(--muted)}
.empty-state div{font-size:35px;margin-bottom:10px}
.empty-state h3{font-size:14px;color:var(--text);margin-bottom:5px}
.empty-state p{font-size:12px}
.alert{padding:10px 14px;border-radius:9px;font-weight:700}
.alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success)}
.alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error)}
.page-footer{display:flex;justify-content:space-between;gap:10px;padding:5px 2px;color:var(--muted);font-size:11px}
@media(max-width:1200px){.kpi-grid{grid-template-columns:repeat(2,minmax(0,1fr))}}
@media(max-width:1050px){.dashboard-grid,.charts-grid{grid-template-columns:1fr}.table-container{max-height:none}}
@media(max-width:700px){.header-actions{margin-left:0}.page-footer{flex-direction:column}.hrow{grid-template-columns:90px 1fr 36px}}
@media(max-width:450px){.kpi-grid{grid-template-columns:1fr}.filters-row{align-items:stretch}.filter-field{flex:1 1 100%}}
@media print{.filters-section,.alert{display:none}}
""");
        out.println("</style>");
    }

    /** Valeur d'une clé de thème, avec repli si elle est absente. */
    private static String themeVal(ThemeConfig cfg, String cle, String defaut) {
        try {
            String v = cfg.get(cle);
            return (v == null || v.isBlank()) ? defaut : v;
        } catch (RuntimeException e) {
            return defaut;
        }
    }

    private static String buildCssVars(ThemeDefined theme) {
        ThemeConfig cfg = theme.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = themeVal(cfg, "primary", "#2563eb");
        String accent  = themeVal(cfg, "accent", "#14b8a6");
        String textOnP = themeVal(cfg, "text-on-primary", "#ffffff");

        return "color-scheme:" + (dark ? "dark" : "light") + ";"
                + "--primaire:" + primary + ";"
                + "--primaire-fonce:" + ThemeConfig.assombrir(primary, 0.25) + ";"
                + "--primaire-ombre:" + ThemeConfig.assombrir(primary, 0.40) + ";"
                + "--primaire-leger:"
                + (dark ? ThemeConfig.assombrir(primary, 0.70)
                        : ThemeConfig.eclaircir(primary, 0.88)) + ";"
                + "--secondaire:" + accent + ";"
                + "--success:" + themeVal(cfg, "success", "#16a34a") + ";"
                + "--success-subtle:" + themeVal(cfg, "success-subtle", "#dcfce7") + ";"
                + "--success-active:" + themeVal(cfg, "success-active", "#166534") + ";"
                + "--error:" + themeVal(cfg, "error", "#dc2626") + ";"
                + "--error-subtle:" + themeVal(cfg, "error-subtle", "#fee2e2") + ";"
                + "--error-active:" + themeVal(cfg, "error-active", "#991b1b") + ";"
                + "--warning:" + themeVal(cfg, "warning", "#f59e0b") + ";"
                + "--warning-subtle:" + themeVal(cfg, "warning-subtle", "#fef3c7") + ";"
                + "--warning-active:" + themeVal(cfg, "warning-active", "#92400e") + ";"
                + "--bg:" + themeVal(cfg, "background", "#ffffff") + ";"
                + "--bg-alt:" + themeVal(cfg, "background-alt", "#f1f5f9") + ";"
                + "--card:" + themeVal(cfg, "card-bg", "#ffffff") + ";"
                + "--text:" + themeVal(cfg, "text-primary", "#0f172a") + ";"
                + "--muted:" + themeVal(cfg, "text-secondary", "#64748b") + ";"
                + "--border:" + themeVal(cfg, "border", "#e2e8f0") + ";"
                + "--text-on-primary:" + textOnP + ";"
                + "--thead-bg:" + ThemeConfig.assombrir(primary, 0.30) + ";"
                + "--thead-text:" + textOnP + ";"
                + "--shadow:" + themeVal(cfg, "shadow", "rgba(15,23,42,.12)") + ";";
    }

    // =========================================================
    // JAVASCRIPT
    // =========================================================

    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("""
(function(){
'use strict';
var D = window.DASH || {techniciens:[], types:[], mois:[], total:0};
var PAL = ['#6366f1','#14b8a6','#f59e0b','#ef4444','#8b5cf6','#0ea5e9','#22c55e','#ec4899','#f97316','#64748b'];
var NS = 'http://www.w3.org/2000/svg';

function el(n, a){ var e = document.createElementNS(NS, n); for(var k in a){ e.setAttribute(k, a[k]); } return e; }
function pct(v, t){ return t > 0 ? Math.round(v * 1000 / t) / 10 : 0; }
function txt(s){ return document.createTextNode(s); }

/* ---------- Donut interactif ---------- */
function donut(boxId, legId, items, unite){
  var box = document.getElementById(boxId), leg = document.getElementById(legId);
  if(!box || !leg) return;
  var total = items.reduce(function(s, i){ return s + i.valeur; }, 0);
  if(!total){
    box.innerHTML = '<div class="chart-empty">Aucune donnée</div>';
    return;
  }
  var R = 70, C = 2 * Math.PI * R;
  var svg = el('svg', {viewBox:'0 0 200 200', 'class':'donut'});
  svg.appendChild(el('circle', {cx:100, cy:100, r:R, fill:'none', 'class':'donut-track', 'stroke-width':26}));
  var g = el('g', {transform:'rotate(-90 100 100)'});
  svg.appendChild(g);

  var num = el('text', {x:100, y:104, 'class':'donut-num'});
  var lbl = el('text', {x:100, y:124, 'class':'donut-lbl'});
  num.appendChild(txt(String(total)));
  lbl.appendChild(txt(unite));
  svg.appendChild(num);
  svg.appendChild(lbl);

  var slices = [], rows = [], debut = 0;
  var gap = items.length > 1 ? 2.5 : 0;

  items.forEach(function(it, i){
    var len = it.valeur / total * C;
    var couleur = PAL[i % PAL.length];
    var c = el('circle', {cx:100, cy:100, r:R, 'class':'donut-slice', stroke:couleur,
      'stroke-width':26, 'stroke-dasharray':'0 ' + C, 'stroke-dashoffset':-debut});
    var t = el('title', {});
    t.appendChild(txt(it.label + ' : ' + it.valeur + ' (' + pct(it.valeur, total) + ' %)'));
    c.appendChild(t);
    g.appendChild(c);
    slices.push(c);

    var li = document.createElement('li');
    li.innerHTML = '<span class="dot"></span><span class="nm"></span><span class="vl"></span><span class="pc"></span>';
    li.querySelector('.dot').style.background = couleur;
    li.querySelector('.nm').textContent = it.label;
    li.querySelector('.nm').title = it.label;
    li.querySelector('.vl').textContent = it.valeur;
    li.querySelector('.pc').textContent = pct(it.valeur, total) + ' %';
    leg.appendChild(li);
    rows.push(li);

    (function(idx, longueur){
      setTimeout(function(){
        slices[idx].setAttribute('stroke-dasharray', Math.max(longueur - gap, 0.5) + ' ' + C);
      }, 80 + idx * 90);
    })(i, len);

    function on(){
      box.classList.add('has-hover'); leg.classList.add('has-hover');
      slices[i].classList.add('on'); rows[i].classList.add('on');
      num.textContent = String(it.valeur);
      lbl.textContent = (it.label.length > 20 ? it.label.slice(0, 19) + '…' : it.label) + ' · ' + pct(it.valeur, total) + ' %';
    }
    function off(){
      box.classList.remove('has-hover'); leg.classList.remove('has-hover');
      slices[i].classList.remove('on'); rows[i].classList.remove('on');
      num.textContent = String(total);
      lbl.textContent = unite;
    }
    c.addEventListener('mouseenter', on); c.addEventListener('mouseleave', off);
    li.addEventListener('mouseenter', on); li.addEventListener('mouseleave', off);
    debut += len;
  });
  box.appendChild(svg);
}

/* Regroupe au-delà de n éléments dans « Autres » */
function regrouper(liste, n){
  if(liste.length <= n) return liste;
  var tete = liste.slice(0, n - 1);
  var reste = liste.slice(n - 1).reduce(function(s, i){ return s + i.valeur; }, 0);
  tete.push({label:'Autres', valeur:reste});
  return tete;
}

/* ---------- 1. Donut : activités par technicien ---------- */
var techItems = D.techniciens.map(function(t){ return {label:t.nom, valeur:t.total}; });
donut('donutTech', 'legendTech', regrouper(techItems, 8), 'participations');

/* ---------- 2. Donut : types d'activité ---------- */
donut('donutType', 'legendType', regrouper(D.types, 8), 'activités');

/* ---------- 3. Barres horizontales : classement ---------- */
(function(){
  var box = document.getElementById('barsTech');
  if(!box) return;
  var liste = D.techniciens.slice(0, 10);
  if(!liste.length){ box.innerHTML = '<div class="chart-empty">Aucun technicien à afficher</div>'; return; }
  var max = 1;
  liste.forEach(function(t){ if(t.total > max) max = t.total; });

  liste.forEach(function(t, i){
    var row = document.createElement('div');
    row.className = 'hrow';
    row.innerHTML = '<span class="hname"></span><div class="htrack"><div class="hseg f"></div><div class="hseg a"></div></div><span class="hval"></span>';
    row.querySelector('.hname').textContent = t.nom;
    row.querySelector('.hname').title = t.nom;
    row.querySelector('.hval').textContent = t.total;
    row.querySelector('.htrack').title = t.nom + ' : ' + t.formations + ' formation(s), ' + (t.total - t.formations) + ' autre(s)';
    box.appendChild(row);
    var f = row.querySelector('.hseg.f'), a = row.querySelector('.hseg.a');
    setTimeout(function(){
      f.style.width = (t.formations / max * 100) + '%';
      a.style.width = ((t.total - t.formations) / max * 100) + '%';
    }, 80 + i * 70);
  });
})();

/* ---------- 4. Colonnes : activités par mois ---------- */
(function(){
  var box = document.getElementById('colsMois');
  if(!box) return;
  if(!D.mois.length){ box.innerHTML = '<div class="chart-empty">Aucune date d\\u2019activité</div>'; return; }
  var max = 1;
  D.mois.forEach(function(m){ if(m.valeur > max) max = m.valeur; });
  D.mois.forEach(function(m, i){
    var w = document.createElement('div');
    w.className = 'colwrap';
    w.innerHTML = '<span class="colval"></span><div class="colbar"></div><span class="collbl"></span>';
    w.querySelector('.colval').textContent = m.valeur > 0 ? m.valeur : '';
    w.querySelector('.collbl').textContent = m.label;
    w.querySelector('.colbar').title = m.label + ' : ' + m.valeur + ' activité(s)';
    box.appendChild(w);
    var bar = w.querySelector('.colbar');
    setTimeout(function(){ bar.style.height = (m.valeur / max * 100 * 0.78) + '%'; }, 80 + i * 55);
  });
})();

/* ---------- Filtres, recherche, plein écran ---------- */
document.addEventListener('DOMContentLoaded', function(){
  var form = document.getElementById('dashFiltersForm');
  document.querySelectorAll('.auto-submit').forEach(function(s){
    s.addEventListener('change', function(){ if(form) form.submit(); });
  });

  var search = document.getElementById('searchInput');
  if(search){
    search.addEventListener('input', function(){
      var q = search.value.trim().toLowerCase();
      function filtrer(selecteur, badgeId, suffixe){
        var n = 0;
        document.querySelectorAll(selecteur).forEach(function(row){
          var ok = !q || (row.getAttribute('data-search') || '').indexOf(q) > -1;
          row.style.display = ok ? '' : 'none';
          if(ok) n++;
        });
        var b = document.getElementById(badgeId);
        if(b) b.textContent = n + ' ' + suffixe;
      }
      filtrer('#techTable tbody tr', 'techCount', 'technicien(s)');
      filtrer('#actTable tbody tr', 'actCount', 'activité(s)');
    });
  }

  var fs = document.getElementById('fullscreenBtn');
  var cont = document.getElementById('appContainer');
  if(fs && cont){
    fs.addEventListener('click', function(){
      if(!document.fullscreenElement){
        if(cont.requestFullscreen) cont.requestFullscreen().catch(function(){});
      } else if(document.exitFullscreen){
        document.exitFullscreen().catch(function(){});
      }
    });
  }

  document.querySelectorAll('[data-auto-hide]').forEach(function(e){
    var d = parseInt(e.getAttribute('data-auto-hide'), 10) || 5000;
    setTimeout(function(){ e.style.display = 'none'; }, d);
  });
});
})();
""");
        out.println("</script>");
    }

    // =========================================================
    // THÈME
    // =========================================================

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance()
                .getDataSource().getConnection()) {

            ThemeConfig config = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(config);

        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Impossible de charger le thème utilisateur", e);
            return ThemeDefined.parDefaut();
        }
    }

    // =========================================================
    // UTILITAIRES
    // =========================================================

    private String formatPeriode(LocalDate debut, LocalDate fin) {
        if (debut == null && fin == null) return "—";
        if (fin == null) return debut.toString();
        if (debut == null) return fin.toString();
        if (debut.equals(fin)) return debut.toString();
        return debut + " → " + fin;
    }

    private String selected(String valeur, String filtre) {
        return filtre != null && valeur.equalsIgnoreCase(filtre) ? "selected" : "";
    }

    private String trimOrNull(String valeur) {
        if (valeur == null) return null;
        String r = valeur.trim();
        return r.isEmpty() ? null : r;
    }

    private String safe(String valeur, String defaut) {
        return valeur == null || valeur.isBlank() ? defaut : valeur;
    }

    private String esc(String valeur) {
        if (valeur == null) return "";
        return valeur.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String encode(String valeur) {
        if (valeur == null) return "";
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }

    // =========================================================
    // SÉCURITÉ HTTP, ERREURS, REDIRECTION
    // =========================================================

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control",
                "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    private void redirectTo(HttpServletRequest request,
                            HttpServletResponse response,
                            String path) throws IOException {

        if (path == null || path.isEmpty()) path = "/";
        if (!path.startsWith("/")) path = "/" + path;

        String ctx = request.getContextPath() == null ? "" : request.getContextPath();

        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(response.encodeRedirectURL(ctx + path));
    }

    private void afficherErreurHtml(HttpServletResponse response) {
        try {
            if (response.isCommitted()) return;

            response.reset();
            appliquerHeadersSecurite(response);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("text/html;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                out.println("<!DOCTYPE html><html lang=\"fr\"><head>"
                        + "<meta charset=\"UTF-8\"><title>Erreur</title></head><body>"
                        + "<h2>Une erreur est survenue</h2>"
                        + "<p>Le dashboard n'a pas pu être chargé.</p></body></html>");
            }
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Impossible d'afficher la page d'erreur", e);
        }
    }
}