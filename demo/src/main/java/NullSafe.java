import java.util.ArrayList;
import java.util.List;


public final class NullSafe {

    private NullSafe() {}


    public static String str(String s) {
        return s != null ? s : "";
    }


    public static String str(String s, String fallback) {
        return (s != null && !s.isBlank()) ? s : (fallback != null ? fallback : "");
    }

    public static <T> List<T> list(List<T> list) {
        return list != null ? list : new ArrayList<>();
    }


    public static <T> T or(T value, T fallback) {
        return value != null ? value : fallback;
    }

 
    public static Integer or(Integer value, Integer fallback) {
        return value != null ? value : fallback;
    }


    public static int i(Integer value) {
        return value != null ? value : 0;
    }


    public static long l(Long value) {
        return value != null ? value : 0L;
    }

    public static boolean b(Boolean value) {
        return value != null && value;
    }
}