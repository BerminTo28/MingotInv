
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;


public class RapportDasipData {

    private static final Logger LOGGER =
            Logger.getLogger(RapportDasipData.class.getName());

    private static final String TABLE_RAPPORTS = "rapport_dasip_documents";
    private static final String TABLE_SECTIONS = "rapport_dasip_sections";
    private static final String TABLE_PARAGRAPHES = "rapport_dasip_paragraphes";
    public static final String MODULE_KEY = "rapportdasip";

    private final Connection connection;
    private final AccesData accesData;

    public RapportDasipData() {
        try {
            this.connection = DatabaseConnection.getInstance().getConnection();
            if (this.connection == null) {
                throw new SQLException("La connexion à la base de données est nulle.");
            }
            this.accesData = new AccesData(this.connection);
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Impossible d'initialiser RapportDasipData.", e);
            throw new RuntimeException(
                    "Impossible d'initialiser RapportDasipData", e);
        }
    }

    public RapportDasipData(Connection connection) {
        this.connection = Objects.requireNonNull(
                connection, "La connexion SQL ne peut pas être nulle.");
        this.accesData = new AccesData(this.connection);
    }


    public boolean utilisateurPeutLire(String idTechnicien) {
        return verifierPermission(idTechnicien, "read");
    }

    public boolean utilisateurPeutCreer(String idTechnicien) {
        return verifierPermission(idTechnicien, "create");
    }

    public boolean utilisateurPeutModifier(String idTechnicien) {
        return verifierPermission(idTechnicien, "modify");
    }

    public boolean utilisateurPeutSupprimer(String idTechnicien) {
        return verifierPermission(idTechnicien, "delete");
    }

    private boolean verifierPermission(String idTechnicien, String permission) {
        if (idTechnicien == null || idTechnicien.isBlank()) {
            return false;
        }
        Acces acces = accesData.read(idTechnicien.trim());
        if (acces == null || !acces.isAccesConnexion() || acces.getModules() == null) {
            return false;
        }
        int masque = acces.getModules().getModuleRapportDasipAccess();
        return AccesPermissions.has(masque, permission);
    }

    public void initialiserTablesSiAbsentes() throws SQLException {
        String sqlDocuments = """
                CREATE TABLE IF NOT EXISTS %s (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    exercice VARCHAR(32) NOT NULL,
                    titre VARCHAR(255) NOT NULL,
                    institution VARCHAR(255),
                    direction_generale VARCHAR(255),
                    direction VARCHAR(255),
                    cree_par VARCHAR(150),
                    periode VARCHAR(64),
                    auteur_maj VARCHAR(150),
                    mis_a_jour_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    INDEX idx_exercice (exercice)
                )
                """.formatted(TABLE_RAPPORTS);

        String sqlParagraphes = """
                CREATE TABLE IF NOT EXISTS %s (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    rapport_id BIGINT NOT NULL,
                    section_code VARCHAR(64) NOT NULL,
                    section_titre VARCHAR(255) NOT NULL,
                    ordre_section INT NOT NULL,
                    ordre_paragraphe INT NOT NULL,
                    sous_titre VARCHAR(255),
                    contenu_texte LONGTEXT NOT NULL,
                    modifie_par VARCHAR(150),
                    modifie_le TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_dasip_para_doc
                        FOREIGN KEY (rapport_id) REFERENCES %s(id)
                        ON DELETE CASCADE,
                    INDEX idx_doc_section_ordre (rapport_id, ordre_section, ordre_paragraphe)
                )
                """.formatted(TABLE_PARAGRAPHES, TABLE_RAPPORTS);

        String sqlSections = """
                CREATE TABLE IF NOT EXISTS %s (
                    id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    rapport_id BIGINT NOT NULL,
                    section_code VARCHAR(64) NOT NULL,
                    section_titre VARCHAR(255) NOT NULL,
                    ordre_section INT NOT NULL,
                    CONSTRAINT fk_dasip_section_doc
                        FOREIGN KEY (rapport_id) REFERENCES %s(id)
                        ON DELETE CASCADE,
                    UNIQUE KEY uk_dasip_rapport_section (rapport_id, section_code),
                    INDEX idx_dasip_section_ordre (rapport_id, ordre_section)
                )
                """.formatted(TABLE_SECTIONS, TABLE_RAPPORTS);

        try (Statement st = connection.createStatement()) {
            st.executeUpdate(sqlDocuments);
            migrerColonnesDocuments(st);
            st.executeUpdate(sqlSections);
            st.executeUpdate(sqlParagraphes);
            migrerColonnesParagraphes(st);
        }
    }

    private void migrerColonnesDocuments(Statement statement) throws SQLException {
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "titre",
                "VARCHAR(255) NOT NULL DEFAULT ''");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "institution",
                "VARCHAR(255) NULL");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "direction_generale",
                "VARCHAR(255) NULL");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "direction",
                "VARCHAR(255) NULL");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "cree_par",
                "VARCHAR(150) NULL");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "periode",
                "VARCHAR(64) NULL");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "auteur_maj",
                "VARCHAR(150) NULL");
        ajouterColonneSiAbsente(statement, TABLE_RAPPORTS, "mis_a_jour_le",
                "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
        rendreDateRapportOptionnelle(statement, TABLE_RAPPORTS);
        rendreColonneTexteOptionnelle(statement, TABLE_RAPPORTS, "periode", 64);
        supprimerUniciteParExercice(statement);
        ajouterIndexExerciceSiAbsent(statement);
    }

    private void supprimerUniciteParExercice(Statement statement) throws SQLException {
        Map<String, List<String>> colonnesParIndex = new HashMap<>();
        try (ResultSet index = connection.getMetaData().getIndexInfo(
                connection.getCatalog(), null, TABLE_RAPPORTS, true, false)) {
            while (index.next()) {
                String nomIndex = index.getString("INDEX_NAME");
                String nomColonne = index.getString("COLUMN_NAME");
                if (nomIndex != null && nomColonne != null) {
                    colonnesParIndex.computeIfAbsent(nomIndex, ignored -> new ArrayList<>())
                            .add(nomColonne);
                }
            }
        }
        for (Map.Entry<String, List<String>> index : colonnesParIndex.entrySet()) {
            List<String> colonnes = index.getValue();
            if (colonnes.size() == 1 && "exercice".equalsIgnoreCase(colonnes.get(0))) {
                String nomIndex = index.getKey().replace("`", "");
                statement.executeUpdate("ALTER TABLE " + TABLE_RAPPORTS
                        + " DROP INDEX `" + nomIndex + "`");
            }
        }
    }

    private void ajouterIndexExerciceSiAbsent(Statement statement) throws SQLException {
        try (ResultSet index = connection.getMetaData().getIndexInfo(
                connection.getCatalog(), null, TABLE_RAPPORTS, false, false)) {
            while (index.next()) {
                if ("exercice".equalsIgnoreCase(index.getString("COLUMN_NAME"))) {
                    return;
                }
            }
        }
        statement.executeUpdate("CREATE INDEX idx_rapport_exercice ON "
                + TABLE_RAPPORTS + " (exercice)");
    }

    private void migrerColonnesParagraphes(Statement statement) throws SQLException {
        if (hasColumn(TABLE_PARAGRAPHES, "document_id")
                && !hasColumn(TABLE_PARAGRAPHES, "rapport_id")) {
            String foreignKey = foreignKeyPourColonne(
                    TABLE_PARAGRAPHES, "document_id");
            if (foreignKey != null) {
                statement.executeUpdate("ALTER TABLE " + TABLE_PARAGRAPHES
                        + " DROP FOREIGN KEY `" + foreignKey.replace("`", "") + "`");
            }
            statement.executeUpdate("ALTER TABLE " + TABLE_PARAGRAPHES
                    + " CHANGE COLUMN document_id rapport_id BIGINT NOT NULL");
            if (foreignKey != null) {
                statement.executeUpdate("ALTER TABLE " + TABLE_PARAGRAPHES
                        + " ADD CONSTRAINT fk_dasip_para_doc FOREIGN KEY (rapport_id) "
                        + "REFERENCES " + TABLE_RAPPORTS + "(id) ON DELETE CASCADE");
            }
        }
        if (!hasColumn(TABLE_PARAGRAPHES, "rapport_id")) {
            throw new SQLException("La table " + TABLE_PARAGRAPHES
                    + " ne contient ni rapport_id ni document_id.");
        }
        ajouterColonneSiAbsente(statement, TABLE_PARAGRAPHES, "ordre_section",
                "INT NOT NULL DEFAULT 0");
        ajouterColonneSiAbsente(statement, TABLE_PARAGRAPHES, "modifie_le",
                "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
        rendreDateRapportOptionnelle(statement, TABLE_PARAGRAPHES);
    }

    private String foreignKeyPourColonne(String table, String colonne) throws SQLException {
        try (ResultSet cles = connection.getMetaData().getImportedKeys(
                connection.getCatalog(), null, table)) {
            while (cles.next()) {
                if (colonne.equalsIgnoreCase(cles.getString("FKCOLUMN_NAME"))) {
                    return cles.getString("FK_NAME");
                }
            }
        }
        return null;
    }

    private void ajouterColonneSiAbsente(
            Statement statement, String table, String colonne, String definition)
            throws SQLException {
        if (!hasColumn(table, colonne)) {
            statement.executeUpdate("ALTER TABLE " + table
                    + " ADD COLUMN " + colonne + " " + definition);
        }
    }

    private boolean hasColumn(String table, String colonne) throws SQLException {
        try (ResultSet colonnes = connection.getMetaData().getColumns(
                connection.getCatalog(), null, table, colonne)) {
            if (colonnes.next()) return true;
        }
        try (ResultSet colonnes = connection.getMetaData().getColumns(
                connection.getCatalog(), null, table.toUpperCase(java.util.Locale.ROOT), null)) {
            while (colonnes.next()) {
                if (colonne.equalsIgnoreCase(colonnes.getString("COLUMN_NAME"))) return true;
            }
        }
        return false;
    }

    private void rendreDateRapportOptionnelle(Statement statement, String table)
            throws SQLException {
        rendreColonneTexteOptionnelle(statement, table, "date_rapport", 32);
    }

    private void rendreColonneTexteOptionnelle(
            Statement statement, String table, String colonne, int tailleCible)
            throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        int nullable = -1;
        int taille = -1;
        try (ResultSet colonnes = metadata.getColumns(
                connection.getCatalog(), null, table, colonne)) {
            if (colonnes.next()) {
                nullable = colonnes.getInt("NULLABLE");
                taille = colonnes.getInt("COLUMN_SIZE");
            }
        }
        if (taille < 0) {
            try (ResultSet colonnes = metadata.getColumns(
                    connection.getCatalog(), null,
                    table.toUpperCase(java.util.Locale.ROOT), null)) {
                while (colonnes.next()) {
                    if (colonne.equalsIgnoreCase(colonnes.getString("COLUMN_NAME"))) {
                        nullable = colonnes.getInt("NULLABLE");
                        taille = colonnes.getInt("COLUMN_SIZE");
                        break;
                    }
                }
            }
        }
        if (taille >= 0
                && (nullable == DatabaseMetaData.columnNoNulls || taille < tailleCible)) {
            statement.executeUpdate("ALTER TABLE " + table + " MODIFY COLUMN "
                    + colonne + " VARCHAR(" + tailleCible + ") NULL");
        }
    }

    public long sauvegarderRapportComplet(RapportDasip rapport, String auteur)
            throws SQLException {
        if (rapport == null) {
            throw new IllegalArgumentException("Le rapport ne peut pas être null.");
        }

        boolean ancienAutoCommit = connection.getAutoCommit();
        try {
            connection.setAutoCommit(false);

            long rapportId = upsertDocument(rapport, auteur);

            String sqlDelete = "DELETE FROM " + TABLE_PARAGRAPHES + " WHERE rapport_id = ?";
            try (PreparedStatement psDel = connection.prepareStatement(sqlDelete)) {
                psDel.setLong(1, rapportId);
                psDel.executeUpdate();
            }
            String sqlDeleteSections = "DELETE FROM " + TABLE_SECTIONS + " WHERE rapport_id = ?";
            try (PreparedStatement psDel = connection.prepareStatement(sqlDeleteSections)) {
                psDel.setLong(1, rapportId);
                psDel.executeUpdate();
            }

            String sqlInsertSection = "INSERT INTO " + TABLE_SECTIONS + " ("
                    + "rapport_id, section_code, section_titre, ordre_section"
                    + ") VALUES (?, ?, ?, ?)";
            List<SectionRapport> sections = rapport.getSections();
            try (PreparedStatement psIns = connection.prepareStatement(sqlInsertSection)) {
                for (int sIdx = 0; sIdx < sections.size(); sIdx++) {
                    SectionRapport section = sections.get(sIdx);
                    psIns.setLong(1, rapportId);
                    psIns.setString(2, section.getCode());
                    psIns.setString(3, section.getTitre());
                    psIns.setInt(4, sIdx);
                    psIns.addBatch();
                }
                psIns.executeBatch();
            }
            String sqlInsert = "INSERT INTO " + TABLE_PARAGRAPHES + " ("
                    + "rapport_id, section_code, section_titre, ordre_section, "
                    + "ordre_paragraphe, sous_titre, contenu_texte, modifie_par, modifie_le"
                    + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

            Timestamp now = Timestamp.from(Instant.now());

            try (PreparedStatement psIns = connection.prepareStatement(sqlInsert)) {
                for (int sIdx = 0; sIdx < sections.size(); sIdx++) {
                    SectionRapport section = sections.get(sIdx);
                    List<ParagrapheEditable> paras = section.getParagraphes();
                    for (int pIdx = 0; pIdx < paras.size(); pIdx++) {
                        ParagrapheEditable para = paras.get(pIdx);
                        psIns.setLong(1, rapportId);
                        psIns.setString(2, section.getCode());
                        psIns.setString(3, section.getTitre());
                        psIns.setInt(4, sIdx);
                        psIns.setInt(5, pIdx);
                        psIns.setString(6, para.getSousTitre());
                        psIns.setString(7, para.rendreContenu());
                        psIns.setString(8, auteur);
                        psIns.setTimestamp(9, now);
                        psIns.addBatch();
                    }
                }
                psIns.executeBatch();
            }

            connection.commit();
            rapport.setAuteurMaj(auteur);
            rapport.setMisAJourLe(now.toLocalDateTime());
            if (rapport.creePar() == null || rapport.creePar().isBlank()) {
                rapport.setCreePar(auteur);
            }
            LOGGER.log(Level.INFO,
                    "Rapport DASIP sauvegardé | ID={0}, exercice={1}",
                    new Object[]{rapportId, rapport.getExercice()});
            return rapportId;

        } catch (SQLException | RuntimeException e) {
            try {
                connection.rollback();
            } catch (SQLException rbEx) {
                e.addSuppressed(rbEx);
            }
            LOGGER.log(Level.SEVERE,
                    "Erreur lors de la sauvegarde complète du rapport DASIP.", e);
            throw e;
        } finally {
            try {
                connection.setAutoCommit(ancienAutoCommit);
            } catch (SQLException ex) {
                LOGGER.log(Level.WARNING, "Impossible de restaurer autoCommit.", ex);
            }
        }
    }

    private long upsertDocument(RapportDasip rapport, String auteur)
            throws SQLException {
        String exercice = rapport.getExercice();
        Long rapportId = rapport.getId();
        Timestamp now = Timestamp.from(Instant.now());

        if (rapportId != null) {
            String sqlUpd = "UPDATE " + TABLE_RAPPORTS + " SET "
                    + "titre = ?, institution = ?, direction_generale = ?, "
                    + "direction = ?, periode = ?, auteur_maj = ?, mis_a_jour_le = ? "
                    + "WHERE id = ? AND exercice = ?";
            try (PreparedStatement ps = connection.prepareStatement(sqlUpd)) {
                ps.setString(1, "Rapport d'Activités DASIP " + exercice);
                ps.setString(2, rapport.getInstitution());
                ps.setString(3, rapport.getDirectionGenerale());
                ps.setString(4, rapport.getDirection());
                ps.setString(5, rapport.getPeriode());
                ps.setString(6, auteur);
                ps.setTimestamp(7, now);
                ps.setLong(8, rapportId);
                ps.setString(9, exercice);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Le rapport sélectionné n'existe plus.");
                }
            }
            return rapportId;
        }

        String sqlIns = "INSERT INTO " + TABLE_RAPPORTS + " ("
                + "exercice, titre, institution, direction_generale, "
                + "direction, cree_par, periode, auteur_maj, mis_a_jour_le"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(
                sqlIns, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, exercice);
            ps.setString(2, "Rapport d'Activités DASIP " + exercice);
            ps.setString(3, rapport.getInstitution());
            ps.setString(4, rapport.getDirectionGenerale());
            ps.setString(5, rapport.getDirection());
            ps.setString(6, auteur);
            ps.setString(7, rapport.getPeriode());
            ps.setString(8, auteur);
            ps.setTimestamp(9, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    long id = keys.getLong(1);
                    rapport.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("Impossible de récupérer l'ID du document DASIP.");
    }
    public Long trouverIdParDate(String dateRapport) throws SQLException {
        if (dateRapport == null || dateRapport.isBlank()) return null;
        LocalDate date;
        try {
            date = LocalDate.parse(dateRapport.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("La date doit être au format aaaa-mm-jj.", e);
        }
        String sql = "SELECT id FROM " + TABLE_RAPPORTS
                + " WHERE DATE(mis_a_jour_le) = ? ORDER BY mis_a_jour_le DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(date));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("id") : null;
            }
        }
    }


    public Long trouverIdParExercice(String exercice) throws SQLException {
        if (exercice == null || exercice.isBlank()) {
            return null;
        }
        String sql = "SELECT id FROM " + TABLE_RAPPORTS
                + " WHERE exercice = ? ORDER BY mis_a_jour_le DESC, id DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, exercice.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("id") : null;
            }
        }
    }

    public boolean supprimerRapportParId(long rapportId) throws SQLException {
        if (rapportId <= 0) {
            throw new IllegalArgumentException("L'identifiant du rapport est invalide.");
        }
        String sql = "DELETE FROM " + TABLE_RAPPORTS + " WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, rapportId);
            return ps.executeUpdate() > 0;
        }
    }

    public Long trouverIdParPeriode(String periode) throws SQLException {
        if (periode == null || periode.isBlank()) {
            return null;
        }
        String sql = "SELECT id FROM " + TABLE_RAPPORTS + " WHERE periode = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, periode.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("id") : null;
            }
        }
    }

    public Long trouverIdParUtilisateur(String utilisateur) throws SQLException {
        if (utilisateur == null || utilisateur.isBlank()) {
            return null;
        }
        String sql = "SELECT id FROM " + TABLE_RAPPORTS
                + " WHERE LOWER(COALESCE(NULLIF(auteur_maj, ''), cree_par)) = LOWER(?)"
                + " ORDER BY mis_a_jour_le DESC LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, utilisateur.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong("id") : null;
            }
        }
    }

    public List<DocumentRapport> listerRapports(
            String exercice,
            LocalDate dateMiseAJour,
            String utilisateur) throws SQLException {
        List<DocumentRapport> rapports = new ArrayList<>();
        StringBuilder sql = new StringBuilder(
                "SELECT id, exercice, cree_par, periode, auteur_maj, mis_a_jour_le "
                + "FROM " + TABLE_RAPPORTS + " WHERE 1 = 1");
        List<Object> parametres = new ArrayList<>();

        if (exercice != null && !exercice.isBlank()) {
            sql.append(" AND LOWER(exercice) LIKE ?");
            parametres.add("%" + exercice.trim().toLowerCase(java.util.Locale.ROOT) + "%");
        }
        if (dateMiseAJour != null) {
            sql.append(" AND DATE(mis_a_jour_le) = ?");
            parametres.add(java.sql.Date.valueOf(dateMiseAJour));
        }
        if (utilisateur != null && !utilisateur.isBlank()) {
            sql.append(" AND LOWER(COALESCE(NULLIF(auteur_maj, ''), cree_par)) LIKE ?");
            parametres.add("%" + utilisateur.trim().toLowerCase(java.util.Locale.ROOT) + "%");
        }
        sql.append(" ORDER BY mis_a_jour_le DESC, exercice DESC");

        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parametres.size(); i++) {
                ps.setObject(i + 1, parametres.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp miseAJour = rs.getTimestamp("mis_a_jour_le");
                    rapports.add(new DocumentRapport(
                            rs.getLong("id"),
                            rs.getString("exercice"),
                            rs.getString("cree_par"),
                            rs.getString("periode"),
                            rs.getString("auteur_maj"),
                            miseAJour == null ? null : miseAJour.toLocalDateTime()));
                }
            }
        }
        return rapports;
    }


    public RapportDasip chargerOuInitialiser(String exercice) throws SQLException {
        Long docId = trouverIdParExercice(exercice);
        if (docId == null) {
            return "2025-2026".equals(exercice)
                    ? new RapportDasip() : new RapportDasip(exercice);
        }
        return chargerParId(docId);
    }

    public RapportDasip chargerParId(long rapportId) throws SQLException {
        String sqlDoc = "SELECT exercice, cree_par, periode, auteur_maj, mis_a_jour_le "
                + "FROM " + TABLE_RAPPORTS + " WHERE id = ?";
        RapportDasip rapport;
        try (PreparedStatement ps = connection.prepareStatement(sqlDoc)) {
            ps.setLong(1, rapportId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                rapport = RapportDasip.vide(rs.getString("exercice"));
                rapport.setId(rapportId);
                rapport.setCreePar(rs.getString("cree_par"));
                rapport.setPeriode(rs.getString("periode"));
                rapport.setAuteurMaj(rs.getString("auteur_maj"));
                Timestamp miseAJour = rs.getTimestamp("mis_a_jour_le");
                rapport.setMisAJourLe(miseAJour == null ? null : miseAJour.toLocalDateTime());
            }
        }
        rapport.viderSections();
        String sqlSections = "SELECT section_code, section_titre FROM " + TABLE_SECTIONS
                + " WHERE rapport_id = ? ORDER BY ordre_section ASC, id ASC";
        try (PreparedStatement ps = connection.prepareStatement(sqlSections)) {
            ps.setLong(1, rapportId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rapport.ajouterSection(
                            rs.getString("section_code"),
                            rs.getString("section_titre"));
                }
            }
        }

        String sqlPara = "SELECT section_code, section_titre, sous_titre, contenu_texte "
                + "FROM " + TABLE_PARAGRAPHES + " "
                + "WHERE rapport_id = ? "
                + "ORDER BY ordre_section ASC, ordre_paragraphe ASC, id ASC";

        try (PreparedStatement ps = connection.prepareStatement(sqlPara)) {
            ps.setLong(1, rapportId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String code = rs.getString("section_code");
                    String titre = rs.getString("section_titre");
                    String sousTitre = rs.getString("sous_titre");
                    String contenu = rs.getString("contenu_texte");
                    contenu = normaliserContenu(sousTitre, contenu);

                    SectionRapport section = rapport.section(code);
                    if (section == null) {
                        section = rapport.ajouterSection(code, titre);
                    }
                    section.ajouterParagraphe(sousTitre, contenu);
                }
            }
        }
        return rapport;
    }


    public boolean ajouterParagraphe(
            long rapportId,
            String sectionCode,
            String sectionTitre,
            String sousTitre,
            String contenuTexte,
            String auteur) throws SQLException {

        if (contenuTexte == null || contenuTexte.isBlank()) {
            throw new IllegalArgumentException("Le contenu du paragraphe est obligatoire.");
        }

        int ordreSection = trouverOrdreSection(rapportId, sectionCode);
        int prochainOrdrePara = trouverProchainOrdreParagraphe(rapportId, sectionCode);

        String sql = "INSERT INTO " + TABLE_PARAGRAPHES + " ("
                + "rapport_id, section_code, section_titre, ordre_section, "
                + "ordre_paragraphe, sous_titre, contenu_texte, modifie_par, modifie_le"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, rapportId);
            ps.setString(2, sectionCode);
            ps.setString(3, sectionTitre);
            ps.setInt(4, ordreSection);
            ps.setInt(5, prochainOrdrePara);
            ps.setString(6, sousTitre);
            ps.setString(7, contenuTexte.trim());
            ps.setString(8, auteur);
            ps.setTimestamp(9, Timestamp.from(Instant.now()));
            return ps.executeUpdate() == 1;
        }
    }

    public boolean modifierParagrapheEnBase(
            long paragrapheId,
            String nouveauSousTitre,
            String nouveauContenu,
            String auteur) throws SQLException {

        if (paragrapheId <= 0 || nouveauContenu == null || nouveauContenu.isBlank()) {
            return false;
        }

        String sql = "UPDATE " + TABLE_PARAGRAPHES + " SET "
                + "sous_titre = ?, contenu_texte = ?, modifie_par = ?, modifie_le = ? "
                + "WHERE id = ?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, nouveauSousTitre);
            ps.setString(2, nouveauContenu.trim());
            ps.setString(3, auteur);
            ps.setTimestamp(4, Timestamp.from(Instant.now()));
            ps.setLong(5, paragrapheId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean supprimerParagrapheEnBase(long paragrapheId) throws SQLException {
        if (paragrapheId <= 0) {
            return false;
        }
        String sql = "DELETE FROM " + TABLE_PARAGRAPHES + " WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, paragrapheId);
            return ps.executeUpdate() > 0;
        }
    }


    public boolean editerMotDansParagrapheEnBase(
            long paragrapheId,
            int indexPhrase,
            String action,
            int indexMot,
            String motCibleOuNouveau,
            boolean sensibleCasse,
            String auteur) throws SQLException {

        ParagrapheEnBase ligne = lireParagrapheEnBase(paragrapheId);
        if (ligne == null) {
            return false;
        }

        String contenu = normaliserContenu(ligne.sousTitre(), ligne.contenuTexte());
        ParagrapheEditable para = new ParagrapheEditable(ligne.sousTitre(), contenu);
        if (indexPhrase < 0 || indexPhrase >= para.getPhrases().size()) {
            return false;
        }

        PhraseEditable phrase = para.phrase(indexPhrase);
        String mode = action == null ? "" : action.trim().toUpperCase();

        switch (mode) {
            case "AJOUTER" -> {
                if (indexMot >= 0 && indexMot <= phrase.nombreMots()) {
                    phrase.ajouterMotA(indexMot, motCibleOuNouveau);
                } else {
                    phrase.ajouterMot(motCibleOuNouveau);
                }
            }
            case "MODIFIER" -> {
                if (indexMot >= 0 && indexMot < phrase.nombreMots()) {
                    if (!phrase.modifierMot(indexMot, motCibleOuNouveau)) {
                        return false;
                    }
                } else if (motCibleOuNouveau != null && motCibleOuNouveau.contains("->")) {
                    String[] parts = motCibleOuNouveau.split("->", 2);
                    if (phrase.remplacerMot(
                            parts[0].trim(), parts[1].trim(), sensibleCasse) == 0) {
                        return false;
                    }
                } else {
                    return false;
                }
            }
            case "SUPPRIMER" -> {
                if (indexMot >= 0 && indexMot < phrase.nombreMots()) {
                    phrase.supprimerMotA(indexMot);
                } else if (!phrase.supprimerMot(motCibleOuNouveau, sensibleCasse)) {
                    return false;
                }
            }
            default -> throw new IllegalArgumentException("Action de mot non supportée : " + action);
        }

        return modifierParagrapheEnBase(
                paragrapheId, para.getSousTitre(), para.rendreContenu(), auteur);
    }

    private static String normaliserContenu(String sousTitre, String contenu) {
        if (sousTitre == null || sousTitre.isBlank() || contenu == null) {
            return contenu;
        }
        String prefixe = sousTitre.trim();
        if (!contenu.startsWith(prefixe)) {
            return contenu;
        }
        String reste = contenu.substring(prefixe.length());
        if (reste.startsWith("\r\n")) {
            return reste.substring(2);
        }
        if (reste.startsWith("\n") || reste.startsWith("\r")) {
            return reste.substring(1);
        }
        return contenu;
    }

    public List<ParagrapheEnBase> listerParagraphesParSection(
            long rapportId, String sectionCode) throws SQLException {

        List<ParagrapheEnBase> liste = new ArrayList<>();
        String sql = "SELECT id, rapport_id, section_code, section_titre, "
                + "ordre_section, ordre_paragraphe, sous_titre, contenu_texte, modifie_par "
                + "FROM " + TABLE_PARAGRAPHES + " "
                + "WHERE rapport_id = ? AND section_code = ? "
                + "ORDER BY ordre_paragraphe ASC, id ASC";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, rapportId);
            ps.setString(2, sectionCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    liste.add(new ParagrapheEnBase(
                            rs.getLong("id"),
                            rs.getLong("rapport_id"),
                            rs.getString("section_code"),
                            rs.getString("section_titre"),
                            rs.getInt("ordre_section"),
                            rs.getInt("ordre_paragraphe"),
                            rs.getString("sous_titre"),
                            rs.getString("contenu_texte"),
                            rs.getString("modifie_par")
                    ));
                }
            }
        }
        return liste;
    }

    public ParagrapheEnBase lireParagrapheEnBase(long paragrapheId) throws SQLException {
        if (paragrapheId <= 0) {
            return null;
        }
        String sql = "SELECT id, rapport_id, section_code, section_titre, "
                + "ordre_section, ordre_paragraphe, sous_titre, contenu_texte, modifie_par "
                + "FROM " + TABLE_PARAGRAPHES + " WHERE id = ?";

        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, paragrapheId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new ParagrapheEnBase(
                        rs.getLong("id"),
                        rs.getLong("rapport_id"),
                        rs.getString("section_code"),
                        rs.getString("section_titre"),
                        rs.getInt("ordre_section"),
                        rs.getInt("ordre_paragraphe"),
                        rs.getString("sous_titre"),
                        rs.getString("contenu_texte"),
                        rs.getString("modifie_par")
                );
            }
        }
    }

    private int trouverOrdreSection(long rapportId, String sectionCode) throws SQLException {
        String sql = "SELECT COALESCE(MAX(ordre_section), 0) FROM " + TABLE_PARAGRAPHES
                + " WHERE rapport_id = ? AND section_code = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, rapportId);
            ps.setString(2, sectionCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private int trouverProchainOrdreParagraphe(long rapportId, String sectionCode)
            throws SQLException {
        String sql = "SELECT COALESCE(MAX(ordre_paragraphe), -1) + 1 FROM "
                + TABLE_PARAGRAPHES + " WHERE rapport_id = ? AND section_code = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, rapportId);
            ps.setString(2, sectionCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public record ParagrapheEnBase(
            long id,
            long rapportId,
            String sectionCode,
            String sectionTitre,
            int ordreSection,
            int ordreParagraphe,
            String sousTitre,
            String contenuTexte,
            String modifiePar
    ) {}

    public record DocumentRapport(
            long id,
            String exercice,
            String creePar,
            String periode,
            String auteurMaj,
            LocalDateTime misAJourLe
    ) {}
}