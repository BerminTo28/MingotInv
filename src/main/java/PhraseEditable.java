
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class PhraseEditable {

    private final List<String> mots;

    public PhraseEditable(String phraseInitiale) {
        this.mots = new ArrayList<>();
        if (phraseInitiale != null && !phraseInitiale.isBlank()) {
            this.mots.addAll(decouperEnMots(phraseInitiale.trim()));
        }
    }

    public static List<String> decouperEnMots(String texte) {
        if (texte == null || texte.isBlank()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(texte.trim().split("\\s+")));
    }

    public List<String> getMots() {
        return Collections.unmodifiableList(mots);
    }

    public int nombreMots() {
        return mots.size();
    }

    public void ajouterMot(String mot) {
        if (mot != null && !mot.isBlank()) {
            mots.addAll(decouperEnMots(mot));
        }
    }

    public void ajouterMotA(int index, String mot) {
        if (index < 0 || index > mots.size()) {
            throw new IndexOutOfBoundsException("Index de mot invalide : " + index);
        }
        if (mot != null && !mot.isBlank()) {
            mots.addAll(index, decouperEnMots(mot));
        }
    }

    public boolean modifierMot(int index, String nouveauMot) {
        if (index < 0 || index >= mots.size() || nouveauMot == null || nouveauMot.isBlank()) {
            return false;
        }
        List<String> remplacement = decouperEnMots(nouveauMot);
        mots.remove(index);
        mots.addAll(index, remplacement);
        return true;
    }

    public int remplacerMot(String ancienMot, String nouveauMot, boolean sensibleCasse) {
        if (ancienMot == null || nouveauMot == null) {
            return 0;
        }
        int remplacements = 0;
        for (int i = 0; i < mots.size(); i++) {
            String courant = mots.get(i);
            boolean match = sensibleCasse
                    ? courant.equals(ancienMot)
                    : courant.equalsIgnoreCase(ancienMot);
            if (match) {
                List<String> parts = decouperEnMots(nouveauMot);
                mots.remove(i);
                mots.addAll(i, parts);
                i += Math.max(0, parts.size() - 1);
                remplacements++;
            }
        }
        return remplacements;
    }

    public String supprimerMotA(int index) {
        if (index < 0 || index >= mots.size()) {
            throw new IndexOutOfBoundsException("Index de mot invalide : " + index);
        }
        return mots.remove(index);
    }

    public boolean supprimerMot(String mot, boolean sensibleCasse) {
        if (mot == null) {
            return false;
        }
        for (int i = 0; i < mots.size(); i++) {
            boolean match = sensibleCasse
                    ? mots.get(i).equals(mot)
                    : mots.get(i).equalsIgnoreCase(mot);
            if (match) {
                mots.remove(i);
                return true;
            }
        }
        return false;
    }

    public String rendreTexte() {
        return String.join(" ", mots)
                .replaceAll("\\s+([.,:;!?])", "$1");
    }

    @Override
    public String toString() {
        return rendreTexte();
    }
}