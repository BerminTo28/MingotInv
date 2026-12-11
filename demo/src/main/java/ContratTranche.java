import java.time.LocalDate;
import java.util.Objects;

public class ContratTranche {

        private int numero;
        private double pourcentage;
        private long montant;
        private long montantPaye;
        private LocalDate dateDecaissement;
        private String description;
        private String reference;

        private boolean validee;

        private LocalDate dateEcheance;

        public ContratTranche() {
            this(0, 0.0, "", "", false, null);
        }

        public ContratTranche(
                int numero,
                double pourcentage,
                String description,
                String reference) {

            this(numero, pourcentage, description,
                    reference, false, null);
        }

        public ContratTranche(
                int numero,
                double pourcentage,
                String description,
                String reference,
                boolean validee) {

            this(numero, pourcentage, description,
                    reference, validee, null);
        }

        public ContratTranche(
                int numero,
                double pourcentage,
                String description,
                String reference,
                boolean validee,
                LocalDate dateEcheance) {

            setNumero(numero);
            setPourcentage(pourcentage);

            this.description = description != null ? description : "";
            this.reference = reference != null ? reference : "";

            this.validee = validee;
            this.dateEcheance = dateEcheance;
            this.montant = 0;
            this.montantPaye = 0;
        }

        public int getNumero() {
            return numero;
        }

        public void setNumero(int numero) {
            if (numero < 0) {
                throw new IllegalArgumentException(
                        "Le numéro de tranche doit être positif."
                );
            }
            this.numero = numero;
        }

        public LocalDate getDateDecaissement() {
            return dateDecaissement;
        }

        public void setDateDecaissement(LocalDate dateDecaissement) {
            this.dateDecaissement = dateDecaissement;
        }

        public double getPourcentage() {
            return pourcentage;
        }

        public void setPourcentage(double pourcentage) {
            if (!Double.isFinite(pourcentage)
                    || pourcentage < 0
                    || pourcentage > 100) {
                throw new IllegalArgumentException(
                        "Le pourcentage doit être compris entre 0 et 100."
                );
            }
            this.pourcentage = pourcentage;
        }

        public long getMontant() {
            return montant;
        }

        public void setMontant(long montant) {
            if (montant < 0) {
                throw new IllegalArgumentException(
                        "Le montant ne peut pas être négatif."
                );
            }
            this.montant = montant;
            if (this.validee && this.montantPaye == 0 && montant > 0) {
                this.montantPaye = montant;
            }
        }

        public long getMontantPaye() {
            return montantPaye;
        }

        public void setMontantPaye(long montantPaye) {
            if (montantPaye < 0) {
                throw new IllegalArgumentException(
                        "Le montant payé ne peut pas être négatif."
                );
            }
            if (this.montant > 0 && montantPaye > this.montant) {
                throw new IllegalArgumentException(
                        "Le montant payé (" + montantPaye
                                + ") ne peut pas dépasser le montant de la tranche ("
                                + this.montant + ")."
                );
            }
            this.montantPaye = montantPaye;
            if (this.montant > 0) {
                this.validee = (this.montantPaye >= this.montant);
            }
        }

        /** Solde restant à décaisser sur cette tranche. */
        public long getMontantRestant() {
            return Math.max(0L, montant - montantPaye);
        }

        /** Pourcentage d'avancement du paiement de cette tranche (0 à 100). */
        public double getPourcentagePaye() {
            if (montant <= 0) {
                return validee ? 100.0 : 0.0;
            }
            return Math.min(100.0, (montantPaye * 100.0) / montant);
        }

        /** Ajoute un versement partiel ou soldant à la tranche. */
        public void enregistrerPaiement(long versement, LocalDate dateVersement) {
            if (versement <= 0) {
                throw new IllegalArgumentException(
                        "Le versement doit être strictement positif."
                );
            }
            setMontantPaye(this.montantPaye + versement);
            if (dateVersement != null) {
                this.dateDecaissement = dateVersement;
            }
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description != null ? description : "";
        }

        public String getReference() {
            return reference;
        }

        public void setReference(String reference) {
            this.reference = reference != null ? reference : "";
        }

        public boolean isValidee() {
            return validee;
        }

        public void setValidee(boolean validee) {
            this.validee = validee;
            if (validee && this.montant > 0) {
                this.montantPaye = this.montant;
            }
        }

        public LocalDate getDateEcheance() {
            return dateEcheance;
        }

        public void setDateEcheance(LocalDate dateEcheance) {
            this.dateEcheance = dateEcheance;
        }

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
            if (this.validee && this.montantPaye == 0) {
                this.montantPaye = val;
            } else if (this.montantPaye > val) {
                this.montantPaye = val;
            }

            return val;
        }

        public boolean estEnRetard() {
            return !estPayee()
                    && dateEcheance != null
                    && dateEcheance.isBefore(LocalDate.now());
        }

        public boolean estEchueAujourdhui() {
            return !estPayee()
                    && dateEcheance != null
                    && dateEcheance.equals(LocalDate.now());
        }

        public boolean estPartiellementPayee() {
            return montantPaye > 0 && montantPaye < montant;
        }

        public boolean estPayee() {
            return validee || (montant > 0 && montantPaye >= montant);
        }

        @Override
        public String toString() {
            return "Tranche{" +
                    "numero=" + numero +
                    ", pourcentage=" + pourcentage +
                    ", montant=" + montant +
                    ", montantPaye=" + montantPaye +
                    ", description='" + description + '\'' +
                    ", reference='" + reference + '\'' +
                    ", validee=" + validee +
                    ", dateEcheance=" + dateEcheance +
                    '}';
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ContratTranche tranche = (ContratTranche) o;
            return numero == tranche.numero
                    && Double.compare(tranche.pourcentage, pourcentage) == 0
                    && montant == tranche.montant
                    && montantPaye == tranche.montantPaye
                    && validee == tranche.validee
                    && Objects.equals(description, tranche.description)
                    && Objects.equals(reference, tranche.reference)
                    && Objects.equals(dateEcheance, tranche.dateEcheance);
        }

        @Override
        public int hashCode() {
            return Objects.hash(
                    numero,
                    pourcentage,
                    montant,
                    montantPaye,
                    description,
                    reference,
                    validee,
                    dateEcheance
            );
        }
    }