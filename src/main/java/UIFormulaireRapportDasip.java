
import java.util.List;


public final class UIFormulaireRapportDasip {

    private UIFormulaireRapportDasip() {
        
    }


  public static String render(
            String userEmail,
            int masqueAcces,
            RapportDasip     rapport,
            String sectionFiltre,
            String flashType,
            String flashMsg,
            String actionUrl,
            ThemeConfig theme,
            ThemeDefined themeDefined,
            boolean nouveauRapport) {

        ThemeConfig tc = (theme != null) ? theme : new ThemeConfig();
        ThemeDefined td = (themeDefined != null) ? themeDefined : ThemeDefined.fromThemeConfig(tc);

        String bg          = couleur(tc, "background", "#f4f8fc");
        String surface     = couleur(tc, "surface", "#ffffff");
        String primary     = couleur(tc, "primary", "#1e3a8a");
        String accent      = couleur(tc, "accent", "#0284c7");
        String danger      = couleur(tc, "error", "#dc2626");
        String textPrimary = couleur(tc, "text-primary", "#0f172a");
        String textMuted   = couleur(tc, "text-secondary", "#475569");
        String border      = couleur(tc, "border", "#cbd5e1");

        boolean canCreate = AccesPermissions.has(masqueAcces, "create");
        boolean canModify = AccesPermissions.has(masqueAcces, "modify");
        boolean canDelete = AccesPermissions.has(masqueAcces, "delete");
        String rapportId = rapport.getId() == null ? "" : rapport.getId().toString();
        StringBuilder sb = new StringBuilder(16384);
        sb.append("<!DOCTYPE html>\n<html lang=\"fr\">\n<head>\n")
          .append("  <meta charset=\"UTF-8\">\n")
          .append("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n")
          .append("  <title>Gestion &amp; Édition du Rapport DASIP ")
          .append(esc(rapport.getExercice())).append("</title>\n")
          .append("  <style>\n")
          .append("    :root {\n")
          .append("      --bg: ").append(esc(bg)).append(";\n")
          .append("      --surface: ").append(esc(surface)).append(";\n")
          .append("      --primary: ").append(esc(primary)).append(";\n")
          .append("      --accent: ").append(esc(accent)).append(";\n")
          .append("      --danger: ").append(esc(danger)).append(";\n")
          .append("      --text: ").append(esc(textPrimary)).append(";\n")
          .append("      --muted: ").append(esc(textMuted)).append(";\n")
          .append("      --border: ").append(esc(border)).append(";\n")
          .append("    }\n")
          .append("    * { box-sizing: border-box; }\n")
          .append("    body {\n")
          .append("      margin: 0; padding: 1rem;\n")
          .append("      background: var(--bg); color: var(--text);\n")
          .append("      font-family: 'Segoe UI', Roboto, Arial, sans-serif;\n")
          .append("      line-height: 1.5;\n")
          .append("    }\n")
          .append("    .container { width: 100%; max-width: none; margin: 0 auto; }\n")
          .append("    .header-card, .card {\n")
          .append("      background: var(--surface);\n")
          .append("      border: 1px solid var(--border);\n")
          .append("      border-radius: 10px;\n")
          .append("      padding: 1.25rem 1.5rem;\n")
          .append("      margin-bottom: 1.25rem;\n")
          .append("      box-shadow: 0 2px 10px rgba(15, 23, 42, 0.06);\n")
          .append("    }\n")
          .append("    .header-card { border-top: 5px solid var(--primary); }\n")
          .append("    .header-top {\n")
          .append("      display: flex; flex-wrap: wrap; justify-content: center; text-align: center;\n")
          .append("      align-items: center; gap: 1rem;\n")
          .append("    }\n")
          .append("    .header-title h1 { margin: 0 0 .25rem 0; font-size: 1.35rem; color: var(--primary); text-align: center; }\n")
          .append("    .header-title p { margin: 0; color: var(--muted); font-size: .92rem; text-align: justify; text-justify: inter-word; }\n")
          .append("    .badges { display: flex; flex-wrap: wrap; gap: .5rem; align-items: center; }\n")
          .append("    .badge {\n")
          .append("      display: inline-block; padding: .28rem .65rem; border-radius: 999px;\n")
          .append("      font-size: .78rem; font-weight: 600;\n")
          .append("      border: 1px solid var(--border); background: var(--bg);\n")
          .append("    }\n")
          .append("    .badge-ok { border-color: var(--accent); color: var(--accent); }\n")
          .append("    .badge-no { border-color: var(--danger); color: var(--danger); opacity: .75; }\n")
          .append("    .flash {\n")
          .append("      padding: .9rem 1.15rem; border-radius: 8px; margin-bottom: 1.25rem;\n")
          .append("      background: var(--surface); border: 1px solid var(--border);\n")
          .append("      font-weight: 500;\n")
          .append("    }\n")
          .append("    .flash-success { border-left: 6px solid var(--accent); }\n")
          .append("    .flash-error { border-left: 6px solid var(--danger); color: var(--danger); }\n")
          .append("    .grid-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1rem; }\n")
          .append("    .grid-4 { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 1rem; }\n")
          .append("    .grid-2 { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 1rem; }\n")
          .append("    @media (max-width: 980px) { .grid-3, .grid-4, .grid-2 { grid-template-columns: 1fr; } }\n")
          .append("    .field { display: flex; flex-direction: column; gap: .35rem; }\n")
          .append("    .field label { font-size: .83rem; font-weight: 600; color: var(--text); }\n")
          .append("    .field input, .field select, .field textarea {\n")
          .append("      width: 100%; padding: .55rem .75rem;\n")
          .append("      border: 1px solid var(--border); border-radius: 6px;\n")
          .append("      background: var(--bg); color: var(--text);\n")
          .append("      font-family: inherit; font-size: .92rem;\n")
          .append("    }\n")
          .append("    .field input:focus, .field select:focus, .field textarea:focus {\n")
          .append("      outline: 2px solid var(--accent); border-color: var(--accent);\n")
          .append("    }\n")
          .append("    .actions-bar {\n")
          .append("      display: flex; flex-wrap: wrap; gap: .75rem;\n")
          .append("      justify-content: flex-end; align-items: center; margin-top: 1rem;\n")
          .append("      padding-top: 1rem; border-top: 1px solid var(--border);\n")
          .append("    }\n")
          .append("    .btn {\n")
          .append("      padding: .58rem 1.1rem; border-radius: 6px; border: none;\n")
          .append("      font-weight: 600; font-size: .9rem; cursor: pointer;\n")
          .append("      text-decoration: none; display: inline-flex; align-items: center; gap: .4rem;\n")
          .append("    }\n")
          .append("    .btn-primary { background: var(--primary); color: #ffffff; }\n")
          .append("    .btn-accent  { background: var(--accent); color: #ffffff; }\n")
          .append("    .btn-danger  { background: var(--danger); color: #ffffff; }\n")
          .append("    .btn-sm { padding: .35rem .65rem; font-size: .8rem; }\n")
          .append("    .section-header {\n")
          .append("      display: flex; flex-wrap: wrap; justify-content: center; align-items: center;\n")
          .append("      text-align: center; gap: .65rem;\n")
          .append("      border-bottom: 2px solid var(--primary); padding-bottom: .5rem; margin-bottom: 1rem;\n")
          .append("    }\n")
          .append("    .section-header h2 {\n")
          .append("      margin: 0; font-size: 1.1rem; color: var(--primary); text-align: center;\n")
          .append("    }\n")
          .append("    .para-item {\n")
          .append("      padding: .85rem 1rem; border: 1px solid var(--border);\n")
          .append("      border-left: 4px solid var(--accent); border-radius: 6px;\n")
          .append("      margin-bottom: .75rem; background: var(--bg);\n")
          .append("    }\n")
          .append("    .para-meta {\n")
          .append("      display: flex; flex-wrap: wrap; justify-content: space-between;\n")
          .append("      align-items: center; gap: .5rem; margin-bottom: .45rem;\n")
          .append("      font-size: .8rem; color: var(--muted);\n")
          .append("    }\n")
          .append("    .para-sub { font-weight: 700; color: var(--primary); margin-bottom: .3rem; text-align: center; }\n")
          .append("    p, .para-text { margin: 0; white-space: pre-line; text-align: justify; text-justify: inter-word; }\n")
          .append("    .inline-forms { display: flex; flex-wrap: wrap; gap: .4rem; }\n")
          .append("    .section-heading-form { display: flex; flex: 1; align-items: center; gap: .5rem; }\n")
          .append("    .section-heading-form input { flex: 1; min-width: 12rem; }\n")
          .append("    .section-actions { display: flex; flex-wrap: wrap; gap: .5rem; align-items: center; }\n")
          .append("    .para-select { width: 100%; padding: .5rem; border: 0; background: transparent; color: inherit; text-align: left; cursor: pointer; }\n")
          .append("    .para-select:hover, .para-select:focus { outline: 2px solid var(--accent); border-radius: 4px; }\n")
          .append("    .word-picker { display: flex; flex-wrap: wrap; gap: .3rem; margin-top: .75rem; }\n")
          .append("    .word-chip { border: 1px solid var(--border); border-radius: 999px; padding: .2rem .5rem; background: var(--surface); color: var(--text); cursor: pointer; }\n")
          .append("    .word-chip:hover, .word-chip:focus { border-color: var(--accent); }\n")
          .append("    .editor-card[hidden], .word-tools[hidden] { display: none; }\n")
          .append("    .editor-card { border: 2px solid var(--accent); }\n")
          .append("    .word-tools { margin-top: 1rem; padding-top: 1rem; border-top: 1px solid var(--border); }\n")
          .append("    .save-footer .actions-bar { justify-content: center; }\n")
          .append("  </style>\n</head>\n<body>\n<div class=\"container\">\n");

        sb.append("  <div class=\"header-card\">\n")
          .append("    <div class=\"header-top\">\n")
          .append("      <div class=\"header-title\">\n")
          .append("        <h1>").append(esc(rapport.getDirection())).append("</h1>\n")
          .append("        <p>").append(esc(rapport.getInstitution())).append(" &mdash; ")
          .append(esc(rapport.getDirectionGenerale())).append(" | Exercice ")
          .append(esc(rapport.getExercice())).append("</p>\n")
          .append("      </div>\n")
          .append("      <div class=\"badges\">\n")
          .append("        <span class=\"badge\">Utilisateur : ").append(esc(userEmail)).append("</span>\n")
          .append("        <span class=\"badge\">Thème : ").append(esc(td.getMode().name())).append("</span>\n")
          .append("        <span class=\"badge ").append(canCreate ? "badge-ok" : "badge-no")
          .append("\">Ajout : ").append(canCreate ? "Oui" : "Non").append("</span>\n")
          .append("        <span class=\"badge ").append(canModify ? "badge-ok" : "badge-no")
          .append("\">Modification : ").append(canModify ? "Oui" : "Non").append("</span>\n")
          .append("        <span class=\"badge ").append(canDelete ? "badge-ok" : "badge-no")
          .append("\">Suppression : ").append(canDelete ? "Oui" : "Non").append("</span>\n")
          .append("      </div>\n")
          .append("    </div>\n")
          .append("  </div>\n");

        // Message Flash
        if (flashMsg != null && !flashMsg.isBlank()) {
            String flashClass = "error".equalsIgnoreCase(flashType) ? "flash-error" : "flash-success";
            sb.append("  <div class=\"flash ").append(flashClass).append("\">")
              .append(esc(flashMsg)).append("</div>\n");
        }

        if (canCreate || canModify) {
            sb.append("  <div class=\"card field\"><label for=\"periodeRapport\">Période couverte</label>\n")
              .append("    <input id=\"periodeRapport\" type=\"text\" value=\"")
              .append(esc(rapport.getPeriode())).append("\" placeholder=\"Ex. : octobre 2025 à septembre 2026\"></div>\n");
        }

        if (nouveauRapport) {
            sb.append("  <div class=\"card\">\n")
              .append("    <div class=\"field\"><label for=\"exerciceNouveau\">Exercice fiscal du nouveau rapport</label>\n")
              .append("      <input id=\"exerciceNouveau\" type=\"text\" value=\"")
              .append(esc(rapport.getExercice())).append("\" required placeholder=\"Ex. : 2026-2027\"></div>\n")
              .append("  </div>\n");
        }

        if (canCreate) {
            sb.append("  <div class=\"card\">\n")
              .append("    <div class=\"section-header\"><h2>Ajouter une section</h2></div>\n")
              .append("    <form class=\"grid-2\" method=\"post\" action=\"")
              .append(esc(actionUrl)).append("\">\n")
              .append("      <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
              .append("      <input type=\"hidden\" name=\"action\" value=\"AJOUTER_SECTION\">\n")
              .append("      <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"")
              .append(esc(rapport.getExercice())).append("\">\n")
              .append("      <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
              .append("      <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
              .append("      <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"")
              .append(esc(rapport.getPeriode())).append("\">\n")
              .append("      <div class=\"field\"><label for=\"sectionTitreNouvelle\">Titre de la section</label>\n")
              .append("        <input id=\"sectionTitreNouvelle\" name=\"sectionTitre\" required maxlength=\"255\"></div>\n")
              .append("      <div class=\"actions-bar\"><button class=\"btn btn-primary\" type=\"submit\">Ajouter la section</button></div>\n")
              .append("    </form>\n")
              .append("  </div>\n");
        }

        for (SectionRapport sec : rapport.getSections()) {
            sb.append("  <div class=\"card\">\n")
              .append("    <div class=\"section-header\">\n");
            if (canModify) {
                sb.append("      <form class=\"section-heading-form\" method=\"post\" action=\"")
                  .append(esc(actionUrl)).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
                  .append("        <input type=\"hidden\" name=\"action\" value=\"MODIFIER_SECTION\">\n")
                  .append("        <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"")
                  .append(esc(rapport.getExercice())).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"")
                  .append(esc(rapport.getPeriode())).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"sectionCode\" value=\"")
                  .append(esc(sec.getCode())).append("\">\n")
                  .append("        <input name=\"sectionTitre\" value=\"").append(esc(sec.getTitre()))
                  .append("\" aria-label=\"Titre de la section\" maxlength=\"255\" required>\n")
                  .append("        <button class=\"btn btn-accent btn-sm\" type=\"submit\">Renommer</button>\n")
                  .append("      </form>\n");
            } else {
                sb.append("      <h2>").append(esc(sec.getTitre())).append("</h2>\n");
            }
            sb.append("      <div class=\"section-actions\">\n");
            if (canCreate) {
                sb.append("        <button type=\"button\" class=\"btn btn-primary btn-sm\" ")
                  .append("data-section=\"").append(esc(sec.getCode())).append("\" ")
                  .append("onclick=\"preparerAjoutParagraphe(this.dataset.section)\">")
                  .append("Ajouter un paragraphe</button>\n");
            }
            if (canDelete) {
                sb.append("        <form method=\"post\" action=\"").append(esc(actionUrl))
                  .append("\" onsubmit=\"return confirm('Supprimer cette section et tous ses paragraphes ?');\">\n")
                  .append("          <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
                  .append("          <input type=\"hidden\" name=\"action\" value=\"SUPPRIMER_SECTION\">\n")
                  .append("          <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"")
                  .append(esc(rapport.getExercice())).append("\">\n")
                  .append("          <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
                  .append("          <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
                  .append("          <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"")
                  .append(esc(rapport.getPeriode())).append("\">\n")
                  .append("          <input type=\"hidden\" name=\"sectionCode\" value=\"")
                  .append(esc(sec.getCode())).append("\">\n")
                  .append("          <button class=\"btn btn-danger btn-sm\" type=\"submit\">Supprimer la section</button>\n")
                  .append("        </form>\n");
            }
            sb.append("      </div>\n")
              .append("    </div>\n");

            List<ParagrapheEditable> paras = sec.getParagraphes();
            if (paras.isEmpty()) {
                sb.append("    <p style=\"color:var(--muted);\">Cette section ne contient aucun paragraphe.</p>\n");
            }
            for (int i = 0; i < paras.size(); i++) {
                ParagrapheEditable p = paras.get(i);
                String sousTitre = p.getSousTitre();
                String texteBrut = p.rendreTexte();
                String corpsSeul = texteBrut;
                if (sousTitre != null && !sousTitre.isBlank() && texteBrut.startsWith(sousTitre)) {
                    corpsSeul = texteBrut.substring(sousTitre.length()).replaceFirst("^\\R+", "");
                }

                int phraseCount = p.getPhrases().size();
                boolean peutInteragir = canCreate || canModify || canDelete;
                sb.append("    <div class=\"para-item\">\n");
                if (peutInteragir) {
                    sb.append("      <button type=\"button\" class=\"para-select\" ")
                      .append("data-section=\"").append(esc(sec.getCode())).append("\" ")
                      .append("data-index=\"").append(i).append("\" ")
                      .append("data-soustitre=\"").append(esc(sousTitre == null ? "" : sousTitre)).append("\" ")
                      .append("data-contenu=\"").append(esc(corpsSeul)).append("\" ")
                      .append("data-phrases=\"").append(phraseCount).append("\" ")
                      .append("onclick=\"ouvrirEditeurParagraphe(this)\">\n");
                } else {
                    sb.append("      <div class=\"para-text\">\n");
                }
                sb.append("        <span class=\"para-meta\">Paragraphe #").append(i + 1).append("</span>\n");
                if (sousTitre != null && !sousTitre.isBlank()) {
                    sb.append("        <span class=\"para-sub\">").append(esc(sousTitre)).append("</span>\n");
                }
                sb.append("        <span class=\"para-text\">").append(esc(corpsSeul)).append("</span>\n")
                  .append(peutInteragir ? "      </button>\n" : "      </div>\n");
                if (canCreate || canModify || canDelete) {
                    sb.append("      <div class=\"word-picker\" aria-label=\"Mots du paragraphe\">\n");
                    List<PhraseEditable> phrases = p.getPhrases();
                    for (int phraseIndex = 0; phraseIndex < phrases.size(); phraseIndex++) {
                        List<String> mots = phrases.get(phraseIndex).getMots();
                        for (int motIndex = 0; motIndex < mots.size(); motIndex++) {
                            sb.append("        <button type=\"button\" class=\"word-chip\" ")
                              .append("data-section=\"").append(esc(sec.getCode())).append("\" ")
                              .append("data-index=\"").append(i).append("\" ")
                              .append("data-soustitre=\"").append(esc(sousTitre == null ? "" : sousTitre)).append("\" ")
                              .append("data-contenu=\"").append(esc(corpsSeul)).append("\" ")
                              .append("data-phrases=\"").append(phraseCount).append("\" ")
                              .append("data-phrase=\"").append(phraseIndex).append("\" ")
                              .append("data-mot-index=\"").append(motIndex).append("\" ")
                              .append("data-mot=\"").append(esc(mots.get(motIndex))).append("\" ")
                              .append("onclick=\"selectionnerMot(this)\">")
                              .append(esc(mots.get(motIndex))).append("</button>\n");
                        }
                    }
                    sb.append("      </div>\n");
                }
                sb.append("    </div>\n");
            }
            sb.append("  </div>\n\n");
        }

        if (canCreate || canModify || canDelete) {
            sb.append("  <div id=\"editorParagraphe\" class=\"card editor-card\" hidden>\n")
              .append("    <div class=\"section-header\"><h2 id=\"titreEditeur\">Sélectionnez un paragraphe</h2></div>\n");
            if (canCreate || canModify) {
                sb.append("    <form id=\"formParagraphe\" method=\"post\" action=\"")
                  .append(esc(actionUrl)).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
                  .append("      <input type=\"hidden\" name=\"action\" id=\"actionParagraphe\" value=\"MODIFIER_PARAGRAPHE\">\n")
                  .append("      <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"").append(esc(rapport.getExercice())).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"").append(esc(rapport.getPeriode())).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"sectionCode\" id=\"sectionParagraphe\" value=\"\">\n")
                  .append("      <input type=\"hidden\" name=\"paragrapheIndex\" id=\"indexParagraphe\" value=\"-1\">\n")
                  .append("      <div class=\"field\"><label for=\"sousTitreParagraphe\">Sous-titre (facultatif)</label>\n")
                  .append("        <input id=\"sousTitreParagraphe\" name=\"sousTitre\" maxlength=\"255\"></div>\n")
                  .append("      <div class=\"field\" style=\"margin-top:1rem;\"><label for=\"texteParagraphe\">Texte du paragraphe</label>\n")
                  .append("        <textarea id=\"texteParagraphe\" name=\"contenuTexte\" rows=\"8\" required></textarea></div>\n")
                  .append("      <div class=\"actions-bar\"><button id=\"boutonEnregistrerParagraphe\" class=\"btn btn-primary\" type=\"submit\">Enregistrer le paragraphe</button></div>\n")
                  .append("    </form>\n");
            }
            if (canDelete) {
                sb.append("    <form id=\"formSupprimerParagraphe\" method=\"post\" action=\"")
                  .append(esc(actionUrl)).append("\" onsubmit=\"return confirm('Supprimer définitivement ce paragraphe ?');\" hidden>\n")
                  .append("      <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
                  .append("      <input type=\"hidden\" name=\"action\" value=\"SUPPRIMER_PARAGRAPHE\">\n")
                  .append("      <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"").append(esc(rapport.getExercice())).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"").append(esc(rapport.getPeriode())).append("\">\n")
                  .append("      <input type=\"hidden\" name=\"sectionCode\" id=\"sectionASupprimer\" value=\"\">\n")
                  .append("      <input type=\"hidden\" name=\"paragrapheIndex\" id=\"indexASupprimer\" value=\"-1\">\n")
                  .append("      <div class=\"actions-bar\"><button class=\"btn btn-danger\" type=\"submit\">Supprimer le paragraphe</button></div>\n")
                  .append("    </form>\n");
            }
            if (canCreate || canModify || canDelete) {
                sb.append("    <div id=\"outilsMots\" class=\"word-tools\" hidden>\n")
                  .append("      <h3>Modifier les mots de ce paragraphe</h3>\n")
                  .append("      <form id=\"formMot\" method=\"post\" action=\"").append(esc(actionUrl)).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
                  .append("        <input type=\"hidden\" name=\"action\" id=\"actionMot\" value=\"AJOUTER_MOT\">\n")
                  .append("        <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"").append(esc(rapport.getExercice())).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"").append(esc(rapport.getPeriode())).append("\">\n")
                  .append("        <input type=\"hidden\" name=\"sectionCode\" id=\"sectionMot\" value=\"\">\n")
                  .append("        <input type=\"hidden\" name=\"paragrapheIndex\" id=\"indexMot\" value=\"-1\">\n")
                  .append("        <input type=\"hidden\" name=\"motIndex\" id=\"indexDuMot\" value=\"-1\">\n")
                  .append("        <input type=\"hidden\" name=\"sensibleCasse\" value=\"true\">\n")
                  .append("        <div class=\"grid-2\">\n")
                  .append("          <div class=\"field\"><label for=\"phraseMot\">Phrase concernée</label><select id=\"phraseMot\" name=\"phraseIndex\"></select></div>\n")
                  .append("          <div class=\"field\"><label for=\"valeurMot\">Mot (sélectionnez d'abord un mot existant pour le modifier ou le supprimer)</label>\n")
                  .append("            <input id=\"valeurMot\" name=\"motValeur\" autocomplete=\"off\"></div>\n")
                  .append("          <div class=\"field\"><label for=\"nouveauMot\">Nouveau mot</label><input id=\"nouveauMot\" name=\"nouveauMot\" autocomplete=\"off\"></div>\n")
                  .append("        </div>\n")
                  .append("        <div class=\"actions-bar\">\n");
                if (canCreate) {
                    sb.append("          <button class=\"btn btn-primary\" type=\"submit\" onclick=\"choisirActionMot('AJOUTER_MOT')\">Ajouter un mot</button>\n");
                }
                if (canModify) {
                    sb.append("          <button class=\"btn btn-accent\" type=\"submit\" onclick=\"choisirActionMot('MODIFIER_MOT')\">Modifier le mot sélectionné</button>\n");
                }
                if (canDelete) {
                    sb.append("          <button class=\"btn btn-danger\" type=\"submit\" onclick=\"choisirActionMot('SUPPRIMER_MOT')\">Supprimer le mot sélectionné</button>\n");
                }
                sb.append("        </div>\n")
                  .append("      </form>\n")
                  .append("    </div>\n");
            }
            sb.append("  </div>\n");
        }

        if (canModify || (nouveauRapport && canCreate)) {
            sb.append("  <div class=\"card save-footer\">\n")
              .append("    <form id=\"formSauvegarderRapport\" method=\"post\" action=\"")
              .append(esc(actionUrl)).append("\">\n")
              .append("      <input type=\"hidden\" name=\"mode\" value=\"formulaire\">\n")
              .append("      <input type=\"hidden\" name=\"action\" value=\"SAUVEGARDER_COMPLET\">\n")
              .append("      <input type=\"hidden\" name=\"nouveau\" value=\"").append(nouveauRapport).append("\">\n")
              .append("      <input type=\"hidden\" name=\"exercice\" class=\"exercice-param\" value=\"")
              .append(esc(rapport.getExercice())).append("\">\n")
              .append("      <input type=\"hidden\" name=\"rapportId\" value=\"").append(rapportId).append("\">\n")
              .append("      <input type=\"hidden\" name=\"periode\" class=\"periode-param\" value=\"")
              .append(esc(rapport.getPeriode())).append("\">\n")
              .append("      <div class=\"actions-bar\" style=\"border-top:0; margin-top:0; padding-top:0;\">\n")
              .append("        <button class=\"btn btn-primary\" type=\"submit\" ")
              .append("onclick=\"return sauvegarderDepuisFin(event)\">Enregistrer le rapport</button>\n")
              .append("      </div>\n")
              .append("    </form>\n")
              .append("  </div>\n");
        }

        sb.append("  <script>\n")
          .append("    var peutModifierParagraphe = ").append(canModify).append(";\n")
          .append("    function sauvegarderDepuisFin(event) {\n")
          .append("      var editor = document.getElementById('editorParagraphe');\n")
          .append("      var form = document.getElementById('formParagraphe');\n")
          .append("      if (editor && !editor.hidden && form && !form.hidden) {\n")
          .append("        event.preventDefault();\n")
          .append("        form.requestSubmit();\n")
          .append("        return false;\n")
          .append("      }\n")
          .append("      return true;\n")
          .append("    }\n")
          .append("    function ouvrirEditeurParagraphe(btn) {\n")
          .append("      var editor = document.getElementById('editorParagraphe');\n")
          .append("      editor.hidden = false;\n")
          .append("      document.getElementById('titreEditeur').textContent = 'Modifier le paragraphe #' + (Number(btn.dataset.index) + 1);\n")
          .append("      var section = btn.dataset.section || '';\n")
          .append("      var index = btn.dataset.index || '-1';\n")
          .append("      var codeInput = document.getElementById('sectionParagraphe');\n")
          .append("      if (codeInput) codeInput.value = section;\n")
          .append("      var indexInput = document.getElementById('indexParagraphe');\n")
          .append("      if (indexInput) indexInput.value = index;\n")
          .append("      var sectionDelete = document.getElementById('sectionASupprimer');\n")
          .append("      if (sectionDelete) sectionDelete.value = section;\n")
          .append("      var indexDelete = document.getElementById('indexASupprimer');\n")
          .append("      if (indexDelete) indexDelete.value = index;\n")
          .append("      var titre = document.getElementById('sousTitreParagraphe');\n")
          .append("      if (titre) titre.value = btn.dataset.soustitre || '';\n")
          .append("      var texte = document.getElementById('texteParagraphe');\n")
          .append("      if (texte) texte.value = btn.dataset.contenu || '';\n")
          .append("      var action = document.getElementById('actionParagraphe');\n")
          .append("      if (action) action.value = 'MODIFIER_PARAGRAPHE';\n")
          .append("      var form = document.getElementById('formParagraphe');\n")
          .append("      if (form) form.hidden = !peutModifierParagraphe;\n")
          .append("      var bouton = document.getElementById('boutonEnregistrerParagraphe');\n")
          .append("      if (bouton) bouton.textContent = 'Enregistrer les modifications';\n")
          .append("      var suppression = document.getElementById('formSupprimerParagraphe');\n")
          .append("      if (suppression) suppression.hidden = false;\n")
          .append("      var outils = document.getElementById('outilsMots');\n")
          .append("      if (outils) outils.hidden = false;\n")
          .append("      remplirPhrases(Number(btn.dataset.phrases || '0'));\n")
          .append("      document.getElementById('indexDuMot').value = '-1';\n")
          .append("      document.getElementById('valeurMot').value = '';\n")
          .append("      document.getElementById('nouveauMot').value = '';\n")
          .append("      editor.scrollIntoView({ behavior: 'smooth' });\n")
          .append("    }\n")
          .append("    function preparerAjoutParagraphe(section) {\n")
          .append("      var editor = document.getElementById('editorParagraphe');\n")
          .append("      editor.hidden = false;\n")
          .append("      document.getElementById('titreEditeur').textContent = 'Ajouter un paragraphe';\n")
          .append("      document.getElementById('sectionParagraphe').value = section;\n")
          .append("      document.getElementById('indexParagraphe').value = '-1';\n")
          .append("      document.getElementById('sousTitreParagraphe').value = '';\n")
          .append("      document.getElementById('texteParagraphe').value = '';\n")
          .append("      document.getElementById('actionParagraphe').value = 'AJOUTER_PARAGRAPHE';\n")
          .append("      document.getElementById('formParagraphe').hidden = false;\n")
          .append("      document.getElementById('boutonEnregistrerParagraphe').textContent = 'Ajouter le paragraphe';\n")
          .append("      var suppression = document.getElementById('formSupprimerParagraphe');\n")
          .append("      if (suppression) suppression.hidden = true;\n")
          .append("      var outils = document.getElementById('outilsMots');\n")
          .append("      if (outils) outils.hidden = true;\n")
          .append("      editor.scrollIntoView({ behavior: 'smooth' });\n")
          .append("    }\n")
          .append("    function remplirPhrases(nombre) {\n")
          .append("      var select = document.getElementById('phraseMot');\n")
          .append("      if (!select) return;\n")
          .append("      select.innerHTML = '';\n")
          .append("      for (var i = 0; i < nombre; i++) {\n")
          .append("        var option = document.createElement('option');\n")
          .append("        option.value = String(i);\n")
          .append("        option.textContent = 'Phrase ' + (i + 1);\n")
          .append("        select.appendChild(option);\n")
          .append("      }\n")
          .append("    }\n")
          .append("    function selectionnerMot(btn) {\n")
          .append("      ouvrirEditeurParagraphe(btn);\n")
          .append("      document.getElementById('phraseMot').value = btn.dataset.phrase || '0';\n")
          .append("      document.getElementById('indexDuMot').value = btn.dataset.motIndex || '-1';\n")
          .append("      document.getElementById('valeurMot').value = btn.dataset.mot || '';\n")
          .append("      document.getElementById('nouveauMot').value = btn.dataset.mot || '';\n")
          .append("    }\n")
          .append("    function choisirActionMot(action) {\n")
          .append("      document.getElementById('actionMot').value = action;\n")
          .append("      if (action === 'AJOUTER_MOT') document.getElementById('indexDuMot').value = '-1';\n")
          .append("    }\n")
          .append("    var exerciceNouveau = document.getElementById('exerciceNouveau');\n")
          .append("    if (exerciceNouveau) {\n")
          .append("      exerciceNouveau.addEventListener('input', function () {\n")
          .append("        document.querySelectorAll('.exercice-param').forEach(function (champ) { champ.value = exerciceNouveau.value; });\n")
          .append("      });\n")
          .append("    }\n")
          .append("    var periodeRapport = document.getElementById('periodeRapport');\n")
          .append("    if (periodeRapport) {\n")
          .append("      periodeRapport.addEventListener('input', function () {\n")
          .append("        document.querySelectorAll('.periode-param').forEach(function (champ) { champ.value = periodeRapport.value; });\n")
          .append("      });\n")
          .append("    }\n")
          .append("  </script>\n")
          .append("</div>\n</body>\n</html>");

        return sb.toString();
    }

 
    public static String renderError(
            String message,
            ThemeConfig theme,
            String retourUrl,
            ThemeDefined themeDefined) {

        ThemeConfig tc = (theme != null) ? theme : new ThemeConfig();
        ThemeDefined td = (themeDefined != null) ? themeDefined : ThemeDefined.fromThemeConfig(tc);

        String bg      = couleur(tc, "background", "#f4f8fc");
        String surface = couleur(tc, "surface", "#ffffff");
        String primary = couleur(tc, "primary", "#1e3a8a");
        String danger  = couleur(tc, "error", "#dc2626");
        String text    = couleur(tc, "text-primary", "#0f172a");

        return """
                <!DOCTYPE html>
                <html lang="fr">
                <head>
                  <meta charset="UTF-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1.0">
                  <title>Erreur — Rapport DASIP</title>
                </head>
                <body style="margin:0;padding:2rem;background:%s;color:%s;font-family:'Segoe UI',Arial,sans-serif;">
                  <div style="max-width:720px;margin:2rem auto;background:%s;border-left:6px solid %s;padding:1.5rem 2rem;border-radius:10px;box-shadow:0 4px 16px rgba(0,0,0,.08);">
                    <h2 style="margin-top:0;color:%s;">Impossible de traiter la demande</h2>
                    <p style="font-size:1rem;">%s</p>
                    <p style="font-size:.82rem;opacity:.75;">Mode thème actif : %s</p>
                    <a href="%s" style="display:inline-block;margin-top:.75rem;padding:.55rem 1rem;background:%s;color:#fff;text-decoration:none;border-radius:6px;font-weight:600;">
                      Retour au formulaire Rapport DASIP
                    </a>
                  </div>
                </body>
                </html>
                """.formatted(
                esc(bg), esc(text), esc(surface), esc(danger),
                esc(danger), esc(message), esc(td.getMode().name()),
                esc(retourUrl), esc(primary));
    }

    private static String couleur(ThemeConfig tc, String cle, String defaut) {
        try {
            String val = tc.get(cle);
            return (val != null && !val.isBlank()) ? val.trim() : defaut;
        } catch (Exception e) {
            return defaut;
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}