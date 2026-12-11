import java.util.List;


final class UIFormulaireLoadtzChamps {

    private UIFormulaireLoadtzChamps() {}

    static void champTexte(StringBuilder sb, String name, String label,
                           String value, boolean required, String placeholder) {
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"").append(esc(name)).append("\">")
          .append(esc(label));
        if (required) sb.append(" <span class=\"req\">*</span>");
        sb.append("</label>");
        sb.append("<input type=\"text\" id=\"").append(esc(name))
          .append("\" name=\"").append(esc(name))
          .append("\" value=\"").append(esc(NullSafe.str(value))).append("\"");
        if (required) sb.append(" required");
        if (placeholder != null) {
            sb.append(" placeholder=\"").append(esc(placeholder)).append("\"");
        }
        sb.append(">");
        sb.append("</div>");
    }

    static void tableProjetsPip(StringBuilder sb,
                                List<FicheRetourFormContext.ProjetPipOption> projets,
                                String projetCourant) {
        sb.append("<div class=\"form-group span-2\">");
        sb.append("<label>Code / Projet PIP <span class=\"req\">*</span> ")
          .append("<span class=\"auto-badge\">multi-sélection</span></label>");

        sb.append("<input type=\"hidden\" id=\"projetId\" name=\"projetId\" value=\"")
          .append(esc(NullSafe.str(projetCourant))).append("\">");
        sb.append("<input type=\"hidden\" id=\"libelleProjet\" name=\"libelleProjet\" value=\"\">");

        sb.append("<div class=\"pip-multi-wrapper\">");

        sb.append("<div class=\"pip-actions\">");
        sb.append("<button type=\"button\" class=\"btn-mini\" ")
          .append("onclick=\"pipToutCocher(true)\">✔ Tout cocher</button>");
        sb.append("<button type=\"button\" class=\"btn-mini\" ")
          .append("onclick=\"pipToutCocher(false)\">✖ Tout décocher</button>");
        sb.append("<span class=\"pip-count\" id=\"pipCount\">0 projet sélectionné</span>");
        sb.append("</div>");

        sb.append("<table class=\"pip-table\">");
        sb.append("<thead><tr>");
        sb.append("<th style=\"width:40px;\">")
          .append("<input type=\"checkbox\" id=\"pipCheckAll\" ")
          .append("onchange=\"pipToutCocher(this.checked)\">")
          .append("</th>");
        sb.append("<th>Projet ID</th>");
        sb.append("<th>Libellé</th>");
        sb.append("</tr></thead>");
        sb.append("<tbody id=\"pipTbody\">");

        if (projets != null && !projets.isEmpty()) {
            for (FicheRetourFormContext.ProjetPipOption p : projets) {
                String pid = p.getProjetId();
                boolean checked = (projetCourant != null && projetCourant.equals(pid));
                sb.append("<tr class=\"pip-row").append(checked ? " pip-row-active" : "").append("\">");
                sb.append("<td><input type=\"checkbox\" class=\"pip-checkbox\" ")
                  .append("value=\"").append(esc(pid)).append("\" ")
                  .append(checked ? "checked " : "")
                  .append("onchange=\"pipOnCheckboxChange(this)\"></td>");
                sb.append("<td><span class=\"code-cell\">").append(esc(pid)).append("</span></td>");
                sb.append("<td>").append(esc(NullSafe.str(p.getLibelle()))).append("</td>");
                sb.append("</tr>");
            }
        } else {
            sb.append("<tr><td colspan=\"3\" class=\"pip-empty\">")
              .append("Veuillez d'abord sélectionner une entité.")
              .append("</td></tr>");
        }

        sb.append("</tbody></table>");
        sb.append("</div>");
        sb.append("</div>");
    }

    static void selectEntite(StringBuilder sb, String current) {
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"entite\">Entité <span class=\"req\">*</span></label>");
        sb.append("<select id=\"entite\" name=\"entite\" required>");
        sb.append("<option value=\"\">-- Sélectionner --</option>");
        for (String code : Constantes.SIGLE_DEFINITIONS.keySet()) {
            String libelle = Constantes.SIGLE_DEFINITIONS.get(code);
            boolean sel = libelle.equals(current) || code.equals(current);
            sb.append("<option value=\"").append(esc(libelle)).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(libelle)).append("</option>");
        }
        sb.append("</select>");
        sb.append("</div>");
    }

    static void selectAnneeFiscale(StringBuilder sb, List<String> exercices, String current) {
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"anneeFiscale\">Année fiscale <span class=\"req\">*</span></label>");
        sb.append("<select id=\"anneeFiscale\" name=\"anneeFiscale\" required>");
        sb.append("<option value=\"\">-- Sélectionner --</option>");
        if (exercices != null) {
            for (String ex : exercices) {
                if (ex == null || ex.isBlank()) continue;
                boolean sel = ex.equals(current);
                sb.append("<option value=\"").append(esc(ex)).append("\"")
                  .append(sel ? " selected" : "").append(">")
                  .append(esc(ex)).append("</option>");
            }
        }
        sb.append("</select>");
        sb.append("</div>");
    }

    static void selectTypeBudget(StringBuilder sb, String current) {
        String[][] types = {
            {"", "-- Sélectionner --"},
            {"BUDGET_INITIAL", "Budget Initial"},
            {"BUDGET_RECTIFICATIF", "Budget Rectificatif"},
            {"BUDGET_RECONDUIT", "Budget Reconduit"},
            {"AUTRE", "Autre"}
        };
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"typeBudget\">Type de budget</label>");
        sb.append("<select id=\"typeBudget\" name=\"typeBudget\">");
        for (String[] t : types) {
            boolean sel = t[0].equals(current);
            sb.append("<option value=\"").append(esc(t[0])).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(t[1])).append("</option>");
        }
        sb.append("</select>");
        sb.append("</div>");
    }

    static void selectTypeFiop(StringBuilder sb, String current) {
        String[][] types = {
            {"", "-- Sélectionner --"},
            {"INITIAL", "FIOP Initial"},
            {"RECTIFIEE", "FIOP Rectifiée"},
            {"REAMENAGEE", "FIOP Réaménagée"}
        };
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"typeFiop\">Type de FIOP</label>");
        sb.append("<select id=\"typeFiop\" name=\"typeFiop\" onchange=\"onFiopChange(this)\">");
        for (String[] t : types) {
            boolean sel = t[0].equals(current);
            sb.append("<option value=\"").append(esc(t[0])).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(t[1])).append("</option>");
        }
        sb.append("</select>");
        sb.append("</div>");
    }

    static void selectTypeFichier(StringBuilder sb, String current) {
        String[][] types = {
            {"FACTURE", "Facture"}, {"CONTRAT", "Contrat"}, {"RAPPORT", "Rapport"},
            {"DEVIS", "Devis"}, {"BON_COMMANDE", "Bon de commande"}, {"AUTRE", "Autre"}
        };
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"typeFichier\">Type de fichier <span class=\"req\">*</span></label>");
        sb.append("<select id=\"typeFichier\" name=\"typeFichier\" required>");
        sb.append("<option value=\"\">-- Sélectionner --</option>");
        for (String[] t : types) {
            boolean sel = t[0].equals(current);
            sb.append("<option value=\"").append(esc(t[0])).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(t[1])).append("</option>");
        }
        sb.append("</select>");
        sb.append("</div>");
    }

    static void selectSens(StringBuilder sb, String current) {
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"sens\">Sens du Fichier <span class=\"req\">*</span></label>");
        sb.append("<select id=\"sens\" name=\"sens\" required>");
        boolean envoi = "ENVOI".equalsIgnoreCase(current) || current == null;
        sb.append("<option value=\"ENVOI\"").append(envoi ? " selected" : "")
          .append(">📤 Envoi</option>");
        sb.append("<option value=\"RECEPTION\"").append(!envoi ? " selected" : "")
          .append(">📥 Réception</option>");
        sb.append("</select>");
        sb.append("</div>");
    }

    static void selectStatut(StringBuilder sb, String current) {
        String[][] statuts = {
            {"EN_ATTENTE", "En attente"}, {"TRAITE", "Traité"},
            {"ERREUR", "Erreur"}, {"ANNULE", "Annulé"}
        };
        sb.append("<div class=\"form-group\">");
        sb.append("<label for=\"statut\">Statut</label>");
        sb.append("<select id=\"statut\" name=\"statut\">");
        for (String[] s : statuts) {
            boolean sel = s[0].equals(current);
            sb.append("<option value=\"").append(esc(s[0])).append("\"")
              .append(sel ? " selected" : "").append(">")
              .append(esc(s[1])).append("</option>");
        }
        sb.append("</select>");
        sb.append("</div>");
    }

 
    static String esc(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&'  -> out.append("&amp;");
                case '<'  -> out.append("&lt;");
                case '>'  -> out.append("&gt;");
                case '"'  -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default   -> out.append(c);
            }
        }
        return out.toString();
    }

    static String escJs(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '\'' -> out.append("\\'");
                case '"'  -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '<'  -> out.append("\\u003C");
                case '>'  -> out.append("\\u003E");
                case '&'  -> out.append("\\u0026");
                case '\u2028' -> out.append("\\u2028");
                case '\u2029' -> out.append("\\u2029");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04X", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }
}