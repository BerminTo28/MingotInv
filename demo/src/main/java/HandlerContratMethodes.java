import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class HandlerContratMethodes {

    private static final Logger LOGGER = Logger.getLogger(HandlerContratMethodes.class.getName());

    private HandlerContratMethodes() { }

    public static final class DonneesInvalidesException extends IllegalArgumentException {
        private static final long serialVersionUID = 1L;
        public DonneesInvalidesException(String message) { super(message); }
    }

    public static final String PARAM_CSRF = "csrfToken";
    private static final String ATTR_CSRF = "csrfToken";

    public static final int MAX_TRANCHES = 50;
    public static final int MAX_SUPPORTS = 100;
    public static final int MAX_PARAMETRES = 1500;

    private static final int MAX_REFERENCE = 50;     // contrats.reference_contrat VARCHAR(50)
    private static final long MONTANT_MAX = 1_000_000_000_000_000L;   // 10^15

    public static final String CODE_GARANTIE = "RETENUE_GARANTIE";
    public static final String CODE_BONNE_EXEC = "GARANTIE_BONNE_EXECUTION";
    /** Codes de taux gérés par le formulaire (les autres sont conservés tels quels à la modification). */
    public static final Set<String> CODES_TAUX_GERES = Set.of(CODE_GARANTIE, CODE_BONNE_EXEC);

    private static final Set<String> TYPES_CONTRAT = Set.of(
            "TRAVAUX", "FOURNITURES", "SERVICES",
            "PRESTATIONS_INTELLECTUELLES", "CONSULTANCE", "AUTRE");

    private static final List<String> STATUTS =
            List.of("Brouillon", "En cours", "Terminé", "Annulé");

    /** Statuts pour lesquels la somme des taux des tranches doit faire 100 %. */
    private static final Set<String> STATUTS_EXIGEANT_100 = Set.of("En cours", "Terminé");

    private static final Pattern CONTROLES = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");
    private static final Pattern ESPACES = Pattern.compile("[\\s\\u00A0\\u202F]");

    private static final SecureRandom ALEA = new SecureRandom();
    private static final Object VERROU_JETON = new Object();

    private static DonneesInvalidesException invalide(String champ, String valeurRecue, String raison) {
        LOGGER.warning("Validation contrat échouée | champ=" + champ
                + " | valeur='" + pourLog(valeurRecue) + "'"
                + " | raison=" + raison);
        return new DonneesInvalidesException(raison);
    }

    public static String jetonCsrf(HttpSession session) {
        synchronized (VERROU_JETON) {
            Object existant = session.getAttribute(ATTR_CSRF);
            if (existant instanceof String s && !s.isEmpty()) {
                return s;
            }
            byte[] octets = new byte[32];
            ALEA.nextBytes(octets);
            String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
            session.setAttribute(ATTR_CSRF, jeton);
            return jeton;
        }
    }

    public static boolean csrfValide(HttpServletRequest request, HttpSession session) {
        Object attendu = session.getAttribute(ATTR_CSRF);
        String recu = request.getParameter(PARAM_CSRF);
        if (!(attendu instanceof String a) || recu == null) {
            LOGGER.warning("Échec validation CSRF : jeton absent en session ou dans la requête.");
            return false;
        }
        boolean valide = MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                recu.getBytes(StandardCharsets.UTF_8));
        if (!valide) {
            LOGGER.warning("Échec validation CSRF : jeton reçu différent du jeton en session.");
        }
        return valide;
    }

    private static String brut(HttpServletRequest r, String nom) {
        String v = r.getParameter(nom);
        return v == null ? "" : CONTROLES.matcher(v).replaceAll(" ").trim();
    }

    private static String texte(HttpServletRequest r, String nom, String libelle, int max) {
        String v = brut(r, nom);
        if (v.length() > max) {
            throw invalide(nom, v, libelle + " est trop long (maximum " + max + " caractères).");
        }
        return v;
    }

    private static String texteRequis(HttpServletRequest r, String nom, String libelle, int max) {
        String v = texte(r, nom, libelle, max);
        if (v.isEmpty()) {
            throw invalide(nom, v, libelle + " est obligatoire.");
        }
        return v;
    }

    private static long montant(HttpServletRequest r, String nom, String libelle) {
        String brutVal = brut(r, nom);
        String v = ESPACES.matcher(brutVal).replaceAll("").replace(",", "");
        if (v.isEmpty()) {
            return 0L;
        }
        try {
            BigDecimal bd = new BigDecimal(v);
            if (bd.signum() < 0) {
                throw invalide(nom, brutVal, libelle + " ne peut pas être négatif.");
            }
            if (bd.compareTo(BigDecimal.valueOf(MONTANT_MAX)) > 0) {
                throw invalide(nom, brutVal, libelle + " est trop élevé.");
            }
            return bd.setScale(0, RoundingMode.HALF_UP).longValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw invalide(nom, brutVal, libelle + " est invalide.");
        }
    }

    private static double pourcentage(HttpServletRequest r, String nom, String libelle) {
        String brutVal = brut(r, nom);
        String v = ESPACES.matcher(brutVal).replaceAll("").replace(',', '.');
        if (v.isEmpty()) {
            return 0.0;
        }
        try {
            BigDecimal bd = new BigDecimal(v);
            if (bd.signum() < 0 || bd.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw invalide(nom, brutVal, libelle + " doit être compris entre 0 et 100.");
            }
            return bd.setScale(4, RoundingMode.HALF_UP).doubleValue();
        } catch (NumberFormatException e) {
            throw invalide(nom, brutVal, libelle + " est invalide.");
        }
    }

    private static LocalDate date(HttpServletRequest r, String nom, String libelle) {
        String v = brut(r, nom);
        if (v.isEmpty()) {
            return null;
        }
        try {
            LocalDate d = LocalDate.parse(v);
            if (d.getYear() < 1900 || d.getYear() > 2200) {
                throw invalide(nom, v, libelle + " est hors limites.");
            }
            return d;
        } catch (DateTimeParseException e) {
            throw invalide(nom, v, libelle + " est invalide.");
        }
    }

    private static String dateTexte(LocalDate d) {
        return d == null ? "" : d.toString();
    }

    private static boolean casee(HttpServletRequest r, String nom) {
        String v = brut(r, nom);
        return "on".equalsIgnoreCase(v) || "true".equalsIgnoreCase(v);
    }

    public static boolean referenceValide(String ref) {
        return ref != null
                && !ref.isBlank()
                && ref.length() <= MAX_REFERENCE
                && !CONTROLES.matcher(ref).find();
    }

    public static String referenceDepuis(HttpServletRequest r, String nom) {
        String v = brut(r, nom);
        return referenceValide(v) ? v : "";
    }

    public static String rechercheParam(HttpServletRequest r, String nom, int max) {
        String v = brut(r, nom);
        return v.length() > max ? v.substring(0, max) : v;
    }

    public static String encoder(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    public static String urlListe(HttpServletRequest request, String cle, String message) {
        return request.getContextPath() + "/ui-contrats?" + cle + "=" + encoder(message);
    }

    public static String pourLog(String s) {
        if (s == null) {
            return "";
        }
        String n = CONTROLES.matcher(s).replaceAll("_");
        return n.length() > 120 ? n.substring(0, 120) + "…" : n;
    }

    public static String echapperJson(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"'  -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '<'  -> sb.append("\\u003c");
                case '>'  -> sb.append("\\u003e");
                case '&'  -> sb.append("\\u0026");
                default -> {
                    if (ch < 0x20 || (int) ch == 0x2028 || (int) ch == 0x2029) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static Contrat extraireContrat(HttpServletRequest r, String referenceImposee) {

        Contrat c = new Contrat();

        // ---------- 1. Informations générales ----------
        String ref = referenceImposee != null
                ? referenceImposee
                : texteRequis(r, "referenceContrat", "La référence du contrat", MAX_REFERENCE);
        if (!referenceValide(ref)) {
            throw invalide("referenceContrat", ref, "La référence du contrat est invalide.");
        }
        c.setReferenceContrat(ref);

        c.setExerciceBudgetaire(texteRequis(r, "exerciceBudgetaire", "L'exercice budgétaire", 20));

        String projetId = texte(r, "projetId", "Le code projet", 50);
        c.setProjetId(projetId);

        String ministere = brut(r, "entiteId");
        if (ministere.isEmpty()) {
            ministere = brut(r, "ministere");
        }
        // Déduction automatique depuis les 4 premiers digits du projetId si non renseigné
        if ((ministere.isEmpty() || !Constantes.isValidMinistereCode(ministere))
                && projetId.length() >= 4) {
            String code4 = projetId.substring(0, 4);
            if (Constantes.isValidMinistereCode(code4)) {
                ministere = code4;
            }
        }
        if (ministere.isEmpty() || !Constantes.isValidMinistereCode(ministere)) {
            throw invalide("entiteId / projetId", ministere + " (projet=" + projetId + ")",
                    "Veuillez saisir un code projet valide dont les 4 premiers chiffres correspondent à un ministère.");
        }
        c.setMinistere(ministere);
        c.setEntiteId(ministere);

        String type = brut(r, "typeContrat");
        if (!type.isEmpty() && !TYPES_CONTRAT.contains(type)) {
            throw invalide("typeContrat", type, "Le type de contrat est invalide.");
        }
        c.setTypeContrat(type);

        c.setEntreprise(texteRequis(r, "entreprise", "Le bénéficiaire", 255));
        c.setObjet(texteRequis(r, "objet", "L'objet du contrat", 1000));

        String statut = brut(r, "statut");
        if (statut.isEmpty()) {
            statut = "Brouillon";
        }
        if (!STATUTS.contains(statut)) {
            throw invalide("statut", statut, "Le statut est invalide.");
        }
        c.setStatut(statut);

        c.setValide(casee(r, "valide"));
        c.setExplications(texte(r, "explications", "Les explications", 2000));

        // ---------- 2. Planification ----------
        LocalDate debut = date(r, "dateEntreeEnVigueur", "La date d'entrée en vigueur");
        LocalDate fin = date(r, "dateFinPrevue", "La date de fin");
        if (debut != null && fin != null && fin.isBefore(debut)) {
            throw invalide("dateFinPrevue", fin.toString(),
                    "La date de fin ne peut pas précéder la date d'entrée en vigueur (" + debut + ").");
        }
        c.setDateEntreeEnVigueur(dateTexte(debut));
        c.setDateFinPrevue(dateTexte(fin));
        c.setDureeMois(debut != null && fin != null
                ? (int) Math.max(0, ChronoUnit.MONTHS.between(debut, fin)) : 0);

        // ---------- 3. Enveloppe financière ----------
        c.setCoutTotal(montant(r, "coutTotal", "Le coût total"));
        c.setAutorisationExercice(montant(r, "autorisationExercice", "L'autorisation de l'exercice actuel"));
        c.setDecaissementAnterieur(montant(r, "decaissementAnterieur", "Le montant déjà versé"));
        if (c.getDecaissementAnterieur() > c.getCoutTotal()) {
            throw invalide("decaissementAnterieur", String.valueOf(c.getDecaissementAnterieur()),
                    "Le montant déjà versé (" + c.getDecaissementAnterieur()
                    + ") ne peut pas dépasser le coût total (" + c.getCoutTotal() + ").");
        }

        // ---------- 4. Taux du contrat ----------
        c.setTauxGarantie(pourcentage(r, "tauxGarantie", "Le taux de garantie"));
        c.setTauxBonneExecution(pourcentage(r, "tauxBonneExecution", "Le taux de bonne exécution"));
        c.setTauxAcompte(pourcentage(r, "tauxAcompte", "Le taux d'acompte"));

        int ordre = 1;
        ordre = ajouterTauxEcheance(r, c, CODE_GARANTIE, "Retenue de garantie",
                c.getTauxGarantie(), "dateEcheanceGarantie",
                "La date d'échéance du taux de garantie", ordre);
        ajouterTauxEcheance(r, c, CODE_BONNE_EXEC, "Garantie de bonne exécution",
                c.getTauxBonneExecution(), "dateEcheanceBonneExecution",
                "La date d'échéance du taux de bonne exécution", ordre);

        // ---------- 5. Exécution (tranches) ----------
        extraireTranches(r, c);

        // ---------- Champs dérivés + cohérence ----------
        recalculerChampsDerives(c);
        validerCoherence(c);

        return c;
    }

    private static int ajouterTauxEcheance(HttpServletRequest r, Contrat c, String code,
                                           String libelle, double pct, String paramDate,
                                           String libelleDate, int ordre) {
        LocalDate echeance = date(r, paramDate, libelleDate);
        if (pct > 0 || echeance != null) {
            long montant = Math.round(c.getCoutTotal() * pct / 100.0);
            c.getTauxEcheances().add(new ContratTauxEcheance(
                    code, libelle, pct, montant, echeance, false, ordre));
            return ordre + 1;
        }
        return ordre;
    }

    private static void extraireTranches(HttpServletRequest r, Contrat c) {
        String[] indices = r.getParameterValues("trancheIndex");
        if (indices == null || indices.length == 0) {
            return;
        }
        if (indices.length > MAX_TRANCHES) {
            throw invalide("trancheIndex", String.valueOf(indices.length),
                    "Le nombre de tranches ne peut pas dépasser " + MAX_TRANCHES + ".");
        }

        Set<Integer> vus = new HashSet<>();
        int numero = 0;

        for (String brutIndex : indices) {
            int idx = indexTranche(brutIndex);
            if (!vus.add(idx)) {
                throw invalide("trancheIndex", brutIndex, "Une tranche apparaît deux fois dans le formulaire.");
            }
            numero++;
            String lib = "tranche " + numero;

            double taux = pourcentage(r, "tauxTranche_" + idx, "Le taux de la " + lib);
            String desc = texte(r, "descriptionTranche_" + idx, "La description de la " + lib, 255);
            String reference = texte(r, "referenceTranche_" + idx, "La référence de la " + lib, 100);
            LocalDate echeance = date(r, "dateEcheanceTranche_" + idx, "La date d'échéance de la " + lib);
            LocalDate decaissement = date(r, "dateDecaissementTranche_" + idx,
                    "La date de décaissement de la " + lib);
            boolean validee = casee(r, "trancheValidee_" + idx);

            ContratTranche t = new ContratTranche(numero, taux, desc, reference, validee, echeance);
            t.setDateDecaissement(decaissement);
            c.getTranches().add(t);
        }
    }

    private static int indexTranche(String s) {
        try {
            int i = Integer.parseInt(s == null ? "" : s.trim());
            if (i < 0 || i > 9999) {
                throw invalide("trancheIndex", s, "Indice de tranche invalide.");
            }
            return i;
        } catch (NumberFormatException e) {
            throw invalide("trancheIndex", s, "Indice de tranche invalide.");
        }
    }

    public static void recalculerChampsDerives(Contrat c) {
        long coutTotal = c.getCoutTotal();

        long montantBrut = coutTotal;
        long montantAcompte = Math.round(montantBrut * c.getTauxAcompte() / 100.0);
        c.setMontantBrut(montantBrut);
        c.setMontantAcompte(montantAcompte);
        c.setMontantNet(montantBrut - montantAcompte);

        double somme = 0.0;
        for (ContratTranche t : c.getTranches()) {
            t.setMontant(Math.round(coutTotal * t.getPourcentage() / 100.0));
            somme += t.getPourcentage();
        }
        c.setTranchePourcent(somme);
        c.setNombreVersements(c.getTranches().size());

        // Formule : Solde = Coût Total - Autorisation Exercice actuel - Déjà versé
        double etat = 0.0;
        if (coutTotal > 0) {
            long solde = coutTotal - c.getAutorisationExercice() - c.getDecaissementAnterieur();
            etat = (1.0 - ((double) solde / coutTotal)) * 100.0;
        }
        c.setEtatExecution(etat);

        for (ContratTauxEcheance t : c.getTauxEcheances()) {
            t.calculerMontant(coutTotal);
        }
    }

    private static void validerCoherence(Contrat c) {
        if (!c.getTranches().isEmpty() && STATUTS_EXIGEANT_100.contains(c.getStatut())) {
            double somme = c.getTranchePourcent();
            if (Math.abs(somme - 100.0) > 0.01) {
                throw invalide("tranches", String.format(Locale.ROOT, "%.2f", somme),
                        String.format(Locale.ROOT,
                                "La somme des taux des tranches doit être égale à 100 %% (actuellement %.2f %%).",
                                somme));
            }
        }
    }

    public static List<Object[]> extraireSupports(HttpServletRequest r) {
        String[] noms = r.getParameterValues("nomsSupports");
        List<Object[]> resultat = new ArrayList<>();
        if (noms == null) {
            return resultat;
        }
        if (noms.length > MAX_SUPPORTS) {
            throw invalide("nomsSupports", String.valueOf(noms.length),
                    "Le nombre de supports ne peut pas dépasser " + MAX_SUPPORTS + ".");
        }

        Map<String, Object[]> uniques = new LinkedHashMap<>();

        for (int i = 0; i < noms.length; i++) {
            String nom = noms[i] == null ? "" : CONTROLES.matcher(noms[i]).replaceAll(" ").trim();
            if (nom.isEmpty()) {
                continue;
            }
            if (nom.length() > 200) {
                throw invalide("nomsSupports_" + i, nom, "Le nom d'un support est trop long (maximum 200 caractères).");
            }

            boolean verifie = casee(r, "verifie_" + i);
            String cle = nom.toLowerCase(Locale.ROOT);
            Object[] existant = uniques.get(cle);

            if (existant == null) {
                uniques.put(cle, new Object[]{verifie, nom});
            } else if (verifie) {
                existant[0] = Boolean.TRUE;
            }
        }

        resultat.addAll(uniques.values());
        return resultat;
    }
}