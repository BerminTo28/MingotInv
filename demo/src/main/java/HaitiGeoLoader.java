import java.awt.Polygon;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class HaitiGeoLoader {

    public static final int ORIGINAL_WIDTH = 1052;
    public static final int ORIGINAL_HEIGHT = 744;

    private static final double MIN_LON = -74.5;
    private static final double MAX_LON = -71.5;
    private static final double MIN_LAT = 18.0;
    private static final double MAX_LAT = 20.0;

    private final Map<String, Department> departments = new HashMap<>();

    public static class Department {
        public String code;
        public String name;
        public List<Polygon> polygons = new ArrayList<>();
    }

    public HaitiGeoLoader() {
        load();
    }

    private void load() {
        try (InputStream is = getClass().getResourceAsStream("/haiti_departements.geojson")) {
            if (is == null) {
                throw new RuntimeException("GeoJSON introuvable : /haiti_departements.geojson");
            }

            ObjectMapper mapper = new ObjectMapper();
            JsonNode root = mapper.readTree(is);
            JsonNode features = root.path("features");

            if (!features.isArray() || features.size() == 0) {
                throw new RuntimeException("GeoJSON invalide : 'features' absent ou vide");
            }

            for (JsonNode feature : features) {
                JsonNode props = feature.path("properties");

                String rawCode = extractCodeSafe(props);
                if (rawCode == null || rawCode.isBlank()) {
                    System.err.println("❌ Code introuvable dans properties : " + props);
                    continue;
                }

                // NORMALISATION VIA CONSTANTES
                String code = Constantes.normalizeDepartmentCode(rawCode);
                if (code == null) {
                    System.err.println("❌ Code non reconnu: " + rawCode);
                    continue;
                }

                String name = extractNameSafe(props);
                final String deptName = (name != null && !name.isBlank()) ? name : Constantes.getDepartementLibelle(code);

                JsonNode geometry = feature.path("geometry");
                if (geometry.isMissingNode()) {
                    System.err.println("❌ Géométrie manquante pour " + code);
                    continue;
                }

                String geomType = geometry.path("type").asText();
                List<Polygon> polys = new ArrayList<>();
                JsonNode coords = geometry.path("coordinates");

                if (null == geomType) {
                    System.err.println("❌ Type non supporté : " + geomType);
                    continue;
                } else switch (geomType) {
                    case "Polygon" -> {
                        if (coords.size() > 0) {
                            polys.add(createPolygonFromRing(coords.get(0)));
                        }
                    }
                    case "MultiPolygon" -> {
                        for (JsonNode poly : coords) {
                            if (poly.size() > 0) {
                                polys.add(createPolygonFromRing(poly.get(0)));
                            }
                        }
                    }
                    default -> {
                        System.err.println("❌ Type non supporté : " + geomType);
                        continue;
                    }
                }

                if (polys.isEmpty()) {
                    System.err.println("❌ Aucun polygone pour " + code);
                    continue;
                }

                Department dept = departments.get(code);
                if (dept == null) {
                    dept = new Department();
                    dept.code = code;
                    dept.name = deptName;
                    departments.put(code, dept);
                }
                dept.polygons.addAll(polys);
            }

            System.out.println("✅ Chargement terminé : " + departments.size() + " départements chargés.");

        } catch (Exception e) {
            throw new RuntimeException("Erreur chargement GeoJSON", e);
        }
    }

    private String extractCodeSafe(JsonNode props) {
        String[] keys = {"code", "CODE", "adm1_code", "ADM1_CODE", "adm1_pcode", "ADM1_PCODE", "id", "ID", "ID_1", "dept_code", "deptCode"};
        for (String k : keys) {
            JsonNode v = props.get(k);
            if (v != null && !v.isNull() && !v.asText().isBlank()) {
                return v.asText();
            }
        }
        return null;
    }

    private String extractNameSafe(JsonNode props) {
        String[] keys = {"name", "NAME", "adm1_name", "ADM1_NAME", "nom", "NOM", "libelle"};
        for (String k : keys) {
            JsonNode v = props.get(k);
            if (v != null && !v.isNull() && !v.asText().isBlank()) {
                return v.asText();
            }
        }
        return null;
    }

    private Polygon createPolygonFromRing(JsonNode ring) {
        Polygon poly = new Polygon();
        for (JsonNode point : ring) {
            double lon = point.get(0).asDouble();
            double lat = point.get(1).asDouble();
            int x = (int) lonToX(lon);
            int y = (int) latToY(lat);
            poly.addPoint(x, y);
        }
        return poly;
    }

    private double lonToX(double lon) {
        return (lon - MIN_LON) / (MAX_LON - MIN_LON) * ORIGINAL_WIDTH;
    }

    private double latToY(double lat) {
        return (MAX_LAT - lat) / (MAX_LAT - MIN_LAT) * ORIGINAL_HEIGHT;
    }

    public Map<String, Department> getDepartments() {
        return departments;
    }

    public Map<String, Polygon> getPolygonsMap() {
        Map<String, Polygon> map = new HashMap<>();
        for (Map.Entry<String, Department> entry : departments.entrySet()) {
            List<Polygon> polys = entry.getValue().polygons;
            if (!polys.isEmpty()) {
                map.put(entry.getKey(), polys.get(0));
            }
        }
        return map;
    }
}