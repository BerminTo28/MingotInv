import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ContratManager {

    private static final Logger LOGGER = Logger.getLogger(ContratManager.class.getName());

    public static final String[] SUPPORTS_STATIQUES = {
        "Avis de la CNMP",
        "Avis de la CSC/CA",
        "Caution d'avance de démarrage",
        "Garantie de bonne exécution"
    };

    private final ContratData contratDao;
    private final SupportObligatoireData supportDao;

    public ContratManager() {
        this.contratDao = new ContratData();
        this.supportDao = new SupportObligatoireData();
    }

    public ContratManager(ContratData contratDao, SupportObligatoireData supportDao) {
        this.contratDao = contratDao;
        this.supportDao = supportDao;
    }


    private String ministereAutorise(Contrat contrat) {
        String code = contrat.getMinistere();
        if (code == null || code.isBlank()) {
            String projetId = contrat.getProjetId();
            if (projetId != null && projetId.trim().length() >= 4) {
                code = projetId.trim().substring(0, 4);
            }
        }
        if (code == null) return null;
        code = code.trim();
        return Constantes.isValidMinistereCode(code) ? code : null;
    }

    public boolean enregistrerContrat(Contrat contrat, List<Object[]> supportsList) {
        if (contrat == null || contrat.getReferenceContrat() == null
                || contrat.getReferenceContrat().isEmpty()) {
            LOGGER.warning("enregistrerContrat refusé : contrat ou référence vide.");
            return false;
        }

        String ministere = ministereAutorise(contrat);
        if (ministere == null) {
            throw new IllegalArgumentException(
                "Code ministère invalide : les 4 premiers chiffres du code projet "
                + "doivent correspondre à un ministère de la liste officielle.");
        }
        contrat.setMinistere(ministere);
        contrat.setEntiteId(ministere);

        String ref = contrat.getReferenceContrat();
        Contrat existant = contratDao.findByReference(ref);
        boolean ok = (existant == null)
                ? contratDao.insert(contrat, ministere)
                : contratDao.update(contrat, ministere);

        if (!ok) {
            LOGGER.warning("enregistrerContrat : " + (existant == null ? "insert" : "update")
                    + " a retourné false pour ref=" + ref + ", ministère=" + ministere);
            return false;
        }

        try {
            for (String support : SUPPORTS_STATIQUES) {
                supportDao.upsert(ref, support, false);
            }

            if (supportsList != null) {
                for (Object[] row : supportsList) {
                    if (row == null || row.length < 2) continue;
                    boolean verifie = Boolean.TRUE.equals(row[0]);
                    String nom = (String) row[1];
                    if (nom != null && !nom.trim().isEmpty()) {
                        supportDao.upsert(ref, nom.trim(), verifie);
                    }
                }
            }
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Erreur enregistrement des supports pour ref=" + ref, e);
            return false;
        }

        return true;
    }

public boolean enregistrerPaiementTranche(
            String referenceContrat,
            int numeroTranche,
            long montantVersement,
            java.time.LocalDate dateVersement) {

        if (referenceContrat == null || referenceContrat.isBlank()
                || numeroTranche <= 0 || montantVersement <= 0) {
            return false;
        }

        Contrat contrat = contratDao.findByReference(referenceContrat.trim());
        if (contrat == null) {
            return false;
        }

        ContratTranche cible = null;
        for (ContratTranche t : contrat.getTranches()) {
            if (t.getNumero() == numeroTranche) {
                cible = t;
                break;
            }
        }

        if (cible == null) {
            throw new IllegalArgumentException(
                    "Tranche n°" + numeroTranche + " introuvable pour le contrat " + referenceContrat
            );
        }

        cible.enregistrerPaiement(montantVersement, dateVersement);

        // Mise à jour du décaissement cumulé et du taux d'exécution du contrat
        long totalPaye = contrat.getMontantTotalPayeTranches();
        contrat.setDecaissementAnterieur(totalPaye);
        if (dateVersement != null) {
            contrat.setDateDecaissement(dateVersement.toString());
        }
        if (contrat.getCoutTotal() > 0) {
            double tauxExec = Math.min(100.0, (totalPaye * 100.0) / contrat.getCoutTotal());
            contrat.setEtatExecution(Math.round(tauxExec * 100.0) / 100.0);
        }

        String ministere = ministereAutorise(contrat);
        if (ministere == null) {
            return false;
        }

        return contratDao.update(contrat, ministere);
    }
    public boolean enregistrerContratAvecNoms(Contrat contrat, List<String> nomsSupports) {
        List<Object[]> supportsList = new ArrayList<>();
        if (nomsSupports != null) {
            for (String nom : nomsSupports) {
                if (nom != null && !nom.trim().isEmpty()) {
                    supportsList.add(new Object[]{false, nom.trim()});
                }
            }
        }
        return enregistrerContrat(contrat, supportsList);
    }

    public boolean mettreAJourContrat(Contrat contrat) {
        if (contrat == null || contrat.getReferenceContrat() == null
                || contrat.getReferenceContrat().isEmpty()) {
            return false;
        }
        String ministere = ministereAutorise(contrat);
        if (ministere == null) {
            LOGGER.warning("mettreAJourContrat refusé : ministère invalide pour ref="
                    + contrat.getReferenceContrat());
            return false;
        }
        contrat.setMinistere(ministere);
        contrat.setEntiteId(ministere);
        return contratDao.update(contrat, ministere);
    }

    public boolean supprimerContrat(String reference) {
        if (reference == null || reference.isEmpty()) return false;
        return contratDao.delete(reference);
    }


    public Contrat trouverParReference(String reference) {
        if (reference == null || reference.isEmpty()) return null;
        return contratDao.findByReference(reference);
    }

    public ContratAvecSupports trouverAvecSupports(String reference) {
        Contrat contrat = trouverParReference(reference);
        if (contrat == null) return null;

        List<SupportObligatoireData.SupportObligatoire> supports = supportDao.findByContrat(reference);
        return new ContratAvecSupports(contrat, supports);
    }

    public List<Contrat> trouverTous() {
        return contratDao.findAll();
    }

    public List<Contrat> trouverParProjetId(String projetId) {
        if (projetId == null || projetId.isEmpty()) return new ArrayList<>();
        return contratDao.findByProjetId(projetId);
    }

    public List<Contrat> rechercherContrats(String statut, String entreprise, String motCle) {
        return contratDao.findByCriteres(statut, entreprise, motCle);
    }


    public boolean ajouterSupport(String referenceContrat, String nomSupport) {
        if (referenceContrat == null || referenceContrat.isEmpty()
                || nomSupport == null || nomSupport.trim().isEmpty()) {
            return false;
        }
        Contrat c = contratDao.findByReference(referenceContrat);
        if (c == null) return false;

        List<String> existants = supportDao.findAllSupportNamesForContrat(referenceContrat);
        if (existants.contains(nomSupport.trim())) return false;

        return supportDao.upsert(referenceContrat, nomSupport.trim(), false);
    }

    /** Supprime un support (statique ou dynamique). */
    public boolean supprimerSupport(String referenceContrat, String nomSupport) {
        if (referenceContrat == null || referenceContrat.isEmpty()
                || nomSupport == null || nomSupport.trim().isEmpty()) {
            return false;
        }
        return supportDao.delete(referenceContrat, nomSupport.trim());
    }


    public boolean basculerSupportVerifie(String referenceContrat, String nomSupport, boolean verifie) {
        if (referenceContrat == null || referenceContrat.isEmpty()
                || nomSupport == null || nomSupport.trim().isEmpty()) {
            return false;
        }
        return supportDao.upsert(referenceContrat, nomSupport.trim(), verifie);
    }

   
    public List<SupportObligatoireData.SupportObligatoire> getSupportsPourContrat(String referenceContrat) {
        if (referenceContrat == null || referenceContrat.isEmpty()) return new ArrayList<>();
        return supportDao.findByContrat(referenceContrat);
    }

    public List<String> getNomsSupportsPourContrat(String referenceContrat) {
        return supportDao.findAllSupportNamesForContrat(referenceContrat);
    }

    public static class ContratAvecSupports {
        private final Contrat contrat;
        private final List<SupportObligatoireData.SupportObligatoire> supports;

        public ContratAvecSupports(Contrat contrat, List<SupportObligatoireData.SupportObligatoire> supports) {
            this.contrat = contrat;
            this.supports = (supports != null) ? new ArrayList<>(supports) : new ArrayList<>();
        }

        public Contrat getContrat() { return contrat; }
        public List<SupportObligatoireData.SupportObligatoire> getSupports() { return supports; }
    }
}