import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ContratDocumentRenderer {

    private ContratDocumentRenderer() {}

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH);

    private static final ZoneId ZONE_HAITI = ZoneId.of("America/Port-au-Prince");

    private static final String[] SUPPORTS_DEFAUT = {
            "Avis de la CNMP",
            "Avis de la CSC/CA",
            "Caution d'avance de démarrage",
            "Garantie de bonne exécution"
    };

    private static final String LOGO_HAITI = chargerLogoHaiti();

    private static String chargerLogoHaiti() {
        String dataUri = PdfGenerator.imageEnDataUri("/resources/Haiti.png");
        if (dataUri == null || dataUri.isEmpty()) {
            dataUri = PdfGenerator.imageEnDataUri("/Haiti.png");
        }
        if (dataUri == null || dataUri.isEmpty()) {
            System.err.println("[ContratDocumentRenderer] Logo Haïti introuvable — "
                    + "le document sera généré sans logo.");
            return "";
        }
        return dataUri;
    }

    public static String render(Contrat contrat,
                                List<Object[]> supports,
                                List<ContratTranche> tranches,
                                Map<Integer, Boolean> validees,
                                double pourcentageExecution,
                                User technicien,
                                String contextPath,
                                int port,
                                boolean pourPdf) {

        return render(contrat, supports, tranches, validees, null,
                pourcentageExecution, technicien, contextPath, port, pourPdf);
    }

    public static String render(Contrat contrat,
                                List<Object[]> supports,
                                List<ContratTranche> tranches,
                                Map<Integer, Boolean> validees,
                                Map<Integer, Long> montantsPayes,
                                double pourcentageExecution,
                                User technicien,
                                String contextPath,
                                int port,
                                boolean pourPdf) {

        if (contrat == null) {
            throw new IllegalArgumentException("Contrat null");
        }
        if (supports == null) supports = List.of();
        if (tranches == null) tranches = List.of();
        if (validees == null) validees = Map.of();
        Map<Integer, Long> payesMap = montantsPayes != null ? montantsPayes : Map.of();

        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator('\u00A0');   // espace insécable (présent dans toutes les polices)
        symbols.setDecimalSeparator(',');
        DecimalFormat df = new DecimalFormat("#,##0.00", symbols);

        List<Object[]> supportsOrdonnes = construireSupports(supports);

        // Densité automatique : plus il y a de lignes, plus la page se compacte
        int lignes = tranches.size() + supportsOrdonnes.size();
        String densite = lignes <= 8 ? "" : (lignes <= 14 ? " dense1" : " dense2");

        StringBuilder sb = new StringBuilder(26_000);
        sb.append("<!DOCTYPE html>\n")
          .append("<html lang=\"fr\">\n")
          .append("<head>\n")
          .append("<meta charset=\"UTF-8\" />\n")
          .append("<title>Contrat</title>\n")
          .append("<style>\n");
        appendCss(sb, pourPdf);
        sb.append("</style>\n")
          .append("</head>\n")
          .append("<body>\n")
          .append("<div class=\"document-sheet").append(densite).append("\">\n");

        appendEntete(sb);
        appendSectionI(sb, contrat, pourcentageExecution, df);
        appendSectionII(sb, contrat, tranches, validees, payesMap, pourcentageExecution, df);
        appendSectionIII(sb, supportsOrdonnes);
        appendPied(sb, technicien);

        sb.append("<div class=\"doc-address\">5, Avenue Charles Sumner, Port-au-Prince, Haïti</div>\n")
          .append("</div>\n")
          .append("</body>\n")
          .append("</html>\n");

        return sb.toString();
    }

    private static void appendEntete(StringBuilder sb) {
        sb.append("<table class=\"doc-header\"><tr>\n")
          .append("  <td class=\"logo-cell gauche\">").append(logoHtml()).append("</td>\n")
          .append("  <td class=\"header-center\">\n")
          .append("    <div class=\"institution\">RÉPUBLIQUE D'HAÏTI</div>\n")
          .append("    <div class=\"ministere\">MINISTÈRE DE L'ÉCONOMIE ET DES FINANCES</div>\n")
          .append("    <div class=\"dg-budget\">DIRECTION GÉNÉRALE DU BUDGET</div>\n")
          .append("    <div class=\"institution-sub\">Direction d'Analyse et de Suivi des Investissements Publics</div>\n")
          .append("    <div class=\"doc-title\">CONTRAT</div>\n")
          .append("    <div class=\"doc-date\">Port-au-Prince, le ")
          .append(LocalDate.now(ZONE_HAITI).format(DATE_FORMAT))
          .append("</div>\n")
          .append("  </td>\n")
          .append("  <td class=\"logo-cell droite\">").append(logoHtml()).append("</td>\n")
          .append("</tr></table>\n")
          .append("<div class=\"doc-separator\"></div>\n");
    }

    private static String logoHtml() {
        if (!LOGO_HAITI.isEmpty()) {
            return "<img class=\"logo-haiti\" src=\"" + LOGO_HAITI + "\" alt=\"Logo Haïti\" />";
        }
        return "<div class=\"logo-fallback\">Haïti</div>";
    }

    private static void appendSectionI(StringBuilder sb, Contrat contrat,
                                       double pourcentageExecution, DecimalFormat df) {

        String entite = UIContratHtml.resolveLibelleMinistere(contrat);
        if (entite == null || entite.isBlank()) {
            entite = contrat.getMinistere();
        }

        sb.append("<div class=\"section-title\">I - INFORMATIONS GÉNÉRALES</div>\n");

        // Parties
        sb.append("<table class=\"parties\"><tr>\n")
          .append("  <td class=\"party\">\n")
          .append("    <div class=\"party-role\">L'entité contractante</div>\n")
          .append("    <div class=\"party-name\">").append(echapper(entite)).append("</div>\n")
          .append("  </td>\n")
          .append("  <td class=\"party-vs\">ET</td>\n")
          .append("  <td class=\"party\">\n")
          .append("    <div class=\"party-role\">L'entreprise titulaire</div>\n")
          .append("    <div class=\"party-name\">").append(echapper(contrat.getEntreprise())).append("</div>\n")
          .append("  </td>\n")
          .append("</tr></table>\n");

        // Objet
        sb.append("<div class=\"objet-bloc\">\n")
          .append("  <div class=\"info-label\">Objet du marché</div>\n")
          .append("  <div class=\"objet\">").append(echapper(contrat.getObjet())).append("</div>\n")
          .append("</div>\n");

        // Grille d'informations (3 colonnes)
        sb.append("<table class=\"grille\">\n");

        sb.append("<tr>");
        cellule(sb, "Référence du contrat", contrat.getReferenceContrat(), true);
        cellule(sb, "Type de marché", contrat.getTypeContrat(), false);
        cellule(sb, "Statut", contrat.getStatut(), false);
        sb.append("</tr>\n");

        sb.append("<tr>");
        cellule(sb, "Projet", contrat.getProjetId(), false);
        cellule(sb, "Exercice budgétaire", contrat.getExerciceBudgetaire(), false);
        cellule(sb, "Durée d'exécution",
                contrat.getDureeMois() > 0 ? contrat.getDureeMois() + " mois" : "Non spécifiée", false);
        sb.append("</tr>\n");

        sb.append("<tr>");
        cellule(sb, "Date d'entrée en vigueur", contrat.getDateEntreeEnVigueur(), false);
        cellule(sb, "Date de fin prévue", contrat.getDateFinPrevue(), false);
        cellule(sb, "État d'exécution",
                String.format(Locale.FRANCE, "%.2f %%", pourcentageExecution), true);
        sb.append("</tr>\n");

        sb.append("</table>\n");

        // Résumé financier
        double coutTotal = contrat.getCoutTotal();
        double decaissementAnterieur = contrat.getDecaissementAnterieur();
        double autorisationExercice = contrat.getAutorisationExercice();
        double solde = coutTotal - decaissementAnterieur - autorisationExercice;

        sb.append("<div class=\"sous-titre\">Résumé financier</div>\n")
          .append("<table class=\"data\">\n")
          .append("<thead><tr>")
          .append("<th>Coût total</th>")
          .append("<th>Décaissements antérieurs</th>")
          .append("<th>Autorisation exercice actuel</th>")
          .append("<th>Solde</th>")
          .append("</tr></thead>\n")
          .append("<tbody><tr>")
          .append("<td class=\"gras\">").append(df.format(coutTotal)).append(" HTG</td>")
          .append("<td>").append(df.format(decaissementAnterieur)).append(" HTG</td>")
          .append("<td>").append(df.format(autorisationExercice)).append(" HTG</td>")
          .append("<td class=\"gras\">").append(df.format(solde)).append(" HTG</td>")
          .append("</tr></tbody>\n")
          .append("</table>\n");
    }

    private static void appendSectionII(StringBuilder sb, Contrat contrat,
                                        List<ContratTranche> tranches,
                                        Map<Integer, Boolean> validees,
                                        Map<Integer, Long> montantsPayes,
                                        double pourcentageExecution,
                                        DecimalFormat df) {

        double coutTotal = contrat.getCoutTotal();
        double tauxAcompte = contrat.getTauxAcompte() / 100.0;
        double tauxGarantie = contrat.getTauxGarantie() / 100.0;

        sb.append("<div class=\"section-title\">II - EXÉCUTION ET MODALITÉS DE PAIEMENT</div>\n")
          .append("<table class=\"data tranches\">\n")
          .append("<thead><tr>")
          .append("<th class=\"c-pay\">Payée</th>")
          .append("<th class=\"c-desc\">Description</th>")
          .append("<th class=\"c-ref\">Référence</th>")
          .append("<th class=\"c-taux\">Taux</th>")
          .append("<th class=\"c-mnt\">Montant brut</th>")
          .append("<th class=\"c-mnt\">Montant net</th>")
          .append("<th class=\"c-mnt\">Acompte</th>")
          .append("<th class=\"c-mnt\">Retenue garantie</th>")
          .append("</tr></thead>\n")
          .append("<tbody>\n");

        if (tranches.isEmpty()) {
            sb.append("<tr><td colspan=\"8\">Aucune tranche enregistrée</td></tr>\n");
        } else {
            for (ContratTranche t : tranches) {
                if (t == null) continue;

                double pct = t.getPourcentage();
                double brut = pct / 100.0 * coutTotal;
                double acompte = brut * tauxAcompte;
                double garantie = brut * tauxGarantie;
                double net = brut - acompte - garantie;

                boolean validee = validees.getOrDefault(t.getNumero(), false);
                double paye = Math.min(brut, resoudreMontantPaye(contrat, t, montantsPayes));
                boolean partiellementPayee = !validee && paye > 0.005 && paye < brut - 0.005;
                boolean payeeComplete = validee || (brut > 0 && paye >= brut - 0.005);

                String rowClass = payeeComplete ? "tranche-ok"
                        : (partiellementPayee ? "tranche-partial" : "tranche-pending");

                String badgeEtat;
                if (payeeComplete) {
                    badgeEtat = "<span class=\"oui\">Oui</span>";
                } else if (partiellementPayee) {
                    double reste = Math.max(0.0, brut - paye);
                    badgeEtat = "<span class=\"partiel\">Partiel</span>"
                            + "<div class=\"detail-partiel\">Payé : " + df.format(paye) + "</div>"
                            + "<div class=\"detail-partiel\">Reste : " + df.format(reste) + "</div>";
                } else {
                    badgeEtat = "<span class=\"non\">Non</span>";
                }

                sb.append("<tr class=\"").append(rowClass).append("\">")
                  .append("<td>").append(badgeEtat).append("</td>")
                  .append("<td class=\"gauche\">").append(echapper(t.getDescription())).append("</td>")
                  .append("<td class=\"gauche\">").append(echapper(t.getReference())).append("</td>")
                  .append("<td>").append(formaterPourcentage(pct)).append("</td>")
                  .append("<td>").append(df.format(brut)).append("</td>")
                  .append("<td>").append(df.format(net)).append("</td>")
                  .append("<td>").append(df.format(acompte)).append("</td>")
                  .append("<td>").append(df.format(garantie)).append("</td>")
                  .append("</tr>\n");
            }
        }

        sb.append("</tbody>\n")
          .append("</table>\n")
          .append("<div class=\"execution\">Avancement global : <strong>")
          .append(formaterPourcentage(pourcentageExecution))
          .append("</strong></div>\n");
    }

    private static double resoudreMontantPaye(Contrat contrat,
                                               ContratTranche tranche,
                                               Map<Integer, Long> montantsPayes) {
        if (montantsPayes != null && montantsPayes.containsKey(tranche.getNumero())) {
            Long val = montantsPayes.get(tranche.getNumero());
            return val != null && val > 0 ? val.doubleValue() : 0.0;
        }

        try {
            var method = tranche.getClass().getMethod("getMontantPaye");
            Object res = method.invoke(tranche);
            if (res instanceof Number num) {
                return Math.max(0.0, num.doubleValue());
            }
        } catch (ReflectiveOperationException ignored) {
            // Pas de getter sur ContratTranche
        }

        try {
            var getTranches = contrat.getClass().getMethod("getTranches");
            Object liste = getTranches.invoke(contrat);
            if (liste instanceof Iterable<?> it) {
                for (Object item : it) {
                    if (item == null) continue;
                    var getNum = item.getClass().getMethod("getNumero");
                    Object numObj = getNum.invoke(item);
                    if (numObj instanceof Integer num && num == tranche.getNumero()) {
                        var getPaye = item.getClass().getMethod("getMontantPaye");
                        Object payeObj = getPaye.invoke(item);
                        if (payeObj instanceof Number payeNum) {
                            return Math.max(0.0, payeNum.doubleValue());
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // Modèle inchangé
        }

        return 0.0;
    }

    private static void appendSectionIII(StringBuilder sb, List<Object[]> supportsOrdonnes) {
        sb.append("<div class=\"section-title\">III - DOCUMENTS DE RÉFÉRENCE</div>\n")
          .append("<table class=\"supports\">\n");

        for (Object[] s : supportsOrdonnes) {
            String nom = (String) s[0];
            boolean verifie = Boolean.TRUE.equals(s[1]);
            sb.append("<tr>")
              .append("<td class=\"sbox\"><span class=\"box").append(verifie ? " on" : "").append("\"></span></td>")
              .append("<td>").append(echapper(nom)).append("</td>")
              .append("<td class=\"sstat\">")
              .append(verifie
                      ? "<span class=\"oui\">Vérifié</span>"
                      : "<span class=\"non\">Non vérifié</span>")
              .append("</td>")
              .append("</tr>\n");
        }

        sb.append("</table>\n");
    }

    private static List<Object[]> construireSupports(List<Object[]> supports) {
        Map<String, Boolean> map = new HashMap<>();
        for (Object[] row : supports) {
            if (row == null || row.length < 2 || row[1] == null) continue;
            map.put(row[1].toString().trim().toLowerCase(Locale.ROOT),
                    Boolean.TRUE.equals(row[0]));
        }

        List<Object[]> result = new ArrayList<>();
        for (String def : SUPPORTS_DEFAUT) {
            result.add(new Object[]{def, map.getOrDefault(def.toLowerCase(Locale.ROOT), false)});
        }

        for (Object[] row : supports) {
            if (row == null || row.length < 2 || row[1] == null) continue;
            String nom = row[1].toString().trim();
            boolean estDefaut = false;
            for (String def : SUPPORTS_DEFAUT) {
                if (def.equalsIgnoreCase(nom)) { estDefaut = true; break; }
            }
            if (!estDefaut) {
                result.add(new Object[]{nom, Boolean.TRUE.equals(row[0])});
            }
        }
        return result;
    }

    private static void appendPied(StringBuilder sb, User technicien) {
        if (technicien != null) {
            String nom = echapper(technicien.getPrenom()) + " " + echapper(technicien.getNom());
            if (nom.trim().isEmpty()) {
                nom = echapper(technicien.getEmail());
            }
            String poste = echapper(technicien.getPoste());
            if (!poste.isEmpty()) {
                nom += " (" + poste + ")";
            }
            sb.append("<div class=\"mention-tech\">Imprimé par : ").append(nom).append("</div>\n");
        }
    }

    private static void appendCss(StringBuilder sb, boolean pourPdf) {
        sb.append("""
            @page{size:A4 portrait;margin:0;}

            *{margin:0;padding:0;}
            html,body{margin:0;padding:0;}
            body{font-family:'Times New Roman',Times,Georgia,serif;font-size:10pt;color:#1f2937;}

            .document-sheet{
                position:relative;
                width:186mm;
                height:270mm;
                margin:0 auto;
                padding:10mm 12mm;
                background:#ffffff;
            }

            /* ---------- En-tête ---------- */
            table.doc-header{width:100%;border-collapse:collapse;}
            table.doc-header td{vertical-align:middle;padding:0;}
            td.logo-cell{width:24mm;}
            td.logo-cell.droite{text-align:right;}
            img.logo-haiti{width:20mm;height:20mm;}
            .logo-fallback{width:20mm;height:20mm;border:0.3mm dashed #999999;text-align:center;font-size:8pt;color:#666666;}
            td.header-center{text-align:center;}
            .institution{font-size:12pt;font-weight:bold;letter-spacing:0.4pt;color:#7f1d1d;}
            .ministere{font-size:9.5pt;font-weight:bold;color:#111827;margin-top:0.8mm;}
            .dg-budget{font-size:9pt;font-weight:bold;color:#111827;margin-top:0.4mm;}
            .institution-sub{font-size:8.5pt;color:#4b5563;margin-top:0.4mm;}
            .doc-title{font-size:17pt;font-weight:bold;letter-spacing:2pt;color:#111827;margin-top:2mm;}
            .doc-date{font-size:8.5pt;color:#4b5563;margin-top:0.8mm;}
            .doc-separator{border-top:0.4mm solid #9ca3af;margin:3mm 0 1mm 0;}

            /* ---------- Titres de section ---------- */
            .section-title{
                font-size:11pt;font-weight:bold;color:#7f1d1d;text-align:center;
                border-bottom:0.3mm solid #fecaca;
                padding-bottom:0.8mm;margin:4mm 0 2mm 0;
            }
            .sous-titre{font-size:9pt;font-weight:bold;color:#7f1d1d;text-align:center;margin:3mm 0 1mm 0;}

            /* ---------- Parties ---------- */
            table.parties{width:100%;border-collapse:collapse;table-layout:fixed;}
            table.parties td{vertical-align:middle;}
            td.party{width:44%;text-align:center;padding:1mm 2mm;border:0.2mm solid #e5e7eb;background:#fafafa;}
            td.party-vs{width:12%;text-align:center;font-weight:bold;color:#b91c1c;}
            .party-role{font-size:7pt;font-weight:bold;color:#6b7280;text-transform:uppercase;}
            .party-name{font-size:10pt;font-weight:bold;margin-top:0.6mm;word-wrap:break-word;}

            /* ---------- Objet ---------- */
            .objet-bloc{margin-top:2mm;}
            .info-label{font-size:7pt;font-weight:bold;color:#6b7280;text-transform:uppercase;}
            .objet{font-size:10pt;text-align:justify;line-height:1.35;margin-top:0.6mm;}

            /* ---------- Grille d'informations ---------- */
            table.grille{width:100%;border-collapse:collapse;table-layout:fixed;margin-top:2mm;}
            table.grille td{width:33.33%;padding:1.2mm 2mm;border-bottom:0.2mm solid #e5e7eb;vertical-align:top;}
            .info-value{font-size:10pt;margin-top:0.5mm;word-wrap:break-word;}
            .info-value.fort{font-weight:bold;color:#7f1d1d;}

            /* ---------- Tableaux de données ---------- */
            table.data{width:100%;border-collapse:collapse;table-layout:fixed;border:0.2mm solid #d1d5db;}
            table.data th{background:#fef2f2;color:#7f1d1d;padding:1.5mm 1mm;font-size:7.5pt;font-weight:bold;text-align:center;border:0.2mm solid #d1d5db;}
            table.data td{padding:1.3mm 1mm;font-size:8pt;text-align:center;border:0.2mm solid #d1d5db;word-wrap:break-word;}
            table.data td.gauche{text-align:left;padding-left:1.5mm;}
            table.data td.gras{font-weight:bold;}
            th.c-pay{width:8%;}
            th.c-desc{width:24%;}
            th.c-ref{width:14%;}
            th.c-taux{width:8%;}
            th.c-mnt{width:11.5%;}
            tr.tranche-ok td{background:#f0fdf4;}
            tr.tranche-partial td{background:#fff7ed;}
            tr.tranche-pending td{background:#fffbeb;}
            .execution{font-size:9pt;margin-top:1.5mm;text-align:right;}

            .oui{color:#15803d;font-weight:bold;}
            .partiel{color:#b45309;font-weight:bold;}
            .non{color:#b91c1c;font-weight:bold;}
            .detail-partiel{font-size:6.5pt;color:#92400e;line-height:1.25;margin-top:0.3mm;}

            /* ---------- Documents de référence ---------- */
            table.supports{width:100%;border-collapse:collapse;}
            table.supports td{padding:1.2mm 2mm;font-size:9pt;border-bottom:0.2mm solid #f3f4f6;vertical-align:middle;}
            td.sbox{width:7mm;}
            td.sstat{width:26mm;text-align:right;font-size:8pt;}
            .box{display:inline-block;width:3mm;height:3mm;border:0.3mm solid #6b7280;}
            .box.on{background:#15803d;border-color:#15803d;}

            /* ---------- Imprimé par ---------- */
            .mention-tech{margin-top:6mm;font-size:8pt;color:#6b7280;text-align:right;font-style:italic;}

            /* ---------- Adresse (bas de page) ---------- */
            .doc-address{
                position:absolute;left:12mm;right:12mm;bottom:8mm;
                border-top:0.2mm solid #e5e7eb;padding-top:2mm;
                text-align:center;font-size:8pt;color:#6b7280;
            }

            /* ---------- Densité automatique ---------- */
            .dense1 .section-title{margin:3mm 0 1.5mm 0;font-size:10.5pt;}
            .dense1 table.grille td{padding:0.9mm 2mm;}
            .dense1 .info-value,.dense1 .objet{font-size:9.5pt;}
            .dense1 table.data td{padding:1mm 0.8mm;font-size:7.5pt;}
            .dense1 table.supports td{padding:0.8mm 2mm;font-size:8.5pt;}
            .dense1 .mention-tech{margin-top:4mm;}

            .dense2 .section-title{margin:2.5mm 0 1mm 0;font-size:10pt;}
            .dense2 .doc-title{font-size:15pt;margin-top:1mm;}
            .dense2 img.logo-haiti,.dense2 .logo-fallback{width:16mm;height:16mm;}
            .dense2 td.logo-cell{width:20mm;}
            .dense2 table.grille td{padding:0.6mm 2mm;}
            .dense2 .info-value,.dense2 .objet{font-size:9pt;}
            .dense2 table.data th{padding:0.9mm 0.8mm;font-size:7pt;}
            .dense2 table.data td{padding:0.7mm 0.8mm;font-size:7pt;}
            .dense2 table.supports td{padding:0.5mm 2mm;font-size:8pt;}
            .dense2 .mention-tech{margin-top:2mm;}

            /* ---------- Écran (aperçu navigateur) ---------- */
            @media screen{
                body{background:#f0f2f5;padding:15px;}
                .document-sheet{border:1px solid #e5e7eb;box-shadow:0 4px 20px rgba(0,0,0,0.08);}
            }

            /* ---------- Impression ---------- */
            @media print{
                html,body{background:#ffffff;margin:0;padding:0;}
                .document-sheet{margin:0;border:0;box-shadow:none;page-break-inside:avoid;page-break-after:avoid;}
                tr{page-break-inside:avoid;}
                *{-webkit-print-color-adjust:exact;print-color-adjust:exact;}
            }
            """);

        if (pourPdf) {
            sb.append("body{font-family:'Times New Roman',Times,serif;}\n");
        }
    }


    private static void cellule(StringBuilder sb, String label, String valeur, boolean fort) {
        sb.append("<td>")
          .append("<div class=\"info-label\">").append(echapper(label)).append("</div>")
          .append("<div class=\"info-value").append(fort ? " fort" : "").append("\">")
          .append(echapper(valeur))
          .append("</div></td>");
    }

    private static String formaterPourcentage(double pct) {
        if (pct == Math.floor(pct)) return String.format(Locale.FRANCE, "%.0f %%", pct);
        return String.format(Locale.FRANCE, "%.2f %%", pct);
    }

    private static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
