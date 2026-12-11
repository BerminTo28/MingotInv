// HandlerAffaireTechnicien.java
import java.util.List;

public class HandlerAffaireTechnicien {

    private final AffairesTechniciensManager manager;

    public HandlerAffaireTechnicien() {
        this.manager = new AffairesTechniciensManager();
    }

    // Délégation des opérations CRUD avec contrôle des droits (via email)
    public boolean creer(AffairesTechniciens affaire, String userEmail) {
        return manager.insert(affaire, userEmail);
    }

    public boolean modifier(AffairesTechniciens affaire, String userEmail) {
        return manager.update(affaire, userEmail);
    }

    public boolean supprimer(int id, String userEmail) {
        return manager.delete(id, userEmail);
    }

    public AffairesTechniciens trouverParId(int id) {
        return manager.findById(id);
    }

    public List<AffairesTechniciens> listerTous() {
        return manager.findAll();
    }

    // Récupérer les dossiers de l'utilisateur courant
    public List<AffairesTechniciens> listerParUtilisateur(String email) {
        return manager.findByUserEmail(email);
    }

    // Méthodes de recherche supplémentaires
    public List<AffairesTechniciens> rechercherParProjet(String projetId) {
        return manager.findByProjetId(projetId);
    }

    public List<AffairesTechniciens> rechercherParStatut(String statut) {
        return manager.findByStatut(statut);
    }

    // Autres méthodes utiles (statistiques, etc.)
    public long compterParStatut(String statut) {
        return listerTous().stream()
                .filter(a -> statut.equalsIgnoreCase(a.getStatutDossier()))
                .count();
    }

    public long compterParUtilisateur(String email) {
        return listerParUtilisateur(email).size();
    }
}