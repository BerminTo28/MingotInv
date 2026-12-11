import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HandlerContratApi {

    private static final Logger LOGGER = Logger.getLogger(HandlerContratApi.class.getName());
    private static final Object VERROU_ECRITURE = new Object();

    public record Resultat(boolean succes, String message) {
        public static Resultat ok(String message) { return new Resultat(true, message); }
        public static Resultat echec(String message) { return new Resultat(false, message); }
    }

    private final ContratManager contratManager;

    public HandlerContratApi() {
        this(new ContratManager());
    }

    public HandlerContratApi(ContratManager contratManager) {
        this.contratManager = Objects.requireNonNull(contratManager);
    }

    public Resultat creer(Contrat contrat, List<Object[]> supports, String utilisateur) throws HandlerContratMethodes.DonneesInvalidesException {
        if (contrat == null) {
            LOGGER.warning("Échec création contrat : objet Contrat null par=" + utilisateur);
            return Resultat.echec("Données du contrat manquantes.");
        }

        String ref = contrat.getReferenceContrat();
        String contexteLog = decrireContexte(contrat, supports, utilisateur);

        try {
            synchronized (VERROU_ECRITURE) {
                if (existe(ref)) {
                    LOGGER.warning("Échec création contrat (référence déjà existante) | " + contexteLog);
                    return Resultat.echec("Cette référence de contrat est déjà utilisée.");
                }

                String diagnosticPrealable = diagnostiquerContrat(contrat);
                if (diagnosticPrealable != null) {
                    LOGGER.warning("Échec pré-validation création contrat : " + diagnosticPrealable + " | " + contexteLog);
                    return Resultat.echec(diagnosticPrealable);
                }

                boolean ok = contratManager.enregistrerContrat(contrat, supports);

                if (!ok) {
                    LOGGER.severe("Échec insertion en base de données (contratManager.enregistrerContrat a retourné false) | "
                            + contexteLog
                            + " | Vérifier les logs SQL de ContratData/ContratManager (contrainte FK sur ministere/projetId, longueur de colonne ou transaction).");
                    return Resultat.echec("Échec de l'ajout du contrat en base de données.");
                }

                LOGGER.info("Contrat créé avec succès | " + contexteLog);
                return Resultat.ok("Contrat ajouté.");
            }
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Échec création contrat (données invalides) : " + e.getMessage() + " | " + contexteLog, e);
            return Resultat.echec(e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Exception technique lors de la création du contrat | " + contexteLog, e);
            return Resultat.echec("Erreur interne lors de l'ajout du contrat : " + e.getMessage());
        }
    }

   public Resultat modifier(String referenceOriginale, Contrat nouveau,
                         List<Object[]> supports, String utilisateur) throws HandlerContratMethodes.DonneesInvalidesException {
    if (nouveau == null) {
        LOGGER.warning("Échec modification contrat : objet Contrat null ref="
                + HandlerContratMethodes.pourLog(referenceOriginale) + " par=" + utilisateur);
        return Resultat.echec("Données du contrat manquantes.");
    }

    String contexteLog = decrireContexte(nouveau, supports, utilisateur);

    try {
        synchronized (VERROU_ECRITURE) {

            ContratManager.ContratAvecSupports existant =
                    contratManager.trouverAvecSupports(referenceOriginale);

            if (existant == null || existant.getContrat() == null) {
                LOGGER.warning("Échec modification contrat (introuvable en BD) refOrig="
                        + HandlerContratMethodes.pourLog(referenceOriginale) + " | " + contexteLog);
                return Resultat.echec("Contrat introuvable.");
            }

            nouveau.setReferenceContrat(referenceOriginale);
            reporterTaux(existant.getContrat(), nouveau);
            reporterTranches(existant.getContrat(), nouveau);

            String diagnosticPrealable = diagnostiquerContrat(nouveau);
            if (diagnosticPrealable != null) {
                LOGGER.warning("Échec pré-validation modification contrat : " + diagnosticPrealable + " | " + contexteLog);
                return Resultat.echec(diagnosticPrealable);
            }

            boolean ok = contratManager.enregistrerContrat(nouveau, supports);
            if (!ok) {
                LOGGER.severe("Échec mise à jour en base de données (contratManager.enregistrerContrat a retourné false) | "
                        + contexteLog
                        + " | Vérifier les logs SQL de ContratData/ContratManager.");
                return Resultat.echec("Échec de la mise à jour du contrat en base de données.");
            }

            LOGGER.info("Contrat modifié avec succès | " + contexteLog);
            return Resultat.ok("Contrat modifié.");
        }
    } catch (IllegalArgumentException e) {
        LOGGER.log(Level.WARNING, "Échec modification contrat (données invalides) : " + e.getMessage() + " | " + contexteLog, e);
        return Resultat.echec(e.getMessage());
    } catch (Exception e) {
        LOGGER.log(Level.SEVERE, "Exception technique lors de la modification du contrat | " + contexteLog, e);
        return Resultat.echec("Erreur interne lors de la mise à jour du contrat : " + e.getMessage());
    }
}
   
    private String diagnostiquerContrat(Contrat c) {
        if (c.getReferenceContrat() == null || c.getReferenceContrat().isBlank()) {
            return "Référence du contrat vide.";
        }
        if (c.getMinistere() == null || !Constantes.isValidMinistereCode(c.getMinistere())) {
            return "Code ministère invalide ou manquant (" + c.getMinistere() + ").";
        }
        if (c.getExerciceBudgetaire() == null || c.getExerciceBudgetaire().isBlank()) {
            return "Exercice budgétaire manquant.";
        }
        if (c.getEntreprise() == null || c.getEntreprise().isBlank()) {
            return "Bénéficiaire (entreprise) manquant.";
        }
        if (c.getObjet() == null || c.getObjet().isBlank()) {
            return "Objet du contrat manquant.";
        }
        if (c.getCoutTotal() < 0) {
            return "Coût total négatif (" + c.getCoutTotal() + ").";
        }
        return null;
    }

    private String decrireContexte(Contrat c, List<Object[]> supports, String utilisateur) {
        int nbTranches = (c.getTranches() != null) ? c.getTranches().size() : 0;
        int nbSupports = (supports != null) ? supports.size() : 0;
        return "ref=" + HandlerContratMethodes.pourLog(c.getReferenceContrat())
                + ", par=" + HandlerContratMethodes.pourLog(utilisateur)
                + ", ministere=" + HandlerContratMethodes.pourLog(c.getMinistere())
                + ", entiteId=" + HandlerContratMethodes.pourLog(c.getEntiteId())
                + ", projetId=" + HandlerContratMethodes.pourLog(c.getProjetId())
                + ", exercice=" + HandlerContratMethodes.pourLog(c.getExerciceBudgetaire())
                + ", type=" + HandlerContratMethodes.pourLog(c.getTypeContrat())
                + ", statut=" + HandlerContratMethodes.pourLog(c.getStatut())
                + ", coutTotal=" + c.getCoutTotal()
                + ", autorisationExercice=" + c.getAutorisationExercice()
                + ", decaissementAnterieur=" + c.getDecaissementAnterieur()
                + ", tranches=" + nbTranches
                + ", supports=" + nbSupports;
    }

    private void reporterTaux(Contrat existant, Contrat nouveau) {
        List<ContratTauxEcheance> anciens = existant.getTauxEcheances();
        if (anciens == null || anciens.isEmpty()) {
            return;
        }

        for (ContratTauxEcheance n : nouveau.getTauxEcheances()) {
            ContratTauxEcheance a = existant.getTauxParCode(n.getCode());
            if (a != null) {
                n.setVerifie(a.isVerifie());
            }
        }

        int ordre = nouveau.getTauxEcheances().size();

        for (ContratTauxEcheance a : anciens) {
            if (a == null || a.getCode() == null || a.getCode().isEmpty()) {
                continue;
            }
            boolean gere = HandlerContratMethodes.CODES_TAUX_GERES.stream()
                    .anyMatch(code -> code.equalsIgnoreCase(a.getCode()));

            if (!gere && nouveau.getTauxParCode(a.getCode()) == null) {
                a.setOrdre(++ordre);
                a.calculerMontant(nouveau.getCoutTotal());
                nouveau.getTauxEcheances().add(a);
            }
        }
    }

   public Resultat supprimer(String reference, String utilisateur) {
    try {
        synchronized (VERROU_ECRITURE) {
            if (!existe(reference)) {
                LOGGER.warning("Échec suppression contrat (introuvable) ref="
                        + HandlerContratMethodes.pourLog(reference) + " par=" + utilisateur);
                return Resultat.echec("Contrat introuvable.");
            }

            boolean supprime = contratManager.supprimerContrat(reference);
            if (!supprime || existe(reference)) {
                LOGGER.severe("Échec suppression contrat en base de données ref="
                        + HandlerContratMethodes.pourLog(reference) + " par=" + utilisateur);
                return Resultat.echec("La suppression du contrat a échoué.");
            }

            LOGGER.info("Contrat supprimé ref=" + HandlerContratMethodes.pourLog(reference)
                    + " par=" + utilisateur);
            return Resultat.ok("Contrat supprimé.");
        }
    } catch (Exception e) {
        LOGGER.log(Level.SEVERE,
                "Erreur suppression contrat ref=" + HandlerContratMethodes.pourLog(reference) + " par=" + utilisateur, e);
        return Resultat.echec("Erreur interne lors de la suppression du contrat : " + e.getMessage());
    }
}

    private boolean existe(String reference) {
        ContratManager.ContratAvecSupports r = contratManager.trouverAvecSupports(reference);
        return r != null && r.getContrat() != null;
    }

    public String contratEnJson(String reference) {
        try {
            ContratManager.ContratAvecSupports r = contratManager.trouverAvecSupports(reference);
            if (r == null || r.getContrat() == null) {
                return null;
            }

            Contrat c = r.getContrat();

            StringJoiner tranches = new StringJoiner(",", "[", "]");
            for (ContratTranche t : c.getTranches()) {
                tranches.add(new Json()
                        .num("numero", t.getNumero())
                        .dec("pourcentage", t.getPourcentage())
                        .num("montant", t.getMontant())
                        .num("montantPaye", t.getMontantPaye())
                        .num("montantRestant", t.getMontantRestant())
                        .bool("partiellementPayee", t.estPartiellementPayee())
                        .str("description", t.getDescription())
                        .str("reference", t.getReference())
                        .str("dateEcheance", dateTxt(t.getDateEcheance()))
                        .str("dateDecaissement", dateTxt(t.getDateDecaissement()))
                        .bool("validee", t.isValidee())
                        .str("statut", statutTranche(t))
                        .build());
            }

            StringJoiner taux = new StringJoiner(",", "[", "]");
            for (ContratTauxEcheance t : c.getTauxEcheances()) {
                taux.add(new Json()
                        .str("code", t.getCode())
                        .str("libelle", t.getLibelle())
                        .dec("pourcentage", t.getPourcentage())
                        .num("montant", t.getMontant())
                        .str("dateEcheance", dateTxt(t.getDateEcheance()))
                        .bool("verifie", t.isVerifie())
                        .num("ordre", t.getOrdre())
                        .build());
            }

            StringJoiner supports = new StringJoiner(",", "[", "]");
            if (r.getSupports() != null) {
                for (SupportObligatoireData.SupportObligatoire s : r.getSupports()) {
                    supports.add(new Json()
                            .str("nom", s.getNomSupport())
                            .bool("verifie", s.isVerifie())
                            .build());
                }
            }

            long solde = c.getCoutTotal() - c.getAutorisationExercice() - c.getDecaissementAnterieur();

            return new Json()
                    .str("referenceContrat", c.getReferenceContrat())
                    .str("exerciceBudgetaire", c.getExerciceBudgetaire())
                    .str("ministere", c.getMinistere())
                    .str("typeContrat", c.getTypeContrat())
                    .str("entreprise", c.getEntreprise())
                    .str("objet", c.getObjet())
                    .str("projetId", c.getProjetId())
                    .str("statut", c.getStatut())
                    .bool("valide", c.isValide())
                    .str("explications", c.getExplications())
                    .str("dateEntreeEnVigueur", c.getDateEntreeEnVigueur())
                    .str("dateFinPrevue", c.getDateFinPrevue())
                    .num("dureeMois", c.getDureeMois())
                    .str("dateDecaissement", c.getDateDecaissement())
                    .num("coutTotal", c.getCoutTotal())
                    .num("montantBrut", c.getMontantBrut())
                    .num("montantNet", c.getMontantNet())
                    .num("montantAcompte", c.getMontantAcompte())
                    .num("decaissementAnterieur", c.getDecaissementAnterieur())
                    .num("autorisationExercice", c.getAutorisationExercice())
                    .num("solde", solde)
                    .dec("etatExecution", c.getEtatExecution())
                    .dec("tranchePourcent", c.getTranchePourcent())
                    .dec("tauxAcompte", c.getTauxAcompte())
                    .dec("tauxGarantie", c.getTauxGarantie())
                    .dec("tauxBonneExecution", c.getTauxBonneExecution())
                    .num("nombreVersements", c.getNombreVersements())
                    .brut("tranches", tranches.toString())
                    .brut("tauxEcheances", taux.toString())
                    .brut("supports", supports.toString())
                    .build();

        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur lecture JSON contrat ref=" + HandlerContratMethodes.pourLog(reference), e);
            return null;
        }
    }

   private void reporterTranches(Contrat existant, Contrat nouveau) {
    if (existant == null || nouveau == null) {
        return;
    }
    List<ContratTranche> anciennes = existant.getTranches();
    List<ContratTranche> nouvelles = nouveau.getTranches();
    if (anciennes == null || anciennes.isEmpty() || nouvelles == null || nouvelles.isEmpty()) {
        return;
    }

    for (ContratTranche n : nouvelles) {
        if (n == null) continue;
        for (ContratTranche a : anciennes) {
            if (a != null && a.getNumero() == n.getNumero()) {
                if (n.getMontantPaye() == 0 && a.getMontantPaye() > 0) {
                    long plafond = n.getMontant() > 0 ? Math.min(a.getMontantPaye(), n.getMontant()) : a.getMontantPaye();
                    n.setMontantPaye(plafond);
                }
                if (n.getDateDecaissement() == null && a.getDateDecaissement() != null) {
                    n.setDateDecaissement(a.getDateDecaissement());
                }
                boolean montantEgal = n.getMontant() > 0 && n.getMontantPaye() == n.getMontant();
                n.setValidee(montantEgal);
                break;
            }
        }
    }
}
public Resultat payerTranche(String referenceContrat, int numeroTranche,
                                 long montantVersement, LocalDate dateVersement,
                                 String utilisateur) {
        try {
            synchronized (VERROU_ECRITURE) {
                if (!existe(referenceContrat)) {
                    LOGGER.warning("Échec paiement tranche (contrat introuvable) ref="
                            + HandlerContratMethodes.pourLog(referenceContrat) + " par=" + utilisateur);
                    return Resultat.echec("Contrat introuvable.");
                }

                boolean ok = contratManager.enregistrerPaiementTranche(
                        referenceContrat, numeroTranche, montantVersement, dateVersement);
                if (!ok) {
                    return Resultat.echec("Impossible d'enregistrer le paiement de la tranche.");
                }

                LOGGER.info("Paiement tranche enregistré ref="
                        + HandlerContratMethodes.pourLog(referenceContrat)
                        + ", tranche=" + numeroTranche
                        + ", montant=" + montantVersement
                        + " par=" + utilisateur);
                return Resultat.ok("Paiement de la tranche enregistré.");
            }
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Paiement tranche invalide ref="
                    + HandlerContratMethodes.pourLog(referenceContrat) + " : " + e.getMessage(), e);
            return Resultat.echec(e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erreur paiement tranche ref="
                    + HandlerContratMethodes.pourLog(referenceContrat), e);
            return Resultat.echec("Erreur interne lors de l'enregistrement du paiement.");
        }
    }
    private static String statutTranche(ContratTranche t) {
        if (t.estPayee()) {
            return "Payée";
        }
        if (t.estPartiellementPayee()) {
            return "Partiellement payée";
        }
        if (t.getDateEcheance() != null && LocalDate.now().isAfter(t.getDateEcheance())) {
            return "En retard";
        }
        return "En attente";
    }

    private static String dateTxt(LocalDate d) {
        return d == null ? null : d.toString();
    }

    private static final class Json {

        private final StringBuilder sb = new StringBuilder("{");
        private boolean premier = true;

        private Json cle(String k) {
            if (!premier) sb.append(',');
            premier = false;
            sb.append('"').append(k).append("\":");
            return this;
        }

        Json str(String k, String v) {
            cle(k);
            if (v == null) sb.append("null");
            else sb.append('"').append(HandlerContratMethodes.echapperJson(v)).append('"');
            return this;
        }

        Json num(String k, long v) { cle(k); sb.append(v); return this; }

        Json dec(String k, double v) {
            cle(k);
            sb.append(Double.isFinite(v) ? Double.toString(v) : "0");
            return this;
        }

        Json bool(String k, boolean v) { cle(k); sb.append(v); return this; }

        Json brut(String k, String json) { cle(k); sb.append(json); return this; }

        String build() { return sb.append('}').toString(); }
    }
}