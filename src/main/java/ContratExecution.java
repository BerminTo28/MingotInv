import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import javax.swing.table.TableColumn;

public class ContratExecution extends JPanel {

    private JTable tableExecution;
    private final DefaultTableModel modelExecution;
    private JLabel sectionTitle;
    private final JPanel wrapperTableau;
    private DecimalFormat df = new DecimalFormat("#,###.00");
    private String currentReference = "";
    
    private Map<Integer, Integer> originalWidths = new HashMap<>();
    private Map<Integer, Integer> originalMinWidths = new HashMap<>();
    private Map<Integer, Integer> originalMaxWidths = new HashMap<>();

    private ExecutionChangeListener changeListener;
    
    private static final Color COLOR_PRIMARY = new Color(30, 58, 138);
    private static final Color COLOR_BORDER = new Color(226, 232, 240);
    private static final int ROW_HEIGHT = 26;
    private static final int HEADER_HEIGHT = 30;

    @FunctionalInterface
    public interface ExecutionChangeListener {
        void onExecutionChanged(double nouveauPourcentage);
    }

    public ContratExecution() {
        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(8, 5, 10, 5));

        // Titre de section
        sectionTitle = new JLabel("III - EXÉCUTION ET MODALITÉS DE PAIEMENT", JLabel.CENTER);
        sectionTitle.setFont(new Font("Segoe UI", Font.BOLD, 13));
        sectionTitle.setForeground(COLOR_PRIMARY);
        sectionTitle.setBorder(new EmptyBorder(0, 0, 8, 0));
        add(sectionTitle, BorderLayout.NORTH);

        // 8 Colonnes de la vue
        String[] colonnes = {
            "Payée", "Description", "Référence", "Taux (%)", 
            "Montant Brut", "Montant Net", "Acompte", "Retenue Garantie"
        };

        modelExecution = new DefaultTableModel(null, colonnes) {
            @Override
            public Class<?> getColumnClass(int columnIndex) {
                if (columnIndex == 0) return Boolean.class;
                return String.class;
            }

            @Override
            public boolean isCellEditable(int row, int column) {
                // ✅ Seule la colonne 0 (Payée) est éditable
                return column == 0;
            }
            
            @Override
            public void setValueAt(Object value, int row, int column) {
                super.setValueAt(value, row, column);
                
                if (column == 0) {
                    boolean validee = Boolean.TRUE.equals(value);
                    sauvegarderValidation(row, validee);
                    notifierChangement();
                }
            }
        };

        tableExecution = new JTable(modelExecution);
        tableExecution.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        tableExecution.setRowHeight(ROW_HEIGHT);
        tableExecution.setGridColor(COLOR_BORDER);
        tableExecution.setShowVerticalLines(false);
        tableExecution.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);

        // ✅ Éditeur de Checkbox sur Col 0 (permet de cocher/décocher)
        JCheckBox checkBox = new JCheckBox();
        checkBox.setHorizontalAlignment(JLabel.CENTER);
        tableExecution.getColumnModel().getColumn(0)
            .setCellEditor(new DefaultCellEditor(checkBox));

        // ✅ Renderer pour la colonne 0 (affichage de la case à cocher)
        DefaultTableCellRenderer checkBoxRenderer = new DefaultTableCellRenderer() {
            @Override
            public java.awt.Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                JCheckBox cb = new JCheckBox();
                cb.setSelected(Boolean.TRUE.equals(value));
                cb.setHorizontalAlignment(JLabel.CENTER);
                if (isSelected) {
                    cb.setBackground(table.getSelectionBackground());
                } else {
                    cb.setBackground(table.getBackground());
                }
                return cb;
            }
        };
        tableExecution.getColumnModel().getColumn(0).setCellRenderer(checkBoxRenderer);

        // Validation au clic (pour garantir le changement d'état)
        tableExecution.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int column = tableExecution.getColumnModel().getColumnIndexAtX(e.getX());
                int row = e.getY() / tableExecution.getRowHeight();

                if (row < tableExecution.getRowCount() && row >= 0 && column == 0) {
                    // Inverser la valeur de la checkbox
                    Boolean currentValue = (Boolean) modelExecution.getValueAt(row, 0);
                    boolean newValue = !Boolean.TRUE.equals(currentValue);
                    modelExecution.setValueAt(newValue, row, 0);
                }
            }
        });

        // En-têtes
        JTableHeader header = tableExecution.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 11));
        header.setBackground(COLOR_PRIMARY);
        header.setForeground(Color.WHITE);
        header.setPreferredSize(new Dimension(100, HEADER_HEIGHT));

        // Renderers avec alignement
        DefaultTableCellRenderer leftPaddingRenderer = new DefaultTableCellRenderer();
        leftPaddingRenderer.setHorizontalAlignment(JLabel.LEFT);
        leftPaddingRenderer.setBorder(new EmptyBorder(2, 8, 2, 8));

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);

        // Application des renderers
        tableExecution.getColumnModel().getColumn(1).setCellRenderer(leftPaddingRenderer);
        tableExecution.getColumnModel().getColumn(2).setCellRenderer(leftPaddingRenderer);
        tableExecution.getColumnModel().getColumn(3).setCellRenderer(centerRenderer);
        tableExecution.getColumnModel().getColumn(4).setCellRenderer(centerRenderer);
        tableExecution.getColumnModel().getColumn(5).setCellRenderer(centerRenderer);
        tableExecution.getColumnModel().getColumn(6).setCellRenderer(centerRenderer);
        tableExecution.getColumnModel().getColumn(7).setCellRenderer(centerRenderer);

        // Largeurs des colonnes
        tableExecution.getColumnModel().getColumn(0).setPreferredWidth(55);
        tableExecution.getColumnModel().getColumn(1).setPreferredWidth(160);
        tableExecution.getColumnModel().getColumn(2).setPreferredWidth(110);
        tableExecution.getColumnModel().getColumn(3).setPreferredWidth(55);
        tableExecution.getColumnModel().getColumn(4).setPreferredWidth(105);
        tableExecution.getColumnModel().getColumn(5).setPreferredWidth(105);
        tableExecution.getColumnModel().getColumn(6).setPreferredWidth(95);
        tableExecution.getColumnModel().getColumn(7).setPreferredWidth(105);

        wrapperTableau = new JPanel(new BorderLayout());
        wrapperTableau.setBackground(Color.WHITE);
        wrapperTableau.setBorder(BorderFactory.createLineBorder(COLOR_BORDER, 1));
        wrapperTableau.add(tableExecution.getTableHeader(), BorderLayout.NORTH);
        wrapperTableau.add(tableExecution, BorderLayout.CENTER);
        add(wrapperTableau, BorderLayout.CENTER);
        
        setPreferredSize(new Dimension(getPreferredSize().width, 180));
    }

    public void setExecutionChangeListener(ExecutionChangeListener listener) {
        this.changeListener = listener;
    }

    private void notifierChangement() {
        if (changeListener != null) {
            changeListener.onExecutionChanged(getPourcentageExecution());
        }
    }

    private void sauvegarderValidation(int row, boolean validee) {
        if (currentReference == null || currentReference.isEmpty()) {
            return;
        }
        
        int numeroTranche = row + 1;
        String sql = "UPDATE tranches_contrat SET validee = ? "
                   + "WHERE reference_contrat = ? AND numero_tranche = ?";
        
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setBoolean(1, validee);
            pstmt.setString(2, currentReference);
            pstmt.setInt(3, numeroTranche);
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
        }
    }

    public void alimenterDonnees(Contrat contrat) {
        if (contrat == null || contrat.getReferenceContrat() == null || contrat.getReferenceContrat().trim().isEmpty()) {
            modelExecution.setRowCount(0);
            return;
        }

        this.currentReference = contrat.getReferenceContrat();
        modelExecution.setRowCount(0);

        // ✅ Récupérer les tranches avec leur état validee
        List<Object[]> tranchesData = chargerTranchesDepuisBDD(contrat.getReferenceContrat());

        if (tranchesData.isEmpty()) {
            modelExecution.addRow(new Object[]{false, "", "", "0%", "0.00", "0.00", "0.00", "0.00"});
            recalculerHauteur();
            return;
        }

        double coutTotal = contrat.getCoutTotal();
        double tAcompte = contrat.getTauxAcompte() / 100.0;
        double tGarantie = contrat.getTauxGarantie() / 100.0;

        for (Object[] rowData : tranchesData) {
            double pourcentageTranche = (double) rowData[1];
            boolean validee = (boolean) rowData[2];
            String libelle = rowData[3] != null ? (String) rowData[3] : "";
            String referenceDoc = rowData[4] != null ? (String) rowData[4] : "";

            double pourcentFacteur = pourcentageTranche / 100.0;
            double montantBrut = coutTotal * pourcentFacteur;
            double montantAcompte = montantBrut * tAcompte;
            double retenueGarantie = montantBrut * tGarantie;
            double montantNet = montantBrut - montantAcompte - retenueGarantie;

            String pourcentageAffiche = ((int) pourcentageTranche) + "%";

            modelExecution.addRow(new Object[]{
                validee,                      // ✅ Case à cocher éditable
                libelle,
                referenceDoc,
                pourcentageAffiche,
                df.format(montantBrut),
                df.format(montantNet),
                df.format(montantAcompte),
                df.format(retenueGarantie)
            });
        }

        recalculerHauteur();
        revalidate();
        repaint();
    }

    private List<Object[]> chargerTranchesDepuisBDD(String referenceContrat) {
        List<Object[]> result = new ArrayList<>();
        
        String sql = """
            SELECT numero_tranche, pourcentage, validee, description, reference 
            FROM tranches_contrat 
            WHERE reference_contrat = ? 
            ORDER BY numero_tranche ASC
        """;

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, referenceContrat);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    result.add(new Object[]{
                        rs.getInt("numero_tranche"),
                        rs.getDouble("pourcentage"),
                        rs.getBoolean("validee"),
                        rs.getString("description"),
                        rs.getString("reference")
                    });
                }
            }
        } catch (SQLException e) {
        }
        return result;
    }

    private void recalculerHauteur() {
        int nbLignes = Math.max(modelExecution.getRowCount(), 3);
        int hauteurTotale = 30 + HEADER_HEIGHT + (nbLignes * ROW_HEIGHT) + 15;
        
        setPreferredSize(new Dimension(getPreferredSize().width, hauteurTotale));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, hauteurTotale));
        setMinimumSize(new Dimension(200, hauteurTotale));
        
        tableExecution.setPreferredScrollableViewportSize(new Dimension(
            getPreferredSize().width - 10, 
            nbLignes * ROW_HEIGHT + 5
        ));
        
        revalidate();
        repaint();
    }

    public void setPrintMode(boolean printMode) {
        // ✅ En mode impression, on désactive l'édition
        tableExecution.setEnabled(!printMode);
        
        if (printMode) {
            tableExecution.setRowHeight(ROW_HEIGHT + 2);
            tableExecution.setGridColor(Color.LIGHT_GRAY);
            // Masquer la colonne "Payée" en impression
            masquerColonnePourImpression(0);
        } else {
            tableExecution.setRowHeight(ROW_HEIGHT);
            tableExecution.setGridColor(COLOR_BORDER);
            restaurerColonnes();
        }
        
        tableExecution.revalidate();
        tableExecution.repaint();
    }

    private void masquerColonnePourImpression(int colIndex) {
        TableColumn col = tableExecution.getColumnModel().getColumn(colIndex);
        
        originalWidths.put(colIndex, col.getPreferredWidth());
        originalMinWidths.put(colIndex, col.getMinWidth());
        originalMaxWidths.put(colIndex, col.getMaxWidth());

        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
    }

    private void restaurerColonnes() {
        for (Map.Entry<Integer, Integer> entry : originalWidths.entrySet()) {
            int colIndex = entry.getKey();
            TableColumn col = tableExecution.getColumnModel().getColumn(colIndex);
            
            col.setMinWidth(originalMinWidths.getOrDefault(colIndex, 0));
            col.setMaxWidth(originalMaxWidths.getOrDefault(colIndex, Integer.MAX_VALUE));
            col.setPreferredWidth(entry.getValue());
        }
        originalWidths.clear();
        originalMinWidths.clear();
        originalMaxWidths.clear();
    }

    public void actualiser(Contrat contrat) {
        alimenterDonnees(contrat);
    }

    public double getPourcentageExecution() {
        double totalValide = 0.0;
        int rowCount = modelExecution.getRowCount();

        for (int i = 0; i < rowCount; i++) {
            Boolean estValidee = (Boolean) modelExecution.getValueAt(i, 0);
            if (Boolean.TRUE.equals(estValidee)) {
                String pourcentStr = (String) modelExecution.getValueAt(i, 3);
                if (pourcentStr != null && pourcentStr.endsWith("%")) {
                    try {
                        totalValide += Double.parseDouble(
                            pourcentStr.replace("%", "").trim().replace(',', '.')
                        );
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        return totalValide;
    }
}