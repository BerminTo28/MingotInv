public final class MinistereProjetValidation {

    private MinistereProjetValidation() {
    }

    public static String determinerEntite(
            String reference,
            String projetId,
            String nomReference) {
        String codeReference = premiersQuatreChiffres(reference);
        if (codeReference.length() < 4) {
            throw new IllegalArgumentException(
                    "Le champ « " + nomReference
                            + " » doit contenir au moins 4 chiffres pour identifier le ministère.");
        }
        if (!Constantes.isValidMinistereCode(codeReference)) {
            throw new IllegalArgumentException(
                    "Le code ministère " + codeReference
                            + " du champ « " + nomReference + " » est inconnu.");
        }

        String codeProjet = premiersQuatreChiffres(projetId);
        if (codeProjet.length() < 4 || !Constantes.isValidMinistereCode(codeProjet)) {
            throw new IllegalArgumentException(
                    "Le code ministère des 4 premiers chiffres du projet est inconnu ou invalide.");
        }
        if (!codeReference.equals(codeProjet)) {
            throw new IllegalArgumentException(
                    "Le code ministère du champ « " + nomReference + " » (" + codeReference
                            + ") ne correspond pas à celui du projet (" + codeProjet
                            + "). Les 4 premiers chiffres doivent être identiques.");
        }

        return Constantes.getLibelleFromCode(codeReference);
    }

    private static String premiersQuatreChiffres(String valeur) {
        if (valeur == null) return "";
        String chiffres = valeur.replaceAll("\\D", "");
        return chiffres.length() <= 4 ? chiffres : chiffres.substring(0, 4);
    }
}
