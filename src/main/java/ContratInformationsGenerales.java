import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;


public class ContratInformationsGenerales extends JPanel {

    private final  JTable tableInfo;
    private final DefaultTableModel modelInfo;
    private final JLabel sectionTitle;
    private final JPanel wrapper;
    
    private static final Color COLOR_PRIMARY = new Color(30, 58, 138);
    private static final Color COLOR_BORDER = new Color(226, 232, 240);
    private static final int ROW_HEIGHT = 28;
    private static final int HEADER_HEIGHT = 30;

    public ContratInformationsGenerales() {
        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(8, 5, 10, 5));

        // Titre de section
        sectionTitle = new JLabel("I - INFORMATIONS GÉNÉRALES DU CONTRAT", JLabel.CENTER);
        sectionTitle.setFont(new Font("Segoe UI", Font.BOLD, 13));
        sectionTitle.setForeground(COLOR_PRIMARY);
        sectionTitle.setBorder(new EmptyBorder(0, 0, 8, 0));
        add(sectionTitle, BorderLayout.NORTH);

        // Colonnes du tableau
        String[] colonnes = {"Caractéristique", "Données du Contrat"};
        modelInfo = new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tableInfo = new JTable(modelInfo);
        tableInfo.setRowHeight(ROW_HEIGHT);
        tableInfo.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        tableInfo.setGridColor(COLOR_BORDER);
        tableInfo.setShowVerticalLines(false);

        // Style des en-têtes
        JTableHeader header = tableInfo.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 12));
        header.setBackground(COLOR_PRIMARY);
        header.setForeground(Color.WHITE);
        header.setPreferredSize(new Dimension(100, HEADER_HEIGHT));

        // Alignement des cellules
        DefaultTableCellRenderer leftRenderer = new DefaultTableCellRenderer();
        leftRenderer.setHorizontalAlignment(JLabel.LEFT);
        leftRenderer.setBorder(new EmptyBorder(4, 12, 4, 12));
        
        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer();
        rightRenderer.setHorizontalAlignment(JLabel.LEFT);
        rightRenderer.setBorder(new EmptyBorder(4, 12, 4, 12));

        tableInfo.getColumnModel().getColumn(0).setCellRenderer(leftRenderer);
        tableInfo.getColumnModel().getColumn(1).setCellRenderer(rightRenderer);
        
        // Largeurs des colonnes
        tableInfo.getColumnModel().getColumn(0).setPreferredWidth(200);
        tableInfo.getColumnModel().getColumn(0).setMaxWidth(250);
        tableInfo.getColumnModel().getColumn(1).setPreferredWidth(400);

        wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(Color.WHITE);
        wrapper.setBorder(BorderFactory.createLineBorder(COLOR_BORDER, 1));
        wrapper.add(tableInfo.getTableHeader(), BorderLayout.NORTH);
        wrapper.add(tableInfo, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);
        
        setPreferredSize(new Dimension(getPreferredSize().width, 260));
    }

    @SuppressWarnings("RedundantStringToString")
    public void alimenterDonnees(Contrat contrat, double pourcentageExecution) {
        if (contrat == null) return;

        modelInfo.setRowCount(0);

        // Ajout des lignes
        modelInfo.addRow(new Object[]{"Entreprise Titulaire", 
            contrat.getEntreprise() != null ? contrat.getEntreprise() : ""});
        modelInfo.addRow(new Object[]{"Objet du Marché", 
            contrat.getObjet() != null ? contrat.getObjet() : ""});
        modelInfo.addRow(new Object[]{"Durée d'Exécution", 
            contrat.getDureeMois() > 0 ? contrat.getDureeMois() + " mois" : "Non spécifiée"});
        modelInfo.addRow(new Object[]{"Date d'Entrée en Vigueur", 
            contrat.getDateEntreeEnVigueur() != null ? contrat.getDateEntreeEnVigueur().toString() : ""});
        modelInfo.addRow(new Object[]{"Date Fin Prévue", 
            contrat.getDateFinPrevue() != null ? contrat.getDateFinPrevue().toString() : ""});
        modelInfo.addRow(new Object[]{"Statut", 
            contrat.getStatut() != null ? contrat.getStatut() : ""});
        modelInfo.addRow(new Object[]{"État d'Exécution", 
            String.format("%.2f %%", pourcentageExecution)});

        recalculerHauteur();
        revalidate();
        repaint();
    }

    public void mettreAJourPourcentage(double pourcentageExecution) {
        for (int i = 0; i < modelInfo.getRowCount(); i++) {
            if ("État d'Exécution".equals(modelInfo.getValueAt(i, 0))) {
                modelInfo.setValueAt(String.format("%.2f %%", pourcentageExecution), i, 1);
                break;
            }
        }
    }

    private void recalculerHauteur() {
        int nbLignes = Math.max(modelInfo.getRowCount(), 7);
        int hauteurTotale = 30 + HEADER_HEIGHT + (nbLignes * ROW_HEIGHT) + 15;
        
        setPreferredSize(new Dimension(getPreferredSize().width, hauteurTotale));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, hauteurTotale));
        setMinimumSize(new Dimension(200, hauteurTotale));
        
        revalidate();
        repaint();
    }
}