import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class DatabaseConnection {

    private static volatile DatabaseConnection instance;
    private volatile HikariDataSource dataSource;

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

        Properties props = chargerProperties();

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
                    + "&socketTimeout=30000"
                    + "&tcpKeepAlive=true";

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

        // Logs : aucun secret, pas d'URL complète
        System.out.println("SOURCE BD : " + source);
        System.out.println("UTILISATEUR : " + username);

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setPoolName("DASIP-MySQL-Pool");

        // Plafond du plan MySQL Clever Cloud à vérifier avant d'augmenter
        int max = Math.max(2, parseInt(get("DB_MAX_POOL_SIZE",
                "db.maximumPoolSize", props, "5"), 5));
        int minIdle = Math.min(max, Math.max(1, parseInt(get("DB_MIN_IDLE",
                "db.minimumIdle", props, "1"), 1)));

        config.setMaximumPoolSize(max);
        config.setMinimumIdle(minIdle);

        config.setConnectionTimeout(20_000);
        config.setValidationTimeout(5_000);

        // Correctif de la panne : renouveler/pinguer avant le wait_timeout
        config.setKeepaliveTime(60_000);   // ping des connexions au repos
        config.setIdleTimeout(300_000);    // doit rester < maxLifetime
        config.setMaxLifetime(600_000);    // 10 min (avant: 25 min)

        config.setInitializationFailTimeout(10_000);
        config.setConnectionTestQuery("SELECT 1");

        // Détection de fuites : mettre 0 une fois le code nettoyé
        config.setLeakDetectionThreshold(
                parseInt(get("DB_LEAK_THRESHOLD_MS", "db.leakThresholdMs",
                        props, "30000"), 30_000));

        // Statements préparés mis en cache côté driver
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "100");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "4096");

        try {
            dataSource = new HikariDataSource(config);

            try (Connection conn = dataSource.getConnection()) {
                System.out.println("CONNEXION MYSQL REUSSIE, base : "
                        + conn.getCatalog());
            }

        } catch (Exception e) {
            if (dataSource != null) {
                dataSource.close();
                dataSource = null;
            }
            System.err.println("ERREUR CONNEXION MYSQL (" + source + ")");
            e.printStackTrace();
            throw new IllegalStateException(
                    "Impossible de se connecter à la base de données.", e);
        }
    }

    private static String obligatoire(String nom) {
        String valeur = System.getenv(nom);
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalStateException(
                    "Variable d'environnement obligatoire absente : " + nom);
        }
        return valeur.trim();
    }

    private static String valeur(String nom, String defaut) {
        String v = System.getenv(nom);
        return v == null || v.isBlank() ? defaut : v.trim();
    }

    private static String get(String envName, String propName,
                              Properties props, String defaultValue) {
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
        try (InputStream input = DatabaseConnection.class.getClassLoader()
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
        HikariDataSource ds = dataSource;
        if (ds == null || ds.isClosed()) {
            throw new SQLException("Le pool MySQL n'est pas initialisé.");
        }
        return ds.getConnection();
    }

    /** Pour un endpoint /health : renvoie true si la base répond. */
    public boolean estDisponible() {
        try (Connection c = getConnection()) {
            return c.isValid(3);
        } catch (SQLException e) {
            return false;
        }
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }

    public void close() {
        HikariDataSource ds = dataSource;
        if (ds != null && !ds.isClosed()) {
            ds.close();
        }
    }
}
