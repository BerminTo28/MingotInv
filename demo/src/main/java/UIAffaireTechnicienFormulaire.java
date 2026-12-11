import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-affaire-technicien-formulaire")
public class UIAffaireTechnicienFormulaire extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final InvestissementData investissementData = new InvestissementData();
    private final ActiviteData activiteData = new ActiviteData();
    private final AffairesTechniciensData affaireDao = new AffairesTechniciensData();
    private final AffairesTechniciensManager manager = new AffairesTechniciensManager(affaireDao);

    // ==================== FORMATTEURS ====================
    private static final DecimalFormat CURRENCY_FORMAT;
    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        CURRENCY_FORMAT = new DecimalFormat("#,###.##", symbols);
        CURRENCY_FORMAT.setGroupingUsed(true);
        CURRENCY_FORMAT.setMinimumFractionDigits(0);
        CURRENCY_FORMAT.setMaximumFractionDigits(0);
    }

    // ==================== SECTEURS ET ENTITÉS ====================
    private static final Map<Integer, String> SECTEURS = new LinkedHashMap<>();
    static {
        SECTEURS.put(1, "Économique");
        SECTEURS.put(2, "Politique");
        SECTEURS.put(3, "Social");
        SECTEURS.put(4, "Culturel");
    }

    // ==================== MÉTHODE DOGET ====================

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);

        if (session == null || session.getAttribute("currentUser") == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");

        if (currentUser == null || currentAcces == null
                || !currentAcces.hasRead("techniciendossiers")) {
            response.sendRedirect(request.getContextPath() + "/dashboard?error=Acces+refuse");
            return;
        }

        final String exerciceFilter = trimOrEmpty(request.getParameter("exerciceFiscal"));
        final String projetIdFilter = trimOrEmpty(request.getParameter("projetId"));

        // ==================== CHARGEMENT DES EXERCICES ====================

        List<String> exercices = investissementData.findDistinctExercices();

        if (exercices == null) {
            exercices = new ArrayList<>();
        }

        // ==================== CHARGEMENT DES INVESTISSEMENTS ====================

        List<Investissement> tousAlineas = investissementData.findAllAlineas();

        if (tousAlineas == null) {
            tousAlineas = new ArrayList<>();
        }

        final List<Investissement> investissementsFiltres;

        if (!exerciceFilter.isEmpty()) {

            investissementsFiltres = tousAlineas.stream()
                    .filter(inv -> inv != null
                            && exerciceFilter.equals(inv.getExerciceFiscal()))
                    .collect(Collectors.toList());

        } else {
            investissementsFiltres = tousAlineas;
        }

        // ==================== LISTE DES PROJETS ====================

        List<String> projetIdsFiltres = investissementsFiltres.stream()
                .filter(inv -> inv != null)
                .map(Investissement::getProjetId)
                .filter(pid -> pid != null && !pid.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        // ==================== INITIALISATION DES MONTANTS ====================

        Investissement investissement = null;

        List<Investissement> projetsAlinea = new ArrayList<>();

        long totalAlloc = 0L;
        long totalCoutProjet = 0L;

        boolean coutProjetDisponible = false;

        String titreProjet = "";

        // ==================== CHARGEMENT DU PROJET SÉLECTIONNÉ ====================

        if (!projetIdFilter.isEmpty()) {

            investissement = investissementsFiltres.stream()
                    .filter(inv -> inv != null
                            && projetIdFilter.equals(inv.getProjetId()))
                    .findFirst()
                    .orElse(null);

            projetsAlinea = chargerAlineasProjet(
                    projetIdFilter,
                    exerciceFilter
            );

            if (projetsAlinea == null) {
                projetsAlinea = new ArrayList<>();
            }

            for (Investissement inv : projetsAlinea) {

                if (inv == null) {
                    continue;
                }

                totalAlloc += inv.getTtAllocations();
            }

            if (!projetsAlinea.isEmpty()) {

                Investissement first = projetsAlinea.get(0);

                if (first != null && first.getLibelle() != null) {
                    titreProjet = first.getLibelle();
                }
            }

            if (titreProjet.isEmpty() && investissement != null) {

                titreProjet = investissement.getLibelle() != null
                        ? investissement.getLibelle()
                        : "";
            }

            try {

                long cout = activiteData.calculerMontantTotal(projetIdFilter);

                if (cout > 0) {
                    totalCoutProjet = cout;
                    coutProjetDisponible = true;
                }

            } catch (Exception e) {

                getServletContext().log(
                        "Erreur lors du calcul du coût du projet : "
                                + projetIdFilter,
                        e
                );
            }
        }

        // ==================== CHARGEMENT DU DOSSIER ====================

        String idParam = request.getParameter("id");

        AffairesTechniciens affaire = null;

        if (idParam != null && !idParam.isEmpty()) {

            try {

                int id = Integer.parseInt(idParam);

                affaire = manager.findById(id);

                if (affaire == null) {

                    response.sendRedirect(request.getContextPath()
                            + "/ui-affaires-technicien?error=Dossier+introuvable");

                    return;
                }

                if (affaire.getUserEmail() == null
                        || !affaire.getUserEmail().equalsIgnoreCase(currentUser.getEmail())) {

                    response.sendRedirect(request.getContextPath()
                            + "/ui-affaires-technicien?error=Non+autorise");

                    return;
                }

            } catch (NumberFormatException e) {

                response.sendRedirect(request.getContextPath()
                        + "/ui-affaires-technicien?error=ID+invalide");

                return;
            }
        }

        // ==================== NOUVEAU DOSSIER ====================

        if (affaire == null) {

            affaire = new AffairesTechniciens();

            affaire.setNomUtilisateur(currentUser.getNom());
            affaire.setPrenomUtilisateur(currentUser.getPrenom());
            affaire.setPosteTechnicien(currentUser.getPoste());
            affaire.setMailTechnicien(currentUser.getEmail());
            affaire.setSecteur(currentUser.getSecteur());
            affaire.setUserEmail(currentUser.getEmail());
        }

        // ==================== PRÉREMPLISSAGE DU DOSSIER ====================

        if (affaire.getId() == 0 && !projetIdFilter.isEmpty()) {

            affaire.setProjetId(projetIdFilter);
            affaire.setTitreProjet(titreProjet);

            String entiteDeduite = deduireEntiteDepuisProjet(projetIdFilter);
            if (!entiteDeduite.isEmpty()) {
                affaire.setEntite(entiteDeduite);
            }

            affaire.setTotalAllocation(totalAlloc);
            affaire.setMontantDemande(totalAlloc);
            affaire.setMontantAutorise(totalCoutProjet);

            double tauxExec = totalCoutProjet > 0
                    ? (totalAlloc * 100.0 / totalCoutProjet)
                    : 0.0;

            affaire.setTauxExecution(
                    String.format(Locale.FRANCE, "%.2f", tauxExec)
            );

            if (investissement != null) {

                affaire.setAnneeFiscale(investissement.getExerciceFiscal());

            } else if (!projetsAlinea.isEmpty()) {

                affaire.setAnneeFiscale(
                        projetsAlinea.get(0).getExerciceFiscal()
                );
            }
        }

        // ==================== THÈME ADMIN ====================

        ThemeDefined theme = chargerTheme(request);

        // ==================== AFFICHAGE HTML ====================

        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {

            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"fr\">");
            out.println("<head>");
            out.println("<meta charset=\"UTF-8\">");
            out.println("<title>Formulaire Dossier Technique - DASIP</title>");

            out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");

            printStyles(out, theme);

            out.println("</head>");
            out.println("<body>");

            // ==================== HEADER ====================

            out.println("<div class=\"header\">");

            out.println("<h1>📋 Dossier Technique - "
                    + (idParam != null ? "Modification" : "Nouveau")
                    + "</h1>");

            out.println("<p>Remplissez les informations du dossier et associez-le à un projet existant</p>");

            out.println("</div>");

            out.println("<div class=\"container\">");

            // ==================== MESSAGE D'ERREUR ====================

            String errorMsg = request.getParameter("error");

            if (errorMsg != null && !errorMsg.isEmpty()) {

                out.println("<div class=\"error-msg\">❌ "
                        + safeHtml(errorMsg.replace("+", " "))
                        + "</div>");
            }

            // ==================== FORMULAIRE ====================

            out.println("<form action=\""
                    + request.getContextPath()
                    + "/ui-affaire-technicien-formulaire\" method=\"POST\">");

            if (affaire.getId() > 0) {

                out.println("<input type=\"hidden\" name=\"id\" value=\""
                        + affaire.getId() + "\">");

                out.println("<input type=\"hidden\" name=\"action\" value=\"update\">");

            } else {

                out.println("<input type=\"hidden\" name=\"action\" value=\"insert\">");
            }

            // ==================== FILTRES ====================

            out.println("<div class=\"section-title\">Filtres</div>");
            out.println("<div class=\"form-row\">");

            out.println("<div class=\"form-group\">");
            out.println("<label for=\"exerciceFiscal\">Exercice Fiscal</label>");

            out.println("<select id=\"exerciceFiscal\" name=\"exerciceFiscal\" onchange=\"appliquerFiltres()\">");

            out.println("<option value=\"\">-- Tous --</option>");

            for (String ex : exercices) {

                out.println("<option value=\"" + safeHtml(ex) + "\" "
                        + (ex.equals(exerciceFilter) ? "selected" : "")
                        + ">"
                        + safeHtml(ex)
                        + "</option>");
            }

            out.println("</select>");
            out.println("</div>");

            out.println("<div class=\"form-group\" style=\"flex: 2;\">");
            out.println("<label for=\"projetId\">Projet (ID)</label>");

            out.println("<select id=\"projetId\" name=\"projetId\" onchange=\"mettreAJourProjet(this.value)\">");

            out.println("<option value=\"\">-- Sélectionnez un projet --</option>");

            for (String pid : projetIdsFiltres) {

                out.println("<option value=\"" + safeHtml(pid) + "\" "
                        + (pid.equals(projetIdFilter) ? "selected" : "")
                        + ">"
                        + safeHtml(pid)
                        + "</option>");
            }

            out.println("</select>");

            out.println("<input type=\"hidden\" id=\"projetIdHidden\" name=\"projetIdHidden\" value=\""
                    + safeHtml(projetIdFilter) + "\">");

            out.println("</div>");
            out.println("</div>");

            // ==================== MONTANTS GLOBAUX ====================

            if (investissement != null || !projetsAlinea.isEmpty()) {

                out.println("<div class=\"section-title\">Montants globaux du projet</div>");
                out.println("<div class=\"form-row\">");

                out.println("<div class=\"form-group\"><label>Total Allocations (Gdes)</label>"
                        + "<input type=\"text\" class=\"readonly-num\" value=\""
                        + CURRENCY_FORMAT.format(totalAlloc)
                        + "\" readonly></div>");

                out.println("<div class=\"form-group\"><label>Coût Projet (Gdes)</label>"
                        + "<input type=\"text\" class=\"readonly-num\" value=\""
                        + (coutProjetDisponible
                                ? CURRENCY_FORMAT.format(totalCoutProjet)
                                : "Non renseigné")
                        + "\" readonly></div>");

                String tauxCouverture = coutProjetDisponible && totalCoutProjet > 0
                        ? String.format(Locale.FRANCE, "%.2f",
                                totalAlloc * 100.0 / totalCoutProjet)
                        : "Non disponible";

                out.println("<div class=\"form-group\"><label>Taux de couverture (%)</label>"
                        + "<input type=\"text\" class=\"readonly-num\" value=\""
                        + tauxCouverture
                        + "\" readonly></div>");

                out.println("</div>");

            } else if (!projetIdFilter.isEmpty()) {

                out.println("<div class=\"error-msg\">"
                        + "Aucun investissement trouvé pour ce projet."
                        + "</div>");
            }

            // ==================== DÉTAILS PAR ALINÉA ====================

            if (!projetsAlinea.isEmpty()) {

                out.println("<div class=\"section-title\">Détails par Alinéa</div>");
                out.println("<table class=\"montants-table\">");

                out.println("<thead><tr>");
                out.println("<th>Alinéa</th>");
                out.println("<th>Libellé</th>");
                out.println("<th>Alloué</th>");
                out.println("<th>Bailleur</th>");
                out.println("<th>Durée</th>");
                out.println("</tr></thead>");

                out.println("<tbody>");

                for (Investissement inv : projetsAlinea) {

                    if (inv == null) {
                        continue;
                    }

                    out.println("<tr>");

                    out.println("<td>" + inv.getAlineaId() + "</td>");

                    out.println("<td>"
                            + safeHtml(safeStr(inv.getLibelle()))
                            + "</td>");

                    out.println("<td>"
                            + CURRENCY_FORMAT.format(inv.getTtAllocations())
                            + "</td>");

                    out.println("<td>"
                            + safeHtml(afficherBailleurs(inv))
                            + "</td>");

                    out.println("<td>"
                            + safeHtml(safeStr(inv.getDureeProjet()))
                            + "</td>");

                    out.println("</tr>");
                }

                out.println("</tbody></table>");

            } else if (!projetIdFilter.isEmpty()) {

                out.println("<div class=\"no-alinea-msg\">"
                        + "Aucun alinéa trouvé pour ce projet."
                        + "</div>");
            }

            // ==================== INFORMATIONS DU DOSSIER ====================

            out.println("<div class=\"section-title\">Informations du Dossier</div>");

            // Ligne 1 : Nom et prénom
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Nom Utilisateur *</label><input type=\"text\" name=\"nomUtilisateur\" value=\""
                    + safeStr(affaire.getNomUtilisateur())
                    + "\" required readonly></div>");
            out.println("<div class=\"form-group\"><label>Prénom Utilisateur *</label><input type=\"text\" name=\"prenomUtilisateur\" value=\""
                    + safeStr(affaire.getPrenomUtilisateur())
                    + "\" required readonly></div>");
            out.println("</div>");

            // Ligne 2 : Poste et mail
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Poste Technicien *</label><input type=\"text\" name=\"posteTechnicien\" value=\""
                    + safeStr(affaire.getPosteTechnicien())
                    + "\" required readonly></div>");
            out.println("<div class=\"form-group\"><label>Mail Technicien *</label><input type=\"email\" name=\"mailTechnicien\" value=\""
                    + safeStr(affaire.getMailTechnicien())
                    + "\" required readonly></div>");
            out.println("</div>");

            // Ligne 3 : Secteur et entité responsabilité
            out.println("<div class=\"form-row\">");

            out.println("<div class=\"form-group\">");
            out.println("<label for=\"secteurResponsabilite\">Secteur Responsabilité *</label>");

            out.println("<select id=\"secteurResponsabilite\" name=\"secteurResponsabilite\" required onchange=\"filtrerEntites()\">");

            out.println("<option value=\"\">-- Sélectionnez un secteur --</option>");

            for (Map.Entry<Integer, String> entry : SECTEURS.entrySet()) {

                String code = String.valueOf(entry.getKey());
                String libelle = entry.getValue();

                String selected = code.equals(affaire.getSecteurResponsabilite())
                        ? "selected"
                        : "";

                out.println("<option value=\"" + code + "\" "
                        + selected + ">"
                        + libelle
                        + "</option>");
            }

            out.println("</select>");
            out.println("</div>");

            out.println("<div class=\"form-group\">");
            out.println("<label for=\"entiteResponsabilite\">Entité Responsabilité *</label>");

            out.println("<select id=\"entiteResponsabilite\" name=\"entiteResponsabilite\" required>");

            out.println("<option value=\"\">-- Sélectionnez une entité --</option>");

            for (Map.Entry<String, String> entry : Constantes.CODE_TO_SIGLE.entrySet()) {

                String code4 = entry.getKey();
                String sigle = entry.getValue();

                char secondChar = code4.charAt(1);
                String sectorCode = String.valueOf(secondChar);

                String selected = sigle != null
                        && sigle.equals(affaire.getEntiteResponsabilite())
                        ? "selected"
                        : "";

                out.println("<option value=\"" + safeHtml(sigle)
                        + "\" data-sector=\"" + sectorCode + "\" "
                        + selected + ">"
                        + safeHtml(sigle)
                        + " (" + code4 + ")"
                        + "</option>");
            }

            out.println("</select>");
            out.println("</div>");
            out.println("</div>");

            // Ligne 4 : Origine et secteur
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Origine *</label><input type=\"text\" name=\"origine\" value=\""
                    + safeStr(affaire.getOrigine()) + "\" required></div>");
            out.println("<div class=\"form-group\"><label>Secteur *</label><input type=\"text\" name=\"secteur\" value=\""
                    + safeStr(affaire.getSecteur()) + "\" required></div>");
            out.println("</div>");

            // Ligne 5 : Titre projet et total allocation
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Titre Projet *</label><input type=\"text\" name=\"titreProjet\" value=\""
                    + safeStr(affaire.getTitreProjet()) + "\" required></div>");
            out.println("<div class=\"form-group\"><label>Total Allocation (Gdes)</label><input type=\"text\" class=\"montant-input\" name=\"totalAllocation\" value=\""
                    + formatMontant(affaire.getTotalAllocation())
                    + "\" oninput=\"formatMontant(this)\"></div>");
            out.println("</div>");

            // Ligne 6 : Statut et action requise
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Statut Dossier *</label><select name=\"statutDossier\" required>");
            out.println("<option value=\"EN ATTENTE\" "
                    + ("EN ATTENTE".equals(affaire.getStatutDossier()) ? "selected" : "")
                    + ">EN ATTENTE</option>");
            out.println("<option value=\"EN COURS\" "
                    + ("EN COURS".equals(affaire.getStatutDossier()) ? "selected" : "")
                    + ">EN COURS</option>");
            out.println("<option value=\"TRAITE\" "
                    + ("TRAITE".equals(affaire.getStatutDossier()) ? "selected" : "")
                    + ">TRAITE</option>");
            out.println("</select></div>");
            out.println("<div class=\"form-group\"><label>Action Requise *</label><input type=\"text\" name=\"actionRequise\" value=\""
                    + safeStr(affaire.getActionRequise()) + "\" required></div>");
            out.println("</div>");

            // Ligne 7 : Bénéficiaire et entité (déduite des 4 premiers chiffres du projet)
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Bénéficiaire *</label><input type=\"text\" name=\"beneficiaire\" value=\""
                    + safeStr(affaire.getBeneficiaire()) + "\" required></div>");
            out.println("<div class=\"form-group\"><label for=\"entite\">Entité (4 premiers digits du projet) *</label><input type=\"text\" id=\"entite\" name=\"entite\" value=\""
                    + safeStr(affaire.getEntite()) + "\" required></div>");
            out.println("</div>");

            // Ligne 8 : Nom et prénom demandeur
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Nom Demandeur *</label><input type=\"text\" name=\"nomDemandeur\" value=\""
                    + safeStr(affaire.getNomDemandeur()) + "\" required></div>");
            out.println("<div class=\"form-group\"><label>Prénom Demandeur *</label><input type=\"text\" name=\"prenomDemandeur\" value=\""
                    + safeStr(affaire.getPrenomDemandeur()) + "\" required></div>");
            out.println("</div>");

            // Ligne 9 : Sexe et NIF
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Sexe Demandeur *</label><select name=\"sexeDemandeur\" required>");
            out.println("<option value=\"M\" "
                    + ("M".equals(affaire.getSexeDemandeur()) ? "selected" : "")
                    + ">M</option>");
            out.println("<option value=\"F\" "
                    + ("F".equals(affaire.getSexeDemandeur()) ? "selected" : "")
                    + ">F</option>");
            out.println("</select></div>");
            out.println("<div class=\"form-group\"><label>NIF Demandeur *</label><input type=\"text\" name=\"nifDemandeur\" value=\""
                    + safeStr(affaire.getNifDemandeur()) + "\" required></div>");
            out.println("</div>");

            // Ligne 10 : NINU et justification
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>NINU Demandeur *</label><input type=\"text\" name=\"ninuDemandeur\" value=\""
                    + safeStr(affaire.getNinuDemandeur()) + "\" required></div>");
            out.println("<div class=\"form-group\"><label>Justification *</label><textarea name=\"justification\" required>"
                    + safeStr(affaire.getJustification())
                    + "</textarea></div>");
            out.println("</div>");

            // Ligne 11 : Année fiscale et type budget
            String tb = safeStr(affaire.getTypeBudget());
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Année Fiscale *</label><input type=\"text\" name=\"anneeFiscale\" value=\""
                    + safeStr(affaire.getAnneeFiscale()) + "\" required></div>");
            out.println("<div class=\"form-group\"><label for=\"typeBudget\">Type Budget *</label><select id=\"typeBudget\" name=\"typeBudget\" required>");
            out.println("<option value=\"\">-- Sélectionnez un type --</option>");
            out.println("<option value=\"FONCTIONNEMENT\" "
                    + ("FONCTIONNEMENT".equalsIgnoreCase(tb) ? "selected" : "")
                    + ">Fonctionnement</option>");
            out.println("<option value=\"INVESTISSEMENT\" "
                    + ("INVESTISSEMENT".equalsIgnoreCase(tb) ? "selected" : "")
                    + ">Investissement</option>");
            out.println("</select></div>");
            out.println("</div>");

            // Ligne 12 : Montants demandé et autorisé
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Montant Demande (Gdes)</label><input type=\"text\" class=\"montant-input\" name=\"montantDemande\" value=\""
                    + formatMontant(affaire.getMontantDemande())
                    + "\" oninput=\"formatMontant(this)\"></div>");
            out.println("<div class=\"form-group\"><label>Montant Autorisé (Gdes)</label><input type=\"text\" class=\"montant-input\" name=\"montantAutorise\" value=\""
                    + formatMontant(affaire.getMontantAutorise())
                    + "\" oninput=\"formatMontant(this)\"></div>");
            out.println("</div>");

            // Ligne 13 : Montant demande MPCE et autorisé alinéa
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Montant Demande MPCE (Gdes)</label><input type=\"text\" class=\"montant-input\" name=\"montantDemandeMPCE\" value=\""
                    + formatMontant(affaire.getMontantDemandeMPCE())
                    + "\" oninput=\"formatMontant(this)\"></div>");
            out.println("<div class=\"form-group\"><label>Montant Autorisé Alinéa (Gdes)</label><input type=\"text\" class=\"montant-input\" name=\"montantAutoriseAlinea\" value=\""
                    + formatMontant(affaire.getMontantAutoriseAlinea())
                    + "\" oninput=\"formatMontant(this)\"></div>");
            out.println("</div>");

            // Ligne 14 : Date démarrage et taux exécution
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Date Démarrage</label><input type=\"date\" name=\"dateDemarrage\" value=\""
                    + safeStr(affaire.getDateDemarrage()) + "\"></div>");
            out.println("<div class=\"form-group\"><label>Taux Exécution (%)</label><input type=\"text\" name=\"tauxExecution\" value=\""
                    + safeStr(affaire.getTauxExecution()) + "\"></div>");
            out.println("</div>");

            // Ligne 15 : Numéro réquisition et référence
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Numéro Réquisition</label><input type=\"text\" name=\"numeroRequisition\" value=\""
                    + safeStr(affaire.getNumeroRequisition()) + "\"></div>");
            out.println("<div class=\"form-group\"><label>Référence</label><input type=\"text\" name=\"reference\" value=\""
                    + safeStr(affaire.getReference()) + "\"></div>");
            out.println("</div>");

            // Ligne 16 : Phase traitement et référence courrier
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Phase Traitement</label><input type=\"text\" name=\"phaseTraitement\" value=\""
                    + safeStr(affaire.getPhaseTraitement()) + "\"></div>");
            out.println("<div class=\"form-group\"><label>Référence Courrier Sortant</label><input type=\"text\" name=\"referenceCourrierSortant\" value=\""
                    + safeStr(affaire.getReferenceCourrierSortant()) + "\"></div>");
            out.println("</div>");

            // Ligne 17 : Article ID et alinéa
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Article ID</label><input type=\"number\" name=\"articleId\" value=\""
                    + affaire.getArticleId() + "\" step=\"1\"></div>");
            out.println("<div class=\"form-group\"><label>Alinéa</label><input type=\"number\" name=\"alinea\" value=\""
                    + affaire.getAlinea() + "\" step=\"1\"></div>");
            out.println("</div>");

            // Ligne 18 : Fournisseur ID et remarque
            out.println("<div class=\"form-row\">");
            out.println("<div class=\"form-group\"><label>Fournisseur ID</label><input type=\"text\" name=\"fournisseurId\" value=\""
                    + safeStr(affaire.getFournisseurId()) + "\"></div>");
            out.println("<div class=\"form-group\"><label>Remarque</label><textarea name=\"remarque\">"
                    + safeStr(affaire.getRemarque())
                    + "</textarea></div>");
            out.println("</div>");

            // ==================== BOUTONS ====================

            out.println("<div class=\"form-actions\">");

            out.println("<button type=\"submit\" class=\"btn btn-success\">💾 Enregistrer</button>");

            out.println("<a href=\"" + request.getContextPath()
                    + "/ui-affaires-technicien\" class=\"btn btn-secondary\">Annuler</a>");

            out.println("</div>");

            out.println("</form>");
            out.println("</div>");

            // ==================== PIED DE PAGE ====================

            out.println("<div class=\"footer\">");

            out.println("<div>DASIP - République d'Haïti</div>");

            out.println("<a href=\"" + request.getContextPath()
                    + "/dashboard\" class=\"btn-exit\">⬅ RETOUR TABLEAU DE BORD</a>");

            out.println("<div>"
                    + safeHtml(currentUser.getNom())
                    + " "
                    + safeHtml(currentUser.getPrenom())
                    + "</div>");

            out.println("</div>");

            // ==================== SCRIPTS ====================

            out.println("<script>");

            out.println("const CODE_TO_SIGLE = {");
            boolean firstEntite = true;
            for (Map.Entry<String, String> entry : Constantes.CODE_TO_SIGLE.entrySet()) {
                if (!firstEntite) {
                    out.println(",");
                }
                firstEntite = false;
                out.print("    \"" + safeHtml(entry.getKey()) + "\": \"" + safeHtml(entry.getValue()) + "\"");
            }
            out.println();
            out.println("};");

            out.println("function deduireEntiteDepuisProjetId(projetId) {");
            out.println("    if (!projetId) return '';");
            out.println("    var digits = projetId.trim().replace(/\\D+/g, '');");
            out.println("    var code4 = digits.length >= 4 ? digits.substring(0, 4) : projetId.trim().substring(0, 4);");
            out.println("    if (!code4) return '';");
            out.println("    return CODE_TO_SIGLE[code4] || code4;");
            out.println("}");

            out.println("function synchroniserEntiteProjet() {");
            out.println("    var selectProjet = document.getElementById('projetId');");
            out.println("    var inputEntite = document.getElementById('entite');");
            out.println("    if (!selectProjet || !inputEntite) return;");
            out.println("    var entite = deduireEntiteDepuisProjetId(selectProjet.value);");
            out.println("    if (entite) {");
            out.println("        inputEntite.value = entite;");
            out.println("    }");
            out.println("}");

            out.println("function filtrerEntites() {");
            out.println("    var secteur = document.getElementById('secteurResponsabilite').value;");
            out.println("    var entiteSelect = document.getElementById('entiteResponsabilite');");
            out.println("    var options = entiteSelect.options;");
            out.println("    for (var i = 0; i < options.length; i++) {");
            out.println("        var opt = options[i];");
            out.println("        var dataSector = opt.getAttribute('data-sector');");
            out.println("        if (secteur === '' || dataSector === secteur) {");
            out.println("            opt.style.display = '';");
            out.println("        } else {");
            out.println("            opt.style.display = 'none';");
            out.println("        }");
            out.println("    }");
            out.println("    if (entiteSelect.selectedIndex < 0 || entiteSelect.options[entiteSelect.selectedIndex].style.display === 'none') {");
            out.println("        entiteSelect.selectedIndex = 0;");
            out.println("    }");
            out.println("}");

            out.println("window.onload = function() { filtrerEntites(); synchroniserEntiteProjet(); };");

            out.println("</script>");

            out.println("<script>");

            out.println("function formatMontant(input) {");
            out.println("    var val = input.value.replace(/[^\\d,]/g, '');");
            out.println("    if (val === '') { input.value = ''; return; }");
            out.println("    var parts = val.split(',');");
            out.println("    var entier = parts[0].replace(/\\B(?=(\\d{3})+(?!\\d))/g, ' ');");
            out.println("    if (parts.length > 1) {");
            out.println("        input.value = entier + ',' + parts[1].substring(0,2);");
            out.println("    } else {");
            out.println("        input.value = entier;");
            out.println("    }");
            out.println("}");

            out.println("document.querySelectorAll('.montant-input').forEach(function(input) {");
            out.println("    formatMontant(input);");
            out.println("});");

            out.println("</script>");

            out.println("<script>");

            out.println("function mettreAJourProjet(value) {");
            out.println("    document.getElementById('projetIdHidden').value = value;");
            out.println("    synchroniserEntiteProjet();");
            out.println("    appliquerFiltres();");
            out.println("}");

            out.println("</script>");

            out.println("<script>");

            out.println("function appliquerFiltres() {");
            out.println("    var exercice = document.getElementById('exerciceFiscal').value;");
            out.println("    var projetId = document.getElementById('projetId').value;");
            out.println("    var url = window.location.pathname + '?exerciceFiscal=' + encodeURIComponent(exercice) + '&projetId=' + encodeURIComponent(projetId);");
            out.println("    var idParam = new URLSearchParams(window.location.search).get('id');");
            out.println("    if (idParam) url += '&id=' + encodeURIComponent(idParam);");
            out.println("    window.location.href = url;");
            out.println("}");

            out.println("</script>");

            out.println("</body>");
            out.println("</html>");
        }
    }

    private String afficherBailleurs(Investissement inv) {

        if (inv == null || inv.getBailleursMontants() == null
                || inv.getBailleursMontants().isEmpty()) {
            return "Non renseigné";
        }

        List<String> result = new ArrayList<>();

        for (BailleurMontant bm : inv.getBailleursMontants()) {

            if (bm == null || bm.getSigleBailleur() == null
                    || bm.getSigleBailleur().isBlank()) {
                continue;
            }

            String bailleur = bm.getSigleBailleur().trim();

            String montant = CURRENCY_FORMAT.format(bm.getMontant());

            result.add(bailleur + " : " + montant + " Gdes");
        }

        return result.isEmpty()
                ? "Non renseigné"
                : String.join(" | ", result);
    }

    // ==================== MÉTHODE DOPOST ====================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("currentUser") == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        String action = request.getParameter("action");
        String idParam = request.getParameter("id");

        String projetId = request.getParameter("projetIdHidden");
        if (projetId == null || projetId.isEmpty()) {
            projetId = request.getParameter("projetId");
        }

        String entiteParam = trimOrEmpty(request.getParameter("entite"));
        if (entiteParam.isEmpty() && projetId != null && !projetId.isBlank()) {
            entiteParam = deduireEntiteDepuisProjet(projetId);
        }

        List<String> missingFields = new ArrayList<>();
        if (projetId == null || projetId.isEmpty()) missingFields.add("projetId");
        if (isBlank(request.getParameter("secteurResponsabilite"))) missingFields.add("secteurResponsabilite");
        if (isBlank(request.getParameter("entiteResponsabilite"))) missingFields.add("entiteResponsabilite");
        if (isBlank(request.getParameter("origine"))) missingFields.add("origine");
        if (isBlank(request.getParameter("titreProjet"))) missingFields.add("titreProjet");
        if (isBlank(request.getParameter("actionRequise"))) missingFields.add("actionRequise");
        if (isBlank(request.getParameter("beneficiaire"))) missingFields.add("beneficiaire");
        if (isBlank(entiteParam)) missingFields.add("entite");
        if (isBlank(request.getParameter("nomDemandeur"))) missingFields.add("nomDemandeur");
        if (isBlank(request.getParameter("prenomDemandeur"))) missingFields.add("prenomDemandeur");
        if (isBlank(request.getParameter("nifDemandeur"))) missingFields.add("nifDemandeur");
        if (isBlank(request.getParameter("ninuDemandeur"))) missingFields.add("ninuDemandeur");
        if (isBlank(request.getParameter("justification"))) missingFields.add("justification");
        if (isBlank(request.getParameter("anneeFiscale"))) missingFields.add("anneeFiscale");

        if (!missingFields.isEmpty()) {
            String errorMsg = "Les champs suivants sont obligatoires : "
                    + String.join(", ", missingFields);
            String redirectUrl = request.getContextPath()
                    + "/ui-affaire-technicien-formulaire?error="
                    + URLEncoder.encode(errorMsg, StandardCharsets.UTF_8);

            String exercice = request.getParameter("exerciceFiscal");
            redirectUrl += "&projetId=" + (projetId != null
                    ? URLEncoder.encode(projetId, StandardCharsets.UTF_8) : "");
            if (exercice != null && !exercice.isEmpty()) {
                redirectUrl += "&exerciceFiscal="
                        + URLEncoder.encode(exercice, StandardCharsets.UTF_8);
            }
            if (idParam != null && !idParam.isEmpty()) {
                redirectUrl += "&id=" + URLEncoder.encode(idParam, StandardCharsets.UTF_8);
            }
            response.sendRedirect(redirectUrl);
            return;
        }

        AffairesTechniciens affaire = new AffairesTechniciens();
        affaire.setProjetId(projetId);
        affaire.setNomUtilisateur(currentUser.getNom());
        affaire.setPrenomUtilisateur(currentUser.getPrenom());
        affaire.setPosteTechnicien(currentUser.getPoste());
        affaire.setMailTechnicien(currentUser.getEmail());
        affaire.setSecteur(currentUser.getSecteur());
        affaire.setSecteurResponsabilite(request.getParameter("secteurResponsabilite"));
        affaire.setEntiteResponsabilite(request.getParameter("entiteResponsabilite"));
        affaire.setOrigine(request.getParameter("origine"));
        affaire.setTitreProjet(request.getParameter("titreProjet"));
        affaire.setTotalAllocation(parseMontant(request.getParameter("totalAllocation")));
        affaire.setStatutDossier(request.getParameter("statutDossier"));
        affaire.setActionRequise(request.getParameter("actionRequise"));
        affaire.setBeneficiaire(request.getParameter("beneficiaire"));
        affaire.setEntite(entiteParam);
        affaire.setNomDemandeur(request.getParameter("nomDemandeur"));
        affaire.setPrenomDemandeur(request.getParameter("prenomDemandeur"));
        affaire.setSexeDemandeur(request.getParameter("sexeDemandeur"));
        affaire.setNifDemandeur(request.getParameter("nifDemandeur"));
        affaire.setNinuDemandeur(request.getParameter("ninuDemandeur"));
        affaire.setJustification(request.getParameter("justification"));
        affaire.setAnneeFiscale(request.getParameter("anneeFiscale"));
        affaire.setTypeBudget(request.getParameter("typeBudget"));
        affaire.setMontantDemande(parseMontant(request.getParameter("montantDemande")));
        affaire.setMontantAutorise(parseMontant(request.getParameter("montantAutorise")));
        affaire.setMontantDemandeMPCE(parseMontant(request.getParameter("montantDemandeMPCE")));
        affaire.setMontantAutoriseAlinea(parseMontant(request.getParameter("montantAutoriseAlinea")));
        affaire.setDateDemarrage(request.getParameter("dateDemarrage"));
        affaire.setTauxExecution(request.getParameter("tauxExecution"));
        affaire.setNumeroRequisition(request.getParameter("numeroRequisition"));
        affaire.setReference(request.getParameter("reference"));
        affaire.setPhaseTraitement(request.getParameter("phaseTraitement"));
        affaire.setReferenceCourrierSortant(request.getParameter("referenceCourrierSortant"));
        affaire.setArticleId(parseInt(request.getParameter("articleId")));
        affaire.setAlinea(parseInt(request.getParameter("alinea")));
        affaire.setFournisseurId(request.getParameter("fournisseurId"));
        affaire.setRemarque(request.getParameter("remarque"));
        affaire.setUserEmail(currentUser.getEmail());

        try {
            boolean success;
            if ("update".equals(action) && idParam != null && !idParam.isEmpty()) {
                affaire.setId(Integer.parseInt(idParam));
                success = manager.update(affaire, currentUser.getEmail());
                if (success) {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-affaires-technicien?success=Modification+reussie");
                } else {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-affaire-technicien-formulaire?id=" + idParam
                            + "&error=Echec+modification");
                }
            } else if ("insert".equals(action)) {
                success = manager.insert(affaire, currentUser.getEmail());
                if (success) {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-affaires-technicien?success=Creation+reussie");
                } else {
                    response.sendRedirect(request.getContextPath()
                            + "/ui-affaire-technicien-formulaire?error=Echec+creation");
                }
            } else {
                response.sendRedirect(request.getContextPath()
                        + "/ui-affaire-technicien-formulaire?error=Action+inconnue");
            }
        } catch (SecurityException | IllegalArgumentException e) {
            String errorMsg = e.getMessage();
            response.sendRedirect(request.getContextPath()
                    + "/ui-affaire-technicien-formulaire?error="
                    + URLEncoder.encode(errorMsg, StandardCharsets.UTF_8));
        }
    }

    // ==================== Chargement du thème ====================
    private ThemeDefined chargerTheme(HttpServletRequest request) {
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    // ==================== STYLES — 100 % thème ====================
    private void printStyles(PrintWriter out, ThemeDefined theme) {

        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        out.println("<style>");

        out.println(theme.toCss());

        out.println(":root {");
        out.println("  --header-bg-start:     var(--color-primary-active);");
        out.println("  --header-bg-end:       var(--color-primary);");
        out.println("  --header-border:       var(--color-accent);");
        out.println("  --bg-page:             var(--color-background-alt);");
        out.println("  --bg-card:             var(--color-surface);");
        out.println("  --bg-soft:             var(--color-surface-alt);");
        out.println("  --bg-readonly:         var(--color-disabled-bg);");
        out.println("  --txt-main:            var(--color-text-primary);");
        out.println("  --txt-soft:            var(--color-text-secondary);");
        out.println("  --txt-on-dark:         var(--color-text-on-primary);");
        out.println("  --bdr:                 var(--color-border);");
        out.println("  --bdr-strong:          var(--color-accent);");
        out.println("  --btn-primary:         var(--color-primary);");
        out.println("  --btn-primary-hover:   var(--color-primary-hover);");
        out.println("  --btn-success:         var(--color-success);");
        out.println("  --btn-success-hover:   var(--color-success-hover);");
        out.println("  --btn-secondary:       var(--color-text-secondary);");
        out.println("  --btn-secondary-hover: var(--color-text-primary);");
        out.println("  --shadow-container:    0 4px 6px -1px rgba(" + primaryRgb + ", 0.05);");
        out.println("}");

        out.println("* { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', sans-serif; }");
        out.println("body { background: var(--bg-page); color: var(--txt-main); "
                + "min-height: 100vh; display: flex; flex-direction: column; }");

        out.println(".header { background: linear-gradient(135deg, "
                + "var(--header-bg-start), var(--header-bg-end)); "
                + "padding: 20px 40px; border-bottom: 3px solid var(--header-border); "
                + "text-align: center; }");
        out.println(".header h1 { color: var(--txt-on-dark); font-size: 1.6rem; }");
        out.println(".header p { color: var(--txt-on-dark); opacity: 0.9; font-size: 0.9rem; }");

        out.println(".container { width: 98%; margin: 20px auto; padding: 20px; "
                + "background: var(--bg-card); border-radius: 12px; "
                + "box-shadow: var(--shadow-container); }");
        out.println("form { display: flex; flex-direction: column; gap: 20px; }");
        out.println(".form-row { display: flex; flex-wrap: wrap; gap: 20px; justify-content: flex-start; }");
        out.println(".form-group { flex: 1 1 200px; display: flex; flex-direction: column; align-items: stretch; }");
        out.println(".form-group label { font-weight: 600; font-size: 0.85rem; "
                + "margin-bottom: 4px; color: var(--txt-main); }");
        out.println(".form-group input, .form-group select, .form-group textarea { "
                + "padding: 8px 12px; border: 1px solid var(--bdr); border-radius: 6px; "
                + "font-size: 0.85rem; width: 100%; background: var(--bg-card); color: var(--txt-main); }");
        out.println(".form-group input[readonly] { background: var(--bg-readonly); "
                + "color: var(--txt-main); font-weight: 500; cursor: not-allowed; }");
        out.println(".form-group textarea { resize: vertical; min-height: 60px; }");

        out.println(".section-title { font-size: 1.1rem; font-weight: 600; "
                + "color: var(--txt-main); margin: 20px 0 10px; "
                + "border-bottom: 2px solid var(--bdr-strong); padding-bottom: 8px; }");

        out.println(".montants-table { width: 100%; border-collapse: collapse; margin-top: 10px; }");
        out.println(".montants-table th, .montants-table td { border: 1px solid var(--bdr); "
                + "padding: 8px 10px; text-align: center; font-size: 0.82rem; color: var(--txt-main); }");
        out.println(".montants-table th { background: var(--bg-soft); font-weight: 600; }");

        out.println(".form-actions { display: flex; gap: 15px; margin-top: 20px; justify-content: center; }");
        out.println(".btn { padding: 8px 20px; border: none; border-radius: 6px; "
                + "font-weight: 600; font-size: 0.85rem; cursor: pointer; text-decoration: none; }");
        out.println(".btn-primary { background: var(--btn-primary); color: var(--txt-on-dark); }");
        out.println(".btn-primary:hover { background: var(--btn-primary-hover); }");
        out.println(".btn-secondary { background: var(--btn-secondary); color: var(--txt-on-dark); }");
        out.println(".btn-secondary:hover { background: var(--btn-secondary-hover); }");
        out.println(".btn-success { background: var(--btn-success); color: var(--txt-on-dark); }");
        out.println(".btn-success:hover { background: var(--btn-success-hover); }");

        out.println(".footer { background: var(--header-bg-start); color: var(--txt-on-dark); "
                + "padding: 12px 40px; display: flex; justify-content: space-between; "
                + "align-items: center; flex-wrap: wrap; gap: 10px; margin-top: auto; }");
        out.println(".footer .btn-exit { background: var(--btn-primary); color: var(--txt-on-dark); "
                + "border: none; border-radius: 8px; padding: 8px 24px; "
                + "font-weight: 600; cursor: pointer; text-decoration: none; }");
        out.println(".footer .btn-exit:hover { background: var(--btn-primary-hover); }");

        out.println(".error-msg { color: var(--color-error); font-size: 0.9rem; "
                + "margin: 5px 0; text-align: center; }");
        out.println(".info-msg { color: var(--color-success); font-size: 0.9rem; "
                + "margin: 5px 0; text-align: center; }");
        out.println(".no-alinea-msg { color: var(--color-warning); "
                + "font-size: 0.9rem; text-align: center; padding: 8px; }");

        out.println(".montant-input { text-align: right; font-weight: 500; }");
        out.println(".readonly-num { background: var(--bg-readonly); text-align: right; "
                + "color: var(--txt-main); font-weight: 500; }");

        out.println("</style>");
    }

    // ==================== HELPERS ====================

    private String deduireEntiteDepuisProjet(String projetId) {
        if (projetId == null) return "";
        String digits = projetId.trim().replaceAll("\\D", "");
        if (digits.length() < 4) {
            String trimmed = projetId.trim();
            return trimmed.length() >= 4 ? trimmed.substring(0, 4) : trimmed;
        }
        String code4 = digits.substring(0, 4);
        String sigle = Constantes.getSigleFromCode(code4);
        return (sigle != null && !sigle.isBlank()) ? sigle.trim() : code4;
    }

    private List<Investissement> chargerAlineasProjet(String projetId, String exerciceFiscal) {
        if (projetId == null || projetId.isBlank()) return new ArrayList<>();

        if (exerciceFiscal != null && !exerciceFiscal.isBlank()) {
            List<Investissement> alineas =
                    investissementData.findAlineasParProjet(projetId, exerciceFiscal);
            if (alineas != null && !alineas.isEmpty()) {
                return alineas;
            }
        }

        List<Investissement> tous = investissementData.findAllAlineas();
        if (tous == null) return new ArrayList<>();

        return tous.stream()
                .filter(inv -> inv != null
                        && projetId.equals(inv.getProjetId())
                        && (exerciceFiscal == null || exerciceFiscal.isBlank()
                            || exerciceFiscal.equals(inv.getExerciceFiscal())))
                .collect(Collectors.toList());
    }

    private String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private String safeStr(String s) {
        return s != null ? s.replace("\"", "&quot;").replace("'", "&#39;") : "";
    }

    private String safeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private long parseMontant(String val) {
        if (val == null || val.isEmpty()) return 0L;
        try {
            String cleaned = val.replace(" ", "").replace(",", ".");
            return (long) Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private String formatMontant(long value) {
        return CURRENCY_FORMAT.format(value);
    }

    private int parseInt(String val) {
        if (val == null || val.isEmpty()) return 0;
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}