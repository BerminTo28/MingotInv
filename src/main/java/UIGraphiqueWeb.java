import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-graphique-web")
public class UIGraphiqueWeb extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIGraphiqueWeb.class.getName());

    // ------------------------- CONSTANTES -------------------------
    private static final String PARAM_VARIABLE     = "variable";
    private static final String PARAM_GRAPHTYPE    = "graphType";
    private static final String PARAM_AGGREGATE    = "aggregate";
    private static final String PARAM_ANNEES       = "annees";
    private static final String PARAM_POUVOIRS     = "pouvoirs";
    private static final String PARAM_SECTEURS     = "secteurs";
    private static final String PARAM_ENTITES      = "entites";
    private static final String PARAM_DEPARTEMENTS = "departements";
    private static final String PARAM_BAILLEURS    = "bailleurs";
    private static final String PARAM_TYPES        = "types";

    private static final String DEFAULT_VARIABLE  = "Département";
    private static final String DEFAULT_GRAPHTYPE = "Diagramme à barres";
    private static final String DEFAULT_AGGREGATE = "Montant transféré";

    private static final Map<String, String> VARIABLE_COLUMN = new LinkedHashMap<>();
    static {
        VARIABLE_COLUMN.put("Département",       "departement");
        VARIABLE_COLUMN.put("Ministère (sigle)", "entite");
        VARIABLE_COLUMN.put("Article",           "alineaSource");
        VARIABLE_COLUMN.put("Année fiscale",     "exerciceFiscal");
        VARIABLE_COLUMN.put("Type de transfert", "typeReamenagement");
        VARIABLE_COLUMN.put("Bailleur",          "bailleur");
        VARIABLE_COLUMN.put("Pouvoir",           "pouvoir");
        VARIABLE_COLUMN.put("Secteur",           "secteur");
    }

    private static final Map<String, String> AGGREGATE_COLUMN = new LinkedHashMap<>();
    static {
        AGGREGATE_COLUMN.put("Montant transféré",     "montantTotalTransfert");
        AGGREGATE_COLUMN.put("Montant alloué",        "montantAlloue");
        AGGREGATE_COLUMN.put("Montant autorisé",      "montantAutorise");
        AGGREGATE_COLUMN.put("Montant engagé",        "montantEngage");
        AGGREGATE_COLUMN.put("Montant décaissé",      "montantDecaisse");
        AGGREGATE_COLUMN.put("Nombre de transferts",  "COUNT");
    }

    private final ReamenagementData  reamenagementData  = new ReamenagementData();
    private final InvestissementData investissementData = new InvestissementData();

    // ------------------------- SESSION -------------------------
    private boolean isSessionValid(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;
        User user = (User) session.getAttribute("currentUser");
        Acces acces = (Acces) session.getAttribute("currentAcces");
        return user != null && acces != null && acces.hasRead("rapports");
    }

    // ------------------------- THÈME -------------------------
    private ThemeDefined chargerTheme(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String userEmail = null;
        if (session != null) {
            User u = (User) session.getAttribute("currentUser");
            if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
                userEmail = u.getEmail();
            }
        }
        if (userEmail != null) {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                return ThemeCache.charger(conn, userEmail);
            } catch (SQLException e) {
                LOGGER.log(Level.FINE, "ThemeCache indisponible pour " + userEmail, e);
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    // ------------------------- CONFIG -------------------------
    private static class GraphConfig {
        final String variable;
        final String graphType;
        final String aggregate;
        final List<String> annees;
        final List<String> pouvoirs;
        final List<String> secteurs;
        final List<String> entites;
        final List<String> departements;
        final List<String> bailleurs;
        final List<String> types;

        GraphConfig(String variable, String graphType, String aggregate,
                    List<String> annees, List<String> pouvoirs, List<String> secteurs,
                    List<String> entites, List<String> departements,
                    List<String> bailleurs, List<String> types) {
            this.variable = variable;
            this.graphType = graphType;
            this.aggregate = aggregate;
            this.annees = annees;
            this.pouvoirs = pouvoirs;
            this.secteurs = secteurs;
            this.entites = entites;
            this.departements = departements;
            this.bailleurs = bailleurs;
            this.types = types;
        }
    }

    private GraphConfig extractConfig(HttpServletRequest request) {
        String variable = request.getParameter(PARAM_VARIABLE);
        String graphType = request.getParameter(PARAM_GRAPHTYPE);
        String aggregate = request.getParameter(PARAM_AGGREGATE);

        return new GraphConfig(
                variable != null ? variable : DEFAULT_VARIABLE,
                graphType != null ? graphType : DEFAULT_GRAPHTYPE,
                aggregate != null ? aggregate : DEFAULT_AGGREGATE,
                toList(request.getParameterValues(PARAM_ANNEES)),
                toList(request.getParameterValues(PARAM_POUVOIRS)),
                toList(request.getParameterValues(PARAM_SECTEURS)),
                toList(request.getParameterValues(PARAM_ENTITES)),
                toList(request.getParameterValues(PARAM_DEPARTEMENTS)),
                toList(request.getParameterValues(PARAM_BAILLEURS)),
                toList(request.getParameterValues(PARAM_TYPES))
        );
    }

    private List<String> toList(String[] array) {
        return (array == null) ? null : Arrays.asList(array);
    }


    private Map<String, List<Investissement>> chargerContexteProjets() {
        Map<String, List<Investissement>> ctx = new HashMap<>();
        List<Investissement> alineas = investissementData.findAllAlineas();
        if (alineas == null) return ctx;

        for (Investissement inv : alineas) {
            if (inv == null || inv.getProjetId() == null) continue;
            List<Investissement> contexte = ctx.computeIfAbsent(
                    inv.getProjetId(), k -> new ArrayList<>());
            boolean dejaPresent = contexte.stream()
                    .anyMatch(i -> Objects.equals(
                            Constantes.normalizeDepartmentCode(i.getDepartement()),
                            Constantes.normalizeDepartmentCode(inv.getDepartement())));
            if (!dejaPresent) {
                contexte.add(inv);
            }
        }
        return ctx;
    }

    private Investissement premierContexte(
            Map<String, List<Investissement>> ctx,
            String projetId) {
        if (ctx == null || projetId == null) return null;
        List<Investissement> contexte = ctx.get(projetId);
        return contexte == null || contexte.isEmpty()
                ? null : contexte.get(0);
    }

    private List<String> contexteDepartements(
            Map<String, List<Investissement>> ctx,
            String projetId) {
        if (ctx == null || projetId == null) return Collections.emptyList();
        return ctx.getOrDefault(projetId, Collections.emptyList()).stream()
                .map(i -> Constantes.getDepartementLibelle(
                        Constantes.normalizeDepartmentCode(i.getDepartement())))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    // ============================================================
    //  FILTRAGE
    // ============================================================
    private List<Reamenagement> filterData(List<Reamenagement> allData,
                                           GraphConfig cfg,
                                           Map<String, List<Investissement>> ctx) {
        if (allData == null) return new ArrayList<>();

        return allData.stream()
                .filter(r -> {
                    if (r == null) return false;
                    Investissement inv = premierContexte(
                            ctx, r.getProjetIdSource());

                    boolean matchAnnee = cfg.annees == null
                            || cfg.annees.contains(Objects.toString(r.getExerciceFiscal(), ""));

                    String typeLib = r.getType() != null ? r.getType().name() : "";
                    boolean matchType = cfg.types == null
                            || cfg.types.contains(typeLib);

                    String pouvoirLib = (inv != null)
                            ? Constantes.getPouvoirLibelle(inv.getPouvoir()) : null;
                    boolean matchPouvoir = cfg.pouvoirs == null
                            || (pouvoirLib != null && cfg.pouvoirs.contains(pouvoirLib));

                    String secteurLib = (inv != null)
                            ? Constantes.getSecteurLibelle(inv.getSecteur()) : null;
                    boolean matchSecteur = cfg.secteurs == null
                            || (secteurLib != null && cfg.secteurs.contains(secteurLib));

                    String sigle = (inv != null)
                            ? Constantes.getSigleFromCode(String.format("%04d", inv.getEntite()))
                            : null;
                    boolean matchEntite = cfg.entites == null
                            || (sigle != null && cfg.entites.contains(sigle));

                    boolean matchDepartement = cfg.departements == null
                            || contexteDepartements(ctx, r.getProjetIdSource())
                                    .stream()
                                    .anyMatch(cfg.departements::contains);

                    String bailleur = r.getTypeBailleur();
                    if ((bailleur == null || bailleur.isBlank()) && inv != null) {
                        if (inv.getBailleursMontants() != null && !inv.getBailleursMontants().isEmpty()) {
                            bailleur = inv.getBailleursMontants().get(0).getSigleBailleur();
                        }
                    }
                    boolean matchBailleur = cfg.bailleurs == null
                            || (bailleur != null && cfg.bailleurs.contains(bailleur));

                    return matchAnnee && matchType && matchPouvoir && matchSecteur
                            && matchEntite && matchDepartement && matchBailleur;
                })
                .collect(Collectors.toList());
    }

    // ============================================================
    //  AGRÉGATION
    // ============================================================
    private Map<String, Double> aggregateData(List<Reamenagement> data,
                                              GraphConfig cfg,
                                              Map<String, List<Investissement>> ctx) {
        Map<String, Double> result = new LinkedHashMap<>();
        if (data == null || data.isEmpty()) return result;

        String variableCol = VARIABLE_COLUMN.get(cfg.variable);
        String aggCol = AGGREGATE_COLUMN.get(cfg.aggregate);
        if (variableCol == null || aggCol == null) return result;

        Map<String, List<Reamenagement>> groups = new LinkedHashMap<>();
        for (Reamenagement r : data) {
            if (r == null) continue;
            List<Investissement> contexte = r.getProjetIdSource() == null
                    ? Collections.emptyList()
                    : ctx.getOrDefault(r.getProjetIdSource(), Collections.emptyList());

            if ("departement".equals(variableCol)) {
                if (contexte.isEmpty()) {
                    groups.computeIfAbsent("", k -> new ArrayList<>()).add(r);
                } else {
                    for (Investissement inv : contexte) {
                        String key = getValueForVariable(r, inv, variableCol);
                        if (key == null) key = "";
                        groups.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
                    }
                }
            } else {
                Investissement inv = contexte.isEmpty() ? null : contexte.get(0);
                String key = getValueForVariable(r, inv, variableCol);
                if (key == null) key = "";
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
            }
        }

        for (Map.Entry<String, List<Reamenagement>> entry : groups.entrySet()) {
            String label = transformKey(entry.getKey(), cfg.variable);
            if (label == null || label.isBlank()) label = "Non spécifié";

            double sum = 0.0;
            if ("COUNT".equals(aggCol)) {
                sum = entry.getValue().size();
            } else {
                for (Reamenagement r : entry.getValue()) {
                    sum += getAggregateValue(r, aggCol);
                }
            }
            result.merge(label, sum, Double::sum);
        }

        return result.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .collect(Collectors.toMap(
                        Map.Entry::getKey, Map.Entry::getValue,
                        (e1, e2) -> e1, LinkedHashMap::new));
    }

    private double getAggregateValue(Reamenagement r, String aggCol) {
        if (r == null || aggCol == null) return 0.0;
        return switch (aggCol) {
            case "montantTotalTransfert" -> (double) r.getMontantTotalTransfert();
            case "montantAlloue"         -> (double) r.getMontantAlloue();
            case "montantAutorise"       -> (double) r.getMontantAutorise();
            case "montantEngage"         -> (double) r.getMontantEngage();
            case "montantDecaisse"       -> (double) r.getMontantDecaisse();
            default -> 0.0;
        };
    }

    private String getValueForVariable(Reamenagement r, Investissement inv, String col) {
        if (col == null || r == null) return "";
        return switch (col) {
            case "departement" -> {
                if (inv == null) yield "";
                String code = Constantes.normalizeDepartmentCode(inv.getDepartement());
                String lib = Constantes.getDepartementLibelle(code);
                yield (lib != null) ? lib : Objects.toString(inv.getDepartement(), "");
            }
            case "entite" -> {
                if (inv == null) yield "";
                yield String.valueOf(inv.getEntite());
            }
            case "pouvoir" -> {
                if (inv == null) yield "";
                yield String.valueOf(inv.getPouvoir());
            }
            case "secteur" -> {
                if (inv == null) yield "";
                yield String.valueOf(inv.getSecteur());
            }
            case "alineaSource" -> {
                Integer alinea = r.getAlineaSource();
                yield (alinea != null) ? String.valueOf(alinea) : "";
            }
            case "exerciceFiscal" -> Objects.toString(r.getExerciceFiscal(), "");
            case "typeReamenagement" -> r.getType() != null ? r.getType().name() : "—";
            case "bailleur" -> {
                String b = r.getTypeBailleur();
                if ((b == null || b.isBlank()) && inv != null) {
                    if (inv.getBailleursMontants() != null && !inv.getBailleursMontants().isEmpty()) {
                        b = inv.getBailleursMontants().get(0).getSigleBailleur();
                    }
                }
                yield Objects.toString(b, "—");
            }
            default -> "";
        };
    }

    private String transformKey(String key, String variable) {
        if (key == null) return "";
        return switch (variable) {
            case "Article" -> {
                try {
                    int alinea = Integer.parseInt(key);
                    int article = alinea / 100;
                    String libelle = Constantes.getArticleLibelle(article);
                    yield (libelle != null) ? libelle : key;
                } catch (NumberFormatException ignored) { yield key; }
            }
            case "Ministère (sigle)" -> {
                try {
                    int entite = Integer.parseInt(key);
                    String sigle = Constantes.getSigleFromCode(String.format("%04d", entite));
                    yield (sigle != null) ? sigle : key;
                } catch (NumberFormatException ignored) { yield key; }
            }
            case "Pouvoir" -> {
                try {
                    int code = Integer.parseInt(key);
                    String libelle = Constantes.getPouvoirLibelle(code);
                    yield (libelle != null) ? libelle : key;
                } catch (NumberFormatException ignored) { yield key; }
            }
            case "Secteur" -> {
                try {
                    int code = Integer.parseInt(key);
                    String libelle = Constantes.getSecteurLibelle(code);
                    yield (libelle != null) ? libelle : key;
                } catch (NumberFormatException ignored) { yield key; }
            }
            case "Département" -> {
                String normalized = Constantes.normalizeDepartmentCode(key);
                if (normalized != null) {
                    String libelle = Constantes.getDepartementLibelle(normalized);
                    yield (libelle != null) ? libelle : key;
                }
                yield key;
            }
            case "Bailleur" -> (key.isBlank() || "—".equals(key)) ? "Non spécifié" : key;
            default -> key;
        };
    }

    // ============================================================
    //  HTML
    // ============================================================
    private String buildHtmlPage(HttpServletRequest request, GraphConfig cfg,
                                 List<Reamenagement> filteredData,
                                 Map<String, Double> dataMap, User user,
                                 ThemeDefined theme) {
        String contextPath = request.getContextPath();
        List<String> labels = new ArrayList<>(dataMap.keySet());
        List<Double> values = new ArrayList<>(dataMap.values());
        String chartType = switch (cfg.graphType) {
            case "Diagramme circulaire (secteurs)" -> "pie";
            case "Évolution (lignes)"              -> "line";
            default                                -> "bar";
        };

        String colorsJson = buildColorsJson(labels.size(), theme);
        String labelsJson = toJsonArrayString(labels);
        String valuesJson = toJsonArrayDouble(values);
        String sidebarHtml = buildSidebar(contextPath, cfg, filteredData.size(), theme);

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n");
        html.append("<html lang=\"fr\">\n");
        html.append("<head>\n");
        html.append("    <meta charset=\"UTF-8\">\n");
        html.append("    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n");
        html.append("    <title>Graphiques interactifs - DASIP</title>\n");
        html.append("    <script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.0/dist/chart.umd.min.js\"></script>\n");
        html.append("    <link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">\n");
        html.append("    <style>\n");

        html.append(theme.toCss());

        html.append("        :root {\n");
        html.append("            --primary-rgb: ").append(primaryRgb).append(";\n");
        html.append("            --primaire:        var(--color-primary);\n");
        html.append("            --primaire-hover:  var(--color-primary-hover);\n");
        html.append("            --primaire-subtle: var(--color-primary-subtle);\n");
        html.append("            --accent:          var(--color-accent);\n");
        html.append("            --accent-subtle:   var(--color-accent-subtle);\n");
        html.append("            --success:         var(--color-success);\n");
        html.append("            --warning:         var(--color-warning);\n");
        html.append("            --error:           var(--color-error);\n");
        html.append("            --bg:              var(--color-background-alt);\n");
        html.append("            --card:            var(--color-surface);\n");
        html.append("            --surface-alt:     var(--color-surface-alt);\n");
        html.append("            --border:          var(--color-border);\n");
        html.append("            --border-subtle:   var(--color-divider);\n");
        html.append("            --text:            var(--color-text-primary);\n");
        html.append("            --text-muted:      var(--color-text-secondary);\n");
        html.append("            --text-on-primary: var(--color-text-on-primary);\n");
        html.append("            --shadow-card:     0 4px 0 rgba(0,0,0,0.04), 0 8px 20px rgba(").append(primaryRgb).append(", 0.05);\n");
        html.append("            --shadow-header:   0 4px 0 rgba(").append(primaryRgb).append(", 0.30), 0 8px 20px rgba(").append(primaryRgb).append(", 0.20);\n");
        html.append("        }\n");

        html.append("""
            * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', -apple-system, sans-serif; }
            html, body {
                min-height: 100vh;
                background: var(--bg);
                color: var(--text);
                font-size: 13px;
                -webkit-font-smoothing: antialiased;
            }
            body { display: flex; flex-direction: column; }

            /* HEADER */
            .header {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-hover));
                padding: 28px 24px;
                border-bottom: 3px solid var(--accent);
                text-align: center;
                box-shadow: var(--shadow-header);
                position: relative;
            }
            .header::before {
                content: '';
                position: absolute;
                top: 0; left: 0; right: 0;
                height: 3px;
                background: linear-gradient(90deg,
                    rgba(255,255,255,0.4) 0%,
                    var(--text-on-primary) 50%,
                    rgba(255,255,255,0.4) 100%);
                opacity: 0.35;
            }
            .header h1 {
                color: var(--text-on-primary);
                font-size: 1.7rem;
                font-weight: 800;
                letter-spacing: 0.4px;
                text-shadow: 0 1px 2px rgba(0,0,0,0.15);
            }
            .header p {
                color: var(--text-on-primary);
                opacity: 0.85;
                font-size: 0.9rem;
                margin-top: 6px;
            }

            /* LAYOUT */
            .main { display: flex; flex: 1; min-height: 0; }
            @media (max-width: 900px) {
                .main { flex-direction: column; }
                .sidebar { width: 100% !important; border-right: none !important; border-bottom: 1px solid var(--border); }
            }

            /* SIDEBAR */
            .sidebar {
                width: 340px;
                background: var(--card);
                border-right: 1px solid var(--border);
                padding: 22px;
                overflow-y: auto;
                flex-shrink: 0;
            }
            .sidebar h3 {
                color: var(--text);
                font-size: 0.9rem;
                font-weight: 800;
                margin-bottom: 16px;
                border-bottom: 2px solid var(--primaire);
                padding-bottom: 10px;
                text-transform: uppercase;
                letter-spacing: 0.5px;
            }
            .filter-group { margin-bottom: 14px; }
            .filter-group summary {
                font-weight: 700;
                font-size: 0.85rem;
                color: var(--text);
                cursor: pointer;
                padding: 8px 12px;
                background: var(--surface-alt);
                border-radius: 8px;
                border: 1px solid var(--border);
                transition: all .15s;
            }
            .filter-group summary:hover {
                background: var(--primaire-subtle);
                border-color: var(--primaire);
                color: var(--primaire-hover);
            }
            .filter-group[open] summary {
                background: var(--primaire-subtle);
                color: var(--primaire-hover);
                border-color: var(--primaire);
            }
            .filter-group .body {
                padding: 10px 14px;
                max-height: 180px;
                overflow-y: auto;
            }
            .filter-group label {
                display: flex;
                align-items: center;
                font-size: 0.8rem;
                margin-bottom: 5px;
                cursor: pointer;
                color: var(--text);
                font-weight: 500;
            }
            .filter-group label input {
                margin-right: 8px;
                accent-color: var(--primaire);
            }

            .config-group { margin-bottom: 16px; }
            .config-group label {
                font-weight: 700;
                font-size: 0.82rem;
                display: block;
                margin-bottom: 5px;
                color: var(--text-muted);
                text-transform: uppercase;
                letter-spacing: 0.3px;
            }
            .config-group select {
                width: 100%;
                padding: 10px 12px;
                border: 2px solid var(--border);
                border-radius: 9px;
                font-size: 0.85rem;
                background: var(--surface-alt);
                color: var(--text);
                cursor: pointer;
                font-weight: 500;
                transition: all .15s ease;
                font-family: inherit;
            }
            .config-group select:hover {
                border-color: var(--primaire);
                background: var(--card);
                transform: translateY(-1px);
            }
            .config-group select:focus {
                outline: none;
                border-color: var(--primaire);
                box-shadow: 0 0 0 4px rgba(var(--primary-rgb), 0.15);
            }

            /* BOUTONS */
            .btn {
                padding: 10px 18px;
                border: none;
                border-radius: 9px;
                font-weight: 700;
                font-size: 0.85rem;
                cursor: pointer;
                text-decoration: none;
                display: inline-flex;
                align-items: center;
                justify-content: center;
                gap: 8px;
                transition: all .15s ease;
                font-family: inherit;
            }
            .btn-primary {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-hover));
                color: var(--text-on-primary);
                box-shadow:
                    0 4px 0 var(--color-primary-active),
                    0 6px 14px rgba(var(--primary-rgb), 0.35);
            }
            .btn-primary:hover {
                transform: translateY(-2px);
                box-shadow:
                    0 6px 0 var(--color-primary-active),
                    0 10px 20px rgba(var(--primary-rgb), 0.45);
            }
            .btn-primary:active {
                transform: translateY(1px);
                box-shadow: 0 1px 0 var(--color-primary-active),
                            0 2px 6px rgba(var(--primary-rgb), 0.3);
            }
            .btn-secondary {
                background: var(--surface-alt);
                color: var(--text);
                border: 2px solid var(--border);
                box-shadow: 0 3px 0 var(--border);
            }
            .btn-secondary:hover {
                background: var(--card);
                border-color: var(--primaire);
                color: var(--primaire-hover);
                transform: translateY(-2px);
                box-shadow: 0 5px 0 var(--primaire);
            }
            .btn-success {
                background: linear-gradient(135deg, var(--success),
                    color-mix(in srgb, var(--success) 70%, black));
                color: var(--text-on-primary);
                box-shadow:
                    0 4px 0 color-mix(in srgb, var(--success) 50%, black),
                    0 6px 14px color-mix(in srgb, var(--success) 40%, transparent);
            }
            .btn-success:hover {
                transform: translateY(-2px);
                box-shadow:
                    0 6px 0 color-mix(in srgb, var(--success) 50%, black),
                    0 10px 20px color-mix(in srgb, var(--success) 50%, transparent);
            }

            /* CHART CONTAINER */
            .chart-container {
                flex: 1;
                padding: 24px;
                background: var(--card);
                display: flex;
                flex-direction: column;
                min-height: 0;
            }
            .chart-container canvas {
                max-height: 540px;
                max-width: 100%;
            }

            /* BADGE */
            .badge {
                background: var(--primaire-subtle);
                color: var(--primaire-hover);
                padding: 4px 14px;
                border-radius: 14px;
                font-size: 0.78rem;
                font-weight: 700;
                display: inline-block;
                box-shadow: 0 2px 0 rgba(var(--primary-rgb), 0.15);
            }

            /* FOOTER */
            .footer {
                background: linear-gradient(135deg, var(--primaire), var(--primaire-hover));
                color: var(--text-on-primary);
                padding: 16px 40px;
                display: flex;
                justify-content: space-between;
                align-items: center;
                flex-wrap: wrap;
                gap: 12px;
                margin-top: auto;
                border-top: 3px solid var(--accent);
                box-shadow: 0 -4px 12px rgba(0,0,0,0.08);
                font-size: 0.85rem;
            }
            .footer .btn-exit {
                background: rgba(0,0,0,0.25);
                color: var(--text-on-primary);
                border: 1px solid rgba(255,255,255,0.25);
                border-radius: 9px;
                padding: 9px 22px;
                font-weight: 700;
                cursor: pointer;
                text-decoration: none;
                transition: all .18s ease;
                box-shadow: 0 3px 0 rgba(0,0,0,0.2);
            }
            .footer .btn-exit:hover {
                background: rgba(0,0,0,0.4);
                transform: translateY(-2px);
                box-shadow: 0 5px 0 rgba(0,0,0,0.25);
            }

            @media (max-width: 900px) {
                .header { padding: 20px 16px; }
                .header h1 { font-size: 1.3rem; }
                .chart-container { padding: 16px; }
                .footer { padding: 14px 20px; flex-direction: column; text-align: center; }
            }
            """);
        html.append("    </style>\n");
        html.append("</head>\n");
        html.append("<body>\n");

        // HEADER
        html.append("    <header class=\"header\">\n");
        html.append("        <h1>📊 ANALYSE DESCRIPTIVE DES RÉAMÉNAGEMENTS —</h1>\n");
        html.append("        <p>Pourcentages par variable et agrégat — filtres multiples</p>\n");
        html.append("    </header>\n");

        html.append("    <main class=\"main\">\n");
        html.append(sidebarHtml);
        html.append("        <div class=\"chart-container\">\n");
        html.append("            <canvas id=\"chartCanvas\"></canvas>\n");
        html.append("            <div style=\"margin-top:18px; text-align:center;\">\n");
        html.append("                <button class=\"btn btn-success\" onclick=\"exportChart()\">📥 Exporter en PNG</button>\n");
        html.append("            </div>\n");
        html.append("        </div>\n");
        html.append("    </main>\n");

        // FOOTER
        html.append("    <footer class=\"footer\">\n");
        html.append("        <div>DASIP - République d'Haïti</div>\n");
        html.append("        <a href=\"").append(escapeHtml(contextPath)).append("/dashboard\" class=\"btn-exit\">⬅ RETOUR TABLEAU DE BORD</a>\n");
        html.append("        <div>").append(escapeHtml(safeStr(user.getNom()))).append(" ")
                .append(escapeHtml(safeStr(user.getPrenom()))).append("</div>\n");
        html.append("    </footer>\n");

        // SCRIPT Chart.js — expression épurée, une couleur par barre, barres fines
        html.append("    <script>\n");
        html.append("        const ctx = document.getElementById('chartCanvas').getContext('2d');\n");
        html.append("        const labels = ").append(labelsJson).append(";\n");
        html.append("        const values = ").append(valuesJson).append(";\n");
        html.append("        const colors = ").append(colorsJson).append(";\n");
        html.append("        const chartType = '").append(chartType).append("';\n");
        html.append("        const total = values.reduce((a, b) => a + b, 0);\n");
        html.append("        const singleBar = chartType === 'bar' && values.length === 1;\n");
        html.append("        let chart = null;\n");
        html.append("        function pct(v) { return total > 0 ? (v / total) * 100 : 0; }\n");
        html.append("        function createChart() {\n");
        html.append("            if (chart) chart.destroy();\n");
        html.append("            const dataset = {\n");
        html.append("                label: '").append(escapeJson(cfg.aggregate)).append("',\n");
        html.append("                data: values,\n");
        html.append("                backgroundColor: colors,\n");
        html.append("                borderColor: colors,\n");
        html.append("                borderWidth: 1\n");
        html.append("            };\n");
        html.append("            if (chartType === 'bar') {\n");
        html.append("                dataset.barPercentage = singleBar ? 0.25 : 0.55;\n");
        html.append("                dataset.categoryPercentage = singleBar ? 0.35 : 0.65;\n");
        html.append("                dataset.maxBarThickness = singleBar ? 16 : 28;\n");
        html.append("                if (singleBar) dataset.barThickness = 16;\n");
        html.append("            }\n");
        html.append("            const config = {\n");
        html.append("                type: chartType,\n");
        html.append("                data: {\n");
        html.append("                    labels: labels,\n");
        html.append("                    datasets: [dataset]\n");
        html.append("                },\n");
        html.append("                options: {\n");
        html.append("                    responsive: true,\n");
        html.append("                    maintainAspectRatio: true,\n");
        html.append("                    plugins: {\n");
        html.append("                        legend: { display: chartType === 'pie', position: 'top' },\n");
        html.append("                        tooltip: {\n");
        html.append("                            callbacks: {\n");
        html.append("                                label: function(context) {\n");
        html.append("                                    const v = context.parsed.y ?? context.parsed;\n");
        html.append("                                    return context.label + ' : ' + pct(v).toFixed(2) + ' %';\n");
        html.append("                                }\n");
        html.append("                            }\n");
        html.append("                        }\n");
        html.append("                    }\n");
        html.append("                }\n");
        html.append("            };\n");
        html.append("            if (chartType === 'line' || chartType === 'bar') {\n");
        html.append("                config.options.scales = {\n");
        html.append("                    y: {\n");
        html.append("                        beginAtZero: true,\n");
        html.append("                        max: 100,\n");
        html.append("                        ticks: { callback: function(v) { return v + ' %'; } }\n");
        html.append("                    },\n");
        html.append("                    x: { grid: { display: false } }\n");
        html.append("                };\n");
        html.append("            }\n");
        html.append("            chart = new Chart(ctx, config);\n");
        html.append("        }\n");
        html.append("        function exportChart() {\n");
        html.append("            const link = document.createElement('a');\n");
        html.append("            link.download = 'graphique_reamenagements.png';\n");
        html.append("            link.href = document.getElementById('chartCanvas').toDataURL('image/png');\n");
        html.append("            link.click();\n");
        html.append("        }\n");
        html.append("        window.onload = function() {\n");
        html.append("            if (labels.length === 0) {\n");
        html.append("                document.getElementById('chartCanvas').style.display = 'none';\n");
        html.append("                document.querySelector('.chart-container').innerHTML = '<div style=\"padding:40px;text-align:center;color:var(--color-text-secondary);\">Aucune donnée à afficher pour les critères sélectionnés.</div>';\n");
        html.append("            } else {\n");
        html.append("                createChart();\n");
        html.append("            }\n");
        html.append("        };\n");
        html.append("    </script>\n");
        html.append("</body>\n");
        html.append("</html>\n");

        return html.toString();
    }

    // ============================================================
    //  SIDEBAR
    // ============================================================
    private String buildSidebar(String contextPath, GraphConfig cfg,
                                int dataCount, ThemeDefined theme) {
        StringBuilder sb = new StringBuilder();
        sb.append("        <aside class=\"sidebar\">\n");
        sb.append("            <form method=\"get\" id=\"filterForm\">\n");
        sb.append("                <h3>Configuration</h3>\n");

        // Variable
        sb.append("                <div class=\"config-group\">\n");
        sb.append("                    <label for=\"variable\">Variable</label>\n");
        sb.append("                    <select id=\"variable\" name=\"variable\" onchange=\"this.form.submit()\">\n");
        for (String var : VARIABLE_COLUMN.keySet()) {
            String selected = var.equals(cfg.variable) ? "selected" : "";
            sb.append("                        <option value=\"").append(escapeHtml(var))
              .append("\" ").append(selected).append(">")
              .append(escapeHtml(var)).append("</option>\n");
        }
        sb.append("                    </select>\n");
        sb.append("                </div>\n");

        // Type de graphique
        sb.append("                <div class=\"config-group\">\n");
        sb.append("                    <label for=\"graphType\">Type de graphique</label>\n");
        sb.append("                    <select id=\"graphType\" name=\"graphType\" onchange=\"this.form.submit()\">\n");
        String[] types = {"Diagramme à barres", "Diagramme circulaire (secteurs)", "Évolution (lignes)"};
        for (String type : types) {
            String selected = type.equals(cfg.graphType) ? "selected" : "";
            sb.append("                        <option value=\"").append(escapeHtml(type))
              .append("\" ").append(selected).append(">")
              .append(escapeHtml(type)).append("</option>\n");
        }
        sb.append("                    </select>\n");
        sb.append("                </div>\n");

        // Agrégat
        sb.append("                <div class=\"config-group\">\n");
        sb.append("                    <label for=\"aggregate\">Mesure / Agrégat</label>\n");
        sb.append("                    <select id=\"aggregate\" name=\"aggregate\" onchange=\"this.form.submit()\">\n");
        for (String agg : AGGREGATE_COLUMN.keySet()) {
            String selected = agg.equals(cfg.aggregate) ? "selected" : "";
            sb.append("                        <option value=\"").append(escapeHtml(agg))
              .append("\" ").append(selected).append(">")
              .append(escapeHtml(agg)).append("</option>\n");
        }
        sb.append("                    </select>\n");
        sb.append("                </div>\n");

        // Filtres
        sb.append("                <h3 style=\"margin-top:22px;\">Filtres</h3>\n");

        List<Reamenagement> allReam = reamenagementData.findAll();
        if (allReam == null) allReam = new ArrayList<>();
        Map<String, List<Investissement>> ctx = chargerContexteProjets();

        List<String> annees = allReam.stream()
                .map(Reamenagement::getExerciceFiscal)
                .filter(Objects::nonNull).distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Année fiscale", "annees", cfg.annees, annees));

        List<String> typesReam = allReam.stream()
                .map(r -> r.getType() != null ? r.getType().name() : null)
                .filter(Objects::nonNull).distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Type de transfert", "types", cfg.types, typesReam));

        List<String> pouvoirs = ctx.values().stream()
                .flatMap(List::stream)
                .map(i -> Constantes.getPouvoirLibelle(i.getPouvoir()))
                .filter(s -> s != null && !s.isBlank())
                .distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Pouvoir", "pouvoirs", cfg.pouvoirs, pouvoirs));

        List<String> secteurs = ctx.values().stream()
                .flatMap(List::stream)
                .map(i -> Constantes.getSecteurLibelle(i.getSecteur()))
                .filter(s -> s != null && !s.isBlank())
                .distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Secteur", "secteurs", cfg.secteurs, secteurs));

        List<String> entites = ctx.values().stream()
                .flatMap(List::stream)
                .map(i -> Constantes.getSigleFromCode(String.format("%04d", i.getEntite())))
                .filter(s -> s != null && !s.isBlank())
                .distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Entité (Ministère)", "entites", cfg.entites, entites));

        List<String> departements = ctx.values().stream()
                .flatMap(List::stream)
                .map(i -> Constantes.getDepartementLibelle(
                        Constantes.normalizeDepartmentCode(i.getDepartement())))
                .filter(s -> s != null && !s.isBlank())
                .distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Département", "departements", cfg.departements, departements));

        List<String> bailleurs = allReam.stream()
                .map(Reamenagement::getTypeBailleur)
                .filter(s -> s != null && !s.isBlank())
                .distinct().sorted()
                .collect(Collectors.toList());
        sb.append(buildFilterGroup("Bailleur", "bailleurs", cfg.bailleurs, bailleurs));

        sb.append("                <div style=\"margin-top:18px; display:flex; gap:10px;\">\n");
        sb.append("                    <button type=\"submit\" class=\"btn btn-primary\">Appliquer</button>\n");
        sb.append("                    <a href=\"").append(escapeHtml(contextPath))
          .append("/ui-graphique-web\" class=\"btn btn-secondary\">Réinitialiser</a>\n");
        sb.append("                </div>\n");
        sb.append("                <div style=\"margin-top:14px;\"><span class=\"badge\">📊 ")
          .append(dataCount).append(" réaménagements</span></div>\n");
        sb.append("            </form>\n");
        sb.append("        </aside>\n");
        return sb.toString();
    }

    private String buildFilterGroup(String label, String paramName,
                                    List<String> selectedValues, List<String> options) {
        StringBuilder sb = new StringBuilder();
        sb.append("                <details class=\"filter-group\"><summary>")
          .append(escapeHtml(label)).append("</summary><div class=\"body\">\n");
        for (String opt : options) {
            if (opt == null || opt.isBlank()) continue;
            boolean checked = selectedValues != null && selectedValues.contains(opt);
            sb.append("                    <label><input type=\"checkbox\" name=\"").append(paramName)
              .append("\" value=\"").append(escapeHtml(opt)).append("\" ")
              .append(checked ? "checked" : "").append(">")
              .append(escapeHtml(opt)).append("</label>\n");
        }
        sb.append("                </div></details>\n");
        return sb.toString();
    }

    private String buildColorsJson(int count, ThemeDefined theme) {
        String[] palette = {
                theme.getPrimaire(),
                theme.getAccent(),
                theme.get("success"),
                theme.get("error"),
                theme.get("institutional-blue"),
                theme.get("institutional-yellow"),
                theme.get("institutional-red"),
                ThemeConfig.assombrir(theme.getPrimaire(), 0.25),
                ThemeConfig.eclaircir(theme.getAccent(), 0.25),
                ThemeConfig.assombrir(theme.get("success"), 0.25),
                theme.get("institutional-blue-light"),
                theme.get("institutional-yellow-dark"),
                ThemeConfig.eclaircir(theme.getPrimaire(), 0.40),
                theme.get("institutional-red-dark"),
                theme.get("text-secondary")
        };

        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < count; i++) {
            sb.append("'").append(palette[i % palette.length]).append("'");
            if (i < count - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    private String toJsonArrayString(List<String> list) {
        if (list == null || list.isEmpty()) return "[]";
        return list.stream()
                .map(s -> "\"" + escapeJson(s) + "\"")
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String toJsonArrayDouble(List<Double> list) {
        if (list == null || list.isEmpty()) return "[]";
        return list.stream()
                .map(String::valueOf)
                .collect(Collectors.joining(",", "[", "]"));
    }

    private String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String safeStr(String s) { return s != null ? s : ""; }

    // ============================================================
    //  doGet
    // ============================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        if (!isSessionValid(request)) {
            response.sendRedirect(request.getContextPath()
                    + "/login?error=Session+expiree+ou+acces+refuse");
            return;
        }

        HttpSession session = request.getSession();
        User currentUser = (User) session.getAttribute("currentUser");

        ThemeDefined theme = chargerTheme(request);

        GraphConfig cfg = extractConfig(request);
        List<Reamenagement> allData = reamenagementData.findAll();
        if (allData == null) allData = new ArrayList<>();

        Map<String, List<Investissement>> ctx = chargerContexteProjets();

        List<Reamenagement> filteredData = filterData(allData, cfg, ctx);
        Map<String, Double> dataMap = aggregateData(filteredData, cfg, ctx);

        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        try (PrintWriter out = response.getWriter()) {
            out.print(buildHtmlPage(request, cfg, filteredData, dataMap, currentUser, theme));
        }
    }
}
