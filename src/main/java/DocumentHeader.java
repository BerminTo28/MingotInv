import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Image;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * En-tête officiel des documents du Ministère
 * 
 * ✅ Mise en page institutionnelle :
 *   L1 : MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES
 *   L2 : DIRECTION GÉNÉRALE DU BUDGET
 *   L3 : Direction d'Analyse et de Suivi des Investissements Publics
 *   L4 : (DASIP)
 * ✅ Logo à gauche ET à droite (symétrie)
 * ✅ Style administratif officiel
 */
public class DocumentHeader extends JPanel {

    private static final Color BLEU = new Color(0, 86, 179);
    private static final Color GRIS = new Color(80, 90, 100);
    private static final Color NOIR = new Color(33, 37, 41);

    private JLabel lblReference;
    private JLabel lblDate;

    public DocumentHeader() {
        initUI();
    }

    private void initUI() {
        setLayout(new BorderLayout(20, 0));
        setBackground(Color.WHITE);

        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 3, 0, BLEU),
                BorderFactory.createEmptyBorder(15, 20, 15, 20)));

        // -----------------------------------------
        // Logo GAUCHE
        // -----------------------------------------
        JLabel logoGauche = creerLogo();
        add(logoGauche, BorderLayout.WEST);

        // -----------------------------------------
        // Partie centrale
        // -----------------------------------------
        JPanel centre = new JPanel();
        centre.setOpaque(false);
        centre.setLayout(new BoxLayout(centre, BoxLayout.Y_AXIS));

        // L1 : MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES
        JLabel ligne1 = new JLabel("MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES");
        ligne1.setAlignmentX(Component.CENTER_ALIGNMENT);
        ligne1.setFont(new Font("Segoe UI", Font.BOLD, 18));
        ligne1.setForeground(BLEU);

        // L2 : DIRECTION GÉNÉRALE DU BUDGET
        JLabel ligne2 = new JLabel("DIRECTION GÉNÉRALE DU BUDGET");
        ligne2.setAlignmentX(Component.CENTER_ALIGNMENT);
        ligne2.setFont(new Font("Segoe UI", Font.BOLD, 14));
        ligne2.setForeground(NOIR);

        // L3 : Direction d'Analyse et de Suivi des Investissements Publics
        JLabel ligne3 = new JLabel("Direction d'Analyse et de Suivi des Investissements Publics");
        ligne3.setAlignmentX(Component.CENTER_ALIGNMENT);
        ligne3.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        ligne3.setForeground(GRIS);

        // L4 : (DASIP)
        JLabel ligne4 = new JLabel("(DASIP)");
        ligne4.setAlignmentX(Component.CENTER_ALIGNMENT);
        ligne4.setFont(new Font("Segoe UI", Font.BOLD | Font.ITALIC, 13));
        ligne4.setForeground(new Color(180, 0, 0));

        centre.add(Box.createVerticalStrut(2));
        centre.add(ligne1);
        centre.add(Box.createVerticalStrut(6));
        centre.add(ligne2);
        centre.add(Box.createVerticalStrut(4));
        centre.add(ligne3);
        centre.add(Box.createVerticalStrut(2));
        centre.add(ligne4);

        add(centre, BorderLayout.CENTER);

        // -----------------------------------------
        // Logo DROITE
        // -----------------------------------------
        JLabel logoDroite = creerLogo();
        add(logoDroite, BorderLayout.EAST);

        mettreAJour();
    }

    /**
     * ✅ Crée un logo JLabel (réutilisable gauche/droite)
     */
    private JLabel creerLogo() {
        JLabel logoLabel = new JLabel();
        URL logoURL = getClass().getResource("/logo_centre.png");

        if (logoURL != null) {
            ImageIcon icon = new ImageIcon(logoURL);
            Image img = icon.getImage().getScaledInstance(80, 80, Image.SCALE_SMOOTH);
            logoLabel.setIcon(new ImageIcon(img));
        } else {
            logoLabel.setText("🇭🇹");
            logoLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 50));
        }
        return logoLabel;
    }

    public void mettreAJour() {
        String reference = "";
        lblReference.setText(reference);
        lblDate.setText(new SimpleDateFormat("dd/MM/yyyy HH:mm").format(new Date()));
    }

    public String getReference() {
        return lblReference.getText();
    }

    // ============================================================
    // ✅ VERSION HTML avec chemin HTTP du logo (gauche + droite)
    // ============================================================
  public static String buildHTML(String reference) {

    // ✅ Chemin HTTP du logo
    String logoPath = "/resources/logo_centre.png";

    return """
        <div style="
            width:100%;
            border-bottom:3px solid #0056B3;
            padding-bottom:15px;
            margin-bottom:30px;
            font-family:'Segoe UI',Arial,sans-serif;
        ">
            <!-- Table 3 colonnes : Logo GAUCHE | Centre | Logo DROITE -->
            <table style="
                width:100%;
                border-collapse:collapse;
                border:none;
            ">
                <tr>
                    <!-- ✅ Logo GAUCHE -->
                    <td style="
                        width:120px;
                        text-align:center;
                        vertical-align:middle;
                        padding:5px;
                    ">
                        <img src=\"""" + logoPath + """
                        " style="width:80px;height:80px;" alt="Logo">
                    </td>

                    <!-- ✅ Partie CENTRALE -->
                    <td style="
                        text-align:center;
                        vertical-align:middle;
                        padding:5px 20px;
                    ">
                        <!-- L1 : MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES -->
                        <div style="
                            font-size:20px;
                            color:#0056B3;
                            font-weight:bold;
                            letter-spacing:0.5px;
                            line-height:1.3;
                        ">
                            MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES
                        </div>

                        <!-- L2 : DIRECTION GÉNÉRALE DU BUDGET -->
                        <div style="
                            font-size:14px;
                            color:#212529;
                            font-weight:bold;
                            margin-top:6px;
                            letter-spacing:0.3px;
                            line-height:1.3;
                        ">
                            DIRECTION GÉNÉRALE DU BUDGET
                        </div>

                        <!-- L3 : Direction d'Analyse et de Suivi des Investissements Publics -->
                        <div style="
                            font-size:13px;
                            color:#505A64;
                            font-weight:normal;
                            margin-top:4px;
                            line-height:1.3;
                        ">
                            Direction d'Analyse et de Suivi des Investissements Publics
                        </div>

                        <!-- L4 : (DASIP) -->
                        <div style="
                            font-size:13px;
                            color:#212529;
                            font-weight:bold;
                            font-style:italic;
                            margin-top:2px;
                            letter-spacing:0.5px;
                        ">
                            (DASIP)
                        </div>
                    </td>

                    <!-- ✅ Logo DROITE -->
                    <td style="
                        width:120px;
                        text-align:center;
                        vertical-align:middle;
                        padding:5px;
                    ">
                        <img src=\"""" + logoPath + """
                        " style="width:80px;height:80px;" alt="Logo">
                    </td>
                </tr>
            </table>

            <!-- ✅ Référence et Date alignées à droite (SANS ligne pâle) -->
            <div style="
                text-align:right;
                font-size:10px;
                color:#505A64;
                margin-top:8px;
            ">
                <span style="margin-right:15px;">
                    <b></b>
                </span>
                <span>
                </span>
            </div>
        </div>
        """;
}
}