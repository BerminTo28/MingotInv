import java.sql.Connection;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Constantes {


     public static final int PROJET_ID_LENGTH = 11;

    
    public static final String BUDGET_INITIAL      = "INITIAL";
    public static final String BUDGET_RECTIFICATIF = "RECTIFICATIF";
    public static final String BUDGET_RECONDUIT    = "RECONDUIT";
    public static final String BUDGET_RECTIFICATIF2    = "RECTIFICATIF2";


    public static final int DIGIT_1_POUVOIR_EXECUTIF        = 1;
    public static final int DIGIT_1_POUVOIR_LEGISLATIF      = 2;
    public static final int DIGIT_1_POUVOIR_JUDICIAIRE      = 3;
    public static final int DIGIT_1_INSTITUTIONS_AUTONOMES  = 4;

    public static final int DIGIT_2_SECTEUR_ECONOMIQUE = 1;
    public static final int DIGIT_2_SECTEUR_POLITIQUE  = 2;
    public static final int DIGIT_2_SECTEUR_SOCIAL     = 3;
    public static final int DIGIT_2_SECTEUR_CULTUREL   = 4;

    public static final int DIGIT_5_INTERNE = 1;
    public static final int DIGIT_5_EXTERNE = 2;


    public static final int ETAPE_SAISIE                    = 10;
    public static final int ETAPE_VERIFICATION              = 20;
    public static final int ETAPE_TRANSFERT                 = 30;
    public static final int ETAPE_AUTORISATION              = 40;
    public static final int ETAPE_AUTORISATION_ERREUR       = 45;
    public static final int ETAPE_COMPTABILISATION          = 50;
    public static final int ETAPE_COMPTABILISATION_ERREUR   = 55;
    public static final int ETAPE_TRAITEMENT                = 60;
    public static final int ETAPE_ANNULATION                = 99;

    public static final String ETAPE_SAISIE_LIB                  = "Saisie";
    public static final String ETAPE_VERIFICATION_LIB            = "Vérification";
    public static final String ETAPE_TRANSFERT_LIB               = "Transfert";
    public static final String ETAPE_AUTORISATION_LIB            = "Autorisation";
    public static final String ETAPE_AUTORISATION_ERREUR_LIB     = "Autorisation avec Erreur";
    public static final String ETAPE_COMPTABILISATION_LIB        = "Comptabilisation";
    public static final String ETAPE_COMPTABILISATION_ERREUR_LIB = "Comptabilisation avec Erreur";
    public static final String ETAPE_TRAITEMENT_LIB              = "Traitement";
    public static final String ETAPE_ANNULATION_LIB              = "Annulation";

    // ==================== ENUMS ====================
    public enum StatutExecution {
        TRAITE("Traité"),
        EN_ATTENTE("EN ATTENTE"),
        EN_COURS("EN COURS");

        private final String valeur;
        StatutExecution(String valeur) { this.valeur = valeur; }
        public String getValeur() { return valeur; }
    }

    public enum CaseACocher {
        AVIS_CNMP("Avis CNMP"),
        AVIS_CSC_CA("Avis CSC/CA"),
        CAUTION_AVANCE("Caution d'avance de Demarrage"),
        GARANTIE_BONNE_EXECUTION("Garantie de bonne exécution du contrat");

        private final String libelle;
        CaseACocher(String libelle) { this.libelle = libelle; }
        public String getLibelle() { return libelle; }
    }


    public static final Map<String, String> DEPARTEMENTS = new LinkedHashMap<>();
    public static final List<String> CODES_DEPARTEMENTS_PHYSIQUES = new ArrayList<>();
    public static final Map<String, String> DEPT_NAME_TO_CODE = new HashMap<>();
    public static final Map<String, String> GEOJSON_TO_CODE = new HashMap<>();
    public static final Map<String, String> CODE_TO_GEOJSON = new HashMap<>();
    public static final Map<String, String> SIGLE_DEFINITIONS = new LinkedHashMap<>();
    public static final Map<String, String> CODE_TO_SIGLE = new LinkedHashMap<>();
    public static final Map<String, String> LIBELLE_TO_CODE = new HashMap<>();

    public static synchronized void chargerReferentiels(Connection conn) throws SQLException {
        List<Ministere> ministeres = new MinistereToCode().listerTous(conn);
        List<Departement> departements = new DepartementData().listerTous(conn);

        SIGLE_DEFINITIONS.clear();
        CODE_TO_SIGLE.clear();
        LIBELLE_TO_CODE.clear();
        for (Ministere ministere : ministeres) {
            String code = ministere.getCode().trim();
            String nom = ministere.getNom().trim();
            String sigle = ministere.getSigle() == null
                    ? "" : ministere.getSigle().trim();
            String libelle = sigle.isEmpty() ? nom : sigle + " - " + nom;

            SIGLE_DEFINITIONS.put(code, libelle);
            LIBELLE_TO_CODE.put(libelle.toLowerCase(Locale.ROOT), code);
            LIBELLE_TO_CODE.put(nom.toLowerCase(Locale.ROOT), code);
            if (!sigle.isEmpty()) {
                CODE_TO_SIGLE.put(code, sigle);
                LIBELLE_TO_CODE.put(sigle.toLowerCase(Locale.ROOT), code);
            }
        }

        DEPARTEMENTS.clear();
        CODES_DEPARTEMENTS_PHYSIQUES.clear();
        DEPT_NAME_TO_CODE.clear();
        GEOJSON_TO_CODE.clear();
        CODE_TO_GEOJSON.clear();
        for (Departement departement : departements) {
            String code = departement.getCode().trim();
            String nom = departement.getNom().trim();
            DEPARTEMENTS.put(code, nom);
            DEPT_NAME_TO_CODE.put(nom.toLowerCase(Locale.ROOT), code);
            String nomNormalise = normaliserNomDepartement(nom);
            DEPT_NAME_TO_CODE.put(nomNormalise, code);
            if ("grandeanse".equals(nomNormalise)) {
                DEPT_NAME_TO_CODE.put("grand'anse", code);
                DEPT_NAME_TO_CODE.put("grandanse", code);
            }
            if (!"00".equals(code)) {
                CODES_DEPARTEMENTS_PHYSIQUES.add(code);
                String codeGeoJson = "HT" + code;
                GEOJSON_TO_CODE.put(codeGeoJson, code);
                CODE_TO_GEOJSON.put(code, codeGeoJson);
            }
        }

        ajouterAliasNational("territoire national");
        ajouterAliasNational("national");
        ajouterAliasNational("tout haïti");
        ajouterAliasNational("tout haiti");
        ajouterAliasNational("haïti");
        ajouterAliasNational("haiti");
    }

    public static void rechargerReferentiels() throws SQLException {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            chargerReferentiels(conn);
        }
    }

    private static void ajouterAliasNational(String alias) {
        if (DEPARTEMENTS.containsKey("00")) {
            DEPT_NAME_TO_CODE.put(alias, "00");
            DEPT_NAME_TO_CODE.put(normaliserNomDepartement(alias), "00");
        }
    }

    private static String normaliserNomDepartement(String nom) {
        if (nom == null) return "";
        return Normalizer.normalize(nom, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]", "");
    }

    public static String resolveMinistereCode(String input) {
        if (input == null || input.isBlank()) return null;
        String t = input.trim();
        if (t.matches("\\d{" + PROJET_ID_LENGTH + "}")) {
            String code4 = t.substring(0, 4);
            return SIGLE_DEFINITIONS.containsKey(code4) ? code4 : null;
        }
        if (t.matches("\\d{12}")) {
            String code4 = t.substring(0, 4);
            return SIGLE_DEFINITIONS.containsKey(code4) ? code4 : null;
        }
        if (SIGLE_DEFINITIONS.containsKey(t)) return t;

        String code = LIBELLE_TO_CODE.get(t.toLowerCase(Locale.ROOT));
        if (code != null) return code;
        for (Map.Entry<String, String> e : CODE_TO_SIGLE.entrySet()) {
            if (e.getValue().equalsIgnoreCase(t)) return e.getKey();
        }
        return null;
    }

    public static String getNomMinistereFromCode(String code4digits) {
        if (code4digits == null) return null;
        String definition = SIGLE_DEFINITIONS.get(code4digits.trim());
        if (definition == null) return null;
        int idx = definition.indexOf(" - ");
        return idx >= 0 ? definition.substring(idx + 3) : definition;
    }

    public static String getLibelleFromCode(String code4digits) {
        if (code4digits == null) return null;
        return SIGLE_DEFINITIONS.get(code4digits.trim());
    }

    public static String getNomMinistere(String input) {
        String code = resolveMinistereCode(input);
        return code != null ? getNomMinistereFromCode(code) : null;
    }

    public static String getSigleFromLibelle(String libelle) {
        if (libelle == null) return null;
        String code = LIBELLE_TO_CODE.get(libelle.trim().toLowerCase(Locale.ROOT));
        return code != null ? CODE_TO_SIGLE.get(code) : null;
    }

    public static final Map<Integer, String> ARTICLES = new HashMap<>();
    static {
        ARTICLES.put(1, "Dépenses de Personnel");
        ARTICLES.put(2, "Services et Charges Diverses");
        ARTICLES.put(3, "Achat de Biens de Consommation");
        ARTICLES.put(4, "Immobilisations Corporelles");
        ARTICLES.put(5, "Immobilisations Incorporelles");
        ARTICLES.put(6, "Prets, Avances, Prise de Participation");
        ARTICLES.put(7, "Subventions");
        ARTICLES.put(8, "Amortissement de la dette Publique");
        ARTICLES.put(9, "Autres Dépenses non ventilées");
    }

    // ==================== PSDH : GRANDS CHANTIERS ====================
    public static final int CHANTIER_REFONDATION_TERRITORIALE     = 1;
    public static final int CHANTIER_REFONDATION_ECONOMIQUE       = 2;
    public static final int CHANTIER_REFONDATION_SOCIALE          = 3;
    public static final int CHANTIER_REFONDATION_INSTITUTIONNELLE = 4;

    public static final Map<Integer, String> CHANTIERS = new LinkedHashMap<>();
    public static final Map<Integer, Map<String, String>> SOUS_CHANTIERS_PAR_CHANTIER = new LinkedHashMap<>();

    static {
        // ---------- CHANTIER 1 : REFONDATION TERRITORIALE ----------
        CHANTIERS.put(CHANTIER_REFONDATION_TERRITORIALE, "La refondation territoriale");
        Map<String, String> sousChantiers1 = new LinkedHashMap<>();
        sousChantiers1.put("1.1", "Aménager et développer les territoires");
        sousChantiers1.put("1.2", "Gérer l'environnement");
        sousChantiers1.put("1.3", "Gérer les bassins versants");
        sousChantiers1.put("1.4", "Rénover l'urbain");
        sousChantiers1.put("1.5", "Mettre en place le réseau de transport national");
        sousChantiers1.put("1.6", "Accroître l'électrification du pays");
        sousChantiers1.put("1.7", "Poursuivre l'expansion des communications et le maillage numérique du territoire");
        sousChantiers1.put("1.8", "Étendre les services d'alimentation en eau potable et d'assainissement");
        SOUS_CHANTIERS_PAR_CHANTIER.put(CHANTIER_REFONDATION_TERRITORIALE, sousChantiers1);

        // ---------- CHANTIER 2 : REFONDATION ÉCONOMIQUE ----------
        CHANTIERS.put(CHANTIER_REFONDATION_ECONOMIQUE, "La refondation économique");
        Map<String, String> sousChantiers2 = new LinkedHashMap<>();
        sousChantiers2.put("2.1", "Mettre en place une gouvernance active pour une croissance économique accélérée et équilibrée");
        sousChantiers2.put("2.2", "Moderniser et dynamiser l'agriculture et l'élevage");
        sousChantiers2.put("2.3", "Moderniser et dynamiser la pêche");
        sousChantiers2.put("2.4", "Appuyer le développement industriel");
        sousChantiers2.put("2.5", "Moderniser et dynamiser le secteur des services");
        sousChantiers2.put("2.6", "Appuyer le développement du tourisme");
        sousChantiers2.put("2.7", "Mettre en valeur les ressources minérales et énergétiques");
        sousChantiers2.put("2.8", "Assurer le développement de l'emploi");
        SOUS_CHANTIERS_PAR_CHANTIER.put(CHANTIER_REFONDATION_ECONOMIQUE, sousChantiers2);

        // ---------- CHANTIER 3 : REFONDATION SOCIALE ----------
        CHANTIERS.put(CHANTIER_REFONDATION_SOCIALE, "La refondation sociale");
        Map<String, String> sousChantiers3 = new LinkedHashMap<>();
        sousChantiers3.put("3.1", "Renforcer l'enseignement supérieur et la formation professionnelle et technique");
        sousChantiers3.put("3.2", "Accroître l'accès à l'éducation préscolaire, fondamentale et secondaire");
        sousChantiers3.put("3.3", "Accroître l'accès aux services de santé");
        sousChantiers3.put("3.4", "Protéger et valoriser les biens culturels et soutenir la création culturelle");
        sousChantiers3.put("3.5", "Accroître l'accès au logement");
        sousChantiers3.put("3.6", "Assurer le développement de l'action civique, du sport, des loisirs et de la jeunesse");
        sousChantiers3.put("3.7", "Mettre en place un système d'assurance sociale pour tous les travailleurs");
        sousChantiers3.put("3.8", "Organiser la solidarité sociale");
        sousChantiers3.put("3.9", "Assurer l'égalité de genre");
        SOUS_CHANTIERS_PAR_CHANTIER.put(CHANTIER_REFONDATION_SOCIALE, sousChantiers3);

        // ---------- CHANTIER 4 : REFONDATION INSTITUTIONNELLE ----------
        CHANTIERS.put(CHANTIER_REFONDATION_INSTITUTIONNELLE, "La refondation institutionnelle");
        Map<String, String> sousChantiers4 = new LinkedHashMap<>();
        sousChantiers4.put("4.1", "Réviser le cadre légal");
        sousChantiers4.put("4.2", "Renforcer les institutions démocratiques nationales");
        sousChantiers4.put("4.3", "Moderniser l'administration centrale");
        sousChantiers4.put("4.4", "Moderniser l'administration déconcentrée");
        sousChantiers4.put("4.5", "Décentraliser");
        sousChantiers4.put("4.6", "Renforcer la société civile");
        sousChantiers4.put("4.7", "Renforcer l'administration de la justice et de la sécurité");
        SOUS_CHANTIERS_PAR_CHANTIER.put(CHANTIER_REFONDATION_INSTITUTIONNELLE, sousChantiers4);
    }

    // ==================== MÉTHODES CHANTIERS ====================

    public static boolean isValidChantier(Integer code) {
        return code != null && CHANTIERS.containsKey(code);
    }

    public static String getChantierLibelle(Integer code) {
        return CHANTIERS.get(code);
    }

    public static Integer getGrandChantierIdFromLibelle(String input) {
        if (input == null || input.isBlank()) return null;
        String lower = input.toLowerCase().trim();

        if (lower.contains("territorial"))    return CHANTIER_REFONDATION_TERRITORIALE;
        if (lower.contains("économique") || lower.contains("economique"))
                                              return CHANTIER_REFONDATION_ECONOMIQUE;
        if (lower.contains("social"))         return CHANTIER_REFONDATION_SOCIALE;
        if (lower.contains("institutionnel")) return CHANTIER_REFONDATION_INSTITUTIONNELLE;

        try {
            String digitsOnly = lower.split("\\.")[0].replaceAll("[^0-9]", "");
            if (!digitsOnly.isEmpty()) {
                int id = Integer.parseInt(digitsOnly);
                if (CHANTIERS.containsKey(id)) return id;
            }
        } catch (NumberFormatException ignored) {}

        return null;
    }

    public static Map<String, String> getSousChantiersDuChantier(int chantierId) {
        return SOUS_CHANTIERS_PAR_CHANTIER.getOrDefault(chantierId, new LinkedHashMap<>());
    }

    public static boolean isValidSousChantier(int chantierId, String sousChantierCode) {
        Map<String, String> sousChantiers = SOUS_CHANTIERS_PAR_CHANTIER.get(chantierId);
        return sousChantiers != null && sousChantiers.containsKey(sousChantierCode);
    }

    public static String getSousChantierLibelle(String sousChantierCode) {
        if (sousChantierCode == null || !sousChantierCode.contains(".")) return null;
        try {
            int chantierId = Integer.parseInt(sousChantierCode.split("\\.")[0]);
            Map<String, String> sousChantiers = SOUS_CHANTIERS_PAR_CHANTIER.get(chantierId);
            return sousChantiers != null ? sousChantiers.get(sousChantierCode) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ============================================================
    //  DÉPARTEMENTS : MÉTHODES
    // ============================================================

    public static String getDepartementLibelle(String code) {
        if (code == null) return null;
        String normalized = normalizeDepartmentCode(code);
        return DEPARTEMENTS.get(normalized);
    }

    public static String getDepartementCode(String libelle) {
        if (libelle == null) return null;
        String exact = DEPT_NAME_TO_CODE.get(libelle.toLowerCase(Locale.ROOT).trim());
        if (exact != null) return exact;
        return DEPT_NAME_TO_CODE.get(normaliserNomDepartement(libelle));
    }

    /**
     * Normalise un code ou un nom de département en code interne à 2 chiffres.
     *
     * Règles :
     *   - "00"  → Territoire National (agrégation totale, toute la carte)
     *   - "01".."10" → département physique
     *   - "HTxx" → xx (correspondance directe avec le GeoJSON)
     *   - nom en lettres ("Artibonite", "Nord-Ouest", "Haïti", ...) → code
     */
    public static String normalizeDepartmentCode(String input) {
        if (input == null || input.isBlank()) return null;

        String trimmed = input.trim();

        // 1) Déjà un code à 2 chiffres enregistré.
        if (trimmed.matches("\\d{2}")) {
            if (DEPARTEMENTS.containsKey(trimmed)) return trimmed;
        }

        // 2) Code numérique → format sur 2 chiffres.
        if (trimmed.matches("\\d{1,2}")) {
            try {
                int code = Integer.parseInt(trimmed);
                String formatted = String.format(Locale.ROOT, "%02d", code);
                if (DEPARTEMENTS.containsKey(formatted)) return formatted;
            } catch (NumberFormatException ignored) {}
        }

        // 3) Code GeoJSON HTxx → xx.
        if (trimmed.toUpperCase().matches("HT\\d{2}")) {
            String code = GEOJSON_TO_CODE.get(trimmed.toUpperCase(Locale.ROOT));
            if (code != null && DEPARTEMENTS.containsKey(code)) return code;
        }

        // 4) Nom de département chargé depuis la base ou alias national.
        String lower = trimmed.toLowerCase(Locale.ROOT);
        String code = DEPT_NAME_TO_CODE.get(lower);
        if (code != null) return code;

        String nomNormalise = normaliserNomDepartement(trimmed);
        code = DEPT_NAME_TO_CODE.get(nomNormalise);
        if (code != null) return code;

        String meilleurNom = "";
        String meilleurCode = null;
        for (Map.Entry<String, String> entry : DEPARTEMENTS.entrySet()) {
            String candidat = normaliserNomDepartement(entry.getValue());
            if (!nomNormalise.isEmpty()
                    && candidat.length() > meilleurNom.length()
                    && (nomNormalise.contains(candidat)
                    || ("00".equals(entry.getKey()) && candidat.contains(nomNormalise)))) {
                meilleurNom = candidat;
                meilleurCode = entry.getKey();
            }
        }
        if (meilleurCode != null) return meilleurCode;
        return null;
    }

    public static boolean isValidDepartementCode(String code) {
        return code != null && DEPARTEMENTS.containsKey(code);
    }

    /**
     * Vrai si le code représente le "Territoire National" (agrégation totale).
     */
    public static boolean isTerritoireNational(String code) {
        return "00".equals(normalizeDepartmentCode(code));
    }

    /**
     * Vrai si le code représente un département physique (01..10).
     */
    public static boolean isDepartementPhysique(String code) {
        String c = normalizeDepartmentCode(code);
        return c != null && !"00".equals(c) && DEPARTEMENTS.containsKey(c);
    }

    // ==================== MINISTÈRES ====================

    public static String getSigleFromCode(String code4digits) {
        return code4digits == null ? null : CODE_TO_SIGLE.get(code4digits.trim());
    }

    public static String getDefinitionFromCode(String code4digits) {
        return code4digits == null ? null : SIGLE_DEFINITIONS.get(code4digits.trim());
    }

    public static boolean isValidMinistereCode(String code4digits) {
        return code4digits != null
                && SIGLE_DEFINITIONS.containsKey(code4digits.trim());
    }

    // ==================== VALIDATIONS ====================

    public static boolean isValidGrandChantier(Double valeur) {
        if (valeur == null) return false;
        int v = valeur.intValue();
        return v >= 1 && v <= 5;
    }

   public static boolean isValidProjetIdComplet(String projetId) {
    return isValidProjetId(projetId);
}

    public static String getArticleLibelle(int firstDigit) {
        return ARTICLES.getOrDefault(firstDigit, "");
    }

    public static boolean isValidAlineaId(String alineaId) {
        return alineaId != null && alineaId.matches("\\d{3}");
    }

    public static boolean isValidEtapeId(int etapeId) {
        return etapeId == ETAPE_SAISIE
                || etapeId == ETAPE_VERIFICATION
                || etapeId == ETAPE_TRANSFERT
                || etapeId == ETAPE_AUTORISATION
                || etapeId == ETAPE_AUTORISATION_ERREUR
                || etapeId == ETAPE_COMPTABILISATION
                || etapeId == ETAPE_COMPTABILISATION_ERREUR
                || etapeId == ETAPE_TRAITEMENT
                || etapeId == ETAPE_ANNULATION;
    }

    public static String getEtapeLibelle(int etapeId) {
        return switch (etapeId) {
            case ETAPE_SAISIE                  -> ETAPE_SAISIE_LIB;
            case ETAPE_VERIFICATION            -> ETAPE_VERIFICATION_LIB;
            case ETAPE_TRANSFERT               -> ETAPE_TRANSFERT_LIB;
            case ETAPE_AUTORISATION            -> ETAPE_AUTORISATION_LIB;
            case ETAPE_AUTORISATION_ERREUR     -> ETAPE_AUTORISATION_ERREUR_LIB;
            case ETAPE_COMPTABILISATION        -> ETAPE_COMPTABILISATION_LIB;
            case ETAPE_COMPTABILISATION_ERREUR -> ETAPE_COMPTABILISATION_ERREUR_LIB;
            case ETAPE_TRAITEMENT              -> ETAPE_TRAITEMENT_LIB;
            case ETAPE_ANNULATION              -> ETAPE_ANNULATION_LIB;
            default -> "Inconnu";
        };
    }

    public static String getPouvoirLibelle(int digit) {
        return switch (digit) {
            case 1 -> "Pouvoir Exécutif";
            case 2 -> "Pouvoir Législatif";
            case 3 -> "Pouvoir Judiciaire";
            case 4 -> "Institutions Autonomes";
            default -> "Inconnu";
        };
    }

    public static String getSecteurLibelle(int digit) {
        return switch (digit) {
            case 1 -> "Secteur Économique";
            case 2 -> "Secteur Politique";
            case 3 -> "Secteur Social";
            case 4 -> "Secteur Culturel";
            default -> "Inconnu";
        };
    }

    public static boolean isValidProjetId(String projetId) {
    if (projetId == null) return false;
    if (projetId.length() != PROJET_ID_LENGTH) return false;
    if (!projetId.matches("\\d{" + PROJET_ID_LENGTH + "}")) return false;

    int premier   = Character.getNumericValue(projetId.charAt(0));
    int second    = Character.getNumericValue(projetId.charAt(1));
    int cinquieme = Character.getNumericValue(projetId.charAt(4));

    if (premier   < 1 || premier   > 4) return false;
    if (second    < 1 || second    > 4) return false;
    if (cinquieme < 1 || cinquieme > 2) return false;

    String code4 = projetId.substring(0, 4);
    return isValidMinistereCode(code4);
}

public static String normalizeProjetId(String projetId) {
    if (projetId == null) return null;
    String cleaned = projetId.replaceAll("[^0-9]", "");
    return cleaned.length() == PROJET_ID_LENGTH ? cleaned : null;
}

public static void validerProjetId(String projetId) {

    if (projetId == null || projetId.isBlank()) {
        throw new IllegalArgumentException(
            "L'identifiant du projet est obligatoire.");
    }

    String cleaned = projetId.trim();

    if (cleaned.length() != PROJET_ID_LENGTH) {
        throw new IllegalArgumentException(
            "L'identifiant du projet doit contenir exactement "
            + PROJET_ID_LENGTH + " chiffres (actuellement : "
            + cleaned.length() + ").");
    }

    if (!cleaned.matches("\\d{" + PROJET_ID_LENGTH + "}")) {
        throw new IllegalArgumentException(
            "L'identifiant du projet ne doit contenir que des chiffres.");
    }

    int premier = Character.getNumericValue(cleaned.charAt(0));
    if (premier < 1 || premier > 4) {
        throw new IllegalArgumentException(
            "Le 1er chiffre de l'identifiant projet doit être entre 1 et 4 "
            + "(pouvoir : exécutif=1, législatif=2, judiciaire=3, "
            + "institutions autonomes=4).");
    }

    int second = Character.getNumericValue(cleaned.charAt(1));
    if (second < 1 || second > 4) {
        throw new IllegalArgumentException(
            "Le 2e chiffre de l'identifiant projet doit être entre 1 et 4 "
            + "(secteur : économique=1, politique=2, social=3, culturel=4).");
    }

    int cinquieme = Character.getNumericValue(cleaned.charAt(4));
    if (cinquieme < 1 || cinquieme > 2) {
        throw new IllegalArgumentException(
            "Le 5e chiffre de l'identifiant projet doit être 1 ou 2 "
            + "(interne / externe).");
    }

    String code4 = cleaned.substring(0, 4);
    if (!isValidMinistereCode(code4)) {
        throw new IllegalArgumentException(
            "Les 4 premiers chiffres de l'identifiant projet doivent "
            + "correspondre à un code ministère valide "
            + "(ex: 1112 pour le MEF).");
    }
}

public static String construireProjetId(int premier, int second,
                                        String ministereCode,
                                        int cinquieme, String reste) {

    if (premier < 1 || premier > 4) {
        throw new IllegalArgumentException("Le 1er chiffre doit être entre 1 et 4.");
    }
    if (second < 1 || second > 4) {
        throw new IllegalArgumentException("Le 2e chiffre doit être entre 1 et 4.");
    }
    if (cinquieme < 1 || cinquieme > 2) {
        throw new IllegalArgumentException("Le 5e chiffre doit être 1 ou 2.");
    }
    if (ministereCode == null || !ministereCode.matches("\\d{4}")) {
        throw new IllegalArgumentException("Le code ministère doit être 4 chiffres.");
    }
    if (!isValidMinistereCode(ministereCode)) {
        throw new IllegalArgumentException(
            "Code ministère inconnu : " + ministereCode);
    }

    String suffix = reste == null ? "" : reste.replaceAll("[^0-9]", "");

    // 3e et 4e chiffres = les 2 derniers du code ministère
    String corps = String.valueOf(premier) + second
                 + ministereCode.substring(2)
                 + cinquieme
                 + suffix;

    if (corps.length() != PROJET_ID_LENGTH) {
        throw new IllegalArgumentException(
            "Le suffixe doit contenir " + (PROJET_ID_LENGTH - 5)
            + " chiffres pour compléter les "
            + PROJET_ID_LENGTH + " caractères (actuellement : "
            + corps.length() + ").");
    }

    return corps;
}

    public static String getOrigineLibelle(int digit) {
        if (digit == 1) return "Interne";
        if (digit == 2) return "Externe";
        return "Inconnu";
    }

    // ==================== EXTRACTIONS PROJET_ID ====================

    public static String getChapitreCode(String projetId) {
        if (projetId != null && projetId.length() >= 5) return projetId.substring(0, 5);
        return "";
    }

    public static String getSectionCode(String projetId) {
        if (projetId != null && projetId.length() >= 7) return projetId.substring(0, 7);
        return "";
    }

    public static String getProgrammeCode(String projetId) {
        if (projetId != null && projetId.length() >= 9) return projetId.substring(0, 9);
        return "";
    }

    public static int getArticleFromAlinea(String alinea) {
        if (alinea == null || alinea.isBlank()) return 0;
        try {
            char premier = alinea.trim().charAt(0);
            return Character.getNumericValue(premier);
        } catch (Exception e) {
            return 0;
        }
    }

    public static String getArticleLibelleFromAlinea(String alinea) {
        int article = getArticleFromAlinea(alinea);
        return ARTICLES.getOrDefault(article, "");
    }

    private Constantes() {}
}