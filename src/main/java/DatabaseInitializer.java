import java.util.logging.Level;
import java.util.logging.Logger;

public final class DatabaseInitializer {

    private static final Logger LOGGER =
            Logger.getLogger(DatabaseInitializer.class.getName());

    private static final Object LOCK = new Object();
    private static final String ADMIN_EMAIL = "mingotroberto3@gmail.com";
    private static final String ADMIN_PASSWORD = "Cecile27@!&$";

    private DatabaseInitializer() {
    }

    public static void initialiser() {
        synchronized (LOCK) {
            UserData userData = new UserData();
            if (!userData.isEmpty()) {
                LOGGER.info(
                        "Initialisation administrateur ignorée : "
                        + "la table utilisateurs contient déjà des comptes.");
                return;
            }

            LOGGER.warning(
                    "Aucun utilisateur trouvé. "
                    + "Création du premier administrateur DASIP.");

            User user = new User();
            user.setNom("MINGOT");
            user.setPrenom("Roberto");
            user.setEmail(ADMIN_EMAIL);
            user.setPoste("Statisticien");
            user.setSecteur("Politiques");
            user.setRole("Codeur Avancé");
            user.setMotDePasse(ADMIN_PASSWORD);

            Acces acces = Acces.creerAdministrateur(ADMIN_EMAIL);

            try (AccesData accesData = new AccesData()) {
                try {
                    accesData.migrerTable();
                } catch (RuntimeException e) {
                    LOGGER.log(
                            Level.SEVERE,
                            "Impossible de préparer les permissions "
                            + "du premier administrateur.",
                            e);
                    return;
                }

                UserService userService = new UserService();
                boolean utilisateurCree;

                try {
                    utilisateurCree = userService.createUser(user);
                } catch (RuntimeException e) {
                    LOGGER.log(
                            Level.SEVERE,
                            "Erreur pendant la création du premier utilisateur.",
                            e);
                    return;
                }

                if (!utilisateurCree) {
                    LOGGER.severe("Échec de création du premier administrateur.");
                    return;
                }

                boolean accesCree;
                try {
                    accesCree = accesData.create(acces);
                } catch (RuntimeException e) {
                    LOGGER.log(
                            Level.SEVERE,
                            "Erreur pendant la création des permissions.",
                            e);
                    accesCree = false;
                }

                if (!accesCree) {
                    LOGGER.severe(
                            "Échec de création des permissions. "
                            + "Suppression du compte administrateur.");
                    try {
                        userData.delete(ADMIN_EMAIL);
                    } catch (RuntimeException cleanupEx) {
                        LOGGER.log(
                                Level.WARNING,
                                "Nettoyage impossible après échec d'attribution des permissions.",
                                cleanupEx);
                    }
                    return;
                }

                LOGGER.info("================================================");
                LOGGER.info("PREMIER ADMINISTRATEUR DASIP CRÉÉ AVEC SUCCÈS");
                LOGGER.info("Email : " + ADMIN_EMAIL);
                LOGGER.info("Rôle : ADMINISTRATEUR");
                LOGGER.info("Permissions : toutes les permissions disponibles");
                LOGGER.info("================================================");
            }
        }
    }
}