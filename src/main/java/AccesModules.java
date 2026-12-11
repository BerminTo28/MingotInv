import java.util.LinkedHashMap;
import java.util.Map;

public class AccesModules {

    private int coutAnnuelActiviteAccess;
    private int dashboardProjets;
    private int nomProjetAccess;
    private int projetsAccess;
    private int investissementsAccess;
    private int technicienDossiersAccess;
    private int reamenagementsAccess;
    private int rapportsAccess;
    private int analysesAccess;
    private int contratAccess;
    private int bailleursAccess;
    private int ministeresAccess;
    private int departementsAccess;
    private int mapHaitiAccess;
    private int tableauDonneesAccess;
    private int moduleTCDAccess;
    private int modulePrevisionsAccess;
    private int modulePerformancesTechniciensAccess;
    private int activitesAccess;
    private int moduleMessagerie;
    private int moduleRapportsReamenagements;
    private int moduleFinancementExterne;
    private int moduleGuideConformite;
    private int moduleFicheRetour;
    private int moduleLoadtz;
    private int moduleAssignations;
    private int moduleThemeAccess;
    private int moduleRapportDasip;
    private int moduleRapportActivites;
    private int moduleDepartements;
    private int moduleMinisteres;

    public int getModuleRapportActivites() { return moduleRapportActivites; }
    public void setModuleRapportActivites(int moduleRapportActivites) { this.moduleRapportActivites = moduleRapportActivites; }

public int getModuleRapportDasipAccess() { return moduleRapportDasip; }
public void setModuleRapportDasipAccess(int v) { this.moduleRapportDasip = v; }
  

    public int getCoutAnnuelActiviteAccess() { return coutAnnuelActiviteAccess; }
    public void setCoutAnnuelActiviteAccess(int v) { this.coutAnnuelActiviteAccess = v; }

    public int getDashboardAccess() { return dashboardProjets; }
    public void setDashboardAccess(int v) { this.dashboardProjets = v; }

    public int getNomProjetAccess() { return nomProjetAccess; }
    public void setNomProjetAccess(int v) { this.nomProjetAccess = v; }

    public int getProjetsAccess() { return projetsAccess; }
    public void setProjetsAccess(int v) { this.projetsAccess = v; }

    public int getInvestissementsAccess() { return investissementsAccess; }
    public void setInvestissementsAccess(int v) { this.investissementsAccess = v; }

    public int getTechnicienDossiersAccess() { return technicienDossiersAccess; }
    public void setTechnicienDossiersAccess(int v) { this.technicienDossiersAccess = v; }

    public int getReamenagementsAccess() { return reamenagementsAccess; }
    public void setReamenagementsAccess(int v) { this.reamenagementsAccess = v; }

    public int getRapportsAccess() { return rapportsAccess; }
    public void setRapportsAccess(int v) { this.rapportsAccess = v; }

    public int getAnalysesAccess() { return analysesAccess; }
    public void setAnalysesAccess(int v) { this.analysesAccess = v; }

public int getModuleDepartementAccess() { return moduleDepartements; }
public void setModuleDepartementAccess(int v) { this.moduleDepartements = v; }


    public int getContratAccess() { return contratAccess; }
    public void setContratAccess(int v) { this.contratAccess = v; }

    public int getBailleursAccess() { return bailleursAccess; }
    public void setBailleursAccess(int v) { this.bailleursAccess = v; }

    public int getMinisteresAccess() { return ministeresAccess; }
    public void setMinisteresAccess(int v) { this.ministeresAccess = v; }

    public int getDepartementsAccess() { return departementsAccess; }
    public void setDepartementsAccess(int v) { this.departementsAccess = v; }

    public int getModuleMinisteresAccess() { return moduleMinisteres; }
    public void setModuleMinisteresAccess(int v) { this.moduleMinisteres = v; }

    public int getMapHaitiAccess() { return mapHaitiAccess; }
    public void setMapHaitiAccess(int v) { this.mapHaitiAccess = v; }

    public int getTableauDonneesAccess() { return tableauDonneesAccess; }
    public void setTableauDonneesAccess(int v) { this.tableauDonneesAccess = v; }

    public int getModuleTCDAccess() { return moduleTCDAccess; }
    public void setModuleTCDAccess(int v) { this.moduleTCDAccess = v; }

    public int getModulePrevisionsAccess() { return modulePrevisionsAccess; }
    public void setModulePrevisionsAccess(int v) { this.modulePrevisionsAccess = v; }

    public int getModulePerformancesTechniciensAccess() {
        return modulePerformancesTechniciensAccess;
    }
    public void setModulePerformancesTechniciensAccess(int v) {
        this.modulePerformancesTechniciensAccess = v;
    }

    public int getActivitesAccess() { return activitesAccess; }
    public void setActivitesAccess(int v) { this.activitesAccess = v; }

    public int getAccesModuleMessagerie() { return moduleMessagerie; }
    public void setAccesModuleMessagerie(int v) { this.moduleMessagerie = v; }
    public void setAccesModuleMessagerie(boolean v) {
        this.moduleMessagerie = v ? AccesPermissions.PERM_READ : 0;
    }

    public int getModuleRapportsReamenagements() { return moduleRapportsReamenagements; }
    public void setModuleRapportsReamenagements(int v) { this.moduleRapportsReamenagements = v; }

    public int getModuleFinancementExterne() { return moduleFinancementExterne; }
    public void setModuleFinancementExterne(int v) { this.moduleFinancementExterne = v; }

    public int getModuleGuideConformite() { return moduleGuideConformite; }
    public void setModuleGuideConformite(int v) { this.moduleGuideConformite = v; }

    public int getModuleFicheRetour() { return moduleFicheRetour; }
    public void setModuleFicheRetour(int v) { this.moduleFicheRetour = v; }

    public int getModuleLoadtz() { return moduleLoadtz; }
    public void setModuleLoadtz(int v) { this.moduleLoadtz = v; }

    public int getModuleAssignations() { return moduleAssignations; }
    public void setModuleAssignations(int v) { this.moduleAssignations = v; }

    public int getModuleThemeAccess() { return moduleThemeAccess; }
    public void setModuleThemeAccess(int v) { this.moduleThemeAccess = v; }


    public int getAccessForModule(String module) {
        if (module == null) return 0;
        return switch (module.trim().toLowerCase()) {

            case "coutannuelactivite",
                 "cout-annuel-activite",
                 "cout_annuel_activite",
                 "coutannuel",
                 "cout-annuel" ->
                    coutAnnuelActiviteAccess;

            case "projets" -> projetsAccess;
            case "investissements" -> investissementsAccess;
            case "noms" -> nomProjetAccess;

            case "rapportsactivites", "rapports-activites", "rapports_activites" ->
                    moduleRapportActivites;

            case "techniciendossiers", "technicien-dossiers" ->
                    technicienDossiersAccess;

            case "reamenagements" -> reamenagementsAccess;
            case "rapports" -> rapportsAccess;
            case "analyses" -> analysesAccess;
            case "contrat", "contrats" -> contratAccess;
            case "bailleur", "bailleurs" -> bailleursAccess;
            case "ministere", "ministeres", "ministère", "ministères" -> ministeresAccess;
            case "departement", "departements", "département", "départements" -> departementsAccess;
            case "maphaiti" -> mapHaitiAccess;
            case "tableaudonnees" -> tableauDonneesAccess;
            case "moduletcd" -> moduleTCDAccess;
            case "previsions" -> modulePrevisionsAccess;
            case "rapportdasip", "rapport-dasip", "rapport_dasip", "dasip" ->
        moduleRapportDasip;
            case "technicien-performances", "performances" ->
                    modulePerformancesTechniciensAccess;

            case "messagerie", "messages", "message", "chat" ->
                    moduleMessagerie;

            case "rapportsreamenagements", "rapports-reamenagements",
                 "rapports_reamenagements", "rapportsreamenagement" ->
                    moduleRapportsReamenagements;

            case "financementexterne", "financement-externe",
                 "financement_externe", "financement" ->
                    moduleFinancementExterne;

            case "guideconformite", "guide-conformite", "guideconformité" ->
                    moduleGuideConformite;

            case "ficheretour", "fiche-retour", "fichierretour" ->
                    moduleFicheRetour;

            case "loadtz", "loadtzdata", "transferts", "fichiers" ->
                    moduleLoadtz;

            case "assignations", "assignation", "assign", "taches",
                 "tâches", "mestaches", "mes-taches" ->
                    moduleAssignations;

            case "theme", "thème", "parametrestheme",
                 "parametres-theme", "parametres_theme",
                 "parametres-theme-config", "themecustom" ->
                    moduleThemeAccess;

            case "activites", "activités", "activite", "activité" ->
                    activitesAccess;

            case "dashboard", "dashboard-principal", "dashboardprojets" ->
                    dashboardProjets;

            default -> 0;
        };
    }

    public String diagnosticLoadtz() {
    return "Masque Loadtz = " + moduleLoadtz
            + " | Lecture = " + AccesPermissions.has(moduleLoadtz, "read")
            + " | Création = " + AccesPermissions.has(moduleLoadtz, "create")
            + " | Modification = " + AccesPermissions.has(moduleLoadtz, "modify")
            + " | Suppression = " + AccesPermissions.has(moduleLoadtz, "delete");
}
    public Map<String, Integer> snapshot() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("Cout annuel activité", coutAnnuelActiviteAccess);
        m.put("Activités", activitesAccess);
        m.put("Nom du projet", nomProjetAccess);
        m.put("Dashboard", dashboardProjets);
        m.put("Projets", projetsAccess);
        m.put("Investissements", investissementsAccess);
        m.put("Technicien Dossiers", technicienDossiersAccess);
        m.put("Réaménagements", reamenagementsAccess);
        m.put("Rapports", rapportsAccess);
        m.put("Rapports d'activités", moduleRapportActivites);
        m.put("Analyses", analysesAccess);
        m.put("Contrat", contratAccess);
        m.put("Bailleurs", bailleursAccess);
        m.put("Ministères", ministeresAccess);
        m.put("Départements", departementsAccess);
        m.put("MapHaiti", mapHaitiAccess);
        m.put("TableauDonnees", tableauDonneesAccess);
        m.put("ModuleTCD", moduleTCDAccess);
        m.put("Prévisions", modulePrevisionsAccess);
        m.put("Performances Techniciens", modulePerformancesTechniciensAccess);
        m.put("Messagerie", moduleMessagerie);
        m.put("Rapports & Réaménagements", moduleRapportsReamenagements);
        m.put("Financement Externe", moduleFinancementExterne);
        m.put("Guide de Conformité", moduleGuideConformite);
        m.put("Fiche de Retour", moduleFicheRetour);
        m.put("Transferts de fichiers", moduleLoadtz);
        m.put("Assignations de documents", moduleAssignations);
        m.put("Thème (paramètres)", moduleThemeAccess);
        m.put("Rapport DASIP", moduleRapportDasip);
        return m;
    }
}