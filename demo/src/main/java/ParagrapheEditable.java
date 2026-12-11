
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;


public class ParagrapheEditable {

    private String sousTitre;
    private final List<PhraseEditable> phrases;

    public ParagrapheEditable(String texteComplet) {
        this(null, texteComplet);
    }

    public ParagrapheEditable(String sousTitre, String texteComplet) {
        this.sousTitre = sousTitre;
        this.phrases = new ArrayList<>();
        if (texteComplet != null && !texteComplet.isBlank()) {
            for (String p : decouperEnPhrases(texteComplet)) {
                this.phrases.add(new PhraseEditable(p));
            }
        }
    }

    private static List<String> decouperEnPhrases(String texte) {
        List<String> resultat = new ArrayList<>();
        String[] segments = texte.trim().split("(?<=[.!?])\\s+");
        for (String seg : segments) {
            if (!seg.isBlank()) {
                resultat.add(seg.trim());
            }
        }
        return resultat;
    }

    public String getSousTitre() {
        return sousTitre;
    }

    public void setSousTitre(String sousTitre) {
        this.sousTitre = sousTitre;
    }

    public List<PhraseEditable> getPhrases() {
        return Collections.unmodifiableList(phrases);
    }

    public void ajouterPhrase(String textePhrase) {
        if (textePhrase != null && !textePhrase.isBlank()) {
            phrases.add(new PhraseEditable(textePhrase));
        }
    }

    public void ajouterPhraseA(int index, String textePhrase) {
        phrases.add(index, new PhraseEditable(Objects.requireNonNull(textePhrase)));
    }

    public boolean modifierPhrase(int index, String nouveauTexte) {
        if (index < 0 || index >= phrases.size() || nouveauTexte == null) {
            return false;
        }
        phrases.set(index, new PhraseEditable(nouveauTexte));
        return true;
    }

    public PhraseEditable supprimerPhraseA(int index) {
        return phrases.remove(index);
    }

    public PhraseEditable phrase(int index) {
        return phrases.get(index);
    }

    public int remplacerMotDansParagraphe(String ancienMot, String nouveauMot, boolean sensibleCasse) {
        int total = 0;
        for (PhraseEditable phrase : phrases) {
            total += phrase.remplacerMot(ancienMot, nouveauMot, sensibleCasse);
        }
        return total;
    }

    public String rendreTexte() {
        String contenu = rendreContenu();
        if (sousTitre == null || sousTitre.isBlank()) {
            return contenu;
        }
        return sousTitre.trim() + "\n" + contenu;
    }

    public String rendreContenu() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < phrases.size(); i++) {
            if (i > 0) {
                sb.append(" ");
            }
            sb.append(phrases.get(i).rendreTexte());
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return rendreTexte();
    }
}