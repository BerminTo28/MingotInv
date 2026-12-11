import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Collections;
public class RapportActivitesData {

    private static final String TABLE_NAME = "rapport_activites";

    private final Connection connection;

    public RapportActivitesData(Connection connection) {
        this.connection = connection;
    }

    public int inserer(RapportActivites rapport) throws SQLException {
        String sql = "INSERT INTO " + TABLE_NAME + " ("
                + "theme_activite, description, date_debut, date_fin, type_activite, "
                + "participants, document_activite, lieu_execution, nom_organisation"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement stmt = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            remplirParametres(stmt, rapport);
            int lignesAffectees = stmt.executeUpdate();
            if (lignesAffectees == 0) {
                throw new SQLException("L'insertion du rapport d'activités a échoué, aucune ligne ajoutée.");
            }
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : lignesAffectees;
            }
        }
    }

    public RapportActivites trouverParId(int id) throws SQLException {
        String sql = "SELECT * FROM " + TABLE_NAME + " WHERE id = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapperResultSet(rs);
                }
                return null;
            }
        }
    }

    public List<RapportActivites> listerTous() throws SQLException {
        String sql = "SELECT * FROM " + TABLE_NAME + " ORDER BY date_debut DESC";
        List<RapportActivites> rapports = new ArrayList<>();

        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                rapports.add(mapperResultSet(rs));
            }
        }
        return rapports;
    }

    public boolean mettreAJour(int id, RapportActivites rapport) throws SQLException {
        String sql = "UPDATE " + TABLE_NAME + " SET "
                + "theme_activite = ?, description = ?, date_debut = ?, date_fin = ?, "
                + "type_activite = ?, participants = ?, document_activite = ?, "
                + "lieu_execution = ?, nom_organisation = ? "
                + "WHERE id = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            remplirParametres(stmt, rapport);
            stmt.setInt(10, id);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean supprimer(int id) throws SQLException {
        String sql = "DELETE FROM " + TABLE_NAME + " WHERE id = ?";

        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            stmt.setInt(1, id);
            return stmt.executeUpdate() > 0;
        }
    }

    private void remplirParametres(PreparedStatement stmt, RapportActivites rapport) throws SQLException {
        stmt.setString(1, rapport.getThemeActivite());
        stmt.setString(2, rapport.getDescription());
        stmt.setDate(3, rapport.getDateDebut() != null ? Date.valueOf(rapport.getDateDebut()) : null);
        stmt.setDate(4, rapport.getDateFin() != null ? Date.valueOf(rapport.getDateFin()) : null);
        stmt.setString(5, rapport.getTypeActivite());
        stmt.setString(6, serialiserParticipants(rapport.getParticipants()));
        stmt.setString(7, rapport.getDocumentActivite());
        stmt.setString(8, rapport.getLieuExecution());
        stmt.setString(9, rapport.getNomOrganisation());
    }
public List<String> nomsTechniciens(List<Integer> ids) throws SQLException {
    List<String> noms = new ArrayList<>();
    if (ids == null || ids.isEmpty()) return noms;

    String sql = "SELECT prenom, nom FROM utilisateurs WHERE id IN ("
            + String.join(",", Collections.nCopies(ids.size(), "?"))
            + ") ORDER BY nom, prenom";

    try (PreparedStatement stmt = connection.prepareStatement(sql)) {
        for (int i = 0; i < ids.size(); i++) {
            stmt.setInt(i + 1, ids.get(i));
        }
        try (ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                noms.add((rs.getString("prenom") + " " + rs.getString("nom")).trim());
            }
        }
    }
    return noms;
}
    private RapportActivites mapperResultSet(ResultSet rs) throws SQLException {
        Date debutSql = rs.getDate("date_debut");
        Date finSql = rs.getDate("date_fin");

        LocalDate dateDebut = debutSql != null ? debutSql.toLocalDate() : null;
        LocalDate dateFin = finSql != null ? finSql.toLocalDate() : null;
        List<String> participants = deserialiserParticipants(rs.getString("participants"));

      RapportActivites r = new RapportActivites(
        rs.getString("theme_activite"),
        rs.getString("description"),
        dateDebut,
        dateFin,
        rs.getString("type_activite"),
        participants,
        rs.getString("document_activite"),
        rs.getString("lieu_execution"),
        rs.getString("nom_organisation")
);
r.setId(rs.getInt("id"));
return r;
    }

    
    private String serialiserParticipants(List<String> participants) {
        if (participants == null || participants.isEmpty()) {
            return "";
        }
        return String.join(";", participants);
    }

    private List<String> deserialiserParticipants(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(raw.split(";")));
    }

    public List<User> trouverTechniciens(int rapportId)
        throws SQLException {

    List<User> techniciens = new ArrayList<>();

    String sql = """
        SELECT u.id, u.nom, u.prenom, u.email,
               u.poste, u.secteur, u.role, u.mot_de_passe
        FROM rapport_activites_techniciens rat
        INNER JOIN utilisateurs u
            ON u.id = rat.technicien_id
        WHERE rat.rapport_id = ?
        ORDER BY u.nom, u.prenom
        """;

    try (PreparedStatement stmt = connection.prepareStatement(sql)) {

        stmt.setInt(1, rapportId);

        try (ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                User user = new User();

                user.setId(rs.getInt("id"));
                user.setNom(rs.getString("nom"));
                user.setPrenom(rs.getString("prenom"));
                user.setEmail(rs.getString("email"));
                user.setPoste(rs.getString("poste"));
                user.setSecteur(rs.getString("secteur"));
                user.setRole(rs.getString("role"));

                techniciens.add(user);
            }
        }
    }

    return techniciens;
}

public boolean modifierTechniciens(
        int rapportId,
        List<Integer> technicienIds) throws SQLException {

    String sql = """
        DELETE FROM rapport_activites_techniciens
        WHERE rapport_id = ?
        """;

    try (PreparedStatement stmt = connection.prepareStatement(sql)) {
        stmt.setInt(1, rapportId);
        stmt.executeUpdate();
    }

    return enregistrerTechniciens(rapportId, technicienIds);
}

public boolean enregistrerTechniciens(
        int rapportId,
        List<Integer> technicienIds) throws SQLException {

    if (rapportId <= 0) {
        throw new SQLException("Identifiant du rapport invalide.");
    }

    String sql = """
        INSERT INTO rapport_activites_techniciens
        (rapport_id, technicien_id)
        VALUES (?, ?)
        """;

    try (PreparedStatement stmt = connection.prepareStatement(sql)) {

        if (technicienIds == null || technicienIds.isEmpty()) {
            return true;
        }

        for (Integer id : technicienIds) {
            if (id == null || id <= 0) {
                continue;
            }

            stmt.setInt(1, rapportId);
            stmt.setInt(2, id);
            stmt.addBatch();
        }

        stmt.executeBatch();
        return true;
    }
}
}