import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class Contrat {


    private String exerciceBudgetaire;
    private String referenceContrat;
    private String entreprise;
    private String objet;
    private int dureeMois;
    private String ministereId;
    private String dateEntreeEnVigueur;
    private String dateFinPrevue;
    private String dateDecaissement;

    private String statut;
    private String projetId;
    private String entiteId;
    private String typeContrat;


    private long coutTotal;
    private long montantBrut;
    private long montantNet;
    private long montantAcompte;
    private long decaissementAnterieur;
    private long autorisationExercice;



    private double etatExecution;
    private double tranchePourcent;
    private double tauxAcompte;
    private double tauxGarantie;
    private double tauxBonneExecution;


    private int nombreVersements;
    private String explications;
    private boolean valide;


    private List<ContratTranche> tranches;

 
    private List<ContratTauxEcheance> tauxEcheances;



    public Contrat() {
        this.tranches = new ArrayList<>();
        this.tauxEcheances = new ArrayList<>();
    }

    public Contrat(String referenceContrat,
                   String entreprise,
                   String objet) {

        this();

        this.referenceContrat = referenceContrat;
        this.entreprise = entreprise;
        this.objet = objet;
    }



    public String getExerciceBudgetaire() {
        return exerciceBudgetaire;
    }

    public void setExerciceBudgetaire(String exerciceBudgetaire) {
        this.exerciceBudgetaire = exerciceBudgetaire;
    }

    public String getReferenceContrat() {
        return referenceContrat;
    }

    public void setReferenceContrat(String referenceContrat) {
        this.referenceContrat = referenceContrat;
    }

    public String getMinistere() {
        return ministereId;
    }

    public void setMinistere(String ministere) {
        this.ministereId = ministere;
    }

    public String getEntreprise() {
        return entreprise;
    }

    public void setEntreprise(String entreprise) {
        this.entreprise = entreprise;
    }

    public String getObjet() {
        return objet;
    }

    public void setObjet(String objet) {
        this.objet = objet;
    }

    public int getDureeMois() {
        return dureeMois;
    }

    public void setDureeMois(int dureeMois) {
        this.dureeMois = dureeMois;
    }

    public String getDateEntreeEnVigueur() {
        return dateEntreeEnVigueur;
    }

    public void setDateEntreeEnVigueur(String dateEntreeEnVigueur) {
        this.dateEntreeEnVigueur = dateEntreeEnVigueur;
    }

    public String getDateFinPrevue() {
        return dateFinPrevue;
    }

    public void setDateFinPrevue(String dateFinPrevue) {
        this.dateFinPrevue = dateFinPrevue;
    }

    public String getDateDecaissement() {
        return dateDecaissement;
    }

    public void setDateDecaissement(String dateDecaissement) {
        this.dateDecaissement = dateDecaissement;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public String getProjetId() {
        return projetId;
    }

    public void setProjetId(String projetId) {
        this.projetId = projetId;
    }

    public String getEntite() {
        return entiteId;
    }

    public String getEntiteId() {
        return entiteId;
    }

    public void setEntiteId(String entiteId) {
        this.entiteId = entiteId;
    }

    public String getTypeContrat() {
        return typeContrat;
    }

    public void setTypeContrat(String typeContrat) {
        this.typeContrat = typeContrat;
    }



    public long getCoutTotal() {
        return coutTotal;
    }

    public void setCoutTotal(long coutTotal) {
        this.coutTotal = coutTotal;
    }

    public void setCoutTotal(double coutTotal) {
        this.coutTotal = Math.round(coutTotal);
    }

    public long getMontantBrut() {
        return montantBrut;
    }

    public void setMontantBrut(long montantBrut) {
        this.montantBrut = montantBrut;
    }

    public void setMontantBrut(double montantBrut) {
        this.montantBrut = Math.round(montantBrut);
    }

    public long getMontantNet() {
        return montantNet;
    }

    public void setMontantNet(long montantNet) {
        this.montantNet = montantNet;
    }

    public void setMontantNet(double montantNet) {
        this.montantNet = Math.round(montantNet);
    }

    public long getMontantAcompte() {
        return montantAcompte;
    }

    public void setMontantAcompte(long montantAcompte) {
        this.montantAcompte = montantAcompte;
    }

    public void setMontantAcompte(double montantAcompte) {
        this.montantAcompte = Math.round(montantAcompte);
    }

    public long getDecaissementAnterieur() {
        return decaissementAnterieur;
    }

    public void setDecaissementAnterieur(long decaissementAnterieur) {
        this.decaissementAnterieur = decaissementAnterieur;
    }

    public void setDecaissementAnterieur(double montant) {
        this.decaissementAnterieur = Math.round(montant);
    }

    public long getAutorisationExercice() {
        return autorisationExercice;
    }

    public void setAutorisationExercice(long autorisationExercice) {
        this.autorisationExercice = autorisationExercice;
    }

    public void setAutorisationExercice(double montant) {
        this.autorisationExercice = Math.round(montant);
    }


    public double getEtatExecution() {
        return etatExecution;
    }

    public void setEtatExecution(double etatExecution) {
        this.etatExecution = etatExecution;
    }

    public double getTranchePourcent() {
        return tranchePourcent;
    }

    public void setTranchePourcent(double tranchePourcent) {
        this.tranchePourcent = tranchePourcent;
    }

    public double getTauxAcompte() {
        return tauxAcompte;
    }

    public void setTauxAcompte(double tauxAcompte) {
        this.tauxAcompte = tauxAcompte;
    }

    public double getTauxGarantie() {
        return tauxGarantie;
    }

    public void setTauxGarantie(double tauxGarantie) {
        this.tauxGarantie = tauxGarantie;
    }

    public double getTauxBonneExecution() {
        return tauxBonneExecution;
    }

    public void setTauxBonneExecution(double tauxBonneExecution) {
        this.tauxBonneExecution = tauxBonneExecution;
    }



    public int getNombreVersements() {
        return nombreVersements;
    }

    public void setNombreVersements(int nombreVersements) {
        this.nombreVersements = nombreVersements;
    }

    public String getExplications() {
        return explications;
    }

    public void setExplications(String explications) {
        this.explications = explications;
    }

    public boolean isValide() {
        return valide;
    }

    public void setValide(boolean valide) {
        this.valide = valide;
    }


    public List<ContratTranche> getTranches() {
        return tranches;
    }

    public void setTranches(List<ContratTranche> tranches) {
        this.tranches = tranches != null
                ? new ArrayList<>(tranches)
                : new ArrayList<>();
    }

    public List<Double> getTauxTranches() {

        List<Double> list = new ArrayList<>();

        for (ContratTranche t : tranches) {
            list.add(t.getPourcentage());
        }

        return list;
    }

    public void setTauxTranches(List<Double> tauxTranches) {

        this.tranches.clear();

        if (tauxTranches != null) {

            for (int i = 0; i < tauxTranches.size(); i++) {

                this.tranches.add(
                        new ContratTranche(i + 1, tauxTranches.get(i), "", "")
                );
            }
        }
    }

    public List<String> getDescriptionsTranches() {

        List<String> list = new ArrayList<>();

        for (ContratTranche t : tranches) {
            list.add(t.getDescription());
        }

        return list;
    }

    public void setDescriptionsTranches(List<String> descriptions) {

        if (descriptions == null) return;

        for (int i = 0;
             i < Math.min(descriptions.size(), tranches.size());
             i++) {

            tranches.get(i).setDescription(descriptions.get(i));
        }
    }

    public List<String> getReferencesTranches() {

        List<String> list = new ArrayList<>();

        for (ContratTranche t : tranches) {
            list.add(t.getReference());
        }

        return list;
    }

    public void setReferencesTranches(List<String> references) {

        if (references == null) return;

        for (int i = 0;
             i < Math.min(references.size(), tranches.size());
             i++) {

            tranches.get(i).setReference(references.get(i));
        }
    }

    public List<LocalDate> getDatesEcheanceTranches() {

        List<LocalDate> dates = new ArrayList<>();

        for (ContratTranche t : tranches) {
            dates.add(t.getDateEcheance());
        }

        return dates;
    }

    public void setDatesEcheanceTranches(List<LocalDate> dates) {

        if (dates == null) return;

        for (int i = 0;
             i < Math.min(dates.size(), tranches.size());
             i++) {

            tranches.get(i).setDateEcheance(dates.get(i));
        }
    }

    public void ajouterTranche(
            int numero,
            double pourcentage,
            String description,
            String reference) {

        ajouterTranche(numero, pourcentage, description,
                reference, false, null);
    }

    public void ajouterTranche(
            int numero,
            double pourcentage,
            String description) {

        ajouterTranche(numero, pourcentage, description, "");
    }

    public void ajouterTranche(
            int numero,
            double pourcentage,
            String description,
            String reference,
            boolean validee) {

        ajouterTranche(numero, pourcentage, description,
                reference, validee, null);
    }

    public void ajouterTranche(
            int numero,
            double pourcentage,
            String description,
            String reference,
            boolean validee,
            LocalDate dateEcheance) {

        if (pourcentage < 0 || pourcentage > 100) {
            throw new IllegalArgumentException(
                    "Le pourcentage doit être compris entre 0 et 100."
            );
        }

        tranches.add(
                new ContratTranche(numero, pourcentage, description,
                        reference, validee, dateEcheance)
        );
    }

    public boolean supprimerTranche(int numero) {

        return tranches.removeIf(
                t -> t.getNumero() == numero
        );
    }

    public void calculerMontantsParTranche() {

        if (coutTotal <= 0) {
            throw new IllegalStateException(
                    "Le coût total du contrat doit être défini et positif."
            );
        }

        double somme = tranches.stream()
                .mapToDouble(ContratTranche::getPourcentage)
                .sum();

        if (Math.abs(somme - 100.0) > 0.01) {

            throw new IllegalStateException(
                    "La somme des pourcentages doit être égale à 100 %. " +
                            "Valeur actuelle : " + somme + " %."
            );
        }

        for (ContratTranche t : tranches) {
            t.calculerMontant(coutTotal);
        }
    }

    public long getMontantTotalTranches() {

        return tranches.stream()
                .mapToLong(ContratTranche::getMontant)
                .sum();
    }

    public List<ContratTranche> getTranchesEnRetard() {

        LocalDate aujourdHui = LocalDate.now();

        List<ContratTranche> retard = new ArrayList<>();

        for (ContratTranche t : tranches) {

            if (!t.isValidee()
                    && t.getDateEcheance() != null
                    && t.getDateEcheance().isBefore(aujourdHui)) {

                retard.add(t);
            }
        }

        return retard;
    }

    public List<ContratTranche> getTranchesAvenir(int nombreJours) {

        if (nombreJours < 0) {
            throw new IllegalArgumentException(
                    "Le nombre de jours ne peut pas être négatif."
            );
        }

        LocalDate aujourdHui = LocalDate.now();
        LocalDate limite = aujourdHui.plusDays(nombreJours);

        List<ContratTranche> resultats = new ArrayList<>();

        for (ContratTranche t : tranches) {

            if (!t.isValidee()
                    && t.getDateEcheance() != null
                    && !t.getDateEcheance().isBefore(aujourdHui)
                    && !t.getDateEcheance().isAfter(limite)) {

                resultats.add(t);
            }
        }

        return resultats;
    }


    public List<ContratTauxEcheance> getTauxEcheances() {
        return tauxEcheances;
    }

    public void setTauxEcheances(List<ContratTauxEcheance> tauxEcheances) {
        this.tauxEcheances = tauxEcheances != null
                ? new ArrayList<>(tauxEcheances)
                : new ArrayList<>();
    }

    public void ajouterTaux(
            String code,
            String libelle,
            double pourcentage,
            long montant,
            LocalDate dateEcheance,
            boolean verifie) {

        int ordre = tauxEcheances.size() + 1;

        tauxEcheances.add(new ContratTauxEcheance(
                code, libelle, pourcentage, montant,
                dateEcheance, verifie, ordre
        ));
    }

    public void ajouterTaux(ContratTauxEcheance taux) {

        if (taux == null) return;

        if (taux.getOrdre() <= 0) {
            taux.setOrdre(tauxEcheances.size() + 1);
        }

        tauxEcheances.add(taux);
    }

    public boolean supprimerTaux(String code) {

        return tauxEcheances.removeIf(
                t -> t.getCode() != null
                        && t.getCode().equalsIgnoreCase(code)
        );
    }

    public ContratTauxEcheance getTauxParCode(String code) {

        if (code == null) return null;

        for (ContratTauxEcheance t : tauxEcheances) {

            if (t.getCode() != null
                    && t.getCode().equalsIgnoreCase(code)) {

                return t;
            }
        }

        return null;
    }
public long getMontantTotalPayeTranches() {
        return tranches.stream()
                .mapToLong(ContratTranche::getMontantPaye)
                .sum();
    }

    public long getMontantRestantTranches() {
        return tranches.stream()
                .mapToLong(ContratTranche::getMontantRestant)
                .sum();
    }

    public List<ContratTranche> getTranchesPartiellementPayees() {
        List<ContratTranche> partielles = new ArrayList<>();
        for (ContratTranche t : tranches) {
            if (t.estPartiellementPayee()) {
                partielles.add(t);
            }
        }
        return partielles;
    }

    public void calculerMontantsParTaux() {

        if (coutTotal <= 0) {
            throw new IllegalStateException(
                    "Le coût total du contrat doit être défini et positif."
            );
        }

        for (ContratTauxEcheance t : tauxEcheances) {
            t.calculerMontant(coutTotal);
        }
    }

    public double getPourcentageTotalTaux() {

        return tauxEcheances.stream()
                .mapToDouble(ContratTauxEcheance::getPourcentage)
                .sum();
    }

    public long getMontantTotalTaux() {

        return tauxEcheances.stream()
                .mapToLong(ContratTauxEcheance::getMontant)
                .sum();
    }

    public List<ContratTauxEcheance> getTauxEnRetard() {

        LocalDate aujourdHui = LocalDate.now();
        List<ContratTauxEcheance> retard = new ArrayList<>();

        for (ContratTauxEcheance t : tauxEcheances) {

            if (!t.isVerifie()
                    && t.getDateEcheance() != null
                    && t.getDateEcheance().isBefore(aujourdHui)) {

                retard.add(t);
            }
        }

        return retard;
    }

    public List<ContratTauxEcheance> getTauxAvenir(int nombreJours) {

        if (nombreJours < 0) {
            throw new IllegalArgumentException(
                    "Le nombre de jours ne peut pas être négatif."
            );
        }

        LocalDate aujourdHui = LocalDate.now();
        LocalDate limite = aujourdHui.plusDays(nombreJours);

        List<ContratTauxEcheance> resultats = new ArrayList<>();

        for (ContratTauxEcheance t : tauxEcheances) {

            if (!t.isVerifie()
                    && t.getDateEcheance() != null
                    && !t.getDateEcheance().isBefore(aujourdHui)
                    && !t.getDateEcheance().isAfter(limite)) {

                resultats.add(t);
            }
        }

        return resultats;
    }

  
  
}