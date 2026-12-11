import java.lang.reflect.InvocationTargetException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


public class AffairesTechniciensManager {

    private final AffairesTechniciensData dao;

    // Liste des champs String obligatoires (doivent être non null et non vides)
    private static final List<String> REQUIRED_STRINGS = List.of(
            "projetId",
            "nomUtilisateur",
            "prenomUtilisateur",
            "posteTechnicien",
            "mailTechnicien",
            "secteurResponsabilite",
            "entiteResponsabilite",
            "origine",
            "secteur",
            "titreProjet",
            "statutDossier",
            "actionRequise",
            "beneficiaire",
            "entite",
            "nomDemandeur",
            "prenomDemandeur",
            "sexeDemandeur",
            "nifDemandeur",
            "ninuDemandeur",
            "justification",
            "anneeFiscale",
            "typeBudget"
    );


    public AffairesTechniciensManager() {
        this.dao = new AffairesTechniciensData();
    }

    public AffairesTechniciensManager(AffairesTechniciensData dao) {
        this.dao = dao;
    }

    // ==================== CRUD AVEC VALIDATION ET DROITS ====================

    /**
     * Insère un nouveau dossier. Le userEmail est forcé à celui de l'utilisateur courant.
     * @param affaire le dossier à insérer
     * @param currentUserEmail email de l'utilisateur connecté (propriétaire)
     * @return true si l'insertion a réussi
     * @throws IllegalArgumentException si la validation échoue ou si l'email est null/vide
     */
    public boolean insert(AffairesTechniciens affaire, String currentUserEmail) {
        if (currentUserEmail == null || currentUserEmail.isBlank()) {
            throw new IllegalArgumentException("Utilisateur non identifié.");
        }
        // Validation des champs obligatoires
        validate(affaire);
        // On assigne le propriétaire
        affaire.setUserEmail(currentUserEmail);
        return dao.insert(affaire);
    }

    /**
     * Met à jour un dossier existant, uniquement si l'utilisateur courant en est le propriétaire.
     * @param affaire le dossier avec les nouvelles valeurs (doit contenir un id valide)
     * @param currentUserEmail email de l'utilisateur connecté
     * @return true si la mise à jour a réussi
     * @throws IllegalArgumentException si validation échoue, id inexistant, ou non autorisé
     */
    public boolean update(AffairesTechniciens affaire, String currentUserEmail) {
        if (currentUserEmail == null || currentUserEmail.isBlank()) {
            throw new IllegalArgumentException("Utilisateur non identifié.");
        }
        if (affaire.getId() <= 0) {
            throw new IllegalArgumentException("ID invalide pour la mise à jour.");
        }

        // Récupérer le dossier existant pour vérifier le propriétaire
        AffairesTechniciens existing = dao.findById(affaire.getId());
        if (existing == null) {
            throw new IllegalArgumentException("Dossier introuvable avec l'ID " + affaire.getId());
        }
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à modifier ce dossier.");
        }

        // On conserve le propriétaire d'origine
        affaire.setUserEmail(existing.getUserEmail());
        validate(affaire);
        return dao.update(affaire);
    }

    /**
     * Supprime un dossier, uniquement si l'utilisateur courant en est le propriétaire.
     * @param id identifiant du dossier
     * @param currentUserEmail email de l'utilisateur connecté
     * @return true si la suppression a réussi
     * @throws IllegalArgumentException si id inexistant ou non autorisé
     */
    public boolean delete(int id, String currentUserEmail) {
        if (currentUserEmail == null || currentUserEmail.isBlank()) {
            throw new IllegalArgumentException("Utilisateur non identifié.");
        }
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Dossier introuvable avec l'ID " + id);
        }
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à supprimer ce dossier.");
        }
        return dao.delete(id);
    }

    // ==================== MÉTHODES DE LECTURE ====================

    /**
     * Retourne un dossier par son ID (sans restriction de propriétaire).
     * Pour une vue restreinte, utiliser findByUserEmail.
     */
    public AffairesTechniciens findById(int id) {
        return dao.findById(id);
    }

    /**
     * Retourne tous les dossiers (sans restriction).
     */
    public List<AffairesTechniciens> findAll() {
        return dao.findAll();
    }

    /**
     * Retourne les dossiers appartenant à un utilisateur spécifique.
     */
    public List<AffairesTechniciens> findByUserEmail(String email) {
        return dao.findAll().stream()
                .filter(a -> email != null && email.equalsIgnoreCase(a.getUserEmail()))
                .collect(Collectors.toList());
    }

    public List<AffairesTechniciens> findByProjetId(String projetId) {
        return dao.findByProjetId(projetId);
    }

    public List<AffairesTechniciens> findByStatut(String statut) {
        return dao.findByStatut(statut);
    }

    public List<AffairesTechniciens> findByTechnicien(String nom, String prenom) {
        return dao.findByTechnicien(nom, prenom);
    }

    public List<AffairesTechniciens> findByUser(String nomUtilisateur) {
        return dao.findByUser(nomUtilisateur);
    }

    // ==================== MÉTHODES MÉTIER AVEC DROITS ====================

    /**
     * Change le statut d'un dossier (uniquement si l'utilisateur en est le propriétaire).
     */
    public boolean changerStatut(int id, String nouveauStatut, String currentUserEmail) {
        if (nouveauStatut == null || nouveauStatut.isBlank()) {
            throw new IllegalArgumentException("Le nouveau statut ne peut pas être vide.");
        }
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) {
            throw new IllegalArgumentException("Dossier introuvable.");
        }
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à modifier ce dossier.");
        }
        existing.setStatutDossier(nouveauStatut);
        return dao.update(existing);
    }

    public boolean bloquerDossier(int id, String currentUserEmail) {
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) throw new IllegalArgumentException("Dossier introuvable.");
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à modifier ce dossier.");
        }
        existing.setDossierBloque(true);
        return dao.update(existing);
    }

    public boolean debloquerDossier(int id, String currentUserEmail) {
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) throw new IllegalArgumentException("Dossier introuvable.");
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à modifier ce dossier.");
        }
        existing.setDossierBloque(false);
        return dao.update(existing);
    }

    /**
     * Enregistre la transmission du dossier à la DGB (uniquement si propriétaire).
     */
    public boolean transmettreDossier(int id, Date dateTransmission, String referenceCourrier, String currentUserEmail) {
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) throw new IllegalArgumentException("Dossier introuvable.");
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à modifier ce dossier.");
        }
        if (dateTransmission == null) {
            throw new IllegalArgumentException("La date de transmission est obligatoire.");
        }
        existing.setDateTransmissionDGB(dateTransmission);
        existing.setReferenceCourrierSortant(referenceCourrier);
        return dao.update(existing);
    }

    public boolean marquerAccuseReception(int id, String currentUserEmail) {
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) throw new IllegalArgumentException("Dossier introuvable.");
        if (!existing.getUserEmail().equalsIgnoreCase(currentUserEmail)) {
            throw new SecurityException("Vous n'êtes pas autorisé à modifier ce dossier.");
        }
        existing.setAccuseReception(true);
        return dao.update(existing);
    }

    // ==================== MÉTHODES DE RECHERCHE AVANCÉE ====================

    public List<AffairesTechniciens> findByAnneeFiscale(String annee) {
        return dao.findAll().stream()
                .filter(a -> annee != null && annee.equals(a.getAnneeFiscale()))
                .collect(Collectors.toList());
    }

    public List<AffairesTechniciens> findByTypeBudget(String typeBudget) {
        return dao.findAll().stream()
                .filter(a -> typeBudget != null && typeBudget.equals(a.getTypeBudget()))
                .collect(Collectors.toList());
    }

    public List<AffairesTechniciens> findByEntite(String entite) {
        return dao.findAll().stream()
                .filter(a -> entite != null && entite.equals(a.getEntite()))
                .collect(Collectors.toList());
    }

    // ==================== STATISTIQUES ====================

    /**
     * Compte le nombre de dossiers par statut (global).
     */
    public Map<String, Long> countByStatut() {
        return dao.findAll().stream()
                .collect(Collectors.groupingBy(AffairesTechniciens::getStatutDossier, Collectors.counting()));
    }

    /**
     * Compte le nombre de dossiers par statut pour un utilisateur donné.
     */
    public Map<String, Long> countByStatutForUser(String userEmail) {
        return dao.findAll().stream()
                .filter(a -> userEmail != null && userEmail.equalsIgnoreCase(a.getUserEmail()))
                .collect(Collectors.groupingBy(AffairesTechniciens::getStatutDossier, Collectors.counting()));
    }

    public long getTotalMontantDemande() {
        return dao.findAll().stream().mapToLong(AffairesTechniciens::getMontantDemande).sum();
    }

    public long getTotalMontantAutorise() {
        return dao.findAll().stream().mapToLong(AffairesTechniciens::getMontantAutorise).sum();
    }

    public long getTotalMontantDemandeForUser(String userEmail) {
        return dao.findAll().stream()
                .filter(a -> userEmail != null && userEmail.equalsIgnoreCase(a.getUserEmail()))
                .mapToLong(AffairesTechniciens::getMontantDemande)
                .sum();
    }

    public long getTotalMontantAutoriseForUser(String userEmail) {
        return dao.findAll().stream()
                .filter(a -> userEmail != null && userEmail.equalsIgnoreCase(a.getUserEmail()))
                .mapToLong(AffairesTechniciens::getMontantAutorise)
                .sum();
    }

    // ==================== MÉTHODES DE CONVENIENCE (sans droits, pour administration) ====================

    /**
     * Méthode admin pour changer le statut sans vérification de propriétaire.
     * À utiliser avec précaution.
     */
    public boolean changerStatutAdmin(int id, String nouveauStatut) {
        AffairesTechniciens existing = dao.findById(id);
        if (existing == null) throw new IllegalArgumentException("Dossier introuvable.");
        existing.setStatutDossier(nouveauStatut);
        return dao.update(existing);
    }

    // ==================== VALIDATION ====================

    /**
     * Valide tous les champs obligatoires de l'affaire.
     * @param affaire l'affaire à valider
     * @throws IllegalArgumentException si un champ obligatoire est manquant ou invalide
     */
    private void validate(AffairesTechniciens affaire) {
        if (affaire == null) {
            throw new IllegalArgumentException("L'affaire ne peut pas être nulle.");
        }

        // Vérification des chaînes obligatoires
        List<String> missingFields = REQUIRED_STRINGS.stream()
                .filter(field -> isStringFieldEmpty(affaire, field))
                .collect(Collectors.toList());

        if (!missingFields.isEmpty()) {
            throw new IllegalArgumentException(
                    "Les champs suivants sont obligatoires et doivent être renseignés : " + String.join(", ", missingFields)
            );
        }

        // Vérification des montants (>= 0)
        if (affaire.getTotalAllocation() < 0) {
            throw new IllegalArgumentException("Le totalAllocation ne peut pas être négatif.");
        }
        if (affaire.getMontantDemande() < 0) {
            throw new IllegalArgumentException("Le montantDemande ne peut pas être négatif.");
        }
        if (affaire.getMontantAutorise() < 0) {
            throw new IllegalArgumentException("Le montantAutorise ne peut pas être négatif.");
        }
        if (affaire.getMontantDemandeMPCE() < 0) {
            throw new IllegalArgumentException("Le montantDemandeMPCE ne peut pas être négatif.");
        }
        if (affaire.getMontantAutoriseAlinea() < 0) {
            throw new IllegalArgumentException("Le montantAutoriseAlinea ne peut pas être négatif.");
        }

        // Vérification des ints
        if (affaire.getArticleId() < 0) {
            throw new IllegalArgumentException("L'articleId ne peut pas être négatif.");
        }
        if (affaire.getAlinea() < 0) {
            throw new IllegalArgumentException("L'alinea ne peut pas être négatif.");
        }

        // Optionnel : vérifier que les listes ne sont pas null (si vous voulez)
        // Elles peuvent être null, ce n'est pas une erreur.
    }

    /**
     * Vérifie si un champ String de l'affaire est null ou vide.
     * Utilise la réflexion pour accéder aux getters.
     */
    private boolean isStringFieldEmpty(AffairesTechniciens affaire, String fieldName) {
        try {
            String getterName = "get" + fieldName.substring(0, 1).toUpperCase() + fieldName.substring(1);
            java.lang.reflect.Method method = AffairesTechniciens.class.getMethod(getterName);
            Object value = method.invoke(affaire);
            if (value == null) return true;
            if (value instanceof String string) {
                return string.trim().isEmpty();
            }
            return false;
        } catch (IllegalAccessException | NoSuchMethodException | SecurityException | InvocationTargetException e) {
            // En cas d'erreur (ex: champ non trouvé), on considère que le champ est valide
            return false;
        }
    }
}