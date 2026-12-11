import java.util.List;
import java.util.Map;


public class FicheRetourFormContext {

    private final FichierRetour fichier;             
    private final List<String> exercices;           
    private final List<ProjetPipOption> projets;    
    private final Map<String, String> ministeres;
    private String csrfToken;

    public FicheRetourFormContext(FichierRetour fichier,
                                  List<String> exercices,
                                  List<ProjetPipOption> projets,
                                  Map<String, String> ministeres) {
        this.fichier = fichier;
        this.exercices = exercices;
        this.projets = projets;
        this.ministeres = ministeres;
    }

    public FichierRetour getFichier()                 { return fichier; }
    public List<String> getExercices()                { return exercices; }
    public List<ProjetPipOption> getProjets()         { return projets; }
    public Map<String, String> getMinisteres()        { return ministeres; }

    public String getCsrfToken()                      { return csrfToken; }
    public void setCsrfToken(String csrfToken)        { this.csrfToken = csrfToken; }

    /** Option simple pour la liste déroulante des projets */
    public static class ProjetPipOption {
        private final String projetId;
        private final String libelle;
        private final String activite;

        public ProjetPipOption(String projetId, String libelle, String activite) {
            this.projetId = projetId;
            this.libelle = libelle;
            this.activite = activite;
        }

        public String getProjetId() { return projetId; }
        public String getLibelle()  { return libelle; }
        public String getActivite() { return activite; }
    }
}