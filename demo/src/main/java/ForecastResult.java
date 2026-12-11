import java.util.Map;

public class ForecastResult {
    public String indicator;
    public Map<String, Double> data;
    public double r2;
    public boolean historical;

    public ForecastResult(String indicator, Map<String, Double> data, double r2, boolean historical) {
        this.indicator = indicator;
        this.data = data;
        this.r2 = r2;
        this.historical = historical;
    }

    // Pour faciliter la construction
    public ForecastResult(String indicator, String year, double value, double r2, boolean historical) {
        this(indicator, Map.of(year, value), r2, historical);
    }
}