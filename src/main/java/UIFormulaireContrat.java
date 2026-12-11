import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-form-contrat")
public class UIFormulaireContrat extends HttpServlet {

    private static final long serialVersionUID = 1L;
    private static final Logger LOGGER = Logger.getLogger(UIFormulaireContrat.class.getName());
    private static final double EPSILON = 0.005;

    private final ContratManager contratManager = new ContratManager();
    private final ContratData contratData = new ContratData();

    private static final String CODE_GARANTIE = "RETENUE_GARANTIE";
    private static final String CODE_BONNE_EXEC = "GARANTIE_BONNE_EXECUTION";

    private static final String[] SUPPORTS_PAR_DEFAUT = {
        "Avis de la CNMP",
        "Avis de la CSC/CA",
        "Caution d'avance de démarrage",
        "Garantie de bonne exécution"
    };

    private static final DecimalFormat DF;
    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(',');
        symbols.setDecimalSeparator('.');
        DF = new DecimalFormat("#,##0.00", symbols);
    }

    // ============================================================
    // doGet
    // ============================================================

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");

        if (currentUser == null || currentAcces == null || !currentAcces.hasRead("contrat")) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        String action = request.getParameter("action");
        String refParam = request.getParameter("reference");
        String errorMsg = request.getParameter("error");
        boolean isEdit = "edit".equals(action) && refParam != null && !refParam.isEmpty();

        if (isEdit && !currentAcces.hasModify("contrat")) {
            response.sendRedirect(request.getContextPath() + "/ui-contrats?error=Droit+modification+requis");
            return;
        }
        if (!isEdit && !currentAcces.hasCreate("contrat")) {
            response.sendRedirect(request.getContextPath() + "/ui-contrats?error=Droit+creation+requis");
            return;
        }

        Contrat contrat = null;
        List<SupportItem> supportsList = chargerSupportsDefautOuBD(refParam);

        if (isEdit) {
            ContratManager.ContratAvecSupports result = contratManager.trouverAvecSupports(refParam);
            if (result == null) {
                response.sendRedirect(request.getContextPath() + "/ui-contrats?error=Contrat+non+trouve");
                return;
            }
            contrat = result.getContrat();
        }

        final Contrat c = contrat != null ? contrat : new Contrat();

        // Génération du jeton CSRF pour la sécurité
        String csrfToken = HandlerContratMethodes.jetonCsrf(session);

        // -------- Données des tranches pour le JS --------
        List<Boolean> validees = new ArrayList<>();
        List<Double> taux = new ArrayList<>();
        List<Long> montantsPayes = new ArrayList<>();
        List<String> descriptions = new ArrayList<>();
        List<String> references = new ArrayList<>();
        List<String> datesEcheance = new ArrayList<>();
        List<String> datesDecaissement = new ArrayList<>();

        for (ContratTranche t : c.getTranches()) {
            double montantTranche = c.getCoutTotal() * t.getPourcentage() / 100.0;
            long payePlafonne = t.getMontantPaye();
            if (montantTranche > EPSILON && payePlafonne > Math.round(montantTranche)) {
                payePlafonne = Math.round(montantTranche);
            }
            boolean estEgal = estMontantTrancheEgalPaye(montantTranche, payePlafonne);
            validees.add(estEgal);
            taux.add(t.getPourcentage());
            montantsPayes.add(payePlafonne);
            descriptions.add(t.getDescription());
            references.add(t.getReference());
            datesEcheance.add(t.getDateEcheance() == null
                    ? "" : ConversionDate.formater(t.getDateEcheance()));
            datesDecaissement.add(t.getDateDecaissement() == null
                    ? "" : ConversionDate.formater(t.getDateDecaissement()));
        }

        String dateGarantie = dateTaux(c, CODE_GARANTIE);
        String dateBonneExec = dateTaux(c, CODE_BONNE_EXEC);

        ThemeDefined theme = chargerTheme(request);

        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {

            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"fr\"><head>");
            out.println("<meta charset=\"UTF-8\">");
            out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
            out.println("<title>" + (isEdit ? "Modifier" : "Ajouter") + " un contrat - DASIP</title>");
            out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");
            printStyles(out, theme);
            out.println("</head><body><div class=\"container\">");

            out.println("<h1>" + (isEdit ? "Modifier le contrat" : "Nouveau contrat") + "</h1>");
            out.println("<p class=\"subtitle\">Renseignez les informations du contrat selon le formulaire officiel.</p>");

            // Affichage de la bannière d'erreur si un échec est transmis via l'URL
            if (errorMsg != null && !errorMsg.isBlank()) {
                out.println("<div class=\"alert-error\">");
                out.println("<strong>⚠️ Échec de l'opération :</strong> " + escapeHtml(errorMsg));
                out.println("</div>");
            }

            out.println("<form method=\"post\" action=\"" + request.getContextPath()
                    + "/ui-form-contrat\" id=\"contratForm\" onsubmit=\"gererSoumission(event)\">");

            out.println("<input type=\"hidden\" name=\"csrfToken\" value=\"" + escapeHtml(csrfToken) + "\">");

            if (isEdit) {
                out.println("<input type=\"hidden\" name=\"action\" value=\"update\">");
                out.println("<input type=\"hidden\" name=\"referenceOriginal\" value=\""
                        + escapeHtml(c.getReferenceContrat()) + "\">");
            } else {
                out.println("<input type=\"hidden\" name=\"action\" value=\"add\">");
            }

            if (c.isValide()) out.println("<input type=\"hidden\" name=\"valide\" value=\"on\">");
            out.println("<input type=\"hidden\" name=\"explications\" value=\""
                    + escapeHtml(c.getExplications()) + "\">");

            // =====================================================
            // 1. INFORMATIONS GÉNÉRALES
            // =====================================================
            out.println("<fieldset><legend>1. Informations générales</legend><div class=\"form-grid\">");

            champ(out, "Référence *", "referenceContrat", "text", c.getReferenceContrat(),
                    (isEdit ? "readonly " : "") + "required");
            champ(out, "Exercice budgétaire *", "exerciceBudgetaire", "text", c.getExerciceBudgetaire(),
                    "placeholder=\"Ex. : 2026-2027\" required");

            champ(out, "Code projet *", "projetId", "text", c.getProjetId(),
                    "maxlength=\"" + Constantes.PROJET_ID_LENGTH + "\" placeholder=\"Ex. : 1112...\" required");

            afficherChampMinistere(out, c);

            out.println("<div class=\"form-group\"><label>Type de contrat</label><select name=\"typeContrat\">");
            String[] types = {"TRAVAUX", "FOURNITURES", "SERVICES",
                    "PRESTATIONS_INTELLECTUELLES", "CONSULTANCE", "AUTRE"};
            String[] libelles = {"Travaux", "Fournitures", "Services",
                    "Prestations intellectuelles", "Consultance", "Autre"};
            out.println("<option value=\"\">-- Sélectionner --</option>");
            for (int i = 0; i < types.length; i++) {
                out.println("<option value=\"" + types[i] + "\" "
                        + (types[i].equals(c.getTypeContrat()) ? "selected" : "")
                        + ">" + libelles[i] + "</option>");
            }
            out.println("</select></div>");

            champ(out, "Bénéficiaire *", "entreprise", "text", c.getEntreprise(), "required");
            champ(out, "Objet *", "objet", "text", c.getObjet(), "required");

            out.println("<div class=\"form-group\"><label>Statut</label><select name=\"statut\">");
            for (String s : new String[]{"Brouillon", "En cours", "Terminé", "Annulé"}) {
                out.println("<option value=\"" + escapeHtml(s) + "\" "
                        + (s.equals(c.getStatut()) ? "selected" : "") + ">" + escapeHtml(s) + "</option>");
            }
            out.println("</select></div>");

            out.println("</div></fieldset>");

            // =====================================================
            // 2. PLANIFICATION
            // =====================================================
            out.println("<fieldset><legend>2. Planification</legend><div class=\"form-grid\">");
            champ(out, "Date d'entrée en vigueur", "dateEntreeEnVigueur", "date",
                    formaterDatePourFormulaire(c.getDateEntreeEnVigueur()), "");
            champ(out, "Date de fin", "dateFinPrevue", "date",
                    formaterDatePourFormulaire(c.getDateFinPrevue()), "");
            champ(out, "Durée (mois)", "dureeMois", "text", String.valueOf(c.getDureeMois()), "readonly");
            out.println("</div></fieldset>");

            // =====================================================
            // 3. ENVELOPPE FINANCIÈRE
            // =====================================================
            out.println("<fieldset><legend>3. Enveloppe financière (HTG)</legend>");
            out.println("<p class=\"section-description\">Solde = Coût total − Autorisation exercice actuel − Déjà versé.</p>");
            out.println("<div class=\"form-grid\">");
            champ(out, "Coût total *", "coutTotal", "text", formatNum(c.getCoutTotal()),
                    "class=\"montant-comptable\" required");
            champ(out, "Autorisation exercice actuel", "autorisationExercice", "text",
                    formatNum(c.getAutorisationExercice()), "class=\"montant-comptable\"");
            champ(out, "Déjà versé", "decaissementAnterieur", "text",
                    formatNum(c.getDecaissementAnterieur()), "class=\"montant-comptable\"");
            champ(out, "Solde", "solde", "text",
                    formatNum(c.getCoutTotal()
                            - c.getAutorisationExercice()
                            - c.getDecaissementAnterieur()),
                    "class=\"montant-comptable\" readonly");
            out.println("</div></fieldset>");

            // =====================================================
            // 4. TAUX DU CONTRAT
            // =====================================================
            out.println("<fieldset><legend>4. Taux du contrat</legend><div class=\"form-grid\">");
            champ(out, "Taux de garantie (%)", "tauxGarantie", "text", formatNum(c.getTauxGarantie()), "");
            champ(out, "Date d'échéance du taux de garantie", "dateEcheanceGarantie", "date", dateGarantie, "");
            out.println("<div class=\"form-group\"></div>");
            champ(out, "Taux de bonne exécution (%)", "tauxBonneExecution", "text",
                    formatNum(c.getTauxBonneExecution()), "");
            champ(out, "Date d'échéance du taux de bonne exécution", "dateEcheanceBonneExecution", "date",
                    dateBonneExec, "");
            out.println("<div class=\"form-group\"></div>");
            champ(out, "Taux d'acompte (%)", "tauxAcompte", "text", formatNum(c.getTauxAcompte()), "");
            out.println("</div></fieldset>");

            // =====================================================
            // 5. EXÉCUTION
            // =====================================================
            out.println("<fieldset><legend>5. Exécution</legend>");
            out.println("<div class=\"tranche-container\">");
            out.println("<div class=\"tranche-toolbar\">");
            out.println("<div class=\"form-group inline\"><label class=\"inline-label\" for=\"nombreVersements\">"
                    + "Nombre de tranches :</label>"
                    + "<input type=\"number\" id=\"nombreVersements\" name=\"nombreVersements\" value=\""
                    + c.getNombreVersements() + "\" class=\"versements-input\" min=\"0\" max=\"50\"></div>");
            out.println("<div id=\"sommeTranchesLabel\">Total : 0.00 %</div>");
            out.println("<button type=\"button\" class=\"btn btn-secondary\" onclick=\"ajouterTranche()\">"
                    + "+ Ajouter une tranche</button>");
            out.println("</div>");

            out.println("<div class=\"table-wrap\"><table class=\"exec-table\">");
            out.println("<thead><tr><th>Validée</th><th>Taux (%)</th><th>Montant (HTG)</th>"
                    + "<th>Montant payé (HTG)</th><th>Description</th><th>Référence</th>"
                    + "<th>Date d'échéance</th><th>Date de décaissement</th><th>Statut</th></tr></thead>");
            out.println("<tbody id=\"tranchesBody\"></tbody>");
            out.println("</table></div>");
            out.println("</div></fieldset>");

            // =====================================================
            // 6. SUPPORTS OBLIGATOIRES
            // =====================================================
            out.println("<fieldset><legend>6. Supports obligatoires</legend>");
            out.println("<div class=\"tranche-container\">");
            out.println("<div class=\"support-add-row\">"
                    + "<input type=\"text\" id=\"nouveauSupportInput\" placeholder=\"Nom du nouveau support...\" "
                    + "class=\"support-input\">"
                    + "<button type=\"button\" class=\"btn btn-secondary\" onclick=\"ajouterSupportDyn()\">"
                    + "+ Ajouter</button></div>");
            out.println("<div id=\"supportsListContainer\" class=\"supports-container\"></div>");
            out.println("</div></fieldset>");

            // =====================================================
            // JAVASCRIPT
            // =====================================================
            out.println("<script>");
            out.println("const initialTaux = " + listToJsArray(taux) + ";");
            out.println("const initialMontantsPayes = " + listToJsArray(montantsPayes) + ";");
            out.println("const initialDescriptions = " + listToJsArray(descriptions) + ";");
            out.println("const initialReferences = " + listToJsArray(references) + ";");
            out.println("const initialValidees = " + listToJsArray(validees) + ";");
            out.println("const initialDatesEcheance = " + listToJsArray(datesEcheance) + ";");
            out.println("const initialDatesDecaissement = " + listToJsArray(datesDecaissement) + ";");
            out.println("const THEME_SUCCESS = '" + escapeJs(theme.get("success")) + "';");
            out.println("const THEME_ERROR = '" + escapeJs(theme.get("error")) + "';");

            out.println("const MINISTERES_CODES = {");
            int countMin = 0;
            int totalMin = Constantes.SIGLE_DEFINITIONS.size();
            for (Map.Entry<String, String> entry : Constantes.SIGLE_DEFINITIONS.entrySet()) {
                countMin++;
                out.println("  '" + escapeJs(entry.getKey()) + "': '" + escapeJs(entry.getValue()) + "'"
                        + (countMin < totalMin ? "," : ""));
            }
            out.println("};");

            out.println("let supportsActuels = [");
            for (int i = 0; i < supportsList.size(); i++) {
                SupportItem item = supportsList.get(i);
                out.println("{nom:'" + escapeJs(item.nom) + "',verifie:" + item.verifie + "}"
                        + (i < supportsList.size() - 1 ? "," : ""));
            }
            out.println("];");

            out.println(JS_FORMULAIRE);
            out.println("</script>");

            // =====================================================
            // ACTIONS AVEC BOUTON CONTENANT LE SPINNER
            // =====================================================
            out.println("<div class=\"form-actions\">");
            out.println("<a href=\"" + request.getContextPath()
                    + "/ui-contrats\" class=\"btn btn-secondary\">Annuler</a>");
            out.println("<button type=\"submit\" id=\"btnSubmit\" class=\"btn btn-primary\">"
                    + "<span class=\"btn-text\">" + (isEdit ? "Mettre à jour" : "Enregistrer") + "</span>"
                    + "<span class=\"spinner\" style=\"display:none;\"></span>"
                    + "</button>");
            out.println("</div>");

            out.println("</form></div></body></html>");
        }
    }

    // ============================================================
    // JavaScript
    // ============================================================

    private static final String JS_FORMULAIRE = """
        const EPSILON = 0.005;

        function parseNum(v) {
          if (v == null) return 0;
          return parseFloat(String(v).replace(/,/g, '').replace(/\\s/g, '')) || 0;
        }

        function formatNumJs(n) {
          const v = Number(n) || 0;
          return v.toLocaleString('en-US', {
            minimumFractionDigits: 2,
            maximumFractionDigits: 2
          });
        }

        function estMontantEgal(montantTranche, montantPaye) {
          return montantTranche > EPSILON && Math.abs(montantPaye - montantTranche) <= EPSILON;
        }

        function formaterChampComptableEnDirect(input) {
          if (!input || input.readOnly) return;

          const start = input.selectionStart;
          const oldVal = input.value;
          const digitsBeforeCursor = oldVal.slice(0, start).replace(/[^0-9]/g, '').length;

          let raw = oldVal.replace(/[^0-9.]/g, '');
          const parts = raw.split('.');
          let intPart = parts[0] || '0';
          intPart = intPart.replace(/^0+(?=\\d)/, '');
          if (intPart === '') intPart = '0';

          const intFormatted = intPart.replace(/\\B(?=(\\d{3})+(?!\\d))/g, ',');

          let decPart = '00';
          if (parts.length > 1) {
            decPart = (parts[1] + '00').slice(0, 2);
          }

          const newVal = intFormatted + '.' + decPart;
          input.value = newVal;

          let count = 0;
          let newPos = 0;
          for (let i = 0; i < newVal.length; i++) {
            if (/[0-9]/.test(newVal[i])) {
              count++;
            }
            newPos = i + 1;
            if (count >= digitsBeforeCursor) break;
          }
          if (digitsBeforeCursor === 0) newPos = 0;
          input.setSelectionRange(newPos, newPos);
        }

        function detecterMinistereDepuisProjet() {
          const projetInput = $('projetId');
          const hiddenEntite = $('entiteId');
          const displayMinistere = $('ministereDisplay');
          if (!projetInput || !hiddenEntite || !displayMinistere) return;

          const digits = projetInput.value.replace(/[^0-9]/g, '');
          if (digits.length >= 4) {
            const code4 = digits.substring(0, 4);
            if (Object.prototype.hasOwnProperty.call(MINISTERES_CODES, code4)) {
              hiddenEntite.value = code4;
              displayMinistere.value = MINISTERES_CODES[code4];
            } else {
              hiddenEntite.value = '';
              displayMinistere.value = 'Code ministère inconnu (4 premiers chiffres invalides)';
            }
          } else {
            hiddenEntite.value = '';
            displayMinistere.value = '';
          }
        }

        const $ = id => document.getElementById(id);

        function gererSoumission(event) {
          document.querySelectorAll('#tranchesBody tr').forEach(row => {
            synchroniserCaseEtStatutTranche(row);
          });

          const btn = $('btnSubmit');
          if (btn) {
            btn.disabled = true;
            const textSpan = btn.querySelector('.btn-text');
            const spinner = btn.querySelector('.spinner');
            if (textSpan) textSpan.style.opacity = '0.4';
            if (spinner) spinner.style.display = 'inline-block';
          }
        }

        function dateDepuisSaisie(valeur) {
          const correspondance = /^(\\d{2})-(\\d{2})-(\\d{4})$/.exec(valeur);
          if (!correspondance) return null;
          const jour = Number(correspondance[1]);
          const mois = Number(correspondance[2]);
          const annee = Number(correspondance[3]);
          const date = new Date(0);
          date.setFullYear(annee, mois - 1, jour);
          date.setHours(0, 0, 0, 0);
          if (date.getFullYear() !== annee
              || date.getMonth() !== mois - 1
              || date.getDate() !== jour) return null;
          return date;
        }

        function appliquerMasqueDate(input) {
          const position = input.selectionStart === null
              ? input.value.length : input.selectionStart;
          const chiffresAvantCurseur = input.value.slice(0, position)
              .replace(/[^0-9]/g, '').length;
          const chiffres = input.value.replace(/[^0-9]/g, '').slice(0, 8);
          let valeur = chiffres.slice(0, 2);
          if (chiffres.length > 2) valeur += '-' + chiffres.slice(2, 4);
          if (chiffres.length > 4) valeur += '-' + chiffres.slice(4);
          input.value = valeur;

          const curseur = Math.min(valeur.length,
              chiffresAvantCurseur
              + (chiffresAvantCurseur > 2 ? 1 : 0)
              + (chiffresAvantCurseur > 4 ? 1 : 0));
          input.setSelectionRange(curseur, curseur);
        }

        function calculerDuree() {
          const debut = $('dateEntreeEnVigueur').value;
          const fin = $('dateFinPrevue').value;
          const champ = $('dureeMois');
          if (!debut || !fin) { champ.value = '0'; return; }
          const d1 = dateDepuisSaisie(debut);
          const d2 = dateDepuisSaisie(fin);
          if (!d1 || !d2) { champ.value = '0'; return; }
          if (d2 < d1) { champ.value = '0'; return; }
          let mois = (d2.getFullYear() - d1.getFullYear()) * 12 + (d2.getMonth() - d1.getMonth());
          if (d2.getDate() < d1.getDate()) mois--;
          champ.value = Math.max(0, mois);
        }

        function calculerSolde() {
          const cout         = parseNum($('coutTotal').value);
          const autorisation = parseNum($('autorisationExercice').value);
          const dejaVerse    = parseNum($('decaissementAnterieur').value);
          const solde        = cout - autorisation - dejaVerse;
          $('solde').value = formatNumJs(solde);
          $('solde').style.color = solde < 0 ? THEME_ERROR : '';
        }

        function plafonnerMontantPaye(row) {
  const montantTranche = parseNum(row.querySelector('input.montant')?.value);
  const inputPaye = row.querySelector('input.montant-paye');
  if (!inputPaye) return 0;

  let montantPaye = parseNum(inputPaye.value);
  if (montantPaye < 0) {
    montantPaye = 0;
    inputPaye.value = formatNumJs(0);
  }

  if (montantTranche <= EPSILON) {
    if (montantPaye > 0) {
      inputPaye.value = formatNumJs(0);
    }
    return 0;
  }

  if (montantPaye > montantTranche + EPSILON) {
    montantPaye = montantTranche;
    inputPaye.value = formatNumJs(montantTranche);
  }

  // Aucun champ de pourcentage (taux) n'est modifié ici
  return montantPaye;
}

      function synchroniserCaseEtStatutTranche(row) {
  const montantTranche = parseNum(row.querySelector('input.montant')?.value);
  const montantPaye    = plafonnerMontantPaye(row);
  const cbValidee      = row.querySelector('input[type="checkbox"]');
  const e              = row.querySelector('input.date-echeance').value;
  const d              = row.querySelector('input.date-decaissement').value;
  const cell           = row.querySelector('.statut');

  const payeeExacte = estMontantEgal(montantTranche, montantPaye);
  if (cbValidee) {
    cbValidee.checked = payeeExacte;
  }

  if (payeeExacte) {
    cell.textContent = 'Payée';
    cell.style.color = THEME_SUCCESS;
    return;
  }
  if (montantPaye > EPSILON) {
    cell.textContent = 'Partiellement payée';
    cell.style.color = '#b45309';
    return;
  }
  if (!e || !d) {
    cell.textContent = '—';
    cell.style.color = '';
    return;
  }
  if (d > e) {
    cell.textContent = 'En retard';
    cell.style.color = THEME_ERROR;
  } else {
    cell.textContent = 'OK';
    cell.style.color = THEME_SUCCESS;
  }
}

        function recalculerTranches() {
          const coutTotal = parseNum($('coutTotal').value);
          let somme = 0;
          document.querySelectorAll('#tranchesBody tr').forEach(row => {
            const taux = parseFloat(row.querySelector('input.taux').value) || 0;
            somme += taux;
            row.querySelector('input.montant').value = formatNumJs(coutTotal * taux / 100);
            synchroniserCaseEtStatutTranche(row);
          });
          const label = $('sommeTranchesLabel');
          label.textContent = 'Total : ' + somme.toFixed(2) + ' %';
          label.style.color = Math.abs(somme - 100) < 0.01 ? THEME_SUCCESS : THEME_ERROR;
        }

        function cellule(type, name, value, cls, readonly) {
          const td = document.createElement('td');
          const input = document.createElement('input');
          input.type = type === 'date' ? 'text' : type;
          input.name = name;
          input.value = value == null ? '' : value;
          input.className = cls;
          if (type === 'date') {
            input.dataset.dateSaisie = 'true';
            input.placeholder = 'jj-mm-aaaa';
            input.inputMode = 'numeric';
            input.pattern = '[0-9]{2}-[0-9]{2}-[0-9]{4}';
            input.title = 'Format attendu : jj-mm-aaaa';
          }
          if (readonly) input.readOnly = true;
          if (type === 'number') { input.step = '0.01'; input.min = '0'; input.max = '100'; }
          td.appendChild(input);
          return td;
        }

        let prochainIndex = 0;

        function creerTranche(taux, montantPaye, desc, ref, dateEch, dateDec, validee) {
          const index = prochainIndex++;
          const tr = document.createElement('tr');

          const tdV = document.createElement('td');
          tdV.className = 'cell-center';
          const hidden = document.createElement('input');
          hidden.type = 'hidden'; hidden.name = 'trancheIndex'; hidden.value = index;
          const cb = document.createElement('input');
          cb.type = 'checkbox'; cb.name = 'trancheValidee_' + index; cb.value = 'true';
          cb.checked = Boolean(validee);
          cb.addEventListener('change', () => {
            const montantTranche = parseNum(tr.querySelector('input.montant')?.value);
            const montantPayeInput = tr.querySelector('input.montant-paye');
            const montantPayeActuel = parseNum(montantPayeInput?.value);
            if (cb.checked) {
              if (montantTranche > EPSILON && !estMontantEgal(montantTranche, montantPayeActuel) && montantPayeInput) {
                montantPayeInput.value = formatNumJs(montantTranche);
              }
            } else if (estMontantEgal(montantTranche, montantPayeActuel) && montantPayeInput) {
              montantPayeInput.value = formatNumJs(0);
            }
            synchroniserCaseEtStatutTranche(tr);
          });
          tdV.appendChild(hidden); tdV.appendChild(cb);
          tr.appendChild(tdV);

          const tdT = cellule('number', 'tauxTranche_' + index, taux, 'taux', false);
          tdT.firstChild.addEventListener('input', recalculerTranches);
          tr.appendChild(tdT);

          tr.appendChild(cellule('text', 'montantTranche_' + index, formatNumJs(coutTotalPourTranche(taux)), 'montant', true));

          const tdP = cellule('text', 'montantPayeTranche_' + index, formatNumJs(montantPaye), 'montant-paye montant-comptable', false);
          tdP.firstChild.addEventListener('input', () => {
            formaterChampComptableEnDirect(tdP.firstChild);
            synchroniserCaseEtStatutTranche(tr);
          });
          tdP.firstChild.addEventListener('blur', () => {
            tdP.firstChild.value = formatNumJs(parseNum(tdP.firstChild.value));
            synchroniserCaseEtStatutTranche(tr);
          });
          tr.appendChild(tdP);

          tr.appendChild(cellule('text', 'descriptionTranche_' + index, desc, 'desc', false));
          tr.appendChild(cellule('text', 'referenceTranche_' + index, ref, 'ref', false));

          const tdE = cellule('date', 'dateEcheanceTranche_' + index, dateEch, 'date-echeance', false);
          const tdD = cellule('date', 'dateDecaissementTranche_' + index, dateDec, 'date-decaissement', false);
          tdE.firstChild.addEventListener('change', () => synchroniserCaseEtStatutTranche(tr));
          tdD.firstChild.addEventListener('change', () => synchroniserCaseEtStatutTranche(tr));
          tr.appendChild(tdE);
          tr.appendChild(tdD);

          const tdS = document.createElement('td');
          tdS.className = 'statut cell-center';
          tr.appendChild(tdS);

          $('tranchesBody').appendChild(tr);
          synchroniserCaseEtStatutTranche(tr);
        }

        function coutTotalPourTranche(taux) {
          const coutTotal = parseNum($('coutTotal').value);
          return coutTotal * (parseFloat(taux) || 0) / 100;
        }

        function initTranches() {
          $('tranchesBody').innerHTML = '';
          prochainIndex = 0;
          const total = Math.max(initialTaux.length, initialMontantsPayes.length,
              initialDescriptions.length, initialReferences.length, initialValidees.length,
              initialDatesEcheance.length, initialDatesDecaissement.length,
              parseInt($('nombreVersements').value) || 0);
          for (let i = 0; i < total; i++) {
            creerTranche(initialTaux[i] || 0, initialMontantsPayes[i] || 0,
                initialDescriptions[i] || '', initialReferences[i] || '',
                initialDatesEcheance[i] || '', initialDatesDecaissement[i] || '',
                initialValidees[i] || false);
          }
          $('nombreVersements').value = total;
          recalculerTranches();
        }

        function syncTranches() {
          const nb = Math.max(0, parseInt($('nombreVersements').value) || 0);
          const rows = $('tranchesBody').querySelectorAll('tr');
          if (nb > rows.length) {
            for (let i = rows.length; i < nb; i++) creerTranche(0, 0, '', '', '', '', false);
          } else {
            for (let i = rows.length - 1; i >= nb; i--) rows[i].remove();
          }
          recalculerTranches();
        }

        function ajouterTranche() {
          $('nombreVersements').value = (parseInt($('nombreVersements').value) || 0) + 1;
          syncTranches();
        }

        function rendreSupports() {
          const container = $('supportsListContainer');
          container.innerHTML = '';
          supportsActuels.forEach((item, idx) => {
            const row = document.createElement('div');
            row.className = 'support-row';
            const hidden = document.createElement('input');
            hidden.type = 'hidden'; hidden.name = 'nomsSupports'; hidden.value = item.nom;
            const cb = document.createElement('input');
            cb.type = 'checkbox'; cb.name = 'verifie_' + idx; cb.checked = item.verifie;
            cb.className = 'support-cb';
            cb.addEventListener('change', function() {
              item.verifie = cb.checked;
            });
            const span = document.createElement('span');
            span.className = 'support-name'; span.textContent = item.nom;
            row.appendChild(hidden); row.appendChild(cb); row.appendChild(span);
            container.appendChild(row);
          });
        }

        function ajouterSupportDyn() {
          const input = $('nouveauSupportInput');
          const nom = input.value.trim();
          if (!nom) return;
          supportsActuels.push({nom: nom, verifie: true});
          input.value = '';
          rendreSupports();
        }

        document.addEventListener('DOMContentLoaded', function() {
          document.addEventListener('input', function(event) {
            if (event.target.matches('input[data-date-saisie="true"]')) {
              appliquerMasqueDate(event.target);
            }
          });

          const btn = $('btnSubmit');
          if (btn) {
            btn.disabled = false;
            const textSpan = btn.querySelector('.btn-text');
            const spinner = btn.querySelector('.spinner');
            if (textSpan) textSpan.style.opacity = '1';
            if (spinner) spinner.style.display = 'none';
          }

          const projetInput = $('projetId');
          if (projetInput) {
            ['input', 'change', 'keyup'].forEach(ev =>
              projetInput.addEventListener(ev, detecterMinistereDepuisProjet)
            );
            detecterMinistereDepuisProjet();
          }

          ['coutTotal', 'autorisationExercice', 'decaissementAnterieur'].forEach(id => {
            const el = $(id);
            if (!el) return;
            el.value = formatNumJs(parseNum(el.value));
            el.addEventListener('input', () => {
              formaterChampComptableEnDirect(el);
              calculerSolde();
              if (id === 'coutTotal') recalculerTranches();
            });
            el.addEventListener('blur', () => {
              el.value = formatNumJs(parseNum(el.value));
              calculerSolde();
              if (id === 'coutTotal') recalculerTranches();
            });
          });

          ['dateEntreeEnVigueur', 'dateFinPrevue'].forEach(id =>
              $(id).addEventListener('change', calculerDuree));
          ['input', 'change'].forEach(ev => {
            $('nombreVersements').addEventListener(ev, syncTranches);
          });

          calculerDuree();
          calculerSolde();
          initTranches();
          rendreSupports();
        });
        """;

    // ============================================================
    // doPost
    // ============================================================

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=Session+expiree");
            return;
        }

        User currentUser = (User) session.getAttribute("currentUser");
        Acces currentAcces = (Acces) session.getAttribute("currentAcces");

        if (currentUser == null || currentAcces == null || !currentAcces.hasRead("contrat")) {
            response.sendRedirect(request.getContextPath() + "/login?error=Acces+refuse");
            return;
        }

        if (!HandlerContratMethodes.csrfValide(request, session)) {
            LOGGER.warning("Tentative d'enregistrement avec un jeton CSRF invalide ou expiré pour l'utilisateur : "
                    + (currentUser != null ? currentUser.getEmail() : "inconnu"));
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Jeton de sécurité invalide ou expiré.");
            return;
        }

        String action = request.getParameter("action");
        if (action == null) {
            UrlUtils.redirect(response, request, "/ui-contrats?error=Action+inconnue");
            return;
        }

        try {
            switch (action) {

                case "add" -> {
                    if (!currentAcces.hasCreate("contrat")) {
                        UrlUtils.redirect(response, request, "/ui-contrats?error=Droit+creation+requis");
                        return;
                    }
                    Contrat contrat = extraireContrat(request);
                    boolean ok = contratManager.enregistrerContrat(contrat, extraireSupports(request));

                    if (ok) {
                        LOGGER.info("Contrat créé avec succès : " + contrat.getReferenceContrat());
                        UrlUtils.redirect(response, request, "/ui-contrats?success=Contrat+ajoute");
                    } else {
                        LOGGER.warning("Échec de l'enregistrement de l'ajout en base de données pour : " + contrat.getReferenceContrat());
                        UrlUtils.redirect(response, request, "/ui-form-contrat?error=Echec+de+l%27enregistrement+en+base+de+donnees.");
                    }
                }

                case "update" -> {
                    if (!currentAcces.hasModify("contrat")) {
                        UrlUtils.redirect(response, request, "/ui-contrats?error=Droit+modification+requis");
                        return;
                    }
                    String refOriginal = request.getParameter("referenceOriginal");
                    if (refOriginal == null || refOriginal.isBlank()) {
                        UrlUtils.redirect(response, request, "/ui-contrats?error=Reference+originale+manquante");
                        return;
                    }
                    Contrat contrat = extraireContrat(request);
                    contrat.setReferenceContrat(refOriginal);
                    boolean ok = contratManager.enregistrerContrat(contrat, extraireSupports(request));

                    if (ok) {
                        LOGGER.info("Contrat modifié avec succès : " + refOriginal);
                        UrlUtils.redirect(response, request, "/ui-contrats?success=Contrat+modifie");
                    } else {
                        LOGGER.warning("Échec de la mise à jour en base de données pour le contrat : " + refOriginal);
                        UrlUtils.redirect(response, request, "/ui-form-contrat?action=edit&reference=" + java.net.URLEncoder.encode(refOriginal, java.nio.charset.StandardCharsets.UTF_8) + "&error=Echec+de+la+mise+a+jour+en+base+de+donnees.");
                    }
                }

                default -> UrlUtils.redirect(response, request, "/ui-contrats?error=Action+inconnue");
            }

        } catch (IllegalArgumentException e) {
            LOGGER.warning("Donnée invalide lors de l'enregistrement du contrat : " + e.getMessage());
            String messageEncode = java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
            String refOrig = request.getParameter("referenceOriginal");
            if ("update".equals(action) && refOrig != null && !refOrig.isBlank()) {
                UrlUtils.redirect(response, request, "/ui-form-contrat?action=edit&reference=" + java.net.URLEncoder.encode(refOrig, java.nio.charset.StandardCharsets.UTF_8) + "&error=" + messageEncode);
            } else {
                UrlUtils.redirect(response, request, "/ui-form-contrat?error=" + messageEncode);
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Erreur interne lors de l'enregistrement du contrat", e);
            UrlUtils.redirect(response, request, "/ui-form-contrat?error=Erreur+interne+inattendue");
        }
    }

    private Contrat extraireContrat(HttpServletRequest request) {
        Contrat c = new Contrat();

        c.setReferenceContrat(request.getParameter("referenceContrat"));
        c.setExerciceBudgetaire(request.getParameter("exerciceBudgetaire"));
        c.setTypeContrat(request.getParameter("typeContrat"));
        c.setEntreprise(request.getParameter("entreprise"));
        c.setObjet(request.getParameter("objet"));

        String projetId = request.getParameter("projetId");
        c.setProjetId(projetId);

        c.setStatut(request.getParameter("statut"));
        c.setValide("on".equals(request.getParameter("valide")));
        c.setExplications(request.getParameter("explications"));

        String ministere = request.getParameter("entiteId");
        if ((ministere == null || ministere.isBlank() || !Constantes.isValidMinistereCode(ministere))
                && projetId != null && projetId.trim().length() >= 4) {
            String code4 = projetId.trim().substring(0, 4);
            if (Constantes.isValidMinistereCode(code4)) {
                ministere = code4;
            }
        }
        if (ministere == null || !Constantes.isValidMinistereCode(ministere)) {
            throw new IllegalArgumentException("Veuillez saisir un code projet valide dont les 4 premiers chiffres correspondent à un ministère.");
        }
        c.setMinistere(ministere);

        c.setDateEntreeEnVigueur(datePourStockage(
                request.getParameter("dateEntreeEnVigueur"),
                "Date d'entrée en vigueur invalide"));
        c.setDateFinPrevue(datePourStockage(
                request.getParameter("dateFinPrevue"),
                "Date de fin invalide"));
        c.setDureeMois(parseIntSafe(request.getParameter("dureeMois")));

        c.setCoutTotal(parseLongSafe(request.getParameter("coutTotal")));
        c.setAutorisationExercice(parseLongSafe(request.getParameter("autorisationExercice")));
        c.setDecaissementAnterieur(parseLongSafe(request.getParameter("decaissementAnterieur")));

        c.setTauxGarantie(parseDoubleSafe(request.getParameter("tauxGarantie")));
        c.setTauxBonneExecution(parseDoubleSafe(request.getParameter("tauxBonneExecution")));
        c.setTauxAcompte(parseDoubleSafe(request.getParameter("tauxAcompte")));

        c.getTauxEcheances().clear();
        int ordre = 1;
        ordre = ajouterTauxEcheance(c, request, CODE_GARANTIE, "Retenue de garantie",
                c.getTauxGarantie(), "dateEcheanceGarantie", ordre);
        ajouterTauxEcheance(c, request, CODE_BONNE_EXEC, "Garantie de bonne exécution",
                c.getTauxBonneExecution(), "dateEcheanceBonneExecution", ordre);

        c.setNombreVersements(parseIntSafe(request.getParameter("nombreVersements")));
        c.getTranches().clear();

        String[] indices = request.getParameterValues("trancheIndex");
        if (indices != null) {
            for (String indexStr : indices) {
                int index = parseIntSafe(indexStr);
                if (index < 0) continue;

                double taux        = parseDoubleSafe(request.getParameter("tauxTranche_" + index));
                long montantPaye   = parseLongSafe(request.getParameter("montantPayeTranche_" + index));
                String desc        = request.getParameter("descriptionTranche_" + index);
                String ref         = request.getParameter("referenceTranche_" + index);

                LocalDate dateEcheance = parseDateStrict(
                        request.getParameter("dateEcheanceTranche_" + index),
                        "Date d'échéance invalide pour la tranche " + (index + 1));
                LocalDate dateDecaissement = parseDateStrict(
                        request.getParameter("dateDecaissementTranche_" + index),
                        "Date de décaissement invalide pour la tranche " + (index + 1));

                long montantTranche = Math.round(c.getCoutTotal() * taux / 100.0);
if (montantPaye < 0) {
    throw new IllegalArgumentException(
            "Le montant payé ne peut pas être négatif pour la tranche " + (c.getTranches().size() + 1) + ".");
}
if (montantPaye > montantTranche) {
    throw new IllegalArgumentException(
            "Le montant payé (" + formatNum(montantPaye)
            + " HTG) ne peut pas dépasser le montant de la tranche ("
            + formatNum(montantTranche) + " HTG) pour la tranche " + (c.getTranches().size() + 1) + ".");
}

boolean validee = estMontantTrancheEgalPaye(montantTranche, montantPaye);

ContratTranche tranche = new ContratTranche(
        c.getTranches().size() + 1, taux, desc, ref, validee, dateEcheance);
tranche.setMontant(montantTranche);
if (montantPaye > 0) {
    tranche.setMontantPaye(montantPaye);
}
tranche.setDateDecaissement(dateDecaissement);

                c.getTranches().add(tranche);
            }
        }

        recalculerChampsDependants(c);
        return c;
    }

    private static boolean estMontantTrancheEgalPaye(double montantTranche, double montantPaye) {
        return montantTranche > EPSILON
                && Math.abs(montantPaye - montantTranche) <= EPSILON;
    }

    private int ajouterTauxEcheance(Contrat c, HttpServletRequest request, String code,
                                    String libelle, double pct, String paramDate, int ordre) {
        LocalDate date = parseDateStrict(
                request.getParameter(paramDate),
                "Date d'échéance invalide pour " + libelle);
        if (pct > 0 || date != null) {
            long montant = Math.round(c.getCoutTotal() * pct / 100.0);
            c.getTauxEcheances().add(new ContratTauxEcheance(
                    code, libelle, pct, montant, date, false, ordre++));
        }
        return ordre;
    }

    private LocalDate parseDateStrict(String s, String messageErreur) {
        if (s == null || s.isBlank()) return null;
        try {
            return ConversionDate.parser(s);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    messageErreur + ". Format attendu : jj-mm-aaaa.", e);
        }
    }

    private String datePourStockage(String valeur, String messageErreur) {
        LocalDate date = parseDateStrict(valeur, messageErreur);
        return date == null ? null : date.toString();
    }

    private String formaterDatePourFormulaire(String valeur) {
        if (valeur == null || valeur.isBlank()) return "";
        try {
            return ConversionDate.formater(LocalDate.parse(valeur.trim()));
        } catch (DateTimeParseException e) {
            return ConversionDate.formater(ConversionDate.parser(valeur));
        }
    }

    private String dateTaux(Contrat c, String code) {
        ContratTauxEcheance t = c.getTauxParCode(code);
        return (t != null && t.getDateEcheance() != null)
                ? ConversionDate.formater(t.getDateEcheance()) : "";
    }

    private void recalculerChampsDependants(Contrat c) {
        long coutTotal = c.getCoutTotal();
        long montantBrut = coutTotal;
        long montantAcompte = Math.round(montantBrut * c.getTauxAcompte() / 100.0);
        c.setMontantBrut(montantBrut);
        c.setMontantAcompte(montantAcompte);
        c.setMontantNet(montantBrut - montantAcompte);

        double somme = 0.0;
for (ContratTranche t : c.getTranches()) {
    long montantTranche = Math.round(c.getCoutTotal() * t.getPourcentage() / 100.0);
    t.setMontant(montantTranche);
    if (t.getMontantPaye() > montantTranche && montantTranche > 0) {
        t.setMontantPaye(montantTranche);
    }
    t.setValidee(estMontantTrancheEgalPaye(montantTranche, t.getMontantPaye()));
    somme += t.getPourcentage();
}
c.setTranchePourcent(somme);

        double etat = 0.0;
        if (coutTotal > 0) {
            long solde = coutTotal
                    - c.getAutorisationExercice()
                    - c.getDecaissementAnterieur();
            etat = (1.0 - ((double) solde / coutTotal)) * 100.0;
        }
        c.setEtatExecution(etat);
    }

    private List<Object[]> extraireSupports(HttpServletRequest request) {
        String[] noms = request.getParameterValues("nomsSupports");
        List<Object[]> lignes = new ArrayList<>();
        if (noms != null) {
            for (int i = 0; i < noms.length; i++) {
                String nom = noms[i];
                boolean verifie = "on".equals(request.getParameter("verifie_" + i));
                if (nom != null && !nom.trim().isEmpty()) {
                    lignes.add(new Object[]{verifie, nom.trim()});
                }
            }
        }
        return lignes;
    }

    private List<SupportItem> chargerSupportsDefautOuBD(String ref) {
        List<SupportItem> list = new ArrayList<>();
        for (String def : SUPPORTS_PAR_DEFAUT) {
            list.add(new SupportItem(def, false));
        }
        if (ref != null && !ref.trim().isEmpty()) {
            List<Object[]> db = contratData.chargerSupports(ref);
            if (db != null) {
                for (Object[] row : db) {
                    boolean verifie = (Boolean) row[0];
                    String nom = (String) row[1];
                    boolean trouve = false;
                    for (SupportItem item : list) {
                        if (item.nom.equalsIgnoreCase(nom)) {
                            item.verifie = verifie;
                            trouve = true;
                            break;
                        }
                    }
                    if (!trouve) list.add(new SupportItem(nom, verifie));
                }
            }
        }
        return list;
    }

    private ThemeDefined chargerTheme(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String userEmail = null;
        if (session != null) {
            User u = (User) session.getAttribute("currentUser");
            if (u != null && u.getEmail() != null && !u.getEmail().isBlank()) {
                userEmail = u.getEmail();
            }
        }
        if (userEmail != null) {
            try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
                return ThemeCache.charger(conn, userEmail);
            } catch (SQLException e) {
                // fallback
            }
        }
        return ThemeDefined.fromThemeConfig(ThemeResolver.resolve(request));
    }

    private void afficherChampMinistere(PrintWriter out, Contrat contrat) {
        String projetId = contrat.getProjetId();
        String codeMinistere = "";
        String libelleMinistere = "";

        if (contrat.getMinistere() != null && !contrat.getMinistere().isBlank()) {
            codeMinistere = contrat.getMinistere();
            libelleMinistere = Constantes.getDefinitionFromCode(codeMinistere);
        } else if (projetId != null && projetId.trim().length() >= 4) {
            String code4 = projetId.trim().substring(0, 4);
            if (Constantes.isValidMinistereCode(code4)) {
                codeMinistere = code4;
                libelleMinistere = Constantes.getDefinitionFromCode(code4);
            }
        }
        if (libelleMinistere == null) {
            libelleMinistere = "";
        }

        out.println("<div class=\"form-group\">");
        out.println("<label for=\"ministereDisplay\">Ministère / Institution (Déduit du code projet) *</label>");
        out.println("<input type=\"text\" id=\"ministereDisplay\" value=\"" + escapeHtml(libelleMinistere) + "\" readonly placeholder=\"Saisissez les 4 premiers digits du code projet\">");
        out.println("<input type=\"hidden\" id=\"entiteId\" name=\"entiteId\" value=\"" + escapeHtml(codeMinistere) + "\">");
        out.println("</div>");
    }

    private void champ(PrintWriter out, String label, String name, String type, String value, String extra) {
        boolean champDate = "date".equals(type);
        String typeHtml = champDate ? "text" : type;
        String attributsDate = champDate
                ? " data-date-saisie=\"true\" placeholder=\"jj-mm-aaaa\" inputmode=\"numeric\""
                + " pattern=\"[0-9]{2}-[0-9]{2}-[0-9]{4}\""
                + " title=\"Format attendu : jj-mm-aaaa\""
                : "";
        out.println("<div class=\"form-group\"><label>" + escapeHtml(label) + "</label>"
                + "<input type=\"" + typeHtml + "\" id=\"" + name + "\" name=\"" + name + "\" value=\""
                + escapeHtml(value) + "\" " + extra + attributsDate + "></div>");
    }

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        String primaryRgb = ThemeConfig.rgb(theme.getPrimaire());

        out.println("<style>");
        out.println(theme.toCss());

        out.println(":root {");
        out.println("  --blue-deep: var(--color-primary-hover);");
        out.println("  --secondary: var(--color-text-secondary);");
        out.println("  --bg-gentle: var(--color-background-alt);");
        out.println("  --white: var(--color-surface);");
        out.println("  --border-color: var(--color-border);");
        out.println("  --readonly-bg: var(--color-disabled-bg);");
        out.println("  --focus-color: var(--color-border-focus);");
        out.println("  --text-dark: var(--color-text-primary);");
        out.println("  --primary-glow-light: 0 0 0 3px rgba(" + primaryRgb + ", 0.15);");
        out.println("  --container-shadow: 0 12px 35px rgba(" + primaryRgb + ", 0.07);");
        out.println("  --button-shadow: 0 4px 12px rgba(" + primaryRgb + ", 0.20);");
        out.println("  --button-shadow-hover: 0 7px 18px rgba(" + primaryRgb + ", 0.30);");
        out.println("}");

        out.println(CSS_FORMULAIRE);
        out.println("</style>");
    }

    private static final String CSS_FORMULAIRE = """
        * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', 'Segoe UI', sans-serif; }
        body { background: var(--bg-gentle); color: var(--text-dark); padding: 25px 15px; display: flex; justify-content: center; align-items: flex-start; min-height: 100vh; }
        .container { max-width: 1400px; width: 100%; background: var(--white); border-radius: 22px; padding: 32px 36px; box-shadow: var(--container-shadow); border: 1px solid var(--border-color); }
        h1 { font-size: 27px; font-weight: 700; color: var(--blue-deep); margin-bottom: 9px; text-align: center; }
        .subtitle { color: var(--secondary); margin-bottom: 28px; font-size: 14px; text-align: center; line-height: 1.6; }
        .alert-error { background-color: #f8d7da; color: #721c24; border: 1px solid #f5c6cb; padding: 12px 16px; border-radius: 10px; margin-bottom: 22px; font-size: 13px; line-height: 1.5; }
        fieldset { border: 1px solid var(--border-color); border-radius: 15px; padding: 22px 24px; margin-bottom: 22px; background: var(--white); }
        legend { font-weight: 700; color: var(--blue-deep); padding: 0 14px; font-size: 15px; letter-spacing: 0.2px; display: table; margin: 0 auto; text-align: center; }
        .section-description { color: var(--secondary); font-size: 13px; line-height: 1.6; margin-bottom: 15px; text-align: center; }

        .form-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 18px; }
        .form-group { display: flex; flex-direction: column; gap: 6px; min-width: 0; }
        .form-group.inline { flex-direction: row; align-items: center; gap: 10px; }
        .form-group label { font-weight: 600; font-size: 12px; color: var(--secondary); }
        .inline-label { margin: 0; white-space: nowrap; }
        .form-group input, .form-group select { width: 100%; min-width: 0; padding: 10px 12px; border: 1px solid var(--border-color); border-radius: 8px; font-size: 13px; background: var(--white); color: var(--text-dark); }
        .form-group input.montant-comptable { text-align: right; font-variant-numeric: tabular-nums; font-weight: 600; }
        .form-group input:focus, .form-group select:focus { outline: none; border-color: var(--focus-color); box-shadow: var(--primary-glow-light); }
        .form-group input:read-only { background: var(--readonly-bg); cursor: not-allowed; font-weight: 700; color: var(--blue-deep); }
        .form-group input.montant-comptable:read-only { text-align: right; }

        .form-actions { margin-top: 28px; display: flex; justify-content: center; gap: 15px; flex-wrap: wrap; }
        .btn { display: inline-flex; align-items: center; justify-content: center; padding: 11px 24px; border: none; border-radius: 10px; font-weight: 600; cursor: pointer; text-decoration: none; font-size: 13px; transition: all 0.2s ease; position: relative; }
        .btn-primary { background: linear-gradient(135deg, var(--color-primary), var(--color-primary-hover)); color: var(--color-text-on-primary); box-shadow: var(--button-shadow); }
        .btn-primary:hover { transform: translateY(-2px); box-shadow: var(--button-shadow-hover); }
        .btn-secondary { background: var(--color-surface-alt); color: var(--text-dark); border: 1px solid var(--border-color); }
        .btn-secondary:hover { background: var(--color-surface-hover); }

        .spinner {
          width: 16px;
          height: 16px;
          border: 2px solid rgba(255, 255, 255, 0.3);
          border-radius: 50%;
          border-top-color: #ffffff;
          animation: spin 0.8s linear infinite;
          position: absolute;
        }
        @keyframes spin {
          to { transform: rotate(360deg); }
        }

        .tranche-container { background: var(--bg-gentle); border: 1px solid var(--border-color); border-radius: 13px; padding: 16px; margin-top: 10px; }
        .tranche-toolbar { display: flex; align-items: center; gap: 15px; flex-wrap: wrap; justify-content: space-between; margin-bottom: 14px; }
        .versements-input { width: 90px !important; text-align: center; font-weight: 700; }
        #sommeTranchesLabel { font-weight: 700; font-size: 13px; color: var(--secondary); padding: 8px 12px; background: var(--white); border: 1px solid var(--border-color); border-radius: 8px; }

        .table-wrap { overflow-x: auto; }
        .exec-table { width: 100%; border-collapse: separate; border-spacing: 0 8px; min-width: 1100px; }
        .exec-table th { font-size: 11px; font-weight: 700; color: var(--secondary); text-align: center; padding: 6px 8px; white-space: nowrap; }
        .exec-table td { background: var(--white); padding: 8px; border-top: 1px solid var(--border-color); border-bottom: 1px solid var(--border-color); }
        .exec-table td:first-child { border-left: 1px solid var(--border-color); border-radius: 10px 0 0 10px; }
        .exec-table td:last-child { border-right: 1px solid var(--border-color); border-radius: 0 10px 10px 0; }
        .exec-table input[type='text'], .exec-table input[type='number'], .exec-table input[type='date'] { width: 100%; min-width: 0; padding: 8px 10px; border: 1px solid var(--border-color); border-radius: 7px; font-size: 12px; background: var(--white); color: var(--text-dark); }
        .exec-table input.taux { text-align: center; font-weight: 700; min-width: 80px; }
        .exec-table input.montant { background: var(--readonly-bg); text-align: right; font-weight: 700; color: var(--blue-deep); cursor: not-allowed; min-width: 120px; font-variant-numeric: tabular-nums; }
        .exec-table input.montant-paye { text-align: right; font-weight: 600; min-width: 125px; font-variant-numeric: tabular-nums; }
        .exec-table input[type='checkbox'] { width: 18px; height: 18px; accent-color: var(--color-primary); cursor: pointer; }
        .cell-center { text-align: center; }
        .statut { font-weight: 700; font-size: 12px; white-space: nowrap; }

        .support-add-row { display: flex; gap: 10px; margin-bottom: 14px; }
        .support-input { flex: 1; min-width: 0; padding: 10px 14px; border: 1px solid var(--border-color); border-radius: 8px; font-size: 13px; background: var(--white); color: var(--text-dark); }
        .supports-container { display: flex; flex-direction: column; gap: 8px; max-height: 280px; overflow-y: auto; }
        .support-row { display: flex; align-items: center; gap: 12px; background: var(--white); padding: 10px 14px; border-radius: 8px; border: 1px solid var(--border-color); }
        .support-cb { width: 17px; height: 17px; accent-color: var(--color-primary); cursor: pointer; }
        .support-name { font-size: 13px; font-weight: 500; color: var(--blue-deep); overflow-wrap: anywhere; }

        @media (max-width: 1200px) { .form-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
        @media (max-width: 900px)  { .container { padding: 22px 18px; } }
        @media (max-width: 650px) {
          body { padding: 12px 8px; }
          .container { padding: 18px 14px; border-radius: 15px; }
          h1 { font-size: 22px; }
          .form-grid { grid-template-columns: 1fr; }
          .support-add-row { flex-direction: column; }
          .form-actions { flex-direction: column; }
          .form-actions .btn { width: 100%; }
        }
        """;

    private String escapeHtml(String value) {
        if (value == null) return "";
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String formatNum(double val) {
        return DF.format(val);
    }

    private int parseIntSafe(String val) {
        if (val == null || val.trim().isEmpty()) return 0;
        try { return Integer.parseInt(val.trim()); }
        catch (NumberFormatException e) { return 0; }
    }

    private long parseLongSafe(String val) {
        if (val == null || val.trim().isEmpty()) return 0L;
        try {
            String cleaned = val.trim().replace(" ", "").replace(",", "");
            return Math.round(Double.parseDouble(cleaned));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private double parseDoubleSafe(String val) {
        if (val == null || val.trim().isEmpty()) return 0.0;
        try {
            String cleaned = val.trim().replace(" ", "").replace(",", "");
            return Double.parseDouble(cleaned);
        }
        catch (NumberFormatException e) { return 0.0; }
    }

    private String jsString(String s) {
        return "'" + s.replace("\\", "\\\\")
                      .replace("'", "\\'")
                      .replace("\n", "\\n")
                      .replace("\r", "")
                      .replace("<", "\\x3C") + "'";
    }

    private String listToJsArray(List<?> list) {
        if (list == null || list.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            Object o = list.get(i);
            if (o == null) {
                sb.append("''");
            } else if (o instanceof Number || o instanceof Boolean) {
                sb.append(o);
            } else {
                sb.append(jsString(o.toString()));
            }
            if (i < list.size() - 1) sb.append(",");
        }
        return sb.append("]").toString();
    }

    private String escapeJs(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("'", "\\'");
    }

    public static class SupportItem {
        public String nom;
        public boolean verifie;
        public SupportItem(String nom, boolean verifie) {
            this.nom = nom;
            this.verifie = verifie;
        }
    }
}