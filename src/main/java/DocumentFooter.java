    import javax.swing.*;

    import java.awt.*;
    import java.io.IOException;

    /**
     * Pied de page standard pour les documents officiels du Ministère
     */
    public class DocumentFooter extends JPanel {

        private static final Color COULEUR_LIGNE = new Color(0, 86, 179);
        private static final Color COULEUR_TEXTE = new Color(80, 90, 100);

        private static final String ADRESSE = "5, Avenue Charles Sumner, Port-au-Prince, Haïti";

        private JLabel lblReference; // Affiche la référence du contrat

        public DocumentFooter() {
            initUI();
        }

        private void initUI() {
            setLayout(new BorderLayout());
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, COULEUR_LIGNE),
                    BorderFactory.createEmptyBorder(12, 20, 12, 20)
            ));

            // Panel central avec deux lignes verticales
            JPanel contentPanel = new JPanel();
            contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
            contentPanel.setOpaque(false);

            // Ligne 1 : Adresse
            JLabel lblAdresse = new JLabel(ADRESSE);
            lblAdresse.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            lblAdresse.setForeground(COULEUR_TEXTE);
            lblAdresse.setAlignmentX(Component.CENTER_ALIGNMENT);
            contentPanel.add(lblAdresse);

            // Ligne 2 : Référence (mise à jour dynamique)
            lblReference = new JLabel(" ");
            lblReference.setFont(new Font("Segoe UI", Font.PLAIN, 9));
            lblReference.setForeground(COULEUR_TEXTE);
            lblReference.setAlignmentX(Component.CENTER_ALIGNMENT);
            contentPanel.add(lblReference);

            add(contentPanel, BorderLayout.CENTER);
        }

        /**
         * Met à jour le pied de page avec la référence du contrat.
         * La référence est affichée en dessous de l'adresse.
         *
         * @param referenceContrat La référence du contrat (peut être null ou vide)
         */
        public void mettreAJour(String referenceContrat) {
            if (referenceContrat != null && !referenceContrat.trim().isEmpty()) {
                lblReference.setText("Réf. : " + referenceContrat);
            } else {
                lblReference.setText(" ");
            }
            revalidate();
            repaint();
        }

        public static void ajouterAuDocument(com.itextpdf.kernel.pdf.PdfDocument pdfDoc) {
            pdfDoc.addEventHandler(com.itextpdf.kernel.events.PdfDocumentEvent.END_PAGE, (com.itextpdf.kernel.events.Event event) -> {
                try {
                    com.itextpdf.kernel.events.PdfDocumentEvent docEvent =
                            (com.itextpdf.kernel.events.PdfDocumentEvent) event;
                    com.itextpdf.kernel.pdf.PdfPage page = docEvent.getPage();
                    com.itextpdf.kernel.geom.Rectangle pageSize = page.getPageSize();
                    com.itextpdf.kernel.pdf.canvas.PdfCanvas pdfCanvas =
                            new com.itextpdf.kernel.pdf.canvas.PdfCanvas(page);
                    float x1 = pageSize.getLeft() + 50;
                    float y1 = pageSize.getBottom() + 30;
                    float width1 = pageSize.getWidth() - 100;
                    // Ligne de séparation
                    com.itextpdf.kernel.colors.DeviceRgb ligneColor =
                            new com.itextpdf.kernel.colors.DeviceRgb(0, 86, 179);
                    pdfCanvas.setStrokeColor(ligneColor);
                    pdfCanvas.moveTo(x1, y1 + 15);
                    pdfCanvas.lineTo(x1 + width1, y1 + 15);
                    pdfCanvas.stroke();
                    // Police pour le texte
                    com.itextpdf.kernel.font.PdfFont font1 = com.itextpdf.kernel.font.PdfFontFactory.createFont();
                    pdfCanvas.setFontAndSize(font1, 8);
                    // Adresse centrée
                    String adresse = ADRESSE;
                    float adresseX = x1 + (width1 / 2);
                    float adresseWidth = font1.getWidth(adresse, 8);
                    pdfCanvas.beginText();
                    pdfCanvas.setTextMatrix(adresseX - (adresseWidth / 2), y1);
                    pdfCanvas.showText(adresse);
                    // Numéro de page à droite
                    String pageNum = "Page " + docEvent.getDocument().getPageNumber(page);
                    float pageWidth = font1.getWidth(pageNum, 8);
                    pdfCanvas.setTextMatrix(x1 + width1 - pageWidth, y1);
                    pdfCanvas.showText(pageNum);
                    pdfCanvas.endText();
                    pdfCanvas.release();
                }catch (IOException e) {
                }
            });
        }

        public static String buildHTML(String reference) {

        String ref = (reference != null && !reference.trim().isEmpty())
                ? "Réf. : " + reference
                : "";

        return """
            <div style="
                margin-top:45px;
                border-top:1px solid #0056B3;
                padding-top:12px;
                text-align:center;
                font-family:'Segoe UI',Arial,sans-serif;
                color:#505A64;
                font-size:10px;">

                <div>5, Avenue Charles Sumner, Port-au-Prince, Haïti</div>

                <div style="margin-top:4px;">
                    """ + ref + """
                </div>

            </div>
            """;
    }

    }