import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class InvestissementService {

    private static final Logger LOGGER = Logger.getLogger(InvestissementService.class.getName());

    private final InvestissementData projetData;

    public InvestissementService() {
        this.projetData = new InvestissementData();
    }

    public InvestissementService(InvestissementData projetData) {
        if (projetData == null) {
            throw new IllegalArgumentException("InvestissementData ne peut pas être null");
        }
        this.projetData = projetData;
    }

   public long calculerSommeAllocationsParProjet(String projetId, int currentId) {
    return executerSommeAllocations(
        "SELECT SUM(ttAllocations) FROM investissements WHERE projetId = ?",
        projetId, null, currentId);
}

public long calculerSommeAllocationsParProjetEtBailleur(String projetId, String bailleur, int currentId) {
    return executerSommeAllocations(
        "SELECT SUM(ttAllocations) FROM investissements "
        + "WHERE projetId = ? AND LOWER(TRIM(bailleur)) = LOWER(TRIM(?))",
        projetId, bailleur, currentId);
}

public long calculerSommeAllocationsParProjetEtActivite(String projetId, String activite, int currentId) {
    return executerSommeAllocations(
        "SELECT SUM(ttAllocations) FROM investissements "
        + "WHERE projetId = ? AND LOWER(TRIM(activite)) = LOWER(TRIM(?))",
        projetId, activite, currentId);
}

private long executerSommeAllocations(String baseSql, String projetId,
                                      String filtreSecondaire, int currentId) {
    if (projetId == null || projetId.isBlank()) {
        return 0L;
    }

    // En modification, on exclut toutes les lignes du groupe (projet + exercice)
    // de la ligne éditée : elles vont être remplacées.
    String sql = baseSql + (currentId > 0
            ? " AND NOT EXISTS (SELECT 1 FROM investissements o "
              + "WHERE o.id = ? AND o.projetId = investissements.projetId "
              + "AND o.exerciceFiscal = investissements.exerciceFiscal)"
            : "");

    long somme = 0L;
    try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
         PreparedStatement stmt = conn.prepareStatement(sql)) {

        int idx = 1;
        stmt.setString(idx++, projetId);
        if (filtreSecondaire != null) {
            stmt.setString(idx++, filtreSecondaire);
        }
        if (currentId > 0) {
            stmt.setInt(idx, currentId);
        }

        try (ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                somme = rs.getLong(1);
            }
        }
    } catch (SQLException e) {
        LOGGER.log(Level.SEVERE,
                "Erreur lors du calcul de la somme des allocations pour le projet " + projetId, e);
    }

    return somme;
}
    public Investissement trouverParId(int id) {
        if (id <= 0) {
            LOGGER.warning(() -> "trouverParId : ID invalide (" + id + ")");
            return null;
        }
        return projetData.findById(id);
    }

    public List<Investissement> listerTous() {
        List<Investissement> result = projetData.findAll();
        return result == null ? new ArrayList<>() : result;
    }

    public List<Investissement> listerProjetsDistincts() {
        List<Investissement> result = projetData.findProjetsDistincts();
        return result == null ? new ArrayList<>() : result;
    }

  public List<Investissement> chercherParCriteres(String exercice,
                                                    String pouvoir,
                                                    String secteur,
                                                    String entite,
                                                    String bailleur) {
        List<Investissement> result = projetData.findByCriteres(exercice, pouvoir, secteur, entite, bailleur);
        return result == null ? new ArrayList<>() : result;
    }

    public List<Investissement> chercherAlineasParCriteres(String exercice,
                                                            String pouvoir,
                                                            String secteur,
                                                            String entite,
                                                            String projetId) {
        List<Investissement> result = projetData.findAlineasByCriteres(
                exercice, pouvoir, secteur, entite, projetId);
        return result == null ? new ArrayList<>() : result;
    }

    public List<String> obtenirExercicesFiscaux() {
        List<String> result = projetData.findDistinctExercices();
        return result == null ? new ArrayList<>() : result;
    }

    public List<Investissement> chercherParExercice(String exercice) {
        List<Investissement> result = projetData.findByExercice(exercice);
        return result == null ? new ArrayList<>() : result;
    }

    public List<Investissement> chercherAlineasParProjet(String projetId, String exerciceFiscal) {
        if (isBlank(projetId) || isBlank(exerciceFiscal)) {
            return new ArrayList<>();
        }
        List<Investissement> result = projetData.findAlineasParProjet(projetId, exerciceFiscal);
        return result == null ? new ArrayList<>() : result;
    }

    public List<String> obtenirEntites(String exercice) {
        List<String> result = isBlank(exercice)
                ? projetData.findDistinctEntites()
                : projetData.findDistinctEntites(exercice);
        return result == null ? new ArrayList<>() : result;
    }

    public Map<String, String> obtenirProjetsAvecExercice() {
        Map<String, String> result = projetData.findAllProjetsWithExercice();
        return result == null ? new java.util.LinkedHashMap<>() : result;
    }

    public String obtenirExerciceFiscalParProjet(String projetId) {
        if (isBlank(projetId)) return null;
        return projetData.findExerciceFiscalByProjetId(projetId);
    }

    public List<Investissement> listerProjetsDepuisTableProjets(String exercice) {
        if (isBlank(exercice)) return new ArrayList<>();
        List<Investissement> result = projetData.findAlineasDepuisProjets(exercice);
        return result == null ? new ArrayList<>() : result;
    }

    public Investissement chercherAlineaAvecFallback(String projetId,
                                                      String exercice,
                                                      String alinea) {
        if (isBlank(projetId) || isBlank(exercice) || isBlank(alinea)) {
            return null;
        }
        return projetData.findAlineaAvecFallback(projetId, exercice, alinea);
    }

    public boolean enregistrer(Investissement projet) {
        if (projet == null) {
            System.err.println("❌ enregistrer : projet null");
            return false;
        }
        if (isBlank(projet.getProjetId())) {
            System.err.println("❌ enregistrer : projetId vide");
            return false;
        }
        if (isBlank(projet.getExerciceFiscal())) {
            System.err.println("❌ enregistrer : exerciceFiscal vide");
            return false;
        }

        System.out.println("➡️ Service.enregistrer : projetId=" + projet.getProjetId()
                + ", id=" + projet.getId()
                + ", alineaId=" + projet.getAlineaId()
                + ", grandChantier=" + projet.getGrandChantier());

        boolean result;
        if (projet.getId() > 0) {
            result = projetData.update(projet);
        } else {
            result = projetData.insert(projet);
        }
        System.out.println("✅ Service.enregistrer : retour=" + result
                + ", id final=" + projet.getId());
        return result;
    }

    public boolean transfererIntraAllocations(String projetId,
                                              String exerciceFiscal,
                                              int alineaSource,
                                              Map<Integer, Long> destinations) {
        if (isBlank(projetId) || isBlank(exerciceFiscal)) {
            LOGGER.warning("transfererIntraAllocations : paramètres obligatoires manquants");
            return false;
        }
        if (destinations == null || destinations.isEmpty()) {
            LOGGER.warning("transfererIntraAllocations : aucune destination fournie");
            return false;
        }
        if (alineaSource <= 0) {
            LOGGER.warning("transfererIntraAllocations : alinéa source invalide");
            return false;
        }
        return projetData.transfererIntraAllocations(
                projetId.trim(), exerciceFiscal.trim(), alineaSource, destinations);
    }

    public boolean supprimer(int id) throws SQLException {
        if (id <= 0) {
            LOGGER.warning(() -> "supprimer : ID invalide (" + id + ")");
            return false;
        }
        boolean ok = projetData.supprimer(id);
        if (ok) {
            LOGGER.fine(() -> "✅ Investissement ID " + id + " supprimé avec succès.");
        } else {
            LOGGER.warning(() -> "⚠️ Aucun investissement supprimé pour ID " + id);
        }
        return ok;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}