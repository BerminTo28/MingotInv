import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.sql.DataSource;


public class LoadtzData {

    private static final Logger LOGGER = Logger.getLogger(LoadtzData.class.getName());

    private final DataSource dataSource;

    public LoadtzData() {
        this.dataSource = DatabaseConnection.getInstance().getDataSource();
    }

    public LoadtzData(DataSource dataSource) {
        this.dataSource = dataSource;
    }

   public Long insert(Loadtz l) {
    if (l == null) return null;

    String sql = """
        INSERT INTO loadtz (
            code, date_reception, date_envoi, type_budget,
            reference_dgb, reference_mef, reference_correspondance,
            entite, annee_fiscale, objet, projet_id, libelle_projet,
            mail_user, type_fichier, chemin_fichier, nom_fichier,
            taille_fichier, mime_type, sens, statut, commentaire, source,
            user_email
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """;

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

        int i = 1;
        // ✅ Utilisation de setNullableString pour toutes les colonnes optionnelles
        setNullableString(ps, i++, l.getCode());
        ps.setTimestamp(i++, toTimestamp(l.getDateReception()));
        ps.setTimestamp(i++, toTimestamp(l.getDateEnvoi()));
        setNullableString(ps, i++, l.getTypeBudget());
        setNullableString(ps, i++, l.getReference());
        setNullableString(ps, i++, l.getReferenceMef());
        setNullableString(ps, i++, l.getReferenceCorrespondance());
        setNullableString(ps, i++, l.getEntite());
        setNullableString(ps, i++, l.getAnneeFiscale());
        setNullableString(ps, i++, l.getObjet());
        setNullableString(ps, i++, l.getProjetId());
        setNullableString(ps, i++, l.getLibelleProjet());
        setNullableString(ps, i++, l.getMailUser());
        setNullableString(ps, i++, l.getTypeFichier());
        setNullableString(ps, i++, l.getCheminFichier());
        setNullableString(ps, i++, l.getNomFichier());
        ps.setLong(i++, l.getTailleFichier());
        setNullableString(ps, i++, l.getMimeType());
        setNullableString(ps, i++, l.getSens());
        setNullableString(ps, i++, l.getStatut());
        setNullableString(ps, i++, l.getCommentaire());
        setNullableString(ps, i++, l.getSource() != null ? l.getSource() : "LOCAL");
        setNullableString(ps, i,   l.getMailUser());

        int affected = ps.executeUpdate();
        if (affected == 0) return null;

        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) {
                long id = keys.getLong(1);
                l.setId(id);
                LOGGER.fine(() -> "✅ Loadtz inséré, id=" + id);
                return id;
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur insert Loadtz", e);
    }
    return null;
}


    public boolean update(Loadtz l) {
        if (l == null || l.getId() == null) return false;

        String sql = """
            UPDATE loadtz SET
                code = ?,
                date_reception = ?,
                date_envoi = ?,
                type_budget = ?,
                reference_dgb = ?,
                reference_mef = ?,
                reference_correspondance = ?,
                entite = ?,
                annee_fiscale = ?,
                objet = ?,
                projet_id = ?,
                libelle_projet = ?,
                mail_user = ?,
                type_fichier = ?,
                chemin_fichier = ?,
                nom_fichier = ?,
                taille_fichier = ?,
                mime_type = ?,
                sens = ?,
                statut = ?,
                commentaire = ?,
                source = ?,
                user_email = ?,
                last_modified = CURRENT_TIMESTAMP
            WHERE id = ?
            """;

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            int i = 1;
            ps.setString(i++, l.getCode());
            ps.setTimestamp(i++, toTimestamp(l.getDateReception()));
            ps.setTimestamp(i++, toTimestamp(l.getDateEnvoi()));
            ps.setString(i++, l.getTypeBudget());
            ps.setString(i++, l.getReference());
            ps.setString(i++, l.getReferenceMef());
            ps.setString(i++, l.getReferenceCorrespondance());
            ps.setString(i++, l.getEntite());
            ps.setString(i++, l.getAnneeFiscale());
            ps.setString(i++, l.getObjet());
            ps.setString(i++, l.getProjetId());
            ps.setString(i++, l.getLibelleProjet());
            ps.setString(i++, l.getMailUser());
            ps.setString(i++, l.getTypeFichier());
            ps.setString(i++, l.getCheminFichier());
            ps.setString(i++, l.getNomFichier());
            ps.setLong(i++, l.getTailleFichier());
            ps.setString(i++, l.getMimeType());
            ps.setString(i++, l.getSens());
            ps.setString(i++, l.getStatut());
            ps.setString(i++, l.getCommentaire());
            ps.setString(i++, l.getSource());
            ps.setString(i++, l.getMailUser());
            ps.setLong(i,   l.getId());

            int affected = ps.executeUpdate();
            return affected > 0;

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur update Loadtz id=" + l.getId(), e);
            return false;
        }
    }


    public boolean delete(Long id) {
        if (id == null) return false;
        String sql = "DELETE FROM loadtz WHERE id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur delete Loadtz id=" + id, e);
            return false;
        }
    }


    public Loadtz findById(Long id) {
        if (id == null) return null;

        String sql = "SELECT * FROM loadtz WHERE id = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return map(rs);
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur findById Loadtz id=" + id, e);
        }
        return null;
    }


    public List<Loadtz> findAll() {
        String sql = "SELECT * FROM loadtz ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC";
        return executerRequete(sql, null);
    }

    public List<Loadtz> findByProjet(String projetId) {
        if (projetId == null || projetId.isBlank()) return new ArrayList<>();
        String sql = "SELECT * FROM loadtz WHERE projet_id = ? "
                   + "ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC";
        return executerRequete(sql, ps -> ps.setString(1, projetId));
    }


    public List<Loadtz> findByEntite(String entite) {
        if (entite == null || entite.isBlank()) return new ArrayList<>();
        String sql = "SELECT * FROM loadtz WHERE entite = ? "
                   + "ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC";
        return executerRequete(sql, ps -> ps.setString(1, entite));
    }


    public List<Loadtz> findBySens(String sens) {
        if (sens == null || sens.isBlank()) return new ArrayList<>();
        String sql = "SELECT * FROM loadtz WHERE sens = ? "
                   + "ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC";
        return executerRequete(sql, ps -> ps.setString(1, sens));
    }


    public List<Loadtz> findByStatut(String statut) {
        if (statut == null || statut.isBlank()) return new ArrayList<>();
        String sql = "SELECT * FROM loadtz WHERE statut = ? "
                   + "ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC";
        return executerRequete(sql, ps -> ps.setString(1, statut));
    }

    public List<Loadtz> findByUser(String mailUser) {
        if (mailUser == null || mailUser.isBlank()) return new ArrayList<>();
        String sql = "SELECT * FROM loadtz WHERE mail_user = ? "
                   + "ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC";
        return executerRequete(sql, ps -> ps.setString(1, mailUser));
    }

public static class FiopMontant {
    public String projetId;
    public double montantInitial;
    public double montantRectifie;
    public String typeFiop;
}


public List<FiopMontant> findFiopMontants(Long loadtzId) {
    List<FiopMontant> list = new ArrayList<>();
    if (loadtzId == null) return list;

    String sql = "SELECT projet_id, type_fiop, montant_initial, montant_rectifie "
               + "FROM fiop_montants WHERE loadtz_id = ? ORDER BY projet_id";

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {
        ps.setLong(1, loadtzId);
        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                FiopMontant f = new FiopMontant();
                f.projetId         = rs.getString("projet_id");
                f.typeFiop         = rs.getString("type_fiop");
                f.montantInitial   = rs.getDouble("montant_initial");
                f.montantRectifie  = rs.getDouble("montant_rectifie");
                list.add(f);
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur findFiopMontants", e);
    }
    return list;
}


public Map<String, FiopMontant> findFiopMontantsMap(Long loadtzId) {
    Map<String, FiopMontant> map = new LinkedHashMap<>();
    for (FiopMontant f : findFiopMontants(loadtzId)) {
        map.put(f.projetId, f);
    }
    return map;
}


public List<String> findDistinctExercices() {
    List<String> list = new ArrayList<>();
    String sql = "SELECT DISTINCT annee_fiscale FROM loadtz "
               + "WHERE annee_fiscale IS NOT NULL AND annee_fiscale <> '' "
               + "ORDER BY annee_fiscale DESC";

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql);
         ResultSet rs = ps.executeQuery()) {

        while (rs.next()) {
            String v = rs.getString("annee_fiscale");
            if (v != null && !v.isBlank()) {
                list.add(v.trim());
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur findDistinctExercices (loadtz)", e);
    }
    return list;
}


public List<String> findDistinctTypeBudgets() {
    List<String> list = new ArrayList<>();
    String sql = "SELECT DISTINCT type_budget FROM loadtz "
               + "WHERE type_budget IS NOT NULL AND type_budget <> '' "
               + "ORDER BY type_budget";

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql);
         ResultSet rs = ps.executeQuery()) {

        while (rs.next()) {
            String v = rs.getString("type_budget");
            if (v != null && !v.isBlank()) {
                list.add(v.trim());
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur findDistinctTypeBudgets (loadtz)", e);
    }
    return list;
}


public List<String> findDistinctEntites() {
    List<String> list = new ArrayList<>();
    String sql = "SELECT DISTINCT entite FROM loadtz "
               + "WHERE entite IS NOT NULL AND entite <> '' "
               + "ORDER BY entite";

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql);
         ResultSet rs = ps.executeQuery()) {

        while (rs.next()) {
            String v = rs.getString("entite");
            if (v != null && !v.isBlank()) {
                list.add(v.trim());
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur findDistinctEntites (loadtz)", e);
    }
    return list;
}


public List<String> findDistinctProjetIds() {
    List<String> list = new ArrayList<>();
    String sql = "SELECT DISTINCT projet_id FROM loadtz "
               + "WHERE projet_id IS NOT NULL AND projet_id <> '' "
               + "ORDER BY projet_id";

    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql);
         ResultSet rs = ps.executeQuery()) {

        while (rs.next()) {
            String v = rs.getString("projet_id");
            if (v != null && !v.isBlank()) {
                list.add(v.trim());
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur findDistinctProjetIds (loadtz)", e);
    }
    return list;
}

public List<Loadtz> findWithFilters(String sens,
                                     String statut,
                                     String projetId,
                                     String entite,
                                     String exercice,
                                     String reference,
                                     String typeBudget,
                                     String referenceMef,
                                     String referenceCorrespondance,
                                     String mois) {

    StringBuilder sql = new StringBuilder("SELECT * FROM loadtz WHERE 1=1");
    List<Object> params = new ArrayList<>();

    // 1) Sens
    if (sens != null && !sens.isBlank()) {
        sql.append(" AND sens = ?");
        params.add(sens.trim());
    }

    // 2) Statut
    if (statut != null && !statut.isBlank()) {
        sql.append(" AND statut = ?");
        params.add(statut.trim());
    }

    // 3) Projet ID
    if (projetId != null && !projetId.isBlank()) {
        sql.append(" AND projet_id = ?");
        params.add(projetId.trim());
    }

    // 4) Entité
    if (entite != null && !entite.isBlank()) {
        sql.append(" AND entite = ?");
        params.add(entite.trim());
    }

    // 5) Exercice fiscal
    if (exercice != null && !exercice.isBlank()) {
        sql.append(" AND annee_fiscale = ?");
        params.add(exercice.trim());
    }

    // 6) Référence DGB (recherche LIKE)
    if (reference != null && !reference.isBlank()) {
        sql.append(" AND reference_dgb LIKE ?");
        params.add("%" + reference.trim() + "%");
    }

    // 7) Type de budget
    if (typeBudget != null && !typeBudget.isBlank()) {
        sql.append(" AND type_budget = ?");
        params.add(typeBudget.trim());
    }

    // 8) Référence MEF (recherche LIKE)
    if (referenceMef != null && !referenceMef.isBlank()) {
        sql.append(" AND reference_mef LIKE ?");
        params.add("%" + referenceMef.trim() + "%");
    }

    // 9) Référence Correspondance (recherche LIKE)
    if (referenceCorrespondance != null && !referenceCorrespondance.isBlank()) {
        sql.append(" AND reference_correspondance LIKE ?");
        params.add("%" + referenceCorrespondance.trim() + "%");
    }

    // 10) Mois (filtre sur la date effective)
    if (mois != null && !mois.isBlank()) {
        try {
            int moisInt = Integer.parseInt(mois.trim());
            if (moisInt >= 1 && moisInt <= 12) {
                sql.append(" AND MONTH(COALESCE(date_reception, date_envoi)) = ?");
                params.add(moisInt);
            }
        } catch (NumberFormatException ignored) {
            // mois invalide → on l'ignore
        }
    }

    sql.append(" ORDER BY COALESCE(date_reception, date_envoi) DESC, id DESC");

    List<Loadtz> list = new ArrayList<>();
    try (Connection conn = dataSource.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql.toString())) {

        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }

        try (ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE, "❌ Erreur findWithFilters", e);
    }
    return list;
}


    public Map<String, Integer> compterParStatut() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT statut, COUNT(*) AS nb FROM loadtz "
                   + "WHERE statut IS NOT NULL GROUP BY statut";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("statut"), rs.getInt("nb"));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur compterParStatut", e);
        }
        return map;
    }

    public Map<String, Integer> compterParSens() {
        Map<String, Integer> map = new LinkedHashMap<>();
        String sql = "SELECT sens, COUNT(*) AS nb FROM loadtz "
                   + "WHERE sens IS NOT NULL GROUP BY sens";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                map.put(rs.getString("sens"), rs.getInt("nb"));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur compterParSens", e);
        }
        return map;
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    /** Exécute une requête SELECT et mappe les résultats. */
    private List<Loadtz> executerRequete(String sql, Binder binder) {
        List<Loadtz> list = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (binder != null) binder.bind(ps);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(map(rs));
            }
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "❌ Erreur executerRequete", e);
        }
        return list;
    }

    private Loadtz map(ResultSet rs) throws SQLException {
        Loadtz l = new Loadtz();

        l.setId(rs.getLong("id"));
        l.setCode(rs.getString("code"));

        Timestamp tReception = rs.getTimestamp("date_reception");
        if (tReception != null) l.setDateReception(new Date(tReception.getTime()));

        Timestamp tEnvoi = rs.getTimestamp("date_envoi");
        if (tEnvoi != null) l.setDateEnvoi(new Date(tEnvoi.getTime()));

        l.setTypeBudget(rs.getString("type_budget"));
        l.setReference(rs.getString("reference_dgb"));
        l.setReferenceMef(rs.getString("reference_mef"));
        l.setReferenceCorrespondance(rs.getString("reference_correspondance"));
        l.setEntite(rs.getString("entite"));
        l.setAnneeFiscale(rs.getString("annee_fiscale"));
        l.setObjet(rs.getString("objet"));
        l.setProjetId(rs.getString("projet_id"));
        l.setLibelleProjet(rs.getString("libelle_projet"));
        l.setMailUser(rs.getString("mail_user"));
        l.setTypeFichier(rs.getString("type_fichier"));
        l.setCheminFichier(rs.getString("chemin_fichier"));
        l.setNomFichier(rs.getString("nom_fichier"));
        l.setTailleFichier(rs.getLong("taille_fichier"));
        l.setMimeType(rs.getString("mime_type"));
        l.setSens(rs.getString("sens"));
        l.setStatut(rs.getString("statut"));
        l.setCommentaire(rs.getString("commentaire"));
        l.setSource(rs.getString("source"));

        return l;
    }


    private static Timestamp toTimestamp(Date d) {
        return d == null ? null : new Timestamp(d.getTime());
    }

    private static void setNullableString(PreparedStatement ps, int index, String value)
            throws SQLException {
        if (value == null || value.isBlank()) ps.setNull(index, Types.VARCHAR);
        else ps.setString(index, value);
    }
}