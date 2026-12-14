
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;

public class MigrationManager {

    private static final Logger LOGGER =
            Logger.getLogger(MigrationManager.class.getName());

    private static final String[] MODULES_ACCES = {
        "dashboard",
        "projets",
        "investissements",
        "techniciendossiers",
        "reamenagements",
        "rapports",
        "analyses",
        "contrat",
        "maphaiti",
        "tableaudonnees",
        "moduletcd",
        "previsions",
        "performances",
        "guideconformite",
        "ficheretour",
        "loadtz",
        "theme",
        "rapportsreamenagements",
        "financementexterne",
        "assignations",
        "messagerie",
        "bailleurs",
        "ministeres",
        "departements",
        "activites",
        "noms",
        "rapportdasip"
    };

    private MigrationManager() {
    }

    // ============================================================
    // INITIALISATION GÉNÉRALE
    // ============================================================

    public static void initialiserBaseDeDonnees(DataSource dataSource)
            throws SQLException {

        if (dataSource == null) {
            throw new SQLException("DataSource non initialisé.");
        }

        LOGGER.info("========== DÉBUT DES MIGRATIONS ==========");

        try (Connection conn = dataSource.getConnection()) {

            if (conn == null || conn.isClosed()) {
                throw new SQLException(
                        "Impossible d'obtenir une connexion à la base."
                );
            }

            /*
             * 1. Tables fondamentales.
             */
            creerTableUtilisateurs(conn);

            LOGGER.info("Création de la table bailleurs...");

            BailleurData.getInstance().creerTableSiNexistePas();

            try (Statement stmt = conn.createStatement()) {
                creerTables(stmt);

                harmoniserCollationProjetId(stmt);

                verifierColonnes(stmt);
            }
            Constantes.chargerReferentiels(conn);
            migrerPermissionsAcces(conn);

            LOGGER.info(
                    "========== MIGRATIONS TERMINÉES AVEC SUCCÈS =========="
            );

        } catch (SQLException e) {
            LOGGER.log(
                    Level.SEVERE,
                    "ÉCHEC CRITIQUE DES MIGRATIONS SQL.",
                    e
            );
            throw e;

        } catch (Exception e) {
            LOGGER.log(
                    Level.SEVERE,
                    "ÉCHEC CRITIQUE DES MIGRATIONS.",
                    e
            );

            throw new SQLException(
                    "Impossible de terminer les migrations.",
                    e
            );
        }
    }

    // ============================================================
    // TABLE UTILISATEURS
    // ============================================================

    private static void creerTableUtilisateurs(Connection conn)
            throws SQLException {

        String sql =
                "CREATE TABLE IF NOT EXISTS utilisateurs (" +
                "id INT AUTO_INCREMENT PRIMARY KEY, " +
                "nom VARCHAR(100) NOT NULL, " +
                "prenom VARCHAR(100) NOT NULL, " +
                "email VARCHAR(150) NOT NULL UNIQUE, " +
                "poste VARCHAR(150), " +
                "secteur VARCHAR(100), " +
                "role VARCHAR(50), " +
                "mot_de_passe VARCHAR(255) NOT NULL" +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;";

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        }

        LOGGER.info("Table utilisateurs vérifiée/créée.");
    }

    // ============================================================
    // CRÉATION DES TABLES
    // ============================================================

    private static void creerTables(Statement stmt)
            throws SQLException {

        new MinistereToCode().creerTableEtInitialiser(stmt.getConnection());
        new DepartementData().creerTableEtInitialiser(stmt.getConnection());

        // --------------------------------------------------------
        // THEMES
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS themes (" +
            "user_email VARCHAR(150) NOT NULL, " +
            "primaire VARCHAR(20) NULL, " +
            "accent VARCHAR(20) NULL, " +
            "danger VARCHAR(20) NULL, " +
            "theme_mode VARCHAR(10) NOT NULL DEFAULT 'LIGHT', " +
            "updated_by VARCHAR(150) NULL, " +
            "source VARCHAR(20) NOT NULL DEFAULT 'LOCAL', " +
            "last_modified TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "PRIMARY KEY (user_email), " +
            "CONSTRAINT fk_themes_user FOREIGN KEY (user_email) " +
            "REFERENCES utilisateurs(email) " +
            "ON DELETE CASCADE ON UPDATE CASCADE " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        LOGGER.info("Table themes vérifiée/créée.");

        // --------------------------------------------------------
        // ACCES
        // --------------------------------------------------------

        StringBuilder accesCols = new StringBuilder();

        accesCols.append(
                "mail_technicien VARCHAR(150) PRIMARY KEY, "
        );

        accesCols.append(
                "accesConnexion BOOLEAN DEFAULT FALSE"
        );

        for (String module : MODULES_ACCES) {
            accesCols.append(", ")
                    .append(module)
                    .append("Access INT DEFAULT 0");
        }

        accesCols.append(
                ", CONSTRAINT fk_acces_technicien " +
                "FOREIGN KEY (mail_technicien) " +
                "REFERENCES utilisateurs(email) ON DELETE CASCADE"
        );

        stmt.execute(
                "CREATE TABLE IF NOT EXISTS acces (" +
                accesCols +
                ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        LOGGER.info("Table acces vérifiée/créée.");

        // --------------------------------------------------------
        // INVESTISSEMENTS
        // --------------------------------------------------------

      
stmt.execute(
    "CREATE TABLE IF NOT EXISTS investissements (" +
    "id INT AUTO_INCREMENT PRIMARY KEY, " +
    "exerciceFiscal VARCHAR(20) NOT NULL, " +
    "grandChantier VARCHAR(255) NOT NULL, " +
    "activite VARCHAR(255) NOT NULL, " +
    "departement VARCHAR(100), " +
    "projetId VARCHAR(20) NOT NULL, " +
    "projetNomYear VARCHAR(255), " +
    "libelle VARCHAR(500), " +
    "chapitre INT DEFAULT 0, " +
    "section INT DEFAULT 0, " +
    "programme INT DEFAULT 0, " +
    "pouvoir INT DEFAULT 0, " +
    "secteur INT DEFAULT 0, " +
    "entite INT DEFAULT 0, " +
    "ttAllocations BIGINT NOT NULL DEFAULT 0, " +
    "alineaId INT NOT NULL DEFAULT 0, " +
    "dureeProjet VARCHAR(100), " +
    "bailleur VARCHAR(255), " +
    "coutAnnuel BIGINT NOT NULL DEFAULT 0, " +
    "importedBy VARCHAR(150), " +
    "KEY idx_invest_projet_alinea " +
    "(projetId, exerciceFiscal, alineaId), " +
    "KEY idx_invest_programme (projetId(9)), " +
    "KEY idx_invest_exercice (exerciceFiscal), " +
    "KEY idx_invest_bailleur (bailleur), " +
    "KEY idx_invest_departement (departement) " +
    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
);

// --------------------------------------------------------
        // RAPPORTS D'ACTIVITES
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS rapport_activites (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "theme_activite VARCHAR(200) NOT NULL, " +
            "description TEXT NOT NULL, " +
            "date_debut DATE NOT NULL, " +
            "date_fin DATE NULL, " +
            "type_activite VARCHAR(100) NULL, " +
            "participants TEXT NULL, " +
            "document_activite VARCHAR(500) NULL, " +
            "lieu_execution VARCHAR(255) NOT NULL, " +
            "nom_organisation VARCHAR(255) NOT NULL, " +
            "date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "date_modification TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "KEY idx_rapport_theme (theme_activite), " +
            "KEY idx_rapport_type (type_activite), " +
            "KEY idx_rapport_org (nom_organisation), " +
            "KEY idx_rapport_dates (date_debut, date_fin) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        stmt.execute(
    "CREATE TABLE IF NOT EXISTS themes_activite (" +
    "id INT AUTO_INCREMENT PRIMARY KEY, " +
    "libelle VARCHAR(200) NOT NULL, " +
    "actif BOOLEAN NOT NULL DEFAULT TRUE, " +
    "date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
    "UNIQUE KEY uk_theme_activite_libelle (libelle) " +
    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
    "COLLATE=utf8mb4_unicode_ci;"
);

stmt.execute(
    "INSERT IGNORE INTO themes_activite (libelle) VALUES " +
    "('Formation'), ('Atelier'), ('Séminaire'), ('Suivi & Évaluation')"
);

LOGGER.info("Table themes_activite vérifiée/créée.");
stmt.execute(
    "CREATE TABLE IF NOT EXISTS rapport_activites_techniciens (" +
    "rapport_id INT NOT NULL, " +
    "technicien_id INT NOT NULL, " +
    "PRIMARY KEY (rapport_id, technicien_id), " +
    "KEY idx_rat_technicien (technicien_id), " +
    "CONSTRAINT fk_rat_rapport FOREIGN KEY (rapport_id) " +
    "REFERENCES rapport_activites(id) ON DELETE CASCADE, " +
    "CONSTRAINT fk_rat_technicien FOREIGN KEY (technicien_id) " +
    "REFERENCES utilisateurs(id) ON DELETE CASCADE" +
    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
);

LOGGER.info("Table rapport_activites_techniciens vérifiée/créée.");

        LOGGER.info("Table rapport_activites vérifiée/créée.");

        LOGGER.info("Table investissements vérifiée/créée.");

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS projets (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "exerciceFiscal VARCHAR(20) NOT NULL, " +
            "projetId VARCHAR(50) NOT NULL, " +
            "activite VARCHAR(500), " +
            "alinea VARCHAR(50) NOT NULL, " +
            "montantAlloue BIGINT NOT NULL DEFAULT 0, " +
            "montantEngage BIGINT NOT NULL DEFAULT 0, " +
            "montantAutorise BIGINT NOT NULL DEFAULT 0, " +
            "montantDecaisse BIGINT NOT NULL DEFAULT 0, " +
            "raisonProjet VARCHAR(500), " +
            "raisonProjet VARCHAR(500), " +
            "bailleurId VARCHAR(100), " +
            "typeBailleur VARCHAR(50), " +
            "importedBy VARCHAR(150), " +
            "dateCreation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "UNIQUE KEY uk_projet_alinea " +
            "(projetId, exerciceFiscal, alinea), " +
            "KEY idx_projets_exercice (exerciceFiscal), " +
            "KEY idx_projets_projet (projetId) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        LOGGER.info("Table projets vérifiée/créée.");

        // --------------------------------------------------------
        // PASSWORD RESET
        // --------------------------------------------------------

stmt.execute(
    "CREATE TABLE IF NOT EXISTS nom_projet (" +
    "id INT AUTO_INCREMENT PRIMARY KEY, " +
    "projet_id VARCHAR(30) NOT NULL, " +
    "nom_projet VARCHAR(255) NOT NULL, " +
    "ministere VARCHAR(150) NOT NULL, " +
    "annee_fiscale VARCHAR(10) NOT NULL, " +
    "type_budget VARCHAR(100) NOT NULL, " +
    "objectif_general VARCHAR(250) NOT NULL, " +
    "objectif_specifique VARCHAR(250) NOT NULL, " +
    "cree_par VARCHAR(150) NOT NULL, " +
    "created_at DATETIME DEFAULT CURRENT_TIMESTAMP, " +
    "updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, " +
    "UNIQUE KEY uk_projet_annee (projet_id, annee_fiscale), " +
    "INDEX idx_projet_id (projet_id), " +
    "INDEX idx_nom_projet (nom_projet), " +
    "INDEX idx_ministere (ministere), " +
    "INDEX idx_annee_fiscale (annee_fiscale), " +
    "INDEX idx_type_budget (type_budget) " +
    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
);

    stmt.execute(
    "CREATE TABLE IF NOT EXISTS reamenagements (" +
    "id INT AUTO_INCREMENT PRIMARY KEY, " +
    "projetIdSource VARCHAR(20) NOT NULL, " +
    "projetIdDestination VARCHAR(200) NOT NULL, " +
    "exerciceFiscal VARCHAR(20) NOT NULL, " +
    "alineaSource INT NOT NULL, " +
    "montantTotalTransfert BIGINT NOT NULL DEFAULT 0, " +
    "motif VARCHAR(500), " +
    "typeReamenagement VARCHAR(10) NOT NULL, " +
    "typeBudget VARCHAR(20) NULL, " +          // ← AJOUT
    "importedBy VARCHAR(150), " +
    "dateCreation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
    "KEY idx_ream_src (projetIdSource, exerciceFiscal), " +
    "KEY idx_ream_dst (projetIdDestination, exerciceFiscal), " +
    "KEY idx_ream_type_budget (typeBudget) " +  // ← AJOUT
    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
);

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS reamenagement_lignes (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "reamenagementId INT NOT NULL, " +
            "sens VARCHAR(10) NOT NULL, " +
            "alineaId INT NOT NULL, " +
            "montant BIGINT NOT NULL DEFAULT 0, " +
            "CONSTRAINT fk_ream_lignes FOREIGN KEY (reamenagementId) " +
            "REFERENCES reamenagements(id) ON DELETE CASCADE, " +
            "KEY idx_ream_lignes_ream (reamenagementId), " +
            "KEY idx_ream_lignes_alinea (alineaId) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        // --------------------------------------------------------
        // AFFAIRES TECHNICIENS
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS affaires_techniciens (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "projet_id VARCHAR(50), " +
            "nom_utilisateur VARCHAR(100), " +
            "prenom_utilisateur VARCHAR(100), " +
            "poste_technicien VARCHAR(100), " +
            "mail_technicien VARCHAR(150), " +
            "secteur_responsabilite VARCHAR(100), " +
            "entite_responsabilite VARCHAR(100), " +
            "origine VARCHAR(100), " +
            "secteur VARCHAR(100), " +
            "titre_projet VARCHAR(255), " +
            "total_allocation BIGINT, " +
            "montant_alloue_alinea TEXT, " +
            "montant_autorise_alinea BIGINT, " +
            "statut_dossier VARCHAR(50), " +
            "date_debut_analyse DATETIME, " +
            "date_fin_analyse DATETIME, " +
            "dossier_bloque BOOLEAN, " +
            "action_requise VARCHAR(255), " +
            "date_transmission_dgb DATETIME, " +
            "reference_courrier_sortant VARCHAR(100), " +
            "accuse_reception BOOLEAN, " +
            "beneficiaire VARCHAR(255), " +
            "montant_demande_mpce BIGINT, " +
            "date_reception DATETIME, " +
            "entite VARCHAR(100), " +
            "nom_demandeur VARCHAR(100), " +
            "prenom_demandeur VARCHAR(100), " +
            "sexe_demandeur VARCHAR(10), " +
            "nif_demandeur VARCHAR(50), " +
            "ninu_demandeur VARCHAR(50), " +
            "justification TEXT, " +
            "article_id INT, " +
            "fournisseur_id VARCHAR(50), " +
            "annee_fiscale VARCHAR(20), " +
            "type_budget VARCHAR(20), " +
            "montant_demande BIGINT, " +
            "montant_autorise BIGINT, " +
            "date_demarrage VARCHAR(50), " +
            "taux_execution VARCHAR(20), " +
            "numero_requisition VARCHAR(50), " +
            "reference VARCHAR(100), " +
            "phase_traitement VARCHAR(50), " +
            "documents_fournis TEXT, " +
            "remarque TEXT, " +
            "alinea INT, " +
            "user_email VARCHAR(255) NOT NULL" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );


        stmt.execute(
            "CREATE TABLE IF NOT EXISTS contrats (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "reference_contrat VARCHAR(50) NOT NULL UNIQUE, " +
            "exercice_budgetaire VARCHAR(20), " +
            "ministere VARCHAR(255), " +
            "type_contrat VARCHAR(100), " +
            "entreprise VARCHAR(255), " +
            "objet TEXT, " +
            "duree_mois INT DEFAULT 0, " +
            "date_entree_vigueur VARCHAR(20), " +
            "date_fin_prevue VARCHAR(20), " +
            "statut VARCHAR(50) DEFAULT 'En cours', " +
            "projet_id VARCHAR(50), " +
            "cout_total BIGINT DEFAULT 0, " +
            "montant_brut BIGINT DEFAULT 0, " +
            "montant_net BIGINT DEFAULT 0, " +
            "montant_acompte BIGINT DEFAULT 0, " +
            "decaissement_anterieur BIGINT DEFAULT 0, " +
            "autorisation_exercice BIGINT DEFAULT 0, " +
            "etat_execution DOUBLE DEFAULT 0, " +
            "tranche_pourcent DOUBLE DEFAULT 0, " +
            "taux_acompte DOUBLE DEFAULT 0, " +
            "taux_garantie DOUBLE DEFAULT 0, " +
            "taux_bonne_execution DOUBLE DEFAULT 0, " +
            "nombre_versements INT DEFAULT 0, " +
            "date_decaissement VARCHAR(20), " +
            "explications TEXT, " +
            "valide BOOLEAN DEFAULT FALSE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        stmt.execute(
    "CREATE TABLE IF NOT EXISTS tranches_contrat (" +
    "id INT AUTO_INCREMENT PRIMARY KEY, " +
    "reference_contrat VARCHAR(50) NOT NULL, " +
    "numero_tranche INT NOT NULL, " +
    "pourcentage DOUBLE NOT NULL, " +
    "montant BIGINT DEFAULT 0, " +
    "montant_paye BIGINT DEFAULT 0, " +
    "description VARCHAR(255), " +
    "reference VARCHAR(255), " +
    "date_echeance DATE NULL, " +
    "date_decaissement DATE NULL, " +
    "validee BOOLEAN DEFAULT FALSE, " +
    "CONSTRAINT fk_tranches_contrat FOREIGN KEY " +
    "(reference_contrat) REFERENCES contrats(reference_contrat) " +
    "ON DELETE CASCADE" +
    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
    "COLLATE=utf8mb4_unicode_ci;"
);

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS taux_contrat (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "reference_contrat VARCHAR(50) NOT NULL, " +
            "code_taux VARCHAR(100) NOT NULL, " +
            "libelle VARCHAR(255), " +
            "pourcentage DOUBLE DEFAULT 0, " +
            "montant BIGINT DEFAULT 0, " +
            "date_echeance DATE NULL, " +
            "verifie BOOLEAN DEFAULT FALSE, " +
            "ordre INT DEFAULT 0, " +
            "CONSTRAINT uq_taux_contrat UNIQUE " +
            "(reference_contrat, code_taux), " +
            "CONSTRAINT fk_taux_contrat FOREIGN KEY " +
            "(reference_contrat) REFERENCES contrats(reference_contrat) " +
            "ON DELETE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS supports_obligatoires (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "reference_contrat VARCHAR(50) NOT NULL, " +
            "nom_support VARCHAR(255) NOT NULL, " +
            "verifie BOOLEAN DEFAULT FALSE, " +
            "CONSTRAINT uq_support_contrat UNIQUE " +
            "(reference_contrat, nom_support), " +
            "CONSTRAINT fk_support_contrat FOREIGN KEY " +
            "(reference_contrat) REFERENCES contrats(reference_contrat) " +
            "ON DELETE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        // --------------------------------------------------------
        // ACTIVITES
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS activites_projet (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "projet_id VARCHAR(50) NOT NULL, " +
            "nom_activite VARCHAR(255) NOT NULL, " +
            "montant BIGINT NOT NULL DEFAULT 0, " +
            "KEY idx_activites_projet (projet_id), " +
            "KEY idx_activites_montant (montant) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        LOGGER.info("Table activites_projet vérifiée/créée.");

        // --------------------------------------------------------
        // TECHNICIENDOSSIERS
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS techniciendossiers (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "nom_technicien VARCHAR(255) NOT NULL, " +
            "prenom_technicien VARCHAR(255) NOT NULL, " +
            "mail_technicien VARCHAR(255) NOT NULL, " +
            "projet_id VARCHAR(50) NOT NULL, " +
            "date_reception VARCHAR(20), " +
            "date_traitement VARCHAR(20), " +
            "cout_total_projet VARCHAR(50), " +
            "date_demarrage VARCHAR(20), " +
            "exercice_fiscal VARCHAR(20), " +
            "numero_requisition VARCHAR(50), " +
            "beneficiaire VARCHAR(255), " +
            "reference VARCHAR(50), " +
            "phase_traitement VARCHAR(50), " +
            "documents_soumis TEXT, " +
            "remarque TEXT" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS alinea (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "dossier_id INT NOT NULL, " +
            "alinea_id INT NOT NULL, " +
            "montant_sollicite BIGINT NOT NULL, " +
            "FOREIGN KEY (dossier_id) " +
            "REFERENCES techniciendossiers(id) ON DELETE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );


        stmt.execute(
            "CREATE TABLE IF NOT EXISTS rapport_dasip_documents (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "exercice VARCHAR(20) NOT NULL, " +
            "date_rapport VARCHAR(9) NOT NULL, " +
            "periode VARCHAR(20) DEFAULT NULL, " +
            "creePar VARCHAR(150), " +
            "institution VARCHAR(255) NOT NULL, " +
            "direction_generale VARCHAR(255) NOT NULL, " +
            "direction VARCHAR(255) NOT NULL, " +
            "cree_par VARCHAR(150), " +
            "date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "date_modification TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "UNIQUE KEY uk_rapport_dasip_date (date_rapport), " +
            "KEY idx_rapport_dasip_exercice (exercice)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS rapport_dasip_paragraphes (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "document_id BIGINT NOT NULL, " +
            "date_rapport VARCHAR(9) NOT NULL, " +
            "section_code VARCHAR(50) NOT NULL, " +
            "section_titre VARCHAR(255) NOT NULL, " +
            "ordre_paragraphe INT NOT NULL DEFAULT 0, " +
            "sous_titre VARCHAR(255) NULL, " +
            "contenu_texte LONGTEXT NOT NULL, " +
            "modifie_par VARCHAR(150), " +
            "date_modification TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "KEY idx_rdp_doc_section (document_id, section_code, ordre_paragraphe), " +
            "KEY idx_rdp_date_rapport (date_rapport), " +
            "CONSTRAINT fk_rdp_document FOREIGN KEY (document_id) " +
            "REFERENCES rapport_dasip_documents(id) " +
            "ON DELETE CASCADE ON UPDATE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        LOGGER.info("Tables rapport_dasip_documents et rapport_dasip_paragraphes vérifiées/créées.");

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS guide_conformite (" +
            "institution_id VARCHAR(50) NOT NULL, " +
            "id VARCHAR(36) NOT NULL, " +
            "exercice_fiscal VARCHAR(20), " +
            "entite VARCHAR(255), " +
            "projet_id VARCHAR(255), " +
            "motif TEXT, " +
            "libelle TEXT, " +
            "numero_requisition VARCHAR(100), " +
            "beneficiaire VARCHAR(255), " +
            "matricule_fiscal VARCHAR(100), " +
            "etape_id INT DEFAULT 0, " +
            "montant BIGINT DEFAULT 0, " +
            "alinea INT DEFAULT 0, " +
            "article INT DEFAULT 0, " +
            "nom_alinea VARCHAR(255), " +
            "technicien_analyse VARCHAR(255), " +
            "demande_sur_facture BOOLEAN DEFAULT FALSE, " +
            "demande_sur_marche BOOLEAN DEFAULT FALSE, " +
            "conclusion VARCHAR(20), " +
            "observations TEXT, " +
            "last_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "source VARCHAR(10) DEFAULT 'LOCAL', " +
            "PRIMARY KEY (institution_id, id), " +
            "INDEX idx_numero_requisition " +
            "(institution_id, numero_requisition), " +
            "INDEX idx_exercice (institution_id, exercice_fiscal)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS fichier_retour (" +
            "institution_id VARCHAR(50) NOT NULL, " +
            "id VARCHAR(36) NOT NULL, " +
            "entite VARCHAR(255), " +
            "projet_id VARCHAR(255), " +
            "libelle_projet TEXT, " +
            "code_visa VARCHAR(100), " +
            "motif TEXT, " +
            "code_demande VARCHAR(100), " +
            "nif_beneficiaire VARCHAR(100), " +
            "nom_beneficiaire VARCHAR(255), " +
            "montant BIGINT DEFAULT 0, " +
            "type_demande VARCHAR(50), " +
            "remarques TEXT, " +
            "responsable_sectoriel VARCHAR(255), " +
            "vu_et_approuve_par VARCHAR(255), " +
            "mail_user VARCHAR(255), " +
            "last_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "source VARCHAR(10) DEFAULT 'LOCAL', " +
            "PRIMARY KEY (institution_id, id), " +
            "INDEX idx_code_demande (institution_id, code_demande)" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS fichier_retour_motifs (" +
            "institution_id VARCHAR(50) NOT NULL, " +
            "fichier_id VARCHAR(36) NOT NULL, " +
            "motif_code VARCHAR(50) NOT NULL, " +
            "coche BOOLEAN DEFAULT FALSE, " +
            "PRIMARY KEY (institution_id, fichier_id, motif_code), " +
            "CONSTRAINT fk_motifs_fichier FOREIGN KEY " +
            "(institution_id, fichier_id) " +
            "REFERENCES fichier_retour(institution_id, id) " +
            "ON DELETE CASCADE ON UPDATE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS guide_conformite_pieces (" +
            "institution_id VARCHAR(50) NOT NULL, " +
            "guide_id VARCHAR(36) NOT NULL, " +
            "piece_code VARCHAR(30) NOT NULL, " +
            "libelle TEXT, " +
            "type VARCHAR(20), " +
            "fourni BOOLEAN DEFAULT FALSE, " +
            "conforme BOOLEAN DEFAULT FALSE, " +
            "non_conforme BOOLEAN DEFAULT FALSE, " +
            "sans_objet BOOLEAN DEFAULT FALSE, " +
            "PRIMARY KEY (institution_id, guide_id, piece_code), " +
            "CONSTRAINT fk_pieces_guide FOREIGN KEY " +
            "(institution_id, guide_id) " +
            "REFERENCES guide_conformite(institution_id, id) " +
            "ON DELETE CASCADE ON UPDATE CASCADE" +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );


                stmt.execute(
            "CREATE TABLE IF NOT EXISTS cout_activite_annuel (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "annee_fiscale VARCHAR(20) NOT NULL, " +
            "projet_id VARCHAR(50) NOT NULL, " +
            "activite VARCHAR(255) NOT NULL, " +
            "cout_annuel_activite BIGINT NOT NULL DEFAULT 0, " +
            "date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +

            "CONSTRAINT uk_cout_annuel_projet_activite " +
            "UNIQUE (annee_fiscale, projet_id, activite), " +

            "INDEX idx_cout_annuel_projet (projet_id), " +
            "INDEX idx_cout_annuel_activite (projet_id, activite), " +
            "INDEX idx_cout_annuel_exercice (annee_fiscale) " +

            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 " +
            "COLLATE=utf8mb4_unicode_ci;"
        );

        LOGGER.info(
            "Table cout_activite_annuel vérifiée/créée."
        );

        // --------------------------------------------------------
        // RESSOURCES EXTERNES
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS ressources_externes (" +
            "projet_id VARCHAR(50) NOT NULL, " +
            "montant_alloue BIGINT NOT NULL DEFAULT 0, " +
            "montant_decaisse BIGINT NOT NULL DEFAULT 0, " +
            "montant_engage BIGINT NOT NULL DEFAULT 0, " +
            "bailleur LONGTEXT NULL, " +
            "titre_projet VARCHAR(500) NULL, " +
            "activites LONGTEXT NULL, " +
            "last_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "PRIMARY KEY (projet_id), " +
            "INDEX idx_titre (titre_projet(255)) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        // --------------------------------------------------------
        // LOADTZ
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS loadtz (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "code VARCHAR(100) NOT NULL UNIQUE, " +
            "date_reception DATETIME NULL, " +
            "date_envoi DATETIME NULL, " +
            "type_budget VARCHAR(50) NULL, " +
            "reference_dgb VARCHAR(255) NULL, " +
            "reference_mef VARCHAR(255) NULL, " +
            "reference_correspondance VARCHAR(255) NULL, " +
            "entite VARCHAR(255) NULL, " +
            "annee_fiscale VARCHAR(20) NULL, " +
            "objet TEXT NULL, " +
            "projet_id VARCHAR(50) NULL, " +
            "libelle_projet TEXT NULL, " +
            "user_email VARCHAR(255) NULL, " +
            "mail_user VARCHAR(255) NULL, " +
            "type_fichier VARCHAR(50) NULL, " +
            "nom_fichier VARCHAR(255) NULL, " +
            "chemin_fichier VARCHAR(500) NULL, " +
            "taille_fichier BIGINT DEFAULT 0, " +
            "mime_type VARCHAR(100) NULL, " +
            "sens VARCHAR(20) NULL, " +
            "statut VARCHAR(30) DEFAULT 'EN_ATTENTE', " +
            "type_fiop VARCHAR(20) NULL, " +
            "commentaire TEXT NULL, " +
            "source VARCHAR(10) DEFAULT 'LOCAL', " +
            "last_modified TIMESTAMP DEFAULT CURRENT_TIMESTAMP " +
            "ON UPDATE CURRENT_TIMESTAMP, " +
            "INDEX idx_loadtz_user_email (user_email), " +
            "INDEX idx_loadtz_entite (entite), " +
            "INDEX idx_loadtz_projet (projet_id), " +
            "INDEX idx_loadtz_sens (sens), " +
            "INDEX idx_loadtz_statut (statut), " +
            "INDEX idx_loadtz_type_budget (type_budget), " +
            "INDEX idx_loadtz_ref_dgb (reference_dgb), " +
            "INDEX idx_loadtz_ref_mef (reference_mef), " +
            "INDEX idx_loadtz_date_envoi (date_envoi), " +
            "INDEX idx_loadtz_date_reception (date_reception) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS fiop_montants (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "loadtz_id BIGINT NOT NULL, " +
            "type_fiop VARCHAR(20) NOT NULL, " +
            "projet_id VARCHAR(50) NOT NULL, " +
            "montant_initial DOUBLE DEFAULT 0, " +
            "montant_rectifie DOUBLE DEFAULT 0, " +
            "date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
            "UNIQUE KEY uk_fiop_loadtz_projet " +
            "(loadtz_id, type_fiop, projet_id), " +
            "KEY idx_fiop_loadtz (loadtz_id), " +
            "KEY idx_fiop_projet (projet_id), " +
            "CONSTRAINT fk_fiop_loadtz FOREIGN KEY (loadtz_id) " +
            "REFERENCES loadtz(id) ON DELETE CASCADE " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS loadtz_assignations (" +
            "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
            "loadtz_id BIGINT NOT NULL, " +
            "assigne_a VARCHAR(150) NOT NULL, " +
            "assigne_par VARCHAR(255) NOT NULL, " +
            "message TEXT NULL, " +
            "statut VARCHAR(32) NOT NULL DEFAULT 'NOUVELLE', " +
            "priorite VARCHAR(16) NOT NULL DEFAULT 'NORMALE', " +
            "date_assignation DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, " +
            "date_lecture DATETIME NULL, " +
            "date_echeance DATETIME NULL, " +
            "date_traitement DATETIME NULL, " +
            "commentaire_traitement TEXT NULL, " +
            "actif TINYINT(1) NOT NULL DEFAULT 1, " +
            "CONSTRAINT fk_assign_loadtz FOREIGN KEY (loadtz_id) " +
            "REFERENCES loadtz(id) ON DELETE CASCADE, " +
            "CONSTRAINT fk_assign_user FOREIGN KEY (assigne_a) " +
            "REFERENCES utilisateurs(email) ON DELETE CASCADE, " +
            "INDEX idx_assign_dest (assigne_a, actif, statut), " +
            "INDEX idx_assign_src (loadtz_id), " +
            "INDEX idx_assign_par (assigne_par) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        // --------------------------------------------------------
        // MESSAGERIE
        // --------------------------------------------------------

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS messagerie (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "expediteur VARCHAR(150) NOT NULL, " +
            "nom VARCHAR(100), " +
            "prenom VARCHAR(100), " +
            "email VARCHAR(150), " +
            "objet VARCHAR(255) NOT NULL, " +
            "corps TEXT, " +
            "isPublic BOOLEAN DEFAULT FALSE, " +
            "dateEnvoi DATE, " +
            "dateReception DATE, " +
            "isLu BOOLEAN DEFAULT FALSE, " +
            "dateCreation DATETIME DEFAULT CURRENT_TIMESTAMP, " +
            "dateMiseAJour DATETIME DEFAULT CURRENT_TIMESTAMP, " +
            "KEY idx_mess_expediteur (expediteur), " +
            "KEY idx_mess_dateEnvoi (dateEnvoi), " +
            "KEY idx_mess_isLu (isLu) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        stmt.execute(
            "CREATE TABLE IF NOT EXISTS messagerie_destinataires (" +
            "id INT AUTO_INCREMENT PRIMARY KEY, " +
            "messageId INT NOT NULL, " +
            "destinataire VARCHAR(150) NOT NULL, " +
            "CONSTRAINT fk_dest_message FOREIGN KEY (messageId) " +
            "REFERENCES messagerie(id) ON DELETE CASCADE, " +
            "KEY idx_dest_destinataire (destinataire), " +
            "KEY idx_dest_message (messageId) " +
            ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;"
        );

        LOGGER.info("Toutes les tables déclarées ont été vérifiées/créées.");
    }

    private static void verifierColonnes(Statement stmt)
            throws SQLException {

        List<ColumnDef> columns = new ArrayList<>();

        for (String module : MODULES_ACCES) {
            columns.add(
                new ColumnDef(
                    "acces",
                    module + "Access",
                    "INT",
                    "0",
                    true
                )
            );
        }

        columns.add(new ColumnDef(
                "contrats", "ministere",
                "VARCHAR(255)", null, true
        ));
        columns.add(new ColumnDef(
                "investissements", "coutAnnuel",
                "BIGINT", "0", false
        ));

        columns.add(new ColumnDef(
                "themes", "primaire",
                "VARCHAR(20)", null, true
        ));

        columns.add(new ColumnDef(
                "themes", "accent",
                "VARCHAR(20)", null, true
        ));

        columns.add(new ColumnDef(
                "themes", "danger",
                "VARCHAR(20)", null, true
        ));

        columns.add(new ColumnDef(
                "themes", "theme_mode",
                "VARCHAR(10)", "'LIGHT'", false
        ));

        columns.add(new ColumnDef(
                "themes", "updated_by",
                "VARCHAR(150)", null, true
        ));
columns.add(new ColumnDef(
        "reamenagements", "typeBudget",
        "VARCHAR(20)", null, true   // nullable
));
        columns.add(new ColumnDef(
                "themes", "source",
                "VARCHAR(20)", "'LOCAL'", false
        ));

        columns.add(new ColumnDef(
                "themes", "last_modified",
                "TIMESTAMP", "CURRENT_TIMESTAMP", true
        ));

        for (ColumnDef col : columns) {
            ajouterColonneSiManquante(
                    stmt,
                    col.table,
                    col.name,
                    col.type,
                    col.defaultValue,
                    col.nullable
            );
        }

        LOGGER.info("Vérification des colonnes terminée.");
    }



    private static void harmoniserCollationProjetId(Statement stmt)
            throws SQLException {

        final String collationCible = "utf8mb4_unicode_ci";

        LOGGER.info(
                "Début de l'harmonisation des collations des identifiants projet."
        );

        harmoniserColonneProjet(
                stmt,
                "investissements",
                "projetId",
                "VARCHAR(20)",
                collationCible
        );

        harmoniserColonneProjet(
                stmt,
                "nom_projet",
                "projet_id",
                "VARCHAR(30)",
                collationCible
        );

 
        harmoniserColonneProjet(
                stmt,
                "activites_projet",
                "projet_id",
                "VARCHAR(50)",
                collationCible
        );

        LOGGER.info(
                "Harmonisation des collations des identifiants projet terminée."
        );
    }


    private static void harmoniserColonneProjet(
            Statement stmt,
            String table,
            String colonne,
            String type,
            String collationCible) throws SQLException {

        if (!tableExists(stmt, table)) {
            LOGGER.warning(
                    "Table absente, harmonisation ignorée : " + table
            );
            return;
        }

        String collationActuelle = null;

        String sql =
                "SELECT COLLATION_NAME " +
                "FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() " +
                "AND TABLE_NAME = ? " +
                "AND COLUMN_NAME = ?";

        try (PreparedStatement ps =
                     stmt.getConnection().prepareStatement(sql)) {

            ps.setString(1, table);
            ps.setString(2, colonne);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    collationActuelle =
                            rs.getString("COLLATION_NAME");
                }
            }
        }

        if (collationActuelle == null) {
            LOGGER.warning(
                    "Colonne introuvable : "
                    + table + "." + colonne
            );
            return;
        }

        if (collationCible.equalsIgnoreCase(collationActuelle)) {
            LOGGER.info(
                    "Collation déjà conforme : "
                    + table + "." + colonne
            );
            return;
        }

        String alterSql =
                "ALTER TABLE `" + table + "` " +
                "MODIFY `" + colonne + "` " +
                type + " " +
                "CHARACTER SET utf8mb4 " +
                "COLLATE " + collationCible + " " +
                "NOT NULL";

        stmt.executeUpdate(alterSql);

        LOGGER.info(
                "Collation corrigée : "
                + table + "." + colonne
                + " | Ancienne : " + collationActuelle
                + " | Nouvelle : " + collationCible
        );
    }


    private static void migrerPermissionsAcces(Connection conn)
            throws SQLException {

        if (conn == null || conn.isClosed()) {
            throw new SQLException(
                    "Connexion indisponible pour la migration des permissions."
            );
        }


        LOGGER.info(
                "Structure de la table acces vérifiée."
        );
    }

    private static void ajouterColonneSiManquante(
            Statement stmt,
            String tableName,
            String columnName,
            String type,
            String defaultValue,
            boolean nullable) throws SQLException {

        if (!tableExists(stmt, tableName)
                || columnExists(stmt, tableName, columnName)) {
            return;
        }

        StringBuilder sql = new StringBuilder();

        sql.append("ALTER TABLE `")
                .append(tableName)
                .append("` ADD COLUMN `")
                .append(columnName)
                .append("` ")
                .append(type);

        if (!nullable) {
            sql.append(" NOT NULL");
        }

        if (defaultValue != null) {
            sql.append(" DEFAULT ")
                    .append(defaultValue);
        }

        stmt.executeUpdate(sql.toString());

        LOGGER.info(
                "Colonne ajoutée : "
                + tableName + "." + columnName
        );
    }

    private static boolean tableExists(
            Statement stmt,
            String tableName) throws SQLException {

        String sql =
                "SELECT COUNT(*) " +
                "FROM information_schema.TABLES " +
                "WHERE TABLE_SCHEMA = DATABASE() " +
                "AND TABLE_NAME = ?";

        try (PreparedStatement ps =
                     stmt.getConnection().prepareStatement(sql)) {

            ps.setString(1, tableName);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }


    private static boolean columnExists(
            Statement stmt,
            String tableName,
            String columnName) throws SQLException {

        String sql =
                "SELECT COUNT(*) " +
                "FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() " +
                "AND TABLE_NAME = ? " +
                "AND COLUMN_NAME = ?";

        try (PreparedStatement ps =
                     stmt.getConnection().prepareStatement(sql)) {

            ps.setString(1, tableName);
            ps.setString(2, columnName);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }


}
