import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


public class SectionRapport {

    private final String code;
    private String titre;
    private final List<ParagrapheEditable> paragraphes;

    public SectionRapport(String code, String titre) {
        this.code = code;
        this.titre = titre;
        this.paragraphes = new ArrayList<>();
    }

    public String getCode() {
        return code;
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public List<ParagrapheEditable> getParagraphes() {
        return Collections.unmodifiableList(paragraphes);
    }

    public ParagrapheEditable ajouterParagraphe(String texte) {
        ParagrapheEditable p = new ParagrapheEditable(texte);
        paragraphes.add(p);
        return p;
    }

    public ParagrapheEditable ajouterParagraphe(String sousTitre, String texte) {
        ParagrapheEditable p = new ParagrapheEditable(sousTitre, texte);
        paragraphes.add(p);
        return p;
    }

    public void ajouterParagrapheA(int index, ParagrapheEditable paragraphe) {
        paragraphes.add(index, paragraphe);
    }

    public boolean modifierParagraphe(int index, String nouveauTexte) {
        if (index < 0 || index >= paragraphes.size() || nouveauTexte == null) {
            return false;
        }
        String titreExistant = paragraphes.get(index).getSousTitre();
        paragraphes.set(index, new ParagrapheEditable(titreExistant, nouveauTexte));
        return true;
    }

    public ParagrapheEditable supprimerParagrapheA(int index) {
        return paragraphes.remove(index);
    }

    public ParagrapheEditable paragraphe(int index) {
        return paragraphes.get(index);
    }

    public int remplacerMotDansSection(String ancienMot, String nouveauMot, boolean sensibleCasse) {
        int total = 0;
        for (ParagrapheEditable p : paragraphes) {
            total += p.remplacerMotDansParagraphe(ancienMot, nouveauMot, sensibleCasse);
        }
        return total;
    }

    public String rendreTexte() {
        StringBuilder sb = new StringBuilder();
        if (titre != null && !titre.isBlank()) {
            sb.append("=== ").append(titre.trim()).append(" ===\n");
        }
        for (int i = 0; i < paragraphes.size(); i++) {
            if (i > 0) {
                sb.append("\n\n");
            }
            sb.append(paragraphes.get(i).rendreTexte());
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return rendreTexte();
    }
}