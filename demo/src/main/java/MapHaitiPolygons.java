import java.awt.Polygon;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class MapHaitiPolygons {

    private final Map<String, Polygon> polygons = new HashMap<>();
    private final Map<String, List<Polygon>> multiPartPolygons = new HashMap<>();

    public MapHaitiPolygons() {
        HaitiGeoLoader loader = new HaitiGeoLoader();

        // --- Polygone principal par département ---
        Map<String, Polygon> rawPolygons = loader.getPolygonsMap();
        for (Map.Entry<String, Polygon> e : rawPolygons.entrySet()) {
            String code = Constantes.normalizeDepartmentCode(e.getKey());
            if (code == null) code = e.getKey();          // fallback si inconnu
            polygons.put(code, e.getValue());
        }

        // --- Polygones secondaires (multi-part) ---
        for (Map.Entry<String, HaitiGeoLoader.Department> entry : loader.getDepartments().entrySet()) {
            String code = Constantes.normalizeDepartmentCode(entry.getKey());
            if (code == null) code = entry.getKey();
            List<Polygon> allPolys = entry.getValue().polygons;
            if (allPolys.size() > 1) {
                multiPartPolygons.put(code, new ArrayList<>(allPolys.subList(1, allPolys.size())));
            }
        }
    }

    public Map<String, Polygon> getPolygons() {
        return polygons;
    }

    public List<Polygon> getAllPolygonsForDept(String deptCode) {
        List<Polygon> result = new ArrayList<>();
        String code = Constantes.normalizeDepartmentCode(deptCode);
        if (code == null) code = deptCode;

        Polygon main = polygons.get(code);
        if (main != null) result.add(main);

        List<Polygon> subs = multiPartPolygons.get(code);
        if (subs != null) result.addAll(subs);

        return result;
    }

    public Polygon scalePolygon(Polygon original, int panelWidth, int panelHeight) {
        Polygon scaled = new Polygon();
        double scaleX = (double) panelWidth / HaitiGeoLoader.ORIGINAL_WIDTH;
        double scaleY = (double) panelHeight / HaitiGeoLoader.ORIGINAL_HEIGHT;
        double scale = Math.min(scaleX, scaleY);

        int offsetX = (int) ((panelWidth - (HaitiGeoLoader.ORIGINAL_WIDTH * scale)) / 2);
        int offsetY = (int) ((panelHeight - (HaitiGeoLoader.ORIGINAL_HEIGHT * scale)) / 2);

        for (int i = 0; i < original.npoints; i++) {
            int x = (int) (original.xpoints[i] * scale) + offsetX;
            int y = (int) (original.ypoints[i] * scale) + offsetY;
            scaled.addPoint(x, y);
        }
        return scaled;
    }

    // ============================================================
    //  HELPERS — alignés sur Constantes
    // ============================================================
    public static String getLibelleFromCode(String code) {
        return Constantes.getDepartementLibelle(code);
    }

    public static String getCodeFromLibelle(String libelle) {
        return Constantes.getDepartementCode(libelle);
    }
}