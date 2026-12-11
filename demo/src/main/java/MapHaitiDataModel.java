import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MapHaitiDataModel {

    private static final String INDICATEUR_DEFAUT =
            "Montant alloué (millions Gdes)";
    private Map<String, long[]> contratsParProjet = new HashMap<>();
    private final InvestissementData dao;
    private final ActiviteData activiteData;
    private List<Investissement> allProjets;
    private List<Investissement> filteredProjets;


    private Map<String, Long> coutParProjet;

    private String selectedAnneeFiscale;
    private String selectedIndicateur;

    public MapHaitiDataModel(InvestissementData dao) {
        this(dao, null);
    }

    public MapHaitiDataModel(InvestissementData dao, ActiviteData activiteData) {
        this.dao = dao;
        this.activiteData = activiteData;
        this.allProjets = new ArrayList<>();
        this.filteredProjets = new ArrayList<>();
        this.coutParProjet = new HashMap<>();
        this.selectedAnneeFiscale = "Toutes";
        this.selectedIndicateur = INDICATEUR_DEFAUT;
    }

    public void loadData() throws SQLException {
        this.allProjets = (dao != null)
                ? dao.findAllAlineas()
                : new ArrayList<>();

        if (this.allProjets == null) {
            this.allProjets = new ArrayList<>();
        }

        this.filteredProjets = new ArrayList<>(this.allProjets);

        this.coutParProjet = chargerCouts();
        this.contratsParProjet = chargerContrats();
    }

private Map<String, long[]> chargerContrats() {
    Map<String, long[]> map = new HashMap<>();
    String sql = "SELECT projet_id, "
            + "COALESCE(SUM(cout_total),0), "
            + "COALESCE(SUM(autorisation_exercice),0), "
            + "COALESCE(SUM(decaissement_anterieur),0) "
            + "FROM contrats "
            + "WHERE projet_id IS NOT NULL AND projet_id <> '' AND statut <> 'Annulé' "
            + "GROUP BY projet_id";
    try (Connection conn = DatabaseConnection.getInstance().getDataSource().getConnection();
         PreparedStatement ps = conn.prepareStatement(sql);
         ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
            map.put(rs.getString(1).trim(),
                    new long[]{rs.getLong(2), rs.getLong(3), rs.getLong(4)});
        }
    } catch (SQLException e) {
        java.util.logging.Logger.getLogger(MapHaitiDataModel.class.getName())
                .log(java.util.logging.Level.SEVERE, "Chargement des contrats impossible", e);
    }
    return map;
}

/** index : 0 = coût total, 1 = autorisation exercice, 2 = décaissé */
private Map<String, Double> sommeContratsParDept(int index) {
    Map<String, Double> map = new HashMap<>();
    Set<String> vus = new HashSet<>();
    if (filteredProjets == null) return map;

    for (Investissement p : filteredProjets) {
        if (p == null) continue;
        String dept = extractDepartmentCode(p);
        if (dept == null || !Constantes.isValidDepartementCode(dept)) continue;
        String pid = p.getProjetId();
        if (pid == null || pid.isBlank()) continue;
        if (!vus.add(dept + "|" + pid.trim())) continue;

        long[] v = contratsParProjet.get(pid.trim());
        if (v != null) map.merge(dept, (double) v[index], Double::sum);
    }
    return map;
}
    private Map<String, Long> chargerCouts() {

        Map<String, Long> map = new HashMap<>();

        ActiviteData ad = this.activiteData;
        if (ad == null) {
            try {
                ad = new ActiviteData();
            } catch (Exception e) {
                return map;
            }
        }

        Set<String> projetsVus = new HashSet<>();

        for (Investissement p : allProjets) {
            if (p == null) continue;
            String pid = p.getProjetId();
            if (pid == null || pid.isBlank()) continue;

            String key = pid.trim();
            if (!projetsVus.add(key)) continue;

            try {
                long cout = ad.calculerMontantTotal(key);
                map.put(key, cout);
            } catch (Exception e) {
                map.put(key, 0L);
            }
        }

        return map;
    }

    private double coutDuProjet(String projetId) {
        if (projetId == null || projetId.isBlank()) return 0.0;
        Long v = coutParProjet.get(projetId.trim());
        return v != null ? v : 0.0;
    }


    public void filtrerParAnneeFiscale(String anneeFiscale) {
        this.selectedAnneeFiscale = anneeFiscale;
        this.filteredProjets.clear();

        if (anneeFiscale == null || "Toutes".equals(anneeFiscale)) {
            this.filteredProjets.addAll(allProjets);
        } else {
            for (Investissement p : allProjets) {
                if (p != null
                        && anneeFiscale.equals(p.getExerciceFiscal())) {
                    this.filteredProjets.add(p);
                }
            }
        }
    }

    public List<String> getUniqueAnneesFiscales() {
        List<String> annees = new ArrayList<>();
        annees.add("Toutes");

        for (Investissement p : allProjets) {
            if (p == null) continue;
            String ex = p.getExerciceFiscal();
            if (ex != null && !ex.isBlank() && !annees.contains(ex)) {
                annees.add(ex);
            }
        }
        return annees;
    }

    public int getDataCount() {
        return filteredProjets.size();
    }

    public String getSelectedAnneeFiscale() {
        return selectedAnneeFiscale;
    }

    public String getSelectedIndicateur() {
        return selectedIndicateur;
    }

    public void setSelectedIndicateur(String selectedIndicateur) {
        this.selectedIndicateur = selectedIndicateur;
    }

    public String extractDepartmentCode(Investissement p) {
        if (p == null) return null;
        String dept = p.getDepartement();
        return Constantes.normalizeDepartmentCode(dept);
    }


    public Map<String, Double> getDepartementTotals() {
        String indicateur = selectedIndicateur != null
                ? selectedIndicateur
                : INDICATEUR_DEFAUT;

        switch (indicateur) {
            case "Nombre de projets": {
                Map<String, Double> totals = new HashMap<>();
                getDepartementNombresProjets()
                        .forEach((dept, n) -> totals.put(dept, n.doubleValue()));
                return totals;
            }
            case "Montant décaissé (millions Gdes)": return getDepartementMontantsDecaisse();

            case "Taux d'exécution (%)":             return getDepartementTauxExecutions();

            default:
                return getDepartementMontantsAlloues();
        }
    }

    public Map<String, Double> getDepartementMontantsAlloues() {
        Map<String, Double> map = new HashMap<>();
        if (filteredProjets == null) return map;

        for (Investissement p : filteredProjets) {
            if (p == null) continue;
            String dept = extractDepartmentCode(p);
            if (dept != null && Constantes.isValidDepartementCode(dept)) {
                map.put(dept,
                        map.getOrDefault(dept, 0.0) + p.getTtAllocations());
            }
        }
        return map;
    }

   public Map<String, Double> getDepartementMontantsAutorises() {
    return sommeContratsParDept(1);          // autorisation de l'exercice (contrats)
}

    public Map<String, Double> getDepartementMontantsDecaisse() {
    return sommeContratsParDept(2);          // décaissement antérieur (contrats)
}

    public Map<String, Integer> getDepartementNombresProjets() {
        Map<String, Set<String>> map = new HashMap<>();
        if (filteredProjets == null) return new HashMap<>();

        for (Investissement p : filteredProjets) {
            if (p == null) continue;
            String dept = extractDepartmentCode(p);
            if (dept == null
                    || !Constantes.isValidDepartementCode(dept)) continue;

            String pid = p.getProjetId();
            if (pid == null || pid.isBlank()) continue;

            map.computeIfAbsent(dept, k -> new HashSet<>()).add(pid);
        }

        Map<String, Integer> result = new HashMap<>();
        for (Map.Entry<String, Set<String>> e : map.entrySet()) {
            result.put(e.getKey(), e.getValue().size());
        }
        return result;
    }

  public Map<String, Double> getDepartementTauxExecutions() {
    Map<String, Double> couts = sommeContratsParDept(0);
    Map<String, Double> autor = sommeContratsParDept(1);
    Map<String, Double> decai = sommeContratsParDept(2);
    Map<String, Double> taux = new HashMap<>();
    for (Map.Entry<String, Double> e : couts.entrySet()) {
        double cout = e.getValue();
        double engage = autor.getOrDefault(e.getKey(), 0.0) + decai.getOrDefault(e.getKey(), 0.0);
        double t = cout > 0 ? engage / cout * 100.0 : 0.0;
        taux.put(e.getKey(), Math.round(t * 100.0) / 100.0);
    }
    return taux;
}

    public Map<String, Object> getDepartmentDetails(String deptCode) {
        Map<String, Object> details = new HashMap<>();
        String normalizedCode =
                Constantes.normalizeDepartmentCode(deptCode);

        if (normalizedCode == null
                || !Constantes.isValidDepartementCode(normalizedCode)) {
            return details;
        }

        double totalAlloue = 0.0;
        double totalCout   = 0.0;
        Set<String> projets = new HashSet<>();

        if (filteredProjets != null) {
            for (Investissement p : filteredProjets) {
                if (p == null) continue;
                String dept = extractDepartmentCode(p);
                if (!normalizedCode.equals(dept)) continue;

                totalAlloue += p.getTtAllocations();

                String pid = p.getProjetId();
                if (pid != null
                        && !pid.isBlank()
                        && projets.add(pid.trim())) {
                    totalCout += coutDuProjet(pid);
                }
            }
        }

        double tauxCouverture = totalCout > 0
                ? Math.round((totalAlloue / totalCout) * 10000.0) / 100.0
                : 0.0;

        details.put("code",            normalizedCode);
        details.put("libelle",
                Constantes.getDepartementLibelle(normalizedCode));
        details.put("montantAlloue",   totalAlloue / 1_000_000.0);
        details.put("coutProjet",      totalCout   / 1_000_000.0);
        details.put("montantAutorise", totalCout   / 1_000_000.0);
        details.put("montantDecaisse", totalCout   / 1_000_000.0);
        details.put("tauxExecution",   tauxCouverture);
        details.put("nombreProjets",   projets.size());

        return details;
    }


    public List<Investissement> getAllProjets() {
        return allProjets;
    }

    public List<Investissement> getFilteredProjets() {
        return filteredProjets;
    }
}