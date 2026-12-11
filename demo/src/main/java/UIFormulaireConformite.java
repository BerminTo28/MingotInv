import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UIFormulaireConformite {

    public static String generateHTML(GuideConformite guide,
                                      List<String> exercices,
                                      List<Investissement> investissements,
                                      String csrfToken,
                                      String contextPath,
                                      boolean canDelete,
                                      ThemeDefined theme) {
        if (theme == null) theme = ThemeDefined.parDefaut();
        boolean modeModification = (guide != null
                && guide.getId() != null
                && !guide.getId().isBlank());
        GuideConformite g = (guide != null) ? guide : new GuideConformite();
        ThemeConfig.Mode mode = theme.getMode() != null ? theme.getMode() : ThemeConfig.Mode.LIGHT;

        String titre = modeModification
                ? "Modifier un guide de conformité"
                : "Nouveau guide de conformité";

        exercices = NullSafe.list(exercices);
        investissements = NullSafe.list(investissements);

        if (contextPath == null) contextPath = "";

        // ==================== VALEURS ACTUELLES ====================
        int    alineaActuel     = modeModification ? g.getAlinea() : 0;
        int    articleActuel    = modeModification ? g.getArticle() : 0;
        String nomAlineaActuel  = modeModification ? NullSafe.str(g.getNomAlinea()) : "";

        String articleLibelleActuel = "";
        if (articleActuel > 0) {
            Map<Integer, String> articles = Constantes.ARTICLES != null
                    ? Constantes.ARTICLES : new LinkedHashMap<>();
            articleLibelleActuel = NullSafe.str(articles.get(articleActuel));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"fr\" data-theme=\"").append(mode.name().toLowerCase()).append("\"><head>");
        sb.append("<meta charset=\"UTF-8\">");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        sb.append("<meta name=\"robots\" content=\"noindex, nofollow\">");
        sb.append("<meta http-equiv=\"X-Content-Type-Options\" content=\"nosniff\">");
        sb.append("<meta http-equiv=\"Referrer-Policy\" content=\"no-referrer\">");
        sb.append("<title>").append(echapper(titre)).append(" - DASIP</title>");
        sb.append("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        sb.append("<style>").append(UIFormulaireConformiteRessources.getStyles(theme)).append("</style>");
        sb.append("</head><body>");

        sb.append("<div class=\"app-container\">");

        sb.append("<form method=\"POST\" action=\"")
          .append(echapper(contextPath)).append("/admin/guide-conformite\" ")
          .append("id=\"guideForm\" accept-charset=\"UTF-8\" class=\"fiche-form-wrapper\">");

        sb.append("<input type=\"hidden\" name=\"csrfToken\" value=\"")
          .append(echapper(NullSafe.str(csrfToken))).append("\">");

        if (modeModification && g.getId() != null) {
            sb.append("<input type=\"hidden\" name=\"id\" value=\"")
              .append(echapper(NullSafe.str(g.getId()))).append("\">");
        }

        sb.append("<div class=\"section\">");
        sb.append("<div class=\"section-header\">");
        sb.append("<div class=\"section-title-group\">");
        sb.append("<h2>📋 ").append(echapper(titre)).append("</h2>");
        sb.append("</div>");
        sb.append("<div class=\"header-actions\">");
        sb.append("<a href=\"").append(echapper(contextPath)).append("/admin/guide-conformite/list\" class=\"btn btn-ghost\">← Retour à la liste</a>");
        sb.append("</div>");
        sb.append("</div>");

        sb.append("<div class=\"section-body\">");

        // ==================== EN-TÊTE DYNAMIQUE ====================
        sb.append("<div class=\"fiche-entete-dynamique\">");
        sb.append("<h2 class=\"dyn-titre\">FICHE D'ANALYSE ET DE CONTRÔLE DE CONFORMITÉ</h2>");

        sb.append("<h3 class=\"dyn-article\" id=\"articleTitre\">");
        if (articleActuel > 0) {
            sb.append("ARTICLE ").append(articleActuel);
            if (!articleLibelleActuel.isEmpty()) {
                sb.append(" - ").append(echapper(articleLibelleActuel));
            }
        } else {
            sb.append("ARTICLE - À saisir");
        }
        sb.append("</h3>");

        sb.append("<h4 class=\"dyn-alinea\" id=\"alineaTitre\">");
        if (alineaActuel > 0) {
            sb.append("ALINÉA ").append(alineaActuel);
            if (!nomAlineaActuel.isEmpty()) {
                sb.append(" - ").append(echapper(nomAlineaActuel));
            }
        } else {
            sb.append("ALINÉA - À saisir");
        }
        sb.append("</h4>");
        sb.append("</div>");

        // ==================== IDENTIFICATION ====================
        sb.append("<div class=\"form-section-title\">Identification du dossier</div>");
        sb.append("<table class=\"info-table\">");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Exercice budgétaire</td>");
        sb.append("<td class=\"value\">");
        sb.append("<select name=\"exerciceFiscal\" id=\"exerciceFiscal\" required>");
        sb.append("<option value=\"\">-- Sélectionner --</option>");
        for (String ex : exercices) {
            if (ex == null) continue;
            String selected = modeModification && ex.equals(NullSafe.str(g.getExerciceFiscal()))
                    ? " selected" : "";
            sb.append("<option value=\"").append(echapper(ex)).append("\"").append(selected).append(">");
            sb.append(echapper(ex)).append("</option>");
        }
        sb.append("</select></td>");
        sb.append("<td class=\"label\">N° de réquisition</td>");
        sb.append("<td class=\"value\"><input type=\"text\" id=\"numeroRequisition\" name=\"numeroRequisition\" required ")
          .append("oninput=\"verifierMinistereRequisition()\" value=\"")
          .append(echapper(modeModification ? NullSafe.str(g.getNumeroRequisition()) : "")).append("\"></td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Montant (Gdes)</td>");
        sb.append("<td class=\"value\"><input type=\"text\" name=\"montant\" value=\"")
          .append(echapper(modeModification ? String.valueOf(g.getMontant()) : "")).append("\"></td>");
        sb.append("<td class=\"label\">Institution</td>");
        sb.append("<td class=\"value\">");
        String entiteActuelle = modeModification ? NullSafe.str(g.getEntite()) : "";
        sb.append("<input type=\"text\" id=\"entiteDisplay\" readonly aria-readonly=\"true\" value=\"")
          .append(echapper(entiteActuelle)).append("\">");
        sb.append("<input type=\"hidden\" name=\"entite\" id=\"entite\" value=\"")
          .append(echapper(entiteActuelle)).append("\">");
        sb.append("<div id=\"ministereWarning\" class=\"field-warning\" role=\"alert\" ")
          .append("aria-live=\"assertive\" hidden></div>");
        sb.append("</td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Bénéficiaire</td>");
        sb.append("<td class=\"value\"><input type=\"text\" name=\"beneficiaire\" value=\"")
          .append(echapper(modeModification ? NullSafe.str(g.getBeneficiaire()) : "")).append("\"></td>");
        sb.append("<td class=\"label\">NIF / Matricule fiscal</td>");
        sb.append("<td class=\"value\"><input type=\"text\" name=\"matriculeFiscal\" value=\"")
          .append(echapper(modeModification ? NullSafe.str(g.getMatriculeFiscal()) : "")).append("\"></td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Code / Projet PIP</td>");
        sb.append("<td class=\"value\" colspan=\"3\">");
        sb.append("<select name=\"projetId\" id=\"projetId\" required ")
          .append("onchange=\"remplirLibelle(); verifierMinistereRequisition()\">");
        sb.append("<option value=\"\">-- Sélectionner --</option>");

        Map<String, String> projetsUniques = new LinkedHashMap<>();
        for (Investissement inv : investissements) {
            if (inv == null) continue;
            String projetId = inv.getProjetId();
            if (projetId == null || projetId.isBlank()) continue;
            String activite = NullSafe.str(inv.getLibelle());
            projetsUniques.putIfAbsent(projetId, activite);
        }

        for (Map.Entry<String, String> entry : projetsUniques.entrySet()) {
            if (entry == null) continue;
            String projetId = entry.getKey();
            String activite = NullSafe.str(entry.getValue());
            String selected = modeModification && projetId.equals(NullSafe.str(g.getProjetId()))
                    ? " selected" : "";
            sb.append("<option value=\"").append(echapper(projetId))
              .append("\" data-libelle=\"").append(echapper(activite))
              .append("\"").append(selected).append(">");
            sb.append(echapper(projetId)).append(" - ").append(echapper(activite)).append("</option>");
        }
        sb.append("</select></td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Libellé (automatique)</td>");
        sb.append("<td class=\"value\" colspan=\"3\">");
        sb.append("<input type=\"text\" name=\"libelle\" id=\"libelle\" readonly value=\"")
          .append(echapper(modeModification ? NullSafe.str(g.getLibelle()) : "")).append("\">");
        sb.append("</td></tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Motif</td>");
        sb.append("<td class=\"value\" colspan=\"3\">");
        sb.append("<input type=\"text\" name=\"motif\" value=\"")
          .append(echapper(modeModification ? NullSafe.str(g.getMotif()) : "")).append("\">");
        sb.append("</td></tr>");

        sb.append("</table>");

        // ==================== ALINÉA ====================
        sb.append("<div class=\"form-section-title\">Paramètres de l'alinéa</div>");
        sb.append("<table class=\"info-table\">");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Numéro de l'article *</td>");
        sb.append("<td class=\"value\"><input type=\"number\" name=\"article\" id=\"articleInput\" required min=\"1\" max=\"9\" value=\"")
          .append(articleActuel > 0 ? articleActuel : "").append("\" oninput=\"mettreAJourEntete()\" onchange=\"mettreAJourEntete()\"></td>");
        sb.append("<td class=\"label\">Nom de l'article (auto)</td>");
        sb.append("<td class=\"value\"><input type=\"text\" id=\"nomArticleInput\" readonly value=\"")
          .append(echapper(articleLibelleActuel)).append("\"></td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Numéro de l'alinéa *</td>");
        sb.append("<td class=\"value\"><input type=\"number\" name=\"alinea\" id=\"alineaInput\" required min=\"100\" max=\"999\" value=\"")
          .append(alineaActuel > 0 ? alineaActuel : "").append("\" oninput=\"mettreAJourEntete()\" onchange=\"mettreAJourEntete()\"></td>");
        sb.append("<td class=\"label\">Nom de l'alinéa *</td>");
        sb.append("<td class=\"value\"><input type=\"text\" name=\"nomAlinea\" id=\"nomAlineaInput\" required value=\"")
          .append(echapper(nomAlineaActuel)).append("\" oninput=\"mettreAJourEntete()\"></td>");
        sb.append("</tr>");

        sb.append("<tr>");
        sb.append("<td class=\"label\">Étape SYSDEP</td>");
        sb.append("<td class=\"value\" colspan=\"3\">");
        sb.append("<div class=\"radio-row\">");
        int etapeActuelle = modeModification ? g.getEtapeId() : Constantes.ETAPE_TRANSFERT;
        int[] etapes = {
            Constantes.ETAPE_SAISIE, Constantes.ETAPE_VERIFICATION, Constantes.ETAPE_TRANSFERT,
            Constantes.ETAPE_AUTORISATION, Constantes.ETAPE_COMPTABILISATION, Constantes.ETAPE_TRAITEMENT
        };
        for (int etape : etapes) {
            String libelleEtape = NullSafe.str(Constantes.getEtapeLibelle(etape));
            sb.append("<label><input type=\"radio\" name=\"etapeId\" value=\"").append(etape).append("\"")
              .append(etapeActuelle == etape ? " checked" : "").append("> ")
              .append(etape).append(" - ").append(echapper(libelleEtape)).append("</label>");
        }
        sb.append("</div></td></tr>");

        sb.append("</table>");

        // ==================== TYPE D'AUTORISATION ====================
        sb.append("<div class=\"form-section-title\">Type d'autorisation</div>");
        sb.append("<div class=\"radio-row\" style=\"margin-bottom:12px;\">");
        boolean surFacture = modeModification && Boolean.TRUE.equals(g.isDemandeSurFacture());
        boolean surMarche  = !modeModification || Boolean.TRUE.equals(g.isDemandeSurMarche());
        sb.append("<label><input type=\"radio\" name=\"typeAutorisation\" value=\"FACTURE\"")
          .append(surFacture ? " checked" : "").append("> Demande d'autorisation sur facture</label>");
        sb.append("<label><input type=\"radio\" name=\"typeAutorisation\" value=\"MARCHE\"")
          .append(surMarche ? " checked" : "").append("> Demande d'autorisation sur marché</label>");
        sb.append("</div>");

        // ==================== PIÈCES JUSTIFICATIVES ====================
        sb.append(UIFormulaireConformitePieces.genererSectionPieces(g, modeModification));

        // ==================== CONCLUSION ====================
        sb.append("<div class=\"form-section-title\">Conclusion</div>");
        String conclusion = modeModification ? NullSafe.str(g.getConclusion(), "RESERVES") : "RESERVES";
        sb.append("<div class=\"radio-row\" style=\"margin-bottom:12px;\">");
        sb.append("<label><input type=\"radio\" name=\"conclusion\" value=\"OUI\"").append("OUI".equals(conclusion) ? " checked" : "").append("> Oui</label>");
        sb.append("<label><input type=\"radio\" name=\"conclusion\" value=\"NON\"").append("NON".equals(conclusion) ? " checked" : "").append("> Non</label>");
        sb.append("<label><input type=\"radio\" name=\"conclusion\" value=\"RESERVES\"").append("RESERVES".equals(conclusion) ? " checked" : "").append("> Réserves</label>");
        sb.append("</div>");

        String observations = modeModification ? NullSafe.str(g.getObservations()) : "";
        sb.append("<div class=\"remarques-form\">");
        sb.append("<div class=\"remarques-titre\">Observations / motifs de non autorisation ou de réserve :</div>");
        sb.append("<textarea name=\"observations\" rows=\"3\" class=\"remarques-input\">").append(echapper(observations)).append("</textarea>");
        sb.append("</div>");

        // ==================== BOUTONS ====================
        sb.append("<div class=\"form-actions\">");
        sb.append("<button type=\"submit\" name=\"action\" value=\"save\" class=\"btn btn-primary\">💾 Enregistrer</button>");
        sb.append("<a href=\"").append(echapper(contextPath)).append("/admin/guide-conformite/list\" class=\"btn btn-ghost\">✖ Annuler</a>");
        if (modeModification && canDelete) {
            sb.append("<button type=\"button\" class=\"btn btn-ghost\" style=\"color:var(--error);border-color:var(--error);\" onclick=\"supprimerGuide()\">🗑️ Supprimer</button>");
        }
        sb.append("</div>");

        sb.append("</div>"); // .section-body
        sb.append("</div>"); // .section

        sb.append("</form>");

        sb.append("<div class=\"page-footer\">");
        sb.append("<span>Module Conformité</span>");
        sb.append("<span>DASIP — République d'Haïti</span>");
        sb.append("</div>");

        sb.append("</div>"); // .app-container

        sb.append(UIFormulaireConformiteRessources.getScripts());

        sb.append("</body></html>");
        return sb.toString();
    }

    public static String echapper(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String echapperJs(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> sb.append("\\\\");
                case '\'' -> sb.append("\\'");
                case '"'  -> sb.append("\\\"");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '<'  -> sb.append("\\u003C");
                case '>'  -> sb.append("\\u003E");
                case '&'  -> sb.append("\\u0026");
                case '\u2028' -> sb.append("\\u2028");
                case '\u2029' -> sb.append("\\u2029");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04X", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }
}