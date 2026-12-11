import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebListener
public class AppInitializer implements ServletContextListener {

    private static final Logger LOGGER =
            Logger.getLogger(AppInitializer.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent sce) {

        LOGGER.info("========== INITIALISATION DE L'APPLICATION ==========");

        try {
            DatabaseConnection db = DatabaseConnection.getInstance();

            if (db == null || db.getDataSource() == null) {
                throw new IllegalStateException(
                        "DataSource MySQL non initialisé."
                );
            }

            LOGGER.info("Connexion à la base de données établie.");

            MigrationManager.initialiserBaseDeDonnees(
                    db.getDataSource()
            );

            LOGGER.info("Migrations terminées avec succès.");

        } catch (Exception e) {

            LOGGER.log(
                    Level.SEVERE,
                    "ÉCHEC DE L'INITIALISATION DE L'APPLICATION.",
                    e
            );

            sce.getServletContext().log(
                    "Démarrage interrompu : migrations non terminées.",
                    e
            );

            throw new IllegalStateException(
                    "Impossible de démarrer DASIP : "
                    + "la base de données n'est pas correctement initialisée.",
                    e
            );
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {

        LOGGER.info("Arrêt de l'application...");

        try {
            DatabaseConnection db = DatabaseConnection.getInstance();

            if (db != null) {
                HikariDataSource ds = db.getDataSource();

                if (ds != null && !ds.isClosed()) {
                    ds.close();
                    LOGGER.info("Pool HikariCP fermé.");
                }
            }

        } catch (Exception e) {
            LOGGER.log(
                    Level.WARNING,
                    "Erreur lors de la fermeture du pool de connexions.",
                    e
            );
        }
    }
}
