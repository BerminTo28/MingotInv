import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Dashboard des réaménagements par ministère.
 *
 * Vue consolidée : cédé / reçu / net / nb transferts / INTRA / INTER / ratio
 * pour chaque ministère, avec drill-down sur le détail des réaménagements.
 */
@WebServlet("/dashboard-reamenagements")
public class DashboardReamenagementServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(DashboardReamenagementServlet.class.getName());

    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String TYPE_TOUS  = "Tous";
    private static final String MES_MONTANT = "Montant transféré";
    private static final String MES_NOMBRE  = "Nombre de transferts";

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

            // ---------- Données ----------
            List<Reamenagement> raw = new ReamenagementData().findAll();
            List<Reamenagement> toutes = raw != null ? raw : new ArrayList<>();

            List<Investissement> rawInvs = new InvestissementData().findByCriteres(null, null, null, null, null);
            List<Investissement> invs = rawInvs != null ? rawInvs : new ArrayList<>();

            // projetId -> entité
            Map<String, Integer> entiteParProjet = new HashMap<>();
            for (Investissement i : invs) {
                if (i == null || i.getProjetId() == null || i.getEntite() <= 0) continue;
                entiteParProjet.putIfAbsent(i.getProjetId().trim(), i.getEntite());
            }

            // Catalogue sigles
            Map<String, String> sigles = new LinkedHashMap<>();
            if (Constantes.CODE_TO_SIGLE != null) {
                for (Map.Entry<String, String> e : Constantes.CODE_TO_SIGLE.entrySet()) {
                    String s = e.getValue();
                    sigles.put(e.getKey(), (s == null || s.isBlank()) ? e.getKey() : s);
                }
            }
            for (Integer e : new TreeSet<>(entiteParProjet.values())) {
                sigles.putIfAbsent(DashboardReamenagementOthers.code4(e), DashboardReamenagementOthers.code4(e));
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

            // ---------- Paramètres ----------
            String exercice = DashboardReamenagementOthers.trimOrEmpty(request.getParameter("exercice"));
            if (!exercice.isEmpty() && !exOptions.containsKey(exercice)) exercice = "";

            String type = DashboardReamenagementOthers.trimOrEmpty(request.getParameter("type"));
            if (!"INTRA".equals(type) && !"INTER".equals(type)) type = TYPE_TOUS;
            String mesure = DashboardReamenagementOthers.trimOrEmpty(request.getParameter("mesure"));
            if (!MES_NOMBRE.equals(mesure)) mesure = MES_MONTANT;

            String q = DashboardReamenagementOthers.trimOrEmpty(request.getParameter("q")).toLowerCase();

            // ---------- Filtrage ----------
            List<Reamenagement> filtres = new ArrayList<>();
            for (Reamenagement r : toutes) {
                if (r == null) continue;
                String t = GraphiqueOthers.typeOf(r);
                if (!TYPE_TOUS.equals(type) && !type.equals(t)) continue;
                if (!exercice.isEmpty() && !exercice.equals(DashboardReamenagementOthers.trimOrEmpty(r.getExerciceFiscal()))) continue;
                filtres.add(r);
            }

            // ---------- Agrégation par ministère ----------
            // On agrège cédé/reçu par code ministère, et on garde le détail par ministère.
            Map<String, UIDashboardReamenagement.MinRow> map = new LinkedHashMap<>();
            Map<String, List<UIDashboardReamenagement.DetailRow>> details = new LinkedHashMap<>();

            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE);

            long totalCede = 0, totalRecu = 0;
            int  totalNb = 0;
            Set<String> minsConcernes = new HashSet<>();

            for (Reamenagement r : filtres) {
                Integer es = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdSource());
                Integer ed = GraphiqueOthers.entiteDe(entiteParProjet, r.getProjetIdDestination());
                String codeS = es != null ? DashboardReamenagementOthers.code4(es) : "";
                String codeD = ed != null ? DashboardReamenagementOthers.code4(ed) : "";

                long m = r.getMontantTotalTransfert();
                String t = GraphiqueOthers.typeOf(r);
                boolean intra = "INTRA".equals(t);

                // Détail à ajouter aux deux ministères concernés
                UIDashboardReamenagement.DetailRow det = new UIDashboardReamenagement.DetailRow();
                Object d = r.getDateCreation();
                det.date = (d instanceof java.util.Date) ? sdf.format((java.util.Date) d) : (d == null ? "-" : String.valueOf(d));
                det.exercice = DashboardReamenagementOthers.safe(r.getExerciceFiscal(), "-");
                det.type = t;
                det.projetSource = DashboardReamenagementOthers.safe(r.getProjetIdSource(), "-");
                det.alineaSource = r.getAlineaSource() > 0 ? String.valueOf(r.getAlineaSource()) : "-";
                det.projetDest = DashboardReamenagementOthers.safe(r.getProjetIdDestination(), "-");
                det.alineaDest = alineaDestResume(r);
                det.montant = m;
                det.motif = DashboardReamenagementOthers.safe(r.getMotif(), "-");

                // Côté source (cédé)
                if (!codeS.isEmpty()) {
                    minsConcernes.add(codeS);
                    UIDashboardReamenagement.MinRow row = map.computeIfAbsent(codeS,
                            k -> newRow(k, sigles));
                    row.cede += m;
                    row.nbTransferts++;
                    if (intra) row.nbIntra++; else row.nbInter++;
                    details.computeIfAbsent(codeS, k -> new ArrayList<>()).add(det);
                    totalCede += m;
                }

                // Côté destination (reçu) — éviter double comptage si INTRA même ministère
                if (!codeD.isEmpty() && !codeD.equals(codeS)) {
                    minsConcernes.add(codeD);
                    UIDashboardReamenagement.MinRow row = map.computeIfAbsent(codeD,
                            k -> newRow(k, sigles));
                    row.recu += m;
                    if (!codeS.isEmpty()) row.nbTransferts++;
                    if (intra) row.nbIntra++; else row.nbInter++;
                    details.computeIfAbsent(codeD, k -> new ArrayList<>()).add(det);
                    totalRecu += m;
                } else if (!codeD.isEmpty() && codeD.equals(codeS)) {
                    // INTRA même ministère : le reçu est déjà dans le même row, on ajoute juste au total reçu
                    UIDashboardReamenagement.MinRow row = map.get(codeD);
                    if (row != null) row.recu += m;
                    totalRecu += m;
                }

                totalNb++;
            }

            // Allocations par ministère
            Map<String, Long> allocationsParMin = new HashMap<>();
            for (Investissement i : invs) {
                if (i == null || i.getEntite() <= 0) continue;
                String code = DashboardReamenagementOthers.code4(i.getEntite());
                allocationsParMin.merge(code, i.getTtAllocations(), Long::sum);
            }

            // Finalisation
            for (UIDashboardReamenagement.MinRow row : map.values()) {
                row.allocations = allocationsParMin.getOrDefault(row.code, 0L);
                row.net = row.recu - row.cede;
                row.ratio = row.allocations > 0 ? (row.cede + row.recu) * 100.0 / row.allocations : 0;
                if (row.nbIntra + row.nbInter > row.nbTransferts) {
                    // cas INTRA même ministère : nbTransferts a été incrémenté 2x côté source/dest
                    // on garde le max cohérent
                }
            }

            // Filtre recherche q
            List<UIDashboardReamenagement.MinRow> rows = new ArrayList<>(map.values());
            if (!q.isEmpty()) {
                rows.removeIf(r -> !(r.libelle.toLowerCase().contains(q) || r.code.toLowerCase().contains(q)));
            }
            // Tri par cédé+reçu décroissant
            rows.sort(Comparator.comparingLong((UIDashboardReamenagement.MinRow r) -> r.cede + r.recu).reversed());

            // ---------- JSON pour Chart.js ----------
            List<String> cedeLabels = new ArrayList<>();
            List<Long>   cedeValues = new ArrayList<>();
            List<String> recuLabels = new ArrayList<>();
            List<Long>   recuValues = new ArrayList<>();
            List<String> netLabels  = new ArrayList<>();
            List<Long>   netValues  = new ArrayList<>();

            List<UIDashboardReamenagement.MinRow> byCede = new ArrayList<>(map.values());
            byCede.sort(Comparator.comparingLong((UIDashboardReamenagement.MinRow r) -> r.cede).reversed());
            for (int i = 0; i < Math.min(10, byCede.size()); i++) {
                UIDashboardReamenagement.MinRow r = byCede.get(i);
                if (r.cede <= 0) break;
                cedeLabels.add(DashboardReamenagementOthers.truncate(r.libelle, 28));
                cedeValues.add(r.cede);
            }

            List<UIDashboardReamenagement.MinRow> byRecu = new ArrayList<>(map.values());
            byRecu.sort(Comparator.comparingLong((UIDashboardReamenagement.MinRow r) -> r.recu).reversed());
            for (int i = 0; i < Math.min(10, byRecu.size()); i++) {
                UIDashboardReamenagement.MinRow r = byRecu.get(i);
                if (r.recu <= 0) break;
                recuLabels.add(DashboardReamenagementOthers.truncate(r.libelle, 28));
                recuValues.add(r.recu);
            }

            List<UIDashboardReamenagement.MinRow> byNet = new ArrayList<>(map.values());
            byNet.sort(Comparator.comparingLong((UIDashboardReamenagement.MinRow r) -> Math.abs(r.net)).reversed());
            for (int i = 0; i < Math.min(12, byNet.size()); i++) {
                UIDashboardReamenagement.MinRow r = byNet.get(i);
                netLabels.add(DashboardReamenagementOthers.truncate(r.libelle, 28));
                netValues.add(r.net);
            }

            Map<String, String> jRoot = new LinkedHashMap<>();
            jRoot.put("cedeLabels", DashboardReamenagementOthers.jsonStrings(cedeLabels));
            jRoot.put("cedeValues", DashboardReamenagementOthers.jsonNumbers(cedeValues));
            jRoot.put("recuLabels", DashboardReamenagementOthers.jsonStrings(recuLabels));
            jRoot.put("recuValues", DashboardReamenagementOthers.jsonNumbers(recuValues));
            jRoot.put("netLabels",  DashboardReamenagementOthers.jsonStrings(netLabels));
            jRoot.put("netValues",  DashboardReamenagementOthers.jsonNumbers(netValues));

            // ---------- Rendu ----------
            ThemeDefined theme = DashboardReamenagementOthers.resolveTheme(currentUser);
            ThemeConfig cfg = theme.toThemeConfig();
            String ctx = request.getContextPath();

            response.setContentType("text/html;charset=UTF-8");
            try (PrintWriter out = response.getWriter()) {
                UIDashboardReamenagement.render(
                        out, theme, cfg, ctx, currentUser,
                        rows, details,
                        q, exercice, type, mesure,
                        exOptions,
                        DashboardReamenagementOthers.jsonObject(jRoot),
                        totalCede, totalRecu, totalNb, minsConcernes.size());
            }

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "DashboardReamenagementServlet ERREUR", t);
            try {
                if (!response.isCommitted()) {
                    response.reset();
                    response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                    response.setContentType("text/html;charset=UTF-8");
                    try (PrintWriter out = response.getWriter()) {
                        out.println("<h1>Erreur</h1>");
                        out.println("<pre>" + DashboardReamenagementOthers.esc(t.getMessage()) + "</pre>");
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    private static UIDashboardReamenagement.MinRow newRow(String code, Map<String, String> sigles) {
        UIDashboardReamenagement.MinRow r = new UIDashboardReamenagement.MinRow();
        r.code = code;
        r.libelle = sigles.getOrDefault(code, code);
        return r;
    }

    private static String alineaDestResume(Reamenagement r) {
        if (r == null || r.getLignes() == null || r.getLignes().isEmpty()) return "-";
        StringBuilder sb = new StringBuilder();
        for (ReamenagementLigne l : r.getLignes()) {
            if (l == null || !l.isDest()) continue;
            if (sb.length() > 0) sb.append(", ");
            sb.append(l.getAlineaId());
        }
        return sb.length() == 0 ? "-" : sb.toString();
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
}