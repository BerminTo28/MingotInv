
import java.util.ArrayList;
import java.util.List;

public class Activites {
    
    private String projetId;
    private List<ActiviteMontant> activites;

    public Activites() {
        this.activites = new ArrayList<>();
    }

    public Activites(String projetId) {
        this.projetId = projetId;
        this.activites = new ArrayList<>();
    }

    public Activites(String projetId, List<ActiviteMontant> activites) {
        this.projetId = projetId;
        this.activites = activites != null
                ? new ArrayList<>(activites)
                : new ArrayList<>();
    }

    public String getProjetId() {
        return projetId;
    }

    public List<ActiviteMontant> getListeActivites() {
        return activites;
    }

    public void setProjetId(String projetId) {
        this.projetId = projetId;
    }

    public void setListeActivites(List<ActiviteMontant> activites) {
        this.activites = activites != null
                ? new ArrayList<>(activites)
                : new ArrayList<>();
    }

    // Ajouter une activité

    public void ajouterActivite(ActiviteMontant activite) {
        if (activite != null) {
            activites.add(activite);
        }
    }


    public boolean supprimerActivite(ActiviteMontant activite) {
        return activites.remove(activite);
    }

 public long getMontantTotal() {
    if (activites == null || activites.isEmpty()) {
        return 0L;
    }

    return activites.stream()
            .mapToLong(ActiviteMontant::getMontant)
            .sum();
}
}
