public final class AccesPermissions {

    public static final int PERM_READ   = 1;
    public static final int PERM_CREATE = 2;
    public static final int PERM_MODIFY = 4;
    public static final int PERM_DELETE = 8;

    public static final int TOUTES_PERMISSIONS =
            PERM_READ | PERM_CREATE | PERM_MODIFY | PERM_DELETE;

    private AccesPermissions() {}

    public static int maskForPermission(String permission) {
        if (permission == null) return 0;
        return switch (permission.toLowerCase()) {
            case "read"   -> PERM_READ;
            case "create" -> PERM_CREATE;
            case "modify" -> PERM_MODIFY;
            case "delete" -> PERM_DELETE;
            default       -> 0;
        };
    }

    public static boolean has(int mask, String permission) {
        int p = maskForPermission(permission);
        return p != 0 && (mask & p) != 0;
    }

    public static String describe(int mask) {
        if (mask == 0) return "Aucun accès";
        StringBuilder sb = new StringBuilder();
        if ((mask & PERM_READ)   != 0) sb.append("R ");
        if ((mask & PERM_CREATE) != 0) sb.append("C ");
        if ((mask & PERM_MODIFY) != 0) sb.append("M ");
        if ((mask & PERM_DELETE) != 0) sb.append("D ");
        return sb.toString().trim();
    }
}