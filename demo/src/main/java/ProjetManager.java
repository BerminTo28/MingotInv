import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;


public class ProjetManager {

    private static final Logger LOGGER = Logger.getLogger(ProjetManager.class.getName());

    private final ProjetData projetData;

    public ProjetManager() {
        this.projetData = new ProjetData();
    }

    public ProjetManager(ProjetData projetData) {
        if (projetData == null) {
            throw new IllegalArgumentException("ProjetData ne peut pas être null");
        }
        this.projetData = projetData;
    }


    public Projet chargerProjet(String projetId, String exercice) {
        if (isBlank(projetId) || isBlank(exercice)) return null;

        Projet p = new Projet(projetId, exercice);
        List<ProjetAlinea> lignes = projetData.listerAlineas(projetId, exercice);
        if (lignes.isEmpty()) {
            LOGGER.info("Aucun alinéa dans projets pour " + projetId
                    + " / " + exercice);
        }

        p.setLignes(lignes);
        return p;
    }

    public List<Projet> listerProjets(String exercice, String entite) {
        List<Projet> list = projetData.listerProjets(exercice, entite);
        return (list != null) ? list : new ArrayList<>();
    }

    public List<Projet> listerProjets(String exercice, String entite, String bailleur) {
        List<Projet> list = projetData.listerProjets(exercice, entite, bailleur);
        return (list != null) ? list : new ArrayList<>();
    }

    public List<String> listerBailleurs(String exercice, String entite) {
        List<String> list = projetData.listerBailleurs(exercice, entite);
        return (list != null) ? list : new ArrayList<>();
    }


    public String enregistrerMontants(Projet projet, String importedBy) {
        if (projet == null || projet.getLignes() == null
                || projet.getLignes().isEmpty()) {
            return "Aucune ligne à enregistrer.";
        }
        String err = projet.valider();
        if (err != null) {
            LOGGER.warning("Validation échouée : " + err);
            return err;
        }

        // 2) Écriture
        boolean ok = projetData.majMontantsBatch(projet.getLignes());
        if (!ok) {
            return "Erreur lors de l'enregistrement en base.";
        }

        LOGGER.info("✅ Montants enregistrés : projet=" + projet.getProjetId()
                + ", lignes=" + projet.getLignes().size()
                + ", importedBy=" + importedBy);
        return null;
    }

    public String enregistrerLigne(ProjetAlinea ligne) {
        if (ligne == null) return "Ligne null.";

        String err = Projet.validerLigne(ligne);
        if (err != null) return err;

        boolean ok = projetData.majMontants(ligne);
        return ok ? null : "Erreur lors de la mise à jour.";
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}