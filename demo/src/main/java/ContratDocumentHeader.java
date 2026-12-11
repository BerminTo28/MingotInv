import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;


public class ContratDocumentHeader extends JPanel {

    private JLabel lblReference;
    private JLabel lblDate;
    private String referenceNumero = "";
    private LocalDate dateDocument;

    private static final Color COULEUR_TITRE = new Color(0, 86, 179);
    private static final Color COULEUR_TEXTE = new Color(52, 73, 94);

    public ContratDocumentHeader() {
        this.dateDocument = LocalDate.now();
        initUI();
    }

    public ContratDocumentHeader(LocalDate datePersonnalisee) {
        this.dateDocument = (datePersonnalisee != null) ? datePersonnalisee : LocalDate.now();
        initUI();
    }

    private void initUI() {
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, COULEUR_TITRE));
        // Hauteur réduite pour un en-tête plus compact
        setPreferredSize(new Dimension(getPreferredSize().width, 100));

        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setOpaque(false);
        // Réduire les marges internes
        contentPanel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        // Ligne 1: Logo + titre (sur une seule ligne pour gagner de la place)
        JPanel panelHaut = new JPanel(new BorderLayout());
        panelHaut.setOpaque(false);

        // Logo à gauche
        JLabel logoLabel = new JLabel();
        logoLabel.setPreferredSize(new Dimension(40, 40)); // plus petit

        try {
            java.net.URL logoURL = getClass().getResource("/resources/Haiti.png");
            if (logoURL == null) logoURL = getClass().getResource("/Haiti.png");

            if (logoURL != null) {
                ImageIcon logoIcon = new ImageIcon(logoURL);
                Image image = logoIcon.getImage().getScaledInstance(40, 40, Image.SCALE_SMOOTH);
                logoLabel.setIcon(new ImageIcon(image));
            } else {
                logoLabel.setText("🏛️");
                logoLabel.setFont(new Font("Segoe UI", Font.PLAIN, 28));
                logoLabel.setForeground(COULEUR_TITRE);
            }
        } catch (Exception e) {
            logoLabel.setText("🏛️");
            logoLabel.setFont(new Font("Segoe UI", Font.PLAIN, 28));
            logoLabel.setForeground(COULEUR_TITRE);
        }

        // Titres à droite du logo (sur deux lignes)
        JPanel panelTitres = new JPanel();
        panelTitres.setLayout(new BoxLayout(panelTitres, BoxLayout.Y_AXIS));
        panelTitres.setOpaque(false);

        JLabel lblMinistere = new JLabel("MINISTÈRE");
        lblMinistere.setFont(new Font("Segoe UI", Font.BOLD, 14)); // taille réduite
        lblMinistere.setForeground(COULEUR_TITRE);
        lblMinistere.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblEconomie = new JLabel("DE L'ÉCONOMIE ET DES FINANCES");
        lblEconomie.setFont(new Font("Segoe UI", Font.BOLD, 12)); // taille réduite
        lblEconomie.setForeground(COULEUR_TEXTE);
        lblEconomie.setAlignmentX(Component.LEFT_ALIGNMENT);

        panelTitres.add(lblMinistere);
        panelTitres.add(lblEconomie);

        panelHaut.add(logoLabel, BorderLayout.WEST);
        panelHaut.add(panelTitres, BorderLayout.CENTER);

        contentPanel.add(panelHaut);
        // Plus de strut vertical, on passe directement à la ligne suivante

        // Ligne 2: Référence et Date (sur la même ligne)
        JPanel panelBas = new JPanel(new BorderLayout());
        panelBas.setOpaque(false);
        panelBas.setBorder(BorderFactory.createEmptyBorder(5, 0, 0, 0)); // petit espace au-dessus

        JPanel panelReference = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        panelReference.setOpaque(false);

        JLabel lblRefText = new JLabel("Réf. : ");
        lblRefText.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblRefText.setForeground(COULEUR_TEXTE);

        lblReference = new JLabel("_______________");
        lblReference.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblReference.setForeground(COULEUR_TEXTE);

        panelReference.add(lblRefText);
        panelReference.add(lblReference);

        JPanel panelDate = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        panelDate.setOpaque(false);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH);
        String dateFormatee = dateDocument.format(formatter);

        JLabel lblVille = new JLabel("Port-au-Prince, le ");
        lblVille.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        lblVille.setForeground(COULEUR_TEXTE);

        lblDate = new JLabel(dateFormatee);
        lblDate.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblDate.setForeground(COULEUR_TITRE);

        panelDate.add(lblVille);
        panelDate.add(lblDate);

        panelBas.add(panelReference, BorderLayout.WEST);
        panelBas.add(panelDate, BorderLayout.EAST);

        contentPanel.add(panelBas);

        add(contentPanel, BorderLayout.CENTER);
    }

    public void setReference(String reference) {
        this.referenceNumero = reference;
        if (reference != null && !reference.trim().isEmpty()) {
            lblReference.setText(reference);
        } else {
            lblReference.setText("_______________");
        }
    }

    public String getReference() {
        return referenceNumero;
    }

    public void setDate(LocalDate date) {
        if (date != null) {
            this.dateDocument = date;
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH);
            lblDate.setText(date.format(formatter));
        }
    }

    public LocalDate getDate() {
        return dateDocument;
    }

    public void refreshDate() {
        setDate(LocalDate.now());
    }

    /**
     * Méthode appelée par ContratImprimer pour mettre à jour l'en-tête
     * avec la référence du contrat sélectionné.
     */
    public void mettreAJour(String referenceContrat) {
        setReference(referenceContrat);
    }
}