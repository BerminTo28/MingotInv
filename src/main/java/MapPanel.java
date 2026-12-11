import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JPanel;

public class MapPanel extends JPanel {

    private final MapHaitiPolygons polygonsManager;
    private final Map<String, Polygon> polygons;
    private final Map<String, Point> labelPositions = new HashMap<>();

    private String selectedDeptCode;   // toujours normalisé ("01".."10" ou "00")
    private String hoveredDeptCode;    // idem
    private Map<String, Double> currentTotals;
    private boolean heatmapMode = false;
    private Runnable onDeptSelected;

    private final Font labelFont = new Font("Segoe UI", Font.BOLD, 12);
    private final Font hoverFont = new Font("Segoe UI", Font.BOLD, 14);

    private static final Color[] DEPT_COLORS = {
            new Color(31, 119, 180),
            new Color(255, 127, 14),
            new Color(44, 160, 44),
            new Color(214, 39, 40),
            new Color(148, 103, 189),
            new Color(140, 86, 75),
            new Color(227, 119, 194),
            new Color(127, 127, 127),
            new Color(188, 189, 34),
            new Color(23, 190, 207),
            new Color(255, 187, 120)
    };

    public MapPanel(MapHaitiPolygons polygonsManager) {
        this.polygonsManager = polygonsManager;
        this.polygons = polygonsManager.getPolygons();
        setBackground(new Color(240, 248, 255));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        calculateLabelPositions();

        MouseAdapter ma = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                String found = findDeptAt(e.getX(), e.getY());
                if (!java.util.Objects.equals(found, hoveredDeptCode)) {
                    hoveredDeptCode = found;
                    repaint();
                }
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                String found = findDeptAt(e.getX(), e.getY());
                // Normalisation cohérente avec Constantes
                selectedDeptCode = (found == null) ? null
                        : Constantes.normalizeDepartmentCode(found);
                repaint();
                if (onDeptSelected != null) {
                    onDeptSelected.run();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoveredDeptCode = null;
                repaint();}};
        addMouseListener(ma);
        addMouseMotionListener(ma);
    }

    private void calculateLabelPositions() {
        labelPositions.clear();
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        for (Map.Entry<String, Polygon> entry : polygons.entrySet()) {
            String code = entry.getKey();
            List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(code);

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
                labelPositions.put(code, new Point(totalX / pointCount, totalY / pointCount));
            }
        }
        adjustLabelPositions();
    }

    private void adjustLabelPositions() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        Point artibonite = labelPositions.get("02");
        if (artibonite != null) { artibonite.x = w * 35 / 100; artibonite.y = h * 40 / 100; }

        Point centre = labelPositions.get("06");
        if (centre != null) { centre.x = w * 50 / 100; centre.y = h * 45 / 100; }

        Point ouest = labelPositions.get("01");
        if (ouest != null) { ouest.x = w * 60 / 100; ouest.y = h * 50 / 100; }

        Point sud = labelPositions.get("07");
        if (sud != null) { sud.x = w * 55 / 100; sud.y = h * 70 / 100; }

        Point nord = labelPositions.get("05");
        if (nord != null) { nord.x = w * 55 / 100; nord.y = h * 25 / 100; }

        Point nippes = labelPositions.get("10");
        if (nippes != null) { nippes.x = w * 45 / 100; nippes.y = h * 60 / 100; }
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
        this.selectedDeptCode = (code == null || code.isBlank())
                ? null
                : Constantes.normalizeDepartmentCode(code);
        repaint();
    }

    public void setOnDeptSelected(Runnable action) {
        this.onDeptSelected = action;
    }

    public void clearSelection() {
        selectedDeptCode = null;
        repaint();
    }

    public void setHeatmapMode(boolean enabled) {
        this.heatmapMode = enabled;
        repaint();
    }

    public void setTotals(Map<String, Double> totals) {
        this.currentTotals = totals;
        repaint();
    }

    private Color getDepartmentColor(String code) {
        int index = 0;
        for (String deptCode : polygons.keySet()) {
            if (deptCode.equals(code)) {
                return DEPT_COLORS[index % DEPT_COLORS.length];
            }
            index++;
        }
        return Color.LIGHT_GRAY;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) { g2.dispose(); return; }

        if (labelPositions.isEmpty() || labelPositions.size() != polygons.size()) {
            calculateLabelPositions();
        }

        double maxValue = 1.0;
        if (heatmapMode && currentTotals != null && !currentTotals.isEmpty()) {
            maxValue = currentTotals.values().stream().max(Double::compare).orElse(1.0);
        }

        // --- Remplissage ---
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
                    colorToApply = getDepartmentColor(code);
                }
            } else {
                colorToApply = getDepartmentColor(code);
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

        // --- Contours ---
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

        drawLabels(g2);

        if (hoveredDeptCode != null) {
            highlightDepartment(g2, hoveredDeptCode, new Color(255, 255, 0, 180), 3f);
            drawHoverLabel(g2, hoveredDeptCode);
        }

        if (selectedDeptCode != null && !selectedDeptCode.equals(hoveredDeptCode)) {
            highlightDepartment(g2, selectedDeptCode, new Color(255, 215, 0, 200), 4f);
        }

        g2.dispose();
    }

    private void highlightDepartment(Graphics2D g2, String code, Color color, float strokeWidth) {
        List<Polygon> deptPolys = polygonsManager.getAllPolygonsForDept(code);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(strokeWidth));
        for (Polygon origPoly : deptPolys) {
            Polygon scaled = polygonsManager.scalePolygon(origPoly, getWidth(), getHeight());
            if (scaled != null && scaled.npoints > 0) {
                g2.drawPolygon(scaled);
            }
        }
    }

    private void drawLabels(Graphics2D g2) {
        for (Map.Entry<String, Point> entry : labelPositions.entrySet()) {
            String code = entry.getKey();
            Point pos = entry.getValue();
            if (pos == null) continue;

            String libelle = Constantes.getDepartementLibelle(code);
            if (libelle == null) continue;

            String displayName = getShortName(libelle);

            g2.setFont(labelFont);
            FontMetrics fm = g2.getFontMetrics();
            int textWidth = fm.stringWidth(displayName);
            int textHeight = fm.getHeight();

            g2.setColor(new Color(255, 255, 255, 200));
            g2.fillRoundRect(pos.x - textWidth / 2 - 4, pos.y - textHeight / 2 - 2,
                    textWidth + 8, textHeight + 4, 8, 8);

            g2.setColor(new Color(0, 0, 0, 100));
            g2.drawRoundRect(pos.x - textWidth / 2 - 4, pos.y - textHeight / 2 - 2,
                    textWidth + 8, textHeight + 4, 8, 8);

            g2.setColor(new Color(0, 0, 0, 220));
            g2.drawString(displayName, pos.x - textWidth / 2, pos.y + fm.getAscent() / 2 - 2);
        }
    }

    private void drawHoverLabel(Graphics2D g2, String code) {
        Point pos = labelPositions.get(code);
        if (pos == null) return;

        String libelle = Constantes.getDepartementLibelle(code);
        if (libelle == null) return;

        String displayName = getShortName(libelle);

        g2.setFont(hoverFont);
        FontMetrics fm = g2.getFontMetrics();
        int textWidth = fm.stringWidth(displayName);
        int textHeight = fm.getHeight();

        g2.setColor(new Color(0, 0, 0, 150));
        g2.fillRoundRect(pos.x - textWidth / 2 - 6, pos.y - textHeight / 2 - 4,
                textWidth + 12, textHeight + 8, 12, 12);

        g2.setColor(new Color(255, 215, 0, 240));
        g2.fillRoundRect(pos.x - textWidth / 2 - 5, pos.y - textHeight / 2 - 3,
                textWidth + 10, textHeight + 6, 10, 10);

        g2.setColor(new Color(0, 0, 0));
        g2.setFont(hoverFont);
        g2.drawString(displayName, pos.x - textWidth / 2, pos.y + fm.getAscent() / 2 - 2);

        if (heatmapMode && currentTotals != null && currentTotals.containsKey(code)) {
            Double val = currentTotals.get(code);
            if (val != null) {
                String valueStr = formatValue(val);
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

    private String getShortName(String libelle) {
        if (libelle == null) return "";
        return switch (libelle) {
            case "Grande-Anse", "Grand'Anse" -> "Grande Anse";
            case "Territoire National" -> "National";
            default -> libelle;
        };
    }

    private String formatValue(double val) {
        if (val >= 1_000_000_000) return String.format("%.1f Md", val / 1_000_000_000);
        if (val >= 1_000_000)     return String.format("%.0f M",  val / 1_000_000);
        if (val >= 1_000)         return String.format("%.0f k",  val / 1_000);
        return String.format("%.0f", val);
    }
}