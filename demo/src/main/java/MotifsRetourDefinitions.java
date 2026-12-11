import java.util.List;

public class MotifsRetourDefinitions {

    // ============================================================
    // ✅ RECORD MotifDef (DOIT ÊTRE PRÉSENT)
    // ============================================================
    public record MotifDef(String code, String libelle) {}

    // ============================================================
    // LISTE COMPLÈTE DES MOTIFS
    // ============================================================
    public static final List<MotifDef> TOUS_LES_MOTIFS = List.of(
            // --- Colonne GAUCHE ---
            new MotifDef("CREDITS_INSUFFISANTS", "Crédits budgétaires insuffisants"),
            new MotifDef("DEMANDE_MPCE", "Demande de mise à disposition du MPCE non soumise"),
            new MotifDef("RAPPORT_AVANCEMENT", "Rapport d'état avancement du projet non soumis"),
            new MotifDef("LETTRE_ENGAGEMENT", "Lettre d'engagement (Responsive du bénéficiaire)"),
            new MotifDef("CALENDRIER_DEPENSES", "Calendrier prévisionnel des dépenses non soumis"),
            new MotifDef("ACTIVITES_FIOP", "Activités non prévues dans la FIOP"),
            new MotifDef("MAUVAISE_IMPUTATION", "Mauvaise imputation"),
            new MotifDef("PRELEVEMENTS_INCORRECTS", "Prélèvements incorrects ou non effectués"),
            new MotifDef("NOTE_EXPLICATIVE", "Absence de note explicative / choix fournisseur"),
            new MotifDef("MONTANT_FACTURE", "Montant facture non conforme à la réquisition"),
            new MotifDef("ORDRE_MISSION", "Ordre de mission non soumis"),
            new MotifDef("NOTIFICATION_DEMARRAGE", "Lettre de notification du démarrage des activités"),
            new MotifDef("REQUETE_ORDONNANCEMENT", "Requête d'ordonnancement non retracé"),
            new MotifDef("GARANTIE_BONNE_EXECUTION", "Garantie de bonne exécution non versée"),
            new MotifDef("BON_RECEPTION", "Absence de bon de réception / décompte"),
            new MotifDef("TABLEAU_LIQUIDATION", "Tableau de liquidation"),
            new MotifDef("SEUIL_MARCHES", "Non respect du seuil de passation de marchés / d'intervention de la CNMP"),

            // --- Colonne DROITE ---
            new MotifDef("PROFORMA_FACTURE", "Proforma ou facture non soumis / non signé / non scellé / non daté"),
            new MotifDef("LISTE_BENEFICIAIRES", "Liste des bénéficiaires effectifs"),
            new MotifDef("CERTIFICAT_BONNE_EXECUTION", "Certificat de bonne exécution non soumis"),
            new MotifDef("LETTRE_SERVICE_CREDIT", "Lettre de demande service à crédit non retracée"),
            new MotifDef("CONTRAT", "Contrat non soumis / non signé / non scellé / non daté"),
            new MotifDef("AVIS_CSC_CA", "Avis de la CSCCA non soumis"),
            new MotifDef("AVIS_CNMP", "Avis de la CNMP sur les procédures non soumis"),
            new MotifDef("CAUTION_GARANTIE", "Absence de caution de garantie"),
            new MotifDef("AVIS_ATTRIBUTION", "Avis d'attribution définitive du marché"),
            new MotifDef("PATENTE_CIP", "Patente non valide / CIP non soumis / NIF incorrect / Quitus fiscal non soumis"),
            new MotifDef("ATTESTATION_SERVICE_FAIT", "Attestation de service fait non annexée"),
            new MotifDef("CUMUL_EMPLOI", "Cumul d'emploi"),
            new MotifDef("GARANTIE_RESTITUTION", "Garantie de restitution des avances non constituée"),
            new MotifDef("VALIDATION_CNMP", "Absence de la validation finale du marché par la CNMP"),
            new MotifDef("AUTORISATION_PM", "Absence de l'autorisation du PM"),
            new MotifDef("FRACTIONNEMENT", "Fractionnement illégal de marché"),
            new MotifDef("AUTRES", "Autres à spécifier")
    );

    // ============================================================
    // MÉTHODES UTILITAIRES
    // ============================================================

    public static MotifDef getByCode(String code) {
        if (code == null) return null;
        return TOUS_LES_MOTIFS.stream()
                .filter(m -> m.code().equals(code))
                .findFirst()
                .orElse(null);
    }

    public static int count() {
        return TOUS_LES_MOTIFS.size();
    }
}