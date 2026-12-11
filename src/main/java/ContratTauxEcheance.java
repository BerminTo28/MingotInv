import java.time.LocalDate;
import java.util.Objects;

public class ContratTauxEcheance {

    private String code;

    /** Libellé lisible (affiché dans l'IHM). */
    private String libelle;

    /** Pourcentage du taux (0..100). */
    private double pourcentage;

    /** Montant calculé ou saisi (en centimes). */
    private long montant;

    /** Date d'échéance du taux. */
    private LocalDate dateEcheance;

    /** Indique si l'échéance a été honorée / vérifiée. */
    private boolean verifie;

    /** Ordre d'affichage / de traitement. */
    private int ordre;

    // --------------------------------------------------
    // CONSTRUCTEURS
    // --------------------------------------------------

    public ContratTauxEcheance() {
        this("", "", 0.0, 0L, null, false, 0);
    }

    public ContratTauxEcheance(
            String code,
            String libelle,
            double pourcentage,
            long montant,
            LocalDate dateEcheance,
            boolean verifie,
            int ordre) {

        this.code = code != null ? code : "";
        this.libelle = libelle != null ? libelle : "";

        setPourcentage(pourcentage);
        setMontant(montant);

        this.dateEcheance = dateEcheance;
        this.verifie = verifie;
        this.ordre = Math.max(ordre, 0);
    }

    // --------------------------------------------------
    // CODE
    // --------------------------------------------------

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code != null ? code : "";
    }

    // --------------------------------------------------
    // LIBELLÉ
    // --------------------------------------------------

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle != null ? libelle : "";
    }

    // --------------------------------------------------
    // POURCENTAGE
    // --------------------------------------------------

    public double getPourcentage() {
        return pourcentage;
    }

    public void setPourcentage(double pourcentage) {

        if (!Double.isFinite(pourcentage)
                || pourcentage < 0
                || pourcentage > 100) {

            throw new IllegalArgumentException(
                    "Le pourcentage du taux doit être compris entre 0 et 100."
            );
        }

        this.pourcentage = pourcentage;
    }

    // --------------------------------------------------
    // MONTANT
    // --------------------------------------------------

    public long getMontant() {
        return montant;
    }

    public void setMontant(long montant) {

        if (montant < 0) {
            throw new IllegalArgumentException(
                    "Le montant du taux ne peut pas être négatif."
            );
        }

        this.montant = montant;
    }

    // --------------------------------------------------
    // DATE D'ÉCHÉANCE
    // --------------------------------------------------

    public LocalDate getDateEcheance() {
        return dateEcheance;
    }

    public void setDateEcheance(LocalDate dateEcheance) {
        this.dateEcheance = dateEcheance;
    }

    // --------------------------------------------------
    // VÉRIFICATION
    // --------------------------------------------------

    public boolean isVerifie() {
        return verifie;
    }

    public void setVerifie(boolean verifie) {
        this.verifie = verifie;
    }

    // --------------------------------------------------
    // ORDRE
    // --------------------------------------------------

    public int getOrdre() {
        return ordre;
    }

    public void setOrdre(int ordre) {
        this.ordre = Math.max(ordre, 0);
    }

    // --------------------------------------------------
    // CALCUL DU MONTANT
    // --------------------------------------------------

    public long calculerMontant(long total) {

        if (total < 0) {
            throw new IllegalArgumentException(
                    "Le montant total ne peut pas être négatif."
            );
        }

        long val = Math.round(
                (pourcentage / 100.0) * total
        );

        this.montant = val;

        return val;
    }

    public boolean estEnRetard() {

        return !verifie
                && dateEcheance != null
                && dateEcheance.isBefore(LocalDate.now());
    }

    public boolean estEchueAujourdhui() {

        return !verifie
                && dateEcheance != null
                && dateEcheance.equals(LocalDate.now());
    }

    public boolean estReglee() {
        return verifie;
    }

    @Override
    public String toString() {

        return "ContratTauxEcheance{" +
                "code='" + code + '\'' +
                ", libelle='" + libelle + '\'' +
                ", pourcentage=" + pourcentage +
                ", montant=" + montant +
                ", dateEcheance=" + dateEcheance +
                ", verifie=" + verifie +
                ", ordre=" + ordre +
                '}';
    }

    @Override
    public boolean equals(Object o) {

        if (this == o) return true;

        if (o == null || getClass() != o.getClass()) {
            return false;
        }

        ContratTauxEcheance that = (ContratTauxEcheance) o;

        return Double.compare(
                that.pourcentage, pourcentage
        ) == 0
                && montant == that.montant
                && verifie == that.verifie
                && ordre == that.ordre
                && Objects.equals(code, that.code)
                && Objects.equals(libelle, that.libelle)
                && Objects.equals(dateEcheance, that.dateEcheance);
    }

    @Override
    public int hashCode() {

        return Objects.hash(
                code,
                libelle,
                pourcentage,
                montant,
                dateEcheance,
                verifie,
                ordre
        );
    }
}