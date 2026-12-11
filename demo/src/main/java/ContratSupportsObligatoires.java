import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

public class ContratSupportsObligatoires extends JPanel {

    private final JTable table;
    private final DefaultTableModel model;
    private final JLabel sectionTitle;
    private String referenceContratActuelle = "";
    
    private static final String[] SUPPORTS_PAR_DEFAUT = {
        "Avis de la CNMP",
        "Avis de la CSC/CA",
        "Caution d'avance de démarrage",
        "Garantie de bonne exécution"
    };
    
    private static final Color COLOR_PRIMARY = new Color(30, 58, 138);
    private static final Color COLOR_BORDER = new Color(226, 232, 240);
    private static final int ROW_HEIGHT = 28;
    private static final int HEADER_HEIGHT = 30;

    public ContratSupportsObligatoires() {
        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(8, 5, 10, 5));

        // Titre de section
        sectionTitle = new JLabel("IV - SUPPORTS OBLIGATOIRES DU CONTRAT", JLabel.CENTER);
        sectionTitle.setFont(new Font("Segoe UI", Font.BOLD, 13));
        sectionTitle.setForeground(COLOR_PRIMARY);
        sectionTitle.setBorder(new EmptyBorder(0, 0, 8, 0));
        add(sectionTitle, BorderLayout.NORTH);

        // Tableau avec colonnes
        String[] colonnes = {"✓ Vérifié", "Support Obligatoire"};
        model = new DefaultTableModel(colonnes, 0) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                return columnIndex == 0 ? Boolean.class : String.class;
            }
            
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 0;
            }
            
            @Override
            public void setValueAt(Object value, int row, int column) {
                if (column == 0 && value instanceof Boolean) {
                    super.setValueAt(value, row, column);
                    sauvegarderSupport(row);
                } else {
                    super.setValueAt(value, row, column);
                }
            }
        };

        table = new JTable(model);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        table.setRowHeight(ROW_HEIGHT);
        table.setGridColor(COLOR_BORDER);
        table.setShowVerticalLines(false);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
        table.getColumnModel().getColumn(0)
            .setCellEditor(new DefaultCellEditor(new JCheckBox()));

        // Style des en-têtes
        JTableHeader header = table.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 12));
        header.setBackground(COLOR_PRIMARY);
        header.setForeground(Color.WHITE);
        header.setPreferredSize(new Dimension(100, HEADER_HEIGHT));

        // Renderer pour le texte des supports
        DefaultTableCellRenderer leftRenderer = new DefaultTableCellRenderer();
        leftRenderer.setHorizontalAlignment(JLabel.LEFT);
        leftRenderer.setBorder(new EmptyBorder(4, 12, 4, 8));

        // Application des renderers
        table.getColumnModel().getColumn(1).setCellRenderer(leftRenderer);
        
        // Largeurs des colonnes
        table.getColumnModel().getColumn(0).setPreferredWidth(80);
        table.getColumnModel().getColumn(0).setMaxWidth(100);
        table.getColumnModel().getColumn(1).setPreferredWidth(350);

        // Panel sans JScrollPane pour éviter le défilement
        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBackground(Color.WHITE);
        tablePanel.setBorder(BorderFactory.createLineBorder(COLOR_BORDER, 1));
        tablePanel.add(table.getTableHeader(), BorderLayout.NORTH);
        tablePanel.add(table, BorderLayout.CENTER);
        add(tablePanel, BorderLayout.CENTER);

        // Initialisation
        initialiserSupportsParDefaut();
    }

    private void sauvegarderSupport(int row) {
        if (referenceContratActuelle == null || referenceContratActuelle.isEmpty()) {
            return;
        }
        
        Boolean verifie = (Boolean) model.getValueAt(row, 0);
        String nomSupport = (String) model.getValueAt(row, 1);
        
        if (nomSupport == null || nomSupport.trim().isEmpty()) {
            return;
        }
        
        String sql = "INSERT INTO supports_obligatoires (reference_contrat, nom_support, verifie) "
                   + "VALUES (?, ?, ?) "
                   + "ON DUPLICATE KEY UPDATE verifie = ?";
        
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, referenceContratActuelle);
            pstmt.setString(2, nomSupport.trim());
            pstmt.setBoolean(3, verifie != null && verifie);
            pstmt.setBoolean(4, verifie != null && verifie);
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
        }
    }

    private void initialiserSupportsParDefaut() {
        model.setRowCount(0);
        for (String support : SUPPORTS_PAR_DEFAUT) {
            model.addRow(new Object[]{false, support});
        }
        recalculerHauteur();
    }

    public void synchroniserNouveauContrat(String nouvelleReference) {
        if (nouvelleReference == null || nouvelleReference.trim().isEmpty()) {
            this.referenceContratActuelle = "";
            initialiserSupportsParDefaut();
            return;
        }
        
        this.referenceContratActuelle = nouvelleReference;
        chargerSupportsPourContrat(nouvelleReference);
    }

    public void chargerSupportsPourContrat(String ref) {
        if (ref == null || ref.trim().isEmpty()) {
            initialiserSupportsParDefaut();
            return;
        }
        
        this.referenceContratActuelle = ref;
        
        model.setRowCount(0);
        for (String support : SUPPORTS_PAR_DEFAUT) {
            model.addRow(new Object[]{false, support});
        }

        String sql = "SELECT nom_support, verifie FROM supports_obligatoires WHERE reference_contrat = ?";
        
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, ref);
            ResultSet rs = pstmt.executeQuery();
            
            while (rs.next()) {
                String nom = rs.getString("nom_support");
                boolean verifie = rs.getBoolean("verifie");
                
                boolean trouve = false;
                for (int i = 0; i < model.getRowCount(); i++) {
                    String nomExistant = (String) model.getValueAt(i, 1);
                    if (nomExistant.equalsIgnoreCase(nom)) {
                        model.setValueAt(verifie, i, 0);
                        trouve = true;
                        break;
                    }
                }
                
                if (!trouve) {
                    model.addRow(new Object[]{verifie, nom});
                }
            }
            
            recalculerHauteur();
            
        } catch (SQLException e) {
        }
    }

    private void recalculerHauteur() {
        int nbLignes = Math.max(model.getRowCount(), 4);
        int hauteurTotale = 30 + HEADER_HEIGHT + (nbLignes * ROW_HEIGHT) + 15;
        
        setPreferredSize(new Dimension(getPreferredSize().width, hauteurTotale));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, hauteurTotale));
        setMinimumSize(new Dimension(200, hauteurTotale));
        
        table.setPreferredScrollableViewportSize(new Dimension(
            getPreferredSize().width - 10, 
            nbLignes * ROW_HEIGHT + 5
        ));
        
        revalidate();
        repaint();
    }

    public void setPrintMode(boolean printMode) {
        table.setEnabled(!printMode);
        if (printMode) {
            table.setRowHeight(ROW_HEIGHT + 4);
            table.setGridColor(Color.LIGHT_GRAY);
        } else {
            table.setRowHeight(ROW_HEIGHT);
            table.setGridColor(COLOR_BORDER);
        }
    }

    public void setReferenceContrat(String reference) {
        if (reference != null && !reference.isEmpty()) {
            chargerSupportsPourContrat(reference);
        }
    }

    public String getReferenceContratActuelle() {
        return referenceContratActuelle;
    }
}
