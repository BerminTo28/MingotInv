import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.sql.DataSource;

public class InvestissementDataOther {

    private static final Logger LOGGER =
            Logger.getLogger(InvestissementDataOther.class.getName());

    protected static final String TABLE = "investissements";
    protected static final int QUERY_TIMEOUT_SEC = 30;

    protected static final String COLONNES =
            "id, exerciceFiscal, departement, projetId, libelle, grandChantier, "
        + "chapitre, section, programme, pouvoir, secteur, entite, "
        + "ttAllocations, alineaId, dureeProjet, bailleur, activite, importedBy, coutAnnuel, projetNomYear";

    private static final String TABLE_PROJETS = "projets";
    private static final String COLONNES_ALINEA_PROJETS =
            "id, projetId, exerciceFiscal, alinea, activite, montantAlloue, "
        + "bailleurId AS bailleur, importedBy";

    private static final String PROJET_RENSEIGNE =
            "projetId IS NOT NULL AND projetId <> ''";

    private static final Pattern CODE_ENTITE = Pattern.compile("\\d{4}");

    protected final DataSource dataSource;
    private final ActiviteData activiteData = new ActiviteData();

    public InvestissementDataOther() {
        this(DatabaseConnection.getInstance().getDataSource());
    }

    public InvestissementDataOther(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    public List<ActiviteMontant> findActivitesDuProjet(String projetId) {

        if (estVide(projetId)) {
            return new ArrayList<>();
        }

        try {
            List<ActiviteMontant> activites =
                    activiteData.listerParProjet(projetId.trim());

            return activites == null ? new ArrayList<>() : activites;

        } catch (IllegalArgumentException e) {
            LOGGER.warning("findActivitesDuProjet : projetId invalide ("
                    + e.getMessage() + ")");
            return new ArrayList<>();
        }
    }

    public ActiviteMontant trouverActiviteDuProjet(
            String projetId, String nomActivite) {

        if (estVide(projetId) || estVide(nomActivite)) {
            return null;
        }

        String nom = nomActivite.trim();

        for (ActiviteMontant activite : findActivitesDuProjet(projetId)) {
            if (activite.getNom() != null
                    && activite.getNom().trim().equalsIgnoreCase(nom)) {
                return activite;
            }
        }

        return null;
    }

    public Investissement findById(int id) {
        if (id <= 0) return null;

        Investissement inv = premier("findById ID=" + id,
                "SELECT " + COLONNES + " FROM " + TABLE + " WHERE id = ?",
                ps -> ps.setInt(1, id),
                InvestissementDataOther::mapperInvestissement);

        if (inv != null) {
            List<BailleurMontant> lignes =
                    findLignesProjet(inv.getProjetId(), inv.getExerciceFiscal());
            if (!lignes.isEmpty()) {
                inv.setBailleursMontants(lignes);
            }
        }
        return inv;
    }

    public List<BailleurMontant> findLignesProjet(String projetId, String exerciceFiscal) {
        if (estVide(projetId) || estVide(exerciceFiscal)) {
            return new ArrayList<>();
        }

        return lister("findLignesProjet",
                "SELECT alineaId, activite, bailleur, ttAllocations FROM " + TABLE
              + " WHERE projetId = ? AND exerciceFiscal = ?"
              + " AND bailleur IS NOT NULL AND bailleur <> '' ORDER BY id",
                ps -> {
                    ps.setString(1, projetId.trim());
                    ps.setString(2, exerciceFiscal.trim());
                },
                rs -> {
                    BailleurMontant bm = new BailleurMontant(
                            rs.getString("bailleur"),
                            rs.getLong("ttAllocations"));
                    bm.setAlineaNum(rs.getInt("alineaId"));
                    bm.setActivite(rs.getString("activite"));
                    return bm;
                });
    }

    public List<Investissement> findAll() {
        List<Investissement> liste = lister("findAll",
                "SELECT " + COLONNES + " FROM " + TABLE + " ORDER BY id",
                null,
                InvestissementDataOther::mapperInvestissement);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findByExercice(String exercice) {
        if (estVide(exercice)) return new ArrayList<>();

        List<Investissement> liste = lister("findByExercice",
                "SELECT " + COLONNES + " FROM " + TABLE
            + " WHERE exerciceFiscal = ? ORDER BY id",
                ps -> ps.setString(1, exercice.trim()),
                InvestissementDataOther::mapperInvestissement);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findAllAlineas() {
        List<Investissement> liste = lister("findAllAlineas",
                "SELECT " + COLONNES + " FROM " + TABLE
            + " WHERE alineaId > 0 AND " + PROJET_RENSEIGNE
            + " ORDER BY projetId, exerciceFiscal, alineaId",
                null,
                InvestissementDataOther::mapperInvestissement);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findAllProjectContexts() {
        return lister("findAllProjectContexts",
                "SELECT projetId, exerciceFiscal, entite FROM " + TABLE
            + " WHERE alineaId > 0 AND " + PROJET_RENSEIGNE
            + " ORDER BY projetId, exerciceFiscal, alineaId",
                null,
                rs -> {
                    Investissement investissement = new Investissement();
                    investissement.setProjetId(rs.getString("projetId"));
                    investissement.setExerciceFiscal(rs.getString("exerciceFiscal"));
                    investissement.setEntite(rs.getInt("entite"));
                    return investissement;
                });
    }

    public List<Investissement> findProjetsDistincts() {
        List<Investissement> liste = lister("findProjetsDistincts",
                "SELECT MIN(id) AS id, projetId, MAX(libelle) AS libelle, exerciceFiscal, "
            + "MAX(activite) AS activite, MAX(grandChantier) AS grandChantier, "
            + "MAX(entite) AS entite, MAX(secteur) AS secteur, MAX(pouvoir) AS pouvoir, "
            + "MAX(departement) AS departement, MAX(bailleur) AS bailleur, "
            + "MAX(importedBy) AS importedBy "
            + "FROM " + TABLE + " WHERE " + PROJET_RENSEIGNE
            + " GROUP BY projetId, exerciceFiscal "
            + "ORDER BY exerciceFiscal DESC, projetId",
                null,
                InvestissementDataOther::mapperProjetDistinct);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findByCriteres(
            String exercice,
            String pouvoir,
            String secteur,
            String entite,
            String bailleur) {

        StringBuilder sql = new StringBuilder(
                "SELECT " + COLONNES + " FROM " + TABLE + " WHERE 1=1");

        List<Object> params = new ArrayList<>();

        ajouterFiltresCriteres(
                sql, params, exercice, pouvoir, secteur, entite);

        if (!estVide(bailleur)) {
            sql.append(" AND bailleur = ?");
            params.add(bailleur.trim());
        }

        sql.append(" ORDER BY exerciceFiscal DESC, projetId, id ASC");

        List<Investissement> lignesBrutes = lister("findByCriteres",
                sql.toString(),
                ps -> lierParametres(ps, params),
                InvestissementDataOther::mapperInvestissement);

        Map<String, Investissement> parProjetExercice = new LinkedHashMap<>();
        for (Investissement ligne : lignesBrutes) {
            if (ligne == null) continue;
            String cle = safeCleProjetExercice(ligne);
            Investissement cible = parProjetExercice.get(cle);
            if (cible == null) {
                cible = new Investissement();
                cible.setId(ligne.getId());
                cible.setExerciceFiscal(ligne.getExerciceFiscal());
                cible.setDepartement(ligne.getDepartement());
                cible.setProjetId(ligne.getProjetId());
                cible.setLibelle(ligne.getLibelle());
                cible.setGrandChantier(ligne.getGrandChantier());
                cible.setChapitre(ligne.getChapitre());
                cible.setSection(ligne.getSection());
                cible.setProgramme(ligne.getProgramme());
                cible.setPouvoir(ligne.getPouvoir());
                cible.setSecteur(ligne.getSecteur());
                cible.setEntite(ligne.getEntite());
                cible.setAlineaId(ligne.getAlineaId());
                cible.setDureeProjet(ligne.getDureeProjet());
                cible.setActivite(ligne.getActivite());
                cible.setImportedBy(ligne.getImportedBy());
                cible.setCoutAnnuel(ligne.getCoutAnnuel());
                cible.setProjetNomYear(!estVide(ligne.getProjetNomYear())
                        ? ligne.getProjetNomYear()
                        : cible.construireProjetNomYear());
                cible.setTtAllocations(0L);
                parProjetExercice.put(cle, cible);
            }

            long montantLigne = ligne.getTtAllocations();
            cible.setTtAllocations(cible.getTtAllocations() + montantLigne);

            if (ligne.getBailleursMontants() != null && !ligne.getBailleursMontants().isEmpty()) {
                for (BailleurMontant sourceBm : ligne.getBailleursMontants()) {
                    if (sourceBm == null || estVide(sourceBm.getSigleBailleur())) continue;
                    BailleurMontant bm = new BailleurMontant(
                            sourceBm.getSigleBailleur().trim(),
                            sourceBm.getMontant() > 0 ? sourceBm.getMontant() : montantLigne);
                    bm.setActivite(sourceBm.getActivite() != null ? sourceBm.getActivite() : ligne.getActivite());
                    bm.setAlineaNum(sourceBm.getAlineaNum() > 0 ? sourceBm.getAlineaNum() : ligne.getAlineaId());
                    cible.getBailleursMontants().add(bm);
                }
            }
        }

        return new ArrayList<>(parProjetExercice.values());
    }

    public List<Investissement> findAlineasParProjet(
            String projetId,
            String exerciceFiscal) {

        if (estVide(projetId) || estVide(exerciceFiscal)) {
            return new ArrayList<>();
        }

        List<Investissement> liste = lister("findAlineasParProjet",
                "SELECT " + COLONNES + " FROM " + TABLE
            + " WHERE projetId = ? AND exerciceFiscal = ? AND alineaId > 0"
            + " ORDER BY alineaId",
                ps -> {
                    ps.setString(1, projetId.trim());
                    ps.setString(2, exerciceFiscal.trim());
                },
                InvestissementDataOther::mapperInvestissement);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findAlineasByCriteres(
            String exercice,
            String pouvoir,
            String secteur,
            String entite,
            String projetId) {

        if (!estVide(projetId) && !estVide(exercice)) {
            List<Investissement> depuisProjets =
                    findAlineasDepuisProjetsFiltres(exercice, projetId);

            if (!depuisProjets.isEmpty()) {
                return depuisProjets;
            }
        }

        StringBuilder sql = new StringBuilder(
                "SELECT " + COLONNES + " FROM " + TABLE
            + " WHERE alineaId > 0");

        List<Object> params = new ArrayList<>();

        ajouterFiltresCriteres(
                sql, params, exercice, pouvoir, secteur, entite);

        if (!estVide(projetId)) {
            sql.append(" AND projetId = ?");
            params.add(projetId.trim());
        }

        sql.append(" ORDER BY projetId, alineaId");

        List<Investissement> liste = lister("findAlineasByCriteres (investissements)",
                sql.toString(),
                ps -> lierParametres(ps, params),
                InvestissementDataOther::mapperInvestissement);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findAlineasDepuisProjetsFiltres(
            String exercice,
            String projetId) {

        if (estVide(exercice) || estVide(projetId)) {
            return new ArrayList<>();
        }

        List<Investissement> liste = lister("findAlineasDepuisProjetsFiltres",
                "SELECT " + COLONNES_ALINEA_PROJETS
            + " FROM " + TABLE_PROJETS
            + " WHERE projetId = ? AND exerciceFiscal = ? ORDER BY alinea",
                ps -> {
                    ps.setString(1, projetId.trim());
                    ps.setString(2, exercice.trim());
                },
                InvestissementDataOther::mapperAlineaProjets);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public List<Investissement> findAlineasDepuisProjets(String exercice) {
        if (estVide(exercice)) return new ArrayList<>();

        List<Investissement> liste = lister("findAlineasDepuisProjets",
                "SELECT projetId, MAX(activite) AS activite, "
            + "MAX(bailleurId) AS bailleur, "
            + "MIN(exerciceFiscal) AS exerciceFiscal "
            + "FROM " + TABLE_PROJETS
            + " WHERE exerciceFiscal = ? "
            + "GROUP BY projetId ORDER BY projetId",
                ps -> ps.setString(1, exercice.trim()),
                InvestissementDataOther::mapperResumeProjets);

        for (Investissement inv : liste) {
            chargerBailleursPourInvestissement(inv);
        }
        return liste;
    }

    public Investissement findAlineaAvecFallback(
            String projetId,
            String exercice,
            String alinea) {

        if (estVide(projetId) || estVide(exercice) || estVide(alinea)) {
            return null;
        }

        Investissement depuisProjets = premier(
                "findAlineaAvecFallback (projets)",
                "SELECT " + COLONNES_ALINEA_PROJETS
            + " FROM " + TABLE_PROJETS
            + " WHERE projetId = ? AND exerciceFiscal = ? "
            + "AND alinea = ? LIMIT 1",
                ps -> {
                    ps.setString(1, projetId.trim());
                    ps.setString(2, exercice.trim());
                    ps.setString(3, alinea.trim());
                },
                InvestissementDataOther::mapperAlineaProjets);

        if (depuisProjets != null) {
            chargerBailleursPourInvestissement(depuisProjets);
            return depuisProjets;
        }

        Integer alineaInt = tryParseInt(alinea);
        if (alineaInt == null) return null;

        Investissement inv = findAlineaDansInvestissements(projetId, exercice, alineaInt);
        if (inv != null) {
            chargerBailleursPourInvestissement(inv);
        }
        return inv;
    }

    public Investissement findAlineaDansInvestissements(
            String projetId,
            String exercice,
            int alineaId) {

        if (estVide(projetId) || estVide(exercice)) return null;

        Investissement inv = premier("findAlineaDansInvestissements",
                "SELECT " + COLONNES + " FROM " + TABLE
            + " WHERE projetId = ? AND exerciceFiscal = ? "
            + "AND alineaId = ? LIMIT 1",
                ps -> {
                    ps.setString(1, projetId.trim());
                    ps.setString(2, exercice.trim());
                    ps.setInt(3, alineaId);
                },
                InvestissementDataOther::mapperInvestissement);

        if (inv != null) {
            chargerBailleursPourInvestissement(inv);
        }
        return inv;
    }

    public List<String> findDistinctExercices() {
        return listerChaines("findDistinctExercices",
                "SELECT DISTINCT exerciceFiscal FROM " + TABLE
            + " WHERE exerciceFiscal IS NOT NULL AND exerciceFiscal <> ''"
            + " ORDER BY exerciceFiscal DESC",
                null);
    }

    public List<String> getDistinctExercices() {
        return findDistinctExercices();
    }

    public List<String> findDistinctExercicesByEntite(String entiteCode) {
        String code = codeEntiteValide(entiteCode);
        Integer entiteInt = tryParseInt(code);
        if (code == null || entiteInt == null) {
            return new ArrayList<>();
        }

        return listerChaines("findDistinctExercicesByEntite",
                "SELECT DISTINCT exerciceFiscal FROM " + TABLE
            + " WHERE exerciceFiscal IS NOT NULL AND exerciceFiscal <> ''"
            + " AND entite = ? ORDER BY exerciceFiscal DESC",
                ps -> ps.setInt(1, entiteInt));
    }

    public String findExerciceFiscalByProjetId(String projetId) {
        if (estVide(projetId)) return null;

        return premier("findExerciceFiscalByProjetId",
                "SELECT exerciceFiscal FROM " + TABLE
            + " WHERE projetId = ? ORDER BY exerciceFiscal DESC LIMIT 1",
                ps -> ps.setString(1, projetId.trim()),
                rs -> nettoyer(rs.getString(1)));
    }

    public List<String> findDistinctGrandsChantiers() {
        return listerChaines("findDistinctGrandsChantiers",
                "SELECT DISTINCT grandChantier FROM " + TABLE
            + " WHERE grandChantier IS NOT NULL AND grandChantier <> ''"
            + " ORDER BY grandChantier",
                null);
    }

    public List<String> getDistinctGrandsChantiers() {
        return findDistinctGrandsChantiers();
    }

    public List<Integer> findDistinctPouvoirs(String exercice) {
        if (estVide(exercice)) return new ArrayList<>();

        return lister("findDistinctPouvoirs",
                "SELECT DISTINCT pouvoir FROM " + TABLE
            + " WHERE exerciceFiscal = ? AND pouvoir > 0 ORDER BY pouvoir",
                ps -> ps.setString(1, exercice.trim()),
                rs -> rs.getInt(1));
    }

    public List<Integer> findDistinctSecteurs(String exercice) {
        if (estVide(exercice)) return new ArrayList<>();

        return lister("findDistinctSecteurs",
                "SELECT DISTINCT secteur FROM " + TABLE
            + " WHERE exerciceFiscal = ? AND secteur > 0 ORDER BY secteur",
                ps -> ps.setString(1, exercice.trim()),
                rs -> rs.getInt(1));
    }

    public List<String> findDistinctEntites() {
        return lister("findDistinctEntites",
                "SELECT DISTINCT entite FROM " + TABLE
            + " WHERE entite > 0 ORDER BY entite",
                null,
                InvestissementDataOther::mapperCodeEntite);
    }

    public List<String> getDistinctEntites() {
        return findDistinctEntites();
    }

    public List<String> findDistinctEntites(String exercice) {
        if (estVide(exercice)) return new ArrayList<>();

        return lister("findDistinctEntites(exercice)",
                "SELECT DISTINCT entite FROM " + TABLE
            + " WHERE entite > 0 AND exerciceFiscal = ? ORDER BY entite",
                ps -> ps.setString(1, exercice.trim()),
                InvestissementDataOther::mapperCodeEntite);
    }

    public List<AbstractMap.SimpleEntry<String, String>> findDistinctProjetsSimples() {
        return lister("findDistinctProjetsSimples",
                "SELECT projetId, MAX(libelle) AS libelle FROM " + TABLE
            + " WHERE " + PROJET_RENSEIGNE
            + " GROUP BY projetId ORDER BY projetId",
                null,
                rs -> new AbstractMap.SimpleEntry<>(
                        rs.getString("projetId"),
                        rs.getString("libelle")));
    }

    public Map<String, String> findAllProjetsWithExercice() {
        return versMap(lister("findAllProjetsWithExercice",
                "SELECT projetId, MAX(exerciceFiscal) AS exercice FROM "
            + TABLE + " WHERE " + PROJET_RENSEIGNE
            + " GROUP BY projetId ORDER BY projetId",
                null,
                InvestissementDataOther::mapperProjetExercice));
    }

    public Map<String, String> findAllProjetsWithExerciceByEntite(
            String entiteCode) {

        String code = codeEntiteValide(entiteCode);
        Integer entiteInt = tryParseInt(code);

        if (code == null || entiteInt == null) {
            return new LinkedHashMap<>();
        }

        return versMap(lister("findAllProjetsWithExerciceByEntite",
                "SELECT projetId, MAX(exerciceFiscal) AS exercice FROM "
            + TABLE + " WHERE " + PROJET_RENSEIGNE
            + " AND entite = ? AND LEFT(projetId, 4) = ?"
            + " GROUP BY projetId ORDER BY projetId",
                ps -> {
                    ps.setInt(1, entiteInt);
                    ps.setString(2, code);
                },
                InvestissementDataOther::mapperProjetExercice));
    }

    public List<FicheRetourFormContext.ProjetPipOption> findDistinctProjets() {
        return lister("findDistinctProjets",
                "SELECT DISTINCT projetId, libelle FROM " + TABLE
            + " WHERE " + PROJET_RENSEIGNE
            + " ORDER BY projetId",
                null,
                InvestissementDataOther::mapperProjetPip);
    }

    public List<FicheRetourFormContext.ProjetPipOption>
            findDistinctProjetsByEntite(String entiteCode) {

        String code = codeEntiteValide(entiteCode);
        Integer entiteInt = tryParseInt(code);

        if (code == null || entiteInt == null) {
            return new ArrayList<>();
        }

        return lister(
                "findDistinctProjetsByEntite",
                "SELECT DISTINCT projetId, libelle FROM " + TABLE
            + " WHERE " + PROJET_RENSEIGNE
            + " AND entite = ? AND LEFT(projetId, 4) = ?"
            + " ORDER BY projetId",
                ps -> {
                    ps.setInt(1, entiteInt);
                    ps.setString(2, code);
                },
                InvestissementDataOther::mapperProjetPip);
    }

    public List<FicheRetourFormContext.ProjetPipOption>
            findDistinctProjetsByEntiteEtExercice(
                    String entiteCode,
                    String exercice) {

        Integer entiteInt = tryParseInt(entiteCode);
        if (entiteInt == null) return new ArrayList<>();

        boolean avecExercice = !estVide(exercice);
        String sql = "SELECT DISTINCT projetId, libelle FROM " + TABLE
                + " WHERE " + PROJET_RENSEIGNE + " AND entite = ?"
                + (avecExercice ? " AND exerciceFiscal = ?" : "")
                + " ORDER BY projetId";

        return lister("findDistinctProjetsByEntiteEtExercice",
                sql,
                ps -> {
                    ps.setInt(1, entiteInt);
                    if (avecExercice) {
                        ps.setString(2, exercice.trim());
                    }
                },
                InvestissementDataOther::mapperProjetPip);
    }

    public List<FicheRetourFormContext.ProjetPipOption>
            findDistinctProjetsByEntiteEtFiop(
                    String entiteCode,
                    String typeFiop) {

        Integer entiteInt = tryParseInt(entiteCode);
        if (entiteInt == null) return new ArrayList<>();

        boolean avecFiop = !estVide(typeFiop);
        String sql = "SELECT DISTINCT i.projetId, i.libelle FROM "
                + TABLE + " i "
                + (avecFiop
                        ? "INNER JOIN fiop_montants fm "
                        + "ON fm.projet_id = i.projetId "
                        : "")
                + "WHERE i.projetId IS NOT NULL AND i.projetId <> '' "
                + "AND i.entite = ?"
                + (avecFiop ? " AND fm.type_fiop = ?" : "")
                + " ORDER BY i.projetId";

        return lister("findDistinctProjetsByEntiteEtFiop",
                sql,
                ps -> {
                    ps.setInt(1, entiteInt);
                    if (avecFiop) {
                        ps.setString(2, typeFiop.trim());
                    }
                },
                InvestissementDataOther::mapperProjetPip);
    }

    private void chargerBailleursPourInvestissement(Investissement inv) {
        if (inv != null && !estVide(inv.getProjetId()) && !estVide(inv.getExerciceFiscal())) {
            List<BailleurMontant> bmList = findLignesProjet(inv.getProjetId(), inv.getExerciceFiscal());
            if (bmList != null && !bmList.isEmpty()) {
                inv.setBailleursMontants(bmList);
            }
        }
    }

  protected static Investissement mapperInvestissement(ResultSet rs)
            throws SQLException {
        Investissement inv = new Investissement();
        inv.setId(rs.getInt("id"));
        inv.setExerciceFiscal(rs.getString("exerciceFiscal"));
        inv.setDepartement(rs.getString("departement"));
        inv.setProjetId(rs.getString("projetId"));
        inv.setLibelle(rs.getString("libelle"));
        inv.setGrandChantier(rs.getString("grandChantier"));
        inv.setChapitre(rs.getInt("chapitre"));
        inv.setSection(rs.getInt("section"));
        inv.setProgramme(rs.getInt("programme"));
        inv.setPouvoir(rs.getInt("pouvoir"));
        inv.setSecteur(rs.getInt("secteur"));
        inv.setEntite(rs.getInt("entite"));
        inv.setTtAllocations(rs.getLong("ttAllocations"));
        inv.setAlineaId(rs.getInt("alineaId"));
        inv.setDureeProjet(rs.getString("dureeProjet"));

        String bailleurLegacy = rs.getString("bailleur");
        if (bailleurLegacy != null && !bailleurLegacy.isBlank()) {
            inv.ajouterBailleurMontant(bailleurLegacy, rs.getLong("ttAllocations"));
        }

        inv.setActivite(rs.getString("activite"));
        inv.setImportedBy(rs.getString("importedBy"));
        inv.setCoutAnnuel(rs.getLong("coutAnnuel"));
        String nomYear = rs.getString("projetNomYear");
        inv.setProjetNomYear(!estVide(nomYear) ? nomYear : inv.construireProjetNomYear());
        return inv;
    }
    private static Investissement mapperProjetDistinct(ResultSet rs)
            throws SQLException {

        Investissement inv = new Investissement();

        inv.setId(rs.getInt("id"));
        inv.setProjetId(rs.getString("projetId"));
        inv.setLibelle(rs.getString("libelle"));
        inv.setExerciceFiscal(rs.getString("exerciceFiscal"));
        inv.setActivite(rs.getString("activite"));
        inv.setGrandChantier(rs.getString("grandChantier"));
        inv.setEntite(rs.getInt("entite"));
        inv.setSecteur(rs.getInt("secteur"));
        inv.setPouvoir(rs.getInt("pouvoir"));
        inv.setDepartement(rs.getString("departement"));

        String bailleurLegacy = rs.getString("bailleur");
        if (bailleurLegacy != null && !bailleurLegacy.isBlank()) {
            inv.ajouterBailleurMontant(bailleurLegacy, 0);
        }

        inv.setImportedBy(rs.getString("importedBy"));
        return inv;
    }

    private static String safeCleProjetExercice(Investissement inv) {
        String pid = inv.getProjetId() == null ? "" : inv.getProjetId().trim();
        String ex  = inv.getExerciceFiscal() == null ? "" : inv.getExerciceFiscal().trim();
        return pid + "##" + ex;
    }

    public static Investissement mapperTotalProjetAvecBailleur(ResultSet rs)
            throws SQLException {

        Investissement inv = new Investissement();

        inv.setId(rs.getInt("id"));
        inv.setProjetId(rs.getString("projetId"));
        inv.setLibelle(rs.getString("libelle"));
        inv.setExerciceFiscal(rs.getString("exerciceFiscal"));
        inv.setGrandChantier(rs.getString("grandChantier"));
        inv.setEntite(rs.getInt("entite"));
        inv.setSecteur(rs.getInt("secteur"));
        inv.setPouvoir(rs.getInt("pouvoir"));
        inv.setDepartement(rs.getString("departement"));
        inv.setProjetNomYear(rs.getString("projetNomYear"));
        String bailleurLegacy = rs.getString("bailleur");
        long totalAlloc = rs.getLong("ttAllocations");
        if (bailleurLegacy != null && !bailleurLegacy.isBlank()) {
            inv.ajouterBailleurMontant(bailleurLegacy, totalAlloc);
        }

        inv.setTtAllocations(totalAlloc);
        return inv;
    }

    private static Investissement mapperAlineaProjets(ResultSet rs)
            throws SQLException {

        Investissement inv = new Investissement();

        inv.setId(rs.getInt("id"));
        inv.setProjetId(rs.getString("projetId"));
        inv.setExerciceFiscal(rs.getString("exerciceFiscal"));

        String activite = rs.getString("activite");
        inv.setLibelle(activite);
        inv.setActivite(activite);

        String bailleurLegacy = rs.getString("bailleur");
        long montantAlloue = rs.getLong("montantAlloue");
        if (bailleurLegacy != null && !bailleurLegacy.isBlank()) {
            inv.ajouterBailleurMontant(bailleurLegacy, montantAlloue);
        }

        inv.setImportedBy(rs.getString("importedBy"));
        inv.setTtAllocations(montantAlloue);

        Integer alinea = tryParseInt(rs.getString("alinea"));
        inv.setAlineaId(alinea != null ? alinea : 0);

        return inv;
    }

    private static Investissement mapperResumeProjets(ResultSet rs)
            throws SQLException {

        Investissement inv = new Investissement();

        inv.setProjetId(rs.getString("projetId"));

        String activite = rs.getString("activite");
        inv.setLibelle(activite);
        inv.setActivite(activite);

        String bailleurLegacy = rs.getString("bailleur");
        if (bailleurLegacy != null && !bailleurLegacy.isBlank()) {
            inv.ajouterBailleurMontant(bailleurLegacy, 0);
        }

        inv.setExerciceFiscal(rs.getString("exerciceFiscal"));
        inv.setProjetNomYear(rs.getString("projetNomYear"));
        return inv;
    }

    private static FicheRetourFormContext.ProjetPipOption mapperProjetPip(
            ResultSet rs) throws SQLException {

        String projetId = rs.getString("projetId");
        String libelle = rs.getString("libelle");

        return new FicheRetourFormContext.ProjetPipOption(
                projetId, libelle, libelle);
    }

    private static Map.Entry<String, String> mapperProjetExercice(
            ResultSet rs) throws SQLException {

        String projetId = nettoyer(rs.getString("projetId"));
        if (estVide(projetId)) return null;

        return new AbstractMap.SimpleEntry<>(
                projetId,
                nettoyer(rs.getString("exercice")));
    }

    private static String mapperCodeEntite(ResultSet rs)
            throws SQLException {
        int valeur = rs.getInt(1);
        return rs.wasNull()
                ? null
                : String.format(Locale.ROOT, "%04d", valeur);
    }

    @FunctionalInterface
    private interface LieurParametres {
        void lier(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    private interface MapperLigne<T> {
        T mapper(ResultSet rs) throws SQLException;
    }

    private <T> List<T> lister(
            String contexte,
            String sql,
            LieurParametres lieur,
            MapperLigne<T> mapper) {

        List<T> resultat = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);

            if (lieur != null) {
                lieur.lier(ps);
            }

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    T element = mapper.mapper(rs);
                    if (element != null) {
                        resultat.add(element);
                    }
                }
            }

            LOGGER.finest(() -> "SQL OK " + contexte
                    + " → " + resultat.size() + " ligne(s)");

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur SQL " + contexte, e);
        }

        return resultat;
    }

    private <T> T premier(
            String contexte,
            String sql,
            LieurParametres lieur,
            MapperLigne<T> mapper) {

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setQueryTimeout(QUERY_TIMEOUT_SEC);

            if (lieur != null) {
                lieur.lier(ps);
            }

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapper.mapper(rs);
                }
            }

        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur SQL " + contexte, e);
        }

        return null;
    }

    private List<String> listerChaines(
            String contexte,
            String sql,
            LieurParametres lieur) {

        return lister(contexte, sql, lieur, rs -> {
            String valeur = nettoyer(rs.getString(1));
            return estVide(valeur) ? null : valeur;
        });
    }

   private static Map<String, String> versMap(
        List<? extends Map.Entry<String, String>> entrees) {

    Map<String, String> map = new LinkedHashMap<>();

    if (entrees == null) {
        return map;
    }

    for (Map.Entry<String, String> e : entrees) {
        if (e != null && e.getKey() != null) {
            map.put(e.getKey(), e.getValue());
        }
    }

    return map;
}
    private static void lierParametres(
            PreparedStatement ps,
            List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    private static void ajouterFiltresCriteres(
            StringBuilder sql,
            List<Object> params,
            String exercice,
            String pouvoir,
            String secteur,
            String entite) {

        if (!estVide(exercice)) {
            sql.append(" AND exerciceFiscal = ?");
            params.add(exercice.trim());
        }

        Integer pouvoirInt = tryParseInt(pouvoir);
        if (pouvoirInt != null) {
            sql.append(" AND pouvoir = ?");
            params.add(pouvoirInt);
        }

        Integer secteurInt = tryParseInt(secteur);
        if (secteurInt != null) {
            sql.append(" AND secteur = ?");
            params.add(secteurInt);
        }

        Integer entiteInt = tryParseInt(entite);
        if (entiteInt != null) {
            sql.append(" AND entite = ?");
            params.add(entiteInt);
        }
    }

    protected static boolean estVide(String s) {
        return s == null || s.isBlank();
    }

    protected static String nettoyer(String s) {
        return s == null ? null : s.trim();
    }

    protected static Integer tryParseInt(String s) {
        if (s == null) return null;
        try {
            return Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String codeEntiteValide(String entiteCode) {
        if (estVide(entiteCode)) return null;
        String code = entiteCode.trim();
        return CODE_ENTITE.matcher(code).matches()
                ? code
                : null;
    }
}
