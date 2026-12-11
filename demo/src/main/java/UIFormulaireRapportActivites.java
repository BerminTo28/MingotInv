import java.io.IOException;
import java.io.PrintWriter;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/ui-form-rapport-activites")
public class UIFormulaireRapportActivites extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private static final Logger LOGGER =
            Logger.getLogger(UIFormulaireRapportActivites.class.getName());

    private static final String MODULE     = "rapports";
    private static final String SESS_USER  = "currentUser";
    private static final String SESS_ACCES = "currentAcces";
    private static final String SESS_CSRF  = "csrfToken";
    private static final String REQ_THEMES = "themesDisponibles";


    private static final SecureRandom RNG = new SecureRandom();


    @Override
    protected void doGet(HttpServletRequest request,
                         HttpServletResponse response)
            throws ServletException, IOException {

        LOGGER.info("UIFormulaireRapportActivites.doGet() START");

        try {
            request.setCharacterEncoding("UTF-8");
            response.setCharacterEncoding("UTF-8");
            appliquerHeadersSecurite(response);

            HttpSession session = request.getSession(false);
            if (session == null) {
                redirectTo(request, response,
                        "/login?error=" + encode("Session expirée"));
                return;
            }

            User currentUser   = (User) session.getAttribute(SESS_USER);
            Acces currentAcces = (Acces) session.getAttribute(SESS_ACCES);

            if (currentUser == null
                    || currentAcces == null
                    || !currentAcces.isAccesConnexion()
                    || !currentAcces.hasRead(MODULE)) {
                redirectTo(request, response,
                        "/?error=" + encode("Accès refusé"));
                return;
            }

            int editId = parseIdSafe(request.getParameter("id"));
            boolean isEdit = editId > 0;

            if (isEdit && !currentAcces.hasModify(MODULE)) {
                redirectTo(request, response,
                        "/ui-rapports-activites?error="
                                + encode("Droit de modification requis"));
                return;
            }
            if (!isEdit && !currentAcces.hasCreate(MODULE)) {
                redirectTo(request, response,
                        "/ui-rapports-activites?error="
                                + encode("Droit de création requis"));
                return;
            }

            // Paramètres déjà décodés par le conteneur.
            String success = request.getParameter("success");
            String error   = request.getParameter("error");

            List<String> themesDisponibles = chargerThemesDynamiques(request);
            request.setAttribute(REQ_THEMES, themesDisponibles);

            List<User> techniciensDisponibles = chargerTechniciens();

            Set<Integer> techniciensSelectionnes = new HashSet<>();
            RapportActivites rapportExistant = null;

            if (isEdit) {
                rapportExistant = chargerRapportParId(editId);
                if (rapportExistant == null) {
                    redirectTo(request, response,
                            "/ui-rapports-activites?error="
                                    + encode("Rapport introuvable"));
                    return;
                }
                techniciensSelectionnes = chargerTechniciensSelectionnes(editId);
            }

            String csrf = getOrCreateCsrfToken(session);
            ThemeDefined theme = resolveTheme(currentUser);

            response.setContentType("text/html;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                printPage(out, request, currentUser, csrf,
                        isEdit, editId, rapportExistant,
                        themesDisponibles, techniciensDisponibles,
                        techniciensSelectionnes, success, error, theme);
            }

            LOGGER.info("UIFormulaireRapportActivites.doGet() END");

        } catch (Throwable t) {
            LOGGER.log(Level.SEVERE, "Erreur UIFormulaireRapportActivites", t);
            afficherErreurHtml(response);
        }
    }

    /** Le formulaire poste vers HandlerRapportActivites, pas vers cette page. */
    @Override
    protected void doPost(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        response.setHeader("Allow", "GET");
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED,
                "Méthode POST non autorisée.");
    }

   private List<User> chargerTechniciens() {
    try {
        List<User> utilisateurs = new UserData().findAllOrdered();
        LOGGER.info("Utilisateurs proposés comme participants : "
                + (utilisateurs == null ? 0 : utilisateurs.size()));
        return utilisateurs == null
                ? Collections.emptyList()
                : utilisateurs;
    } catch (Exception e) {
        LOGGER.log(Level.SEVERE, "Erreur chargement des techniciens", e);
        return Collections.emptyList();
    }
}
    private Set<Integer> chargerTechniciensSelectionnes(int rapportId) {
        Set<Integer> ids = new HashSet<>();

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            List<User> participants =
                    new RapportActivitesData(conn).trouverTechniciens(rapportId);

            if (participants != null) {
                for (User user : participants) {
                    if (user != null && user.getId() > 0) {
                        ids.add(user.getId());
                    }
                }
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE,
                    "Erreur chargement des participants du rapport "
                            + rapportId, e);
        }
        return ids;
    }

    private RapportActivites chargerRapportParId(int id) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            return new RapportActivitesData(conn).trouverParId(id);
        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Erreur chargement rapport id=" + id, e);
            return null;
        }
    }

    private List<String> chargerThemesDynamiques(HttpServletRequest request) {
        Set<String> themes = new LinkedHashSet<>();

        Object reqThemes = request.getAttribute(REQ_THEMES);
        if (reqThemes instanceof List<?> listeReq) {
            ajouterThemesValides(themes, listeReq);
        }

        HttpSession session = request.getSession(false);
        if (session != null) {
            Object sessThemes = session.getAttribute(REQ_THEMES);
            if (sessThemes instanceof List<?> listeSess) {
                ajouterThemesValides(themes, listeSess);
            }
        }

        if (themes.isEmpty()) {
            String sql = "SELECT libelle FROM themes_activite "
                       + "WHERE actif = TRUE ORDER BY libelle ASC";

            try (Connection conn = DatabaseConnection.getInstance().getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    String lib = trimOrNull(rs.getString("libelle"));
                    if (lib != null) {
                        themes.add(lib);
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING,
                        "Chargement des thèmes depuis themes_activite impossible : "
                                + e.getMessage());
            }
        }

        if (themes.isEmpty()) {
            themes.add("Formation");
            themes.add("Atelier");
            themes.add("Séminaire");
            themes.add("Suivi & Évaluation");
        }

        return Collections.unmodifiableList(new ArrayList<>(themes));
    }

    private void ajouterThemesValides(Set<String> cible, List<?> source) {
        for (Object item : source) {
            if (item instanceof String s) {
                String clean = trimOrNull(s);
                if (clean != null) {
                    cible.add(clean);
                }
            }
        }
    }

    // =========================================================
    // AFFICHAGE
    // =========================================================

    private void printPage(
            PrintWriter out,
            HttpServletRequest request,
            User currentUser,
            String csrf,
            boolean isEdit,
            int editId,
            RapportActivites r,
            List<String> themesDisponibles,
            List<User> techniciensDisponibles,
            Set<Integer> techniciensSelectionnes,
            String success,
            String error,
            ThemeDefined theme) {

        String ctx = request.getContextPath() == null
                ? "" : request.getContextPath();

        ThemeConfig.Mode mode = theme.getMode() != null
                ? theme.getMode()
                : ThemeConfig.Mode.LIGHT;

        String valTheme = r != null ? safe(r.getThemeActivite(), "") : "";
        String valDesc  = r != null ? safe(r.getDescription(), "") : "";
        String valDebut = r != null && r.getDateDebut() != null
                ? r.getDateDebut().toString() : "";
        String valFin   = r != null && r.getDateFin() != null
                ? r.getDateFin().toString() : "";
        String valType  = r != null ? safe(r.getTypeActivite(), "") : "";
        String valDoc   = r != null ? safe(r.getDocumentActivite(), "") : "";
        String valLieu  = r != null ? safe(r.getLieuExecution(), "") : "";
        String valOrg   = r != null ? safe(r.getNomOrganisation(), "") : "";

        out.println("<!DOCTYPE html>");
        out.println("<html lang=\"fr\" data-theme=\""
                + mode.name().toLowerCase(Locale.ROOT) + "\">");
        out.println("<head>");
        out.println("<meta charset=\"UTF-8\">");
        out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
        out.println("<meta name=\"robots\" content=\"noindex, nofollow\">");
        out.println("<title>DASIP — "
                + (isEdit ? "Modifier un Rapport" : "Nouveau Rapport d'Activités")
                + "</title>");
        out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap\" rel=\"stylesheet\">");
        printStyles(out, theme);
        out.println("</head>");
        out.println("<body>");
        out.println("<div class=\"app-container\" id=\"appContainer\">");

        // ---------- Messages ----------
        if (success != null && !success.isBlank()) {
            out.println("<div class=\"alert alert-success\" data-auto-hide=\"5000\">✅ "
                    + esc(success) + "</div>");
        }
        if (error != null && !error.isBlank()) {
            out.println("<div class=\"alert alert-error\" data-auto-hide=\"5000\">❌ "
                    + esc(error) + "</div>");
        }

        // ---------- Barre supérieure ----------
        out.println("<section class=\"top-bar\">");
        out.println("<div class=\"top-bar-title\">");
        out.println("<strong>"
                + (isEdit ? "✏️ Modification du Rapport #" + editId
                          : "📝 Nouveau Rapport d'Activités")
                + "</strong>");
        out.println("<span class=\"pill\">" + themesDisponibles.size()
                + " thème(s)</span>");
        out.println("</div>");

        out.println("<div class=\"top-bar-actions\">");
        out.println("<button type=\"button\" id=\"toggleFullscreenBtn\" "
                + "class=\"btn-3d btn-3d-light\">⛶ Plein écran</button>");
        out.println("<a href=\"" + esc(ctx) + "/ui-rapports-activites\" "
                + "class=\"btn-3d btn-3d-light\">← Liste des Rapports</a>");
        out.println("<a href=\"" + esc(ctx) + "/dashboard?focus=formations\" "
                + "class=\"btn-3d btn-3d-light\">📊 UIDashboard</a>");
        out.println("</div>");
        out.println("</section>");

        // ---------- Formulaire ----------
        out.println("<div class=\"section\">");
        out.println("<div class=\"section-header\">");
        out.println("<h2>"
                + (isEdit ? "Mise à jour des informations du rapport"
                          : "Saisie d'un rapport d'activités")
                + "</h2>");
        out.println("<span class=\"pill pill-header\">Champs obligatoires *</span>");
        out.println("</div>");

        // enctype multipart : indispensable pour l'envoi du fichier.
        out.println("<form method=\"post\" enctype=\"multipart/form-data\" action=\""
                + esc(ctx) + "/handler-rapport-activites\" "
                + "id=\"rapportForm\" class=\"form-layout\">");

        out.println("<input type=\"hidden\" name=\"csrfToken\" value=\""
                + esc(csrf) + "\">");
        out.println("<input type=\"hidden\" name=\"action\" value=\""
                + (isEdit ? "update" : "add") + "\">");
        if (isEdit) {
            out.println("<input type=\"hidden\" name=\"id\" value=\"" + editId + "\">");
        }

        out.println("<div class=\"section-body\">");
        out.println("<div class=\"form-grid\">");

        // Thème
        out.println("<div class=\"field\">");
        out.println("<label for=\"themeSelect\">Thème d'activité *</label>");
        out.println("<select id=\"themeSelect\" name=\"themeActivite\" required>");
        out.println("<option value=\"\">-- Sélectionner un thème --</option>");

        boolean matchedTheme = false;
        for (String th : themesDisponibles) {
            boolean sel = th.equalsIgnoreCase(valTheme);
            if (sel) matchedTheme = true;
            out.println("<option value=\"" + esc(th) + "\""
                    + (sel ? " selected" : "") + ">" + esc(th) + "</option>");
        }
        if (!matchedTheme && !valTheme.isBlank()) {
            out.println("<option value=\"" + esc(valTheme) + "\" selected>"
                    + esc(valTheme) + "</option>");
        }
        out.println("</select>");
        out.println("</div>");

        // Type
        out.println("<div class=\"field\">");
        out.println("<label for=\"typeActivite\">Type d'activité</label>");
        out.println("<input type=\"text\" id=\"typeActivite\" name=\"typeActivite\" value=\""
                + esc(valType)
                + "\" placeholder=\"Ex. : Formation, Atelier, Séminaire...\">");
        out.println("</div>");

        // Dates
        out.println("<div class=\"field\">");
        out.println("<label for=\"dateDebut\">Date de début *</label>");
        out.println("<input type=\"date\" id=\"dateDebut\" name=\"dateDebut\" value=\""
                + esc(valDebut) + "\" required>");
        out.println("</div>");

        out.println("<div class=\"field\">");
        out.println("<label for=\"dateFin\">Date de fin</label>");
        out.println("<input type=\"date\" id=\"dateFin\" name=\"dateFin\" value=\""
                + esc(valFin) + "\">");
        out.println("</div>");

        // Lieu
        out.println("<div class=\"field\">");
        out.println("<label for=\"lieuExecution\">Lieu d'exécution *</label>");
        out.println("<input type=\"text\" id=\"lieuExecution\" name=\"lieuExecution\" value=\""
                + esc(valLieu)
                + "\" placeholder=\"Ex. : Port-au-Prince / Cap-Haïtien\" required>");
        out.println("</div>");

        // Organisation
        out.println("<div class=\"field\">");
        out.println("<label for=\"nomOrganisation\">Nom de l'organisation *</label>");
        out.println("<input type=\"text\" id=\"nomOrganisation\" name=\"nomOrganisation\" value=\""
                + esc(valOrg)
                + "\" placeholder=\"Ex. : DASIP / Partenaire\" required>");
        out.println("</div>");

        // ---------- Document (envoi de fichier) ----------
        out.println("<div class=\"field field-span-2\">");
        out.println("<label for=\"fichierActivite\">Document d'activité</label>");
        out.println("<input type=\"file\" id=\"fichierActivite\" name=\"fichierActivite\" "
                + "accept=\"" + esc(StockageDocuments.ACCEPT) + "\">");

        if (isEdit && !valDoc.isBlank()) {
            String lien = StockageDocuments.estFichierStocke(valDoc)
                    ? "<a href=\"" + esc(ctx)
                            + "/telecharger-document-activite?id=" + editId
                            + "\">📎 " + esc(StockageDocuments.nomAffiche(valDoc))
                            + "</a>"
                    : esc(valDoc);
            out.println("<small class=\"file-hint\">Document actuel : " + lien
                    + " — choisir un nouveau fichier le remplace.</small>");
        }
        out.println("<small class=\"file-hint\">Formats : PDF, Word, Excel, PowerPoint, "
                + "CSV, TXT, .java, ZIP, images — 20 Mo maximum.</small>");
        out.println("</div>");

        // ---------- Techniciens (choix multiple) ----------
        out.println("<div class=\"field field-span-2\">");
        out.println("<label>Techniciens ayant participé à l'activité</label>");

        out.println("<input type=\"search\" id=\"rechercheTechnicien\" "
                + "class=\"recherche-technicien\" "
                + "placeholder=\"Rechercher un technicien par son nom...\" "
                + "autocomplete=\"off\">");

        out.println("<div class=\"techniciens-info\">");
        out.println("<span id=\"nombreTechniciens\">"
                + techniciensSelectionnes.size()
                + " technicien(s) sélectionné(s)</span>");
        out.println("<span>" + techniciensDisponibles.size()
                + " technicien(s) disponible(s)</span>");
        out.println("</div>");

        out.println("<div class=\"techniciens-actions\">"
                + "<button type=\"button\" id=\"selectAllTech\" "
                + "class=\"btn-3d btn-3d-light btn-sm\">☑ Tout cocher</button>"
                + "<button type=\"button\" id=\"clearAllTech\" "
                + "class=\"btn-3d btn-3d-light btn-sm\">☐ Tout décocher</button>"
                + "</div>");

        out.println("<div class=\"techniciens-container\" id=\"listeTechniciens\">");

        if (techniciensDisponibles.isEmpty()) {
            out.println("<div class=\"aucun-technicien\">Aucun technicien disponible.</div>");
        } else {
            for (User technicien : techniciensDisponibles) {
                if (technicien == null) continue;

                int technicienId = technicien.getId();
                String nom    = safe(technicien.getNom(), "");
                String prenom = safe(technicien.getPrenom(), "");
                String poste  = safe(technicien.getPoste(), "");
                String nomComplet = (prenom + " " + nom).trim();

                // Recherche possible par « prénom nom » ou « nom prénom ».
                String recherche = (prenom + " " + nom + " " + nom + " "
                        + prenom + " " + poste).toLowerCase(Locale.ROOT);

                boolean checked = techniciensSelectionnes.contains(technicienId);

                out.println("<label class=\"technicien-item\" data-nom=\""
                        + esc(recherche) + "\">");
                out.println("<input type=\"checkbox\" class=\"technicien-checkbox\" "
                        + "name=\"technicienIds\" value=\"" + technicienId + "\""
                        + (checked ? " checked" : "") + ">");
                out.println("<span class=\"technicien-nom\">" + esc(nomComplet) + "</span>");
                out.println("<span class=\"technicien-poste\">" + esc(poste) + "</span>");
                out.println("</label>");
            }
        }

        out.println("</div>");
        out.println("</div>");

        // Description
        out.println("<div class=\"field field-span-2\">");
        out.println("<label for=\"description\">Description *</label>");
        out.println("<textarea id=\"description\" name=\"description\" rows=\"4\" "
                + "placeholder=\"Résumé des objectifs, déroulé et résultats de l'activité...\" "
                + "required>" + esc(valDesc) + "</textarea>");
        out.println("</div>");

        out.println("</div>"); // form-grid
        out.println("</div>"); // section-body

        // Boutons
        out.println("<div class=\"form-footer\">");
        out.println("<a href=\"" + esc(ctx) + "/ui-rapports-activites\" "
                + "class=\"btn-3d btn-3d-light\">Annuler</a>");
        out.println("<button type=\"submit\" class=\"btn-3d btn-3d-primary\" id=\"submitBtn\">"
                + (isEdit ? "💾 Enregistrer les modifications"
                          : "💾 Enregistrer le rapport")
                + "</button>");
        out.println("</div>");

        out.println("</form>");
        out.println("</div>"); // section

        // Pied de page
        out.println("<div class=\"page-footer\">");
        out.println("<span>Connecté : <strong>"
                + esc(safe(currentUser.getNom(), "")) + " "
                + esc(safe(currentUser.getPrenom(), ""))
                + "</strong></span>");
        out.println("<span>Module : <strong>" + esc(MODULE) + "</strong></span>");
        out.println("</div>");

        out.println("</div>"); // app-container
        printScript(out);
        out.println("</body>");
        out.println("</html>");
    }

    // =========================================================
    // STYLES
    // =========================================================

    private void printStyles(PrintWriter out, ThemeDefined theme) {
        out.println("<style>");
        out.println(":root{" + buildCssVars(theme) + "}");
        out.println("""
*{box-sizing:border-box;margin:0;padding:0;}
html,body{font-family:'Inter','Segoe UI',Arial,sans-serif;background:var(--bg-alt);color:var(--text);height:100%;width:100%;font-size:13px;}
.app-container{display:flex;flex-direction:column;min-height:100vh;height:100vh;width:100%;max-width:100%;padding:10px 16px 8px;gap:8px;}
.top-bar{display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;background:var(--card);padding:9px 14px;border-radius:12px;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 4px 10px var(--shadow);flex-shrink:0;}
.top-bar-title{display:flex;align-items:center;gap:10px;flex-wrap:wrap;font-size:14px;}
.top-bar-actions{display:flex;gap:6px;flex-wrap:wrap;align-items:center;}
.pill{background:var(--primaire-leger);color:var(--primaire);padding:2px 10px;border-radius:999px;font-size:11px;font-weight:700;}
.pill-header{background:color-mix(in srgb,var(--text-on-primary) 18%,transparent);color:var(--text-on-primary);}
.btn-3d{display:inline-flex;align-items:center;gap:6px;padding:7px 13px;border-radius:9px;font-size:12px;font-weight:700;text-decoration:none;cursor:pointer;font-family:inherit;transition:transform .14s ease,box-shadow .14s ease,background .14s ease,border-color .14s ease;white-space:nowrap;}
.btn-3d-light{background:var(--card);color:var(--text);border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 3px 6px var(--shadow);}
.btn-3d-light:hover{background:var(--primaire-leger);border-color:var(--primaire);color:var(--primaire);transform:translateY(-1.5px);}
.btn-3d-light:active{transform:translateY(1px);}
.btn-3d-primary{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);border:none;box-shadow:0 2px 0 var(--primaire-ombre),0 3px 8px var(--shadow);}
.btn-3d-primary:hover{transform:translateY(-1.5px);}
.btn-3d-primary:active{transform:translateY(1px);}
.btn-3d-primary:disabled{opacity:.65;cursor:wait;transform:none;}
.btn-sm{padding:4px 9px;font-size:11.5px;}
.section{flex:1 1 auto;display:flex;flex-direction:column;background:var(--card);border-radius:12px;overflow:hidden;border:1px solid var(--border);box-shadow:0 2px 0 var(--border),0 6px 16px var(--shadow);min-height:0;}
.section-header{background:linear-gradient(180deg,var(--primaire),var(--primaire-fonce));color:var(--text-on-primary);padding:8px 16px;display:flex;justify-content:space-between;align-items:center;gap:8px;flex-shrink:0;}
.section-header h2{font-size:13.5px;font-weight:700;}
.form-layout{flex:1 1 auto;display:flex;flex-direction:column;min-height:0;}
.section-body{flex:1 1 auto;padding:14px 16px;overflow:auto;min-height:0;}
.form-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px 16px;}
.field{display:flex;flex-direction:column;gap:5px;min-width:0;}
.field-span-2{grid-column:1 / -1;}
.field>label{font-size:10.5px;font-weight:800;color:var(--muted);text-transform:uppercase;letter-spacing:.5px;}
.field input[type=text],.field input[type=date],.field input[type=search],.field select,.field textarea{padding:8px 11px;border:1.5px solid var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);font-weight:500;}
.field input[type=file]{padding:8px 11px;border:1.5px dashed var(--border);border-radius:8px;font-size:12.5px;font-family:inherit;background:var(--bg);color:var(--text);cursor:pointer;}
.field input:focus,.field select:focus,.field textarea:focus{outline:none;border-color:var(--primaire);background:var(--card);}
.field textarea{resize:vertical;min-height:84px;}
.file-hint{font-size:11px;color:var(--muted);}
.file-hint a{color:var(--primaire);font-weight:700;text-decoration:none;}
.file-hint a:hover{text-decoration:underline;}
.recherche-technicien{width:100%;margin:5px 0 8px;}
.techniciens-info{display:flex;justify-content:space-between;gap:10px;flex-wrap:wrap;color:var(--muted);font-size:11px;font-weight:700;margin-bottom:7px;}
.techniciens-actions{display:flex;gap:6px;margin-bottom:7px;}
.techniciens-container{display:grid;grid-template-columns:repeat(auto-fill,minmax(230px,1fr));gap:7px;padding:10px;border:1px solid var(--border);border-radius:10px;background:var(--bg);max-height:230px;overflow-y:auto;}
.technicien-item{display:flex;align-items:center;gap:9px;padding:9px 11px;border:1px solid var(--border);border-radius:8px;background:var(--card);cursor:pointer;transition:all .15s ease;min-width:0;}
.technicien-item:hover{border-color:var(--primaire);transform:translateY(-1px);box-shadow:0 3px 8px var(--shadow);}
.technicien-item:has(input:checked){border-color:var(--primaire);background:var(--primaire-leger);}
.technicien-checkbox{width:16px;height:16px;accent-color:var(--primaire);flex-shrink:0;}
.technicien-nom{font-weight:700;font-size:12px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}
.technicien-poste{margin-left:auto;color:var(--muted);font-size:10px;white-space:nowrap;}
.aucun-technicien{padding:15px;text-align:center;color:var(--muted);grid-column:1/-1;}
.form-footer{flex-shrink:0;padding:10px 16px;border-top:1px solid var(--border);background:var(--bg-alt);display:flex;justify-content:flex-end;gap:10px;flex-wrap:wrap;}
.alert{padding:8px 14px;border-radius:9px;font-size:12.5px;font-weight:600;flex-shrink:0;}
.alert-success{background:var(--success-subtle);color:var(--success-active);border:1px solid var(--success);}
.alert-error{background:var(--error-subtle);color:var(--error-active);border:1px solid var(--error);}
.page-footer{display:flex;justify-content:space-between;align-items:center;padding:4px 4px 0;font-size:12px;color:var(--muted);flex-shrink:0;}
@media(max-width:760px){.form-grid{grid-template-columns:1fr;}.field-span-2{grid-column:auto;}.app-container{height:auto;min-height:100vh;}.techniciens-container{grid-template-columns:1fr;}}
""");
        out.println("</style>");
    }

    private static String buildCssVars(ThemeDefined t) {
        ThemeConfig cfg = t.toThemeConfig();
        boolean dark = cfg.getMode() == ThemeConfig.Mode.DARK;

        String primary = cfg.get("primary");
        String accent  = cfg.get("accent");
        String textOnP = cfg.get("text-on-primary");

        return "color-scheme:" + (dark ? "dark" : "light") + ";"
                + "--primaire:" + primary + ";"
                + "--primaire-fonce:" + ThemeConfig.assombrir(primary, 0.25) + ";"
                + "--primaire-ombre:" + ThemeConfig.assombrir(primary, 0.40) + ";"
                + "--primaire-leger:"
                + (dark ? ThemeConfig.assombrir(primary, 0.70)
                        : ThemeConfig.eclaircir(primary, 0.88)) + ";"
                + "--secondaire:" + accent + ";"
                + "--success:" + cfg.get("success") + ";"
                + "--success-subtle:" + cfg.get("success-subtle") + ";"
                + "--success-active:" + cfg.get("success-active") + ";"
                + "--error:" + cfg.get("error") + ";"
                + "--error-subtle:" + cfg.get("error-subtle") + ";"
                + "--error-active:" + cfg.get("error-active") + ";"
                + "--bg:" + cfg.get("background") + ";"
                + "--bg-alt:" + cfg.get("background-alt") + ";"
                + "--card:" + cfg.get("card-bg") + ";"
                + "--text:" + cfg.get("text-primary") + ";"
                + "--muted:" + cfg.get("text-secondary") + ";"
                + "--border:" + cfg.get("border") + ";"
                + "--text-on-primary:" + textOnP + ";"
                + "--shadow:" + cfg.get("shadow") + ";";
    }

    private static ThemeDefined resolveTheme(User user) {
        if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
            return ThemeDefined.parDefaut();
        }
        try (Connection conn = DatabaseConnection.getInstance()
                .getDataSource().getConnection()) {

            ThemeConfig cfg = new ThemeData(conn, user.getEmail()).charger();
            return ThemeDefined.fromThemeConfig(cfg);

        } catch (Exception e) {
            LOGGER.log(Level.WARNING, "Impossible de charger le thème utilisateur", e);
            return ThemeDefined.parDefaut();
        }
    }

    // =========================================================
    // JAVASCRIPT
    // =========================================================

    private void printScript(PrintWriter out) {
        out.println("<script>");
        out.println("""
(function(){
'use strict';
document.addEventListener('DOMContentLoaded', function(){
  var MAX_FICHIER = 20 * 1024 * 1024;

  // ----- Techniciens : recherche, compteur, tout cocher / décocher -----
  var recherche = document.getElementById('rechercheTechnicien');
  var items = document.querySelectorAll('.technicien-item');
  var compteur = document.getElementById('nombreTechniciens');

  function actualiserCompteur(){
    var total = document.querySelectorAll('.technicien-checkbox:checked').length;
    if(compteur) compteur.textContent = total + ' technicien(s) sélectionné(s)';
  }

  if(recherche){
    recherche.addEventListener('input', function(){
      var terme = this.value.toLowerCase().trim();
      items.forEach(function(item){
        var nom = item.getAttribute('data-nom') || '';
        item.style.display = nom.indexOf(terme) > -1 ? 'flex' : 'none';
      });
    });
  }

  document.querySelectorAll('.technicien-checkbox').forEach(function(cb){
    cb.addEventListener('change', actualiserCompteur);
  });

  // Ne touche que les techniciens visibles (filtrés par la recherche).
  function basculer(etat){
    items.forEach(function(it){
      if(it.style.display === 'none') return;
      var cb = it.querySelector('.technicien-checkbox');
      if(cb) cb.checked = etat;
    });
    actualiserCompteur();
  }
  var bAll = document.getElementById('selectAllTech');
  var bNone = document.getElementById('clearAllTech');
  if(bAll) bAll.addEventListener('click', function(){ basculer(true); });
  if(bNone) bNone.addEventListener('click', function(){ basculer(false); });

  // ----- Fichier : contrôle de taille dès le choix -----
  var fichier = document.getElementById('fichierActivite');
  if(fichier){
    fichier.addEventListener('change', function(){
      if(fichier.files.length && fichier.files[0].size > MAX_FICHIER){
        alert('Fichier trop volumineux (20 Mo maximum).');
        fichier.value = '';
      }
    });
  }

  // ----- Validation à l'envoi -----
  var form = document.getElementById('rapportForm');
  if(form){
    form.addEventListener('submit', function(e){
      var d1 = document.getElementById('dateDebut');
      var d2 = document.getElementById('dateFin');
      if(d1 && d2 && d1.value && d2.value && d2.value < d1.value){
        e.preventDefault();
        alert('La date de fin ne peut pas être antérieure à la date de début.');
        return;
      }
      if(fichier && fichier.files.length && fichier.files[0].size > MAX_FICHIER){
        e.preventDefault();
        alert('Fichier trop volumineux (20 Mo maximum).');
        return;
      }
      var btn = document.getElementById('submitBtn');
      if(btn){ btn.disabled = true; btn.textContent = 'Enregistrement...'; }
    });
  }

  // ----- Plein écran -----
  var fsBtn = document.getElementById('toggleFullscreenBtn');
  var container = document.getElementById('appContainer');
  if(fsBtn && container){
    fsBtn.addEventListener('click', function(){
      if(!document.fullscreenElement){
        if(container.requestFullscreen){ container.requestFullscreen().catch(function(){}); }
      } else if(document.exitFullscreen){
        document.exitFullscreen().catch(function(){});
      }
    });
  }

  // ----- Messages temporaires -----
  document.querySelectorAll('[data-auto-hide]').forEach(function(el){
    var delay = parseInt(el.getAttribute('data-auto-hide'), 10) || 5000;
    setTimeout(function(){ el.style.display = 'none'; }, delay);
  });
});
})();
""");
        out.println("</script>");
    }

    // =========================================================
    // CSRF
    // =========================================================

    private String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) return "";

        Object existing = session.getAttribute(SESS_CSRF);
        if (existing instanceof String s && !s.isBlank()) {
            return s;
        }

        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        session.setAttribute(SESS_CSRF, token);
        return token;
    }

    // =========================================================
    // SÉCURITÉ, ERREURS, REDIRECTION
    // =========================================================

    private void appliquerHeadersSecurite(HttpServletResponse response) {
        response.setHeader("ngrok-skip-browser-warning", "true");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Content-Security-Policy", "frame-ancestors 'self'");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Cache-Control",
                "no-store, no-cache, must-revalidate, private");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
    }

    /** Page d'erreur générique : aucun détail technique n'est exposé. */
    private void afficherErreurHtml(HttpServletResponse response) {
        try {
            if (response.isCommitted()) return;

            response.reset();
            appliquerHeadersSecurite(response);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("text/html;charset=UTF-8");

            try (PrintWriter out = response.getWriter()) {
                out.println("<!DOCTYPE html>");
                out.println("<html lang=\"fr\"><head><meta charset=\"UTF-8\">");
                out.println("<title>Erreur - DASIP</title></head><body>");
                out.println("<h1>Une erreur est survenue</h1>");
                out.println("<p>Impossible d'afficher le formulaire du rapport d'activités.</p>");
                out.println("</body></html>");
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Impossible d'afficher la page d'erreur", e);
        }
    }

    private void redirectTo(HttpServletRequest request,
                            HttpServletResponse response,
                            String path) throws IOException {

        if (path == null || path.isEmpty()) path = "/";
        if (path.charAt(0) != '/') path = "/" + path;

        String ctx = request.getContextPath() == null
                ? "" : request.getContextPath();

        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(response.encodeRedirectURL(ctx + path));
    }

    // =========================================================
    // UTILITAIRES
    // =========================================================

    private int parseIdSafe(String val) {
        if (val == null || val.isBlank()) return -1;
        try {
            int id = Integer.parseInt(val.trim());
            return id > 0 ? id : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private String trimOrNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String safe(String s, String def) {
        return (s == null || s.isBlank()) ? def : s;
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String encode(String s) {
        if (s == null) return "";
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}