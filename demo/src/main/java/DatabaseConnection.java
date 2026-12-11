import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

public class DatabaseConnection {

    private static DatabaseConnection instance;
    private HikariDataSource dataSource;

    private DatabaseConnection() {
        initialiserDataSource();
    }

    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    private void initialiserDataSource() {
        Properties props = chargerProperties();

        HikariConfig config = new HikariConfig();

        // Paramètres communs
        config.setMaximumPoolSize(parseInt(get("DB_MAX_POOL_SIZE", "db.maximumPoolSize", props, "100"), 100));
        config.setMinimumIdle(parseInt(get("DB_MIN_IDLE", "db.minimumIdle", props, "10"), 10));
        config.setIdleTimeout(300_000);
        config.setConnectionTimeout(20_000);

        try {
            // 1. Tentative LOCALE
            System.out.println("Tentative de connexion à la base LOCALE...");
            config.setJdbcUrl(get("DB_URL", "db.jdbcUrl", props, "jdbc:mysql://localhost:3306/bullshit?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"));
            config.setUsername(get("DB_USER", "db.username", props, "root"));
            config.setPassword(get("DB_PASSWORD", "db.password", props, ""));

            dataSource = new HikariDataSource(config);

            try (Connection conn = dataSource.getConnection()) {
                System.out.println("✅ Connecté à la base LOCALE : " + conn);
            }

        } catch (SQLException e) {
            System.err.println("⚠️ Échec de la base locale. Basculement vers la base DISTANTE...");

            if (dataSource != null) {
                dataSource.close();
            }

            // 2. Basculement DISTANT
            try {
                HikariConfig remoteConfig = new HikariConfig();
                remoteConfig.setJdbcUrl(get("DB_REMOTE_URL", "db.remote.jdbcUrl", props, ""));
                remoteConfig.setUsername(get("DB_REMOTE_USER", "db.remote.username", props, ""));
                remoteConfig.setPassword(get("DB_REMOTE_PASSWORD", "db.remote.password", props, ""));

                remoteConfig.setMaximumPoolSize(config.getMaximumPoolSize());
                remoteConfig.setMinimumIdle(config.getMinimumIdle());

                dataSource = new HikariDataSource(remoteConfig);
                System.out.println("✅ Connecté à la base DISTANTE.");

            } catch (Exception ex) {
                System.err.println("❌ Erreur critique : impossible de joindre la base locale ni la base distante.");
                ex.printStackTrace();
            }
        }
    }


    private static String get(String envName, String propName,
                              Properties props, String defaultValue) {
        String v = System.getenv(envName);
        if (v != null && !v.isBlank()) return v;
        if (props != null) {
            v = props.getProperty(propName);
            if (v != null && !v.isBlank()) return v;
        }
        return defaultValue;
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return def; }
    }

    private static Properties chargerProperties() {
        Properties props = new Properties();
        try (InputStream input = DatabaseConnection.class.getClassLoader()
                .getResourceAsStream("database.properties")) {
            if (input == null) {
                System.out.println("ℹ️ database.properties absent — utilisation des variables d'environnement.");
                return props;
            }
            props.load(input);
            System.out.println("ℹ️ database.properties chargé (dev local).");
        } catch (IOException ex) {
            System.err.println("⚠️ Lecture database.properties impossible : " + ex.getMessage());
        }
        return props;
    }

    public Connection getConnection() throws SQLException {
        if (dataSource == null) {
            throw new SQLException("Le pool de connexions n'est pas initialisé.");
        }
        return dataSource.getConnection();
    }

    public HikariDataSource getDataSource() {
        return dataSource;
    }
}