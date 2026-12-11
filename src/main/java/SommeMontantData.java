
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;


public class SommeMontantData {

    private static final Logger LOGGER =
            Logger.getLogger(SommeMontantData.class.getName());

    private static final String TABLE_NAME = "projets";

    private final DataSource dataSource;

    public SommeMontantData() {
        this.dataSource =
                DatabaseConnection.getInstance().getDataSource();
    }

    public SommeMontantData(DataSource dataSource) {
        if (dataSource == null) {
            throw new IllegalArgumentException(
                    "La source de données ne peut pas être null.");
        }

        this.dataSource = dataSource;
    }

    public long calculerSommeMontantPourPouvoir(
            int codePouvoir,
            String exerciceFiscal) {

        validerExercice(exerciceFiscal);

        if (codePouvoir < 1 || codePouvoir > 4) {
            throw new IllegalArgumentException(
                    "Code pouvoir invalide : " + codePouvoir);
        }

        String sql =
                "SELECT COALESCE(SUM(montantAlloue), 0) "
              + "FROM " + TABLE_NAME + " "
              + "WHERE exerciceFiscal = ? "
              + "AND SUBSTRING(projetId, 1, 1) = ?";

        return executerSomme(
                sql,
                exerciceFiscal,
                String.valueOf(codePouvoir),
                "Pouvoir " + codePouvoir
        );
    }


    public long calculerSommeMontantPourSecteur(
            int codeSecteur,
            String exerciceFiscal) {

        validerExercice(exerciceFiscal);

        if (codeSecteur < 1 || codeSecteur > 4) {
            throw new IllegalArgumentException(
                    "Code secteur invalide : " + codeSecteur);
        }

        String sql =
                "SELECT COALESCE(SUM(montantAlloue), 0) "
              + "FROM " + TABLE_NAME + " "
              + "WHERE exerciceFiscal = ? "
              + "AND SUBSTRING(projetId, 2, 1) = ?";

        return executerSomme(
                sql,
                exerciceFiscal,
                String.valueOf(codeSecteur),
                "Secteur " + codeSecteur
        );
    }


    public long calculerSommeMontantPourMinistere(
            String codeMinistere,
            String exerciceFiscal) {

        validerExercice(exerciceFiscal);

        if (codeMinistere == null
                || !codeMinistere.matches("\\d{4}")
                || !Constantes.isValidMinistereCode(codeMinistere)) {

            throw new IllegalArgumentException(
                    "Code ministère invalide : " + codeMinistere);
        }

        String sql =
                "SELECT COALESCE(SUM(montantAlloue), 0) "
              + "FROM " + TABLE_NAME + " "
              + "WHERE exerciceFiscal = ? "
              + "AND SUBSTRING(projetId, 1, 4) = ?";

        return executerSomme(
                sql,
                exerciceFiscal,
                codeMinistere,
                "Ministère " + codeMinistere
        );
    }

    public long calculerSommeMontantPourProgramme(
            String projetId,
            String exerciceFiscal) {
        validerExercice(exerciceFiscal);
        String projetValide = validerEtNormaliserProjetId(projetId);
        String codeProgramme =
                Constantes.getProgrammeCode(projetValide);
        String sql =
                "SELECT COALESCE(SUM(montantAlloue), 0) "
              + "FROM " + TABLE_NAME + " "
              + "WHERE exerciceFiscal = ? "
              + "AND SUBSTRING(projetId, 1, 9) = ?";

        return executerSomme(
                sql,
                exerciceFiscal,
                codeProgramme,
                "Programme " + codeProgramme
        );
    }


    public long calculerSommeMontantPourChapitre(
            String projetId,
            String exerciceFiscal) {
        validerExercice(exerciceFiscal);
        String projetValide = validerEtNormaliserProjetId(projetId);
        String codeChapitre =
                Constantes.getChapitreCode(projetValide);
        String sql =
                "SELECT COALESCE(SUM(montantAlloue), 0) "
              + "FROM " + TABLE_NAME + " "
              + "WHERE exerciceFiscal = ? "
              + "AND SUBSTRING(projetId, 1, 5) = ?";
        return executerSomme(
                sql,
                exerciceFiscal,
                codeChapitre,
                "Chapitre " + codeChapitre
        );
    }


    private long executerSomme(
            String sql,
            String exerciceFiscal,
            String code,
            String description) {

        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, exerciceFiscal.trim());
            ps.setString(2, code);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    long somme = rs.getLong(1);

                    LOGGER.info(() ->
                            "Somme calculée : " + description
                            + " | Exercice : " + exerciceFiscal
                            + " | Montant : " + somme);

                    return somme;
                }
            }

        } catch (SQLException e) {
            LOGGER.log(
                    Level.SEVERE,
                    "Erreur calcul somme : " + description
                    + " | Exercice : " + exerciceFiscal,
                    e
            );
            throw new IllegalStateException(
                    "Impossible de calculer la somme pour "
                    + description, e);
        }
        return 0L;
    }

    private String validerEtNormaliserProjetId(String projetId) {
        Constantes.validerProjetId(projetId);
        return projetId.trim();
    }


    private void validerExercice(String exerciceFiscal) {
        if (exerciceFiscal == null
                || exerciceFiscal.isBlank()) {
            throw new IllegalArgumentException(
                    "L'exercice fiscal est obligatoire.");
        }
    }
}
