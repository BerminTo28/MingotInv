import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/rapports-reamenagements")
public class HandlerRapportsReamenagements extends HttpServlet {

    private static final Logger LOGGER =
            Logger.getLogger(HandlerRapportsReamenagements.class.getName());

    private static final Set<String> DIMENSIONS = Set.of(
            "projet", "exercice", "entite", "bailleur", "type",
            "secteur", "pouvoir", "annee"
    );

    private static final Pattern CODE_ENTRE_PARENTHESES =
            Pattern.compile("\\((\\d{4})\\)");

    private static final Pattern CODE_4_CHIFFRES =
            Pattern.compile("^\\d{4}$");

    // ============================================================
    // doGet / doPost
    // ============================================================

    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {
            sendJsonError(response, "Session expirée",
                    HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");

        if (currentUser == null || currentAcces == null
                || !currentAcces.isAccesConnexion()
                || !currentAcces.hasRead("reamenagements")) {

            sendJsonError(response, "Accès refusé",
                    HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        ThemeConfig theme = ThemeResolver.resolve(request);
        ThemeDefined themeDefined = ThemeDefined.fromThemeConfig(theme);

        session.setAttribute(ThemeResolver.SESSION_ATTR, theme);
        session.setAttribute("themeDefined", themeDefined);

        try {

            Map<String, String> criteres = extractCriteres(request);

            String dimension = criteres.getOrDefault("dimension", "projet");
            if ("ministere".equals(dimension)) dimension = "entite";
            if (!DIMENSIONS.contains(dimension)) dimension = "projet";
            criteres.put("dimension", dimension);

            List<ReamenagementLigneDetail> lignes = chargerReamenagements(criteres);

            LOGGER.info(() -> "[RapportsReamenagements] lignes="
                    + lignes.size()
                    + ", dimension=" + criteres.get("dimension")
                    + ", criteres=" + criteres);

            Map<String, Object> data = new LinkedHashMap<>();
            data.put("criteres", criteres);
            data.put("dimension", criteres.get("dimension"));
            data.put("totauxGeneraux", computeTotauxGeneraux(lignes));
            data.put("synthese", buildSyntheseParDimension(lignes, criteres.get("dimension")));
            data.put("reamenagements", buildListeDetaillee(lignes));
            data.put("options", buildOptions());
            data.put("theme", buildThemePayload(theme, themeDefined));

            sendJson(response, data, HttpServletResponse.SC_OK);

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "[RapportsReamenagements] Erreur SQL", e);
            sendJsonError(response,
                    "Impossible de charger les rapports de réaménagements.",
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "[RapportsReamenagements] Erreur inattendue", e);
            sendJsonError(response, "Erreur interne lors du chargement des rapports.",
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }

    // ============================================================
    // THÈME
    // ============================================================

    private Map<String, Object> buildThemePayload(
            ThemeConfig theme,
            ThemeDefined themeDefined) {

        Map<String, Object> t = new LinkedHashMap<>();
        t.put("mode", theme.getMode() != null ? theme.getMode().name() : "LIGHT");
        t.put("primaire", themeDefined.getPrimaire());
        t.put("accent", themeDefined.getAccent());
        t.put("danger", themeDefined.getDanger());
        t.put("css", theme.toCss());
        return t;
    }

    // ============================================================
    // CRITÈRES
    // ============================================================

    private Map<String, String> extractCriteres(HttpServletRequest req) {

        Map<String, String> m = new LinkedHashMap<>();

        String[] keys = {
            "dimension",
            "exercice",
            "entite",
            "bailleur",
            "typeReamenagement",
            "secteur",
            "pouvoir",
            "dateDebut",
            "dateFin",
            "typeBudget"
        };

        for (String key : keys) {
            String v = req.getParameter(key);
            if (v == null || v.isBlank()) continue;
            v = v.trim();

            switch (key) {
                case "secteur", "pouvoir" -> v = codeAvantPipe(v);
                case "entite"             -> v = normaliserEntite(v);
                default -> { }
            }

            if (!v.isBlank()) m.put(key, v);
        }

        // projetId : multi-valeurs (case à cocher multiple)
        String[] projetIds = req.getParameterValues("projetId");
        if (projetIds != null && projetIds.length > 0) {
            List<String> ids = new ArrayList<>();
            for (String pid : projetIds) {
                if (pid == null) continue;
                String p = pid.trim();
                if (p.isEmpty()) continue;
                if (!ids.contains(p)) ids.add(p);
            }
            if (!ids.isEmpty()) {
                m.put("projetIds", String.join(",", ids));
            }
        }

        return m;
    }

    private static String codeAvantPipe(String v) {
        if (v == null) return "";
        int i = v.indexOf('|');
        return (i >= 0 ? v.substring(0, i) : v).trim();
    }

    private static String normaliserEntite(String valeur) {

        String v = codeAvantPipe(valeur);

        if (v.matches("\\d{4}")) return v;

        Matcher m = CODE_ENTRE_PARENTHESES.matcher(v);
        if (m.find()) return m.group(1);

        if (v.matches("\\d{11}")) return v.substring(0, 4);

        String resolu = Constantes.resolveMinistereCode(v);
        return resolu != null ? resolu : v;
    }

    // ============================================================
    // CODES DÉDUITS DU PROJET
    // ============================================================

    private static int pouvoirDepuisProjet(String projetId) {
        return (projetId != null && projetId.length() >= 1)
                ? valeurOuZero(projetId.substring(0, 1))
                : 0;
    }

    private static int secteurDepuisProjet(String projetId) {
        return (projetId != null && projetId.length() >= 2)
                ? valeurOuZero(projetId.substring(1, 2))
                : 0;
    }

    private static int entiteDepuisProjet(String projetId) {
        return (projetId != null && projetId.length() >= 4)
                ? valeurOuZero(projetId.substring(0, 4))
                : 0;
    }

    private static int valeurOuZero(String s) {
        Integer v = tryParseInt(s);
        return v != null ? v : 0;
    }

    // ============================================================
    // CHARGEMENT DES RÉAMÉNAGEMENTS
    // ============================================================

    private List<ReamenagementLigneDetail> chargerReamenagements(
            Map<String, String> c) throws SQLException {

        List<ReamenagementLigneDetail> result = new ArrayList<>();

        StringBuilder sql = new StringBuilder("""
            SELECT
                r.id,
                r.projetIdSource,
                r.projetIdDestination,
                r.exerciceFiscal,
                r.alineaSource,
                r.montantTotalTransfert,
                r.motif,
                r.typeReamenagement,
                r.importedBy,
                r.dateCreation,
                l.sens,
                l.alineaId,
                l.montant
            FROM reamenagements r
            LEFT JOIN reamenagement_lignes l
                ON l.reamenagementId = r.id
            WHERE 1=1
            """);

        List<Object> params = new ArrayList<>();

        // EXERCICE
        if (c.get("exercice") != null) {
            sql.append(" AND r.exerciceFiscal COLLATE utf8mb4_unicode_ci = ? ");
            params.add(c.get("exercice"));
        }

        // ENTITÉ (ministère) — 4 premiers chiffres, source ET destination
      if (c.get("entite") != null) {
    String ent = c.get("entite");
    if (CODE_4_CHIFFRES.matcher(ent).matches()) {
        sql.append(" AND LEFT(r.projetIdSource, 4) = ? ");
        sql.append(" AND LEFT(r.projetIdDestination, 4) = ? ");  // ← même ministère
        params.add(ent);
        params.add(ent);
    }
}

        // PROJET (multi-valeurs)
        if (c.get("projetIds") != null && !c.get("projetIds").isBlank()) {
            String[] ids = c.get("projetIds").split(",");
            if (ids.length > 0) {
                StringBuilder in = new StringBuilder();
                for (int i = 0; i < ids.length; i++) {
                    if (i > 0) in.append(",");
                    in.append("?");
                }
                sql.append(" AND ( ")
                   .append("r.projetIdSource COLLATE utf8mb4_unicode_ci IN (").append(in).append(")")
                   .append(" OR ")
                   .append("r.projetIdDestination COLLATE utf8mb4_unicode_ci IN (").append(in).append(")")
                   .append(" ) ");
                for (String id : ids) params.add(id.trim());
                for (String id : ids) params.add(id.trim());
            }
        }

        // TYPE RÉAMÉNAGEMENT
        if (c.get("typeReamenagement") != null) {
            sql.append(" AND r.typeReamenagement COLLATE utf8mb4_unicode_ci = ? ");
            params.add(c.get("typeReamenagement"));
        }

        // TYPE BUDGET (colonne ajoutée par MigrationManager)
        if (c.get("typeBudget") != null) {
    sql.append(" AND (r.typeBudget IS NULL OR r.typeBudget COLLATE utf8mb4_unicode_ci = ?) ");
    params.add(c.get("typeBudget"));
}

        // BAILLEUR — via projets (source de vérité)
        if (c.get("bailleur") != null) {
            sql.append("""
                 AND r.projetIdSource COLLATE utf8mb4_unicode_ci IN (
                     SELECT DISTINCT p.projetId COLLATE utf8mb4_unicode_ci
                     FROM projets p
                     WHERE p.bailleurId COLLATE utf8mb4_unicode_ci = ?
                 )
                """);
            params.add(c.get("bailleur"));
        }

        // SECTEUR : 2e chiffre
        if (c.get("secteur") != null) {
            sql.append(" AND SUBSTRING(r.projetIdSource, 2, 1) = ? ");
            params.add(c.get("secteur"));
        }

        // POUVOIR : 1er chiffre
        if (c.get("pouvoir") != null) {
            sql.append(" AND LEFT(r.projetIdSource, 1) = ? ");
            params.add(c.get("pouvoir"));
        }

        // DATES
        if (c.get("dateDebut") != null) {
            sql.append(" AND r.dateCreation >= ? ");
            params.add(c.get("dateDebut") + " 00:00:00");
        }
        if (c.get("dateFin") != null) {
            sql.append(" AND r.dateCreation <= ? ");
            params.add(c.get("dateFin") + " 23:59:59");
        }

        sql.append("""
             ORDER BY
                r.dateCreation DESC,
                r.id DESC,
                l.sens,
                l.alineaId
            """);

        LOGGER.info(() -> "[RapportsReamenagements] SQL=" + sql
                + " | params=" + params);

        Map<String, InfosProjet> cache = new HashMap<>();

        try (Connection conn = DatabaseConnection.getInstance()
                    .getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ReamenagementLigneDetail d = new ReamenagementLigneDetail();

                    d.id = rs.getInt("id");
                    d.projetIdSource = rs.getString("projetIdSource");
                    d.projetIdDestination = rs.getString("projetIdDestination");
                    d.exerciceFiscal = rs.getString("exerciceFiscal");
                    d.alineaSource = rs.getInt("alineaSource");
                    d.montantTotal = rs.getLong("montantTotalTransfert");
                    d.motif = rs.getString("motif");
                    d.typeReamenagement = rs.getString("typeReamenagement");
                    d.importedBy = rs.getString("importedBy");
                    d.dateCreation = rs.getTimestamp("dateCreation");
                    d.sens = rs.getString("sens");
                    d.alineaId = rs.getInt("alineaId");
                    d.montant = rs.getLong("montant");

                    enrichir(conn, d, cache);
                    result.add(d);
                }
            }
        }

        return result;
    }

    // ============================================================
    // ENRICHISSEMENT
    //   - entite/secteur/pouvoir : déduits du projetId (pas de DB)
    //   - libellé + bailleur : lus dans `projets` en priorité,
    //     complétés depuis `investissements` si absents.
    // ============================================================

    private void enrichir(Connection conn,
                          ReamenagementLigneDetail d,
                          Map<String, InfosProjet> cache) throws SQLException {

        d.entite  = entiteDepuisProjet(d.projetIdSource);
        d.secteur = secteurDepuisProjet(d.projetIdSource);
        d.pouvoir = pouvoirDepuisProjet(d.projetIdSource);

        String cle = d.projetIdSource + "|" + d.exerciceFiscal;

        InfosProjet infos = cache.get(cle);
        if (infos == null) {
            infos = lireInfosProjet(conn, d.projetIdSource, d.exerciceFiscal);
            cache.put(cle, infos);
        }

        d.libelleProjet = infos.libelle;
        d.bailleur      = infos.bailleur;
    }

    /**
     * Lit le libellé et le bailleur d'un projet.
     * 1) Priorité à `projets` (source de vérité).
     * 2) Si l'un ou l'autre est null/vide, on complète depuis
     *    `investissements` (table de détail historique).
     */
    private InfosProjet lireInfosProjet(Connection conn,
                                        String projetId,
                                        String exercice) throws SQLException {

        InfosProjet infos = new InfosProjet();

        // ---------- 1) PROJETS ----------
        String sqlProjets = """
            SELECT
                MAX(activite)   AS libelle,
                MAX(bailleurId) AS bailleur
            FROM projets
            WHERE projetId COLLATE utf8mb4_unicode_ci = ?
              AND exerciceFiscal COLLATE utf8mb4_unicode_ci = ?
            """;

        try (PreparedStatement ps = conn.prepareStatement(sqlProjets)) {
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    infos.libelle = rs.getString("libelle");
                    infos.bailleur = rs.getString("bailleur");
                }
            }
        }

        boolean libelleManquant  = (infos.libelle == null || infos.libelle.isBlank());
        boolean bailleurManquant = (infos.bailleur == null || infos.bailleur.isBlank());

        if (!libelleManquant && !bailleurManquant) {
            return infos;
        }

        // ---------- 2) FALLBACK INVESTISSEMENTS ----------
        String sqlInvest = """
            SELECT
                MAX(libelle)  AS libelle,
                MAX(bailleur) AS bailleur
            FROM investissements
            WHERE projetId COLLATE utf8mb4_unicode_ci = ?
              AND exerciceFiscal COLLATE utf8mb4_unicode_ci = ?
            """;

        try (PreparedStatement ps = conn.prepareStatement(sqlInvest)) {
            ps.setString(1, projetId);
            ps.setString(2, exercice);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    if (libelleManquant)  infos.libelle  = rs.getString("libelle");
                    if (bailleurManquant) infos.bailleur = rs.getString("bailleur");
                }
            }
        }

        return infos;
    }

    // ============================================================
    // TOTAUX GÉNÉRAUX
    // ============================================================

    private Map<String, Object> computeTotauxGeneraux(
            List<ReamenagementLigneDetail> lignes) {

        long totalSource = 0;
        long totalDest = 0;

        Set<Integer> idsUniques = new LinkedHashSet<>();
        Set<String> projets = new LinkedHashSet<>();

        if (lignes != null) {
            for (ReamenagementLigneDetail d : lignes) {
                if (d == null) continue;

                idsUniques.add(d.id);

                if ("SOURCE".equalsIgnoreCase(d.sens)) {
                    totalSource += d.montant;
                } else if ("DEST".equalsIgnoreCase(d.sens)) {
                    totalDest += d.montant;
                }

                if (d.projetIdSource != null) projets.add(d.projetIdSource);
                if (d.projetIdDestination != null) projets.add(d.projetIdDestination);
            }
        }

        Map<String, Object> totaux = new LinkedHashMap<>();
        totaux.put("nbReamenagements", idsUniques.size());
        totaux.put("nbLignes", lignes != null ? lignes.size() : 0);
        totaux.put("nbProjets", projets.size());
        totaux.put("totalSource", totalSource);
        totaux.put("totalDestination", totalDest);
        totaux.put("totalTransfere", Math.min(totalSource, totalDest));
        return totaux;
    }

    // ============================================================
    // SYNTHÈSE PAR DIMENSION
    // ============================================================

    private List<Map<String, Object>> buildSyntheseParDimension(
            List<ReamenagementLigneDetail> lignes,
            String dimension) {

        if (lignes == null || lignes.isEmpty()) return new ArrayList<>();

        Map<String, Agg> aggregats = new TreeMap<>();

        for (ReamenagementLigneDetail d : lignes) {
            if (d == null) continue;
            if (!"SOURCE".equalsIgnoreCase(d.sens)) continue;

            String code;
            String libelle;

            switch (dimension) {
                case "projet" -> {
                    code = safe(d.projetIdSource);
                    libelle = safe(d.libelleProjet);
                }
                case "exercice", "annee" -> {
                    code = safe(d.exerciceFiscal);
                    libelle = code;
                }
                case "entite" -> {
                    code = String.format("%04d", d.entite);
                    String sigle = Constantes.getSigleFromCode(code);
                    libelle = sigle != null ? sigle : code;
                }
                case "bailleur" -> {
                    code = safe(d.bailleur);
                    libelle = code;
                }
                case "type" -> {
                    code = safe(d.typeReamenagement);
                    libelle = code;
                }
                case "secteur" -> {
                    code = String.valueOf(d.secteur);
                    libelle = Constantes.getSecteurLibelle(d.secteur);
                }
                case "pouvoir" -> {
                    code = String.valueOf(d.pouvoir);
                    libelle = Constantes.getPouvoirLibelle(d.pouvoir);
                }
                default -> {
                    code = "—";
                    libelle = "—";
                }
            }

            if (code == null || code.isBlank()) code = "Non spécifié";
            if (libelle == null || libelle.isBlank()) libelle = code;

            final String cFinal = code;
            final String lFinal = libelle;

            aggregats.computeIfAbsent(cFinal, k -> new Agg(lFinal)).add(d);
        }

        long totalGlobal = aggregats.values()
                .stream()
                .mapToLong(a -> a.montant)
                .sum();

        List<Map<String, Object>> liste = new ArrayList<>();

        for (Map.Entry<String, Agg> e : aggregats.entrySet()) {
            Agg a = e.getValue();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", e.getKey());
            row.put("libelle", a.libelle);
            row.put("nbReamenagements", a.reams.size());
            row.put("nbProjets", a.projets.size());
            row.put("montantTotal", a.montant);
            row.put("poids", pct(a.montant, totalGlobal));
            liste.add(row);
        }

        liste.sort((x, y) -> Long.compare(
                ((Number) y.get("montantTotal")).longValue(),
                ((Number) x.get("montantTotal")).longValue()
        ));

        return liste;
    }

    // ============================================================
    // LISTE DÉTAILLÉE
    // ============================================================

    private List<Map<String, Object>> buildListeDetaillee(
            List<ReamenagementLigneDetail> lignes) {

        if (lignes == null) return new ArrayList<>();

        Map<Integer, Map<String, Object>> parId = new LinkedHashMap<>();

        for (ReamenagementLigneDetail d : lignes) {
            if (d == null) continue;

            Map<String, Object> ream = parId.computeIfAbsent(d.id, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", d.id);
                m.put("projetIdSource", d.projetIdSource);
                m.put("libelleProjet", d.libelleProjet);
                m.put("projetIdDestination", d.projetIdDestination);
                m.put("exerciceFiscal", d.exerciceFiscal);
                m.put("alineaSource", d.alineaSource);
                m.put("montantTotal", d.montantTotal);
                m.put("typeReamenagement", d.typeReamenagement);
                m.put("motif", d.motif);
                m.put("importedBy", d.importedBy);
                m.put("dateCreation", d.dateCreation != null ? d.dateCreation.toString() : "");
                m.put("bailleur", d.bailleur);
                m.put("entite", String.format("%04d", d.entite));
                m.put("secteur", d.secteur);
                m.put("secteurLibelle", Constantes.getSecteurLibelle(d.secteur));
                m.put("pouvoir", d.pouvoir);
                m.put("pouvoirLibelle", Constantes.getPouvoirLibelle(d.pouvoir));
                m.put("lignes", new ArrayList<Map<String, Object>>());
                return m;
            });

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> ls = (List<Map<String, Object>>) ream.get("lignes");

            Map<String, Object> ligne = new LinkedHashMap<>();
            ligne.put("sens", d.sens);
            ligne.put("alineaId", d.alineaId);
            ligne.put("montant", d.montant);
            ls.add(ligne);
        }

        return new ArrayList<>(parId.values());
    }

    // ============================================================
    // OPTIONS
    // ============================================================

    private Map<String, Object> buildOptions() throws SQLException {

        Map<String, Object> options = new LinkedHashMap<>();

        Set<String> exercices = new TreeSet<>();
        Set<String> entites = new TreeSet<>();
        Set<String> projets = new TreeSet<>();
        Set<String> bailleurs = new TreeSet<>();
        Set<String> types = new TreeSet<>();
        Set<String> secteurs = new TreeSet<>();
        Set<String> pouvoirs = new TreeSet<>();

        String sql = """
            SELECT
                r.exerciceFiscal,
                r.projetIdSource,
                r.typeReamenagement,
                MAX(p.activite)   AS libelle,
                MAX(p.bailleurId) AS bailleur
            FROM reamenagements r
            LEFT JOIN projets p
                ON p.projetId COLLATE utf8mb4_unicode_ci
                   = r.projetIdSource COLLATE utf8mb4_unicode_ci
               AND p.exerciceFiscal COLLATE utf8mb4_unicode_ci
                   = r.exerciceFiscal COLLATE utf8mb4_unicode_ci
            GROUP BY
                r.exerciceFiscal,
                r.projetIdSource,
                r.typeReamenagement
            ORDER BY
                r.exerciceFiscal DESC,
                r.projetIdSource
            """;

        try (Connection conn = DatabaseConnection.getInstance()
                    .getDataSource().getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                String ex = rs.getString("exerciceFiscal");
                if (ex != null && !ex.isBlank()) exercices.add(ex);

                String pid = rs.getString("projetIdSource");
                String lib = rs.getString("libelle");

                if (pid != null && !pid.isBlank()) {
                    projets.add(pid + "|" + (lib != null ? lib : pid));
                }

                int ent = entiteDepuisProjet(pid);
                if (ent > 0) {
                    String code = String.format("%04d", ent);
                    String sigle = Constantes.getSigleFromCode(code);
                    entites.add(code + "|" + (sigle != null ? sigle : code));
                }

                String bailleur = rs.getString("bailleur");
                if (bailleur != null && !bailleur.isBlank()) bailleurs.add(bailleur);

                String type = rs.getString("typeReamenagement");
                if (type != null && !type.isBlank()) types.add(type);

                int secteur = secteurDepuisProjet(pid);
                if (secteur > 0) {
                    secteurs.add(secteur + "|" + Constantes.getSecteurLibelle(secteur));
                }

                int pouvoir = pouvoirDepuisProjet(pid);
                if (pouvoir > 0) {
                    pouvoirs.add(pouvoir + "|" + Constantes.getPouvoirLibelle(pouvoir));
                }
            }
        }

        options.put("exercices", new ArrayList<>(exercices));
        options.put("entites", new ArrayList<>(entites));
        options.put("projets", new ArrayList<>(projets));
        options.put("bailleurs", new ArrayList<>(bailleurs));
        options.put("types", new ArrayList<>(types));
        options.put("secteurs", new ArrayList<>(secteurs));
        options.put("pouvoirs", new ArrayList<>(pouvoirs));
        options.put("dimensions", new ArrayList<>(DIMENSIONS));

        return options;
    }

    // ============================================================
    // AGRÉGAT INTERNE
    // ============================================================

    private static class Agg {
        String libelle;
        long montant = 0;
        Set<Integer> reams = new LinkedHashSet<>();
        Set<String> projets = new LinkedHashSet<>();

        Agg(String libelle) {
            this.libelle = libelle;
        }

        void add(ReamenagementLigneDetail d) {
            montant += d.montant;
            reams.add(d.id);
            if (d.projetIdSource != null) projets.add(d.projetIdSource);
            if (d.projetIdDestination != null) projets.add(d.projetIdDestination);
        }
    }

    private static class InfosProjet {
        String libelle;
        String bailleur;
    }

    private static class ReamenagementLigneDetail {
        int id;
        String projetIdSource;
        String projetIdDestination;
        String exerciceFiscal;
        int alineaSource;
        long montantTotal;
        String motif;
        String typeReamenagement;
        String importedBy;
        java.sql.Timestamp dateCreation;

        String sens;
        int alineaId;
        long montant;

        String libelleProjet;
        String bailleur;

        int entite;
        int secteur;
        int pouvoir;
    }

    // ============================================================
    // UTILITAIRES
    // ============================================================

    private static double pct(long valeur, long total) {
        if (total <= 0) return 0.0;
        return (valeur * 100.0) / total;
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }

    private static Integer tryParseInt(String s) {
        if (s == null) return null;
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ============================================================
    // JSON
    // ============================================================

    private void sendJson(HttpServletResponse resp,
                          Map<String, Object> data,
                          int status) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("data", data);
        writeJson(resp, payload, status);
    }

    private void sendJsonError(HttpServletResponse resp,
                               String message,
                               int status) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", message);
        writeJson(resp, payload, status);
    }

    private void writeJson(HttpServletResponse resp,
                           Map<String, Object> payload,
                           int status) throws IOException {
        String json = toJson(payload);
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        try (PrintWriter out = resp.getWriter()) {
            out.write(json);
        }
    }

    private static String toJson(Object o) {
        if (o == null) return "null";
        if (o instanceof String s) return quote(s);
        if (o instanceof Boolean b) return b.toString();
        if (o instanceof Number n) return numberToJson(n);

        if (o instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append(quote(String.valueOf(e.getKey()))).append(':');
                sb.append(toJson(e.getValue()));
            }
            return sb.append('}').toString();
        }

        if (o instanceof Iterable<?> it) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object v : it) {
                if (!first) sb.append(',');
                first = false;
                sb.append(toJson(v));
            }
            return sb.append(']').toString();
        }

        return quote(String.valueOf(o));
    }

    private static String numberToJson(Number n) {
        if (n == null) return "null";
        if (n instanceof Double || n instanceof Float) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) return "0";
            double arrondi = Math.round(d * 100.0) / 100.0;
            return String.valueOf(arrondi);
        }
        return n.toString();
    }

    private static String quote(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder(s.length() + 2);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }
}