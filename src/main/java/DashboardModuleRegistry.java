import java.util.List;

public final class DashboardModuleRegistry {

    private DashboardModuleRegistry() {}

    public static final String UI_DASHBOARD_ENDPOINT = "/ui-dashboard";

    public static final List<DashboardModule> MODULES = List.of(
       
               // ✅ Nouveau module : THÈME
        new DashboardModule("THÈME", "🎨",
                "Personnaliser les couleurs de votre interface",
                "/admin/parametres/theme",
                "theme"),
       
       
        new DashboardModule("GESTION DES TECHNICIENS", "👤",
                "Gérer les comptes et les droits des techniciens",
                "/ui-technicien",
                "techniciendossiers"),

        new DashboardModule("RAPPORTS D'ACTIVITÉS", "🗂️",
                "Suivi des rapports d'activités, formations et participations",
                "/ui-rapports-activites",
                "rapports"),



        new DashboardModule("GESTION DES INVESTISSEMENTS", "🏗️",
                "Répertoire et suivi des investissements",
                "/ui-investissements",
                "investissements"),

        new DashboardModule("REAMENAGEMENT DES PROJETS", "📁",
                "Réaménagements budgétaires entre alinéas",
                "/ui-reamenagements",
                "reamenagements"),

        new DashboardModule("ENGAGEMENTS & DÉCAISSEMENTS", "📁",
                "Gestion des engagements, autorisations et décaissements",
                "/ui-projet",
                "projets"),                

        new DashboardModule("TABLEAU DES DONNÉES", "📋",
                "Gestion et suivi des investissements",
                "/tableau-donnees",
                "tableaudonnees"),

        new DashboardModule("RAPPORTS & ANALYSES", "📊",
                "Génération et analyse de rapports budgétaires",
                "/ui-rapports",
                "rapports"),                

        new DashboardModule("DASHBOARD PRINCIPAL", "🏠",
                "Vue synthétique des indicateurs et statistiques",
                UI_DASHBOARD_ENDPOINT,
                "dashboard"),

        new DashboardModule("GRAPHIQUES", "📈",
                "Visualisation graphique des dépenses et programmations",
                "/ui-graphique-web",
                "analyses"),

        new DashboardModule("CARTE GÉOGRAPHIQUE", "🗺️",
                "Répartition spatiale par département",
                "/ui-map-haiti-direct",
                "maphaiti"),

        new DashboardModule("RÉPARTITION PAR ZONE", "📊",
                "Répartition des données par département",
                "/graphique",
                "maphaiti"),

        new DashboardModule("RAPPORTS & RÉAMÉNAGEMENTS", "📑",
                "Rapports consolidés par projet, secteur, entité et année",
                "/ui-rapports-reamenagements",
                "rapportsreamenagements"),

        new DashboardModule("GESTION DES CONTRATS", "📄",
                "Création, modification et suivi des contrats",
                "/ui-contrats",
                "contrat"),

        new DashboardModule("IMPRESSION DES CONTRATS", "🖨️",
                "Aperçu, impression et export PDF des contrats",
                "/contrat-imprimer",
                "contrat"),

        new DashboardModule("RAPPORT DASIP", "📝",
        "Génération et consultation des rapports DASIP",
        "/ui-rapport-dasip",          // ← à remplacer par votre vrai endpoint
        "rapportdasip"),

        new DashboardModule("DOSSIERS TECHNIQUES", "📂",
                "Gestion des dossiers d'analyse technique",
                "/ui-affaires-technicien",
                "projets"),



        new DashboardModule("PRÉVISIONS D'INVESTISSEMENTS", "🔮",
                "Réaliser des prévisions d'investissements",
                "/ui-prevision-web",
                "previsions"),



        new DashboardModule("PERFORMANCES DES TECHNICIENS", "🔄",
                "Explorez le travail des techniciens",
                "/ui-performances-techniciens",
                "performances"),

        new DashboardModule("GUIDE DE CONFORMITÉ", "✅",
                "Fiches d'analyse et de contrôle de conformité",
                "/admin/guide-conformite/list",
                "guideconformite"),

        new DashboardModule("FICHE DE RETOUR", "↩️",
                "Fiches de retour des requêtes rejetées",
                "/admin/fiche-retour/list",
                "ficheretour"),

        new DashboardModule("FINANCEMENT EXTERNE", "💰",
                "Ressources financières extérieures",
                "/handler-ressources-externes",
                "financementexterne"),

        new DashboardModule("MÉMOIRE DES FICHIERS", "🗂️",
                "Gestion et consultation des fichiers Loadtz",
                "/admin/loadtz",
                "loadtz"),

        new DashboardModule("MES ASSIGNATIONS", "📎",
                "Consulter les documents qui m'ont été assignés",
                "/admin/assignations/mes-taches",
                "assignations"),

        new DashboardModule("MESSAGERIE", "💬",
                "Envoyer et recevoir des messages internes",
                "/ui-messagerie",
                "messagerie")


    );
}