import java.util.List;

public class PiecesJustificatives {

    public record Piece(String code, String libelle, String type, boolean parDefaut) {}

    // ==================== LISTE COMPLÈTE DES PIÈCES ====================
    public static final List<Piece> TOUTES_LES_PIECES = List.of(
        
        // --- Sur factures ---
        new Piece("FACT-01", "Lettre d'Ordonnancement", "FACTURE", false),
        new Piece("FACT-02", "Attestation du service fait signée par l'ordonnateur", "FACTURE", false),
        new Piece("FACT-03", "Facture originale comportant les mentions obligatoires", "FACTURE", false),
        new Piece("FACT-04", "Certificat de Patente valide", "FACTURE", false),
        new Piece("FACT-05", "Carte Identification Professionnelle (CIP)", "FACTURE", false),

        // --- Sur marchés ---
        new Piece("MARCHE-01", "Original du marché (contrat)", "MARCHE", true),
        new Piece("MARCHE-02", "Avis de la Commission Nationale des Marchés Publics (CNMP)", "MARCHE", true),
        new Piece("MARCHE-03", "Avis de la Cour Supérieure des Comptes et du Contentieux Administratif (CSCCA)", "MARCHE", true),
        new Piece("MARCHE-04", "Validation finale de la Commission Nationale des Marchés Publics (CNMP)", "MARCHE", false),
        new Piece("MARCHE-05", "Facture originale", "MARCHE", true),
        new Piece("MARCHE-06", "Garantie de restitution d'avance ou caution d'avance de démarrage", "MARCHE", false),
        new Piece("MARCHE-07", "Garantie de bonne exécution émise par une institution financière ou chèque de direction du fournisseur", "MARCHE", true),
        new Piece("MARCHE-08", "Attestation du service fait signée par l'ordonnateur", "MARCHE", false),
        new Piece("MARCHE-09", "Décompte des travaux exécutés", "MARCHE", true),
        new Piece("MARCHE-10", "Certificat de bonne exécution", "MARCHE", false)
    );

    // ==================== FILTRES ====================
    public static List<Piece> getPiecesParType(String type) {
        return TOUTES_LES_PIECES.stream()
                .filter(p -> p.type().equals(type))
                .toList();
    }

    public static List<Piece> getPiecesFactures() {
        return getPiecesParType("FACTURE");
    }

    public static List<Piece> getPiecesMarches() {
        return getPiecesParType("MARCHE");
    }
}