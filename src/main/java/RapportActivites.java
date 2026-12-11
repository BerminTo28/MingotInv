import java.time.LocalDate;
import java.util.List;

public class RapportActivites {
    private String themeActivite;
    private String description;
    private LocalDate dateDebut;
    private LocalDate dateFin;
    private String typeActivite; // e.g., "Formation", "Atelier", "Séminaire", etc.
    private List<String> participants;
    private String documentActivite;
    private String lieuExecution;
    private String nomOrganisation;
    private int id;

    public RapportActivites() {
    }

    public RapportActivites(String themeActivite, String description, LocalDate dateDebut, LocalDate dateFin, String typeActivite,
                            List<String> participants, String documentActivite, String lieuExecution, String nomOrganisation) {
        this.themeActivite = themeActivite;
        this.description = description;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.typeActivite = typeActivite;
        this.participants = participants;
        this.documentActivite = documentActivite;
        this.lieuExecution = lieuExecution;
        this.nomOrganisation = nomOrganisation;
    }

    public int getId() { return id; }
public void setId(int id) { this.id = id; }
public String getTypeActivite() {
        return typeActivite;
    }
    public void setTypeActivite(String typeActivite) {
        this.typeActivite = typeActivite;
    }
    // --- Getters ---

    public String getThemeActivite() {
        return themeActivite;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public List<String> getParticipants() {
        return participants;
    }

    public String getDocumentActivite() {
        return documentActivite;
    }

    public String getLieuExecution() {
        return lieuExecution;
    }

    public String getNomOrganisation() {
        return nomOrganisation;
    }

    // --- Setters ---

    public void setThemeActivite(String themeActivite) {
        this.themeActivite = themeActivite;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public void setDateFin(LocalDate dateFin) {
        this.dateFin = dateFin;
    }

    public void setParticipants(List<String> participants) {
        this.participants = participants;
    }

    public void setDocumentActivite(String documentActivite) {
        this.documentActivite = documentActivite;
    }

    public void setLieuExecution(String lieuExecution) {
        this.lieuExecution = lieuExecution;
    }

    public void setNomOrganisation(String nomOrganisation) {
        this.nomOrganisation = nomOrganisation;
    }
}