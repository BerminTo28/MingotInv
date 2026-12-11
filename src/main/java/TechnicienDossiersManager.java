import java.util.List;

public class TechnicienDossiersManager {

    private final TechnicienDossiersData technicienDossiersData;
    private final InvestissementData investissementData;  // ✅ Remplacé ProjetData

    public TechnicienDossiersManager() {
        this.technicienDossiersData = new TechnicienDossiersData();
        this.investissementData = new InvestissementData();
    }

    /** Constructeur avec injection (pour tests). */
    public TechnicienDossiersManager(TechnicienDossiersData technicienDossiersData,
                                     InvestissementData investissementData) {
        this.technicienDossiersData = technicienDossiersData;
        this.investissementData = investissementData;
    }

    // ==================== CRUD (délégation) ====================

    public TechnicienDossiers trouverParId(int id) {
        return technicienDossiersData.findById(id);
    }

    public List<TechnicienDossiers> listerTous() {
        return technicienDossiersData.findAll();
    }

    public List<TechnicienDossiers> listerParProjetId(String projetId) {
        return technicienDossiersData.findByProjetId(projetId);
    }

    public boolean supprimer(int id) {
        return technicienDossiersData.delete(id);
    }

    /**
     * Enregistre un dossier technique après validation.
     * Si l'ID est > 0, il s'agit d'une mise à jour ; sinon, d'une insertion.
     */
    public boolean enregistrer(TechnicienDossiers dossier) {
        // 1. Validation des données
        if (!validerDossier(dossier)) {
            return false;
        }

        // 2. Vérifier que le projet existe et que les alinéas sont valides
        if (!verifierProjetEtAlineas(dossier)) {
            return false;
        }

        // 3. Délégation au DAO
        if (dossier.getId() > 0) {
            return technicienDossiersData.update(dossier);
        } else {
            return technicienDossiersData.insert(dossier);
        }
    }

    // ==================== VALIDATIONS ====================

    private boolean validerDossier(TechnicienDossiers dossier) {
        if (dossier == null) {
            System.err.println("❌ Le dossier ne peut pas être null.");
            return false;
        }

        if (dossier.getProjetId() == null || dossier.getProjetId().isEmpty()) {
            System.err.println("❌ Le projetId est obligatoire.");
            return false;
        }

        if (dossier.getNomTechnicien() == null || dossier.getNomTechnicien().isEmpty()) {
            System.err.println("❌ Le nom du technicien est obligatoire.");
            return false;
        }

        if (dossier.getMailTechnicien() == null || dossier.getMailTechnicien().isEmpty()) {
            System.err.println("❌ L'email du technicien est obligatoire.");
            return false;
        }

        List<TechnicienDossiers.Alinea> alineas = dossier.getAlineas();
        if (alineas == null || alineas.isEmpty()) {
            System.err.println("❌ Le dossier doit contenir au moins un alinéa.");
            return false;
        }

        for (TechnicienDossiers.Alinea alinea : alineas) {
            if (alinea.getMontantSollicite() <= 0) {
                System.err.println("❌ Le montant sollicité pour l'alinéa "
                        + alinea.getAlineaId() + " doit être > 0.");
                return false;
            }
        }

        return true;
    }

    /**
     * Vérifie que le projet existe et que chaque alinéa du dossier existe bien
     * dans la table `investissements`.
     *
     * ✅ Utilise InvestissementData.findAlineasParProjet(projetId, exerciceFiscal)
     *    ou, en fallback, getAllAlineasByProjetId(projetId).
     */
    private boolean verifierProjetEtAlineas(TechnicienDossiers dossier) {
        String projetId = dossier.getProjetId();
        String exerciceFiscal = dossier.getExerciceFiscal();

        // ✅ Charger les alinéas du projet depuis `investissements`
        List<Investissement> alineasProjet = chargerAlineasProjet(projetId, exerciceFiscal);

        if (alineasProjet == null || alineasProjet.isEmpty()) {
            System.err.println("❌ Le projet avec l'ID " + projetId
                    + (exerciceFiscal != null ? " et exercice " + exerciceFiscal : "")
                    + " n'existe pas (ou n'a aucun alinéa).");
            return false;
        }

        // Récupérer la liste des alineaId existants pour ce projet
        List<Integer> alineaIdsExistants = alineasProjet.stream()
                .map(Investissement::getAlineaId)
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();

        // Vérifier que chaque alinéa du dossier existe bien
        for (TechnicienDossiers.Alinea alinea : dossier.getAlineas()) {
            if (!alineaIdsExistants.contains(alinea.getAlineaId())) {
                System.err.println("❌ L'alinéa " + alinea.getAlineaId()
                        + " n'existe pas dans le projet " + projetId + ".");
                return false;
            }
        }

        return true;
    }

    /**
     * Charge les alinéas d'un projet depuis `investissements`.
     *
     * Stratégie :
     *   1. Si exerciceFiscal est renseigné → findByProjetId + exercice
     *   2. Sinon → findAllAlineas filtré par projetId
     */
    private List<Investissement> chargerAlineasProjet(String projetId, String exerciceFiscal) {
        if (projetId == null || projetId.isBlank()) return List.of();

        // ✅ Cas idéal : exercice connu → findAlineasParProjet
        if (exerciceFiscal != null && !exerciceFiscal.isBlank()) {
            List<Investissement> alineas =
                    investissementData.findAlineasParProjet(projetId, exerciceFiscal);
            if (alineas != null && !alineas.isEmpty()) {
                return alineas;
            }
        }

        // ✅ Fallback : filtrer sur tous les alinéas
        List<Investissement> tous = investissementData.findAllAlineas();
        if (tous == null) return List.of();

        return tous.stream()
                .filter(inv -> inv != null
                        && projetId.equals(inv.getProjetId()))
                .toList();
    }

    // ==================== MÉTHODES UTILITAIRES ====================

    /**
     * Calcule le montant total sollicité pour un dossier donné.
     */
    public long calculerMontantTotal(TechnicienDossiers dossier) {
        if (dossier == null || dossier.getAlineas() == null) return 0L;
        return dossier.getAlineas().stream()
                .mapToLong(TechnicienDossiers.Alinea::getMontantSollicite)
                .sum();
    }

    /**
     * Récupère tous les dossiers pour un projet donné, avec leurs alinéas.
     */
    public List<TechnicienDossiers> getDossiersCompletsParProjet(String projetId) {
        return technicienDossiersData.findByProjetId(projetId);
    }

    /**
     * Supprime tous les dossiers d'un projet.
     */
    public boolean supprimerDossiersParProjet(String projetId) {
        List<TechnicienDossiers> dossiers = technicienDossiersData.findByProjetId(projetId);
        boolean allDeleted = true;
        for (TechnicienDossiers dossier : dossiers) {
            if (!technicienDossiersData.delete(dossier.getId())) {
                allDeleted = false;
                System.err.println("❌ Échec de la suppression du dossier ID "
                        + dossier.getId());
            }
        }
        return allDeleted;
    }
}