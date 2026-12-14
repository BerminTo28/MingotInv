import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

public class HandlerDashboardData {

    private static final String TABLE = "investissements";
    private static final String TABLE_ACTIVITES = "activites_projet";

    private static final int LIMIT_REPARTITION = 15;
    private static final int LIMIT_PROJETS = 10;
    private static final int LIMIT_FILTRE_PROJETS = 500;

    private static final Set<String> REPARTITION_COLUMNS = Set.of(
            "pouvoir",
            "secteur",
            "entite",
            "departement",
            "bailleur"
    );

    static final String[] FILTER_KEYS = {
        "exercice",
        "pouvoir",
        "secteur",
        "entite",
        "departement",
        "bailleur",
        "projet"
    };

    private static final String CODE_TERRITOIRE_NATIONAL = "00";

    private final Connection conn;

    public HandlerDashboardData(Connection conn) {
        this.conn = Objects.requireNonNull(conn, "conn");
    }


    private static final class BaseSql {
        final String sql;
        final boolean hasWhere;

        BaseSql(String sql, boolean hasWhere) {
            this.sql = sql;
            this.hasWhere = hasWhere;
        }
    }


    private BaseSql construireBaseProjets(
            Map<String, String> filtres,
            String skipColumn,
            List<Object> args
    ) {

        StringBuilder sql = new StringBuilder();

        // 1. Projets issus des activités
        sql.append(" FROM ( ");
        sql.append(" SELECT ");
        sql.append(" TRIM(ap.projet_id) AS projetId, ");
        sql.append(" COUNT(*) AS nb_activites, ");
        sql.append(" COALESCE(SUM(ap.montant), 0) AS cout ");
        sql.append(" FROM ").append(TABLE_ACTIVITES).append(" ap ");
        sql.append(
                " WHERE ap.projet_id IS NOT NULL "
              + " AND TRIM(ap.projet_id) <> '' "
        );
        sql.append(" GROUP BY TRIM(ap.projet_id) ");
        sql.append(" ) ap ");

        // 2. Allocations et informations budgétaires
        sql.append(" LEFT JOIN ( ");
        sql.append(" SELECT ");
        sql.append(" TRIM(src.projetId) AS projetId, ");
        sql.append(" MAX(src.exerciceFiscal) AS exerciceFiscal, ");
        sql.append(" MAX(src.pouvoir) AS pouvoir, ");
        sql.append(" MAX(src.secteur) AS secteur, ");
        sql.append(" MAX(src.entite) AS entite, ");
        sql.append(" MAX(src.departement) AS departement, ");
        sql.append(" MAX(src.bailleur) AS bailleur, ");
        sql.append(" MAX(src.libelle) AS libelle, ");
        sql.append(
                " SUM(CASE WHEN src.alineaId > 0 "
              + " THEN 1 ELSE 0 END) AS nb_alineas, "
        );
        sql.append(
                " COALESCE(SUM(src.ttAllocations), 0) AS alloc "
        );
        sql.append(" FROM ").append(TABLE).append(" src ");
        sql.append(
                " WHERE src.projetId IS NOT NULL "
              + " AND TRIM(src.projetId) <> '' "
        );

        boolean filtreActif = appendFilters(
                sql,
                args,
                filtres,
                skipColumn
        );

        sql.append(" GROUP BY TRIM(src.projetId) ");
        if ("departement".equals(skipColumn)) {
            sql.append(", TRIM(src.departement) ");
        }
        sql.append(" ) i ");

        // 3. Jointure
        sql.append(
                " ON LOWER(TRIM(ap.projetId)) "
              + " = LOWER(TRIM(i.projetId)) "
        );

        // 4. Gestion des filtres
        if (filtreActif) {
            sql.append(
                    " WHERE ( "
                  + " NOT EXISTS (SELECT 1 FROM investissements) "
                  + " OR i.projetId IS NOT NULL "
                  + " ) "
            );
        }

        return new BaseSql(sql.toString(), filtreActif);
    }


    public Map<String, Object> construireDashboard(
            Map<String, String> filtres
    ) throws SQLException {

        if (filtres == null) {
            filtres = new LinkedHashMap<>();
        }

        Map<String, Object> data = new LinkedHashMap<>();

        data.put("kpis", getKPIs(filtres));
        data.put("evolution", getEvolution(filtres));
        data.put("parPouvoir", getRepartitionBy(filtres, "pouvoir"));
        data.put("parSecteur", getRepartitionBy(filtres, "secteur"));
        data.put("parEntite", getRepartitionBy(filtres, "entite"));
        data.put("parDepartement", getRepartitionBy(filtres, "departement"));
        data.put("parBailleur", getRepartitionBy(filtres, "bailleur"));
        data.put("topProjets", getTopProjets(filtres));

        return data;
    }


    public Map<String, Object> getFiltres() throws SQLException {

        Map<String, Object> data = new LinkedHashMap<>();

        data.put(
                "exercices",
                distinctString("exerciceFiscal")
        );

        data.put(
                "pouvoirs",
                distinctMappedInt(
                        "pouvoir",
                        Constantes::getPouvoirLibelle
                )
        );

        data.put(
                "secteurs",
                distinctMappedInt(
                        "secteur",
                        Constantes::getSecteurLibelle
                )
        );

        data.put(
                "entites",
                distinctMappedInt("entite", value -> {

                    String code =
                            Constantes.resolveMinistereCode(
                                    String.valueOf(value)
                            );

                    if (code == null) {
                        return String.valueOf(value);
                    }

                    String nom = Constantes.getNomMinistereFromCode(code);

                    return nom != null ? nom : code;
                })
        );

        data.put(
                "departements",
                distinctDepartements()
        );

        data.put(
                "bailleurs",
                distinctString("bailleur")
        );

        data.put(
                "projets",
                distinctProjets()
        );

        return data;
    }

    private List<Map<String, Object>> distinctProjets() throws SQLException {

        List<Map<String, Object>> result = new ArrayList<>();

        String sql =
                "SELECT projetId, MAX(libelle) AS libelle "
              + "FROM ( "
              +     "SELECT TRIM(projetId) AS projetId, "
              +            "MAX(libelle) AS libelle "
              +       "FROM " + TABLE + " "
              +      "WHERE projetId IS NOT NULL "
              +        "AND TRIM(projetId) <> '' "
              +      "GROUP BY TRIM(projetId) "
              +     "UNION ALL "
              +     "SELECT TRIM(projet_id) AS projetId, NULL AS libelle "
              +       "FROM " + TABLE_ACTIVITES + " "
              +      "WHERE projet_id IS NOT NULL "
              +        "AND TRIM(projet_id) <> '' "
              +      "GROUP BY TRIM(projet_id) "
              + ") u "
              + "GROUP BY projetId "
              + "ORDER BY MAX(libelle) IS NULL, MAX(libelle), projetId "
              + "LIMIT " + LIMIT_FILTRE_PROJETS;

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                String id = rs.getString("projetId");
                String libelle = rs.getString("libelle");

                if (id == null || id.isBlank()) {
                    continue;
                }

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("code", id);
                item.put(
                        "nom",
                        (libelle != null && !libelle.isBlank())
                                ? libelle
                                : id
                );

                result.add(item);
            }
        }

        return result;
    }

    private List<Map<String, Object>> distinctMappedInt(
            String column,
            Function<Integer, String> resolver
    ) throws SQLException {

        Set<String> allowed = Set.of(
                "pouvoir",
                "secteur",
                "entite"
        );

        if (!allowed.contains(column)) {
            throw new IllegalArgumentException(
                    "Colonne numérique non autorisée : " + column
            );
        }

        List<Map<String, Object>> result = new ArrayList<>();

        String sql =
                "SELECT DISTINCT " + column
              + " FROM " + TABLE
              + " WHERE " + column + " IS NOT NULL"
              + " AND " + column + " > 0"
              + " ORDER BY " + column;

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                int code = rs.getInt(1);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("code", code);
                item.put("nom", resolver.apply(code));
                result.add(item);
            }
        }

        return result;
    }


    private List<Map<String, Object>> distinctDepartements() throws SQLException {
        List<Map<String, Object>> result = new ArrayList<>();

        for (Departement departement :
                new DepartementData().listerDepuisInvestissements(conn)) {
            String code = departement.getCode();
            if (code == null || code.isBlank()) {
                continue;
            }

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", code);

            String nom = departement.getNom();
            if (CODE_TERRITOIRE_NATIONAL.equals(code) || "0".equals(code)) {
                nom = "Territoire National (00)";
            }
            item.put("nom", nom);
            result.add(item);
        }

        return result;
    }


    private List<String> distinctString(
            String column
    ) throws SQLException {

        Set<String> allowed = Set.of(
                "exerciceFiscal",
                "bailleur"
        );

        if (!allowed.contains(column)) {
            throw new IllegalArgumentException(
                    "Colonne non autorisée : " + column
            );
        }

        List<String> result = new ArrayList<>();

        String sql =
                "SELECT DISTINCT " + column
              + " FROM " + TABLE
              + " WHERE " + column + " IS NOT NULL"
              + " AND TRIM(" + column + ") <> ''"
              + " ORDER BY " + column;

        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                String value = rs.getString(1);
                if (value != null && !value.isBlank()) {
                    result.add(value);
                }
            }
        }

        return result;
    }


    private Map<String, Object> getKPIs(
            Map<String, String> filtres
    ) throws SQLException {

        Map<String, Object> result = new LinkedHashMap<>();

        List<Object> args = new ArrayList<>();

        StringBuilder sql = new StringBuilder();

        sql.append(" SELECT ");
        sql.append(" COUNT(*) AS nb_projets, ");
        sql.append(
                " COALESCE(SUM(COALESCE(i.nb_alineas, 0)), 0) "
              + " AS nb_alineas, "
        );
        sql.append(
                " COALESCE(SUM(COALESCE(i.alloc, 0)), 0) "
              + " AS alloc, "
        );
        sql.append(
                " COALESCE(SUM(ap.cout), 0) AS cout_total, "
        );
        sql.append(
                " COALESCE(AVG(ap.cout), 0) AS cout_moyen "
        );

        BaseSql base = construireBaseProjets(
                filtres, null, args
        );

        sql.append(base.sql);

        try (PreparedStatement ps =
                     conn.prepareStatement(sql.toString())) {

            bindParameters(ps, args);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {

                    long allocations = rs.getLong("alloc");
                    long coutTotal = rs.getLong("cout_total");

                    double taux = coutTotal > 0
                            ? allocations * 100.0 / coutTotal
                            : 0.0;

                    result.put(
                            "nbProjets",
                            rs.getLong("nb_projets")
                    );
                    result.put(
                            "nbAlineas",
                            rs.getLong("nb_alineas")
                    );
                    result.put(
                            "totalAllocations",
                            allocations
                    );
                    result.put(
                            "coutTotal",
                            coutTotal
                    );
                    result.put(
                            "coutMoyen",
                            rs.getDouble("cout_moyen")
                    );
                    result.put(
                            "tauxAllocation",
                            taux
                    );
                }
            }
        }

        return result;
    }


    private Map<String, Map<String, Long>> getEvolution(
            Map<String, String> filtres
    ) throws SQLException {

        Map<String, Map<String, Long>> result =
                new LinkedHashMap<>();

        List<Object> args = new ArrayList<>();

        StringBuilder sql = new StringBuilder();

        sql.append(" SELECT ");
        sql.append(" i.exerciceFiscal AS exercice, ");
        sql.append(
                " COALESCE(SUM(i.alloc), 0) AS alloc, "
        );
        sql.append(
                " COALESCE(SUM(ap.cout), 0) AS cout "
        );

        BaseSql base = construireBaseProjets(
                filtres,
                "exerciceFiscal",
                args
        );

        sql.append(base.sql);

        if (base.hasWhere) {
            sql.append(" AND i.exerciceFiscal IS NOT NULL ");
        } else {
            sql.append(" WHERE i.exerciceFiscal IS NOT NULL ");
        }

        sql.append(
                " GROUP BY i.exerciceFiscal "
              + " ORDER BY i.exerciceFiscal "
        );

        try (PreparedStatement ps =
                     conn.prepareStatement(sql.toString())) {

            bindParameters(ps, args);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Long> valeurs =
                            new LinkedHashMap<>();

                    valeurs.put(
                            "allocations",
                            rs.getLong("alloc")
                    );
                    valeurs.put(
                            "coutProjet",
                            rs.getLong("cout")
                    );

                    result.put(
                            rs.getString("exercice"),
                            valeurs
                    );
                }
            }
        }

        return result;
    }


    private List<Map<String, Object>> getRepartitionBy(
            Map<String, String> filtres,
            String column
    ) throws SQLException {

        if (!REPARTITION_COLUMNS.contains(column)) {
            throw new IllegalArgumentException(
                    "Colonne de répartition non autorisée : "
                    + column
            );
        }

        List<Map<String, Object>> result =
                new ArrayList<>();

        List<Object> args = new ArrayList<>();

        StringBuilder sql = construireSelectRepartition(column);

        BaseSql base = construireBaseProjets(
                filtres, column, args
        );

        sql.append(base.sql);

        if (base.hasWhere) {
            sql.append(" AND i.").append(column)
               .append(" IS NOT NULL ");
        } else {
            sql.append(" WHERE i.").append(column)
               .append(" IS NOT NULL ");
        }

        if ("departement".equals(column)) {
            // La limite ne s'applique qu'aux départements physiques.
            sql.append(
                    " AND TRIM(i." + column + ") <> '"
                  + CODE_TERRITOIRE_NATIONAL + "' "
            );
            sql.append(
                    " GROUP BY i." + column
                  + " ORDER BY "
                  + " cout_total DESC "
                  + " LIMIT " + LIMIT_REPARTITION
            );

            executerRepartition(
                    sql.toString(), args, column, result
            );

            // Le Territoire National est toujours ajouté, hors limite.
            sql = construireSelectRepartition(column);
            sql.append(base.sql);

            if (base.hasWhere) {
                sql.append(" AND i.").append(column)
                   .append(" IS NOT NULL ");
            } else {
                sql.append(" WHERE i.").append(column)
                   .append(" IS NOT NULL ");
            }

            sql.append(
                    " AND TRIM(i." + column + ") = '"
                  + CODE_TERRITOIRE_NATIONAL + "' "
            );
            sql.append(
                    " GROUP BY i." + column
                  + " ORDER BY cout_total DESC "
            );

            executerRepartition(
                    sql.toString(), args, column, result
            );
        } else {
            sql.append(
                    " GROUP BY i." + column
                  + " ORDER BY cout_total DESC "
                  + " LIMIT " + LIMIT_REPARTITION
            );

            executerRepartition(
                    sql.toString(), args, column, result
            );
        }

        return result;
    }


    private static StringBuilder construireSelectRepartition(
            String column
    ) {

        StringBuilder sql = new StringBuilder();

        sql.append(" SELECT ");
        sql.append(" i.").append(column).append(" AS label, ");
        sql.append(" COUNT(*) AS nb_projets, ");
        sql.append(
                " COALESCE(SUM(ap.cout), 0) AS cout_total, "
        );
        sql.append(
                " COALESCE(SUM(i.alloc), 0) AS alloc "
        );

        return sql;
    }


    private void executerRepartition(
            String sql,
            List<Object> args,
            String column,
            List<Map<String, Object>> result
    ) throws SQLException {

        try (PreparedStatement ps =
                     conn.prepareStatement(sql)) {

            bindParameters(ps, args);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    String code = rs.getString("label");

                    Map<String, Object> row =
                            new LinkedHashMap<>();

                    row.put("code", code);
                    row.put(
                            "label",
                            convertirLibelle(column, code)
                    );
                    row.put(
                            "nbProjets",
                            rs.getLong("nb_projets")
                    );
                    row.put(
                            "coutTotal",
                            rs.getLong("cout_total")
                    );
                    row.put(
                            "allocations",
                            rs.getLong("alloc")
                    );

                    result.add(row);
                }
            }
        }
    }


    private static String convertirLibelle(
            String column,
            String value
    ) {

        if (value == null || value.isBlank()) {
            return "Non renseigné";
        }

        try {

            switch (column) {

                case "pouvoir":
                    return Constantes.getPouvoirLibelle(
                            Integer.parseInt(value)
                    );

                case "secteur":
                    return Constantes.getSecteurLibelle(
                            Integer.parseInt(value)
                    );

                case "entite": {

                    String code =
                            Constantes.resolveMinistereCode(value);

                    if (code == null) {
                        return value;
                    }

                    String nom = Constantes.getNomMinistereFromCode(code);

                    return nom != null ? nom : value;
                }

                case "departement": {

                    String normalized =
                            Constantes.normalizeDepartmentCode(value);

                    if (normalized == null) {
                        return value;
                    }

                    // Stratégie B : libellé explicite
                    if (CODE_TERRITOIRE_NATIONAL.equals(normalized)) {
                        return "Territoire National";
                    }

                    String libelle =
                            Constantes.getDepartementLibelle(normalized);

                    return (libelle != null && !libelle.isBlank())
                            ? libelle
                            : value;
                }

                default:
                    return value;
            }

        } catch (NumberFormatException e) {
            return value;
        }
    }


    private List<Map<String, Object>> getTopProjets(
            Map<String, String> filtres
    ) throws SQLException {

        List<Map<String, Object>> result =
                new ArrayList<>();

        List<Object> args = new ArrayList<>();

        StringBuilder sql = new StringBuilder();

        sql.append(" SELECT ");
        sql.append(" ap.projetId AS projetId, ");
        sql.append(" i.libelle AS libelle, ");
        sql.append(" i.departement AS departement, ");
        sql.append(" i.bailleur AS bailleur, ");
        sql.append(" ap.nb_activites AS nb_activites, ");
        sql.append(" ap.cout AS cout_total, ");
        sql.append(" COALESCE(i.alloc, 0) AS alloc ");

        BaseSql base = construireBaseProjets(
                filtres, null, args
        );

        sql.append(base.sql);

        sql.append(
                " ORDER BY ap.cout DESC "
              + " LIMIT " + LIMIT_PROJETS
        );

        try (PreparedStatement ps =
                     conn.prepareStatement(sql.toString())) {

            bindParameters(ps, args);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Map<String, Object> row =
                            new LinkedHashMap<>();

                    row.put(
                            "projetId",
                            rs.getString("projetId")
                    );
                    row.put(
                            "libelle",
                            rs.getString("libelle")
                    );
                    row.put(
                            "departement",
                            rs.getString("departement")
                    );
                    row.put(
                            "bailleur",
                            rs.getString("bailleur")
                    );

                    row.put("etatExecution", null);
                    row.put("dateDebut", null);
                    row.put("dateFinPrevue", null);

                    row.put(
                            "nbActivites",
                            rs.getLong("nb_activites")
                    );
                    row.put(
                            "coutTotal",
                            rs.getLong("cout_total")
                    );
                    row.put(
                            "allocations",
                            rs.getLong("alloc")
                    );

                    result.add(row);
                }
            }
        }

        return result;
    }


    private static boolean appendFilters(
            StringBuilder sql,
            List<Object> args,
            Map<String, String> filtres,
            String skipColumn
    ) {

        if (filtres == null || filtres.isEmpty()) {
            return false;
        }

        boolean actif = false;

        if (!"exerciceFiscal".equals(skipColumn)) {
            actif |= addFilter(
                    sql, args, filtres,
                    "exercice", "exerciceFiscal", false
            );
        }

        if (!"pouvoir".equals(skipColumn)) {
            actif |= addFilter(
                    sql, args, filtres,
                    "pouvoir", "pouvoir", true
            );
        }

        if (!"secteur".equals(skipColumn)) {
            actif |= addFilter(
                    sql, args, filtres,
                    "secteur", "secteur", true
            );
        }

        if (!"entite".equals(skipColumn)) {
            actif |= addFilter(
                    sql, args, filtres,
                    "entite", "entite", true
            );
        }

        if (!"departement".equals(skipColumn)) {
            actif |= addFilter(
                    sql, args, filtres,
                    "departement", "departement", false
            );
        }

        if (!"bailleur".equals(skipColumn)) {
            actif |= addFilter(
                    sql, args, filtres,
                    "bailleur", "bailleur", false
            );
        }

        actif |= addFilterProjet(sql, args, filtres);

        return actif;
    }

    private static boolean addFilter(
            StringBuilder sql,
            List<Object> args,
            Map<String, String> filtres,
            String paramKey,
            String column,
            boolean numeric
    ) {

        String value = filtres.get(paramKey);

        if (value == null
                || value.isBlank()
                || "TOUS".equalsIgnoreCase(value.trim())) {
            return false;
        }

        if (numeric) {
            try {
                args.add(Integer.valueOf(value.trim()));
            } catch (NumberFormatException e) {
                return false;
            }
        } else {
            args.add(value.trim());
        }

        sql.append(" AND src.")
           .append(column)
           .append(" = ?");

        return true;
    }

    private static boolean addFilterProjet(
            StringBuilder sql,
            List<Object> args,
            Map<String, String> filtres
    ) {

        String value = filtres.get("projet");

        if (value == null
                || value.isBlank()
                || "TOUS".equalsIgnoreCase(value.trim())) {
            return false;
        }

        args.add(value.trim());

        sql.append(" AND LOWER(TRIM(src.projetId)) = LOWER(TRIM(?))");

        return true;
    }

    private static void bindParameters(
            PreparedStatement ps,
            List<Object> args
    ) throws SQLException {

        for (int i = 0; i < args.size(); i++) {
            ps.setObject(i + 1, args.get(i));
        }
    }
}