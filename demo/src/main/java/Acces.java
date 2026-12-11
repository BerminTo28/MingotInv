import java.util.Map;

public class Acces {

    private String idTechnicien;
    private boolean accesConnexion;
    private final AccesModules modules = new AccesModules();

    public static final int PERM_READ   = AccesPermissions.PERM_READ;
    public static final int PERM_CREATE = AccesPermissions.PERM_CREATE;
    public static final int PERM_MODIFY = AccesPermissions.PERM_MODIFY;
    public static final int PERM_DELETE = AccesPermissions.PERM_DELETE;


    public String getIdTechnicien() { return idTechnicien; }
    public void setIdTechnicien(String idTechnicien) { this.idTechnicien = idTechnicien; }

    public boolean isAccesConnexion() { return accesConnexion; }
    public void setAccesConnexion(boolean accesConnexion) { this.accesConnexion = accesConnexion; }


    public AccesModules getModules() { return modules; }


    public boolean hasPermission(String module, String permission) {
        int mask = modules.getAccessForModule(module);
        return AccesPermissions.has(mask, permission);
    }

    public boolean hasRead(String module)   { return hasPermission(module, "read"); }
    public boolean hasCreate(String module) { return hasPermission(module, "create"); }
    public boolean hasModify(String module) { return hasPermission(module, "modify"); }
    public boolean hasDelete(String module) { return hasPermission(module, "delete"); }


    public static Acces creerAdministrateur(String email) {
        Acces acces = new Acces();
        acces.setIdTechnicien(email);
        acces.setAccesConnexion(true);

        AccesModules m = acces.modules;
        int all = AccesPermissions.TOUTES_PERMISSIONS;

        m.setCoutAnnuelActiviteAccess(all);
        m.setDashboardAccess(all);
        m.setNomProjetAccess(all);
        m.setProjetsAccess(all);
        m.setInvestissementsAccess(all);
        m.setTechnicienDossiersAccess(all);
        m.setReamenagementsAccess(all);
        m.setRapportsAccess(all);
        m.setAnalysesAccess(all);
        m.setContratAccess(all);
        m.setBailleursAccess(all);
        m.setMinisteresAccess(all);
        m.setDepartementsAccess(all);
        m.setMapHaitiAccess(all);
        m.setTableauDonneesAccess(all);
        m.setModuleTCDAccess(all);
        m.setModulePrevisionsAccess(all);
        m.setModulePerformancesTechniciensAccess(all);
        m.setActivitesAccess(all);
        m.setAccesModuleMessagerie(all);
        m.setModuleRapportsReamenagements(all);
        m.setModuleFinancementExterne(all);
        m.setModuleGuideConformite(all);
        m.setModuleFicheRetour(all);
        m.setModuleLoadtz(all);
        m.setModuleAssignations(all);
        m.setModuleThemeAccess(all);
        m.setModuleRapportDasipAccess(all);
        m.setModuleDepartementAccess(all);
        m.setModuleMinisteresAccess(all);    
        return acces;
    }
public int getModuleRapportDasipAccess() {
    return modules.getModuleRapportDasipAccess();
}

public void setModuleRapportDasipAccess(int v) {
    modules.setModuleRapportDasipAccess(v);
}
    public String getPermissionsSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("Accès connexion : ").append(accesConnexion).append("\n");
        for (Map.Entry<String, Integer> e : modules.snapshot().entrySet()) {
            sb.append(e.getKey()).append(" : ")
              .append(AccesPermissions.describe(e.getValue()))
              .append("\n");
        }
        return sb.toString();
    }

    public int getCoutAnnuelActiviteAccess() {
        return modules.getCoutAnnuelActiviteAccess();
    }

    public void setCoutAnnuelActiviteAccess(int v) {
        modules.setCoutAnnuelActiviteAccess(v);
    }
    @Deprecated public boolean isActivitesRead()   { return hasRead("activites"); }
    @Deprecated public boolean isActivitesCreate() { return hasCreate("activites"); }
    @Deprecated public boolean isActivitesModify() { return hasModify("activites"); }
    @Deprecated public boolean isActivitesDelete() { return hasDelete("activites"); }

    @Deprecated public boolean isDashboardRead()   { return hasRead("dashboard"); }
    @Deprecated public boolean isDashboardCreate() { return hasCreate("dashboard"); }
    @Deprecated public boolean isDashboardModify() { return hasModify("dashboard"); }
    @Deprecated public boolean isDashboardDelete() { return hasDelete("dashboard"); }

    @Deprecated public boolean isProjetsRead()   { return hasRead("projets"); }
    @Deprecated public boolean isProjetsCreate() { return hasCreate("projets"); }
    @Deprecated public boolean isProjetsModify() { return hasModify("projets"); }
    @Deprecated public boolean isProjetsDelete() { return hasDelete("projets"); }

    @Deprecated public boolean isInvestissementsRead()   { return hasRead("investissements"); }
    @Deprecated public boolean isInvestissementsCreate() { return hasCreate("investissements"); }
    @Deprecated public boolean isInvestissementsModify() { return hasModify("investissements"); }
    @Deprecated public boolean isInvestissementsDelete() { return hasDelete("investissements"); }

    @Deprecated public boolean isCoutAnnuelActiviteRead()   { return hasRead("coutannuelactivite"); }
    @Deprecated public boolean isCoutAnnuelActiviteCreate() { return hasCreate("coutannuelactivite"); }
    @Deprecated public boolean isCoutAnnuelActiviteModify() { return hasModify("coutannuelactivite"); }
    @Deprecated public boolean isCoutAnnuelActiviteDelete() { return hasDelete("coutannuelactivite"); }

    @Deprecated public boolean isTechnicienDossiersRead()   { return hasRead("techniciendossiers"); }
    @Deprecated public boolean isTechnicienDossiersCreate() { return hasCreate("techniciendossiers"); }
    @Deprecated public boolean isTechnicienDossiersModify() { return hasModify("techniciendossiers"); }
    @Deprecated public boolean isTechnicienDossiersDelete() { return hasDelete("techniciendossiers"); }

    @Deprecated public boolean isReamenagementsRead()   { return hasRead("reamenagements"); }
    @Deprecated public boolean isReamenagementsCreate() { return hasCreate("reamenagements"); }
    @Deprecated public boolean isReamenagementsModify() { return hasModify("reamenagements"); }
    @Deprecated public boolean isReamenagementsDelete() { return hasDelete("reamenagements"); }

    @Deprecated public boolean isRapportsRead()   { return hasRead("rapports"); }
    @Deprecated public boolean isRapportsCreate() { return hasCreate("rapports"); }
    @Deprecated public boolean isRapportsModify() { return hasModify("rapports"); }
    @Deprecated public boolean isRapportsDelete() { return hasDelete("rapports"); }

    @Deprecated public boolean isAnalysesRead()   { return hasRead("analyses"); }
    @Deprecated public boolean isAnalysesCreate() { return hasCreate("analyses"); }
    @Deprecated public boolean isAnalysesModify() { return hasModify("analyses"); }
    @Deprecated public boolean isAnalysesDelete() { return hasDelete("analyses"); }

    @Deprecated public boolean isContratRead()   { return hasRead("contrat"); }
    @Deprecated public boolean isContratCreate() { return hasCreate("contrat"); }
    @Deprecated public boolean isContratModify() { return hasModify("contrat"); }
    @Deprecated public boolean isContratDelete() { return hasDelete("contrat"); }

    @Deprecated public boolean isBailleursRead()   { return hasRead("bailleurs"); }
    @Deprecated public boolean isBailleursCreate() { return hasCreate("bailleurs"); }
    @Deprecated public boolean isBailleursModify() { return hasModify("bailleurs"); }
    @Deprecated public boolean isBailleursDelete() { return hasDelete("bailleurs"); }

    @Deprecated public boolean isMinisteresRead()   { return hasRead("ministeres"); }
    @Deprecated public boolean isMinisteresCreate() { return hasCreate("ministeres"); }
    @Deprecated public boolean isMinisteresModify() { return hasModify("ministeres"); }
    @Deprecated public boolean isMinisteresDelete() { return hasDelete("ministeres"); }

    @Deprecated public boolean isDepartementsRead()   { return hasRead("departements"); }
    @Deprecated public boolean isDepartementsCreate() { return hasCreate("departements"); }
    @Deprecated public boolean isDepartementsModify() { return hasModify("departements"); }
    @Deprecated public boolean isDepartementsDelete() { return hasDelete("departements"); }

    @Deprecated public boolean isMapHaitiRead()   { return hasRead("maphaiti"); }
    @Deprecated public boolean isMapHaitiCreate() { return hasCreate("maphaiti"); }
    @Deprecated public boolean isMapHaitiModify() { return hasModify("maphaiti"); }
    @Deprecated public boolean isMapHaitiDelete() { return hasDelete("maphaiti"); }

    @Deprecated public boolean isTableauDonneesRead()   { return hasRead("tableaudonnees"); }
    @Deprecated public boolean isTableauDonneesCreate() { return hasCreate("tableaudonnees"); }
    @Deprecated public boolean isTableauDonneesModify() { return hasModify("tableaudonnees"); }
    @Deprecated public boolean isTableauDonneesDelete() { return hasDelete("tableaudonnees"); }

    @Deprecated public boolean isModuleTCDRead()   { return hasRead("moduletcd"); }
    @Deprecated public boolean isModuleTCDCreate() { return hasCreate("moduletcd"); }
    @Deprecated public boolean isModuleTCDModify() { return hasModify("moduletcd"); }
    @Deprecated public boolean isModuleTCDDelete() { return hasDelete("moduletcd"); }

    @Deprecated public boolean isAccessModulePrevisionsRead()   { return hasRead("previsions"); }
    @Deprecated public boolean isAccessModulePrevisionsCreate() { return hasCreate("previsions"); }
    @Deprecated public boolean isAccessModulePrevisionsModify() { return hasModify("previsions"); }
    @Deprecated public boolean isAccessModulePrevisionsDelete() { return hasDelete("previsions"); }

    @Deprecated public boolean isPerformancesRead()   { return hasRead("technicien-performances"); }
    @Deprecated public boolean isPerformancesCreate() { return hasCreate("technicien-performances"); }
    @Deprecated public boolean isPerformancesModify() { return hasModify("technicien-performances"); }
    @Deprecated public boolean isPerformancesDelete() { return hasDelete("technicien-performances"); }

    @Deprecated public boolean isMessagerieRead()   { return hasRead("messagerie"); }
    @Deprecated public boolean isMessagerieCreate() { return hasCreate("messagerie"); }
    @Deprecated public boolean isMessagerieModify() { return hasModify("messagerie"); }
    @Deprecated public boolean isMessagerieDelete() { return hasDelete("messagerie"); }

    @Deprecated public boolean isRapportsReamenagementsRead()   { return hasRead("rapportsreamenagements"); }
    @Deprecated public boolean isRapportsReamenagementsCreate() { return hasCreate("rapportsreamenagements"); }
    @Deprecated public boolean isRapportsReamenagementsModify() { return hasModify("rapportsreamenagements"); }
    @Deprecated public boolean isRapportsReamenagementsDelete() { return hasDelete("rapportsreamenagements"); }

    @Deprecated public boolean isFinancementExterneRead()   { return hasRead("financementexterne"); }
    @Deprecated public boolean isFinancementExterneCreate() { return hasCreate("financementexterne"); }
    @Deprecated public boolean isFinancementExterneModify() { return hasModify("financementexterne"); }
    @Deprecated public boolean isFinancementExterneDelete() { return hasDelete("financementexterne"); }

    @Deprecated public boolean isGuideConformiteRead()   { return hasRead("guideconformite"); }
    @Deprecated public boolean isGuideConformiteCreate() { return hasCreate("guideconformite"); }
    @Deprecated public boolean isGuideConformiteModify() { return hasModify("guideconformite"); }
    @Deprecated public boolean isGuideConformiteDelete() { return hasDelete("guideconformite"); }

    @Deprecated public boolean isFicheRetourRead()   { return hasRead("ficheretour"); }
    @Deprecated public boolean isFicheRetourCreate() { return hasCreate("ficheretour"); }
    @Deprecated public boolean isFicheRetourModify() { return hasModify("ficheretour"); }
    @Deprecated public boolean isFicheRetourDelete() { return hasDelete("ficheretour"); }

    @Deprecated public boolean isLoadtzRead()   { return hasRead("loadtz"); }
    @Deprecated public boolean isLoadtzCreate() { return hasCreate("loadtz"); }
    @Deprecated public boolean isLoadtzModify() { return hasModify("loadtz"); }
    @Deprecated public boolean isLoadtzDelete() { return hasDelete("loadtz"); }

    @Deprecated public boolean isAssignationsRead()   { return hasRead("assignations"); }
    @Deprecated public boolean isAssignationsCreate() { return hasCreate("assignations"); }
    @Deprecated public boolean isAssignationsModify() { return hasModify("assignations"); }
    @Deprecated public boolean isAssignationsDelete() { return hasDelete("assignations"); }

    @Deprecated public boolean isThemeRead()   { return hasRead("theme"); }
    @Deprecated public boolean isThemeCreate() { return hasCreate("theme"); }
    @Deprecated public boolean isThemeModify() { return hasModify("theme"); }
    @Deprecated public boolean isThemeDelete() { return hasDelete("theme"); }

    @Deprecated public boolean isNomProjetRead()   { return hasRead("noms"); }
    @Deprecated public boolean isNomProjetCreate() { return hasCreate("noms"); }
    @Deprecated public boolean isNomProjetModify() { return hasModify("noms"); }
    @Deprecated public boolean isNomProjetDelete() { return hasDelete("noms"); }

@Deprecated public boolean isRapportDasipRead()   { return hasRead("rapportdasip"); }
@Deprecated public boolean isRapportDasipCreate() { return hasCreate("rapportdasip"); }
@Deprecated public boolean isRapportDasipModify() { return hasModify("rapportdasip"); }
@Deprecated public boolean isRapportDasipDelete() { return hasDelete("rapportdasip"); }

@Deprecated public boolean isRapportActivitesRead()   { return hasRead("rapportactivites"); }
@Deprecated public boolean isRapportActivitesCreate() { return hasCreate("rapportactivites"); }
@Deprecated public boolean isRapportActivitesModify() { return hasModify("rapportactivites"); }
@Deprecated public boolean isRapportActivitesDelete() { return hasDelete("rapportactivites"); }

@Deprecated public boolean isAccesRapportDasip() { return hasRead("rapportdasip"); }

@Deprecated public void setAccesRapportDasip(boolean b) {
    modules.setModuleRapportDasipAccess(b ? PERM_READ : 0);
}

    @Deprecated public boolean isAccesDashboardAccess() { return hasRead("dashboard"); }
    @Deprecated public void setAccesDashboardAccess(boolean b) {
        modules.setDashboardAccess(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesMessagerie() { return hasRead("messagerie"); }
    @Deprecated public void setAccesMessagerie(boolean b) {
        modules.setAccesModuleMessagerie(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesGuideConformite() { return hasRead("guideconformite"); }
    @Deprecated public void setAccesGuideConformite(boolean b) {
        modules.setModuleGuideConformite(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesFicheRetour() { return hasRead("ficheretour"); }
    @Deprecated public void setAccesFicheRetour(boolean b) {
        modules.setModuleFicheRetour(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesLoadtz() { return hasRead("loadtz"); }
    @Deprecated public void setAccesLoadtz(boolean b) {
        modules.setModuleLoadtz(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesRapportsReamenagements() { return hasRead("rapportsreamenagements"); }
    @Deprecated public void setAccesRapportsReamenagements(boolean b) {
        modules.setModuleRapportsReamenagements(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesFinancementExterne() { return hasRead("financementexterne"); }
    @Deprecated public void setAccesFinancementExterne(boolean b) {
        modules.setModuleFinancementExterne(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesAssignations() { return hasRead("assignations"); }
    @Deprecated public void setAccesAssignations(boolean b) {
        modules.setModuleAssignations(b ? PERM_READ : 0);
    }
    @Deprecated public boolean isAccesTheme() { return hasRead("theme"); }
    @Deprecated public void setAccesTheme(boolean b) {
        modules.setModuleThemeAccess(b ? PERM_READ : 0);
    }
}