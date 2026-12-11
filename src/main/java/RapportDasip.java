
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;


public class RapportDasip {

    private final String institution;
    private final String directionGenerale;
    private final String direction;
    private Long id;
    private String exercice;
    private final Map<String, SectionRapport> sections;
    private String creePar;
    private String periode;
    private String auteurMaj;
    private LocalDateTime misAJourLe;

    public String creePar() {
        return creePar;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("L'identifiant du rapport doit être positif.");
        }
        this.id = id;
    }

    public void setCreePar(String creePar) {
        this.creePar = creePar;
    }

    public String getPeriode() {
        return periode;
    }
    public void setPeriode(String periode) {
        this.periode = periode;
    }

    public RapportDasip() {
        this("2025-2026", true);
    }

    public RapportDasip(String exercice) {
        this(exercice, true);
    }

    public static RapportDasip vide(String exercice) {
        return new RapportDasip(exercice, false);
    }

    private RapportDasip(String exercice, boolean avecContenuInitial) {
        this.institution = "Ministère de l'Économie et des Finances (MEF)";
        this.directionGenerale = "Direction Générale du Budget (DGB)";
        this.direction = "Direction d'Analyse et de Suivi des Investissements Publics (DASIP)";
        setExercice(exercice);
        this.sections = new LinkedHashMap<>();
        if (avecContenuInitial) {
            initialiserRapportComplet();
        }
    }

    private void initialiserRapportComplet() {
        // Introduction & Contexte
        SectionRapport contexte = ajouterSection("CONTEXTE", "INTRODUCTION ET CONTEXTE");
        contexte.ajouterParagraphe(
                "Le présent rapport rend compte des activités réalisées par la Direction d'Analyse "
              + "et de Suivi des Investissements Publics (DASIP) au cours de l'exercice budgétaire "
              + "2025-2026. Il présente l'organisation de la Direction, le bilan des activités "
              + "réalisées, les principales contraintes observées ainsi que les perspectives et "
              + "recommandations pour l'exercice 2026-2027."
        );
        contexte.ajouterParagraphe(
                "La DASIP a poursuivi les actions engagées au cours des exercices antérieurs pour "
              + "l'amélioration de l'organisation interne (affectation et rotation du personnel, "
              + "exercices 2020-2021 à 2022-2023) et le renforcement des mécanismes de contrôle financier."
        );
        contexte.ajouterParagraphe(
                "Les efforts entrepris ont notamment porté sur la consolidation de la répartition des "
              + "responsabilités, conformément aux attributions des différents services de la Direction, "
              + "à travers la délimitation des attributions principales et secondaires des cadres "
              + "intermédiaires et techniciens (définition des activités par pouvoir et par secteur, "
              + "niveau de responsabilisation et description de tâches), établie en conformité avec "
              + "les tâches statutaires des trois (3) services opérationnels (élaborées dans les TdRs "
              + "et alignées sur les attributions de la DASIP au regard du projet de loi organique de la DGB)."
        );
        contexte.ajouterParagraphe(
                "En ce qui a trait au personnel, l'effectif de la Direction est passé de treize (13) "
              + "à douze (12) employés à la suite de la mise en disponibilité de l'Assistant-Directeur."
        );

        SectionRapport organisation = ajouterSection("I_ORGANISATION", "I- DE L'ORGANISATION DE LA DASIP");
        organisation.ajouterParagraphe(
                "Conformément au projet de loi organique de la Direction Générale du Budget, la DASIP "
              + "est structurée autour des quatre services opérationnels suivants : "
              + "Service de Contrôle et d'Exécution des Investissements Publics ; "
              + "Service de Budgétisation du Programme d'Investissements Publics ; "
              + "Service d'Appui à la Coordination des Ressources Externes ; "
              + "Service d'Analyse de la Performance des Dépenses."
        );
        organisation.ajouterParagraphe(
                "Service de Contrôle et d'Exécution des Investissements Publics (SCEIP)",
                "Le Service de Contrôle et d'Exécution des Investissements Publics (SCEIP) assure le "
              + "contrôle financier et le suivi de l'exécution des projets inscrits au Programme "
              + "d'Investissements Publics (PIP). Au cours de l'exercice 2025-2026, la sectorialisation "
              + "du contrôle des dossiers a été consolidée, permettant une meilleure répartition des "
              + "responsabilités entre les cadres intermédiaires et un suivi plus structuré des projets. "
              + "Les retombées de cette organisation se déclinent comme suit : une structuration des "
              + "tâches dévolues aux cadres intermédiaires ; une fluidité renforcée combinée à la "
              + "responsabilisation des techniciens dans l'exécution des tâches."
        );
        organisation.ajouterParagraphe(
                "Au-delà des activités de contrôle financier et d'analyse des requêtes de décaissement, "
              + "le SCEIP contribue à l'estimation des coûts récurrents liés aux investissements publics "
              + "et à l'accompagnement des ministères sectoriels conformément à ses attributions dans le "
              + "cadre de la chaîne Planification, Programmation, Budgétisation, Suivi et Évaluation "
              + "(PPBSE). Cette situation s'explique notamment par l'importance du volume des "
              + "réaménagements de crédit traités préalablement à l'engagement des dépenses, qui mobilise "
              + "une part significative des capacités opérationnelles du service."
        );
        organisation.ajouterParagraphe(
                "Par ailleurs, les tables sectorielles organisées annuellement avec les Unités d'Études "
              + "et de Programmation (UEP) demeurent principalement axées sur les dimensions de "
              + "planification et de programmation conformément aux orientations retenues lors des sessions "
              + "de pré-conférences budgétaires tenues avec le Ministère de la Planification et de la "
              + "Coopération Externe (MPCE). Les aspects liés à la budgétisation, au suivi financier et "
              + "à l'évaluation y sont abordés de manière limitée."
        );
        organisation.ajouterParagraphe(
                "Service de Budgétisation du Programme d'Investissements Publics (SBPIP)",
                "Le SBPIP participe à l'élaboration du PIP, à la préparation des scénarios budgétaires "
              + "et au suivi de l'exécution des projets. Toutefois, la faible prise en compte des analyses "
              + "produites dans le processus d'élaboration budgétaire ainsi que l'implication limitée du "
              + "service dans les travaux relatifs au budget-programme ou au budget-citoyen réduisent "
              + "sa pleine opérationnalisation."
        );
        organisation.ajouterParagraphe(
                "Service d'Appui à la Coordination des Ressources Externes (SACRE)",
                "Bien que récent, le SACRE a poursuivi son opérationnalisation à travers sa "
              + "participation aux activités relatives à la mobilisation et au suivi des ressources "
              + "externes, notamment celles impliquant le Fonds Mondial, les partenaires bilatéraux et "
              + "le MPCE. En revanche, l'absence d'un mécanisme formel d'échange d'informations ou de "
              + "communication entre les différentes institutions (MEF via ses points focaux, MPCE via la "
              + "Direction de la Coopération Externe, la DGB via SACRE etc...) intervenant dans la "
              + "gestion des projets à financement externe limite la centralisation et l'exploitation "
              + "des données nécessaires au suivi."
        );
        organisation.ajouterParagraphe(
                "Service d'Analyse des Dépenses et de la Performance (SADP)",
                "La mise en œuvre effective des attributions du SADP demeure tributaire de l'application "
              + "intégrale du budget-programme et de la production régulière de rapports de performance "
              + "fondés sur des indicateurs de résultats. Dans le contexte actuel d'exécution du PIP, "
              + "les conditions nécessaires à l'opérationnalisation du service ne sont pas encore réunies "
              + "(attribution de la DASIP au regard du projet de loi organique de la DGB)."
        );

  
        SectionRapport activites = ajouterSection("II_ACTIVITES", "II- ACTIVITÉS RÉCURRENTES ET REPRÉSENTATION");
        activites.ajouterParagraphe(
                "Les activités récurrentes de la DASIP ont principalement porté sur le traitement des "
              + "dossiers enregistrés via SYSFOLD impliquant, par ricochet, le suivi de l'exécution du "
              + "Programme d'Investissements Publics (PIP)."
        );
        activites.ajouterParagraphe(
                "II.1- SUIVI DE L'EXÉCUTION DU PIP — Dossiers reçus et traités",
                "Au cours de l'exercice 2025-2026, la DASIP a enregistré un volume important de dossiers, "
              + "particulièrement au dernier trimestre. Les principales requêtes provenaient du MPCE "
              + "(demandes de mise à disposition accompagnées des documents techniques), du MEF et de "
              + "la Direction Générale de la Police Nationale. Outre les demandes de financement, la "
              + "Direction a traité un nombre important de demandes d'attestation de crédit préalables "
              + "aux procédures de passation de marchés."
        );
        activites.ajouterParagraphe(
                "Synthèse de l'exécution du PIP",
                "52,125,000,000.00 de gourdes ont été prévues au Programme d'Investissements Publics "
              + "(PIP) rectificatif 2025-2026 par les deux cent quarante-huit (248) projets à financement "
              + "Trésor Public (TP). Le compteur des crédits autorisés s'est, au terme de l'exercice "
              + "budgétaire, arrêté à 44,431,335,470.00 gourdes (soit un taux de 85,24%). Ce niveau "
              + "d'exécution mérite d'être examiné à travers le prisme de la mécanique des autorisations, "
              + "la nature des dépenses, la répartition sectorielle et le sort des projets prioritaires."
        );
        activites.ajouterParagraphe(
                "Niveau d'engagements et d'autorisations des crédits",
                "Sur les 248 projets inscrits au PIP, 185 ont bénéficié d'autorisation. Une proportion "
              + "importante de ces autorisations est toutefois intervenue au cours des derniers jours de "
              + "l'exercice budgétaire, ce qui limite la portée du taux observé comme indicateur de "
              + "réalisation effective."
        );
        activites.ajouterParagraphe(
                "Répartition des autorisations par catégorie de dépenses",
                "Les autres dépenses publiques absorbent 63% des autorisations, tandis que les "
              + "immobilisations corporelles, cœur de l'investissement, n'en reçoivent que 21,48%. "
              + "Dans une économie en huitième année de récession, le PIP sert davantage à gérer "
              + "l'urgence qu'à bâtir des actifs durables. Les dépenses souples ont leur utilité, mais "
              + "leurs effets restent ponctuels."
        );
        activites.ajouterParagraphe(
                "Répartition sectorielle des autorisations",
                "Le secteur social atteint 92,19%, porté surtout par un projet phare du MAST (78% de "
              + "ses autorisations), le secteur économique, deuxième dotation avec 29% des allocations, "
              + "reste en retrait (75,94%). Le secteur politique, dominé par la PNH et les FAD'H "
              + "(22,9 milliards, soit 96% de ses autorisations), capte 52% des ressources, reflet "
              + "direct de l'urgence sécuritaire."
        );
        activites.ajouterParagraphe(
                "Situation des projets champions",
                "Plus de 94% des crédits des cinq (5) projets jugés prioritaires (du fait qu'ils sont "
              + "dotés des cinq meilleures enveloppes) ont été autorisés. Mais des niveaux comparables "
              + "avaient déjà été atteints lors des exercices précédents, sans amélioration des "
              + "contextes socio-économique et sécuritaire. Le véritable défi est de mesurer la "
              + "performance en indicateurs de résultat plutôt qu'en crédits consommés, pour que "
              + "l'investissement public profite au bien-être collectif."
        );
        activites.ajouterParagraphe(
                "Principales contraintes (PIP)",
                "L'exécution du PIP continue d'être affectée par le recours fréquent à l'alinéa 910 "
              + "Autres dépenses de projet non ventilées par nature, aux détriments d'une classification "
              + "conforme à la nature des dépenses. À cet effet, la DASIP a été à l'initiative de la "
              + "circulaire DGB/DASIP/1112 #0002233 rappelant le principe du paiement direct et "
              + "encadrant les demandes de mise à disposition de fonds. Par ailleurs, l'analyse des "
              + "dépenses de personnel a mis en évidence des cas d'octroi répété de gratifications sur "
              + "plusieurs projets à des intervalles rapprochés, sans lien clairement établi avec des "
              + "activités spécifiques à la performance démontrée, limitant ainsi la traçabilité et la "
              + "justification de ces dépenses."
        );
        activites.ajouterParagraphe(
                "II.2- RENFORCEMENT CAPACITAIRE ET ÉVOLUTION DU PERSONNEL",
                "Au cours de la période de référence, la gestion des ressources humaines a porté sur "
              + "l'évaluation du personnel, le renforcement des capacités, l'encadrement des stagiaires "
              + "ainsi que l'évolution de l'effectif de la Direction."
        );
        activites.ajouterParagraphe(
                "Évaluation du personnel",
                "L'évaluation du personnel au titre de l'exercice budgétaire 2025-2026 a été réalisée "
              + "au cours du premier trimestre."
        );
        activites.ajouterParagraphe(
                "Formation des techniciens et des cadres",
                "Un cadre intermédiaire, le Chef de Service du SBPIP, a poursuivi une formation "
              + "universitaire à distance, financée par la DGB."
        );
        activites.ajouterParagraphe(
                "Formation pratique des stagiaires du Programme d'Insertion des Jeunes à l'Emploi (PIJE)",
                "La DASIP a accueilli deux cohortes successives de trois stagiaires (la première "
              + "cohorte a achevé son cycle de stage au 31 octobre 2025 pour une durée de 2 mois, la "
              + "seconde a effectué son immersion professionnelle du 12 janvier au 31 mars 2026, soit "
              + "une durée de trois mois) dans le cadre du PIJE. Le chef du service SACRE a assuré "
              + "leur encadrement conformément au plan de formation établi à cet effet."
        );
        activites.ajouterParagraphe(
                "Évolution du personnel",
                "Deux contractuels issus de la première cohorte du programme PIJE ont intégré la Direction."
        );
        activites.ajouterParagraphe(
                "II.3 - REPRÉSENTATION",
                "La DASIP a participé aux principales activités institutionnelles liées à la réforme "
              + "budgétaire, à l'élaboration du budget ainsi qu'à diverses instances de coordination au "
              + "sein du MEF. Réforme budgétaire : participation aux travaux de codification des projets "
              + "dans le cadre du Système Intégré de Gestion des Finances Publiques (SIGFIP) ; "
              + "participation à la formation de formateurs relative au module Consolidation du SIGFIP ; "
              + "participation aux travaux de la Cellule de Suivi et d'Appui Technique (CSAT), "
              + "notamment à la révision du projet de loi organique de la DGB. Missions stratégiques : "
              + "participation au Comité de Trésorerie à travers la représentation assurée par "
              + "l'Assistant-Chef de Service du SBPIP. Élaboration du budget : contribution à "
              + "l'élaboration du budget rectificatif 2025-2026 ; participation aux travaux "
              + "préparatoires du budget initial 2026-2027."
        );

        // III- Rétrospective de l'exercice 2025-2026
        SectionRapport retrospective = ajouterSection("III_RETROSPECTIVE", "III- RÉTROSPECTIVE DE L'EXERCICE 2025-2026");
        retrospective.ajouterParagraphe(
                "L'exercice 2025-2026 a été marqué par la poursuite des actions de structuration interne "
              + "et de renforcement des outils de gestion de la Direction."
        );
        retrospective.ajouterParagraphe(
                "Organisation et fonctionnement",
                "La sectorialisation du contrôle des investissements publics a été consolidée à travers "
              + "la désignation de quatre responsables sectoriels appuyés par des techniciens, "
              + "permettant une meilleure répartition des responsabilités et un suivi plus rapproché "
              + "des projets."
        );
        retrospective.ajouterParagraphe(
                "Évolution des outils de pilotage",
                "Le développement d'un outil interne de contrôle, d'analyse et de suivi financier du PIP "
              + "a été engagé. Depuis le recrutement d'un statisticien en mai 2026, des avancées "
              + "significatives ont été enregistrées."
        );
        retrospective.ajouterParagraphe(
                "Perspectives en progression — Accès à SYSCOMPTE",
                "Les démarches entreprises auprès de la DSI et de la Coordination des Postes Comptables "
              + "ont permis : la création des profils utilisateurs ; la réalisation de tests "
              + "fonctionnels ; la formulation de recommandations techniques préalables au déploiement "
              + "définitif."
        );
        retrospective.ajouterParagraphe(
                "Activités non exécutées",
                "Formation SYSDEP : les sessions de formation SYSDEP envisagées au profit des ministères "
              + "et organismes sectoriels n'ont pas été réalisées. Cette situation a contribué au "
              + "maintien de difficultés liées à l'utilisation de l'application par certains nouveaux "
              + "utilisateurs. Assises avec les Comptables publics : les rencontres prévues avec les "
              + "Comptables publics n'ont pas été organisées. Ces échanges devaient permettre "
              + "d'harmoniser les pratiques et de réduire les divergences d'interprétation relatives au "
              + "contrôle financier, notamment sur des sujets récurrents."
        );
        retrospective.ajouterParagraphe(
                "Contraintes structurelles et opérationnelles",
                "Les principales contraintes observées sont les suivantes : Des retards et manquements "
              + "au circuit de la dépense publique : la gestion optimale des requêtes est compromise par "
              + "une succession d'anomalies chronologiques et procédurales. Ces dysfonctionnements, "
              + "déjà actés dans les rapports des exercices antérieurs, génèrent par effet de contagion "
              + "des goulots d'étranglement redondants."
        );
        retrospective.ajouterParagraphe(
                "La transmission tardive des demandes de mise à disposition par le Ministère de la "
              + "Planification et de la Coopération Externe (MPCE), faisant obstacle à l'engagement "
              + "diligent des crédits alloués aux projets."
        );
        retrospective.ajouterParagraphe(
                "Des ruptures de conformité se traduisant par le non-respect tant du circuit que de la "
              + "procédure légale et réglementaire en vigueur, la mauvaise qualité de certaines pièces "
              + "justificatives ainsi que par la soumission de documents incomplets, faisant ainsi "
              + "l'objet de retour incessant."
        );
        retrospective.ajouterParagraphe(
                "De la saturation et de la non-conformité de la codification (Système ELABUD) : le "
              + "système normatif attribuant un code unique de onze (11) chiffres à chaque projet du "
              + "PIP se heurte à une limitation structurelle (saturation). Pour pallier cette "
              + "insuffisance chronique de codes disponibles, des palliatifs provisoires ont été "
              + "introduits, notamment la réutilisation d'anciennes codifications ou l'adjonction "
              + "empirique d'un douzième digit. Bien que ces expédients permettent l'enregistrement "
              + "formel des projets, ils induisent de graves ambiguïtés et des dysfonctionnements "
              + "techniques qui, in fine, altèrent la fiabilité et l'intégrité du système de suivi. "
              + "Un problème en passe d'être résolu grâce à la mise en opération prochaine du Système "
              + "Intégré de Gestion des Finances Publiques (SIGFIP)."
        );

        // Synthèse des réalisations, contraintes et perspectives
        SectionRapport synthese = ajouterSection(
                "SYNTHESE",
                "SYNTHÈSE DES RÉALISATIONS, CONTRAINTES ET PERSPECTIVES"
        );
        synthese.ajouterParagraphe(
                "L'exercice budgétaire 2025-2026 a été caractérisé par la poursuite des activités de "
              + "contrôle, d'analyse et de suivi financier des investissements publics ainsi que par "
              + "le renforcement progressif de l'organisation interne de la DASIP."
        );
        synthese.ajouterParagraphe(
                "Les principaux résultats enregistrés concernent la consolidation de la "
              + "sectorialisation des contrôles, la contribution aux travaux de réforme budgétaire, "
              + "les avancées enregistrées dans le processus d'accès à SYSCOMPTE ainsi que le "
              + "développement d'un outil interne de suivi financier du PIP."
        );
        synthese.ajouterParagraphe(
                "Toutefois, plusieurs contraintes persistent, notamment les retards observés dans la "
              + "transmission des dossiers, les insuffisances de coordination entre acteurs "
              + "institutionnels, certaines pratiques liées à l'exécution de dépenses de projets ainsi "
              + "que les limites techniques du système actuel de codification."
        );
        synthese.ajouterParagraphe(
                "Perspectives 2026-2027",
                "Au regard des constats (présentés tout au long du rapport), les actions suivantes "
              + "devraient être engagées pour l'exercice 2026-2027 : finaliser l'accès "
              + "opérationnel à SYSCOMPTE ; organiser des séances de travail périodiques entre les "
              + "contrôleurs financiers et les comptables publics ; renforcer la coordination avec le "
              + "MPCE sur les problématiques relatives à l'exécution du PIP et à la gestion des "
              + "dépenses de personnel des projets ; systématiser la production d'analyses et de notes "
              + "techniques ; organiser des séances d'échanges sectorielles sur les procédures de "
              + "contrôle ; assurer la pleine opérationnalisation du SACRE ; valider et diffuser les "
              + "guides/fiches de contrôle ; mettre en service l'outil de contrôle et de suivi de "
              + "l'exécution financière du PIP."
        );
    }

    public SectionRapport ajouterSection(String code, String titre) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Le code de section est obligatoire.");
        }
        if (titre == null || titre.isBlank()) {
            throw new IllegalArgumentException("Le titre de section est obligatoire.");
        }
        if (sections.containsKey(code)) {
            throw new IllegalArgumentException("Une section avec ce code existe déjà.");
        }
        SectionRapport section = new SectionRapport(code, titre);
        sections.put(code, section);
        return section;
    }

    public boolean supprimerSection(String code) {
        return code != null && sections.remove(code) != null;
    }

    public void viderSections() {
        sections.clear();
    }

    public SectionRapport section(String code) {
        return sections.get(code);
    }

    public List<SectionRapport> getSections() {
        return Collections.unmodifiableList(new ArrayList<>(sections.values()));
    }

    public int remplacerMotGlobalement(String ancienMot, String nouveauMot, boolean sensibleCasse) {
        int total = 0;
        for (SectionRapport section : sections.values()) {
            total += section.remplacerMotDansSection(ancienMot, nouveauMot, sensibleCasse);
        }
        return total;
    }

    public String rendreRapportComplet() {
        StringBuilder sb = new StringBuilder();
        sb.append(institution).append(" - ").append(directionGenerale).append("\n");
        sb.append(direction).append(" - Exercice ").append(exercice).append("\n\n");
        for (SectionRapport section : sections.values()) {
            sb.append(section.rendreTexte()).append("\n\n");
        }
        return sb.toString().trim();
    }

    public String getInstitution() {
        return institution;
    }

    public String getDirectionGenerale() {
        return directionGenerale;
    }

    public String getDirection() {
        return direction;
    }

    public String getExercice() {
        return exercice;
    }

    public void setExercice(String exercice) {
        if (exercice == null || exercice.isBlank()) {
            throw new IllegalArgumentException("L'exercice fiscal est obligatoire.");
        }
        this.exercice = exercice.trim();
    }

    public String getCreePar() {
        return creePar;
    }

    public String getAuteurMaj() {
        return auteurMaj;
    }

    public void setAuteurMaj(String auteurMaj) {
        this.auteurMaj = auteurMaj;
    }

    public LocalDateTime getMisAJourLe() {
        return misAJourLe;
    }

    public void setMisAJourLe(LocalDateTime misAJourLe) {
        this.misAJourLe = misAJourLe;
    }
}