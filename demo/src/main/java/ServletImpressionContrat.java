import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/impression-contrat")
public class ServletImpressionContrat extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final double EPSILON = 0.005;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH);

    private static final ZoneId ZONE_HAITI =
            ZoneId.of("America/Port-au-Prince");

    private final ContratManager contratManager = new ContratManager();
    private final ContratData contratData = new ContratData();
    private final UserData userData = new UserData();

    private void log(String traceId, String message) {
        getServletContext().log(
                "[IMPRESSION-CONTRAT][" + traceId + "] " + message
        );
    }

    private void log(String traceId, String message, Throwable erreur) {
        getServletContext().log(
                "[IMPRESSION-CONTRAT][" + traceId + "] " + message,
                erreur
        );
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        String traceId = UUID.randomUUID().toString().substring(0, 8);
        String contextPath = request.getContextPath();
        String reference = request.getParameter("reference");

        log(traceId, "========== DÉBUT IMPRESSION ==========");
        log(traceId, "URI : " + request.getRequestURI());
        log(traceId, "Référence : " + reference);

        try {
            HttpSession session = request.getSession(false);

            if (session == null) {
                log(traceId, "ÉCHEC : session absente.");
                UrlUtils.redirectWithError(response, request, "/login",
                        "Session expirée");
                return;
            }

            User currentUser = (User) session.getAttribute("currentUser");
            Acces currentAcces = (Acces) session.getAttribute("currentAcces");

            if (currentUser == null || currentAcces == null) {
                log(traceId, "ÉCHEC : utilisateur ou permissions absents.");
                UrlUtils.redirectWithError(response, request, "/login",
                        "Accès refusé");
                return;
            }

            if (!currentAcces.hasRead("contrat")) {
                log(traceId, "ÉCHEC : permission de lecture refusée.");
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            log(traceId, "Session et permission vérifiées.");

            if (reference == null || reference.trim().isEmpty()) {
                log(traceId, "ÉCHEC : référence manquante.");
                UrlUtils.redirectWithError(response, request, "/ui-contrats",
                        "Référence manquante");
                return;
            }

            reference = reference.trim();

            User technicien = userData.findByEmail(currentUser.getEmail());

            if (technicien == null) {
                technicien = currentUser;
                log(traceId, "Profil non retrouvé : compte de session utilisé.");
            } else {
                log(traceId, "Profil utilisateur chargé.");
            }

            log(traceId, "Recherche du contrat.");
            Contrat contrat = contratManager.trouverParReference(reference);

            if (contrat == null) {
                log(traceId, "Contrat introuvable.");
                UrlUtils.redirectWithError(response, request, "/ui-contrats",
                        "Contrat introuvable");
                return;
            }

            log(traceId, "Contrat retrouvé : " + contrat.getReferenceContrat());

            List<Object[]> supportsList = contratData.chargerSupports(reference);
            if (supportsList == null) supportsList = Collections.emptyList();
            log(traceId, "Supports chargés : " + supportsList.size());

            List<ContratTranche> tranches = contrat.getTranches();
            if (tranches == null || tranches.isEmpty()) {
                tranches = contratData.chargerTranches(reference);
                contrat.setTranches(tranches);
            }
            if (tranches == null) tranches = Collections.emptyList();
            log(traceId, "Tranches chargées : " + tranches.size());

            double coutTotal = contrat.getCoutTotal();

            // ---- Une seule connexion pour validations + montants payés + pourcentage ----
            Map<Integer, Boolean> tranchesValidees = new HashMap<>();
            Map<Integer, Long> montantsPayes = new HashMap<>();
            double pourcentageExecution = 0.0;

            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                String sql =
                        "SELECT numero_tranche, validee, pourcentage, COALESCE(montant_paye, 0) AS montant_paye "
                      + "FROM tranches_contrat "
                      + "WHERE reference_contrat = ?";

                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, reference);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            int numero = rs.getInt("numero_tranche");
                            boolean validee = rs.getBoolean("validee");
                            double pct = rs.getDouble("pourcentage");
                            long paye = Math.max(0L, rs.getLong("montant_paye"));
                            double brutTranche = pct / 100.0 * coutTotal;

                            tranchesValidees.put(numero, validee);
                            montantsPayes.put(numero, paye);

                            if (validee) {
                                pourcentageExecution += pct;
                            } else if (paye > EPSILON && brutTranche > EPSILON) {
                                double ratio = Math.min(1.0, (double) paye / brutTranche);
                                pourcentageExecution += pct * ratio;
                            }
                        }
                    }
                }
            } catch (SQLException e) {
                log(traceId, "Erreur SQL chargement validations / montants payés tranches", e);
            }

            log(traceId, "Exécution : " + pourcentageExecution + " %");

            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("text/html;charset=UTF-8");
            response.setCharacterEncoding("UTF-8");
            response.setHeader("Cache-Control",
                    "no-store, no-cache, must-revalidate, max-age=0");
            response.setHeader("Pragma", "no-cache");
            response.setHeader("Expires", "0");
            response.setHeader("X-Content-Type-Options", "nosniff");

            DecimalFormatSymbols symbols =
                    new DecimalFormatSymbols(Locale.FRANCE);
            DecimalFormat df = new DecimalFormat("#,##0.00", symbols);

            String libelleMinistere = UIContratHtml.resolveLibelleMinistere(contrat);
            if (libelleMinistere == null || libelleMinistere.isBlank()) {
                libelleMinistere = contrat.getMinistere();
            }

            log(traceId, "Début génération HTML.");

            try (PrintWriter out = response.getWriter()) {

                out.println("<!DOCTYPE html>");
                out.println("<html lang=\"fr\">");
                out.println("<head>");
                out.println("<meta charset=\"UTF-8\">");
                out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
                out.println("<title>Contrat - " + safeStr(contrat.getReferenceContrat()) + "</title>");

                out.println("<link rel=\"preconnect\" href=\"https://fonts.googleapis.com\">");
                out.println("<link rel=\"preconnect\" href=\"https://fonts.gstatic.com\" crossorigin>");
                out.println("<link rel=\"preload\" as=\"image\" href=\""
                        + safeStr(contextPath) + "/resources/Haiti.png\">");
                out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");

                out.println("<style>");

                out.println("*{box-sizing:border-box;margin:0;padding:0;font-family:Inter,'Segoe UI',sans-serif;}");
                out.println("body{background:#f0f2f5;color:#212529;padding:15px;}");

                out.println(".print-actions{max-width:850px;margin:0 auto 15px;display:flex;gap:10px;justify-content:flex-end;align-items:center;}");
                out.println(".btn{padding:10px 20px;border:0;border-radius:8px;cursor:pointer;font-weight:600;font-size:13px;}");
                out.println(".btn-primary{background:#0a1637;color:white;}");
                out.println(".btn-primary.pulse{animation:pulse 1.4s ease-in-out infinite;}");
                out.println(".btn-secondary{background:#6c757d;color:white;}");
                out.println(".hint{color:#6c757d;font-size:11px;max-width:320px;text-align:right;line-height:1.3;}");
                out.println("@keyframes pulse{0%,100%{box-shadow:0 0 0 0 rgba(10,22,55,.55);}50%{box-shadow:0 0 0 8px rgba(10,22,55,0);}}");

                out.println(".document-sheet{"
                        + "max-width:850px;margin:0 auto;background:white;"
                        + "border:1px solid #e2e8f0;border-radius:12px;"
                        + "box-shadow:0 4px 20px rgba(0,0,0,.06);"
                        + "padding:30px 40px;"
                        + "display:flex;flex-direction:column;"
                        + "min-height:1050px;"
                        + "}");

                out.println(".document-content{display:flex;flex-direction:column;gap:16px;flex:1 1 auto;}");

                out.println(".doc-header{display:flex;align-items:center;gap:18px;border-bottom:2px solid #0a1637;padding-bottom:12px;}");
                out.println(".doc-header .logo img{width:60px;height:60px;object-fit:contain;}");
                out.println(".doc-header .titles{display:flex;flex-direction:column;}");
                out.println(".ministere{font-size:14px;font-weight:700;color:#0a1637;}");
                out.println(".dg-budget{font-size:12px;font-weight:600;color:#0a1637;margin-top:2px;}");
                out.println(".economie{font-size:11px;font-weight:600;color:#6c757d;margin-top:2px;}");
                out.println(".reference{margin-left:auto;text-align:right;font-size:12px;}");
                out.println(".reference .label,.date{color:#6c757d;}");
                out.println(".reference .value{font-weight:700;}");
                out.println(".date{font-size:11px;margin-top:3px;}");

                out.println(".section-block{display:flex;flex-direction:column;gap:8px;}");
                out.println(".section-title{font-size:13px;font-weight:700;color:#0a1637;background:#f8fafc;padding:7px 12px;text-align:center;}");

                // Deux colonnes égales : gauche alignée à gauche, droite alignée à droite
                out.println(".two-columns{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px 28px;font-size:12px;}");
                out.println(".col-left,.col-right{display:flex;flex-direction:column;gap:8px;min-width:0;}");
                out.println(".col-left{align-items:flex-start;text-align:left;}");
                out.println(".col-right{align-items:flex-end;text-align:right;}");
                out.println(".info-item{display:flex;flex-direction:column;gap:2px;width:100%;min-width:0;}");
                out.println(".info-item .label{font-size:10px;font-weight:600;color:#6c757d;text-transform:uppercase;}");
                out.println(".info-item .value{font-size:13px;font-weight:500;overflow-wrap:anywhere;}");
                out.println(".info-item .highlight{color:#0a1637;font-weight:700;font-size:14px;}");

                out.println(".table-container{width:100%;overflow-x:auto;border:1px solid #e2e8f0;border-radius:6px;}");
                out.println("table{width:100%;border-collapse:collapse;font-size:11px;}");
                out.println("th{background:#0a1637;color:white;padding:7px 8px;text-align:center;font-size:10px;font-weight:600;}");
                out.println("td{padding:6px 8px;border-bottom:1px solid #e2e8f0;text-align:center;overflow-wrap:anywhere;word-break:break-word;}");
                out.println("tr:last-child td{border-bottom:none;}");
                out.println("tr.tranche-ok td{background:#f0fdf4;}");
                out.println("tr.tranche-partial td{background:#fff7ed;}");
                out.println(".check{color:#16a34a;font-weight:700;}");
                out.println(".partial{color:#b45309;font-weight:700;}");
                out.println(".uncheck{color:#dc2626;font-weight:700;}");
                out.println(".partial-detail{font-size:9px;color:#92400e;line-height:1.25;margin-top:2px;}");

                out.println(".supports-list{display:flex;flex-direction:column;gap:4px;}");
                out.println(".support-item{display:flex;align-items:center;gap:10px;padding:4px 0;border-bottom:1px solid #f1f5f9;font-size:11px;}");

                out.println(".meta-info-block{display:flex;flex-direction:column;align-items:flex-end;text-align:right;gap:3px;font-size:11px;color:#6c757d;margin-top:6px;}");
                out.println(".technician{font-weight:600;color:#0a1637;}");

                out.println(".doc-footer{margin-top:auto;padding-top:12px;border-top:1px solid #e2e8f0;text-align:center;font-size:11px;color:#6c757d;}");

                out.println("@page{size:A4 portrait;margin:0;}");

                out.println("@media print{");
                out.println("html,body{width:100%;margin:0!important;padding:0!important;background:white!important;overflow:visible!important;}");
                out.println("body{-webkit-print-color-adjust:exact!important;print-color-adjust:exact!important;}");
                out.println(".print-actions{display:none!important;}");
                out.println(".document-sheet{"
                        + "width:210mm!important;"
                        + "min-height:297mm!important;"
                        + "max-width:210mm!important;"
                        + "margin:0 auto!important;"
                        + "padding:10mm 12mm!important;"
                        + "border:0!important;"
                        + "border-radius:0!important;"
                        + "box-shadow:none!important;"
                        + "display:flex!important;"
                        + "flex-direction:column!important;"
                        + "}");
                out.println(".document-content{flex:1 1 auto!important;gap:12px!important;}");
                out.println(".doc-footer{margin-top:auto!important;}");
                out.println(".table-container{overflow:visible!important;}");
                out.println("thead{display:table-header-group;}");
                out.println("tr,.doc-header,.section-title,.doc-footer{break-inside:avoid!important;page-break-inside:avoid!important;}");
                out.println("*{-webkit-print-color-adjust:exact!important;print-color-adjust:exact!important;}");
                out.println("}");

                out.println("</style>");
                out.println("</head>");
                out.println("<body>");

                // ---- Boutons ----
                out.println("<div class=\"print-actions\">");
                out.println("<span class=\"hint\" id=\"hint-impression\">"
                        + "Si la boîte d’impression ne s’ouvre pas automatiquement, "
                        + "cliquez sur « Imprimer » ou appuyez sur Ctrl+P."
                        + "</span>");
                out.println("<button type=\"button\" id=\"btn-imprimer\" class=\"btn btn-primary\">Imprimer</button>");
                out.println("<button type=\"button\" id=\"btn-fermer\" class=\"btn btn-secondary\">Fermer</button>");
                out.println("</div>");

                // ---- Document ----
                out.println("<main class=\"document-sheet\">");
                out.println("<div class=\"document-content\">");

                out.println("<header class=\"doc-header\">");
                out.println("<div class=\"logo\">");
                out.println("<img id=\"logo-document\" src=\""
                        + safeStr(contextPath) + "/resources/Haiti.png\" alt=\"Logo Haïti\">");
                out.println("</div>");

                out.println("<div class=\"titles\">");
                out.println("<span class=\"ministere\">MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES</span>");
                out.println("<span class=\"dg-budget\">DIRECTION GÉNÉRALE DU BUDGET</span>");
                out.println("<span class=\"economie\">Direction d'Analyse et de Suivi des Investissements Publics</span>");
                out.println("</div>");

                out.println("<div class=\"reference\">");
                out.println("<span class=\"label\">Réf. : </span>");
                out.println("<span class=\"value\">" + safeStr(contrat.getReferenceContrat()) + "</span>");
                out.println("<div class=\"date\">Port-au-Prince, le "
                        + LocalDate.now(ZONE_HAITI).format(DATE_FORMAT) + "</div>");
                out.println("</div>");
                out.println("</header>");

                // I - Informations générales (2 colonnes alignées gauche / droite)
                out.println("<section class=\"section-block\">");
                out.println("<div class=\"section-title\">I - INFORMATIONS GÉNÉRALES DU CONTRAT</div>");
                out.println("<div class=\"two-columns\">");

                out.println("<div class=\"col-left\">");
                afficherInfo(out, "Référence du contrat", contrat.getReferenceContrat(), true);
                afficherInfo(out, "Exercice budgétaire", contrat.getExerciceBudgetaire());
                afficherInfo(out, "Code projet", contrat.getProjetId());
                afficherInfo(out, "Ministère / Institution", libelleMinistere);
                afficherInfo(out, "Type de marché", contrat.getTypeContrat());
                afficherInfo(out, "Statut", contrat.getStatut());
                out.println("</div>");

                out.println("<div class=\"col-right\">");
                afficherInfo(out, "Entreprise titulaire", contrat.getEntreprise());
                afficherInfo(out, "Durée d'exécution",
                        contrat.getDureeMois() > 0
                                ? contrat.getDureeMois() + " mois"
                                : "Non spécifiée");
                afficherInfo(out, "Date d'entrée en vigueur", contrat.getDateEntreeEnVigueur());
                afficherInfo(out, "Date de fin prévue", contrat.getDateFinPrevue());
                afficherInfo(out, "État d'exécution",
                        String.format(Locale.FRANCE, "%.2f %%", pourcentageExecution),
                        true);
                afficherInfo(out, "Objet du marché", contrat.getObjet());
                out.println("</div>");

                out.println("</div>");
                out.println("</section>");

                // II - Résumé financier
                out.println("<section class=\"section-block\">");
                out.println("<div class=\"section-title\">II - RÉSUMÉ FINANCIER DU CONTRAT</div>");
                out.println("<div class=\"table-container\">");
                out.println("<table>");
                out.println("<thead><tr>");
                out.println("<th>Coût total</th>");
                out.println("<th>Décaissements antérieurs</th>");
                out.println("<th>Autorisation exercice actuel</th>");
                out.println("<th>Solde</th>");
                out.println("</tr></thead>");

                double decaissementAnterieur = contrat.getDecaissementAnterieur();
                double autorisationExercice = contrat.getAutorisationExercice();
                double solde = coutTotal - decaissementAnterieur - autorisationExercice;

                out.println("<tbody><tr>");
                out.println("<td>" + df.format(coutTotal) + " HTG</td>");
                out.println("<td>" + df.format(decaissementAnterieur) + " HTG</td>");
                out.println("<td>" + df.format(autorisationExercice) + " HTG</td>");
                out.println("<td>" + df.format(solde) + " HTG</td>");
                out.println("</tr></tbody>");
                out.println("</table>");
                out.println("</div>");
                out.println("</section>");

                // III - Tranches
                out.println("<section class=\"section-block\">");
                out.println("<div class=\"section-title\">III - EXÉCUTION ET MODALITÉS DE PAIEMENT</div>");
                out.println("<div class=\"table-container\">");
                out.println("<table>");
                out.println("<thead><tr>");
                out.println("<th>Payée</th>");
                out.println("<th>Description</th>");
                out.println("<th>Référence</th>");
                out.println("<th>Taux (%)</th>");
                out.println("<th>Montant brut</th>");
                out.println("<th>Montant net</th>");
                out.println("<th>Acompte</th>");
                out.println("<th>Retenue garantie</th>");
                out.println("</tr></thead>");
                out.println("<tbody>");

                double tauxAcompte = contrat.getTauxAcompte() / 100.0;
                double tauxGarantie = contrat.getTauxGarantie() / 100.0;

                if (tranches.isEmpty()) {
                    out.println("<tr><td colspan=\"8\">Aucune tranche enregistrée</td></tr>");
                } else {
                    for (ContratTranche t : tranches) {
                        if (t == null) continue;

                        double pourcentage = t.getPourcentage();
                        double montantBrut = pourcentage / 100.0 * coutTotal;
                        double montantAcompte = montantBrut * tauxAcompte;
                        double retenueGarantie = montantBrut * tauxGarantie;
                        double montantNet = montantBrut - montantAcompte - retenueGarantie;

                        boolean validee = tranchesValidees.getOrDefault(t.getNumero(), false);
                        double paye = montantsPayes.getOrDefault(t.getNumero(), 0L).doubleValue();
                        boolean partiellementPayee = !validee && paye > EPSILON;

                        String rowClass = validee ? "tranche-ok"
                                : (partiellementPayee ? "tranche-partial" : "");

                        String cellulePayee;
                        if (validee) {
                            cellulePayee = "<span class=\"check\">✓</span>";
                        } else if (partiellementPayee) {
                            double reste = Math.max(0.0, montantBrut - paye);
                            cellulePayee = "<span class=\"partial\">Partiel</span>"
                                    + "<div class=\"partial-detail\">Payé : " + df.format(paye) + "</div>"
                                    + "<div class=\"partial-detail\">Reste : " + df.format(reste) + "</div>";
                        } else {
                            cellulePayee = "<span class=\"uncheck\">-</span>";
                        }

                        out.println("<tr" + (rowClass.isEmpty() ? "" : " class=\"" + rowClass + "\"") + ">");
                        out.println("<td>" + cellulePayee + "</td>");
                        out.println("<td>" + safeStr(t.getDescription()) + "</td>");
                        out.println("<td>" + safeStr(t.getReference()) + "</td>");
                        out.println("<td>" + String.format(Locale.FRANCE, "%.0f", pourcentage) + "%</td>");
                        out.println("<td>" + df.format(montantBrut) + "</td>");
                        out.println("<td>" + df.format(montantNet) + "</td>");
                        out.println("<td>" + df.format(montantAcompte) + "</td>");
                        out.println("<td>" + df.format(retenueGarantie) + "</td>");
                        out.println("</tr>");
                    }
                }

                out.println("</tbody>");
                out.println("</table>");
                out.println("</div>");
                out.println("</section>");

                // IV - Supports
                out.println("<section class=\"section-block\">");
                out.println("<div class=\"section-title\">IV - SUPPORTS OBLIGATOIRES DU CONTRAT</div>");
                out.println("<div class=\"supports-list\">");

                String[] supportsDefaut = {
                    "Avis de la CNMP",
                    "Avis de la CSC/CA",
                    "Caution d'avance de démarrage",
                    "Garantie de bonne exécution"
                };

                Map<String, Boolean> supportMap = new HashMap<>();
                for (Object[] row : supportsList) {
                    if (row == null || row.length < 2 || row[1] == null) continue;
                    supportMap.put(row[1].toString().trim().toLowerCase(Locale.ROOT),
                            Boolean.TRUE.equals(row[0]));
                }

                for (String support : supportsDefaut) {
                    afficherSupport(out, support,
                            supportMap.getOrDefault(support.toLowerCase(Locale.ROOT), false));
                }

                for (Object[] row : supportsList) {
                    if (row == null || row.length < 2 || row[1] == null) continue;
                    String nom = row[1].toString().trim();
                    boolean estDefaut = false;
                    for (String def : supportsDefaut) {
                        if (def.equalsIgnoreCase(nom)) { estDefaut = true; break; }
                    }
                    if (!estDefaut) {
                        afficherSupport(out, nom, Boolean.TRUE.equals(row[0]));
                    }
                }

                out.println("</div>");
                out.println("</section>");

                // Technicien
                String nomTechnicien =
                        safeStr(technicien.getPrenom()) + " " + safeStr(technicien.getNom());
                if (nomTechnicien.trim().isEmpty()) {
                    nomTechnicien = safeStr(technicien.getEmail());
                }
                String poste = safeStr(technicien.getPoste());
                if (!poste.isEmpty()) {
                    nomTechnicien += " (" + poste + ")";
                }

                out.println("<div class=\"meta-info-block\">");
                out.println("<span class=\"technician\">Imprimé par : "
                        + safeStr(nomTechnicien) + "</span>");
                out.println("</div>");

                out.println("</div>"); // .document-content

                // Footer
                out.println("<footer class=\"doc-footer\">");
                out.println("5, Avenue Charles Sumner, Port-au-Prince, Haïti");
                out.println("</footer>");

                out.println("</main>");

                // ============================================================
                // JAVASCRIPT — impression robuste sur interaction
                // ============================================================
                out.println("<script>");
                out.println("(function(){");

                out.println("  const traceId = '" + jsString(traceId) + "';");
                out.println("  let derniereTentative = 0;");

                out.println("  function log(msg){");
                out.println("    console.log('[IMPRESSION-CONTRAT][' + traceId + '] ' + msg);");
                out.println("  }");

                out.println("  function lancerImpression(source){");
                out.println("    const t = Date.now();");
                out.println("    if (t - derniereTentative < 500) {");
                out.println("      log('Appel ignoré (trop récent) : ' + source);");
                out.println("      return;");
                out.println("    }");
                out.println("    derniereTentative = t;");
                out.println("    log('Déclenchement : ' + source);");
                out.println("    try {");
                out.println("      window.focus();");
                out.println("      window.print();");
                out.println("      log('window.print() exécuté.');");
                out.println("    } catch (e) {");
                out.println("      console.error('[IMPRESSION] Erreur :', e);");
                out.println("    }");
                out.println("  }");

                out.println("  document.addEventListener('DOMContentLoaded', function(){");

                out.println("    const btn = document.getElementById('btn-imprimer');");
                out.println("    if (btn) {");
                out.println("      btn.addEventListener('click', function(e){");
                out.println("        e.preventDefault();");
                out.println("        e.stopPropagation();");
                out.println("        lancerImpression('clic bouton Imprimer');");
                out.println("      });");
                out.println("    } else {");
                out.println("      console.error('[IMPRESSION] Bouton #btn-imprimer introuvable.');");
                out.println("    }");

                out.println("    const btnF = document.getElementById('btn-fermer');");
                out.println("    if (btnF) {");
                out.println("      btnF.addEventListener('click', function(){");
                out.println("        if (window.opener && !window.opener.closed) {");
                out.println("          window.close();");
                out.println("        } else {");
                out.println("          window.location.href = '" + jsString(contextPath + "/ui-contrats") + "';");
                out.println("        }");
                out.println("      });");
                out.println("    }");

                out.println("    document.addEventListener('click', function(e){");
                out.println("      if (e.target.closest('button')) return;");
                out.println("      lancerImpression('clic dans la page');");
                out.println("    });");

                out.println("    document.addEventListener('keydown', function(e){");
                out.println("      if (e.key === 'Enter') lancerImpression('touche Entrée');");
                out.println("    });");

                out.println("  });");

                out.println("  window.addEventListener('load', function(){");
                out.println("    log('Page chargée.');");
                out.println("    setTimeout(function(){");
                out.println("      lancerImpression('chargement automatique');");
                out.println("    }, 600);");
                out.println("  });");

                out.println("})();");
                out.println("</script>");

                out.println("</body>");
                out.println("</html>");

                out.flush();

                if (out.checkError()) {
                    log(traceId, "ERREUR pendant l'écriture du HTML.");
                } else {
                    log(traceId, "Document HTML transmis sans erreur apparente.");
                }
            }

            log(traceId, "Flux HTML fermé.");
            log(traceId, "========== FIN IMPRESSION ==========");

        } catch (Exception e) {
            log(traceId, "ERREUR INATTENDUE pendant l'impression.", e);

            if (!response.isCommitted()) {
                response.reset();
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.setContentType("text/html;charset=UTF-8");

                try (PrintWriter out = response.getWriter()) {
                    out.println("<!DOCTYPE html>");
                    out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\">");
                    out.println("<title>Erreur d'impression</title></head><body>");
                    out.println("<h2>Impossible de générer le document.</h2>");
                    out.println("<p>Une erreur technique est survenue.</p>");
                    out.println("<p>Diagnostic : " + safeStr(traceId) + "</p>");
                    out.println("</body></html>");
                }
            } else {
                log(traceId, "Réponse déjà engagée : impossible d'afficher la page d'erreur.");
            }
        }
    }

    private void afficherInfo(PrintWriter out, String label, String valeur) {
        afficherInfo(out, label, valeur, false);
    }

    private void afficherInfo(PrintWriter out, String label, String valeur, boolean highlight) {
        out.println("<div class=\"info-item\">");
        out.println("<span class=\"label\">" + safeStr(label) + "</span>");
        out.println("<span class=\"value" + (highlight ? " highlight" : "") + "\">"
                + safeStr(valeur) + "</span>");
        out.println("</div>");
    }

    private void afficherSupport(PrintWriter out, String nom, boolean verifie) {
        out.println("<div class=\"support-item\">");
        out.println("<span class=\"" + (verifie ? "check" : "uncheck") + "\">"
                + (verifie ? "-" : "✗") + "</span>");
        out.println("<span>" + safeStr(nom) + "</span>");
        out.println("</div>");
    }

    private String safeStr(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String jsString(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("<", "\\x3C")
                .replace(">", "\\x3E")
                .replace("&", "\\x26");
    }
}
