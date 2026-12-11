import java.io.IOException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/graphique")
public class GraphiqueServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(GraphiqueServlet.class.getName());

    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String NONE = null;

    public static final int TOP_N = 10;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            // ---------- Session ----------
            HttpSession session = request.getSession(false);
            User currentUser = null;
            Acces currentAcces = null;
            if (session != null) {
                currentUser = (User) session.getAttribute(SESS_USER);
                currentAcces = (Acces) session.getAttribute(SESS_ACCES);
            }
            if (currentUser == null || currentAcces == null || !currentAcces.isAccesConnexion()) {
                response.sendRedirect(request.getContextPath() + "/?error=Session+expiree");
                return;
            }

            // ---------- Données brutes ----------
            List<Reamenagement> rawReams = new ReamenagementData().findAll();
            final List<Reamenagement> toutes = (rawReams != null) ? rawReams : new ArrayList<>();

            List<Investissement> rawInvs = new InvestissementData().findByCriteres(NONE, NONE, NONE, NONE, NONE);
            final List<Investissement> invs = (rawInvs != null) ? rawInvs : new ArrayList<>();

            // projetId -> entité (ministère)
            Map<String, Integer> entiteParProjet = new HashMap<>();
            for (Investissement i : invs) {
                if (i == null || i.getProjetId() == null || i.getEntite() <= 0) continue;
                entiteParProjet.putIfAbsent(i.getProjetId().trim(), i.getEntite());
            }

            // ---------- Catalogue de TOUS les ministères / entités ----------
            Map<String, String> sigles = new LinkedHashMap<>();
            if (Constantes.CODE_TO_SIGLE != null) {
                for (Map.Entry<String, String> e : Constantes.CODE_TO_SIGLE.entrySet()) {
                    String s = e.getValue();
                    sigles.put(e.getKey(), (s == null || s.isBlank()) ? e.getKey() : s);
                }
            }
            for (Integer e : new TreeSet<>(entiteParProjet.values())) {
                sigles.putIfAbsent(GraphiqueOthers.code4(e), GraphiqueOthers.code4(e));
            }
            List<Map.Entry<String, String>> minList = new ArrayList<>(sigles.entrySet());
            minList.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getValue(), b.getValue()));

            Map<String, String> minOptions = new LinkedHashMap<>();
            minOptions.put("", "Tous les ministères / entités");
            for (Map.Entry<String, String> e : minList) {
                minOptions.put(e.getKey(), e.getValue() + " (" + e.getKey() + ")");
            }

            // ---------- Exercices ----------
            TreeSet<String> exercicesAsc = new TreeSet<>();
            for (Reamenagement r : toutes) {
                if (r != null && r.getExerciceFiscal() != null && !r.getExerciceFiscal().isBlank()) {
                    exercicesAsc.add(r.getExerciceFiscal().trim());
                }
            }
            Map<String, String> exOptions = new LinkedHashMap<>();
            exOptions.put("", "Tous les exercices");
            for (String ex : exercicesAsc.descendingSet()) exOptions.put(ex, ex);

            Map<String, String> typeOptions = new LinkedHashMap<>();
            typeOptions.put(GraphiqueOthers.TYPE_TOUS, "Tous (INTRA + INTER)");
            typeOptions.put("INTRA", "INTRA : même projet");
            typeOptions.put("INTER", "INTER : entre projets");

            Map<String, String> mesureOptions = new LinkedHashMap<>();
            mesureOptions.put(GraphiqueOthers.MES_MONTANT, GraphiqueOthers.MES_MONTANT);
            mesureOptions.put(GraphiqueOthers.MES_NOMBRE, GraphiqueOthers.MES_NOMBRE);

            // ---------- Paramètres validés (liste blanche) ----------
            final String ministere = GraphiqueOthers.whitelist(GraphiqueOthers.trimOrEmpty(request.getParameter("ministere")), minOptions.keySet(), "");
            final String exercice  = GraphiqueOthers.whitelist(GraphiqueOthers.trimOrEmpty(request.getParameter("exercice")), exOptions.keySet(), "");
            final String type      = GraphiqueOthers.whitelist(request.getParameter("type"), typeOptions.keySet(), GraphiqueOthers.TYPE_TOUS);
            final String mesure    = GraphiqueOthers.whitelist(request.getParameter("mesure"), mesureOptions.keySet(), GraphiqueOthers.MES_MONTANT);
            final boolean count    = GraphiqueOthers.MES_NOMBRE.equals(mesure);
            final Integer ministereInt = GraphiqueOthers.parseIntOrNull(ministere);

            // ---------- Filtrage ----------
            List<Reamenagement> baseTrend = new ArrayList<>(); // ministère + type, toutes années
            List<Reamenagement> filtres = new ArrayList<>();   // + exercice
            for (Reamenagement r : toutes) {
                if (r == null) continue;
                if (!GraphiqueOthers.TYPE_TOUS.equals(type) && !type.equals(GraphiqueOthers.typeOf(r))) continue;
                Integer es = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdSource());
                Integer ed = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdDestination());
                if (ministereInt != null && !ministereInt.equals(es) && !ministereInt.equals(ed)) continue;
                baseTrend.add(r);
                if (exercice.isEmpty() || exercice.equals(GraphiqueOthers.trimOrEmpty(r.getExerciceFiscal()))) filtres.add(r);
            }

            // ---------- Agrégations ----------
            Map<String, Double> trend = new TreeMap<>();
            for (Reamenagement r : baseTrend) {
                String k = GraphiqueOthers.trimOrEmpty(r.getExerciceFiscal());
                trend.merge(k.isEmpty() ? "N/D" : k, GraphiqueOthers.poids(count, r.getMontantTotalTransfert()), Double::sum);
            }

            Map<String, Double> typeMap = new LinkedHashMap<>();
            typeMap.put("INTRA", 0.0);
            typeMap.put("INTER", 0.0);
            Map<String, Double> cedeMin = new LinkedHashMap<>();
            Map<String, Double> recuMin = new LinkedHashMap<>();
            Map<Integer, Double> cedeAl = new LinkedHashMap<>();
            Map<Integer, Double> recuAl = new LinkedHashMap<>();
            Map<Integer, Double> articleCede = new LinkedHashMap<>();
            Map<String, Double> projets = new LinkedHashMap<>();
            Set<String> minsConcernes = new HashSet<>();
            long total = 0, totalInter = 0;

            for (Reamenagement r : filtres) {
                long m = r.getMontantTotalTransfert();
                double w = GraphiqueOthers.poids(count, m);
                String t = GraphiqueOthers.typeOf(r);
                typeMap.merge(t, w, Double::sum);
                total += m;
                if ("INTER".equals(t)) totalInter += m;

                Integer es = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdSource());
                Integer ed = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdDestination());
                if (es != null) minsConcernes.add(GraphiqueOthers.code4(es));
                if (ed != null) minsConcernes.add(GraphiqueOthers.code4(ed));

                // Avec un filtre ministère : on ne garde que son côté (source ou destination)
                boolean okS = ministereInt == null || ministereInt.equals(es);
                boolean okD = ministereInt == null || ministereInt.equals(ed);

                if (okS) {
                    cedeMin.merge(es == null ? "" : GraphiqueOthers.code4(es), w, Double::sum);
                    String p = GraphiqueOthers.trimOrEmpty(r.getProjetIdSource());
                    projets.merge(p.isEmpty() ? "N/D" : p, w, Double::sum);
                }
                if (okD) {
                    recuMin.merge(ed == null ? "" : GraphiqueOthers.code4(ed), w, Double::sum);
                }

                if (r.getLignes() != null) {
                    for (ReamenagementLigne l : r.getLignes()) {
                        if (l == null) continue;
                        double lw = count ? 1.0 : (double) l.getMontant();
                        if (l.isSource() && okS) {
                            cedeAl.merge(l.getAlineaId(), lw, Double::sum);
                            articleCede.merge(l.getAlineaId() / 100, lw, Double::sum);
                        } else if (l.isDest() && okD) {
                            recuAl.merge(l.getAlineaId(), lw, Double::sum);
                        }
                    }
                }
            }

            int nb = filtres.size();
            long totalIntra = total - totalInter;
            long moyenne = nb > 0 ? total / nb : 0;
            double partInter = total > 0 ? totalInter * 100.0 / total : 0;

            long allocations = invs.stream()
                    .filter(i -> i != null
                            && (ministereInt == null || i.getEntite() == ministereInt)
                            && (exercice.isEmpty() || exercice.equals(GraphiqueOthers.trimOrEmpty(i.getExerciceFiscal()))))
                    .mapToLong(Investissement::getTtAllocations)
                    .sum();
            double ratioAlloc = allocations > 0 ? total * 100.0 / allocations : 0;

            // ---------- Séries des graphiques ----------
            List<String> trendLabels = new ArrayList<>(trend.keySet());
            List<Double> trendValues = new ArrayList<>(trend.values());

            List<String> minKeys = GraphiqueOthers.topKeys(cedeMin, recuMin, TOP_N);
            List<String> minLabels = new ArrayList<>();
            for (String k : minKeys) minLabels.add(GraphiqueOthers.truncate(GraphiqueOthers.libelleMin(sigles, k), 30));

            List<Integer> alKeys = GraphiqueOthers.topKeys(cedeAl, recuAl, TOP_N);
            List<String> alLabels = new ArrayList<>();
            for (Integer a : alKeys) alLabels.add(GraphiqueOthers.alineaLabel(a));

            List<Integer> artKeys = GraphiqueOthers.topKeys(articleCede, new HashMap<Integer, Double>(), 8);
            List<String> artLabels = new ArrayList<>();
            for (Integer a : artKeys) artLabels.add(GraphiqueOthers.articleLabel(a));

            List<String> projKeys = GraphiqueOthers.topKeys(projets, new HashMap<String, Double>(), 8);

            // ---------- Thème ----------
            ThemeDefined theme = GraphiqueOthers.resolveTheme(currentUser);
            ThemeConfig cfg = theme.toThemeConfig();
            List<String> palette = new ArrayList<>();
            for (String k : GraphiqueOthers.PALETTE_KEYS) palette.add(cfg.get(k));

            // ---------- JSON pour Chart.js ----------
            Map<String, String> jTrend = new LinkedHashMap<>();
            jTrend.put("labels", GraphiqueOthers.jsonStrings(trendLabels));
            jTrend.put("values", GraphiqueOthers.jsonNumbers(trendValues));
            jTrend.put("selected", "\"" + GraphiqueOthers.escapeJson(exercice) + "\"");

            double typeTotal = typeMap.values().stream().mapToDouble(Double::doubleValue).sum();
            Map<String, String> jType = new LinkedHashMap<>();
            jType.put("labels", GraphiqueOthers.jsonStrings(new ArrayList<>(typeMap.keySet())));
            jType.put("values", GraphiqueOthers.jsonNumbers(new ArrayList<>(typeMap.values())));
            jType.put("total", String.valueOf(typeTotal));

            Map<String, String> jMin = new LinkedHashMap<>();
            jMin.put("labels", GraphiqueOthers.jsonStrings(minLabels));
            jMin.put("cede", GraphiqueOthers.jsonNumbers(GraphiqueOthers.valuesFor(cedeMin, minKeys)));
            jMin.put("recu", GraphiqueOthers.jsonNumbers(GraphiqueOthers.valuesFor(recuMin, minKeys)));

            Map<String, String> jAl = new LinkedHashMap<>();
            jAl.put("labels", GraphiqueOthers.jsonStrings(alLabels));
            jAl.put("cede", GraphiqueOthers.jsonNumbers(GraphiqueOthers.valuesFor(cedeAl, alKeys)));
            jAl.put("recu", GraphiqueOthers.jsonNumbers(GraphiqueOthers.valuesFor(recuAl, alKeys)));

            Map<String, String> jArt = new LinkedHashMap<>();
            jArt.put("labels", GraphiqueOthers.jsonStrings(artLabels));
            jArt.put("values", GraphiqueOthers.jsonNumbers(GraphiqueOthers.valuesFor(articleCede, artKeys)));

            List<String> projLabels = new ArrayList<>();
            for (String p : projKeys) projLabels.add(GraphiqueOthers.truncate(p, 30));
            Map<String, String> jProj = new LinkedHashMap<>();
            jProj.put("labels", GraphiqueOthers.jsonStrings(projLabels));
            jProj.put("values", GraphiqueOthers.jsonNumbers(GraphiqueOthers.valuesFor(projets, projKeys)));

            Map<String, String> jRoot = new LinkedHashMap<>();
            jRoot.put("isCount", String.valueOf(count));
            jRoot.put("mesureLabel", "\"" + GraphiqueOthers.escapeJson(mesure) + "\"");
            jRoot.put("palette", GraphiqueOthers.jsonStrings(palette));
            jRoot.put("trend", GraphiqueOthers.jsonObject(jTrend));
            jRoot.put("type", GraphiqueOthers.jsonObject(jType));
            jRoot.put("ministere", GraphiqueOthers.jsonObject(jMin));
            jRoot.put("alinea", GraphiqueOthers.jsonObject(jAl));
            jRoot.put("article", GraphiqueOthers.jsonObject(jArt));
            jRoot.put("projets", GraphiqueOthers.jsonObject(jProj));

            // ---------- Données KPI ----------
            UIGraphique.KpiData kpiData = new UIGraphique.KpiData();
            kpiData.total = total;
            kpiData.totalIntra = totalIntra;
            kpiData.totalInter = totalInter;
            kpiData.moyenne = moyenne;
            kpiData.minsConcernes = minsConcernes.size();
            kpiData.partInter = partInter;
            kpiData.allocations = allocations;
            kpiData.ratioAlloc = ratioAlloc;
            kpiData.typeTotal = typeTotal;

            // ---------- Rendu ----------
            String ctx = request.getContextPath();
            boolean vide = filtres.isEmpty();

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                UIGraphique.render(out, theme, cfg, ctx, currentUser,
                        nb, vide,
                        ministere, exercice, type, mesure,
                        minOptions, exOptions, typeOptions, mesureOptions,
                        sigles, filtres, entiteParProjet, kpiData,
                        trendLabels, minKeys, alKeys, artKeys, projKeys, jRoot);
            }

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "GraphiqueServlet.doGet() ERREUR", t);
            afficherErreurHtml(response, t);
        }
    }

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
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
                    out.println("<h1>Erreur</h1>");
                    out.println("<pre>" + GraphiqueOthers.esc(t.getMessage()) + "</pre>");
                }
            }
        } catch (Exception ignored) { }
    }
}