import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

public class AccesManager {

    public AccesManager() {
    }


    private <T> T avec(Function<AccesData, T> operation) {
        try (AccesData data = new AccesData()) {
            return operation.apply(data);
        }
    }

    public boolean ajouterAcces(Acces acces) {
        return avec(d -> d.create(acces));
    }

    public Acces obtenirAccesParId(String idTechnicien) {
        return avec(d -> d.read(idTechnicien));
    }

    public List<Acces> obtenirTousLesAcces() {
        return avec(AccesData::readAll);
    }

    public boolean modifierAcces(String idTechnicien, Acces acces) {
        return avec(d -> d.update(idTechnicien, acces));
    }

    public boolean supprimerAcces(String idTechnicien) {
        return avec(d -> d.delete(idTechnicien));
    }

    public int compterAcces() {
        return avec(AccesData::count);
    }

    public List<Acces> rechercherParPermission(String module, String permission) {
        return obtenirTousLesAcces().stream()
                .filter(a -> a.hasPermission(module, permission))
                .collect(Collectors.toList());
    }

    public List<Acces> rechercherParLecture(String module) {
        return rechercherParPermission(module, "read");
    }

    public List<Acces> rechercherParCreation(String module) {
        return rechercherParPermission(module, "create");
    }

    public List<Acces> rechercherParModification(String module) {
        return rechercherParPermission(module, "modify");
    }

    public List<Acces> rechercherParSuppression(String module) {
        return rechercherParPermission(module, "delete");
    }

    public List<Acces> rechercherAccesAvecContrat() {
        return rechercherParLecture("contrat");
    }

    public List<Acces> rechercherAccesAvecRapports() {
        return rechercherParLecture("rapports");
    }

    public List<Acces> rechercherAccesAvecProjetsCreate() {
        return rechercherParCreation("projets");
    }

    public List<Acces> rechercherAccesAvecInvestissementsModify() {
        return rechercherParModification("investissements");
    }

    public List<Acces> rechercherAccesAvecAssignations() {
        return rechercherParLecture("assignations");
    }

    public List<Acces> rechercherAccesAvecAssignationsCreate() {
        return rechercherParCreation("assignations");
    }

    public List<Acces> rechercherAccesAvecAssignationsModify() {
        return rechercherParModification("assignations");
    }

    public List<Acces> rechercherAccesAvecAssignationsDelete() {
        return rechercherParSuppression("assignations");
    }


    public boolean utilisateurAPermission(String idTechnicien, String module, String permission) {
        Acces acces = obtenirAccesParId(idTechnicien);
        return acces != null && acces.hasPermission(module, permission);
    }

    public boolean utilisateurALecture(String idTechnicien, String module) {
        return utilisateurAPermission(idTechnicien, module, "read");
    }

    public boolean utilisateurACreation(String idTechnicien, String module) {
        return utilisateurAPermission(idTechnicien, module, "create");
    }

    public boolean utilisateurAModification(String idTechnicien, String module) {
        return utilisateurAPermission(idTechnicien, module, "modify");
    }

    public boolean utilisateurASuppression(String idTechnicien, String module) {
        return utilisateurAPermission(idTechnicien, module, "delete");
    }

    public boolean utilisateurPeutVoirAssignations(String idTechnicien) {
        return utilisateurALecture(idTechnicien, "assignations");
    }

    public boolean utilisateurPeutAssigner(String idTechnicien) {
        return utilisateurACreation(idTechnicien, "assignations");
    }

    public boolean utilisateurPeutModifierAssignation(String idTechnicien) {
        return utilisateurAModification(idTechnicien, "assignations");
    }

    public boolean utilisateurPeutSupprimerAssignation(String idTechnicien) {
        return utilisateurASuppression(idTechnicien, "assignations");
    }

    public boolean utilisateurPeutVoirRapports(String idTechnicien) {
        return utilisateurALecture(idTechnicien, "rapports");
    }

    public boolean utilisateurAAccesModule(String idTechnicien, String module) {
        return utilisateurALecture(idTechnicien, module);
    }


    public boolean utilisateurAEcriture(String idTechnicien, String module) {
        Acces acces = obtenirAccesParId(idTechnicien);
        return acces != null
                && (acces.hasPermission(module, "create")
                 || acces.hasPermission(module, "modify")
                 || acces.hasPermission(module, "delete"));
    }
}
