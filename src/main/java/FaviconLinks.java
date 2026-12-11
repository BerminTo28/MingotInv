import java.io.PrintWriter;

public final class FaviconLinks {
    private FaviconLinks() {}

    public static void print(PrintWriter out, String contextPath) {
        String logo = contextPath + "/resources/logo_centre.png";
        out.println("<link rel=\"icon\" type=\"image/png\" href=\"" + logo + "\">");
        out.println("<link rel=\"apple-touch-icon\" href=\"" + logo + "\">");
    }
}