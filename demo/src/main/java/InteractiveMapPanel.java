import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.imageio.ImageIO;
import javax.swing.JPanel;

public class InteractiveMapPanel extends JPanel {
    private final MapHaitiPolygons polygonsManager;
    private final Map<String, Polygon> polygons;
    private final Map<String, Polygon> cachedScaledPolygons = new HashMap<>();
    private final Map<String, Color> departmentBaseColors = new HashMap<>();
    private final Map<String, Point> departmentLabelPositions = new HashMap<>();
    private BufferedImage carteImage;
    private String selectedDeptCode;
    private String hoveredDeptCode;
    private Map<String, Double> currentTotals;
    private Runnable onDeptSelected;
    
    // Mode d'affichage
    private boolean heatmapMode = false;
    private boolean showLabels = true;
    
    // Police pour les labels
    private final Font labelFont = new Font("Segoe UI", Font.BOLD, 12);
    private final Font hoverFont = new Font("Segoe UI", Font.BOLD, 14);
    
    // Couleurs de base pour chaque département
    private static final Color[] DEPT_COLOR_PALETTE = {
        new Color(31, 119, 180),   // Bleu royal
        new Color(255, 127, 14),   // Orange
        new Color(44, 160, 44),    // Vert émeraude
        new Color(214, 39, 40),    // Rouge
        new Color(148, 103, 189),  // Violet
        new Color(140, 86, 75),    // Marron
        new Color(227, 119, 194),  // Rose
        new Color(127, 127, 127),  // Gris
        new Color(188, 189, 34),   // Olive
        new Color(23, 190, 207),   // Cyan
        new Color(255, 187, 120)   // Pêche
    };

    public InteractiveMapPanel(MapHaitiDataModel dataModel, MapHaitiPolygons polygonsManager) {
        this.polygonsManager = polygonsManager;
        this.polygons = polygonsManager.getPolygons();
        setBackground(new Color(240, 248, 255));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        loadMapImage();
        generateUniqueDepartmentColors();
        updateScaledPolygons();
        calculateLabelPositions();

        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                String found = findDeptAt(e.getX(), e.getY());
                if (!Objects.equals(found, hoveredDeptCode)) {
                    hoveredDeptCode = found;
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                String found = findDeptAt(e.getX(), e.getY());
                selectedDeptCode = found;
                repaint();
                if (onDeptSelected != null) {
                    onDeptSelected.run();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredDeptCode = null;
                repaint();
            }
        };
        addMouseListener(ma);
        addMouseMotionListener(ma);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                updateScaledPolygons();
                calculateLabelPositions();
                repaint();
            }
        });
    }

    /**
     * Calcule la position centrale de chaque département pour y placer le label
     */
    private void calculateLabelPositions() {
        departmentLabelPositions.clear();
        int w = getWidth();
        int h = getHeight();
        
        if (w <= 0 || h <= 0) return;
        
        for (Map.Entry<String, Polygon> entry : polygons.entrySet()) {
            String code = entry.getKey();
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(code);
            
            // Calcul du centre de gravité du polygone principal
            int totalX = 0, totalY = 0, pointCount = 0;
            
            for (Polygon origPoly : deptPolys) {
                Polygon scaled = polygonsManager.scalePolygon(origPoly, w, h);
                if (scaled != null && scaled.npoints > 0) {
                    for (int i = 0; i < scaled.npoints; i++) {
                        totalX += scaled.xpoints[i];
                        totalY += scaled.ypoints[i];
                        pointCount++;
                    }
                }
            }
            
            if (pointCount > 0) {
                Point center = new Point(totalX / pointCount, totalY / pointCount);
                departmentLabelPositions.put(code, center);
            }
        }
        
        // Ajustements manuels pour certains départements (si nécessaire)
        // Car le centre de gravité peut ne pas être idéal
        adjustLabelPositions();
    }
    
    /**
     * Ajuste manuellement les positions des labels pour certains départements
     */
    private void adjustLabelPositions() {
        int w = getWidth();
        int h = getHeight();
        
        // Ajustements basés sur les proportions de la carte
        // Ces valeurs sont relatives et seront recalculées lors du redimensionnement
        if (w > 0 && h > 0) {
            // Artibonite
            Point artibonite = departmentLabelPositions.get("05");
            if (artibonite != null) {
                artibonite.x = w * 35 / 100;
                artibonite.y = h * 40 / 100;
            }
            
            // Centre
            Point centre = departmentLabelPositions.get("06");
            if (centre != null) {
                centre.x = w * 50 / 100;
                centre.y = h * 45 / 100;
            }
            
            // Ouest (contient Port-au-Prince)
            Point ouest = departmentLabelPositions.get("01");
            if (ouest != null) {
                ouest.x = w * 60 / 100;
                ouest.y = h * 50 / 100;
            }
            
            // Sud
            Point sud = departmentLabelPositions.get("07");
            if (sud != null) {
                sud.x = w * 55 / 100;
                sud.y = h * 70 / 100;
            }
            
            // Nord
            Point nord = departmentLabelPositions.get("03");
            if (nord != null) {
                nord.x = w * 55 / 100;
                nord.y = h * 25 / 100;
            }
        }
    }

    /**
     * Génère une couleur unique et fixe pour chaque département
     */
    private void generateUniqueDepartmentColors() {
        int i = 0;
        List<String> codes = new ArrayList<>(polygons.keySet());
        Collections.sort(codes);
        
        for (String code : codes) {
            departmentBaseColors.put(code, DEPT_COLOR_PALETTE[i % DEPT_COLOR_PALETTE.length]);
            i++;
        }
        
        departmentBaseColors.put("HT", new Color(100, 100, 100));
        departmentBaseColors.put("00", new Color(100, 100, 100));
    }

    /**
     * Active/désactive le mode heatmap
     */
    public void setHeatmapMode(boolean enabled) {
        this.heatmapMode = enabled;
        repaint();
    }

    /**
     * Active/désactive l'affichage des labels
     */
    public void setShowLabels(boolean show) {
        this.showLabels = show;
        repaint();
    }

    /**
     * Définit les totaux pour le mode heatmap
     */
    public void setTotals(Map<String, Double> totals) {
        this.currentTotals = totals;
        repaint();
    }

    private String findDeptAt(int x, int y) {
        for (String code : polygons.keySet()) {
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(code);
            for (Polygon origPoly : deptPolys) {
                Polygon scaled = polygonsManager.scalePolygon(origPoly, getWidth(), getHeight());
                if (scaled != null && scaled.contains(x, y)) {
                    return code;
                }
            }
        }
        return null;
    }

    public String getSelectedDeptCode() {
        return selectedDeptCode;
    }

    public void setSelectedDeptCode(String code) {
        this.selectedDeptCode = code;
        repaint();
    }

    public void setOnDeptSelected(Runnable action) {
        this.onDeptSelected = action;
    }

    public void clearSelection() {
        selectedDeptCode = null;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        // Dessiner l'image de fond
        if (carteImage != null) {
            g2.drawImage(carteImage, 0, 0, w, h, null);
        } else {
            GradientPaint gp = new GradientPaint(0, 0, new Color(240, 248, 255), w, h, new Color(200, 220, 240));
            g2.setPaint(gp);
            g2.fillRect(0, 0, w, h);
        }

        if (cachedScaledPolygons.isEmpty() || cachedScaledPolygons.size() != polygons.size()) {
            updateScaledPolygons();
        }

        // Calcul de la valeur maximale pour le mode heatmap
        double maxValue = 1.0;
        if (heatmapMode && currentTotals != null && !currentTotals.isEmpty()) {
            maxValue = currentTotals.values().stream().max(Double::compare).orElse(1.0);
        }

        // Dessiner chaque département
        for (String code : polygons.keySet()) {
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(code);
            if (deptPolys == null || deptPolys.isEmpty()) continue;

            Color colorToApply;
            
            if (heatmapMode && currentTotals != null && currentTotals.containsKey(code)) {
                Double val = currentTotals.get(code);
                if (val != null && maxValue > 0) {
                    int intensity = 80 + (int) ((val / maxValue) * 120);
                    intensity = Math.min(220, Math.max(80, intensity));
                    colorToApply = new Color(200, 40, 40, Math.min(220, intensity + 40));
                } else {
                    colorToApply = departmentBaseColors.getOrDefault(code, Color.LIGHT_GRAY);
                }
            } else {
                colorToApply = departmentBaseColors.get(code);
                if (colorToApply == null) {
                    colorToApply = Color.LIGHT_GRAY;
                }
            }

            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85f));
            g2.setColor(colorToApply);
            
            for (Polygon origPoly : deptPolys) {
                Polygon scaled = polygonsManager.scalePolygon(origPoly, w, h);
                if (scaled != null && scaled.npoints > 0) {
                    g2.fillPolygon(scaled);
                }
            }
        }

        // Dessiner les contours
        g2.setComposite(AlphaComposite.SrcOver);
        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(1.2f));
        
        for (String code : polygons.keySet()) {
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(code);
            for (Polygon origPoly : deptPolys) {
                Polygon scaled = polygonsManager.scalePolygon(origPoly, w, h);
                if (scaled != null && scaled.npoints > 0) {
                    g2.drawPolygon(scaled);
                }
            }
        }

        // Afficher les noms des départements
        if (showLabels) {
            drawDepartmentLabels(g2);
        }

        // Surbrillance du département survolé
        if (hoveredDeptCode != null) {
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(hoveredDeptCode);
            g2.setColor(new Color(255, 255, 0, 180));
            g2.setStroke(new BasicStroke(3f));
            for (Polygon origPoly : deptPolys) {
                Polygon scaled = polygonsManager.scalePolygon(origPoly, w, h);
                if (scaled != null && scaled.npoints > 0) {
                    g2.drawPolygon(scaled);
                }
            }
            
            // Afficher le nom en plus grand au survol
            drawHoverLabel(g2, hoveredDeptCode);
        }

        // Surbrillance du département sélectionné
        if (selectedDeptCode != null && !selectedDeptCode.equals(hoveredDeptCode)) {
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(selectedDeptCode);
            g2.setColor(new Color(255, 215, 0, 200));
            g2.setStroke(new BasicStroke(4f));
            for (Polygon origPoly : deptPolys) {
                Polygon scaled = polygonsManager.scalePolygon(origPoly, w, h);
                if (scaled != null && scaled.npoints > 0) {
                    g2.drawPolygon(scaled);
                }
            }
        }

        // Légende
        if (heatmapMode && currentTotals != null && !currentTotals.isEmpty()) {
            drawHeatmapLegend(g2, maxValue);
        }

        g2.dispose();
    }

    /**
     * Dessine les labels des départements
     */
    private void drawDepartmentLabels(Graphics2D g2) {
        for (Map.Entry<String, Point> entry : departmentLabelPositions.entrySet()) {
            String code = entry.getKey();
            Point pos = entry.getValue();
            
            if (pos == null) continue;
            
            String libelle = MapHaitiPolygons.getLibelleFromCode(code);
            if (libelle == null) continue;
            
            // Raccourcir les noms trop longs
            String displayName = libelle;
            if (libelle.equals("Grande-Anse")) displayName = "Grande Anse";
            if (libelle.equals("Artibonite")) displayName = "Artibonite";
            if (libelle.equals("Nord-Ouest")) displayName = "Nord-Ouest";
            if (libelle.equals("Nord-Est")) displayName = "Nord-Est";
            if (libelle.equals("Sud-Est")) displayName = "Sud-Est";
            if (libelle.equals("Sud-Ouest")) displayName = "Sud-Ouest";
            if (libelle.equals("Nippes")) displayName = "Nippes";
            if  (libelle.equals("Ouest")) displayName = "Ouest";
            if  (libelle.equals("Centre")) displayName = "Centre";
            if  (libelle.equals("Nord")) displayName = "Nord";
            if(libelle.equals("Sud")) displayName = "Sud";
            if(libelle.equals("Territoire National")) displayName = "Territoire National";

            
            // Fond blanc semi-transparent pour meilleure lisibilité
            g2.setFont(labelFont);
            FontMetrics fm = g2.getFontMetrics();
            int textWidth = fm.stringWidth(displayName);
            int textHeight = fm.getHeight();
            
            g2.setColor(new Color(255, 255, 255, 200));
            g2.fillRoundRect(pos.x - textWidth / 2 - 4, pos.y - textHeight / 2 - 2, 
                             textWidth + 8, textHeight + 4, 8, 8);
            
            // Contour du fond
            g2.setColor(new Color(0, 0, 0, 100));
            g2.drawRoundRect(pos.x - textWidth / 2 - 4, pos.y - textHeight / 2 - 2, 
                             textWidth + 8, textHeight + 4, 8, 8);
            
            // Texte
            g2.setColor(new Color(0, 0, 0, 220));
            g2.setFont(labelFont);
            g2.drawString(displayName, pos.x - textWidth / 2, pos.y + fm.getAscent() / 2 - 2);
        }
    }

    /**
     * Dessine le label du département survolé en plus grand
     */
    private void drawHoverLabel(Graphics2D g2, String code) {
        Point pos = departmentLabelPositions.get(code);
        if (pos == null) return;
        
        String libelle = MapHaitiPolygons.getLibelleFromCode(code);
        if (libelle == null) return;
        
        String displayName = libelle;
        if (libelle.equals("Grande-Anse")) displayName = "Grande Anse";
        
        g2.setFont(hoverFont);
        FontMetrics fm = g2.getFontMetrics();
        int textWidth = fm.stringWidth(displayName);
        int textHeight = fm.getHeight();
        
        // Fond avec ombre
        g2.setColor(new Color(0, 0, 0, 150));
        g2.fillRoundRect(pos.x - textWidth / 2 - 6, pos.y - textHeight / 2 - 4, 
                         textWidth + 12, textHeight + 8, 12, 12);
        
        g2.setColor(new Color(255, 215, 0, 240));
        g2.fillRoundRect(pos.x - textWidth / 2 - 5, pos.y - textHeight / 2 - 3, 
                         textWidth + 10, textHeight + 6, 10, 10);
        
        // Texte
        g2.setColor(new Color(0, 0, 0));
        g2.setFont(hoverFont);
        g2.drawString(displayName, pos.x - textWidth / 2, pos.y + fm.getAscent() / 2 - 2);
        
        // Valeur si en mode heatmap
        if (heatmapMode && currentTotals != null && currentTotals.containsKey(code)) {
            Double val = currentTotals.get(code);
            if (val != null) {
                String valueStr;
                if (val >= 1000000000) {
                    valueStr = String.format("%.1f Md", val / 1000000000);
                } else if (val >= 1000000) {
                    valueStr = String.format("%.0f M", val / 1000000);
                } else {
                    valueStr = String.format("%.0f k", val / 1000);
                }
                
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 10));
                FontMetrics fm2 = g2.getFontMetrics();
                int valWidth = fm2.stringWidth(valueStr);
                
                g2.setColor(new Color(0, 0, 0, 180));
                g2.fillRoundRect(pos.x - valWidth / 2 - 4, pos.y + textHeight / 2 + 2, 
                                 valWidth + 8, 16, 6, 6);
                g2.setColor(new Color(255, 255, 255));
                g2.drawString(valueStr, pos.x - valWidth / 2, pos.y + textHeight / 2 + 13);
            }
        }
    }

    /**
     * Dessine une légende pour le mode heatmap
     */
    private void drawHeatmapLegend(Graphics2D g2, double maxValue) {
        int legendX = getWidth() - 120;
        int legendY = 20;
        int legendWidth = 100;
        int legendHeight = 15;
        
        g2.setComposite(AlphaComposite.SrcOver);
        g2.setColor(new Color(0, 0, 0, 180));
        g2.fillRoundRect(legendX - 10, legendY - 5, legendWidth + 20, legendHeight + 45, 10, 10);
        
        g2.setColor(Color.WHITE);
        g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
        g2.drawString("Intensité des investissements", legendX - 5, legendY - 2);
        
        for (int i = 0; i < legendWidth; i++) {
            float ratio = (float) i / legendWidth;
            int intensity = 80 + (int) (ratio * 120);
            Color c = new Color(200, 40, 40, Math.min(220, intensity + 40));
            g2.setColor(c);
            g2.fillRect(legendX + i, legendY, 1, legendHeight);
        }
        
        g2.setColor(Color.WHITE);
        g2.drawRect(legendX, legendY, legendWidth, legendHeight);
        
        g2.setFont(new Font("Segoe UI", Font.PLAIN, 9));
        g2.drawString("Faible", legendX, legendY + legendHeight + 12);
        g2.drawString("Élevé", legendX + legendWidth - 25, legendY + legendHeight + 12);
        
        if (maxValue > 0) {
            String maxStr;
            if (maxValue >= 1000000000) {
                maxStr = String.format("Max: %.1f Md", maxValue / 1000000000);
            } else if (maxValue >= 1000000) {
                maxStr = String.format("Max: %.0f M", maxValue / 1000000);
            } else {
                maxStr = String.format("Max: %,.0f", maxValue);
            }
            g2.drawString(maxStr, legendX + legendWidth - 50, legendY + legendHeight + 25);
        }
    }

    private void loadMapImage() {
        try {
            URL imgURL = getClass().getResource("/haiti_map.png");
            if (imgURL != null) {
                carteImage = ImageIO.read(imgURL);
            }
        } catch (IOException e) {
            System.err.println("Image non trouvée: " + e.getMessage());
            carteImage = null;
        }
    }

    private void updateScaledPolygons() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        cachedScaledPolygons.clear();
        for (Map.Entry<String, Polygon> entry : polygons.entrySet()) {
            Polygon scaled = polygonsManager.scalePolygon(entry.getValue(), w, h);
            if (scaled != null && scaled.npoints > 0) {
                cachedScaledPolygons.put(entry.getKey(), scaled);
            }
        }
    }

    public void updateHeatmapData(Map<String, Double> newTotals) {
        if (heatmapMode) {
            this.currentTotals = newTotals;
            repaint();
        }
    }
}