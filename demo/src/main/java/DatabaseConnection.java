import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class DatabaseConnection {

    private static volatile DatabaseConnection instance;
    private HikariDataSource dataSource;

    private DatabaseConnection() {
        initialiserDataSource();
    }

    public static DatabaseConnection getInstance() {
        if (instance == null) {
            synchronized (DatabaseConnection.class) {
                if (instance == null) {
                    instance = new DatabaseConnection();
                }
            }
        }
        return instance;
    }

    private void initialiserDataSource() {

        System.out.println("=== CONFIGURATION MYSQL ===");
        System.out.println("MYSQL_ADDON_HOST présent : "
                + (System.getenv("MYSQL_ADDON_HOST") != null));
        System.out.println("MYSQL_ADDON_DB présent : "
                + (System.getenv("MYSQL_ADDON_DB") != null));
        System.out.println("MYSQL_ADDON_USER présent : "
                + (System.getenv("MYSQL_ADDON_USER") != null));
        System.out.println("MYSQL_ADDON_PASSWORD présent : "
                + (System.getenv("MYSQL_ADDON_PASSWORD") != null));

        Properties props = chargerProperties();

        // ✅ DÉTECTION CLEVER CLOUD : présence de MYSQL_ADDON_HOST
        String addonHost = System.getenv("MYSQL_ADDON_HOST");
        boolean cleverCloud = addonHost != null && !addonHost.isBlank();

        String jdbcUrl;
        String username;
        String password;
        String source;

        if (cleverCloud) {

            String host = addonHost.trim();
            String port = valeur("MYSQL_ADDON_PORT", "3306");
            String dbName = obligatoire("MYSQL_ADDON_DB");
            username = obligatoire("MYSQL_ADDON_USER");
            password = obligatoire("MYSQL_ADDON_PASSWORD");

            jdbcUrl = "jdbc:mysql://" + host + ":" + port + "/" + dbName
                    + "?useSSL=true"
                    + "&requireSSL=true"
                    + "&serverTimezone=UTC"
                    + "&connectTimeout=15000"
                    + "&socketTimeout=30000";

            source = "Clever Cloud (MYSQL_ADDON_*)";

        } else {

            jdbcUrl = get("DB_URL", "db.jdbcUrl", props,
                    "jdbc:mysql://localhost:3306/app_db"
                    + "?useSSL=false"
                    + "&allowPublicKeyRetrieval=true"
                    + "&serverTimezone=UTC");

            username = get("DB_USER", "db.username", props, "root");
            password = get("DB_PASSWORD", "db.password", props, "");

            source = "Configuration locale";
        }

        System.out.println("======================================");
        System.out.println("SOURCE BD : " + source);
        System.out.println("URL JDBC  : " + jdbcUrl.replaceAll(
                "(?i)(password=)[^&]*", "$1****"));
        System.out.println("UTILISATEUR : " + username);
        System.out.println("======================================");

        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);

        config.setPoolName("DASIP-MySQL-Pool");
        config.setMaximumPoolSize(
                parseInt(get("DB_MAX_POOL_SIZE", "db.maximumPoolSize",
                        props, "5"), 5));

        config.setMinimumIdle(
                parseInt(get("DB_MIN_IDLE", "db.minimumIdle",
                        props, "1"), 1));

        config.setConnectionTimeout(20000);
        config.setValidationTimeout(5000);
        config.setIdleTimeout(300000);
        config.setMaxLifetime(1500000);
        config.setInitializationFailTimeout(10000);

        config.setConnectionTestQuery("SELECT 1");

        try {
            dataSource = new HikariDataSource(config);

            try (Connection conn = dataSource.getConnection()) {
                System.out.println("CONNEXION MYSQL REUSSIE");
                System.out.println("Base : "
                        + conn.getCatalog());
                System.out.println("URL : "
                        + conn.getMetaData().getURL());
            }

        } catch (Exception e) {

            if (dataSource != null) {
                dataSource.close();
                dataSource = null;
            }

            System.err.println("ERREUR CONNEXION MYSQL");
            System.err.println("Source : " + source);
            System.err.println("URL : " + jdbcUrl);
            e.printStackTrace();

            throw new IllegalStateException(
                    "Impossible de se connecter à la base de données.",
                    e);
        }
    }

    private static String obligatoire(String nom) {

        String valeur = System.getenv(nom);

        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException(
                    "Variable d'environnement obligatoire absente : "
                    + nom);
        }

        return valeur.trim();
    }

    private static String valeur(String nom, String defaut) {
        String v = System.getenv(nom);
        return v == null || v.isBlank() ? defaut : v.trim();
    }

    private static String get(
            String envName,
            String propName,
            Properties props,
            String defaultValue) {

        String v = System.getenv(envName);

        if (v != null && !v.isBlank()) {
            return v.trim();
        }

        if (props != null) {
            v = props.getProperty(propName);

            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }

        return defaultValue;
    }

    private static int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static Properties chargerProperties() {

        Properties props = new Properties();

        try (InputStream input =
                DatabaseConnection.class.getClassLoader()
                        .getResourceAsStream("database.properties")) {

            if (input == null) {
                System.out.println("database.properties absent.");
                return props;
            }

            props.load(input);

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Impossible de lire database.properties.", e);
        }

        return props;
    }

    public Connection getConnection() throws SQLException {

        if (dataSource == null || dataSource.isClosed()) {
            throw new SQLException(
                    "Le pool MySQL n'est pas initialisé.");
        }

        return dataSource.getConnection();
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
