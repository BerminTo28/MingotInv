import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;


public final class Flash {

    private static final String KEY_SUCCESS = "flash_success";
    private static final String KEY_ERROR   = "flash_error";

    private Flash() {}

    public static void success(HttpServletRequest req, String msg) {
        req.getSession().setAttribute(KEY_SUCCESS, msg);
    }

    public static void error(HttpServletRequest req, String msg) {
        req.getSession().setAttribute(KEY_ERROR, msg);
    }

    public static String consumeSuccess(HttpSession session) {
        if (session == null) return null;
        Object v = session.getAttribute(KEY_SUCCESS);
        if (v != null) session.removeAttribute(KEY_SUCCESS);
        return (v == null) ? null : v.toString();
    }

    public static String consumeError(HttpSession session) {
        if (session == null) return null;
        Object v = session.getAttribute(KEY_ERROR);
        if (v != null) session.removeAttribute(KEY_ERROR);
        return (v == null) ? null : v.toString();
    }
}