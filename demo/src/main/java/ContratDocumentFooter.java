import javax.swing.*;
import java.awt.*;


public class ContratDocumentFooter extends JPanel {

    private final JLabel mentionLabel;
    private final JLabel pageLabel;

    public ContratDocumentFooter() {
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(226, 232, 240)));

        // Mention de localisation
        mentionLabel = new JLabel("5, Avenue Charles Sumner, Port-au-Prince, Haïti", JLabel.CENTER);
        mentionLabel.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        mentionLabel.setForeground(new Color(148, 163, 184));

        // Numéro de page (statique pour l'exemple, mais peut être dynamisé)
        pageLabel = new JLabel("Page 1/1", JLabel.RIGHT);
        pageLabel.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        pageLabel.setForeground(new Color(148, 163, 184));

        // Ajout des composants
        add(mentionLabel, BorderLayout.CENTER);
        add(pageLabel, BorderLayout.EAST);

        // Hauteur fixe pour le pied de page (optionnel)
        setPreferredSize(new Dimension(getPreferredSize().width, 35));
    }

    public void mettreAJour(String referenceContrat) {
    }
}