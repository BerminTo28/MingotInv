import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DecimalFormat;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

/**
 * Panneau de résumé financier - Version avec tableau original
 */
public class ContratResumeFinancier extends JPanel {

    private final JTable tableFinanciere;
    private final DefaultTableModel modelFinancier;
    private final JLabel sectionTitle;
    private final DecimalFormat df = new DecimalFormat("#,###.00");
    private String currentReference = "";
    
    private static final Color COLOR_PRIMARY = new Color(30, 58, 138);
    private static final Color COLOR_BORDER = new Color(226, 232, 240);
    private static final int ROW_HEIGHT = 32;
    private static final int HEADER_HEIGHT = 30;

    public ContratResumeFinancier() {
        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(8, 5, 10, 5));

        // Titre de section
        sectionTitle = new JLabel("II - RÉSUMÉ FINANCIER DU CONTRAT", JLabel.CENTER);
        sectionTitle.setFont(new Font("Segoe UI", Font.BOLD, 13));
        sectionTitle.setForeground(COLOR_PRIMARY);
        sectionTitle.setBorder(new EmptyBorder(0, 0, 8, 0));
        add(sectionTitle, BorderLayout.NORTH);

        // ✅ Colonnes du tableau (4 colonnes au lieu de 5)
        String[] colonnes = {
            "Coût Total", 
            "Décaissements Antérieurs", 
            "Autorisation Exercice Actuel", 
            "Solde"
        };

        modelFinancier = new DefaultTableModel(colonnes, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tableFinanciere = new JTable(modelFinancier);
        tableFinanciere.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        tableFinanciere.setRowHeight(ROW_HEIGHT);
        tableFinanciere.setGridColor(COLOR_BORDER);
        tableFinanciere.setShowVerticalLines(false);

        // ✅ Style des en-têtes centrés
        JTableHeader header = tableFinanciere.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 11));
        header.setBackground(COLOR_PRIMARY);
        header.setForeground(Color.WHITE);
        header.setPreferredSize(new Dimension(100, HEADER_HEIGHT));
        
        // ✅ Centrer le texte des en-têtes
        DefaultTableCellRenderer headerRenderer = (DefaultTableCellRenderer) header.getDefaultRenderer();
        headerRenderer.setHorizontalAlignment(JLabel.CENTER);

        // ✅ Alignement des cellules
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        centerRenderer.setBorder(new EmptyBorder(4, 8, 4, 8));

        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer();
        rightRenderer.setHorizontalAlignment(JLabel.RIGHT);
        rightRenderer.setBorder(new EmptyBorder(4, 8, 4, 8));
        
        // ✅ Application des renderers
        for (int i = 0; i < tableFinanciere.getColumnCount(); i++) {
            tableFinanciere.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
            tableFinanciere.getColumnModel().getColumn(i).setPreferredWidth(120);
        }

        // Largeurs spécifiques
        tableFinanciere.getColumnModel().getColumn(0).setPreferredWidth(120);
        tableFinanciere.getColumnModel().getColumn(1).setPreferredWidth(150);
        tableFinanciere.getColumnModel().getColumn(2).setPreferredWidth(150);
        tableFinanciere.getColumnModel().getColumn(3).setPreferredWidth(130);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(Color.WHITE);
        wrapper.setBorder(BorderFactory.createLineBorder(COLOR_BORDER, 1));
        wrapper.add(tableFinanciere.getTableHeader(), BorderLayout.NORTH);
        wrapper.add(tableFinanciere, BorderLayout.CENTER);
        add(wrapper, BorderLayout.CENTER);
        
        // Hauteur initiale
        setPreferredSize(new Dimension(getPreferredSize().width, 150));
    }

    public void alimenterDonnees(Contrat contrat) {
        if (contrat == null || contrat.getReferenceContrat() == null) {
            modelFinancier.setRowCount(0);
            return;
        }
        
        this.currentReference = contrat.getReferenceContrat();
        actualiserAvecReference(currentReference);
    }

    public void actualiserAvecReference(String reference) {
        if (reference == null || reference.isEmpty()) {
            modelFinancier.setRowCount(0);
            return;
        }
        
        this.currentReference = reference;
        modelFinancier.setRowCount(0);

        // ✅ Requête SQL correcte (sans total_decaissement_anterieur)
        String sql = "SELECT cout_total, decaissement_anterieur, autorisation_exercice "
                   + "FROM contrats WHERE reference_contrat = ?";
        
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, reference);
            ResultSet rs = pstmt.executeQuery();
            
            if (rs.next()) {
                double coutTotal = rs.getDouble("cout_total");
                double decaissementAnterieur = rs.getDouble("decaissement_anterieur");
                double autorisationExercice = rs.getDouble("autorisation_exercice");
                
                // ✅ Calcul : Solde = Coût Total - Décaissements - Autorisation
                double solde = coutTotal - decaissementAnterieur - autorisationExercice;

                // ✅ 4 colonnes seulement
                modelFinancier.addRow(new Object[]{
                    df.format(coutTotal) + " HTG",
                    df.format(decaissementAnterieur) + " HTG",
                    df.format(autorisationExercice) + " HTG",
                    df.format(solde) + " HTG"
                });
            }
            
        } catch (SQLException e) {
        }
        
        recalculerHauteur();
        revalidate();
        repaint();
    }

    private void recalculerHauteur() {
        int nbLignes = Math.max(modelFinancier.getRowCount(), 1);
        int hauteurTotale = 30 + HEADER_HEIGHT + (nbLignes * ROW_HEIGHT) + 15;
        
        setPreferredSize(new Dimension(getPreferredSize().width, hauteurTotale));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, hauteurTotale));
        setMinimumSize(new Dimension(200, hauteurTotale));
        
        revalidate();
        repaint();
    }

    public String getCurrentReference() {
        return currentReference;
    }
}