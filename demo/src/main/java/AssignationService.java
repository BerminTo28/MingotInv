import java.util.List;
import java.util.logging.Logger;

public class AssignationService {

    private static final Logger LOGGER = Logger.getLogger(AssignationService.class.getName());

    private final AssignationData dao    = new AssignationData();
    private final UserData        userDao = new UserData();

    /** Assigne un document à un utilisateur (vérifie que le destinataire existe). */
    public Long assigner(Long loadtzId,
                         String emailDestinataire,
                         String emailSource,
                         String message,
                         String priorite,
                         java.util.Date echeance) {

        if (loadtzId == null) return null;
        if (emailDestinataire == null || emailDestinataire.isBlank()) return null;
        if (emailSource == null || emailSource.isBlank())            return null;
        if (emailDestinataire.equalsIgnoreCase(emailSource)) {
            LOGGER.warning("Auto-assignation refusée : " + emailSource);
            return null;
        }

        // Le destinataire doit exister
        User dest = userDao.findByEmail(emailDestinataire);
        if (dest == null) {
            LOGGER.warning("Destinataire introuvable : " + emailDestinataire);
            return null;
        }

        AssignationLoadtz a = new AssignationLoadtz();
        a.setLoadtzId(loadtzId);
        a.setAssigneA(emailDestinataire);
        a.setAssignePar(emailSource);
        a.setMessage(message);
        a.setPriorite(priorite != null ? priorite : "NORMALE");
        a.setStatut("NOUVELLE");
        a.setDateEcheance(echeance);

        return dao.insert(a);
    }

    public List<AssignationLoadtz> mesTaches(String email) {
        return dao.findByDestinataire(email, true);
    }

    public List<AssignationLoadtz> historiqueDocument(Long loadtzId) {
        return dao.findByLoadtz(loadtzId);
    }

    public int badge(String email) {
        return dao.countActives(email);
    }

    // Dans AssignationService
public boolean updateStatut(Long id, String statut, String commentaire, String email) {
    if (statut == null) return false;
    return dao.marquerStatut(id, statut, commentaire, email);
}
public boolean marquerLu(Long id, String email) {
    return dao.marquerLu(id, email);
}
}