import java.io.IOException;
import java.io.PrintWriter;
import java.util.Map;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet(name = "UIAlinea", urlPatterns = {"/ui-alinea"})
public class UIAlinea extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) 
            throws ServletException, IOException {

        // 1. Vérification de la session et des droits
        HttpSession session = request.getSession(false);
        User currentUser = null;
        Acces currentAcces = null;

        if (session != null) {
            currentUser = (User) session.getAttribute("currentUser");
            currentAcces = (Acces) session.getAttribute("currentAcces");
        }

        if (currentUser == null || currentAcces == null || !currentAcces.isAccesConnexion()) {
            response.sendRedirect(request.getContextPath() + "/?error=Session+expiree+ou+acces+refuse");
            return;
        }

        // 2. Configuration de la réponse HTTP en HTML UTF-8
        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {
            out.println("<!DOCTYPE html>");
            out.println("<html lang=\"fr\">");
            out.println("<head>");
            out.println("<meta charset=\"UTF-8\">");
            out.println("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">");
            out.println("<title>DASIP - Réallocation Budgétaire & Transferts Inter-Projets</title>");
            out.println("<link href=\"https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap\" rel=\"stylesheet\">");
            out.println("<style>");
            out.println(":root {");
            out.println("    --primary-red: #dc2626;");
            out.println("    --primary-red-dark: #b91c1c;");
            out.println("    --red-light: #fee2e2;");
            out.println("    --red-pale: #fff1f2;");
            out.println("    --bg-gentle: #fafafa;");
            out.println("    --white: #ffffff;");
            out.println("    --text-dark: #18181b;");
            out.println("    --text-muted: #71717a;");
            out.println("    --border-color: #fecaca;");
            out.println("}");
            out.println("* { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Inter', sans-serif; }");
            out.println("body { background-color: var(--bg-gentle); color: var(--text-dark); min-height: 100vh; display: flex; flex-direction: column; justify-content: space-between; }");
            
            // Fenêtre élargie au maximum de ses capacités de façon dynamique
            out.println(".main-container { flex: 1; padding: 25px 30px; width: 99%; max-width: 100%; margin: 0 auto; display: flex; flex-direction: column; gap: 25px; }");
            
            // En-têtes centrés avec design rouge et blanc
            out.println("h2 { color: var(--primary-red-dark); font-size: 22px; font-weight: 700; text-align: center; border-bottom: 2px solid var(--primary-red); padding-bottom: 12px; margin-bottom: 5px; }");
            out.println(".section { background: var(--white); border-radius: 14px; padding: 25px; box-shadow: 0 4px 20px rgba(220, 38, 38, 0.04); border: 1px solid var(--border-color); }");
            out.println(".section h3 { font-size: 16px; color: var(--primary-red-dark); text-align: center; margin-bottom: 20px; font-weight: 600; }");
            
            // Grille de filtres dynamique et élargie
            out.println(".filters-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 18px; align-items: flex-end; }");
            out.println(".filter-group { display: flex; flex-direction: column; }");
            out.println("label { margin-bottom: 6px; font-weight: 600; font-size: 12px; color: var(--text-dark); }");
            out.println("select, input { width: 100%; padding: 10px 14px; border: 1px solid var(--border-color); border-radius: 8px; font-size: 13px; background: var(--red-pale); transition: all 0.2s ease; }");
            out.println("select:focus, input:focus { outline: none; border-color: var(--primary-red); box-shadow: 0 0 0 3px var(--red-light); background: var(--white); }");
            
            out.println(".btn-primary { background: linear-gradient(135deg, var(--primary-red-dark), var(--primary-red)); color: var(--white); border: none; padding: 11px 22px; cursor: pointer; border-radius: 8px; font-weight: 600; font-size: 13px; transition: all 0.2s; box-shadow: 0 2px 8px rgba(220, 38, 38, 0.2); width: 100%; }");
            out.println(".btn-primary:hover { opacity: 0.92; transform: translateY(-1px); box-shadow: 0 4px 12px rgba(220, 38, 38, 0.3); }");
            
            out.println(".table-responsive { width: 100%; overflow-x: auto; margin-top: 20px; border-radius: 8px; border: 1px solid var(--border-color); }");
            out.println("table { width: 100%; border-collapse: collapse; font-size: 13px; text-align: left; background: var(--white); }");
            out.println("th, td { padding: 12px 18px; border-bottom: 1px solid var(--border-color); }");
            out.println("th { background-color: var(--red-light); color: var(--primary-red-dark); font-weight: 700; letter-spacing: 0.3px; }");
            out.println("tr:hover { background-color: var(--red-pale); }");
            
            out.println(".alert { padding: 12px 15px; border-radius: 8px; display: none; font-size: 13px; font-weight: 500; text-align: center; }");
            out.println(".alert-success { background-color: #d1fae5; color: #065f46; border: 1px solid #a7f3d0; }");
            out.println(".alert-error { background-color: var(--red-light); color: var(--primary-red-dark); border: 1px solid var(--border-color); }");
            
            out.println("footer { background-color: var(--primary-red-dark); color: var(--white); height: 65px; padding: 0 30px; display: flex; justify-content: space-between; align-items: center; width: 100%; box-shadow: 0 -4px 15px rgba(0,0,0,0.05); }");
            out.println(".footer-left, .footer-right { font-size: 13px; font-weight: 600; color: #fee2e2; }");
            out.println(".btn-back { background: var(--white); color: var(--primary-red-dark); border: none; border-radius: 8px; padding: 9px 18px; font-size: 12px; font-weight: bold; cursor: pointer; text-decoration: none; box-shadow: 0 2px 6px rgba(0,0,0,0.1); }");
            out.println("</style>");
            out.println("</head>");
            out.println("<body>");

            out.println("<div class=\"main-container\">");
            out.println("<h2>Module de Réallocation Budgétaire : Transferts Inter-Projets</h2>");

            // SECTION 1 : FILTRES MULTICRITÈRES & RECHERCHE DE PROJET
            out.println("<div class=\"section\">");
            out.println("<h3>🔍 Filtres multicritères & Sélection des Projets</h3>");
            out.println("<div class=\"filters-grid\">");
            
            // Type d'Exercice
            out.println("<div class=\"filter-group\"><label>Type d'Exercice</label><select id=\"filterExercice\">");
            out.println("<option value=\"\">-- Tous --</option>");
            out.println("<option value=\"" + Constantes.BUDGET_INITIAL + "\">Budget Initial (" + Constantes.BUDGET_INITIAL + ")</option>");
            out.println("<option value=\"" + Constantes.BUDGET_RECTIFICATIF + "\">Budget Rectificatif (" + Constantes.BUDGET_RECTIFICATIF + ")</option>");
            out.println("<option value=\"" + Constantes.BUDGET_RECONDUIT + "\">Budget Reconduit (" + Constantes.BUDGET_RECONDUIT + ")</option>");
            out.println("</select></div>");

            // Année Fiscale
            out.println("<div class=\"filter-group\"><label>Année Fiscale</label><select id=\"filterAnnee\"><option value=\"2026\">2026</option><option value=\"2025\">2025</option></select></div>");
            
            // Pouvoir
            out.println("<div class=\"filter-group\"><label>Pouvoir</label><select id=\"filterPouvoir\">");
            out.println("<option value=\"\">-- Tous --</option>");
            out.println("<option value=\"" + Constantes.DIGIT_1_POUVOIR_EXECUTIF + "\">" + Constantes.getPouvoirLibelle(Constantes.DIGIT_1_POUVOIR_EXECUTIF) + "</option>");
            out.println("<option value=\"" + Constantes.DIGIT_1_POUVOIR_LEGISLATIF + "\">" + Constantes.getPouvoirLibelle(Constantes.DIGIT_1_POUVOIR_LEGISLATIF) + "</option>");
            out.println("<option value=\"" + Constantes.DIGIT_1_POUVOIR_JUDICIAIRE + "\">" + Constantes.getPouvoirLibelle(Constantes.DIGIT_1_POUVOIR_JUDICIAIRE) + "</option>");
            out.println("<option value=\"" + Constantes.DIGIT_1_INSTITUTIONS_AUTONOMES + "\">" + Constantes.getPouvoirLibelle(Constantes.DIGIT_1_INSTITUTIONS_AUTONOMES) + "</option>");
            out.println("</select></div>");
            
            // Secteur
            out.println("<div class=\"filter-group\"><label>Secteur</label><select id=\"filterSecteur\">");
            out.println("<option value=\"\">-- Tous --</option>");
            out.println("<option value=\"" + Constantes.DIGIT_2_SECTEUR_ECONOMIQUE + "\">" + Constantes.getSecteurLibelle(Constantes.DIGIT_2_SECTEUR_ECONOMIQUE) + "</option>");
            out.println("<option value=\"" + Constantes.DIGIT_2_SECTEUR_POLITIQUE + "\">" + Constantes.getSecteurLibelle(Constantes.DIGIT_2_SECTEUR_POLITIQUE) + "</option>");
            out.println("<option value=\"" + Constantes.DIGIT_2_SECTEUR_SOCIAL + "\">" + Constantes.getSecteurLibelle(Constantes.DIGIT_2_SECTEUR_SOCIAL) + "</option>");
            out.println("<option value=\"" + Constantes.DIGIT_2_SECTEUR_CULTUREL + "\">" + Constantes.getSecteurLibelle(Constantes.DIGIT_2_SECTEUR_CULTUREL) + "</option>");
            out.println("</select></div>");

            // Entité / Ministère
            out.println("<div class=\"filter-group\"><label>Entité / Ministère</label><select id=\"filterEntite\">");
            out.println("<option value=\"\">-- Toutes les Entités --</option>");
            for (Map.Entry<String, String> entry : Constantes.SIGLE_DEFINITIONS.entrySet()) {
                out.println("<option value=\"" + entry.getKey() + "\">" + entry.getValue() + "</option>");
            }
            out.println("</select></div>");
            
            // Champ de filtre par projet spécifique
            out.println("<div class=\"filter-group\"><label>Filtrer par Projet (Nom ou ID)</label><input type=\"text\" id=\"filterProjetRecherche\" placeholder=\"Ex: Projet Prometteur ou ID\"></div>");
            
            out.println("<div class=\"filter-group\"><button class=\"btn-primary\" onclick=\"chargerProjetsEtAlineas()\">Afficher les Projets</button></div>");
            out.println("</div>");

            out.println("<div class=\"table-responsive\">");
            out.println("<table id=\"tableProjetsAlineas\">");
            out.println("<thead><tr><th>Projet ID</th><th>Nom du Projet</th><th>ID Alinéa</th><th>Montant Alloué</th><th>Solde Actuel</th></tr></thead>");
            out.println("<tbody><tr><td colspan=\"5\" style=\"text-align:center; color: var(--text-muted);\">Veuillez appliquer vos filtres pour lister l'intégralité des projets et leurs alinéas.</td></tr></tbody>");
            out.println("</table>");
            out.println("</div>");
            out.println("</div>");

            // SECTION 2 : TRANSFERT DE FONDS VERS UN PROJET PLUS PROMETTEUR
            out.println("<div class=\"section\">");
            out.println("<h3>🚀 Réallocation vers un Projet Jugé Plus Prometteur (Équilibré)</h3>");
            out.println("<div class=\"filters-grid\">");
            out.println("<div class=\"filter-group\"><label for=\"sourceId\">ID Alinéa Source (Projet Donateur) :</label><input type=\"text\" id=\"sourceId\" placeholder=\"Ex: 101\"></div>");
            out.println("<div class=\"filter-group\"><label for=\"cibleId\">ID Alinéa Cible (Projet Prometteur / Récepteur) :</label><input type=\"text\" id=\"cibleId\" placeholder=\"Ex: 102\"></div>");
            out.println("<div class=\"filter-group\"><label for=\"montantTransfert\">Montant à Transférer :</label><input type=\"number\" step=\"0.01\" id=\"montantTransfert\" placeholder=\"Ex: 150000\"></div>");
            out.println("<div class=\"filter-group\"><button class=\"btn-primary\" onclick=\"executerTransfert()\">Valider le Transfert Inter-Projets</button></div>");
            out.println("</div>");
            out.println("</div>");

            out.println("<div id=\"feedback\" class=\"alert\"></div>");
            out.println("</div>"); // Fin main-container

            // Footer
            out.println("<footer>");
            out.println("<div class=\"footer-left\">DASIP - République d'Haïti</div>");
            out.println("<div><a href=\"" + request.getContextPath() + "/dashboard\" class=\"btn-back\">← RETOUR AU DASHBOARD</a></div>");
            out.println("<div class=\"footer-right\">Utilisateur : " + currentUser.getNom() + " " + currentUser.getPrenom() + "</div>");
            out.println("</footer>");

            // SCRIPTS FETCH
            out.println("<script>");
            out.println("    const apiBase = '" + request.getContextPath() + "/alinea';");
            out.println("    function afficherMessage(msg, success) {");
            out.println("        const fb = document.getElementById('feedback');");
            out.println("        fb.style.display = 'block';");
            out.println("        fb.innerText = msg;");
            out.println("        fb.className = 'alert ' + (success ? 'alert-success' : 'alert-error');");
            out.println("    }");

            out.println("    async function chargerProjetsEtAlineas() {");
            out.println("        const exercice = document.getElementById('filterExercice').value;");
            out.println("        const annee = document.getElementById('filterAnnee').value;");
            out.println("        const pouvoir = document.getElementById('filterPouvoir').value;");
            out.println("        const secteur = document.getElementById('filterSecteur').value;");
            out.println("        const entite = document.getElementById('filterEntite').value;");
            out.println("        const rechercheProjet = document.getElementById('filterProjetRecherche').value;");
            
            out.println("        const params = new URLSearchParams({exercice, annee, pouvoir, secteur, entite, rechercheProjet});");
            out.println("        try {");
            out.println("            const res = await fetch(`${apiBase}/lister-filtres?${params}`);");
            out.println("            const data = await res.json();");
            out.println("            const tbody = document.querySelector('#tableProjetsAlineas tbody');");
            out.println("            tbody.innerHTML = '';");
            out.println("            if (res.ok) {");
            out.println("                if (data.length === 0) { tbody.innerHTML = '<tr><td colspan=\"5\" style=\"text-align:center;\">Aucun projet trouvé avec ces critères.</td></tr>'; return; }");
            out.println("                data.forEach(item => {");
            out.println("                    tbody.innerHTML += `<tr><td>${item.projetId}</td><td>${item.projetNom}</td><td>${item.id}</td><td>${item.montantAlloue}</td><td>${item.montantSolde}</td></tr>`;");
            out.println("                });");
            out.println("            } else { afficherMessage(data.error || 'Erreur lors du chargement des projets', false); }");
            out.println("        } catch (e) { afficherMessage('Erreur réseau : ' + e.message, false); }");
            out.println("    }");

            out.println("    async function executerTransfert() {");
            out.println("        const sourceId = document.getElementById('sourceId').value;");
            out.println("        const cibleId = document.getElementById('cibleId').value;");
            out.println("        const montant = document.getElementById('montantTransfert').value;");
            out.println("        if (!sourceId || !cibleId || !montant) { alert('Veuillez remplir tous les champs pour effectuer le transfert.'); return; }");
            
            out.println("        const params = new URLSearchParams();");
            out.println("        params.append('sourceId', sourceId); params.append('cibleId', cibleId); params.append('montant', montant);");
            out.println("        try {");
            out.println("            const res = await fetch(`${apiBase}/transferer`, { method: 'POST', headers: {'Content-Type': 'application/x-www-form-urlencoded'}, body: params });");
            out.println("            const r = await res.json();");
            out.println("            if (res.ok && r.success) {");
            out.println("                afficherMessage(r.message, true);");
            out.println("                chargerProjetsEtAlineas();");
            out.println("            } else { afficherMessage(r.error || r.message, false); }");
            out.println("        } catch (e) { afficherMessage('Erreur réseau : ' + e.message, false); }");
            out.println("    }");
            out.println("</script>");

            out.println("</body>");
            out.println("</html>");
        }
    }
}